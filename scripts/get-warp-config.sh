#!/usr/bin/env bash
#
# get-warp-config.sh — produces a REAL, working WireGuard config file for free,
# without owning a server.
#
# It registers an anonymous Cloudflare WARP device with `wgcf` (MIT, unofficial,
# not affiliated with Cloudflare) and writes a standard wg-quick profile that
# BZU VPN can import directly.
#
# Usage:
#   bash scripts/get-warp-config.sh [output-dir]
#
# Works on Linux and macOS (x86_64 / arm64 / armv7). On Android you can run the
# same commands inside Termux — the finished .conf then sits on your phone and
# can be imported straight away.
#
set -euo pipefail

OUT_DIR="${1:-$PWD/bzu-warp}"
mkdir -p "$OUT_DIR"
cd "$OUT_DIR"

info() { printf '\033[1;35m==>\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m!!\033[0m %s\n' "$*"; }
die()  { printf '\033[1;31mxx\033[0m %s\n' "$*" >&2; exit 1; }

command -v curl >/dev/null 2>&1 || die "curl is required (apt install curl / brew install curl)."

case "$(uname -s)" in
  Linux)  os=linux ;;
  Darwin) os=darwin ;;
  *) die "Unsupported OS '$(uname -s)'. Run this on Linux, macOS, or Termux on Android." ;;
esac

case "$(uname -m)" in
  x86_64|amd64)  arch=amd64 ;;
  aarch64|arm64) arch=arm64 ;;
  armv7l|armv7)  arch=armv7 ;;
  i386|i686)     arch=386 ;;
  *) die "Unsupported CPU architecture '$(uname -m)'." ;;
esac

# ---------------------------------------------------------------- get wgcf
if command -v wgcf >/dev/null 2>&1; then
  WGCF="$(command -v wgcf)"
  info "Using wgcf from $WGCF"
elif [ -x ./wgcf ]; then
  WGCF="$PWD/wgcf"
  info "Using ./wgcf"
else
  info "Looking up the latest wgcf release for ${os}/${arch}"
  url="$(curl -fsSL https://api.github.com/repos/ViRb3/wgcf/releases/latest \
        | grep -o '"browser_download_url"[[:space:]]*:[[:space:]]*"[^"]*"' \
        | sed 's/.*"\(https[^"]*\)"/\1/' \
        | grep -E "_${os}_${arch}(\.exe)?$" \
        | head -n1 || true)"
  [ -n "${url:-}" ] || die "Could not find a wgcf build for ${os}/${arch}. See https://github.com/ViRb3/wgcf/releases"
  info "Downloading $(basename "$url")"
  curl -fL --progress-bar -o wgcf "$url"
  chmod +x wgcf
  WGCF="$PWD/wgcf"
fi

# ---------------------------------------------------------------- register
if [ -f wgcf-account.toml ]; then
  info "Re-using the existing WARP account in $OUT_DIR/wgcf-account.toml"
else
  info "Registering a free, anonymous WARP device with Cloudflare"
  if ! printf 'y\n' | "$WGCF" register >/dev/null 2>&1; then
    "$WGCF" register || die "Registration failed. Try again in a minute, or see https://github.com/ViRb3/wgcf"
  fi
  [ -f wgcf-account.toml ] || die "Registration did not produce wgcf-account.toml"
fi

# ---------------------------------------------------------------- generate
info "Generating the WireGuard profile"
"$WGCF" generate --keepalive >/dev/null 2>&1 || "$WGCF" generate >/dev/null

[ -f wgcf-profile.conf ] || die "wgcf did not produce wgcf-profile.conf"
cp wgcf-profile.conf bzu-vpn-warp.conf
chmod 600 bzu-vpn-warp.conf wgcf-account.toml

endpoint="$(awk -F'=' 'tolower($1) ~ /endpoint/ {gsub(/ /,"",$2); print $2}' wgcf-profile.conf | head -n1)"

cat <<EOF

$(printf '\033[1;32m✓ Done\033[0m')

  Config file : $OUT_DIR/bzu-vpn-warp.conf
  Endpoint    : ${endpoint:-see the file}
  Account key : $OUT_DIR/wgcf-account.toml   (keep it — it is your device identity)

Next steps
  1. Get the .conf onto your phone (any of these):
       • email / WhatsApp / Google Drive it to yourself, or
       • run this script inside Termux on the phone, or
       • open the file and copy all of its text.
  2. In BZU VPN: Servers → Add → "Choose .conf file" (or paste the text) → Add.
  3. Tap the power button and accept Android's VPN permission.
  4. Check it works: open https://cloudflare.com/cdn-cgi/trace on the phone while
     connected — the last line must say "warp=on".

Notes
  • Free WARP is unlimited and has no account/password, but it exits through
    Cloudflare's network (Cloudflare can see your destinations). It does not let
    you pick a country and it is not a replacement for a private server.
  • If it never connects, your ISP may block the endpoint: open the .conf, change
    the Endpoint line to 162.159.192.1:2408 (or 162.159.193.10:2408) and import it
    again — those are other Cloudflare WARP entry points.
  • To remove the device later, just delete this folder; nothing else is stored.
EOF
