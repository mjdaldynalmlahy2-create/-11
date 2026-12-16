const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_majd";
const VIEWER_UID = "viewer_ali";
const STRANGER_UID = "stranger_eve";
const FAMILY_ID = "fam_001";
const INVITE_CODE = "INV12345";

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

async function seedFamilyAndMembers() {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("families").doc(FAMILY_ID).set({
      name: "عائلة الملاهي",
      ownerUid: OWNER_UID,
      defaultCurrency: "YER",
      memberUids: [OWNER_UID, VIEWER_UID],
      createdAt: now,
      updatedAt: now,
    });
    await db
      .collection("families")
      .doc(FAMILY_ID)
      .collection("members")
      .doc(OWNER_UID)
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID, VIEWER_UID],
        uid: OWNER_UID,
        displayName: "مجد الدين",
        role: "OWNER",
        status: "ACTIVE",
        joinedAtMillis: Date.now() - 5000,
        lastSeenAtMillis: Date.now() - 5000,
        createdAt: now,
        updatedAt: now,
      });
    await db
      .collection("families")
      .doc(FAMILY_ID)
      .collection("members")
      .doc(VIEWER_UID)
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID, VIEWER_UID],
        uid: VIEWER_UID,
        displayName: "علي",
        role: "VIEWER",
        status: "ACTIVE",
        inviteCode: INVITE_CODE,
        joinedAtMillis: Date.now() - 4000,
        lastSeenAtMillis: Date.now() - 4000,
        createdAt: now,
        updatedAt: now,
      });
  });
}

test("Unauthenticated user cannot read or write users, families, or expenses", async () => {
  await seedFamilyAndMembers();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("families").doc(FAMILY_ID).get());
  await assertFails(
    unauthDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .where("readableByUids", "array-contains", OWNER_UID)
      .get()
  );
  await assertFails(
    unauthDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Hack",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and update expense; Viewer can read non-hidden but cannot write or read hidden", async () => {
  await seedFamilyAndMembers();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const viewerDb = testEnv.authenticatedContext(VIEWER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Owner creates visible expense
  await assertSucceeds(
    ownerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .doc("EXP-1")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID, VIEWER_UID, STRANGER_UID],
        itemName: "خضار",
        itemKey: "خضار",
        beneficiary: "البيت",
        amountMinor: 500000,
        currency: "YER",
        notes: "",
        spentAtMillis: Date.now() - 2000,
        createdAtMillis: Date.now() - 2000,
        createdBy: OWNER_UID,
        createdByName: "مجد الدين",
        updatedBy: OWNER_UID,
        version: 1,
        hidden: false,
        editedManually: false,
        contentSig: "abc123",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Owner creates hidden expense (readableByUids excludes VIEWER_UID)
  await assertSucceeds(
    ownerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .doc("EXP-2")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID],
        itemName: "هدية",
        itemKey: "هديه",
        beneficiary: "خاص",
        amountMinor: 1000000,
        currency: "YER",
        notes: "",
        spentAtMillis: Date.now() - 2000,
        createdAtMillis: Date.now() - 2000,
        createdBy: OWNER_UID,
        createdByName: "مجد الدين",
        updatedBy: OWNER_UID,
        version: 1,
        hidden: true,
        editedManually: false,
        contentSig: "def456",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Viewer list query returns only visible expenses
  const viewerSnap = await assertSucceeds(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .where("readableByUids", "array-contains", VIEWER_UID)
      .get()
  );
  if (viewerSnap.size !== 1) {
    throw new Error(`Expected 1 visible expense for viewer, got ${viewerSnap.size}`);
  }

  // A foreign UID listed in readableByUids is not a substitute for family membership.
  await assertFails(
    strangerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .where("readableByUids", "array-contains", STRANGER_UID)
      .get()
  );

  // Viewer cannot get hidden expense directly
  await assertFails(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .doc("EXP-2")
      .get()
  );

  // Viewer cannot create or update expense
  await assertFails(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .doc("EXP-3")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID, VIEWER_UID],
        itemName: "خبز",
        itemKey: "خبز",
        beneficiary: "البيت",
        amountMinor: 100000,
        currency: "YER",
        notes: "",
        spentAtMillis: Date.now() - 1000,
        createdAtMillis: Date.now() - 1000,
        createdBy: VIEWER_UID,
        createdByName: "علي",
        updatedBy: VIEWER_UID,
        version: 1,
        hidden: false,
        editedManually: false,
        contentSig: "ghi789",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Stranger cannot read anything (unfiltered query, cross-user query, or direct doc)
  await assertFails(
    strangerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .get()
  );
  await assertFails(
    strangerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .where("readableByUids", "array-contains", OWNER_UID)
      .get()
  );
  await assertFails(
    strangerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .doc("EXP-1")
      .get()
  );
  await assertFails(
    strangerDb.collection("families").doc(FAMILY_ID).get()
  );

  // Audit log is append-only and Owner-readable only
  await assertSucceeds(
    ownerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("audit")
      .doc("AUD-1")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID],
        entityType: "EXPENSE",
        entityId: "EXP-1",
        action: "CREATE",
        actorUid: OWNER_UID,
        actorName: "مجد الدين",
        atMillis: Date.now() - 1000,
        diffJson: "{}",
        createdAt: now,
      })
  );
  await assertFails(
    ownerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("audit")
      .doc("AUD-1")
      .update({ action: "DELETE" })
  );
  await assertFails(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("audit")
      .doc("AUD-1")
      .get()
  );
});

