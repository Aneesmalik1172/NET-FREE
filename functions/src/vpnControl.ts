import { FieldValue, Timestamp } from "firebase-admin/firestore";
import { db } from "./firebase";
import { recordAuditLog } from "./adminAuth";

export interface VpnServerInput {
  serverId?: string;
  name: string;
  countryCode: string;
  city: string;
  tier: "FREE" | "PREMIUM";
  serverType: "STANDARD" | "GAMING_OPTIMIZED" | "PUBG_LOW_LATENCY";
  enabled: boolean;
  configured: boolean;
  endpointHost: string;
  endpointPort: number;
  wireguardPublicKey: string;
  dnsPrimary: string;
  dnsSecondary: string;
  allowedIps: string;
  healthStatus: "NOT_CONFIGURED" | "ONLINE" | "DEGRADED" | "OFFLINE";
  managementApiUrl?: string;
  managementApiToken?: string;
  presharedKey?: string;
}

export async function upsertVpnServer(actorUid: string, input: VpnServerInput): Promise<string> {
  const id =
    input.serverId && /^[a-zA-Z0-9_\-]{1,64}$/.test(input.serverId)
      ? input.serverId
      : `srv_${input.countryCode.toLowerCase()}_${Date.now()}`;

  const isConfigured = Boolean(input.configured && input.endpointHost.trim() && input.wireguardPublicKey.trim());
  const docRef = db.collection("vpn_servers").doc(id);
  const existing = await docRef.get();

  const publicPayload = {
    name: input.name.trim().slice(0, 80),
    countryCode: input.countryCode.trim().toUpperCase().slice(0, 4),
    city: input.city.trim().slice(0, 60),
    tier: input.tier === "PREMIUM" ? "PREMIUM" : "FREE",
    serverType: input.serverType,
    enabled: Boolean(input.enabled),
    configured: isConfigured,
    endpointHost: input.endpointHost.trim().slice(0, 128),
    endpointPort: Math.min(65535, Math.max(1, Number(input.endpointPort || 51820))),
    wireguardPublicKey: input.wireguardPublicKey.trim().slice(0, 64),
    dnsPrimary: input.dnsPrimary.trim() || "1.1.1.1",
    dnsSecondary: input.dnsSecondary.trim() || "1.0.0.1",
    allowedIps: input.allowedIps.trim() || "0.0.0.0/0, ::/0",
    healthStatus: isConfigured ? input.healthStatus : "NOT_CONFIGURED",
    createdAt: existing.exists ? existing.data()!.createdAt : FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  };

  await docRef.set(publicPayload);

  if (input.managementApiUrl !== undefined || input.managementApiToken !== undefined || input.presharedKey !== undefined) {
    await db.collection("vpn_server_secrets").doc(id).set(
      {
        serverId: id,
        managementApiUrl: (input.managementApiUrl || "").trim(),
        managementApiToken: (input.managementApiToken || "").trim(),
        presharedKey: (input.presharedKey || "").trim(),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
  }

  await recordAuditLog(actorUid, "MANAGE_VPN_SERVER", id, `Saved server ${publicPayload.name} (${publicPayload.tier})`);
  return id;
}

export async function provisionVpnPeerSession(
  authUid: string,
  serverId: string,
  clientPublicKey: string
): Promise<{
  configured: boolean;
  endpoint: string;
  serverPublicKey: string;
  clientAddressCidr: string;
  dnsServers: string[];
  allowedIps: string;
  presharedKey?: string;
}> {
  if (!/^[a-zA-Z0-9_\-]{1,64}$/.test(serverId)) {
    throw new Error("INVALID_ARGUMENT: Invalid server ID.");
  }
  if (!clientPublicKey || clientPublicKey.length < 32 || clientPublicKey.length > 64) {
    throw new Error("INVALID_ARGUMENT: Valid WireGuard client public key is required.");
  }

  const [userSnap, serverSnap] = await Promise.all([
    db.collection("users").doc(authUid).get(),
    db.collection("vpn_servers").doc(serverId).get(),
  ]);

  if (!serverSnap.exists) {
    throw new Error("SERVER_NOT_FOUND: VPN server does not exist.");
  }
  const server = serverSnap.data()!;
  if (!server.enabled) {
    throw new Error("SERVER_DISABLED: This server is currently disabled.");
  }
  if (!server.configured || !server.endpointHost || !server.wireguardPublicKey) {
    return {
      configured: false,
      endpoint: "",
      serverPublicKey: "",
      clientAddressCidr: "",
      dnsServers: [],
      allowedIps: "",
    };
  }

  if (server.tier === "PREMIUM") {
    if (!userSnap.exists) {
      throw new Error("PREMIUM_REQUIRED: Premium subscription required for this server.");
    }
    const user = userSnap.data()!;
    const expiryMs = user.subscriptionExpiry instanceof Timestamp ? user.subscriptionExpiry.toMillis() : 0;
    if (user.premiumStatus !== "PREMIUM" || (expiryMs > 0 && expiryMs <= Date.now())) {
      throw new Error("PREMIUM_REQUIRED: Active Premium subscription required for this server.");
    }
  }

  const secretSnap = await db.collection("vpn_server_secrets").doc(serverId).get();
  const secret = secretSnap.exists ? secretSnap.data() : undefined;

  // Deterministic RFC 6598 / 10.66.x.x client tunnel IP from authUid hash (or returned by managementApiUrl)
  const hashByteA = (authUid.charCodeAt(0) % 200) + 10;
  const hashByteB = (authUid.charCodeAt(authUid.length - 1) % 250) + 2;
  let clientAddressCidr = `10.66.${hashByteA}.${hashByteB}/32`;

  if (secret?.managementApiUrl && typeof secret.managementApiUrl === "string" && secret.managementApiUrl.startsWith("https://")) {
    const resp = await fetch(`${secret.managementApiUrl.replace(/\/$/, "")}/peers`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${String(secret.managementApiToken || "")}`,
      },
      body: JSON.stringify({
        clientPublicKey,
        authUid,
      }),
    });
    if (!resp.ok) {
      throw new Error(`VPN_NODE_ERROR: Peer provisioning failed on VPN node (${resp.status}).`);
    }
    const body = (await resp.json()) as { clientAddressCidr?: string };
    if (body.clientAddressCidr) {
      clientAddressCidr = body.clientAddressCidr;
    }
  }

  return {
    configured: true,
    endpoint: `${server.endpointHost}:${server.endpointPort}`,
    serverPublicKey: String(server.wireguardPublicKey),
    clientAddressCidr,
    dnsServers: [String(server.dnsPrimary || "1.1.1.1"), String(server.dnsSecondary || "1.0.0.1")].filter(Boolean),
    allowedIps: String(server.allowedIps || "0.0.0.0/0, ::/0"),
    presharedKey: secret?.presharedKey ? String(secret.presharedKey) : undefined,
  };
}
