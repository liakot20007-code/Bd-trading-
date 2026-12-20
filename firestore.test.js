const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "liakot20007@gmail.com";
const ALICE_UID = "alice_123";
const ALICE_EMAIL = "alice@example.com";
const BOB_UID = "bob_456";
const BOB_EMAIL = "bob@example.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

async function registerUserAtomically(db, uid, email, fullName, expectedNumber) {
  const now = new Date(Date.now() - 1000);
  const batch = db.batch();
  const counterRef = db.collection("counters").doc("userId");
  const userRef = db.collection("users").doc(uid);

  if (expectedNumber === 1000) {
    batch.set(counterRef, { nextId: 1001, updatedAt: now });
  } else {
    batch.update(counterRef, { nextId: expectedNumber + 1, updatedAt: now });
  }
  batch.set(userRef, {
    uid,
    userNumber: expectedNumber,
    fullName,
    email,
    balance: 0,
    status: "ACTIVE",
    createdAt: now,
    updatedAt: now,
  });
  return batch.commit();
}

test("Unauthenticated users cannot read or write any protected collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("trades").get());
  await assertFails(unauthDb.collection("admin_logs").get());
  await assertFails(unauthDb.collection("app_settings").doc("contact").get());
  await assertFails(unauthDb.collection("counters").doc("userId").get());
});

test("Sequential registration assigns IDs starting at 1000 and balance 0", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: BOB_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(registerUserAtomically(aliceDb, ALICE_UID, ALICE_EMAIL, "Alice Trader", 1000));
  await assertSucceeds(registerUserAtomically(bobDb, BOB_UID, BOB_EMAIL, "Bob Trader", 1001));

  // Verify Alice can read own profile, cannot read Bob or list all users
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get());

  // Reject extra `id` field matching @DocumentId trap
  const charlieDb = testEnv.authenticatedContext("charlie_789", { email: "charlie@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);
  const badBatch = charlieDb.batch();
  badBatch.update(charlieDb.collection("counters").doc("userId"), { nextId: 1003, updatedAt: now });
  badBatch.set(charlieDb.collection("users").doc("charlie_789"), {
    id: "charlie_789",
    uid: "charlie_789",
    userNumber: 1002,
    fullName: "Charlie",
    email: "charlie@example.com",
    balance: 0,
    status: "ACTIVE",
    createdAt: now,
    updatedAt: now,
  });
  await assertFails(badBatch.commit());
});

test("Registration rejects non-zero initial balance or skipped User ID", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  // Try starting balance 5000
  const b1 = aliceDb.batch();
  b1.set(aliceDb.collection("counters").doc("userId"), { nextId: 1001, updatedAt: now });
  b1.set(aliceDb.collection("users").doc(ALICE_UID), {
    uid: ALICE_UID,
    userNumber: 1000,
    fullName: "Alice Cheater",
    email: ALICE_EMAIL,
    balance: 5000,
    status: "ACTIVE",
    createdAt: now,
    updatedAt: now,
  });
  await assertFails(b1.commit());

  // Try skipping ID to 1500
  const b2 = aliceDb.batch();
  b2.set(aliceDb.collection("counters").doc("userId"), { nextId: 1501, updatedAt: now });
  b2.set(aliceDb.collection("users").doc(ALICE_UID), {
    uid: ALICE_UID,
    userNumber: 1500,
    fullName: "Alice Skipper",
    email: ALICE_EMAIL,
    balance: 0,
    status: "ACTIVE",
    createdAt: now,
    updatedAt: now,
  });
  await assertFails(b2.commit());

  // Try spoofing another user's email during registration
  const b3 = aliceDb.batch();
  b3.set(aliceDb.collection("counters").doc("userId"), { nextId: 1001, updatedAt: now });
  b3.set(aliceDb.collection("users").doc(ALICE_UID), {
    uid: ALICE_UID,
    userNumber: 1000,
    fullName: "Alice Spoofer",
    email: "victim@example.com",
    balance: 0,
    status: "ACTIVE",
    createdAt: now,
    updatedAt: now,
  });
  await assertFails(b3.commit());
});

