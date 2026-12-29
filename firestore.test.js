const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_owner_001";
const ADMIN_EMAIL = "saputragadel@gmail.com";
const ALICE_UID = "alice_vault_123";
const ALICE_EMAIL = "alice@gmail.com";
const BOB_UID = "bob_vault_456";
const BOB_EMAIL = "bob@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function userContext(uid, email, verified = true) {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: verified,
  });
}

function validGrantPayload(email, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    email,
    displayName: "Pengguna Baru",
    uid: "",
    status: "APPROVED",
    note: "Diizinkan oleh admin",
    grantedBy: ADMIN_EMAIL,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validNotePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    encryptedPayload: "U2FsdGVkX19lbmNyeXB0ZWRfZGF0YV9wYXlsb2Fk",
    iv: "MTIzNDU2Nzg5MDEy",
    encryptionVersion: 1,
    noteType: "TEXT",
    folderId: "",
    colorIndex: 0,
    pinned: false,
    archived: false,
    trashed: false,
    hasAudio: false,
    hasImage: false,
    hasCanvas: false,
    reminderAtMillis: 0,
    charCount: 42,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validFolderPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    encryptedName: "ZW5jcnlwdGVkX2ZvbGRlcl9uYW1l",
    iv: "MTIzNDU2Nzg5MDEy",
    colorIndex: 1,
    sortOrder: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Alice",
    vaultSalt: "c2FsdF8xNl9ieXRlc18xMjM=",
    keyCheckToken: "ZW5jcnlwdGVkX2tleV9jaGVja190b2tlbl8xMjM=",
    encryptionVersion: 1,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

async function seedApprovedUser(email) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("allowed_users")
      .doc(email)
      .set(validGrantPayload(email, { status: "APPROVED" }));
  });
}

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

