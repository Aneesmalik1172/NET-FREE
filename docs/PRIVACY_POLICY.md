# NET FAST — Privacy Policy

**Effective Date:** December 17, 2026  
**Owner & Developer:** ANEES MALIK (Founder, Developer & CEO)

## 1. Overview
NET FAST is an Android VPN, DNS configuration, network diagnostics, and gaming network optimization application. Protecting user privacy and maintaining transparent data practices are foundational to NET FAST.

## 2. Information We Collect
- **Guest Installation Identifier:** On first launch, NET FAST generates a cryptographically random identifier (`NETFAST-XXXXXXXXXXXX`) locally on your device. We do **not** collect IMEI numbers, MAC addresses, or invasive hardware fingerprints.
- **Optional Google Sign-In:** When you choose to sign in with Google for cloud backup, subscription recovery, or Premium activation, Firebase Authentication processes your verified Google account UID and email address.
- **Subscription Records:** Cloud Firestore stores your `userId`, subscription status (`FREE` or `PREMIUM`), active plan, server timestamps, and hashed activation key redemption history.
- **Network Diagnostics:** Ping, jitter, packet loss, and bandwidth speed measurements run on-device in real time and are not sold or shared with third-party advertisers.

## 3. Zero-Log VPN Commitment
When connected to a configured WireGuard VPN node, NET FAST does **not** log browsing history, DNS query payloads, or traffic contents. Ephemeral peer session configuration uses your device-generated WireGuard public key; private WireGuard keys never leave your device or server hardware.

## 4. Data Retention & Recovery
Guest installation IDs stored only on-device cannot be recovered if you clear app data or uninstall the application unless you link a Google account for recovery.

## 5. Security Safeguards
- All backend communication uses HTTPS with TLS encryption.
- One-time Premium activation keys are stored strictly as cryptographic SHA-256 hashes.
- Administrative operations require verified owner authentication, salted `scrypt` password verification, rate limiting, and audit logging.