test("Admin authorization blocks spoofed unverified email and normal users", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_999", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  await assertFails(spoofDb.collection("users").get());
  await assertFails(spoofDb.collection("admin_logs").get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("admin_logs").get());
  await assertFails(aliceDb.collection("app_settings").doc("contact").set({
    telegramHandle: "@fake",
    telegramUrl: "https://t.me/fake",
    supportHours: "24/7",
    updatedBy: ALICE_UID,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Real verified admin succeeds
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(adminDb.collection("trades").get());
  await assertSucceeds(adminDb.collection("admin_logs").get());
  await assertSucceeds(adminDb.collection("app_settings").doc("contact").set({
    telegramHandle: "@bdtrading00",
    telegramUrl: "https://t.me/bdtrading00",
    supportHours: "24/7 Live Support",
    updatedBy: ADMIN_UID,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Authenticated user can read Telegram contact settings
  await assertSucceeds(aliceDb.collection("app_settings").doc("contact").get());
});

test("Users cannot inflate own balance or modify status; atomic trade open and settle work", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      userNumber: 1000,
      fullName: "Alice Trader",
      email: ALICE_EMAIL,
      balance: 1000,
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();

  // Direct balance inflation blocked
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({
    balance: 999999,
    updatedAt: new Date(Date.now() - 1000),
  }));
  // Self status change blocked
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({
    status: "SUSPENDED",
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Valid atomic trade OPEN (stake 200 -> balance 800)
  const openTime = new Date(Date.now() - 2000);
  const openBatch = aliceDb.batch();
  openBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    balance: 800,
    lastTradeId: "trade_1",
    updatedAt: openTime,
  });
  openBatch.set(aliceDb.collection("trades").doc("trade_1"), {
    userId: ALICE_UID,
    userNumber: 1000,
    userName: "Alice Trader",
    symbol: "XAUUSD",
    direction: "BUY",
    amount: 200,
    durationSeconds: 30,
    entryPrice: 2740.5,
    payoutRate: 0.85,
    payout: 0,
    status: "OPEN",
    expiresAtMs: Date.now() + 30000,
    createdAt: openTime,
    updatedAt: openTime,
  });
  await assertSucceeds(openBatch.commit());

  // Scoped user query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("trades").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("trades").get());

  // Valid atomic trade settle WON (payout = 200 * 1.85 = 370 -> balance = 1170)
  const settleTime = new Date(Date.now() - 1000);
  const settleBatch = aliceDb.batch();
  settleBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    balance: 1170,
    lastTradeId: "trade_1",
    updatedAt: settleTime,
  });
  settleBatch.update(aliceDb.collection("trades").doc("trade_1"), {
    status: "WON",
    exitPrice: 2745.2,
    payout: 370,
    settledAt: settleTime,
    updatedAt: settleTime,
  });
  await assertSucceeds(settleBatch.commit());

  // Terminal state lock: owner cannot re-settle a WON trade
  await assertFails(aliceDb.collection("trades").doc("trade_1").update({
    status: "DRAW",
    payout: 200,
    updatedAt: new Date(Date.now() - 500),
  }));
});

test("Admin can adjust balance, suspend user, and write immutable activity logs", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      userNumber: 1000,
      fullName: "Alice Trader",
      email: ALICE_EMAIL,
      balance: 0,
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    });
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();

  // Admin credits balance and logs action atomically
  const batch = adminDb.batch();
  batch.update(adminDb.collection("users").doc(ALICE_UID), {
    balance: 5000,
    updatedAt: new Date(Date.now() - 1000),
  });
  batch.set(adminDb.collection("admin_logs").doc("log_1"), {
    adminUid: ADMIN_UID,
    adminEmail: ADMIN_EMAIL,
    action: "ADD_BALANCE",
    targetUserId: ALICE_UID,
    targetUserNumber: 1000,
    amount: 5000,
    details: "Added ৳5000.00 practice balance",
    createdAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(batch.commit());

  // Admin suspends Alice
  await assertSucceeds(adminDb.collection("users").doc(ALICE_UID).update({
    status: "SUSPENDED",
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Suspended user cannot rename profile or open a trade
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({
    fullName: "Blocked User",
    updatedAt: new Date(Date.now() - 500),
  }));

  // Admin logs are immutable
  await assertFails(adminDb.collection("admin_logs").doc("log_1").update({
    details: "Tampered",
  }));
  await assertFails(adminDb.collection("admin_logs").doc("log_1").delete());
});

test("balanceTransactions records atomic trade and admin ledger entries and blocks tampering", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      userNumber: 1000,
      fullName: "Alice Trader",
      email: ALICE_EMAIL,
      balance: 1000,
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: BOB_EMAIL, email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Normal user cannot forge an ADMIN_CREDIT balanceTransaction
  await assertFails(aliceDb.collection("balanceTransactions").doc("tx_fake").set({
    userId: ALICE_UID,
    userNumber: 1000,
    type: "ADMIN_CREDIT",
    amount: 99999,
    balanceBefore: 1000,
    balanceAfter: 100999,
    createdByUid: ALICE_UID,
    createdAt: new Date(Date.now() - 1000),
  }));

  // Valid atomic trade OPEN + TRADE_OPEN_DEBIT ledger entry
  const openTime = new Date(Date.now() - 2000);
  const openBatch = aliceDb.batch();
  openBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    balance: 750,
    lastTradeId: "trade_tx_1",
    updatedAt: openTime,
  });
  openBatch.set(aliceDb.collection("trades").doc("trade_tx_1"), {
    userId: ALICE_UID,
    userNumber: 1000,
    userName: "Alice Trader",
    symbol: "XAUUSD",
    direction: "BUY",
    amount: 250,
    durationSeconds: 30,
    entryPrice: 2742.0,
    payoutRate: 0.85,
    payout: 0,
    status: "OPEN",
    expiresAtMs: Date.now() + 30000,
    createdAt: openTime,
    updatedAt: openTime,
  });
  openBatch.set(aliceDb.collection("balanceTransactions").doc("tx_open_1"), {
    userId: ALICE_UID,
    userNumber: 1000,
    type: "TRADE_OPEN_DEBIT",
    amount: 250,
    balanceBefore: 1000,
    balanceAfter: 750,
    referenceId: "trade_tx_1",
    note: "Opened BUY XAUUSD (30s)",
    createdByUid: ALICE_UID,
    createdAt: openTime,
  });
  await assertSucceeds(openBatch.commit());

  // Owner can query own balanceTransactions; another user cannot
  await assertSucceeds(aliceDb.collection("balanceTransactions").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("balanceTransactions").get());
  await assertFails(bobDb.collection("balanceTransactions").doc("tx_open_1").get());

  // Ledger entries are immutable
  await assertFails(aliceDb.collection("balanceTransactions").doc("tx_open_1").update({ amount: 1 }));
  await assertFails(adminDb.collection("balanceTransactions").doc("tx_open_1").delete());

  // Admin can create ADMIN_CREDIT entry
  await assertSucceeds(adminDb.collection("balanceTransactions").doc("tx_admin_1").set({
    userId: ALICE_UID,
    userNumber: 1000,
    type: "ADMIN_CREDIT",
    amount: 500,
    balanceBefore: 750,
    balanceAfter: 1250,
    referenceId: "log_1",
    note: "Admin credit",
    createdByUid: ADMIN_UID,
    createdAt: new Date(Date.now() - 1000),
  }));
});

