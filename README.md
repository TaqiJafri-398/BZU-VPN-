<p align="center">
  <img src="docs/icon-512.png" width="120" alt="BZU VPN icon" />
</p>

<h1 align="center">BZU VPN — WireGuard for Android</h1>

<p align="center">
  A free, fast, no-account VPN client for Android built on the <b>official WireGuard
  tunnel library</b> (userspace <code>wireguard-go</code> over UDP). Same idea as
  “Apna Tunnel Lite” style apps — but open source, ad-free, and it never phones home.
</p>

<p align="center">
  <b>Developed by Muhammad Taqi (Taqi Jafri)</b> · DVM-E-23-27 · FVS BZU Multan ·
  <a href="https://wa.me/923077982214">0307 7982214</a>
</p>

---

## Download & install

Prebuilt, installable APKs are published on the [Releases page](https://github.com/TaqiJafri-398/BZU-VPN-/releases/latest):

| File | Size | Notes |
| --- | --- | --- |
| `BZU-VPN-1.3.0-release.apk` | ~15 MB | R8-minified, all ABIs, signed with a CI debug key |
| `BZU-VPN-1.3.0-debug.apk` | ~25 MB | Debug build (`com.bzu.vpn.debug`), useful for logging |

1. Open the download link on your phone and install the APK (allow "install unknown apps" for
   your browser/file manager when asked).
2. Tap **CONNECT** — the app creates a free WireGuard config for you (Cloudflare WARP
   or a server from the developer) and starts the tunnel. Accept Android's VPN
   permission dialog when asked.
3. Each generated config carries a trial countdown; press **Create new config** any time
   to get a fresh one. You can still import your own `.conf`, paste text, or add an
   `https://` subscription link (see [docs/GET-CONFIGS.md](docs/GET-CONFIGS.md)).

## What it is

BZU VPN is a complete Android VPN app (Kotlin + Jetpack Compose) that:

- creates a real **WireGuard (UDP)** tunnel through Android’s `VpnService`;
- speaks the actual WireGuard protocol via `com.wireguard.android:tunnel`
  (the same library the official WireGuard app uses);
- lets you import any WireGuard `.conf` — from your own server, a provider, or an
  `https://` subscription link;
- shows live download/upload speed, session timer, total data and a connection log.

It is **free for life**: no subscription, no ads, no analytics, no account, and no
traffic ever goes anywhere except to the server *you* choose.

## Features

| | |
| --- | --- |
| 🛡️ **Real WireGuard** | Official Go backend (`wireguard-go` + `tun2socks`), UDP, `AllowedIPs` routing, MTU/DNS from the config |
| ⚡ **One-tap connect** | Animated dial, live speed and data counters, session timer, smart status pill |
| 📥 **Flexible import** | Paste config text, pick a `.conf` file, or add an `https://` subscription link (with one-tap refresh) |
| 🔁 **Auto-connect** | Reconnect the last server after a reboot (`BOOT_COMPLETED`) |
| 🧩 **Split tunnelling** | Exclude chosen apps — passed to `VpnService.Builder.addDisallowedApplication` |
| 🔔 **Foreground service + tile** | Ongoing notification with Disconnect action, plus a Quick Settings tile |
| 📶 **Kill switch semantics** | Routes are installed through the VPN interface; when the tunnel is up, non-tunnel traffic is blocked by Android |
| 🧾 **Local logs** | Handshake/connect log stored in memory — nothing is uploaded |
| ✈️ **Always-on VPN ready** | Works with Android’s system Always-on VPN / lockdown mode |
| ⚙️ **Create config in one tap** | The app generates the WireGuard key pair, registers a free Cloudflare WARP device (or takes a server from the developer) and builds a ready-to-use profile — nothing to download or paste |
| ⏱️ **Trial countdown** | Every generated config shows the time left (`Trial · 6d 23h left`, default 7 days — one line in `config/app.json` makes it 30 days, 90 days or unlimited), and connecting is blocked once it expires until a new one is created |
| 📡 **Live updates from GitHub** | `config/app.json` controls the announcement, trial length, free server list, whether connecting is allowed and the minimum app version — edit it on github.com and every install picks it up (see [docs/LIVE-UPDATES.md](docs/LIVE-UPDATES.md)) |
| 🔒 **No config, no tunnel** | Without a config the connect button opens the "Create new config" sheet instead of pretending to connect |
| 💬 **Contact the developer** | Settings → Developer → tap the number to open a WhatsApp chat |

## Build it

Requirements: Android Studio (Ladybug or newer) **or** a JDK 17 + Android SDK 36
setup, and an internet connection for the first Gradle sync.

```bash
# Debug APK (installable, package id com.bzu.vpn.debug)
./gradlew :app:assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk

# Release APK (R8/minified, signed with the local debug key — replace before publishing)
./gradlew :app:assembleRelease
# → app/build/outputs/apk/release/app-release.apk

# Install on a connected device
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or let CI do it: every push runs `.github/workflows/build-apk.yml` and uploads
`bzu-vpn-debug` / `bzu-vpn-release` APKs as workflow artifacts.

* **Kotlin** 2.1 · **AGP** 8.10 · **compileSdk** 36 · **minSdk** 24 (Android 7.0+) · **targetSdk** 35
* 100 % Kotlin/Compose UI, no third-party UI or analytics libraries.

## Use it

1. Open the app → **Servers → Add**.
2. Paste a WireGuard config, pick a `.conf`, or add an `https://` link that returns one.
3. Tap the big power button → Android asks for VPN permission → done.
4. Switch servers from the Servers tab (reconnects automatically), refresh
   subscription links, or turn on split tunnelling in Settings.

> **Where do the free servers come from?** From inside the app: tap **CONNECT** (or
> **Create new config**) and it generates one for you — a free Cloudflare WARP
> registration, or a server the developer listed in [`config/app.json`](config/app.json).
> Generated configs carry a trial countdown; create a new one when it runs out.
> You can always import your own `.conf` file, paste text, or add an `https://`
> subscription link instead.
>
> Want to run your own server? Two scripts in this repo produce a real config:
>
> ```bash
> bash scripts/get-warp-config.sh             # free Cloudflare WARP, no server
> sudo bash scripts/setup-wireguard-server.sh # your own VPS
> ```
>
> Details, firewall gotchas and alternatives: **[docs/GET-CONFIGS.md](docs/GET-CONFIGS.md)**.

## Developer

| | |
| --- | --- |
| Name | **Muhammad Taqi** (Taqi Jafri) |
| Reg No | DVM-E-23-27 |
| Contact | [0307 7982214](https://wa.me/923077982214) — tap to open a WhatsApp chat (also in app: Settings → Developer) |
| Institute | Student at FVS BZU Multan |
| Email | [taqijafri398@gmail.com](mailto:taqijafri398@gmail.com) |

Live control of installed apps: **[docs/LIVE-UPDATES.md](docs/LIVE-UPDATES.md)** —
edit [`config/app.json`](config/app.json) on github.com to change the announcement,
the trial length, the free server list, or to force an update. No APK needed.

## Project structure

```
app/src/main/java/com/bzu/vpn/
├── BzuVpnApp.kt              Application: initialises repositories + notification channels
├── MainActivity.kt           Edge-to-edge Compose host, VPN consent + notification permission
├── data/
│   ├── AppPrefs.kt           SharedPreferences storage (servers, settings, excluded apps)
│   ├── ServerRepository.kt   Server list + selection + subscription refresh (StateFlow)
│   ├── SettingsRepository.kt Settings shown in the UI (StateFlow)
│   ├── ServerImporter.kt     Splits text into configs, names them, validates them
│   └── SubscriptionFetcher.kt https download of a config/subscription (20 s timeout)
├── model/ServerProfile.kt    One saved config + endpoint parsing + JSON (de)serialisation
├── util/
│   ├── ConfigTools.kt        Sanitises wg-quick files, validates with WireGuard’s own parser,
│   │                         injects ExcludedApplications for split tunnelling
│   └── Format.kt             Bytes / speed / duration formatting
├── vpn/
│   ├── VpnManager.kt         Single source of truth: connect/disconnect, tunnel state,
│   │                         statistics polling, error mapping, logs
│   ├── WgTunnel.kt           Tunnel implementation expected by the WireGuard backend
│   └── Notifications.kt      Channels + ongoing status notification
├── service/
│   ├── VpnKeepAliveService.kt Foreground service (status notification, Disconnect action)
│   ├── VpnTileService.kt      Quick Settings tile
│   └── BootReceiver.kt        Auto-connect after reboot / update
└── ui/                       Compose UI (dark violet theme, Home / Servers / Settings)
```

### How the tunnel works

1. `MainActivity` calls `VpnService.prepare()`; Android shows the system consent
   dialog the first time.
2. `VpnManager` builds a `com.wireguard.config.Config` (the official parser) from
   your saved text, optionally adding `ExcludedApplications` for split tunnelling.
3. The `GoBackend` from `com.wireguard.android:tunnel` establishes the Android
   `VpnService`, opens the TUN device and runs `wireguard-go` for the actual
   encrypted UDP transport.
4. `VpnKeepAliveService` keeps the process in the foreground and shows the ongoing
   notification; `VpnManager` polls `getStatistics()` once per second for the UI.

## Permissions

| Permission | Why |
| --- | --- |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Establish the tunnel / fetch subscription links |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Keep an active tunnel alive with a notification |
| `POST_NOTIFICATIONS` | Show the ongoing VPN notification (Android 13+) |
| `RECEIVE_BOOT_COMPLETED` | Optional auto-connect after a restart |
| `<queries>` (launcher intent) | List installed apps for the split-tunnel picker — **no** `QUERY_ALL_PACKAGES` |

No VPN consent is ever granted silently: Android always shows the key icon while
the tunnel is up, and only one VPN can be active at a time.

## Roadmap ideas

- QR-code import / export
- Per-server ping (handshake RTT)
- Multiple profiles with auto-fallback to the fastest server
- Per-app *included* mode in addition to excluded mode
- WireGuard key generation inside the app (serverless pairing with wg-easy)

## Credits & licence

* [WireGuard®](https://www.wireguard.com/) — protocol and the official Android
  tunnel library (`com.wireguard.android:tunnel`, Apache-2.0, © WireGuard LLC).
* AndroidX / Jetpack Compose — Apache-2.0, © The Android Open Source Project.
* App code: MIT, see [LICENSE](LICENSE).

WireGuard is a registered trademark of Jason A. Donenfeld. This project is not
affiliated with or endorsed by the WireGuard project.
