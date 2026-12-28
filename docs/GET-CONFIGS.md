# Getting a real, working WireGuard config

BZU VPN is a **client**. It gives you a WireGuard tunnel, kill switch, split tunnelling,
live speeds — but a VPN needs a *peer* somewhere on the internet, and someone has to run it.

Good news: there are two routes that take about two minutes each, and both are free.

| Route | Cost | What you get | Script in this repo |
| --- | --- | --- | --- |
| **A. Cloudflare WARP** (no server, no card) | Free, unlimited | A standard WireGuard `.conf` that connects immediately. Exits through Cloudflare's network. | [`scripts/get-warp-config.sh`](../scripts/get-warp-config.sh) |
| **B. Your own VPS** (free tiers exist) | €0–5 / month | Your own server: fastest for you, no third party, unlimited devices. | [`scripts/setup-wireguard-server.sh`](../scripts/setup-wireguard-server.sh) |

---

## A. Free WARP config in two commands (no card, no account)

```bash
bash scripts/get-warp-config.sh
```

**You do not download this file from anywhere** — the script creates it, because a
WireGuard config is just a key pair plus an endpoint, and the key pair must be
generated on your device. Nothing to sign up for, no account, no card.

What it does:

1. downloads `wgcf` (MIT, unofficial CLI — <https://github.com/ViRb3/wgcf>),
2. registers an anonymous free WARP device with Cloudflare,
3. writes **`bzu-warp/bzu-vpn-warp.conf`** in the folder you ran it from — the script
   prints the absolute path at the end (`Config file : …`).

### Phone only, no computer (Termux)

1. Install **Termux** (F-Droid or Play Store) and open it.
2. Paste this — it downloads the script and runs it:

```bash
pkg install -y curl
curl -fsSL https://raw.githubusercontent.com/TaqiJafri-398/BZU-VPN-/main/scripts/get-warp-config.sh | bash
```

3. The file is now `~/bzu-warp/bzu-vpn-warp.conf` **on the phone**. Copy it somewhere
   the app's file picker can see, then import it:

```bash
termux-setup-storage        # tap Allow
cp ~/bzu-warp/bzu-vpn-warp.conf /sdcard/Download/
```

4. BZU VPN → **Servers → Add → Choose .conf file → Downloads → bzu-vpn-warp.conf**.

No file picker handy? Print the config instead and paste it:

```bash
bash ~/get-warp-config.sh --print     # or: cat ~/bzu-warp/bzu-vpn-warp.conf
```

select the text between the dotted lines, copy it, then in the app choose
**Add → Paste config → Paste**.

### On a PC instead

Run the script on the PC, then send the resulting `bzu-warp/bzu-vpn-warp.conf` to the
phone — email, WhatsApp to yourself, Google Drive, USB — and open it with
**Choose .conf file**. On Windows use WSL or Git Bash (plain `cmd` has no `bash`), or
download `wgcf_<version>_windows_amd64.exe` from the
[wgcf releases page](https://github.com/ViRb3/wgcf/releases) and run
`wgcf register` then `wgcf generate` — that leaves `wgcf-profile.conf` in the same folder.

**Verify it works:** while connected, open <https://cloudflare.com/cdn-cgi/trace> in the
phone browser — the last line must read `warp=on`.

Notes:

* WARP is free for life and unlimited, but it is not a privacy VPN: traffic exits through
  Cloudflare. It cannot give you a specific country.
* Cloudflare's official app now uses MASQUE (HTTP/3), not WireGuard — this is why a `.conf`
  from `wgcf` is the way to get WARP into a normal WireGuard client.
* If it never handshakes (some ISPs block the endpoint), edit the `Endpoint` line to another
  Cloudflare WARP entry point — `162.159.192.1:2408`, `162.159.193.10:2408`,
  `engage.cloudflareclient.com:2408` — and import again.
* `wgcf-account.toml` is your device identity. Keep it; deleting it means registering a new device.

## B. Your own server (best speed and privacy)

Any cheap/free VM works: Oracle Cloud **Always Free** ARM instance, a €3 Hetzner/Contabo
box, a free-tier Google/AWS VM, or even a Raspberry Pi with port forwarding.

1. Create an Ubuntu 22.04/24.04 VM and open **UDP 51820** in the provider's firewall
   (Oracle: *Networking → VCN → Security Lists → Default → Add Ingress Rule*, source
   `0.0.0.0/0`, UDP, port 51820).
2. Copy the script up and run it as root:

```bash
scp scripts/setup-wireguard-server.sh root@YOUR_SERVER_IP:
ssh root@YOUR_SERVER_IP 'bash setup-wireguard-server.sh'
```

3. It installs WireGuard, writes `/etc/wireguard/wg0.conf` with NAT, enables IP forwarding,
   starts `wg-quick@wg0`, and prints a finished client config at
   `/root/bzu-vpn-clients/phone.conf`.
4. Pull that file down and import it in the app:

```bash
scp root@YOUR_SERVER_IP:/root/bzu-vpn-clients/phone.conf .
```

Add more devices any time:

```bash
sudo bash setup-wireguard-server.sh add-client laptop
wg show                       # peers + last handshake
```

If the app says "Tunnel is up" but no page loads, see the firewall hints the script prints
(cloud security list / Oracle's own iptables rules).

### Prefer a web UI instead of the script?

[wg-easy](https://github.com/wg-easy/wg-easy) gives you a panel with a QR code per client.
Careful: v15 is a rewrite — the `WG_HOST` / `PASSWORD_HASH` variables from every v14 guide no
longer work, and `:latest` may still point at v14. Follow the `docker-compose.yml` in the
official repo, pin a major tag, then use its first-run wizard, download the `.conf`
(or scan the QR with the official WireGuard app) and import the file here.

---

## C. Free trials and subscription links

Many providers and community panels hand out a WireGuard config for free, and some publish a
*subscription link* that returns one or more configs as plain text. In BZU VPN use
**Add → https link**, paste the link, and the app remembers it: **Refresh subscription links**
in the Servers tab re-downloads it when the provider rotates keys.

Rules of thumb:

- The link must start with `https://` (configs contain a private key — never fetch over HTTP).
- Only use servers you are allowed to use. Public panels are often overloaded, log your
  traffic, or vanish. Treat them as a demo, not as privacy.
- Latency wins: pick a server near you (Pakistan → Dubai / Singapore / Frankfurt is usually
  60–140 ms).
- Configs posted on forums are usually dead within days, and if the keys are not yours the
  server operator can watch everything you do.

## D. An existing VPN subscription

If you already pay for a VPN that supports WireGuard (Mullvad, IVPN, AirVPN, Windscribe,
Proton VPN on paid plans…), download the official WireGuard config from their website and
import it. BZU VPN then runs it natively over UDP — no extra app.

---

## Converting another format

- **OpenVPN (.ovpn)** → not supported; WireGuard is a different protocol. Ask the provider for
  a WireGuard config instead.
- **AmneziaWG / obfuscated configs** (`Jc`, `Jmin`, `S1`, `H1` …) → not supported by the
  official WireGuard library; those keys are stripped on import and the tunnel will not
  handshake. Use the standard WireGuard config.
- **Outline / Shadowsocks / V2Ray** → not supported.

## Import checklist

A valid config needs at least:

```
[Interface]
PrivateKey = <your private key>
Address = <an IP inside your server's tunnel subnet, with prefix>
DNS = 1.1.1.1            # optional but recommended

[Peer]
PublicKey = <server public key>
AllowedIPs = 0.0.0.0/0, ::/0
Endpoint = host-or-ip:51820
```

If the app reports *"Invalid configuration: …"*, the message points at the line that the
WireGuard parser rejected. The importer already removes wg-quick-only options (`Table`,
`PostUp`, `PreDown`, `SaveConfig`, `FwMark`, …) and reports them as
"Ignored unsupported options".