test("Super Admin (saputragadel@gmail.com) has immediate vault & allowlist management access", async () => {
  const adminDb = adminContext().firestore();

  // Super Admin can use own vault without needing an allowed_users doc
  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).set(validProfilePayload(ADMIN_UID, { displayName: "Admin" }))
  );
  await assertSucceeds(
    adminDb
      .collection("users")
      .doc(ADMIN_UID)
      .collection("notes")
      .doc("admin_note_1")
      .set(validNotePayload(ADMIN_UID))
  );

  // Super Admin auto-bootstrap of own /allowed_users entry succeeds and cannot be deleted
  const ownerGrant = adminDb.collection("allowed_users").doc(ADMIN_EMAIL);
  await assertSucceeds(
    ownerGrant.set(
      validGrantPayload(ADMIN_EMAIL, {
        displayName: "Pemilik Utama",
        uid: ADMIN_UID,
        status: "APPROVED",
        note: "Pemilik Utama (Admin Tetap)",
        grantedBy: ADMIN_EMAIL,
      })
    )
  );
  await assertFails(ownerGrant.delete());

  // Super Admin can pre-approve, list, revoke, and delete another Google account
  const aliceGrant = adminDb.collection("allowed_users").doc(ALICE_EMAIL);
  await assertSucceeds(aliceGrant.set(validGrantPayload(ALICE_EMAIL)));
  await assertSucceeds(adminDb.collection("allowed_users").get());
  await assertSucceeds(
    aliceGrant.update({
      status: "REVOKED",
      note: "Dicabut sementara",
      grantedBy: ADMIN_EMAIL,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(aliceGrant.delete());
});

test("Unverified email spoof of saputragadel@gmail.com is rejected completely", async () => {
  const spoofDb = userContext("attacker_uid", ADMIN_EMAIL, false).firestore();
  await assertFails(spoofDb.collection("allowed_users").get());
  await assertFails(
    spoofDb.collection("allowed_users").doc(ALICE_EMAIL).set(validGrantPayload(ALICE_EMAIL))
  );
  await assertFails(
    spoofDb.collection("users").doc("attacker_uid").set(validProfilePayload("attacker_uid"))
  );
});

test("Unapproved Google user cannot access vault, cannot self-approve, and cannot read other users' allowlist entries", async () => {
  await seedApprovedUser(BOB_EMAIL);
  const aliceDb = userContext(ALICE_UID, ALICE_EMAIL, true).firestore();

  // Cannot create vault or notes while unapproved
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("note_blocked")
      .set(validNotePayload(ALICE_UID))
  );

  // Cannot list allowed_users or read Bob's grant (PII isolation)
  await assertFails(aliceDb.collection("allowed_users").get());
  await assertFails(aliceDb.collection("allowed_users").doc(BOB_EMAIL).get());

  // Cannot self-approve
  await assertFails(
    aliceDb
      .collection("allowed_users")
      .doc(ALICE_EMAIL)
      .set(validGrantPayload(ALICE_EMAIL, { uid: ALICE_UID, status: "APPROVED", grantedBy: ADMIN_EMAIL }))
  );

  // CAN submit own PENDING request and read own grant status
  await assertSucceeds(
    aliceDb.collection("allowed_users").doc(ALICE_EMAIL).set(
      validGrantPayload(ALICE_EMAIL, {
        uid: ALICE_UID,
        status: "PENDING",
        note: "Mohon izin akses",
        grantedBy: "",
      })
    )
  );
  await assertSucceeds(aliceDb.collection("allowed_users").doc(ALICE_EMAIL).get());

  // Cannot self-update PENDING -> APPROVED or delete own grant
  await assertFails(
    aliceDb.collection("allowed_users").doc(ALICE_EMAIL).update({
      status: "APPROVED",
      grantedBy: ADMIN_EMAIL,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("allowed_users").doc(ALICE_EMAIL).delete());
});

test("Admin approves pending user -> approved user gets full isolated vault access; revoking immediately blocks writes", async () => {
  const aliceDb = userContext(ALICE_UID, ALICE_EMAIL, true).firestore();
  const adminDb = adminContext().firestore();

  // Alice submits pending request
  await assertSucceeds(
    aliceDb.collection("allowed_users").doc(ALICE_EMAIL).set(
      validGrantPayload(ALICE_EMAIL, {
        uid: ALICE_UID,
        status: "PENDING",
        note: "Rekan tim",
        grantedBy: "",
      })
    )
  );

  // Admin approves Alice
  await assertSucceeds(
    adminDb.collection("allowed_users").doc(ALICE_EMAIL).update({
      status: "APPROVED",
      grantedBy: ADMIN_EMAIL,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Now Alice can create profile, folder, and encrypted notes
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);
  const folderRef = profileRef.collection("folders").doc("folder_01");
  const noteRef = profileRef.collection("notes").doc("note_01");

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(folderRef.set(validFolderPayload(ALICE_UID)));
  await assertSucceeds(noteRef.set(validNotePayload(ALICE_UID)));
  await assertSucceeds(profileRef.collection("notes").get());
  await assertSucceeds(
    noteRef.update({
      pinned: true,
      folderId: "folder_01",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Admin revokes Alice
  await assertSucceeds(
    adminDb.collection("allowed_users").doc(ALICE_EMAIL).update({
      status: "REVOKED",
      grantedBy: ADMIN_EMAIL,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Alice is immediately blocked from profile reads and note/folder mutations
  await assertFails(profileRef.get());
  await assertFails(
    noteRef.update({ pinned: false, updatedAt: new Date(Date.now() - 50) })
  );
  await assertFails(
    profileRef.collection("notes").doc("note_02").set(validNotePayload(ALICE_UID))
  );
});

test("Cross-user isolation blocks approved Bob from reading or modifying approved Alice's vault", async () => {
  await seedApprovedUser(ALICE_EMAIL);
  await seedApprovedUser(BOB_EMAIL);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("secret_note")
      .set(validNotePayload(ALICE_UID));
  });

  const bobDb = userContext(BOB_UID, BOB_EMAIL, true).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("secret_note")
      .update({ pinned: true, updatedAt: new Date(Date.now() - 500) })
  );
});

test("Validation rejects shadow fields, @DocumentId id field, tampered timestamps, and immutable mutations", async () => {
  await seedApprovedUser(ALICE_EMAIL);
  const aliceDb = userContext(ALICE_UID, ALICE_EMAIL, true).firestore();
  const notesCol = aliceDb.collection("users").doc(ALICE_UID).collection("notes");

  await assertFails(
    notesCol.doc("note_ghost").set(validNotePayload(ALICE_UID, { isAdmin: true }))
  );
  await assertFails(
    notesCol.doc("note_id_field").set(validNotePayload(ALICE_UID, { id: "note_id_field" }))
  );
  await assertFails(
    notesCol.doc("note_future").set(validNotePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );
  await assertSucceeds(notesCol.doc("note_imm").set(validNotePayload(ALICE_UID)));
  await assertFails(
    notesCol.doc("note_imm").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