test("Shadow Update, Future Timestamp, and Privilege Escalation are rejected", async () => {
  await seedFamilyAndMembers();
  const viewerDb = testEnv.authenticatedContext(VIEWER_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();

  // Viewer cannot promote self to OWNER
  await assertFails(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("members")
      .doc(VIEWER_UID)
      .update({
        role: "OWNER",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Future timestamp rejected
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "مجد الدين",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Ghost field rejected on user profile
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "مجد الدين",
      isVerified: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Atomic createFamily batch creates family, owner member, settings, and updates user profile", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const newFid = "FAM-test1234";

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "مجد الدين",
      email: "majd@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  const batch = ownerDb.batch();
  const famRef = ownerDb.collection("families").doc(newFid);
  batch.set(famRef, {
    name: "مصاريف العائلة",
    ownerUid: OWNER_UID,
    defaultCurrency: "YER",
    memberUids: [OWNER_UID],
    createdAt: now,
    updatedAt: now,
  });
  batch.set(famRef.collection("members").doc(OWNER_UID), {
    familyId: newFid,
    ownerUid: OWNER_UID,
    readableByUids: [OWNER_UID],
    uid: OWNER_UID,
    displayName: "مجد الدين",
    email: "majd@example.com",
    role: "OWNER",
    status: "ACTIVE",
    joinedAtMillis: Date.now() - 1000,
    lastSeenAtMillis: Date.now() - 1000,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(famRef.collection("settings").doc("main"), {
    familyId: newFid,
    ownerUid: OWNER_UID,
    readableByUids: [OWNER_UID],
    blockViewers: false,
    hiddenItems: [],
    monthlyBudgetMinor: 0,
    tickerText: "",
    reminderTime: "22:00",
    securityStatementEnabled: true,
    defaultCurrency: "YER",
    createdAt: now,
    updatedAt: now,
  });
  batch.update(ownerDb.collection("users").doc(OWNER_UID), {
    displayName: "مجد الدين",
    familyId: newFid,
    role: "OWNER",
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());
});

test("Expired invitation cannot be consumed to join a family", async () => {
  await seedFamilyAndMembers();
  const joinerUid = "joiner_expired";
  const now = new Date(Date.now() - 1000);
  const code = "EXPIRED01";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("family_invites").doc(code).set({
      familyId: FAMILY_ID,
      familyName: "عائلة الملاهي",
      ownerUid: OWNER_UID,
      role: "EDITOR",
      maxUses: 1,
      usedCount: 0,
      revoked: false,
      expiresAtMillis: Date.now() - 60_000,
      createdAt: now,
      updatedAt: now,
    });
  });

  const joinerDb = testEnv.authenticatedContext(joinerUid).firestore();
  const batch = joinerDb.batch();
  const familyRef = joinerDb.collection("families").doc(FAMILY_ID);
  const inviteRef = joinerDb.collection("family_invites").doc(code);
  const memberRef = familyRef.collection("members").doc(joinerUid);
  const memberUids = [OWNER_UID, VIEWER_UID, joinerUid];

  batch.update(familyRef, { memberUids, updatedAt: now });
  batch.set(memberRef, {
    familyId: FAMILY_ID,
    ownerUid: OWNER_UID,
    readableByUids: memberUids,
    uid: joinerUid,
    displayName: "عضو جديد",
    role: "EDITOR",
    status: "ACTIVE",
    inviteCode: code,
    joinedAtMillis: Date.now() - 1000,
    lastSeenAtMillis: Date.now() - 1000,
    createdAt: now,
    updatedAt: now,
  });
  batch.update(inviteRef, { usedCount: 1, updatedAt: now });

  await assertFails(batch.commit());
});

test("A valid unexpired invitation can be consumed exactly once", async () => {
  await seedFamilyAndMembers();
  const joinerUid = "joiner_valid";
  const now = new Date(Date.now() - 1000);
  const code = "VALIDINV01";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("family_invites").doc(code).set({
      familyId: FAMILY_ID,
      familyName: "عائلة الملاهي",
      ownerUid: OWNER_UID,
      role: "EDITOR",
      maxUses: 1,
      usedCount: 0,
      revoked: false,
      expiresAtMillis: Date.now() + 60_000,
      createdAt: now,
      updatedAt: now,
    });
  });

  const joinerDb = testEnv.authenticatedContext(joinerUid).firestore();
  const batch = joinerDb.batch();
  const familyRef = joinerDb.collection("families").doc(FAMILY_ID);
  const inviteRef = joinerDb.collection("family_invites").doc(code);
  const memberRef = familyRef.collection("members").doc(joinerUid);
  const memberUids = [OWNER_UID, VIEWER_UID, joinerUid];

  batch.update(familyRef, { memberUids, updatedAt: now });
  batch.set(memberRef, {
    familyId: FAMILY_ID,
    ownerUid: OWNER_UID,
    readableByUids: memberUids,
    uid: joinerUid,
    displayName: "عضو جديد",
    role: "EDITOR",
    status: "ACTIVE",
    inviteCode: code,
    joinedAtMillis: Date.now() - 1000,
    lastSeenAtMillis: Date.now() - 1000,
    createdAt: now,
    updatedAt: now,
  });
  batch.update(inviteRef, { usedCount: 1, updatedAt: now });

  await assertSucceeds(batch.commit());

  // The invitation's maxUses is one: a second user cannot redeem the same code.
  const secondJoinerUid = "joiner_second";
  const secondDb = testEnv.authenticatedContext(secondJoinerUid).firestore();
  const secondBatch = secondDb.batch();
  const secondMemberUids = [OWNER_UID, VIEWER_UID, joinerUid, secondJoinerUid];

  secondBatch.update(secondDb.collection("families").doc(FAMILY_ID), {
    memberUids: secondMemberUids,
    updatedAt: now,
  });
  secondBatch.set(
    secondDb.collection("families").doc(FAMILY_ID).collection("members").doc(secondJoinerUid),
    {
      familyId: FAMILY_ID,
      ownerUid: OWNER_UID,
      readableByUids: secondMemberUids,
      uid: secondJoinerUid,
      displayName: "عضو آخر",
      role: "EDITOR",
      status: "ACTIVE",
      inviteCode: code,
      joinedAtMillis: Date.now() - 1000,
      lastSeenAtMillis: Date.now() - 1000,
      createdAt: now,
      updatedAt: now,
    }
  );
  secondBatch.update(secondDb.collection("family_invites").doc(code), {
    usedCount: 2,
    updatedAt: now,
  });
  await assertFails(secondBatch.commit());
});



test("User profile cannot grant a role that is not backed by an active family membership", async () => {
  await seedFamilyAndMembers();
  const viewerDb = testEnv.authenticatedContext(VIEWER_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const userRef = viewerDb.collection("users").doc(VIEWER_UID);

  await assertSucceeds(userRef.set({
    userId: VIEWER_UID,
    displayName: "علي",
    createdAt: now,
    updatedAt: now,
  }));

  // A role is not valid profile data without a matching family membership.
  await assertFails(userRef.update({
    role: "OWNER",
    updatedAt: now,
  }));

  await assertFails(userRef.update({
    familyId: FAMILY_ID,
    role: "OWNER",
    updatedAt: now,
  }));
});



test("Payments must reference an existing receivable in the same family", async () => {
  await seedFamilyAndMembers();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const familyRef = ownerDb.collection("families").doc(FAMILY_ID);
  const receivableRef = familyRef.collection("receivables").doc("REC-1");

  await assertSucceeds(receivableRef.set({
    familyId: FAMILY_ID,
    ownerUid: OWNER_UID,
    readableByUids: [OWNER_UID, VIEWER_UID],
    person: "عبدالله",
    totalMinor: 250000,
    type: "RECEIVABLE",
    dateMillis: Date.now() - 2000,
    note: "مبلغ مستحق",
    paid: false,
    createdBy: OWNER_UID,
    createdByName: "مجد الدين",
    version: 1,
    createdAt: now,
    updatedAt: now,
  }));

  const validPayment = {
    familyId: FAMILY_ID,
    ownerUid: OWNER_UID,
    readableByUids: [OWNER_UID, VIEWER_UID],
    receivableId: "REC-1",
    amountMinor: 50000,
    paidAtMillis: Date.now() - 1000,
    note: "دفعة أولى",
    createdBy: OWNER_UID,
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(
    familyRef.collection("payments").doc("PAY-1").set(validPayment)
  );
  await assertFails(
    familyRef.collection("payments").doc("PAY-2").set({
      ...validPayment,
      receivableId: "REC-MISSING",
    })
  );
});

test("Removing a UID from family.memberUids blocks nested reads even if its member document remains ACTIVE", async () => {
  await seedFamilyAndMembers();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const viewerDb = testEnv.authenticatedContext(VIEWER_UID).firestore();
  const nowMillis = Date.now() - 2000;
  const now = new Date(nowMillis);

  await assertSucceeds(
    ownerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .doc("EXP-MEMBER-REMOVED")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID, VIEWER_UID],
        itemName: "خبز",
        itemKey: "خبز",
        beneficiary: "البيت",
        amountMinor: 1000,
        currency: "YER",
        notes: "",
        spentAtMillis: nowMillis,
        createdAtMillis: nowMillis,
        createdBy: OWNER_UID,
        createdByName: "مجد الدين",
        updatedBy: OWNER_UID,
        version: 1,
        hidden: false,
        editedManually: false,
        contentSig: "member-removal-test",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Remove the viewer from the authoritative family roster, intentionally
  // leaving the member document untouched and still marked ACTIVE.
  await assertSucceeds(
    ownerDb.collection("families").doc(FAMILY_ID).update({
      memberUids: [OWNER_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .doc("EXP-MEMBER-REMOVED")
      .get()
  );
  await assertFails(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .where("readableByUids", "array-contains", VIEWER_UID)
      .get()
  );
  // Former members must not read other members' profile documents, even if
  // those documents retain a stale readableByUids entry for this UID.
  await assertFails(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("members")
      .doc(OWNER_UID)
      .get()
  );
});

test("Expenses accept optional categoryGroup and reject ghost fields on subcollections", async () => {
  await seedFamilyAndMembers();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const nowMillis = Date.now() - 2000;

  // Expense with categoryGroup succeeds
  await assertSucceeds(
    ownerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .doc("EXP-CAT")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID, VIEWER_UID],
        itemName: "خبز",
        itemKey: "خبز",
        beneficiary: "البيت",
        amountMinor: 2500,
        currency: "YER",
        categoryGroup: "مواد غذائية",
        notes: "",
        spentAtMillis: nowMillis,
        createdAtMillis: nowMillis,
        createdBy: OWNER_UID,
        createdByName: "مجد الدين",
        updatedBy: OWNER_UID,
        version: 1,
        hidden: false,
        editedManually: false,
        contentSig: "cat-123",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Ghost field on expense rejected
  await assertFails(
    ownerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .doc("EXP-GHOST")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID, VIEWER_UID],
        itemName: "خبز",
        itemKey: "خبز",
        beneficiary: "البيت",
        amountMinor: 2500,
        currency: "YER",
        notes: "",
        spentAtMillis: nowMillis,
        createdAtMillis: nowMillis,
        createdBy: OWNER_UID,
        createdByName: "مجد الدين",
        updatedBy: OWNER_UID,
        version: 1,
        hidden: false,
        editedManually: false,
        contentSig: "ghost-123",
        shadowFlag: true,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Ghost field on budget rejected
  await assertFails(
    ownerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("budgets")
      .doc("BGT_1")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID],
        itemKey: "خبز",
        displayName: "خبز",
        monthlyBudgetMinor: 10000,
        updatedBy: OWNER_UID,
        extraSecret: "hacked",
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("Blocked member cannot update self or access subcollections; non-existent doc get behaves securely", async () => {
  await seedFamilyAndMembers();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const viewerDb = testEnv.authenticatedContext(VIEWER_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Active member can check existence of missing expense doc cleanly
  await assertSucceeds(
    ownerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .doc("EXP-NONEXISTENT")
      .get()
  );

  // Stranger cannot probe missing expense doc
  await assertFails(
    strangerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("expenses")
      .doc("EXP-NONEXISTENT")
      .get()
  );

  // List on root families or settings subcollection is blocked
  await assertFails(ownerDb.collection("families").get());
  await assertFails(
    ownerDb.collection("families").doc(FAMILY_ID).collection("settings").get()
  );

  // Owner blocks viewer in member doc
  await assertSucceeds(
    ownerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("members")
      .doc(VIEWER_UID)
      .update({ status: "BLOCKED", updatedAt: now })
  );

  // Blocked member cannot self-update lastSeenAtMillis or read settings
  await assertFails(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("members")
      .doc(VIEWER_UID)
      .update({
        lastSeenAtMillis: Date.now() - 500,
        updatedAt: new Date(Date.now() - 500),
      })
  );
  await assertFails(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("settings")
      .doc("main")
      .get()
  );
});

test("Notes, activity, and feedback enforce role integrity, initial status, and UID isolation", async () => {
  await seedFamilyAndMembers();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const viewerDb = testEnv.authenticatedContext(VIEWER_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const nowMillis = Date.now() - 2000;

  // Viewer cannot spoof authorRole = OWNER or pre-fill REPLIED/adminReply on create
  await assertFails(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("notes")
      .doc("NOTE-SPOOF-ROLE")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID, VIEWER_UID],
        text: "ملاحظة",
        authorUid: VIEWER_UID,
        authorName: "علي",
        authorRole: "OWNER",
        type: "GENERAL",
        status: "PENDING",
        createdAtMillis: nowMillis,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertFails(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("notes")
      .doc("NOTE-SPOOF-REPLY")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID, VIEWER_UID],
        text: "ملاحظة",
        authorUid: VIEWER_UID,
        authorName: "علي",
        authorRole: "VIEWER",
        type: "GENERAL",
        status: "REPLIED",
        adminReply: "تم",
        createdAtMillis: nowMillis,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Valid note create by viewer succeeds and owner can reply
  const noteRef = viewerDb
    .collection("families")
    .doc(FAMILY_ID)
    .collection("notes")
    .doc("NOTE-OK");
  await assertSucceeds(
    noteRef.set({
      familyId: FAMILY_ID,
      ownerUid: OWNER_UID,
      readableByUids: [OWNER_UID, VIEWER_UID],
      text: "يرجى مراجعة فاتورة الكهرباء",
      authorUid: VIEWER_UID,
      authorName: "علي",
      authorRole: "VIEWER",
      type: "GENERAL",
      status: "PENDING",
      createdAtMillis: nowMillis,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("notes")
      .doc("NOTE-OK")
      .update({
        status: "REPLIED",
        adminReply: "تمت المراجعة",
        repliedByName: "مجد الدين",
        repliedAtMillis: Date.now() - 1000,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Activity rejects role spoofing, accepts valid viewer activity, and allows owner + author read
  await assertFails(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("activity")
      .doc("ACT-SPOOF")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID, VIEWER_UID],
        uid: VIEWER_UID,
        displayName: "علي",
        role: "OWNER",
        atMillis: nowMillis,
        deviceLabel: "Pixel",
        createdAt: now,
      })
  );
  await assertSucceeds(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("activity")
      .doc("ACT-OK")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID, VIEWER_UID],
        uid: VIEWER_UID,
        displayName: "علي",
        role: "VIEWER",
        atMillis: nowMillis,
        deviceLabel: "Pixel",
        createdAt: now,
      })
  );
  await assertSucceeds(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("activity")
      .doc("ACT-OK")
      .get()
  );
  await assertSucceeds(
    ownerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("activity")
      .doc("ACT-OK")
      .get()
  );

  // Feedback rejects spoofed readableByUids and allows valid submission
  await assertFails(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("feedback")
      .doc("FB-SPOOF")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID, VIEWER_UID, STRANGER_UID],
        uid: VIEWER_UID,
        rating: 5,
        comment: "ممتاز",
        atMillis: nowMillis,
        appVersion: "2.0.7",
        androidVersion: "15",
        locale: "ar",
        createdAt: now,
      })
  );
  await assertSucceeds(
    viewerDb
      .collection("families")
      .doc(FAMILY_ID)
      .collection("feedback")
      .doc("FB-OK")
      .set({
        familyId: FAMILY_ID,
        ownerUid: OWNER_UID,
        readableByUids: [OWNER_UID, VIEWER_UID],
        uid: VIEWER_UID,
        rating: 5,
        comment: "تطبيق مرتب",
        atMillis: nowMillis,
        appVersion: "2.0.7",
        androidVersion: "15",
        locale: "ar",
        createdAt: now,
      })
  );
});

