# NET FAST — Android VPN, Gaming Optimizer & Subscription Platform

**Founder, Developer & CEO:** ANEES MALIK

NET FAST is a complete, production-ready Android networking application built with Kotlin, Jetpack Compose (Material 3), Android `VpnService` (WireGuard architecture), Firebase Authentication (Google Sign-In via Jetpack Credential Manager), Cloud Firestore, and Firebase Cloud Functions.

---

## Architecture Overview

1. **Android App (`app/`)**
   - **Identity (`IdentityManager`)**: Generates a cryptographically secure `NETFAST-XXXXXXXXXXXX` Guest Installation ID on first launch via `SecureRandom` and encrypts it at rest with Android Keystore (`AES/GCM/NoPadding`). Never uses IMEI or invasive device fingerprinting.
   - **VPN Tunnel (`NetFastVpnService`)**: Android `VpnService` with `FOREGROUND_SERVICE_SPECIAL_USE`, runtime `VpnService.prepare()` permission handling, WireGuard client keypair generation (X25519/Curve25519 via `SecureRandom`), DNS configuration (`1.1.1.1`, `8.8.8.8`, `9.9.9.9`, or custom), real-time TX/RX byte monitoring, and honest `SERVER NOT CONFIGURED` status when no live WireGuard endpoint is deployed.
   - **Real Network Telemetry (`NetworkTelemetryEngine`)**: Real TCP/socket RTT probing for Ping, RFC-3550 Jitter, Packet Loss %, and real `TrafficStats` / HTTPS throughput measurement—zero simulated/fake speed or connection statuses.
   - **PUBG & Gaming Optimizer**: Free diagnostics (basic gaming mode, ping, jitter, packet loss, stability) + Premium features (server recommendation engine, advanced gaming nodes, DNS routing). Never modifies game files, memory, or anti-cheat systems.
   - **Premium & Key Activation**: 6 owner-configurable plans (`1 Week` to `1 Year`), privacy-preserving WhatsApp & Gmail contact buttons (phone/email never rendered in visible UI text), and HTTPS server-side key redemption.
   - **Owner Admin Panel**: Hidden triple-tap lock icon at the bottom of Settings -> server-side Firebase Owner Auth + salted `scrypt` password verification, rate limiting, session tokens, audit logs, Overview metrics, User Management, One-Time Key Generator (`NF-XXXX-XXXX-XXXX-XXXX`), Direct Premium Activation/Extend/Revoke, VPN Server Management, and App Settings.

2. **Firebase Backend (`functions/`, `firestore.rules`, `firebase-blueprint.json`)**
   - Zero-trust `firestore.rules` targeting the provisioned database (`ai-studio-android-netfast-fa57f17f-b505-4f31-a030-f07189428197`).
   - Node.js/TypeScript Cloud Functions (`functions/src/`) handling `registerGuestUser`, `getUserProfile`, `generatePremiumKey`, `redeemPremiumKey` (atomic transaction), `activatePremiumDirectly`, `extendPremium`, `revokePremium`, `checkSubscriptionExpiry` (callable + hourly scheduled cron), `listUsers`, `getDashboardStatistics`, `manageVPNServers`, `provisionVpnPeer`, and `adminLogin` / `adminChangePassword`.

3. **VPN Server Infrastructure (`infra/`)**
   - `infra/wireguard-server-setup.sh`: Ubuntu 22.04/24.04 WireGuard server bootstrap script.
   - `infra/wg-peer-agent.js`: Automated WireGuard peer registration agent.

---

## External Setup Instructions

### 1. Deploy Firebase Cloud Functions
```bash
cd functions
cp .env.example .env
# Edit functions/.env:
#   INITIAL_ADMIN_PASSWORD=aneesmalik1172   (owner is forced to change on first login)
#   ADMIN_SESSION_SECRET=<64-hex-random>
npm install
npm run build
firebase deploy --only functions
```
After deployment, copy the HTTPS base URL of the `api` function (e.g., `https://us-central1-<project-id>.cloudfunctions.net/api`) and set `CLOUD_FUNCTIONS_BASE_URL` in AI Studio **Secrets** (or `.env`) before building the release APK.

### 2. Deploy Real WireGuard VPN Nodes (Optional per Region)
Run `infra/wireguard-server-setup.sh` on your Ubuntu VPS (France, Germany, Singapore, India, etc.), note the printed Server Public Key and public IP, and configure them in **Admin Panel -> Servers**. Until configured, servers honestly display `SERVER NOT CONFIGURED`.

### 3. Build Android APK
```bash
./gradlew :app:assembleDebug
# Or for release bundle/APK (configure release signing env vars):
./gradlew :app:assembleRelease
```
