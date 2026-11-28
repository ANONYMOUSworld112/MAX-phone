const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user cannot read or write any MAX collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set({
      userId: ALICE_UID,
      title: "Unauthorized task",
      description: "",
      status: "OPEN",
      priority: "NORMAL",
      category: "General",
      topThree: false,
      source: "text",
      deleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, update, list, and delete tasks; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const taskRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task-01");
  await assertSucceeds(
    taskRef.set({
      userId: ALICE_UID,
      title: "Finish DBMS assignment",
      description: "Chapters 4 and 5",
      status: "OPEN",
      priority: "HIGH",
      category: "Study",
      topThree: true,
      source: "voice",
      deleted: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    taskRef.update({
      status: "DONE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List own subcollection succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get());

  // Cross-user read/write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task-01").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task-01").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow update with ghost field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task-02").set({
      userId: ALICE_UID,
      title: "Ghost",
      description: "",
      status: "OPEN",
      priority: "NORMAL",
      category: "General",
      topThree: false,
      source: "text",
      deleted: false,
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    taskRef.update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task-03").set({
      userId: ALICE_UID,
      title: "Future",
      description: "",
      status: "OPEN",
      priority: "NORMAL",
      category: "General",
      topThree: false,
      source: "text",
      deleted: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner can sync reminders, notes, ideas, shopping, and expenses with strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Praneeth",
      timezoneId: "Asia/Kolkata",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem-1").set({
      userId: ALICE_UID,
      title: "Call Rahul",
      triggerAtUtc: Date.now() + 3600000,
      timezoneId: "Asia/Kolkata",
      state: "SCHEDULED",
      recurrenceFreq: "NONE",
      recurrenceInterval: 0,
      priority: "NORMAL",
      deleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note-1").set({
      userId: ALICE_UID,
      title: "Sprint notes",
      body: "Verify local-first Room schema",
      tags: ["work", "max"],
      source: "voice",
      deleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ideas").doc("idea-1").set({
      userId: ALICE_UID,
      title: "Detect duplicate reminders",
      description: "Warn user before creating near-identical reminders",
      module: "Reminders",
      category: "Feature",
      priority: "HIGH",
      status: "NEW",
      source: "voice",
      deleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("shopping").doc("shop-1").set({
      userId: ALICE_UID,
      listName: "Groceries",
      name: "Milk",
      quantity: "1L",
      category: "Dairy",
      bought: false,
      deleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp-1").set({
      userId: ALICE_UID,
      amountMinorUnits: 16000,
      currency: "INR",
      category: "Food",
      merchant: "Campus Canteen",
      note: "Lunch",
      occurredAtUtc: Date.now(),
      deleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Negative amount must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp-bad").set({
      userId: ALICE_UID,
      amountMinorUnits: -500,
      currency: "INR",
      category: "Food",
      merchant: "",
      note: "",
      occurredAtUtc: Date.now(),
      deleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can sync conversation turns and self-learned memories; cross-user and invalid values fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const turnRef = aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("turn-01");
  await assertSucceeds(
    turnRef.set({
      userId: ALICE_UID,
      sessionId: "sess-1",
      speaker: "USER",
      text: "I prefer short Hinglish reminders in the evening",
      source: "live",
      deleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  const memRef = aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem-01");
  await assertSucceeds(
    memRef.set({
      userId: ALICE_UID,
      category: "STYLE",
      fact: "Prefers concise Hinglish reminders in the evening",
      evidenceSummary: "Mentioned in live voice session",
      confidence: 0.92,
      reinforcementCount: 1,
      pinned: true,
      deleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    memRef.update({
      reinforcementCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").get());

  // Invalid category fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem-bad").set({
      userId: ALICE_UID,
      category: "INVALID_CAT",
      fact: "Bad",
      evidenceSummary: "",
      confidence: 0.9,
      reinforcementCount: 1,
      pinned: false,
      deleted: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can sync recent intent summaries; unauthenticated, cross-user, and invalid status fail", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 4000);

  const intentRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("intent_history")
    .doc("intent-01");

  await assertSucceeds(
    intentRef.set({
      userId: ALICE_UID,
      toolName: "create_reminder",
      intentLabel: "Reminder",
      userUtterance: "Remind me to call Rahul tomorrow at 7 PM",
      summary: "Scheduled reminder 'Call Rahul' for Tomorrow 7:00 PM",
      targetEntityId: "rem-123",
      status: "EXECUTED",
      source: "text",
      keyEntitiesSummary: "title=Call Rahul; time=Tomorrow 7:00 PM",
      timestampUtc: Date.now() - 1000,
      deleted: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update marking intent UNDONE succeeds
  await assertSucceeds(
    intentRef.update({
      status: "UNDONE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner ordered list query matches Kotlin repository query
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("intent_history")
      .orderBy("timestampUtc", "desc")
      .limit(25)
      .get()
  );

  // Unauthenticated and cross-user reads/writes fail
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("intent_history").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("intent_history").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("intent_history")
      .doc("intent-01")
      .update({
        status: "UNDONE",
        updatedAt: new Date(Date.now() - 300),
      })
  );

  // Invalid status enum fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("intent_history")
      .doc("intent-bad")
      .set({
        userId: ALICE_UID,
        toolName: "create_reminder",
        intentLabel: "Reminder",
        userUtterance: "Bad status test",
        summary: "Invalid status",
        status: "UNKNOWN_STATUS",
        source: "text",
        keyEntitiesSummary: "",
        timestampUtc: Date.now() - 1000,
        deleted: false,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    intentRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});


