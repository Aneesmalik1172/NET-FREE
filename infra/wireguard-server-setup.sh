#!/usr/bin/env bash
# NET FAST — Production WireGuard VPN Node Deployment Script (Ubuntu 22.04/24.04)
# Owner: ANEES MALIK
set -euo pipefail

WG_INTERFACE="${WG_INTERFACE:-wg0}"
WG_PORT="${WG_PORT:-51820}"
WG_SUBNET="${WG_SUBNET:-10.66.0.1/16}"
WAN_IFACE="${WAN_IFACE:-$(ip route show default | awk '/default/ {print $5; exit}')}"

echo "[1/5] Installing WireGuard and firewall packages..."
apt-get update -y
apt-get install -y wireguard wireguard-tools iptables ufw qrencode nodejs

echo "[2/5] Enabling IPv4 & IPv6 packet forwarding..."
cat <<EOF > /etc/sysctl.d/99-netfast-wireguard.conf
net.ipv4.ip_forward=1
net.ipv6.conf.all.forwarding=1
EOF
sysctl --system

echo "[3/5] Generating server WireGuard keypair in /etc/wireguard (0600 permissions)..."
umask 077
mkdir -p /etc/wireguard
if [ ! -f /etc/wireguard/server_private.key ]; then
  wg genkey | tee /etc/wireguard/server_private.key | wg pubkey > /etc/wireguard/server_public.key
fi
SERVER_PRIV_KEY="$(cat /etc/wireguard/server_private.key)"
SERVER_PUB_KEY="$(cat /etc/wireguard/server_public.key)"

echo "[4/5] Writing /etc/wireguard/${WG_INTERFACE}.conf..."
cat <<EOF > "/etc/wireguard/${WG_INTERFACE}.conf"
[Interface]
Address = ${WG_SUBNET}
ListenPort = ${WG_PORT}
PrivateKey = ${SERVER_PRIV_KEY}
MTU = 1420
PostUp = iptables -A FORWARD -i %i -j ACCEPT; iptables -t nat -A POSTROUTING -o ${WAN_IFACE} -j MASQUERADE
PostDown = iptables -D FORWARD -i %i -j ACCEPT; iptables -t nat -D POSTROUTING -o ${WAN_IFACE} -j MASQUERADE
EOF

echo "[5/5] Configuring UFW & enabling wg-quick@${WG_INTERFACE}..."
ufw allow "${WG_PORT}/udp"
ufw allow 22/tcp
systemctl enable "wg-quick@${WG_INTERFACE}"
systemctl restart "wg-quick@${WG_INTERFACE}"

echo "============================================================"
echo "NET FAST WireGuard Node Ready!"
echo "Endpoint Port : ${WG_PORT}"
echo "Server PubKey : ${SERVER_PUB_KEY}"
echo "Enter this Endpoint Host, Port, and Server Public Key in the"
echo "NET FAST Owner Admin Panel -> Server Management."
echo "NEVER copy server_private.key into the Android app!"
echo "============================================================"
