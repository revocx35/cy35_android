# Architecture — CY35 for Android

## 1. Purpose and boundary

CY35 is a receiver appliance: a Raspberry Pi 5 with an RTL-SDR, a Wi-Fi adapter for the OLS-35 radar, its own
on-board Bluetooth adapter for KHİBİNY-M, and a guest access point. Its web UI is the reference
(`/opt/cy35/static`, `app.py`).

This app is a native client of exactly that API. **The phone never touches an SDR, a radio adapter or a
third-party service** — it drives the Pi over the guest network and renders what the Pi reports.

## 2. Components

```
┌─────────────────────── phone ────────────────────────┐        ┌──────────── Pi 5 (CY35) ────────────┐
│ MainActivity → AppRoot → (server, login, MainShell)  │        │ aiohttp app (session auth, Origin    │
│   ├─ RadioScreen ──┐                                 │  HTTP  │ guard, per-IP login throttle)        │
│   ├─ OlsScreen     ├─ ui/components/Scopes (canvas)  │◄──────►│   ├─ /ws  → sdr.DSP (spectrum, PCM)  │
│   ├─ BtScreen      │                                 │   WS   │   ├─ /api/ols, /api/bt → scanners    │
│   └─ SettingsScreen┘                                 │        │   ├─ /api/*/attack → deauth, btpair  │
│ audio/AudioOut (AudioTrack, 24 kHz jitter buffer)    │        │   └─ /api/bt/spam → blespam          │
│ data/AppController ─ core/ApiClient + core/StreamClient       └──────────────────────────────────────┘
│ data/SecureCookieJar (Keystore AES-GCM) · data/ServerTrust    settings/AP → hostapd, dnsmasq
└──────────────────────────────────────────────────────┘
```

- **`core/`** is Android-free so it is unit-tested on the JVM: the API contract (`Models.kt`, decoded leniently),
  `ApiClient` (JSON, the browser `Origin` header the server's CSRF guard compares), `StreamClient` (the `/ws`
  bridge) and `Radio.kt` (presets, dBFS scale, the FNV-1a bearing hash the web UI uses, ring ladders).
- **`data/AppController`** owns boot → sign-in → cockpit and the single stream. The stream is opened while the
  app is in the foreground (`ProcessLifecycleOwner`) and closed when it is not, because the server sends nothing
  while nobody is connected.
- **`audio/AudioOut`** is the sink: one `AudioTrack`, a prebuffer of 0.3 s, a drop-the-backlog ceiling of 2 s —
  the same jitter policy as the web client's `audio.js`.
- **`ui/components/Scopes.kt`** holds both canvases: the spectrum/waterfall (dBFS trace, scrolling bitmap,
  passband + VFO, axis) and the shared polar scope (rings, sweep, blips, the filled attack cone).

## 3. Data flow

1. Boot reads the stored address and probes `GET /api/me`. 401 → login screen (address kept); 200 → cockpit.
2. The cockpit opens `/ws`; the server answers with a `state` frame and then streams `spec` frames (~10 Hz) and
   int16 PCM blocks while demodulation runs. Every UI change (tune, mode, gain, AGC, bandwidth, squelch, start,
   stop) is a one-key JSON command on the same socket, echoed back as a new `state` frame — the UI shows the
   device's truth, not its own guess.
3. The radar screens poll their endpoints at the web client's cadence (OLS 1.5 s, BT 2 s) and POST the runs
   (`/api/ols/deauth` with a BSSID set and the mode, `/api/bt/attack`, `/api/bt/spam` with a `collections` list).
   Run state is polled separately so counters and the log lines stay live. A spam run may cover several payload
   lists at once and answers `selected` plus a per-list `counts` map, which is what the per-row buttons and
   counters are drawn from — one list is just a one-element list.

## 4. Security model

- **Session** — `cy35_session` (HttpOnly, SameSite=Lax on the server) is stored only encrypted: AES-256-GCM with a
  non-exportable Android Keystore key, file in `noBackupFilesDir`, app excluded from backups. Changing the
  receiver clears it; signing out clears it server-side as well.
- **CSRF** — the server compares `Origin` with `Host` on every state change; the client sends the receiver's own
  origin, exactly as a browser would.
- **TLS** — system CAs only (a user-installed CA cannot read the session). If a box ever runs HTTPS with a private
  CA, certificates are trusted per host through `ServerTrust`, with hostname verification always on.
- **Plain HTTP trade-off** — the guest network is standalone and addressed by IP, so nothing terminates TLS on it.
  Anyone on the CY35 Wi-Fi can read the session cookie; the threat model is a home/lab network, not a café.
- **Screenshots** — `FLAG_SECURE` on by default (the cockpit carries the box's credentials context), toggleable in
  Settings.
- **Writes on the air** — deauth/auth floods, BLE spoofing and playback are physical-world actions; every trigger
  is armed (two taps) and the run log is on screen.

## 5. Design decisions

- **Mirror, do not innovate.** Screen names, status strings, counters and help lines follow the web UI
  (`AERIAL …: LIVE`, `RX ON`, `ROUND n/3 · SENT · REPLIES · DROPS`) so the two clients can be reasoned about
  together.
- **Both radars share one scope widget.** The web UI does the same; the accent, the ladder and the beam targets
  are parameters.
- **No accounts to switch between.** Unlike the logger clients, CY35 has one box and one session — one cookie jar,
  one stream, one server field.
- **No third-party SDK.** OkHttp and Compose only.

## 6. Known limits

- The synthetic bearings are the server's hash of the address, not angles: both UIs show the same bearings, but
  they are not direction findings (the ESP32 sensor field on the Pi is the planned fix).
- BLE devices without an RSSI are drawn dim on the outer ring and show `—` for distance — never an invented one.
- Nothing here replaces the web UI on a desk: the waterfall is smaller and the dial is coarser.
