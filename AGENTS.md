# AGENTS.md — notes for AI coding agents

CY35 for Android is a native Kotlin/Compose client of the self-hosted **CY35** receiver appliance (a Raspberry
Pi 5 SDR box, `/opt/cy35` on the owner's network, no repository). It mirrors that box's web UI: the receiver
cockpit, the OLS-35 Wi-Fi radar, the KHİBİNY-M Bluetooth radar and its settings. **The phone never talks to an
SDR, a radio adapter or a third-party site** — only to the Pi.

Read first: [ARCHITECTURE.md](ARCHITECTURE.md) (components, data flow, threat model), [README.md](README.md)
(features, install, build), `docs/DEVLOG.md` (what changed per version), and the server's `app.py` on the Pi
before changing any model.

## Layout

| Path | What |
|---|---|
| `core/` (plain Kotlin/JVM) | `Models.kt` (field-for-field mirror of `app.py`), `ApiClient` (Origin header like a browser, no redirects), `StreamClient` (`/ws`: state + spectrum JSON, int16 PCM frames), `Radio.kt` (bands, dBFS scale, bearing hash, ring ladders) |
| `app/.../ui/` | `AppRoot` (routing), `MainShell` (four tabs), `screens/` (Radio, Ols, Bt, Settings, auth), `components/` (`Scopes.kt` — spectrum + polar canvas, glass primitives), `theme/` (web CSS tokens, icons, Orbitron wordmark) |
| `app/.../data/` | `AppGraph`, `AppController` (boot → login → cockpit, the single stream), `SecureCookieJar`, `ServerTrust`, `Prefs`, `LocalNetwork` |
| `app/.../audio/` | `AudioOut` — AudioTrack sink with the web client's 0.3 s prebuffer / 2 s drop policy |
| `app/src/test/` | Robolectric tests; `core/src/test/` holds the API-contract and geometry tests |

## Commands

```bash
export ANDROID_HOME=/opt/android-sdk JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64   # JDK 25 has no javac here
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Releases are signed by hand with `/root/.android-signing/cy35-release-keystore.properties` copied to the project
root as `keystore.properties` (never committed): bump `versionCode`/`versionName`, `:app:assembleRelease`,
`apksigner verify --print-certs`, then `gh release create vX.Y.Z <apk>` and upload the APK to the owner's F-Droid
repo on CT 132 (`/srv/fdroid`, then `fdroid update`).

## Conventions

- Server API change → `core/Models.kt` and `ApiClient` in the same commit; unknown fields must keep decoding
  (`ApiJson` is lenient) and an unknown enum value must fall back, never crash a screen.
- Every state change is armed (two taps) and shows the box's own counters — these runs hit the air.
- Mirror the web UI's copy and status strings rather than inventing new ones; screens and both scopes are the
  same shape as the page.
- Update README, ARCHITECTURE.md and `docs/DEVLOG.md` with every feature; commit as the GitHub noreply identity
  and run a leak scan before pushing (no LAN addresses beyond the documented `172.35.0.1`/`192.168.68.220`,
  no home paths, no keys).

## Never

- Talk to anything but the receiver; add analytics or a third-party SDK.
- Store the session cookie unencrypted, relax hostname verification, or trust user-installed CAs.
- Commit keystores or `keystore.properties`.
- SAP-158 payloads are **ported byte for byte** from simondankelmann/Bluetooth-LE-Spam (`AdvertisementSetGenerators/`):
  same AD layouts, same device ids, same randomisation. Do not re-invent a payload — copy the generator, and keep
  the collection → list → payload structure the UI and `/api/bt/spam` use.
- A run button keys off `state == running`, never off the remembered selection, or a stopped run offers STOP again.
- SAP-158 takes a `collections` list, never a single id only: keep `{collection: id}` accepted for older
  builds, and keep the per-list `counts` the rows render.
- Change `hostapd.conf` handling client-side: the Pi regenerates it from `settings.json`, the app only posts the
  fields (`/api/settings`).

## Gotchas

- `HttpUrl` cannot parse a `ws://` scheme: `StreamClient` builds the socket URL from the HTTP string. And
  `newWebSocket` can call `onOpen` before its return value is assigned, so the socket is adopted inside `onOpen`.
- The server's login throttle is per remote address and shared with the owner's phone. A handful of test logins
  is fine; loops are not. The cookie lasts 7 days, so reuse the session.
- The first OLS sweep after power-on takes ~25 s and the first BLE window is slow: an empty scope right after a
  restart is the adapter, not a bug. Never invent an RSSI-less distance.
- Compose `StateFlow.value` in composition is a lint error and fails `:app:lintDebug`; collect it instead.
- A `Cy35.colors` read inside `Canvas`'s draw lambda is not composable — pass colours into draw helpers.
