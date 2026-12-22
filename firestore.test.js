const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_trader_123";
const BOB_UID = "bob_trader_456";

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

test("Unauthenticated user cannot read or write strategy, rules, or trades", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("rules").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("rules").doc("rule_1").set({
      userId: ALICE_UID,
      title: "Always use SL",
      category: "RISK",
      active: true,
      priority: 1,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and update strategy, rules, and trades with valid Kotlin-aligned payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("strategy").doc("profile").set({
      userId: ALICE_UID,
      strategyName: "Breakout + Pullback",
      currencySymbol: "₹",
      accountCapital: 100000,
      maxRiskPercent: 1.0,
      minRiskReward: 2.0,
      maxDailyLossPercent: 3.0,
      maxTradesPerDay: 3,
      requireStopLoss: true,
      notes: "Only trade A+ setups",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rules").doc("rule_1").set({
      userId: ALICE_UID,
      title: "Risk max 1% per trade with hard SL",
      category: "RISK",
      active: true,
      priority: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rules").doc("rule_1").update({
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trades").doc("trade_1").set({
      userId: ALICE_UID,
      symbol: "NIFTY",
      direction: "LONG",
      entryPrice: 24500.0,
      stopLoss: 24450.0,
      targetPrice: 24620.0,
      exitPrice: 24620.0,
      pnlAmount: 3000.0,
      riskPercent: 1.0,
      plannedRR: 2.4,
      outcome: "WIN",
      verdict: "FOLLOWED",
      followedRuleIds: ["rule_1"],
      brokenRuleIds: [],
      followedRuleTitles: ["Risk max 1% per trade with hard SL"],
      brokenRuleTitles: [],
      totalActiveRules: 1,
      compliancePercent: 100,
      screenshotAttached: true,
      localScreenshotPath: "/data/user/0/app/files/shot.jpg",
      notes: "Clean pullback",
      reflection: "Executed patiently",
      tradedAtMillis: Date.now() - 2000,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Reject ghost fields, cross-user access, and immutable timestamp tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rules").doc("rule_1").set({
      userId: ALICE_UID,
      title: "Wait for candle close",
      category: "ENTRY",
      active: true,
      priority: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("rules").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("rules").doc("rule_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field & @DocumentId 'id' rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rules").doc("rule_2").set({
      id: "rule_2",
      userId: ALICE_UID,
      title: "Extra id key",
      category: "RISK",
      active: true,
      priority: 2,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rules").doc("rule_3").set({
      userId: ALICE_UID,
      title: "Future timestamp",
      category: "RISK",
      active: true,
      priority: 3,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rules").doc("rule_1").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
