import io
import json
import os
from pathlib import Path
import subprocess as sp
import sys
import unittest

sys.path.insert(0, str(Path("tools").resolve()))
import icarus

root = Path(sys.argv.pop(1))


class Bridge(unittest.TestCase):
    def test_invalid_inputs(self):
        for part in [b"x", b"\x00\x00\x00", b"\xff" * 8, b"\0\0\0\2\0\0\0\1{}"]:
            with self.assertRaises((ValueError, KeyError)):
                list(icarus.records(io.BytesIO(icarus.MAGIC + part)))

    def test_roundtrip(self):
        frames = []
        for codec, encoder, color in [("h264", "libx264", "red"), ("hevc", "libx265", "blue")]:
            frames.append(str(root / codec))
            sp.run(["ffmpeg", "-loglevel", "error", "-f", "lavfi", "-i", f"color={color}:s=96x64",
                    "-frames:v", "1", "-c:v", encoder, "-threads", "1", "-f", codec, frames[-1]],
                   check=True, stderr=sp.PIPE)
        path = root / "test.icarus"
        cli = [sys.executable, "tools/icarus.py"]
        with sp.Popen(["java", "-ea", "-cp", str(root), "de.mini4k.bruecke.BridgeTest", *frames],
                      stdin=sp.PIPE, stdout=sp.PIPE) as server:
            port, key = server.stdout.readline().decode().split()
            with sp.Popen(cli + ["record", "--port", port, path], stdout=sp.PIPE,
                          env=dict(os.environ, ICARUS_KEY=key)) as client:
                rows = [json.loads(client.stdout.readline()) for _ in range(2)]
                server.communicate(b"\n", timeout=5)
                self.assertEqual(server.returncode, 0)
                self.assertEqual(client.wait(timeout=5), 0)
        self.assertEqual([r["id"] for r in rows], [2, 4])
        self.assertEqual(rows[0]["observation"]["flight_age_ms"], 100)
        replay = sp.check_output(cli + ["replay", path])
        self.assertEqual([json.loads(line) for line in replay.splitlines()],
                         rows)
        for row in rows:
            i = row["id"]
            out = root / f"{i}.png"
            sp.run(cli + ["still", str(i), out, path, "--restart-offset", str(row["restart_offset"])], check=True)
            self.assertTrue(out.read_bytes().startswith(b"\x89PNG"))
            rgb = sp.check_output(["ffmpeg", "-v", "error", "-i", out, "-pix_fmt", "rgb24",
                                   "-f", "rawvideo", "pipe:1"])
            self.assertGreater(rgb[0 if i == 2 else 2], 240)
            self.assertLess(rgb[2 if i == 2 else 0], 15)
        with self.assertRaises(ValueError):
            list(icarus.records(io.BytesIO(path.read_bytes()[:-1])))
        with self.assertRaises(ValueError):
            icarus.still(path, 3, root / "missing.png")


unittest.main()
