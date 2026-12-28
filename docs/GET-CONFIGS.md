# Getting a WireGuard config (free, fast, and yours)

BZU VPN is a **client**. It gives you a WireGuard tunnel, a kill switch, split
tunnelling, live speed and data counters — but a VPN needs a *peer* somewhere on
the internet. That peer is a server, and someone has to run it.

This page is the honest version of "free forever servers": there is no list of
keys that stays valid forever inside an APK, and sharing somebody else's keys is
both insecure and usually against their terms. Here is what actually works.

---

## 1. Your own server (recommended — free tiers exist, fastest and most private)

You need nothing more than a small VPS and five minutes.

**Free / very cheap options**

| Option | Notes |
| --- | --- |
| Oracle Cloud "Always Free" ARM VM | 4 cores / 24 GB RAM free, needs a card for verification |
| Google Cloud / AWS free trial | 1 small VM for 90 days / 12 months |
| Fly.io, Railway, Hetzner, Contabo, RackNerd | €3–5/month, faster than most free VPNs |
| A Raspberry Pi at home + port forward | Works if your ISP gives you a real IP |

**Turn it into a WireGuard server**

```bash
# Ubuntu / Debian, one-liner web panel
curl -L https://github.com/wg-easy/wg-easy | bash
# then open http://YOUR_SERVER_IP:51821 and create a client
```

or the plain way:

```bash
sudo apt install wireguard
wg genkey | tee privatekey | wg pubkey > publickey
# write /etc/wireguard/wg0.conf, then:
sudo systemctl enable --now wg-quick@wg0
```

In the panel (or in the client file it prints) press **Download** and import the
`.conf` into BZU VPN: **Servers → Add → Choose .conf file**.

## 2. Free trials and public panels

Many providers and community panels hand out a WireGuard config for free, and
some publish a *subscription link* that returns one or more configs as plain
text. In BZU VPN use **Add → https link**, paste the link, and the app remembers
it: the **Refresh subscription links** button in the Servers tab re-downloads it
whenever the provider rotates keys.

Rules of thumb:

- The link must start with `https://` (configs contain a private key — never
  fetch them over plain HTTP).
- Only use servers you are allowed to use. Public panels are often overloaded,
  log your traffic, or disappear. Treat them as a demo, not as privacy.
- Latency wins: pick a server physically near you (Pakistan → Dubai/Singapore/
  Frankfurt is usually 60–140 ms).

## 3. An existing VPN subscription

If you already pay for a VPN that supports WireGuard (Mullvad, IVPN, AirVPN,
Proton VPN via WireGuard configs, Windscribe, …), download the official config
from their website and import it. BZU VPN then runs it natively over UDP — no
extra app, no subscription fee from us.

---

## Converting another format

- **OpenVPN (.ovpn)** → not supported; WireGuard is a different protocol. Ask the
  provider for a WireGuard config instead.
- **AmneziaWG / obfuscated configs** (`Jc`, `Jmin`, `S1`, `H1` …) → not
  supported by the official WireGuard library; those extra keys are stripped on
  import and the tunnel will not handshake. Use the standard WireGuard config.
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

If the app reports *"Invalid configuration: …"*, the message points at the line
that the WireGuard parser rejected. The importer already removes wg-quick-only
options (`Table`, `PostUp`, `PreDown`, `SaveConfig`, `FwMark`, …) and reports
them as "Ignored unsupported options".
