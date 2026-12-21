#!/usr/bin/env bash
# =============================================================================
# IP Rotator - one-shot WireGuard server setup for a fresh Ubuntu/Debian VPS
# (works great on Oracle Cloud "Always Free" or Google Cloud free e2-micro)
#
# Usage (as root):
#   sudo NAME="US Oregon 1" LOCATION="United States" bash setup-wireguard.sh
#
# Optional environment variables:
#   PORT=51820              UDP listen port
#   SERVER_HOST=1.2.3.4     Public IP / hostname of this VPS (auto-detected if omitted)
#   WG_IF=wg0               WireGuard interface name
#   VPN_NET=10.66.66        Internal VPN subnet (server=.1, phone=.2)
#   DNS=1.1.1.1             DNS server handed to the phone
#   FORCE=1                 Overwrite an existing config (regenerates keys!)
#
# At the end the phone config is saved to /root/phone.conf and printed.
# Copy it into the app (Import .conf files) or into app/src/main/assets/servers/
# and rebuild the app.
# =============================================================================
set -euo pipefail

if [[ "${EUID}" -ne 0 ]]; then
  echo "Please run as root (sudo)." >&2
  exit 1
fi

PORT="${PORT:-51820}"
WG_IF="${WG_IF:-wg0}"
VPN_NET="${VPN_NET:-10.66.66}"
NAME="${NAME:-$(hostname)}"
LOCATION="${LOCATION:-Unknown}"
DNS="${DNS:-1.1.1.1}"
FORCE="${FORCE:-0}"
CONF="/etc/wireguard/${WG_IF}.conf"
PHONE_CONF="/root/phone.conf"

if ! command -v apt-get >/dev/null 2>&1; then
  echo "This script supports Debian/Ubuntu (apt-get) only." >&2
  exit 1
fi

if [[ -f "$CONF" && "$FORCE" != "1" ]]; then
  echo "Existing $CONF found. Set FORCE=1 to overwrite (this regenerates all keys)." >&2
  exit 1
fi

echo "==> Installing WireGuard"
export DEBIAN_FRONTEND=noninteractive
apt-get update -y
apt-get install -y wireguard wireguard-tools curl iptables

OUT_IF="$(ip -4 route show default | awk '{print $5; exit}')"
if [[ -z "$OUT_IF" ]]; then
  echo "Could not detect the default network interface." >&2
  exit 1
fi

if [[ -z "${SERVER_HOST:-}" ]]; then
  echo "==> Detecting public IPv4"
  SERVER_HOST="$(curl -4 -fsS --max-time 6 https://api.ipify.org || true)"
fi
if [[ -z "${SERVER_HOST:-}" ]]; then
  echo "Could not detect the public IP. Re-run with SERVER_HOST=<public-ip>." >&2
  exit 1
fi

echo "==> Generating keys"
umask 077
mkdir -p /etc/wireguard/keys
SERVER_PRIV="$(wg genkey)"
SERVER_PUB="$(printf '%s' "$SERVER_PRIV" | wg pubkey)"
CLIENT_PRIV="$(wg genkey)"
CLIENT_PUB="$(printf '%s' "$CLIENT_PRIV" | wg pubkey)"
PSK="$(wg genpsk)"

echo "==> Writing $CONF"
cat > "$CONF" <<EOF
[Interface]
Address = ${VPN_NET}.1/24
ListenPort = ${PORT}
PrivateKey = ${SERVER_PRIV}
# Insert at the top of FORWARD so default REJECT rules (e.g. on Oracle images) don't block VPN traffic.
PostUp = iptables -I FORWARD 1 -i %i -j ACCEPT; iptables -I FORWARD 1 -o %i -j ACCEPT; iptables -t nat -A POSTROUTING -o ${OUT_IF} -j MASQUERADE
PostDown = iptables -D FORWARD -i %i -j ACCEPT; iptables -D FORWARD -o %i -j ACCEPT; iptables -t nat -D POSTROUTING -o ${OUT_IF} -j MASQUERADE

[Peer]
# ip-rotator phone
PublicKey = ${CLIENT_PUB}
PresharedKey = ${PSK}
AllowedIPs = ${VPN_NET}.2/32
EOF
chmod 600 "$CONF"

echo "==> Enabling IPv4 forwarding"
cat > /etc/sysctl.d/99-wireguard-iprotator.conf <<'EOF'
net.ipv4.ip_forward=1
EOF
sysctl -q --system || sysctl -w net.ipv4.ip_forward=1 >/dev/null

echo "==> Allowing UDP ${PORT} in the local firewall"
if command -v ufw >/dev/null 2>&1 && ufw status 2>/dev/null | grep -qi "active"; then
  ufw allow "${PORT}/udp" >/dev/null || true
fi
iptables -C INPUT -p udp --dport "${PORT}" -j ACCEPT 2>/dev/null \
  || iptables -I INPUT 1 -p udp --dport "${PORT}" -j ACCEPT
if command -v netfilter-persistent >/dev/null 2>&1; then
  netfilter-persistent save >/dev/null 2>&1 || true
elif [[ -d /etc/iptables ]]; then
  iptables-save > /etc/iptables/rules.v4 2>/dev/null || true
fi

echo "==> Starting WireGuard"
systemctl enable --now "wg-quick@${WG_IF}"
sleep 1
if ! systemctl is-active --quiet "wg-quick@${WG_IF}"; then
  echo "WireGuard failed to start. Check: journalctl -u wg-quick@${WG_IF} -n 50 --no-pager" >&2
  exit 1
fi

cat > "$PHONE_CONF" <<EOF
# Name: ${NAME}
# Location: ${LOCATION}
[Interface]
PrivateKey = ${CLIENT_PRIV}
Address = ${VPN_NET}.2/32
DNS = ${DNS}

[Peer]
PublicKey = ${SERVER_PUB}
PresharedKey = ${PSK}
Endpoint = ${SERVER_HOST}:${PORT}
AllowedIPs = 0.0.0.0/0
PersistentKeepalive = 25
EOF
chmod 600 "$PHONE_CONF"

cat <<EOF

===============================================================================
 WireGuard is running on ${SERVER_HOST}:${PORT}/udp
 Phone config saved to: ${PHONE_CONF}

 IMPORTANT: also open UDP ${PORT} in your cloud provider's firewall:
   - Oracle Cloud: VCN -> Security Lists (or NSG) -> Add Ingress Rule
                   Source 0.0.0.0/0, IP Protocol UDP, Destination Port ${PORT}
   - Google Cloud: VPC network -> Firewall -> Create rule
                   gcloud compute firewall-rules create allow-wireguard \\
                     --allow udp:${PORT} --source-ranges 0.0.0.0/0
===============================================================================

----- BEGIN PHONE CONFIG (copy everything between the lines) -----
EOF
cat "$PHONE_CONF"
echo "----- END PHONE CONFIG -----"
