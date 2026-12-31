# Project Icarus engineering handoff

## Start here

Work in WebWalker3D/Project-Icarus on the branch containing this file. Preserve
the upstream snapshot at 14df3f3. Read [ICARUS.md](ICARUS.md) and [BUILD.md](../BUILD.md).
Run `bash tests/check.sh` and `gradle :app:assembleDebug` before editing. The
shell build remains available. CI uses a temporary debug signing key. Keep
APK signing material outside the repository.

## Next deliverable for Codex

Get a single real Mini 4K observation into Kairo and make a text-only follow-up
revisit that original image. No flight is needed for this milestone.

1. On the S22+ with the RC-N1C, capture a short stationary clip with a moving
   clock or numbered cards. Check stream startup, both codecs when available,
   GPS nulls indoors, tilt and battery ages, loss/reconnect, key rotation and
   sustained CPU/memory use. Check stop/start while the receiver is slow.
   Record phone model, Android version, controller and aircraft firmware.
   Keep private coordinates, logs and imagery out of git.
2. Inspect the actual deployed Kairo vision and StateFrame interfaces. Use
   the receiver JSONL on a trusted host. Assign a unique capture ID, persist
   the capture ID, frame ID and restart offset with the immutable image and
   its observation. Pass the image bytes into the existing multimodal path.
   Respect Kairo's existing consent and retention settings. Do not put
   credentials or production endpoints in this public fork.
3. Prove a follow-up references the same image bytes and a fresh multimodal
   inference receipt. Measure frame age and visual/telemetry skew. If the
   phone emits reordered video, replace the last-decoded-image assumption
   with verified presentation timestamps. For continuous low-latency vision
   use a persistent decoder with bounded sampling. The CLI is for capture
   and selective retrieval.
4. Verify mission video start/stop against camera telemetry on hardware.
   The local state machine avoids claiming an already visible pilot recording.
   A delayed camera status message can still make ownership ambiguous.

## Separate follow-up work

- Obtain the upstream regression fixtures and case IDs behind the README's
  reported 22 failures. The new tests are independent and cannot establish
  whether those failures reproduce. Prioritize oscillation and framing with
  repeatable traces.
- Compare the original and Gradle APK on device. Check USB intents, packaged
  ONNX runtime, six UI languages, recording, and video after switching apps.
  Gradle warns about inherited manifest package and extractNativeLibs fields.
  Keep shell build compatibility when resolving those warnings. Pin verified
  dependency checksums and set up stable signing before distribution.
- Extract the remaining USB, camera and UI responsibilities incrementally.
  Keep protocol constants, translation dictionary keys, package and resource
  identifiers stable. Translate comments and internal names in reviewable
  batches. New Kairo panel strings are currently English. Add localized entries.
- Benchmark aerial detection on consented footage before changing models.
  This branch contains no production Kairo connection or new flight input.
  Any future flight integration is a separate project stage requiring real
  device validation. The fake aircraft test is a state-transition fixture,
  not a physics simulator.
