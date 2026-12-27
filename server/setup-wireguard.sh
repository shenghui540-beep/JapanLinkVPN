#!/usr/bin/env bash
# JapanLink VPN - minimal WireGuard server bootstrap for Ubuntu 22.04/24.04 or Debian 12.
# Run as root: bash setup-wireguard.sh YOUR_STATIC_PUBLIC_IPV4
set -euo pipefail

PUBLIC_IPV4="${1:-}"
if [[ $EUID -ne 0 ]]; then echo "Run as root: sudo bash $0 YOUR_STATIC_PUBLIC_IPV4" >&2; exit 1; fi
if [[ -z "$PUBLIC_IPV4" ]]; then echo "Usage: $0 YOUR_STATIC_PUBLIC_IPV4" >&2; exit 1; fi
if ! [[ "$PUBLIC_IPV4" =~ ^([0-9]{1,3}\.){3}[0-9]{1,3}$ ]]; then echo "Please provide the server's public IPv4 address." >&2; exit 1; fi
if [[ -e /etc/wireguard/wg0.conf ]]; then echo "Refusing to overwrite /etc/wireguard/wg0.conf" >&2; exit 1; fi

export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get install -y wireguard iptables qrencode

WAN_IF="$(ip -4 route list default | awk '{print $5; exit}')"
if [[ -z "$WAN_IF" ]]; then echo "Could not detect the public network interface." >&2; exit 1; fi

umask 077
mkdir -p /etc/wireguard /root/japanlink
SERVER_PRIVATE="$(wg genkey)"
SERVER_PUBLIC="$(printf '%s' "$SERVER_PRIVATE" | wg pubkey)"
CLIENT_PRIVATE="$(wg genkey)"
CLIENT_PUBLIC="$(printf '%s' "$CLIENT_PRIVATE" | wg pubkey)"

cat > /etc/wireguard/wg0.conf <<CONF
[Interface]
Address = 10.66.66.1/24
ListenPort = 51820
PrivateKey = ${SERVER_PRIVATE}
SaveConfig = false
PostUp = iptables -A FORWARD -i wg0 -j ACCEPT; iptables -A FORWARD -o wg0 -j ACCEPT; iptables -t nat -A POSTROUTING -o ${WAN_IF} -j MASQUERADE
PostDown = iptables -D FORWARD -i wg0 -j ACCEPT; iptables -D FORWARD -o wg0 -j ACCEPT; iptables -t nat -D POSTROUTING -o ${WAN_IF} -j MASQUERADE

[Peer]
# JapanLink Android client 01
PublicKey = ${CLIENT_PUBLIC}
AllowedIPs = 10.66.66.2/32
CONF

cat > /etc/sysctl.d/99-japanlink-wireguard.conf <<'SYSCTL'
net.ipv4.ip_forward=1
SYSCTL
sysctl --system >/dev/null
chmod 600 /etc/wireguard/wg0.conf

cat > /root/japanlink/client-android.conf <<CLIENT
[Interface]
PrivateKey = ${CLIENT_PRIVATE}
Address = 10.66.66.2/32
DNS = 1.1.1.1

[Peer]
PublicKey = ${SERVER_PUBLIC}
Endpoint = ${PUBLIC_IPV4}:51820
AllowedIPs = 0.0.0.0/0
PersistentKeepalive = 25
CLIENT
chmod 600 /root/japanlink/client-android.conf

systemctl enable --now wg-quick@wg0
if command -v ufw >/dev/null 2>&1 && ufw status | grep -q 'Status: active'; then ufw allow 51820/udp; fi

cat <<DONE

JapanLink WireGuard server is configured.
Server public IPv4: ${PUBLIC_IPV4}
WireGuard UDP port: 51820
Client profile: /root/japanlink/client-android.conf

IMPORTANT:
- Also allow inbound UDP 51820 in your VPS provider firewall/security group.
- Retrieve the client profile securely (for example, via SSH/SCP); do not paste its PrivateKey into chat.
- This starter config tunnels IPv4 only. IPv6 leak protection and DNS leak tests must be completed in the Android client before production use.
- Keep the VPS public IPv4 allocation; do not release/recreate the server if you need the same IP.
DONE
