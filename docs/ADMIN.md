# Admin panel — publishing servers for every user

BZU VPN ships with a small developer-only panel inside the app. It exists so that
the app can behave like a normal VPN client for everyone else: **install → tap
connect**, no config file, no import dialog.

There are only two moving parts:

1. `servers/shared.conf` in this repository — a plain text file containing one or
   more WireGuard configs.
2. Every install reads it from
   `https://raw.githubusercontent.com/TaqiJafri-398/BZU-VPN-/main/servers/shared.conf`
   (checked automatically at most every 30 minutes, and on demand from
   **Settings → Free servers for everyone**).

So "publishing" simply means *updating that file*. You can do it from the app, or
from github.com — both end in the same commit.

---

## Opening the panel

**Settings → Developer → Admin panel**.

Sign in with the developer Gmail and password. The email is pre-filled; the
password is compared against a SHA-256 hash compiled into the app (it is never
stored in plain text, and nothing is sent anywhere).

Five wrong attempts lock the form for 30 seconds. Once unlocked, the panel stays
unlocked on that device until you press **Lock panel**.

## Publishing from the app

1. **GitHub token** section: paste a *fine-grained* personal access token and press
   **Save token**. It is stored in this device's app preferences only.
   - github.com → Settings → Developer settings → **Personal access tokens →
     Fine-grained tokens → Generate new token**
   - Repository access → *Only select repositories* → `BZU-VPN-`
   - Permissions → **Contents: Read and write**
   - Expiration: your choice (90 days is a good habit; regenerate when it expires)
2. **Publish a config** section: paste a WireGuard config, or **Load .conf file**.
   Press **Validate** to see how many servers the app found.
3. Press **Publish to all users**. The app commits `servers/shared.conf`, then
   immediately re-syncs its own list.

The first attempt can take a minute to show up for other users — GitHub's raw
CDN caches that file for a short while. The app adds a cache-busting query string
on every check, so "next check" is usually within minutes.

## Publishing from github.com (no token needed)

Open [`servers/shared.conf`](../servers/shared.conf) on github.com → pencil icon →
paste the config → *Commit changes* to `main`. Identical result, and nothing
secret is stored on any device.

## File format

One or more complete WireGuard configs. A `# Name: …` comment gives the entry a
friendly name in the app's server list:

```ini
# Name: Dubai · free
[Interface]
PrivateKey = ...
Address = 172.16.0.2/32
DNS = 1.1.1.1, 1.0.0.1
MTU = 1280

[Peer]
PublicKey = ...
AllowedIPs = 0.0.0.0/0, ::/0
Endpoint = engage.cloudflareclient.com:2408
PersistentKeepalive = 25
```

Repeat the block for more servers. Without a `# Name:` line the entry is called
"BZU Free", "BZU Free #2", …

Getting the config itself: [`docs/GET-CONFIGS.md`](GET-CONFIGS.md) (Cloudflare
WARP via `scripts/get-warp-config.sh` is free and takes a minute; your own VPS via
`scripts/setup-wireguard-server.sh` is faster and private).

## What users can still do

Everything they could before. Shared servers are added next to their own imports;
they can delete the shared ones (they come back on the next sync), switch between
them, or import a private server and select it instead. Shared entries are marked
**Free server** in the Servers tab.

---

## Read this before you publish a config

- **`servers/shared.conf` is public.** Anyone who can read the repository — and
  anyone who installs the app — can extract the private key in it. Publish only a
  config you are willing to share with strangers.
- **Everyone shares one identity on the server.** A Cloudflare WARP config shared
  this way works fine (Cloudflare allows several devices per WARP identity), but
  all traffic of all users is attributed to that one device. For a private server,
  give each person their own peer instead (`sudo bash
  scripts/setup-wireguard-server.sh add-client <name>`).
- **The admin password is only a deterrent.** It lives in the APK as a hash and
  can be brute-forced by someone determined. It protects a convenience feature
  (publishing), not money or accounts. Never reuse that password anywhere else.
- **The GitHub token is a real credential.** Keep it on your own phone only, and
  revoke it on github.com if the device is lost. It can write to this repository
  and nothing else if you scope it as described above.
- **Nothing else is collected.** The app sends no analytics; the only network
  requests are the config download and, for you, the GitHub commit.