test("adminLogs and appSettings rules enforce strict RBAC and existing users cannot bump counter", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("counters").doc("userId").set({ nextId: 1001, updatedAt: now });
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      userNumber: 1000,
      fullName: "Alice Trader",
      email: ALICE_EMAIL,
      balance: 0,
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Already-registered user cannot bump counters/userId
  await assertFails(aliceDb.collection("counters").doc("userId").update({
    nextId: 1002,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Canonical adminLogs & appSettings protection
  await assertFails(aliceDb.collection("adminLogs").get());
  await assertSucceeds(adminDb.collection("adminLogs").doc("log_c1").set({
    adminUid: ADMIN_UID,
    adminEmail: ADMIN_EMAIL,
    action: "UPDATE_TELEGRAM",
    details: "Verified canonical adminLogs path",
    createdAt: new Date(Date.now() - 1000),
  }));
  await assertFails(adminDb.collection("adminLogs").doc("log_c1").delete());

  await assertFails(aliceDb.collection("appSettings").doc("contact").set({
    telegramHandle: "@spoof",
    telegramUrl: "https://t.me/spoof",
    supportHours: "24/7",
    updatedBy: ALICE_UID,
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertSucceeds(adminDb.collection("appSettings").doc("contact").set({
    telegramHandle: "@bdtrading00",
    telegramUrl: "https://t.me/bdtrading00",
    supportHours: "24/7 Live Support",
    updatedBy: ADMIN_UID,
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertSucceeds(aliceDb.collection("appSettings").doc("contact").get());
});

test("Server-side /admins limit(1) verification enforces strict admin authorization", async () => {
  const DELEGATED_UID = "delegated_admin_777";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(DELEGATED_UID).set({
      role: "admin",
      grantedAt: new Date(Date.now() - 1000),
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: ALICE_EMAIL, email_verified: true }).firestore();
  const unverifiedOwnerDb = testEnv.authenticatedContext("unverified_owner", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const verifiedOwnerDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const delegatedAdminDb = testEnv.authenticatedContext(DELEGATED_UID, { email: "ops@example.com", email_verified: false }).firestore();

  // Blocked: unauthenticated, normal user, unverified owner email
  await assertFails(unauthDb.collection("admins").limit(1).get());
  await assertFails(aliceDb.collection("admins").limit(1).get());
  await assertFails(unverifiedOwnerDb.collection("admins").limit(1).get());

  // Normal user cannot write themselves into /admins
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).set({ role: "admin" }));

  // Allowed: verified bootstrap admin email OR explicit /admins/{uid} doc
  await assertSucceeds(verifiedOwnerDb.collection("admins").limit(1).get());
  await assertSucceeds(delegatedAdminDb.collection("admins").limit(1).get());
});
