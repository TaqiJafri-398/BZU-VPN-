#!/usr/bin/env bash
#
# setup-wireguard-server.sh — turn a fresh Ubuntu/Debian VPS into a WireGuard
# server and print client config files for BZU VPN.
#
# Usage (as root on the server):
#   bash setup-wireguard-server.sh                 # install + create first client "phone"
#   bash setup-wireguard-server.sh add-client tv   # add another client later
#   bash setup-wireguard-server.sh show            # peers + handshakes
#
# After it finishes you get /root/bzu-vpn-clients/phone.conf — copy that file to
# your phone and import it in BZU VPN (Servers → Add → Choose .conf file).
#
set -euo pipefail

WG_DIR=/etc/wireguard
IFACE=wg0
PORT="${WG_PORT:-51820}"
NET4=10.66.66
NET6="fd42:42:42::"
CLIENT_DIR=/root/bzu-vpn-clients

info() { printf '\033[1;35m==>\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m!!\033[0m %s\n' "$*"; }
die()  { printf '\033[1;31mxx\033[0m %s\n' "$*" >&2; exit 1; }

require_root() {
  [ "$(id -u)" -eq 0 ] || die "Run this with sudo: sudo bash $0 $*"
}

install_packages() {
  command -v apt-get >/dev/null 2>&1 || die "This script targets Debian/Ubuntu (apt-get not found)."
  info "Installing wireguard-tools and iptables"
  export DEBIAN_FRONTEND=noninteractive
  apt-get update -qq
  apt-get install -y -qq wireguard wireguard-tools iptables curl >/dev/null
}

detect_iface() {
  local dev
  dev="$(ip -4 route show default 2>/dev/null | awk '{print $5; exit}')"
  [ -n "$dev" ] || die "Could not detect the default network interface."
  printf '%s' "$dev"
}

detect_public_ip() {
  local ip
  ip="$(curl -4 -fsS --max-time 8 https://api.ipify.org 2>/dev/null || true)"
  [ -n "$ip" ] || ip="$(curl -4 -fsS --max-time 8 https://ifconfig.me 2>/dev/null || true)"
  printf '%s' "${ip:-YOUR_SERVER_IP}"
}

has_ipv6() {
  local addrs
  addrs="$(ip -6 addr show dev "$1" scope global 2>/dev/null || true)"
  [ -n "$addrs" ]
}

enable_forwarding() {
  info "Enabling IPv4 forwarding permanently"
  printf 'net.ipv4.ip_forward=1\n' >/etc/sysctl.d/99-wireguard.conf
  sysctl -q --system
}

open_firewall() {
  command -v ufw >/dev/null 2>&1 || return 0
  local state
  state="$(ufw status 2>/dev/null || true)"
  if [[ "$state" == *"Status: active"* ]]; then
    info "Allowing UDP/$PORT through ufw"
    ufw allow "$PORT"/udp >/dev/null
  fi
}

write_server_config() {
  local dev="$1" v6="$2" priv
  mkdir -p "$WG_DIR"
  chmod 700 "$WG_DIR"

  if [ -f "$WG_DIR/$IFACE.conf" ]; then
    warn "Keeping the existing $WG_DIR/$IFACE.conf"
    return
  fi

  priv="$(wg genkey)"
  printf '%s\n' "$priv" >"$WG_DIR/$IFACE.key"
  chmod 600 "$WG_DIR/$IFACE.key"
  printf '%s' "$priv" | wg pubkey >"$WG_DIR/$IFACE.pub"

  local address="${NET4}.1/24"
  local post_up="sysctl -q -w net.ipv4.ip_forward=1; iptables -A FORWARD -i %i -j ACCEPT; iptables -A FORWARD -o %i -j ACCEPT; iptables -t nat -A POSTROUTING -o ${dev} -j MASQUERADE"
  local post_down="iptables -D FORWARD -i %i -j ACCEPT; iptables -D FORWARD -o %i -j ACCEPT; iptables -t nat -D POSTROUTING -o ${dev} -j MASQUERADE"

  if [ "$v6" = "1" ]; then
    address="${address}, ${NET6}1/64"
    post_up="${post_up}; ip6tables -A FORWARD -i %i -j ACCEPT; ip6tables -A FORWARD -o %i -j ACCEPT; ip6tables -t nat -A POSTROUTING -o ${dev} -j MASQUERADE"
    post_down="${post_down}; ip6tables -D FORWARD -i %i -j ACCEPT; ip6tables -D FORWARD -o %i -j ACCEPT; ip6tables -t nat -D POSTROUTING -o ${dev} -j MASQUERADE"
  fi

  umask 077
  cat >"$WG_DIR/$IFACE.conf" <<EOF
[Interface]
Address = ${address}
ListenPort = ${PORT}
PrivateKey = ${priv}
PostUp = ${post_up}
PostDown = ${post_down}
EOF
  chmod 600 "$WG_DIR/$IFACE.conf"
  info "Wrote $WG_DIR/$IFACE.conf (NAT via $dev, IPv6: $([ "$v6" = "1" ] && echo yes || echo no))"
}

start_service() {
  info "Starting wg-quick@$IFACE"
  systemctl enable "wg-quick@$IFACE" >/dev/null 2>&1 || true
  systemctl restart "wg-quick@$IFACE"
  sleep 1
  if ! systemctl is-active --quiet "wg-quick@$IFACE"; then
    warn "Service failed to start. Recent log lines:"
    journalctl -u "wg-quick@$IFACE" -n 25 --no-pager || true
    die "Fix the error above (usually a missing iptables/ip6tables) and re-run."
  fi
}

