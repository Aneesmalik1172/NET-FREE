// NET FAST — WireGuard Node Peer Provisioning Agent
// Run behind HTTPS (Caddy/Nginx + TLS) on the VPN server and configure its
// managementApiUrl & managementApiToken in Firestore vpn_server_secrets/{serverId}.
const http = require("node:http");
const { execFileSync } = require("node:child_process");
const crypto = require("node:crypto");

const PORT = parseInt(process.env.AGENT_PORT || "8443", 10);
const API_TOKEN = process.env.WG_AGENT_TOKEN || "";
const WG_INTERFACE = process.env.WG_INTERFACE || "wg0";

if (!API_TOKEN) {
  console.error("FATAL: WG_AGENT_TOKEN must be set before starting wg-peer-agent.");
  process.exit(1);
}

let nextOctet = 10;

function isValidWgKey(key) {
  return typeof key === "string" && /^[A-Za-z0-9+/]{42,43}=$/.test(key);
}

const server = http.createServer((req, res) => {
  if (req.url === "/health" && req.method === "GET") {
    res.writeHead(200, { "Content-Type": "application/json" });
    res.end(JSON.stringify({ ok: true, interface: WG_INTERFACE }));
    return;
  }

  const auth = req.headers.authorization || "";
  const expected = `Bearer ${API_TOKEN}`;
  const validAuth =
    auth.length === expected.length &&
    crypto.timingSafeEqual(Buffer.from(auth), Buffer.from(expected));
  if (!validAuth) {
    res.writeHead(401, { "Content-Type": "application/json" });
    res.end(JSON.stringify({ ok: false, error: "Unauthorized" }));
    return;
  }

  if (req.url === "/peers" && req.method === "POST") {
    let body = "";
    req.on("data", (chunk) => (body += chunk));
    req.on("end", () => {
      try {
        const { clientPublicKey } = JSON.parse(body || "{}");
        if (!isValidWgKey(clientPublicKey)) {
          res.writeHead(400, { "Content-Type": "application/json" });
          res.end(JSON.stringify({ ok: false, error: "Invalid WireGuard public key" }));
          return;
        }
        const hostId = (nextOctet++ % 240) + 10;
        const subnetId = Math.floor(nextOctet / 240) % 240;
        const clientAddressCidr = `10.66.${subnetId}.${hostId}/32`;

        execFileSync("wg", ["set", WG_INTERFACE, "peer", clientPublicKey, "allowed-ips", clientAddressCidr]);
        res.writeHead(200, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ ok: true, clientAddressCidr }));
      } catch (err) {
        res.writeHead(500, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ ok: false, error: String(err) }));
      }
    });
    return;
  }

  res.writeHead(404, { "Content-Type": "application/json" });
  res.end(JSON.stringify({ ok: false, error: "Not found" }));
});

server.listen(PORT, "127.0.0.1", () => {
  console.log(`NET FAST WireGuard Peer Agent listening on 127.0.0.1:${PORT}`);
});
