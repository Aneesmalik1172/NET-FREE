import { initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { getAuth } from "firebase-admin/auth";

initializeApp();

const databaseId =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-netfast-fa57f17f-b505-4f31-a030-f07189428197";

export const db = getFirestore(databaseId);
export const adminAuth = getAuth();
export const OWNER_EMAIL = (process.env.OWNER_EMAIL || "aneesmalik1172@gmail.com").toLowerCase();

export const PLAN_DURATION_DAYS: Record<string, number> = {
  "3_DAYS": 3,
  "1_WEEK": 7,
  "2_WEEKS": 14,
  "3_WEEKS": 21,
  "6_WEEKS": 42,
  "1_MONTH": 30,
  "3_MONTHS": 90,
  "6_MONTHS": 180,
  "1_YEAR": 365,
};

export function isValidNetFastUserId(userId: unknown): userId is string {
  return typeof userId === "string" && /^NETFAST-[A-Z0-9]{12}$/.test(userId);
}

export function isValidPlanCode(plan: unknown): plan is keyof typeof PLAN_DURATION_DAYS {
  return typeof plan === "string" && Object.prototype.hasOwnProperty.call(PLAN_DURATION_DAYS, plan);
}
