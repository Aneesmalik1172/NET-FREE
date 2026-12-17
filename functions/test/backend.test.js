const { test } = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");

// Pure crypto & format verification mirroring functions/src/keySystem.ts & functions/src/adminAuth.ts
const KEY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

function randomSegment(length) {
  const bytes = crypto.randomBytes(length);
  let out = "";
  for (let i = 0; i < length; i++) {
    out += KEY_ALPHABET[bytes[i] % KEY_ALPHABET.length];
  }
  return out;
}

function generateRawKeyString() {
  return `NF-${randomSegment(4)}-${randomSegment(4)}-${randomSegment(4)}-${randomSegment(4)}`;
}

function hashActivationKey(rawKey) {
  return crypto.createHash("sha256").update(rawKey.trim().toUpperCase()).digest("hex");
}

function hashPassword(password, saltHex) {
  const salt = saltHex || crypto.randomBytes(16).toString("hex");
  const derived = crypto.scryptSync(password, salt, 64);
  return { hash: derived.toString("hex"), salt };
}

function verifyPassword(password, salt, expectedHash) {
  const derived = crypto.scryptSync(password, salt, 64);
  const expectedBuf = Buffer.from(expectedHash, "hex");
  return derived.length === expectedBuf.length && crypto.timingSafeEqual(derived, expectedBuf);
}

test("Premium key generator creates cryptographically random NF-XXXX-XXXX-XXXX-XXXX keys and SHA-256 hashes", () => {
  const keyA = generateRawKeyString();
  const keyB = generateRawKeyString();
  assert.match(keyA, /^NF-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$/);
  assert.notEqual(keyA, keyB);

  const hashA = hashActivationKey(keyA);
  const hashALower = hashActivationKey(keyA.toLowerCase());
  assert.equal(hashA.length, 64);
  assert.equal(hashA, hashALower);
});

test("Salted scrypt password hashing verifies correct owner password and rejects wrong password", () => {
  const { hash, salt } = hashPassword("OwnerStrongPass#2026");
  assert.equal(verifyPassword("OwnerStrongPass#2026", salt, hash), true);
  assert.equal(verifyPassword("WrongPassword", salt, hash), false);
});
