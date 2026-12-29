# Live updates — change the app from GitHub, no new APK

Everything the app can be told at runtime lives in **one file** in this
repository:

```
config/app.json
```

Every install downloads it (at most every 15 minutes, and whenever the user taps
**Settings → Live updates → Check for updates**), caches the last good copy for
offline use, and applies it immediately. To change something for all users you
edit that file on github.com and commit to `main` — that's it.

URL the app reads:
`https://raw.githubusercontent.com/TaqiJafri-398/BZU-VPN-/main/config/app.json`

---

## The fields

```json
{
  "schema": 1,
  "announcement": "Welcome to BZU VPN! Tap CONNECT and the app will create your free WireGuard config.",
  "trialHours": 168,
  "allowWarp": true,
  "allowFreeList": true,
  "requireConfig": true,
  "minVersionCode": 0,
  "updateUrl": "https://github.com/TaqiJafri-398/BZU-VPN-/releases/latest",
  "freeServers": []
}
```

| Field | What it does |
| --- | --- |
| `announcement` | Message shown in a card on the home screen. Empty string hides it. Use it for news, maintenance warnings, "new server added", offers… |
| `trialHours` | How long a config created in the app stays valid. `168` = **7 days** (current default), `720` = 30 days, `2160` = 90 days, `8760` = 1 year, `0` = never expires. The app shows a live countdown and refuses to connect once it runs out. Changing this value **extends the configs already on users' devices** (it never shortens one that is already running), so nobody has to create a new config just because you tuned the policy. |
| `allowWarp` | `true` → the one-tap **Cloudflare WARP** generator is offered. Set `false` to force users onto your own servers (or during a Cloudflare outage). |
| `allowFreeList` | `true` → the generator offers the servers from `freeServers`. |
| `requireConfig` | `true` → the tunnel cannot start until the user has created (or imported) a config. Tapping connect opens the "Create new config" sheet. |
| `minVersionCode` | If an installed app has a lower `versionCode`, it shows an "Update required" dialog and refuses to connect. Current versionCode is in `app/build.gradle.kts` (3 for v1.2.0). Set `0` to disable. |
| `updateUrl` | Where the update dialog sends people. A GitHub release page is fine. |
| `freeServers` | List of `{"name": "...", "config": "..."}` objects. The generator hands one of these out (with `trialHours` applied) when the user picks *WireGuard server*. |

Changes are picked up on the next check. GitHub's raw CDN caches files for a few
minutes; the app appends a cache-busting timestamp to every request, so in
practice a user sees the change the next time they open the app.

## Adding a free WireGuard server

Put the whole config in the `config` string. Newlines must be escaped as `\n`,
which is what any JSON encoder does automatically. Example (valid JSON — the
`config` value is one long string):

```json
"freeServers": [
  {
    "name": "Dubai · free",
    "config": "[Interface]\nPrivateKey = <client private key>\nAddress = 10.66.66.2/32\nDNS = 1.1.1.1, 1.0.0.1\nMTU = 1420\n\n[Peer]\nPublicKey = <server public key>\nAllowedIPs = 0.0.0.0/0, ::/0\nEndpoint = 203.0.113.10:51820\nPersistentKeepalive = 25\n"
  }
]
```

Need a server to put there? `sudo bash scripts/setup-wireguard-server.sh add-client phone`
on your VPS prints a ready config (see [GET-CONFIGS.md](GET-CONFIGS.md)).

> **This file is public.** Anyone can read `freeServers`, so treat every config in
> it as shared with the whole world: the private key is visible, and all users
> appear as one peer on that server. For a genuinely private setup, hand out
> individual configs instead and leave `freeServers` empty.

## Recipes

**Tell everyone about a new server**
```json
"announcement": "New Dubai server added — tap Create config to try it!"
```

**Make trials longer or shorter**
```json
"trialHours": 720     // 30 days
"trialHours": 2160    // 90 days
"trialHours": 0       // never expires
```

**Force an update after a bad release**
```json
"minVersionCode": 4
```

**Turn off the WARP generator temporarily**
```json
"allowWarp": false
```

**Hand out your own server instead of WARP**
```json
"allowWarp": false,
"freeServers": [ { "name": "Pakistan · free", "config": "…" } ]
```

## What can *not* be changed remotely

UI code, colours, the tunnel implementation itself — those still need a new APK.
The file controls policy and content: announcements, trial length, which servers
are offered, whether connecting is allowed, and whether users must update.

## How the generator works

* **Cloudflare WARP**: the app generates a Curve25519 key pair on the device,
  registers an anonymous free WARP device with Cloudflare's public API, and builds
  the WireGuard profile from the response (address, peer key, endpoint). Same
  flow as wgcf and <https://lanrat.github.io/wireguard-warp-generator/> — only
  performed by the phone instead of a browser.
* **WireGuard server**: takes one entry from `freeServers`, validates it with the
  same importer the `.conf` picker uses, and stamps the trial expiry on it.

Both paths end up as a normal `ServerProfile`, so the user can delete it, keep
several, or import their own `.conf` alongside.
