const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_vault_123";
const BOB_UID = "bob_vault_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user cannot read or write profiles, folders, or notes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notes").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("note_1")
      .set(validNotePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("folders")
      .doc("folder_1")
      .set(validFolderPayload(ALICE_UID))
  );
});

test("Owner can create, read, list, update, and delete encrypted notes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const noteRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("notes")
    .doc("note_01");

  await assertSucceeds(noteRef.set(validNotePayload(ALICE_UID)));
  await assertSucceeds(noteRef.get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").get()
  );

  // Partial update: pin & move to folder
  await assertSucceeds(
    noteRef.update({
      pinned: true,
      folderId: "folder_kantor",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Full encrypted payload update
  await assertSucceeds(
    noteRef.update({
      encryptedPayload: "dXBkYXRlZF9jaXBoZXJ0ZXh0X3BheWxvYWQ=",
      iv: "OTg3NjU0MzIxMDEy",
      charCount: 1200,
      hasAudio: true,
      noteType: "AUDIO",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(noteRef.delete());
});

test("Owner can create, list, update, and delete encrypted folders and vault profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);
  const folderRef = profileRef.collection("folders").doc("folder_01");

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(
    profileRef.update({
      keyCheckToken: "cm90YXRlZF9rZXlfY2hlY2tfdG9rZW5fNDU2",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(folderRef.set(validFolderPayload(ALICE_UID)));
  await assertSucceeds(profileRef.collection("folders").get());
  await assertSucceeds(
    folderRef.update({
      encryptedName: "bmV3X2VuY3J5cHRlZF9uYW1l",
      iv: "MTExMTIyMjIzMzMz",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(folderRef.delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's vault", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("secret_note")
      .set(validNotePayload(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("folders")
      .doc("secret_folder")
      .set(validFolderPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notes").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("secret_note")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("secret_note")
      .update({ pinned: true, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("secret_note")
      .delete()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("folders")
      .doc("secret_folder")
      .get()
  );
});

test("Validation rejects shadow fields, @DocumentId id field, tampered timestamps, immutable mutations, and invalid enums", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const notesCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("notes");

  // Shadow field injection rejected
  await assertFails(
    notesCol.doc("note_ghost").set(validNotePayload(ALICE_UID, { isAdmin: true }))
  );

  // @DocumentId "id" field in payload rejected
  await assertFails(
    notesCol.doc("note_id_field").set(validNotePayload(ALICE_UID, { id: "note_id_field" }))
  );

  // Invalid noteType enum rejected
  await assertFails(
    notesCol.doc("note_bad_enum").set(validNotePayload(ALICE_UID, { noteType: "UNKNOWN" }))
  );

  // Tampered future timestamp rejected
  await assertFails(
    notesCol
      .doc("note_future")
      .set(validNotePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Immutable createdAt & userId mutation rejected on update
  await assertSucceeds(notesCol.doc("note_imm").set(validNotePayload(ALICE_UID)));
  await assertFails(
    notesCol.doc("note_imm").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    notesCol.doc("note_imm").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
