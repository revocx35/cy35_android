# Development log

Newest last. One entry per version: what changed and why.

## 1.0.0 — first native client

- Full port of the web cockpit and both radars to Kotlin/Compose: receiver (spectrum/waterfall/passband/tuning,
  mode, gain, AGC, squelch, bandwidth, audio), OLS-35 (multi-select, R37M/R77-1), KHİBİNY-M (R74M, SAP-158,
  playback, upload), settings (Wi-Fi, account, screen privacy).
- Stream over the server's own `/ws` protocol; audio through a single AudioTrack with the web client's jitter
  policy; session cookie stored AES-GCM encrypted with a Keystore key.
- Verified on an emulator against a fake server implementing the same routes (login, state, spectrum, PCM,
  radar caches, all runs, media); the Pi was unreachable from the build host during the session, so the first
  check against the real box is the owner's.