next_client_id() {
  local file="$WG_DIR/$IFACE.conf" last
  last="$(grep -oE "${NET4//./\\.}\.[0-9]+" "$file" | sed "s|^${NET4}\.||" | sort -n | tail -n1)"
  last="${last:-1}"
  [ "$last" -lt 254 ] || die "No free addresses left in ${NET4}.0/24"
  printf '%s' "$((last + 1))"
}

add_client() {
  local name="${1:-phone}"
  [[ "$name" =~ ^[A-Za-z0-9_-]{1,32}$ ]] || die "Client name may only use letters, digits, - and _"

  [ -f "$WG_DIR/$IFACE.conf" ] || die "Server not configured yet — run this script without arguments first."

  local id cpriv cpub psk spub v6=0 endpoint
  id="$(next_client_id)"

  cpriv="$(wg genkey)"
  cpub="$(printf '%s' "$cpriv" | wg pubkey)"
  psk="$(wg genpsk)"
  spub=""
  [ -f "$WG_DIR/$IFACE.pub" ] && spub="$(cat "$WG_DIR/$IFACE.pub")"
  if [ -z "$spub" ]; then spub="$(wg show "$IFACE" public-key 2>/dev/null || true)"; fi
  [ -n "$spub" ] || die "Server public key missing. Re-run the script without arguments."

  if grep -q "${NET6}1/64" "$WG_DIR/$IFACE.conf"; then v6=1; fi

  local peer_file="$WG_DIR/$IFACE.conf"
  umask 077
  {
    printf '\n[Peer]\n'
    printf '# bzu-vpn client: %s\n' "$name"
    printf 'PublicKey = %s\n' "$cpub"
    printf 'PresharedKey = %s\n' "$psk"
    if [ "$v6" = "1" ]; then
      printf 'AllowedIPs = %s.%s/32, %s%s/128\n' "$NET4" "$id" "$NET6" "$id"
    else
      printf 'AllowedIPs = %s.%s/32\n' "$NET4" "$id"
    fi
  } >>"$peer_file"

  if ! wg syncconf "$IFACE" <(wg-quick strip "$IFACE") >/dev/null 2>&1; then
    warn "Could not hot-reload $IFACE — restarting the service instead"
    systemctl restart "wg-quick@$IFACE" || die "Failed to restart wg-quick@$IFACE"
  fi

  mkdir -p "$CLIENT_DIR"
  chmod 700 "$CLIENT_DIR"

  endpoint="$(detect_public_ip)"
  local out="$CLIENT_DIR/$name.conf"

  if [ "$v6" = "1" ]; then
    cat >"$out" <<EOF
[Interface]
PrivateKey = ${cpriv}
Address = ${NET4}.${id}/32, ${NET6}${id}/128
DNS = 1.1.1.1, 1.0.0.1
MTU = 1420

[Peer]
PublicKey = ${spub}
PresharedKey = ${psk}
AllowedIPs = 0.0.0.0/0, ::/0
Endpoint = ${endpoint}:${PORT}
PersistentKeepalive = 25
EOF
  else
    cat >"$out" <<EOF
[Interface]
PrivateKey = ${cpriv}
Address = ${NET4}.${id}/32
DNS = 1.1.1.1, 1.0.0.1
MTU = 1420

[Peer]
PublicKey = ${spub}
PresharedKey = ${psk}
AllowedIPs = 0.0.0.0/0
Endpoint = ${endpoint}:${PORT}
PersistentKeepalive = 25
EOF
  fi
  chmod 600 "$out"

  local done_line
  done_line="$(printf '\033[1;32m✓ Client %s created\033[0m' "$name")"

  cat <<EOF

${done_line}

  Config file : ${out}
  Endpoint    : ${endpoint}:${PORT} (UDP)

Get it onto the phone
  • from your computer:  scp root@${endpoint}:${out} .
  • or print it and copy the text:  cat ${out}

Then: BZU VPN → Servers → Add → "Choose .conf file" → Add → tap the power button.

If it connects but nothing loads, check the cloud firewall
  • Oracle Cloud: Networking → VCN → Security Lists → Default → Add Ingress Rule
    (source 0.0.0.0/0, UDP, destination port ${PORT}). Oracle's images also ship
    with iptables rules; if ufw is not in use, allow the port with:
      iptables -I INPUT -p udp --dport ${PORT} -j ACCEPT && netfilter-persistent save
  • AWS / GCP / Hetzner: open UDP ${PORT} in the Security Group / Firewall panel.

Handy commands on the server
  wg show                          # peers + last handshake
  systemctl status wg-quick@${IFACE}
  bash $0 add-client <name>        # another device
EOF
}

show_state() {
  require_root
  [ -f "$WG_DIR/$IFACE.conf" ] || die "No server config yet."
  wg show
  echo
  info "Client configs in $CLIENT_DIR:"
  ls -1 "$CLIENT_DIR" 2>/dev/null || echo "  (none)"
}

do_setup() {
  require_root "$@"
  install_packages
  local dev v6
  dev="$(detect_iface)"
  v6=0; has_ipv6 "$dev" && v6=1
  info "Public interface: $dev"
  write_server_config "$dev" "$v6"
  enable_forwarding
  open_firewall
  start_service
  add_client "${CLIENT_NAME:-phone}"
}

main() {
  local cmd="${1:-setup}"
  shift || true
  case "$cmd" in
    setup)      do_setup "$@" ;;
    add-client) require_root "$@"; add_client "${1:-phone}" ;;
    show)       show_state ;;
    *)          die "Usage: sudo bash $0 [setup|add-client <name>|show]" ;;
  esac
}

main "$@"
