# Development log

Newest last. One entry per version: what changed and why.

## 1.3.0 — the BLE Spam app's screen, its payloads

- The sheet is the reference app's flow: collection cards, then one screen per collection with its device lists
  (ALL/NONE per list) and a checkbox per payload, START/STOP at the bottom.
- Payloads are ported from simondankelmann/Bluetooth-LE-Spam: Continuity ProximityPair with its 17 device ids
  (new device 0x07, not-your-device 0x01, AirTag 0x05), NearbyAction modals with the app's action ids and the
  iOS 17 crash overrun, Samsung Easy Setup Buds (20 model ids) and Watch (26 ids) with their exact framing,
  Swift Pair with the app's device names, Lovespouse play sequences, Fast Pair kept as the deprecated fallback.
- **START/STOP followed the selection, not the run** — a stopped run kept the remembered selection and kept
  showing STOP, so the next tap called stop again. It keys off the run state now, in the app and the web UI.

## 1.2.0 — payload toggles, readable spam sheet

- Each list opens into its own payload screen (the BLE Spam app's category screen): tick the shapes to send, or
  START the whole list; a TICK ALL/NONE helper, and per-payload counters so it is visible what actually went out.
- The sheet is a full-height overlay on a phone — the side column was 45 px tall and the rows were unreadable.
- `/api/bt/spam` takes `payloads` and answers `payload_counts`; the catalogue carries each payload's id and label.

## 1.1.0 — per-list SAP-158 controls

- SAP-158 is a list of controls now, the shape of the F-Droid BLE Spam app: every payload list starts and stops on
  its own, ticked lists can be started together, and each row counts its own adverts. The box's `easy_setup` list
  gained two Samsung payloads (a second Buds shape and a SmartThings onboarding advert), so it is four shapes
  instead of two.
- The Wi-Fi radar reads 802.11w from the RSN capabilities, labels a network that requires PMF and warns when one
  is selected: 802.11w clients ignore an unprotected deauth, so R37M legitimately cannot kick them and R77-1 is
  the run that still bites. Deauth bursts now also send disassociation frames with rotated reason codes.
- Each list opens into its own payload toggles (the BLE Spam app's category screen): tick the shapes to send, or
  start the whole list; per-payload counters show what actually went out.
- Server side (`/opt/cy35/blespam.py`, `wifiscan.py`, `deauth.py`, `/api/bt/spam`) takes `{collections: […],
  payloads: […]}`, and every payload has its own id and returns `selected` + per-list
  `counts`; `{collection: id}` still works, so an older build keeps running one list.

## 1.0.0 — first native client

- Full port of the web cockpit and both radars to Kotlin/Compose: receiver (spectrum/waterfall/passband/tuning,
  mode, gain, AGC, squelch, bandwidth, audio), OLS-35 (multi-select, R37M/R77-1), KHİBİNY-M (R74M, SAP-158,
  playback, upload), settings (Wi-Fi, account, screen privacy).
- Stream over the server's own `/ws` protocol; audio through a single AudioTrack with the web client's jitter
  policy; session cookie stored AES-GCM encrypted with a Keystore key.
- Verified on an emulator against a fake server implementing the same routes (login, state, spectrum, PCM,
  radar caches, all runs, media); the Pi was unreachable from the build host during the session, so the first
  check against the real box is the owner's.
