"""Record or replay the Project Icarus observation stream. Python 3.10+."""
import argparse
import getpass
import itertools
import json
import os
from pathlib import Path
import re
import socket
import struct
import subprocess
import sys
import tempfile
import time

MAGIC = b"ICARUS1\n"


def exact(stream, size):
    data = stream.read(size)
    if len(data) != size:
        raise ValueError("truncated record")
    return data


def records(stream, start_offset=None):
    if exact(stream, len(MAGIC)) != MAGIC:
        raise ValueError("invalid session key or stream version")
    if start_offset is not None:
        if start_offset < len(MAGIC):
            raise ValueError("invalid restart offset")
        stream.seek(start_offset)
    last_id, last_ms, codec = 0, -1, None
    while True:
        size = stream.read(4)
        if not size:
            return
        if len(size) != 4:
            raise ValueError("truncated record length")
        length = int.from_bytes(size, "big")
        if not length:
            continue
        payload = int.from_bytes(exact(stream, 4), "big")
        if length > 16384 or not 0 < payload <= 16 * 1024 * 1024:
            raise ValueError("invalid record size")
        raw = exact(stream, length)
        row = json.loads(raw)
        current = row["id"]
        stamp = row["observation"]["arrival_ms"]
        if current <= last_id or stamp < last_ms or row["codec"] not in ("h264", "hevc"):
            raise ValueError("invalid sequence, timestamp or codec")
        if not row["restart"] and (codec != row["codec"] or current != last_id + 1):
            raise ValueError("missing decoder restart")
        if not 0 <= row["prefix_bytes"] < payload:
            raise ValueError("invalid decoder prefix")
        last_id, last_ms, codec = current, stamp, row["codec"]
        yield row, raw, exact(stream, payload)


def capture(port, path):
    token = os.environ.get("ICARUS_KEY") or getpass.getpass("Session key: ")
    if not re.fullmatch("[0-9a-f]{32}", token):
        raise ValueError("expected 32 lowercase hex characters")
    with socket.create_connection(("127.0.0.1", port), timeout=8) as sock:
        sock.sendall(token.encode("ascii"))
        with sock.makefile("rb") as src:
            it = records(src)
            first = next(it, None)
            if first is None:
                raise ValueError("no frames received")
            restart_offset = None
            with path.open("xb") as out:
                out.write(MAGIC)
                for row, raw, data in itertools.chain([first], it):
                    if row["restart"]:
                        restart_offset = out.tell()
                    row["restart_offset"] = restart_offset
                    row["offset"] = out.tell()
                    out.write(struct.pack(">II", len(raw), len(data)) + raw + data)
                    out.flush()
                    print(json.dumps(row, separators=(",", ":")), flush=True)


def replay(path, speed):
    start = None
    offset = len(MAGIC)
    with path.open("rb") as src:
        for row, _, _ in records(src):
            if row["restart"]:
                restart_offset = offset
            row.update(offset=offset, restart_offset=restart_offset)
            offset = src.tell()
            stamp = row["observation"]["arrival_ms"]
            if start is None:
                start = time.monotonic()
                base = stamp
            if speed:
                time.sleep(max(0, (stamp - base) / 1000 / speed - (time.monotonic() - start)))
            print(json.dumps(row, separators=(",", ":")), flush=True)


def still(path, target, output, start_offset=None):
    """Decode from the most recent restart through the requested access unit."""
    with path.open("rb") as src, tempfile.TemporaryFile() as segment:
        for row, _, data in records(src, start_offset):
            if row["restart"]:
                segment.seek(0)
                segment.truncate()
                warmup = 9 if row["prefix_bytes"] else 0
            segment.write(data)
            if row["id"] == target:
                if warmup:
                    raise ValueError("decoder still refreshing after synthetic prefix")
                segment.seek(0)
                with tempfile.TemporaryDirectory() as directory:
                    subprocess.run(
                        ["ffmpeg", "-v", "error", "-xerror", "-f", row["codec"], "-i", "pipe:0",
                         "-an", "-f", "image2", "-update", "1", "-c:v", "png", "-y",
                         "last.png"], stdin=segment, cwd=directory, check=True
                    )
                    with output.open("xb") as dest:
                        dest.write((Path(directory) / "last.png").read_bytes())
                return
            warmup -= 1 if warmup else 0
            if row["id"] > target:
                break
    raise ValueError("frame ID absent from capture")


def main():
    os.umask(0o077)
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    record = sub.add_parser("record")
    record.add_argument("--port", type=int, default=18091)
    play = sub.add_parser("replay")
    play.add_argument("--speed", type=float, default=0, help="0 for immediate, 1 for real time")
    image = sub.add_parser("still")
    image.add_argument("id", type=int)
    image.add_argument("png", type=Path)
    image.add_argument("--restart-offset", type=int)
    for command in (record, play, image):
        command.add_argument("capture", type=Path)
    args = parser.parse_args()
    if args.command == "record":
        capture(args.port, args.capture)
    elif args.command == "replay":
        if not 0 <= args.speed <= 1000:
            parser.error("speed must be between 0 and 1000")
        replay(args.capture, args.speed)
    else:
        still(args.capture, args.id, args.png, args.restart_offset)


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        pass
    except (OSError, ValueError, KeyError, TypeError, subprocess.CalledProcessError) as exc:
        sys.exit(f"Icarus: {exc}")
