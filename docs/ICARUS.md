# Kairo observation feed

The Android app can publish video and recent telemetry to one local reader. It
starts off, requires a connected controller, and closes on USB disconnect or
activity destruction. Closing the settings panel alone leaves it running.
The Python receiver archives the compressed stream and prints one JSON object
per access unit. Nothing here calls Kairo, sends commands, or uploads data.

## Reproduce the offline checks

Use Linux, JDK 17, Python 3.10+ and FFmpeg with libx264 and libx265.

```bash
bash tests/check.sh
```

This compiles production Java classes, exercises a simulated mission with a
frozen telemetry clock, checks recording ownership, and connects a real Python
client to a Java loopback server. Synthetic red AVC and blue HEVC frames test
codec changes and PNG extraction. This suite starts at the parsed frame
boundary. It does not exercise the DJI USB parser with real traffic.

## First session on the bench

1. Use the debug artifact from the branch's successful **Icarus checks** run,
   or follow [BUILD.md](../BUILD.md). The application ID is unchanged. Android
   may reject a different signing key. Preserve existing data before replacing
   any installation. Use a consistent local key for repeated device testing.
2. With propellers removed, connect the RC-N1C and confirm the phone has video.
   Open the radio settings (Funk), then **Start Kairo feed**. The separate
   WLAN/VLC switch is unnecessary. Keep the displayed session key private.
3. Use a trusted workstation with an existing authorized Android debugging
   connection to the phone. The controller occupies USB, so use an already
   paired wireless ADB connection. The server only listens on phone loopback.
   Use one connected device or specify the device with adb -s SERIAL.
4. Run the following from the repository root on the workstation. Enter the
   32-character session key at the prompt. Wait for a decoder restart frame.

```bash
umask 077
mkdir -p .icarus
adb forward tcp:18091 tcp:18091
python3 tools/icarus.py record .icarus/bench.icarus > .icarus/bench.jsonl
```

Stop the feed on the phone to finish the recording. Remove the forward with
`adb forward --remove tcp:18091`. A new start generates a new key. The protocol
has no encryption of its own. Do not expose the port on a public interface.
The preexisting VLC stream has separate access rules. Files contain location
and imagery. Store them privately and delete when no longer needed. There is
no automatic retention or disk limit. Use a new file name for each run.

## Inspect or revisit an observation

```bash
python3 tools/icarus.py replay .icarus/bench.icarus --speed 1
# Pick an actual id and restart_offset from the SAME row in the JSONL log.
python3 tools/icarus.py still 42 .icarus/view.png .icarus/bench.icarus --restart-offset 8
```

42 and 8 are examples. Omit the offset to scan from the start. Replay speed
defaults to unpaced. The still command decodes from the previous restart through
the requested ID and takes the last displayed image. It refuses missing IDs
and the first nine units after an artificial grey bootstrap. This assumes
low-latency streams without display reordering. Validate against real footage
before treating that image as an exact exposure. No independent capture clock
is available. Long runs without new restart points may be slow to decode.

## Wire format v1

One client sends the 32 ASCII key bytes without newline. Success returns
`ICARUS1` followed by LF. Each record is a big-endian unsigned 32-bit JSON
length, a 32-bit payload length, UTF-8 JSON, then Annex B video. A zero JSON
length is a heartbeat with no other fields. Files retain the greeting and
records without heartbeats or credentials. The CLI adds byte offsets to stdout.
Use (capture identifier, id) as the reference for Kairo's journal. IDs alone
are session-local. A partial final record produces a diagnostic after all
complete records have been emitted.

- `codec` is h264 or hevc. Reset decoder state on `restart`.
  `prefix_bytes` counts bootstrap data included in the payload.
- `id` increases per submitted frame. A bounded 30-frame queue isolates the
  USB reader from slow consumers. Queue losses increment `dropped`. IDs can
  also skip while waiting for a suitable restart after loss or a codec change.
- `observation.arrival_ms` uses Android elapsed realtime, measured when the
  phone processes the frame. Ages reference the latest previously processed
  telemetry. Multiple frames can arrive together. USB batching and video
  latency mean this is approximate pairing, not synchronized sensor capture.
- Flight values expire after 600 ms, tilt after 500 ms and battery after 5 s.
  Null means unavailable. Position filters out nonfinite, out-of-bounds,
  zero-pair and zero-satellite readings. It does not certify GPS accuracy.
  Height is the app's relative height. Velocities are north/east/down in m/s.
  Angles are degrees. Original compressed bytes are preserved for reinspection.
