# CY35 for Android

Native Kotlin/Compose client for **CY35**, the Raspberry Pi 5 SDR receiver appliance
(`/opt/cy35` on the owner's box). It talks only to that box — never to a third-party service — and mirrors its
web cockpit, both radars and its settings screen.

The web UI stays the reference: every screen here is the same shape, in the same liquid-glass/red theme, minus
what a phone does better (a real audio sink, native gestures, a persistent session).

## What it does

| Screen | |
|---|---|
| **İRBİS-E** (RX) | spectrum + waterfall from the Pi's DSP, tap/drag to tune, ± step buttons and four step sizes, band presets (FM/AIR/VHF/UHF/PMR/ISM), mode (WBFM/NFM/AM), gain, AGC, squelch, bandwidth, LISTEN/HOLD |
| **OLS-35** | the Wi-Fi radar: blips and a sortable list, multi-select (rows or blips), R37M deauth and R77-1 auth-flood runs with live counters, pause, SSID filter, range |
| **KHİBİNY-M** | the Bluetooth radar: passive LE/classic discovery, selection, R74M WhisperPair (Fast Pair advertisers), SAP-158 spam with a control per payload list, and a drill-down that ticks the individual payloads of that list (per-list and per-payload counters), sound playback on the target and file upload |
| **Settings** | guest Wi-Fi SSID/password (hostapd restarts), account change, screen privacy, sign out |

The runs write to the air, so every one of them is a two-tap **armed** button and shows the box's own counters
(frames sent, the AP's auth replies, advert count).

## Install

The APK is built and signed by hand; releases are attached to a GitHub release and mirrored on the owner's
F-Droid repo (`https://fdroid.mikoyan.men/fdroid/repo`).

```sh
adb install -r cy35-android-1.0.0.apk
```

First run: enter the receiver's address (`172.35.0.1`, or `http://cy35` while on its Wi-Fi), sign in with the
box's own account. Android 17+ asks for *local network* access on that screen — allow it.

## Build

JDK 21, Android SDK 37 (the builder LXC has both; `/opt/android-sdk`).

```sh
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
./gradlew :app:assembleRelease        # needs keystore.properties in the project root
```

`keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) is never committed.

## Layout

- `core/` — plain Kotlin/JVM: the API contract (`Models.kt`, field for field from `app.py`), the HTTP client, the
  WebSocket receiver stream, and the radio/radar maths (bands, dBFS scale, bearing hash, ring ladders).
- `app/` — the Android UI: `ui/screens` (the four views), `ui/components` (glass primitives, the spectrum scope and
  the polar radar scope), `data/` (prefs, encrypted cookie jar, scoped TLS trust, controller), `audio/` (the
  AudioTrack sink with its jitter buffer).

## Facts worth knowing

- **Plain HTTP on purpose.** CY35 is an appliance on its own guest network with no upstream; TLS would need a
  certificate on a box that is reached by IP. The certificate trust is still scoped per host if someone does run
  it behind HTTPS.
- **The session cookie is a secret** (`cy35_session`, HttpOnly on the server): it is stored AES-GCM encrypted with
  a non-exportable Keystore key and excluded from backups.
- **Nothing is invented client-side.** The squelch, gain, frequency and run state all come back from the box; the
  app draws what the DSP reports.

See [ARCHITECTURE.md](ARCHITECTURE.md) for components, data flow and the threat model, and `AGENTS.md` for the
conventions an agent must follow.
