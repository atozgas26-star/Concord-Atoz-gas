const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_ragavan_uid";
const STAFF_NADEEM_UID = "staff_nadeem_uid";
const OUTSIDER_UID = "outsider_uid";
const WORKSPACE_ID = "concord_atoz_gas";
const INVITE_CODE = "CONCORD2026";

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

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

function getAdminDb() {
  return testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "atozgas26@gmail.com",
      email_verified: true,
    })
    .firestore();
}

async function seedWorkspaceWithAdminAndInvite() {
  const adminDb = getAdminDb();
  const ts = pastDate(10000);

  await assertSucceeds(
    adminDb.collection("users").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      displayName: "Ragavan",
      email: "atozgas26@gmail.com",
      role: "ADMIN",
      activeWorkspaceId: WORKSPACE_ID,
      linkedStaffUsername: "admin_ragavan",
      linkedStaffRole: "ADMIN",
      autoDriveBackupEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("workspace_invites").doc(INVITE_CODE).set({
      workspaceId: WORKSPACE_ID,
      ownerUid: ADMIN_UID,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).set({
      companyName: "CONCORD & A TO Z GAS",
      ownerUid: ADMIN_UID,
      memberUids: [ADMIN_UID],
      activeInviteCode: INVITE_CODE,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  return { adminDb, ts };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate();

  await assertFails(unauthDb.collection("users").doc(ADMIN_UID).get());
  await assertFails(unauthDb.collection("workspaces").doc(WORKSPACE_ID).get());
  await assertFails(
    unauthDb.collection("workspaces").where("memberUids", "array-contains", ADMIN_UID).get()
  );
  await assertFails(unauthDb.collection("workspace_invites").doc(INVITE_CODE).get());
  await assertFails(
    unauthDb.collection("users").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      displayName: "Anon",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("User profile enforces role distinction, anti-privilege-escalation, owner isolation, and rejects ghost fields", async () => {
  const aliceDb = getAdminDb();
  const bobDb = testEnv.authenticatedContext(STAFF_NADEEM_UID, {
    email: "nadeem@example.com",
    email_verified: true,
  }).firestore();
  const ts = pastDate(8000);

  // Bootstrapped Admin creates ADMIN user profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      displayName: "Ragavan",
      email: "atozgas26@gmail.com",
      role: "ADMIN",
      activeWorkspaceId: WORKSPACE_ID,
      linkedStaffUsername: "admin_ragavan",
      linkedStaffRole: "ADMIN",
      autoDriveBackupEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Staff CANNOT self-create profile with role=ADMIN
  await assertFails(
    bobDb.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      email: "nadeem@example.com",
      role: "ADMIN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Staff CAN create profile with role=STAFF
  await assertSucceeds(
    bobDb.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      email: "nadeem@example.com",
      role: "STAFF",
      linkedStaffUsername: "nadeem",
      linkedStaffRole: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Staff CANNOT escalate their own role or linkedStaffRole to ADMIN
  await assertFails(
    bobDb.collection("users").doc(STAFF_NADEEM_UID).update({
      role: "ADMIN",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(STAFF_NADEEM_UID).update({
      linkedStaffRole: "ADMIN",
      updatedAt: pastDate(1000),
    })
  );

  // Invalid linkedStaffRole fails
  await assertFails(
    aliceDb.collection("users").doc(ADMIN_UID).update({
      linkedStaffRole: "SUPERADMIN",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read/write blocked for Staff
  await assertFails(bobDb.collection("users").doc(ADMIN_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ADMIN_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );

  // Ghost field & future timestamp rejected
  await assertFails(
    bobDb.collection("users").doc("staff_2").set({
      userId: "staff_2",
      displayName: "Sajan",
      role: "STAFF",
      isAdmin: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(STAFF_NADEEM_UID).update({
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );
});

test("Workspace invite cannot be listed; staff joins workspace using active invite code", async () => {
  await seedWorkspaceWithAdminAndInvite();
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await assertFails(staffDb.collection("workspace_invites").get());
  await assertSucceeds(staffDb.collection("workspace_invites").doc(INVITE_CODE).get());

  await assertFails(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID],
      lastJoinInviteCode: "WRONGCODE",
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID],
      lastJoinInviteCode: INVITE_CODE,
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(outsiderDb.collection("workspaces").doc(WORKSPACE_ID).get());
  await assertFails(outsiderDb.collection("workspaces").get());
  await assertSucceeds(
    staffDb.collection("workspaces").where("memberUids", "array-contains", STAFF_NADEEM_UID).get()
  );
});

test("Email spoofing test: unverified admin email does not bypass membership", async () => {
  await seedWorkspaceWithAdminAndInvite();
  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "atozgas26@gmail.com",
      email_verified: false,
    })
    .firestore();

  await assertFails(spoofedDb.collection("workspaces").doc(WORKSPACE_ID).get());
});

test("Master data & Staff online transaction sync enforces Admin-only deletions/edits and Staff scope", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await assertSucceeds(
    staffDb.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID],
      lastJoinInviteCode: INVITE_CODE,
      updatedAt: pastDate(1000),
    })
  );

  const members = [ADMIN_UID, STAFF_NADEEM_UID];

  // Admin creates product; Staff cannot create products
  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("products")
      .doc("prod_1")
      .set({
        localId: 1,
        category: "INDUSTRIAL_GAS",
        name: "Oxygen",
        sortOrder: 101,
        active: true,
        memberUids: members,
        updatedByUid: ADMIN_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertFails(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("products")
      .doc("prod_staff_hack")
      .set({
        localId: 99,
        category: "INDUSTRIAL_GAS",
        name: "HackGas",
        sortOrder: 999,
        active: true,
        memberUids: members,
        updatedByUid: STAFF_NADEEM_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Staff records online transaction (Nadeem selling Oxygen)
  const txId = "tx_1700000000_nadeem";
  await assertSucceeds(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("transactions")
      .doc(txId)
      .set({
        clientTxId: txId,
        businessDate: "2026-11-24",
        clientTimestampMs: Date.now() - 1000,
        type: "VEHICLE_CUSTOMER_SALE",
        productId: 1,
        vehicleId: 1,
        vehicleName: "NADEEM",
        staffId: 2,
        staffName: "Nadeem",
        quantity: 4,
        notes: "Morning customer delivery",
        createdByUid: STAFF_NADEEM_UID,
        memberUids: members,
        createdAt: pastDate(1000),
        updatedAt: pastDate(1000),
      })
  );

  // Staff CAN record Vehicle-to-Vehicle Full & Empty transfers
  await assertSucceeds(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("transactions")
      .doc("tx_v2v_full_out_001")
      .set({
        clientTxId: "tx_v2v_full_out_001",
        businessDate: "2026-11-25",
        clientTimestampMs: Date.now() - 900,
        type: "VEHICLE_TRANSFER_FULL_OUT",
        productId: 1,
        vehicleId: 1,
        vehicleName: "NADEEM",
        staffId: 2,
        staffName: "Nadeem",
        quantity: 3,
        notes: "Transfer Full → ARAFATH",
        createdByUid: STAFF_NADEEM_UID,
        memberUids: members,
        createdAt: pastDate(900),
        updatedAt: pastDate(900),
      })
  );
  await assertSucceeds(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("transactions")
      .doc("tx_v2v_empty_in_001")
      .set({
        clientTxId: "tx_v2v_empty_in_001",
        businessDate: "2026-11-25",
        clientTimestampMs: Date.now() - 800,
        type: "VEHICLE_TRANSFER_EMPTY_IN",
        productId: 1,
        vehicleId: 2,
        vehicleName: "ARAFATH",
        staffId: 2,
        staffName: "Nadeem",
        quantity: 2,
        notes: "Transfer Empty ← NADEEM",
        createdByUid: STAFF_NADEEM_UID,
        memberUids: members,
        createdAt: pastDate(800),
        updatedAt: pastDate(800),
      })
  );

  // Staff CANNOT forge a STORE_PURCHASE_FULL transaction
  await assertFails(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("transactions")
      .doc("tx_staff_store_hack")
      .set({
        clientTxId: "tx_staff_store_hack",
        businessDate: "2026-11-24",
        clientTimestampMs: Date.now() - 1000,
        type: "STORE_PURCHASE_FULL",
        productId: 1,
        staffId: 2,
        staffName: "Nadeem",
        quantity: 50,
        purchaseCompanyName: "Fake Supplier",
        notes: "",
        createdByUid: STAFF_NADEEM_UID,
        memberUids: members,
        createdAt: pastDate(1000),
        updatedAt: pastDate(1000),
      })
  );

  // Staff CANNOT edit or delete recorded transactions
  await assertFails(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("transactions")
      .doc(txId)
      .update({
        quantity: 99,
        updatedAt: pastDate(500),
      })
  );
  await assertFails(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("transactions")
      .doc(txId)
      .delete()
  );

  // Filtered query succeeds; unfiltered fails
  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("transactions")
      .where("memberUids", "array-contains", ADMIN_UID)
      .get()
  );
  await assertFails(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("transactions").get()
  );

  // Outsider cannot read or delete
  await assertFails(
    outsiderDb.collection("workspaces").doc(WORKSPACE_ID).collection("transactions").doc(txId).get()
  );

  // Admin can delete a transaction
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("transactions").doc(txId).delete()
  );
});

test("Restricted Admin Settings and Admin Reports block Staff reads and writes", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();

  await assertSucceeds(
    staffDb.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID],
      lastJoinInviteCode: INVITE_CODE,
      updatedAt: pastDate(1000),
    })
  );

  // Admin writes sensitive settings (Google Drive auto-backup config)
  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("admin_settings")
      .doc("drive_backup")
      .set({
        settingId: "drive_backup",
        autoDriveBackupEnabled: true,
        lastDriveBackupAtMs: Date.now() - 2000,
        lastDriveFileId: "1abcDriveFileId",
        lastDriveBackupStatus: "Backed up to Google Drive",
        driveAccountEmail: "atozgas26@gmail.com",
        adminLoginUsername: "admin_ragavan",
        adminPasswordHash: "pbkdf2$120000$c2FsdA==$aGFzaA==",
        adminRecoveryEmail: "atozgas26@gmail.com",
        updatedByUid: ADMIN_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Admin updates password hash, username & Owner View password hash
  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("admin_settings")
      .doc("drive_backup")
      .update({
        adminLoginUsername: "ragavan_admin",
        adminPasswordHash: "pbkdf2$120000$bmV3c2FsdA==$bmV3aGFzaA==",
        adminRecoveryEmail: "atozgas26@gmail.com",
        ownerViewPasswordHash: "pbkdf2$120000$b3duZXJzYWx0$b3duZXJoYXNo",
        updatedByUid: ADMIN_UID,
        updatedAt: pastDate(400),
      })
  );

  // Admin reads settings
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("admin_settings").doc("drive_backup").get()
  );

  // Staff logs own sign-in event -> succeeds
  const loginEventId = "login_20261125_abc12345";
  await assertSucceeds(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("staff_login_events")
      .doc(loginEventId)
      .set({
        eventId: loginEventId,
        staffId: 2,
        staffName: "Nadeem",
        vehicleName: "NADEEM",
        loginTimestampMs: Date.now() - 500,
        loginByUid: STAFF_NADEEM_UID,
        createdAt: ts,
      })
  );

  // Staff CANNOT spoof another UID on staff_login_events
  await assertFails(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("staff_login_events")
      .doc("login_spoof_001")
      .set({
        eventId: "login_spoof_001",
        staffId: 2,
        staffName: "Nadeem",
        vehicleName: "NADEEM",
        loginTimestampMs: Date.now() - 500,
        loginByUid: ADMIN_UID,
        createdAt: ts,
      })
  );

  // Staff CANNOT read, list, update, or delete staff_login_events
  await assertFails(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("staff_login_events").doc(loginEventId).get()
  );
  await assertFails(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("staff_login_events").get()
  );
  await assertFails(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("staff_login_events")
      .doc(loginEventId)
      .update({ staffName: "Tampered" })
  );

  // Admin CAN list, read, and delete staff_login_events (immutable -> cannot update)
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("staff_login_events").get()
  );
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("staff_login_events").doc(loginEventId).get()
  );
  await assertFails(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("staff_login_events")
      .doc(loginEventId)
      .update({ staffName: "Edited" })
  );
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("staff_login_events").doc(loginEventId).delete()
  );

  // Staff CANNOT read, list, create, update, or delete admin_settings (including admin credentials)
  await assertFails(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("admin_settings").doc("drive_backup").get()
  );
  await assertFails(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("admin_settings").get()
  );
  await assertFails(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("admin_settings")
      .doc("drive_backup")
      .update({
        adminPasswordHash: "pbkdf2$120000$aGFjaw==$aGFjaw==",
        updatedByUid: STAFF_NADEEM_UID,
        updatedAt: pastDate(300),
      })
  );

  // Admin creates and reads sensitive admin_reports snapshot
  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("admin_reports")
      .doc("PURCHASE_REGISTER_2026_11")
      .set({
        reportId: "PURCHASE_REGISTER_2026_11",
        reportType: "PURCHASE_REGISTER",
        reportTitle: "Purchase & Complaint Report (Monthly)",
        subtitle: "Full: 120 | Empty: 30",
        businessDate: "2026-11-25",
        yearMonth: "2026-11",
        generatedBy: "Ragavan",
        rowCount: 15,
        summaryTotals: "TOTAL | 15 Entries | 150",
        driveFileId: "driveReportId123",
        createdByUid: ADMIN_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("admin_reports")
      .doc("STAFF_PRODUCT_SALES_2026_11")
      .set({
        reportId: "STAFF_PRODUCT_SALES_2026_11",
        reportType: "STAFF_PRODUCT_SALES",
        reportTitle: "Staff Sales Report — Product / Cylinder Wise",
        subtitle: "Monthly (2026-11) • Sold: 42",
        businessDate: "2026-11-25",
        yearMonth: "2026-11",
        generatedBy: "Ragavan",
        rowCount: 8,
        summaryTotals: "TOTAL | 8 Entries | 42",
        createdByUid: ADMIN_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("admin_reports")
      .doc("PURCHASE_COMPANY_PRODUCT_2026_11")
      .set({
        reportId: "PURCHASE_COMPANY_PRODUCT_2026_11",
        reportType: "PURCHASE_COMPANY_PRODUCT",
        reportTitle: "Purchase Company Report — Product / Cylinder Wise",
        subtitle: "Monthly (2026-11) • Full: 80 | Empty: 10",
        businessDate: "2026-11-25",
        yearMonth: "2026-11",
        generatedBy: "Ragavan",
        rowCount: 6,
        summaryTotals: "TOTAL | 6 Cylinders | 90",
        createdByUid: ADMIN_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("admin_reports").get()
  );

  // Staff CANNOT read, list, create, update, or delete admin_reports
  await assertFails(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("admin_reports")
      .doc("PURCHASE_REGISTER_2026_11")
      .get()
  );
  await assertFails(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("admin_reports").get()
  );
  await assertFails(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("admin_reports")
      .doc("STAFF_REPORT_HACK")
      .set({
        reportId: "STAFF_REPORT_HACK",
        reportType: "MONTHLY_SALES",
        reportTitle: "Hacked",
        subtitle: "",
        businessDate: "2026-11-25",
        yearMonth: "2026-11",
        generatedBy: "Nadeem",
        rowCount: 1,
        summaryTotals: "0",
        createdByUid: STAFF_NADEEM_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );
});

test("Staff cannot modify staff_accounts PINs, opening stocks, or vehicles", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();

  await assertSucceeds(
    staffDb.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID],
      lastJoinInviteCode: INVITE_CODE,
      updatedAt: pastDate(1000),
    })
  );

  const members = [ADMIN_UID, STAFF_NADEEM_UID];

  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("staff_accounts")
      .doc("user_admin_ragavan")
      .set({
        localId: 1,
        username: "admin_ragavan",
        displayName: "Ragavan",
        role: "ADMIN",
        pin: "1725",
        active: true,
        memberUids: members,
        updatedByUid: ADMIN_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertFails(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("staff_accounts")
      .doc("user_admin_ragavan")
      .update({
        pin: "9999",
        updatedByUid: STAFF_NADEEM_UID,
        updatedAt: pastDate(500),
      })
  );

  await assertFails(
    staffDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("openings")
      .doc("open_STORE_0_1")
      .set({
        scope: "STORE",
        vehicleId: 0,
        productId: 1,
        openingFull: 500,
        openingEmpty: 20,
        updatedBy: "Nadeem",
        memberUids: members,
        updatedByUid: STAFF_NADEEM_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    adminDb
      .collection("workspaces")
      .doc(WORKSPACE_ID)
      .collection("staff_accounts")
      .doc("user_admin_ragavan")
      .update({
        pin: "2468",
        updatedByUid: ADMIN_UID,
        updatedAt: pastDate(400),
      })
  );
});

test("Duty attendance, pending store transfer approvals, bell notifications, team/admin chat, and typing status enforce role isolation", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await assertSucceeds(
    staffDb.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID],
      lastJoinInviteCode: INVITE_CODE,
      updatedAt: pastDate(1000),
    })
  );
  const members = [ADMIN_UID, STAFF_NADEEM_UID];

  // 1. Staff records daily duty attendance punch in/out
  const attRef = staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("staff_attendance").doc("att_2026_11_26_2");
  await assertSucceeds(
    attRef.set({
      attendanceId: "att_2026_11_26_2",
      businessDate: "2026-11-26",
      staffId: 2,
      staffName: "Nadeem",
      vehicleName: "NADEEM",
      dutyStartMs: Date.now() - 3600000,
      lunchOutMs: 0,
      lunchInMs: 0,
      dutyCloseMs: 0,
      updatedAtMs: Date.now() - 500,
      updatedByUid: STAFF_NADEEM_UID,
      memberUids: members,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    attRef.update({
      lunchOutMs: Date.now() - 1000,
      updatedAtMs: Date.now() - 200,
      updatedByUid: STAFF_NADEEM_UID,
      updatedAt: pastDate(200),
    })
  );
  // Staff cannot delete attendance records; Admin can
  await assertFails(attRef.delete());

  // 2. Staff submits PENDING store-to-vehicle full request -> cannot self-approve -> Admin accepts
  const reqId = "req_store_full_001";
  const staffReqRef = staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("pending_store_transfers").doc(reqId);
  const adminReqRef = adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("pending_store_transfers").doc(reqId);

  // Staff cannot create pre-approved request
  await assertFails(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("pending_store_transfers").doc("req_hack_approved").set({
      requestId: "req_hack_approved",
      businessDate: "2026-11-26",
      direction: "STORE_TO_VEHICLE_FULL",
      vehicleId: 1,
      vehicleName: "NADEEM",
      productId: 1,
      productName: "Oxygen",
      productCategory: "INDUSTRIAL_GAS",
      quantity: 10,
      staffId: 2,
      staffName: "Nadeem",
      notes: "",
      status: "APPROVED",
      requestedAtMs: Date.now() - 1000,
      reviewedAtMs: 0,
      reviewedBy: "",
      reviewNotes: "",
      createdByUid: STAFF_NADEEM_UID,
      memberUids: members,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Staff creates valid PENDING request
  await assertSucceeds(
    staffReqRef.set({
      requestId: reqId,
      businessDate: "2026-11-26",
      direction: "STORE_TO_VEHICLE_FULL",
      vehicleId: 1,
      vehicleName: "NADEEM",
      productId: 1,
      productName: "Oxygen",
      productCategory: "INDUSTRIAL_GAS",
      quantity: 10,
      staffId: 2,
      staffName: "Nadeem",
      notes: "Morning load",
      status: "PENDING",
      requestedAtMs: Date.now() - 1000,
      reviewedAtMs: 0,
      reviewedBy: "",
      reviewNotes: "",
      createdByUid: STAFF_NADEEM_UID,
      memberUids: members,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Staff CANNOT approve their own pending request
  await assertFails(
    staffReqRef.update({
      status: "APPROVED",
      reviewedAtMs: Date.now() - 100,
      reviewedBy: "Nadeem",
      reviewNotes: "Self approved",
      updatedAt: pastDate(100),
    })
  );

  // Admin CAN approve the pending request
  await assertSucceeds(
    adminReqRef.update({
      status: "APPROVED",
      reviewedAtMs: Date.now() - 100,
      reviewedBy: "Ragavan",
      reviewNotes: "Verified at store",
      updatedAt: pastDate(100),
    })
  );

  // 3. Universal Bell Notification (immutable once created)
  const notifRef = staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("app_notifications").doc("notif_extra_001");
  await assertSucceeds(
    notifRef.set({
      notifId: "notif_extra_001",
      targetScope: "STAFF",
      targetStaffId: 5,
      category: "TRANSFER_EXTRA",
      title: "Extra Cylinders Collected",
      message: "NADEEM transferred 5 + Extra Full +3 to SIVAN",
      isUrgent: true,
      createdAtMs: Date.now() - 500,
      createdByUid: STAFF_NADEEM_UID,
      memberUids: members,
      createdAt: ts,
    })
  );
  await assertFails(notifRef.update({ title: "Tampered" }));

  // 4. Team & Admin-Owner Chat: Staff can post/read TEAM_CHAT but is strictly blocked from ADMIN_OWNER
  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("chat_messages").doc("msg_team_001").set({
      messageId: "msg_team_001",
      channel: "TEAM_CHAT",
      senderId: 2,
      senderName: "Nadeem",
      senderRole: "STAFF",
      message: "On route to customer",
      isImportant: false,
      createdAtMs: Date.now() - 500,
      createdByUid: STAFF_NADEEM_UID,
      memberUids: members,
      createdAt: ts,
    })
  );
  await assertFails(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("chat_messages").doc("msg_private_hack").set({
      messageId: "msg_private_hack",
      channel: "ADMIN_OWNER",
      senderId: 2,
      senderName: "Nadeem",
      senderRole: "STAFF",
      message: "Trying private channel",
      isImportant: false,
      createdAtMs: Date.now() - 500,
      createdByUid: STAFF_NADEEM_UID,
      memberUids: members,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("chat_messages").doc("msg_admin_owner_001").set({
      messageId: "msg_admin_owner_001",
      channel: "ADMIN_OWNER",
      senderId: 1,
      senderName: "Ragavan",
      senderRole: "ADMIN",
      message: "Private audit update for Owner",
      isImportant: true,
      createdAtMs: Date.now() - 400,
      createdByUid: ADMIN_UID,
      memberUids: members,
      createdAt: ts,
    })
  );
  // Staff cannot read ADMIN_OWNER message or list unfiltered chat_messages
  await assertFails(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("chat_messages").doc("msg_admin_owner_001").get()
  );
  await assertFails(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("chat_messages")
      .where("memberUids", "array-contains", STAFF_NADEEM_UID).get()
  );
  // Staff CAN list filtered TEAM_CHAT messages; Admin can list all
  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("chat_messages")
      .where("memberUids", "array-contains", STAFF_NADEEM_UID)
      .where("channel", "==", "TEAM_CHAT")
      .get()
  );
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("chat_messages")
      .where("memberUids", "array-contains", ADMIN_UID)
      .get()
  );

  // 5. Typing status & outsider isolation
  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("typing_status").doc(`typing_${STAFF_NADEEM_UID}`).set({
      typingId: `typing_${STAFF_NADEEM_UID}`,
      channel: "TEAM_CHAT",
      senderName: "Nadeem",
      senderRole: "STAFF",
      isTyping: true,
      updatedAtMs: Date.now() - 100,
      updatedByUid: STAFF_NADEEM_UID,
    })
  );
  await assertFails(
    outsiderDb.collection("workspaces").doc(WORKSPACE_ID).collection("typing_status").doc(`typing_${STAFF_NADEEM_UID}`).get()
  );
  // Admin can archive STAFF_WORK_HOURS report
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("admin_reports").doc("STAFF_WORK_HOURS_2026_11_26").set({
      reportId: "STAFF_WORK_HOURS_2026_11_26",
      reportType: "STAFF_WORK_HOURS",
      reportTitle: "Daily Staff Work Hours Report",
      subtitle: "Date: 2026-11-26 • Active Staff: 1",
      businessDate: "2026-11-26",
      yearMonth: "2026-11",
      generatedBy: "Ragavan",
      rowCount: 7,
      summaryTotals: "TOTAL | 1 Punched | 9h 00m",
      createdByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Full Return to Store and Customer Product Change (Full-to-Full, Empty-to-Empty, Return Empty) enforce role scopes", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();

  await assertSucceeds(
    staffDb.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID],
      lastJoinInviteCode: INVITE_CODE,
      updatedAt: pastDate(1000),
    })
  );
  const members = [ADMIN_UID, STAFF_NADEEM_UID];

  // Staff submits PENDING Full Return to Store request (VEHICLE_TO_STORE_FULL)
  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("pending_store_transfers").doc("req_full_return_001").set({
      requestId: "req_full_return_001",
      businessDate: "2026-11-26",
      direction: "VEHICLE_TO_STORE_FULL",
      vehicleId: 1,
      vehicleName: "NADEEM",
      productId: 1,
      productName: "Oxygen",
      productCategory: "INDUSTRIAL_GAS",
      quantity: 4,
      staffId: 2,
      staffName: "Nadeem",
      notes: "End of shift full return",
      status: "PENDING",
      requestedAtMs: Date.now() - 800,
      reviewedAtMs: 0,
      reviewedBy: "",
      reviewNotes: "",
      createdByUid: STAFF_NADEEM_UID,
      memberUids: members,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Staff records vehicle Customer Product Change (Full->Full & Empty->Empty)
  for (const [id, txType] of [
    ["tx_veh_chg_f_in", "VEHICLE_CUSTOMER_CHANGE_FULL_IN"],
    ["tx_veh_chg_f_out", "VEHICLE_CUSTOMER_CHANGE_FULL_OUT"],
    ["tx_veh_chg_e_in", "VEHICLE_CUSTOMER_CHANGE_EMPTY_IN"],
    ["tx_veh_chg_e_out", "VEHICLE_CUSTOMER_CHANGE_EMPTY_OUT"],
  ]) {
    await assertSucceeds(
      staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("transactions").doc(id).set({
        clientTxId: id,
        businessDate: "2026-11-26",
        clientTimestampMs: Date.now() - 500,
        type: txType,
        productId: 1,
        vehicleId: 1,
        vehicleName: "NADEEM",
        staffId: 2,
        staffName: "Nadeem",
        quantity: 2,
        customerName: "Al Noor Metals",
        notes: "Customer cylinder change",
        createdByUid: STAFF_NADEEM_UID,
        memberUids: members,
        createdAt: ts,
        updatedAt: ts,
      })
    );
  }

  // Staff CANNOT write store-level customer product change or store empty return
  await assertFails(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("transactions").doc("tx_staff_store_chg_hack").set({
      clientTxId: "tx_staff_store_chg_hack",
      businessDate: "2026-11-26",
      clientTimestampMs: Date.now() - 500,
      type: "STORE_CUSTOMER_CHANGE_FULL_OUT",
      productId: 1,
      staffId: 2,
      staffName: "Nadeem",
      quantity: 2,
      customerName: "Al Noor Metals",
      notes: "Unauthorized store swap",
      createdByUid: STAFF_NADEEM_UID,
      memberUids: members,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin CAN record Full Return to Store & Store-level Customer Product Change & Return Empty
  for (const [id, txType] of [
    ["tx_admin_full_ret", "VEHICLE_FULL_RETURN_TO_STORE"],
    ["tx_admin_store_e_ret", "STORE_EMPTY_FROM_CUSTOMER"],
    ["tx_admin_store_chg_f_in", "STORE_CUSTOMER_CHANGE_FULL_IN"],
    ["tx_admin_store_chg_f_out", "STORE_CUSTOMER_CHANGE_FULL_OUT"],
    ["tx_admin_store_chg_e_in", "STORE_CUSTOMER_CHANGE_EMPTY_IN"],
    ["tx_admin_store_chg_e_out", "STORE_CUSTOMER_CHANGE_EMPTY_OUT"],
  ]) {
    await assertSucceeds(
      adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("transactions").doc(id).set({
        clientTxId: id,
        businessDate: "2026-11-26",
        clientTimestampMs: Date.now() - 400,
        type: txType,
        productId: 1,
        staffId: 1,
        staffName: "Ragavan",
        quantity: 2,
        customerName: "Al Noor Metals",
        notes: "Admin store exchange",
        createdByUid: ADMIN_UID,
        memberUids: members,
        createdAt: ts,
        updatedAt: ts,
      })
    );
  }
});

test("OWNER_VIEW has executive read-only access and is DENIED all writes across every workspace collection", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const OWNER_UID = "owner_exec_001";
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();

  // Seed OWNER_VIEW profile via admin bypass (since self-signup creates STAFF)
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Executive Owner",
      role: "OWNER_VIEW",
      activeWorkspaceId: WORKSPACE_ID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, OWNER_UID],
      updatedAt: ts,
    });
  });

  const members = [ADMIN_UID, OWNER_UID];

  // Admin seeds an LPG_EXCHANGE_REPORT, a security log, a registered device, and a protected Owner UAE mobile
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("admin_reports").doc("rep_lpg_001").set({
      reportId: "rep_lpg_001",
      reportType: "LPG_EXCHANGE_REPORT",
      reportTitle: "LPG Full & Empty Exchange Report",
      subtitle: "Arab Gas & Emirates Gas",
      businessDate: "2026-11-27",
      yearMonth: "2026-11",
      generatedBy: "Ragavan",
      rowCount: 3,
      summaryTotals: "Delivered 5 | Returned 4",
      createdByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("authorized_mobiles").doc("mob_971501234567").set({
      mobileId: "mob_971501234567",
      phoneE164: "+971501234567",
      displayName: "Concord Owner",
      role: "OWNER_VIEW",
      allowedFeaturesCsv: "MY_VEHICLE_STOCK",
      isActive: true,
      isProtectedOwner: true,
      createdAtMs: Date.now() - 1000,
      updatedAtMs: Date.now() - 1000,
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("security_logs").doc("sec_log_001").set({
      logId: "sec_log_001",
      eventType: "LOGIN_SUCCESS",
      role: "ADMIN",
      actorName: "Ragavan",
      phoneE164: "+971509876543",
      deviceLabel: "Samsung S24",
      details: "Signed in",
      isAlert: false,
      timestampMs: Date.now() - 1000,
      createdByUid: ADMIN_UID,
      createdAt: ts,
    })
  );

  // OWNER_VIEW CAN read executive reports, authorized mobiles, and security logs
  await assertSucceeds(ownerDb.collection("workspaces").doc(WORKSPACE_ID).collection("admin_reports").doc("rep_lpg_001").get());
  await assertSucceeds(ownerDb.collection("workspaces").doc(WORKSPACE_ID).collection("authorized_mobiles").doc("mob_971501234567").get());
  await assertSucceeds(ownerDb.collection("workspaces").doc(WORKSPACE_ID).collection("security_logs").doc("sec_log_001").get());

  // OWNER_VIEW is DENIED writing transactions, attendance, notifications, security logs, or mobiles
  await assertFails(
    ownerDb.collection("workspaces").doc(WORKSPACE_ID).collection("transactions").doc("tx_owner_write_blocked").set({
      clientTxId: "tx_owner_write_blocked",
      businessDate: "2026-11-27",
      clientTimestampMs: Date.now() - 500,
      type: "VEHICLE_CUSTOMER_SALE",
      productId: 1,
      vehicleId: 1,
      vehicleName: "NADEEM",
      staffId: 1,
      staffName: "Owner",
      quantity: 1,
      notes: "Should fail",
      createdByUid: OWNER_UID,
      memberUids: members,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    ownerDb.collection("workspaces").doc(WORKSPACE_ID).collection("security_logs").doc("sec_owner_blocked").set({
      logId: "sec_owner_blocked",
      eventType: "LOGIN_SUCCESS",
      role: "OWNER_VIEW",
      actorName: "Owner",
      phoneE164: "",
      deviceLabel: "Pixel",
      details: "Blocked write",
      isAlert: false,
      timestampMs: Date.now() - 500,
      createdByUid: OWNER_UID,
      createdAt: ts,
    })
  );

  await assertFails(
    ownerDb.collection("workspaces").doc(WORKSPACE_ID).collection("app_notifications").doc("notif_owner_blocked").set({
      notifId: "notif_owner_blocked",
      targetScope: "ALL",
      targetStaffId: 0,
      category: "INFO",
      title: "Blocked",
      message: "Owner cannot write",
      isUrgent: false,
      createdAtMs: Date.now() - 500,
      createdByUid: OWNER_UID,
      memberUids: members,
      createdAt: ts,
    })
  );

  // Admin CANNOT update or delete a Protected Owner mobile record!
  await assertFails(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("authorized_mobiles").doc("mob_971501234567").update({
      isActive: false,
      updatedAtMs: Date.now(),
      updatedByUid: ADMIN_UID,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("authorized_mobiles").doc("mob_971501234567").delete()
  );

  // Admin CAN manage non-protected Staff UAE mobile records (and invalid non-UAE numbers are rejected)
  await assertFails(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("authorized_mobiles").doc("mob_invalid").set({
      mobileId: "mob_invalid",
      phoneE164: "+15551234567",
      displayName: "Invalid US Phone",
      role: "STAFF",
      allowedFeaturesCsv: "MY_VEHICLE_STOCK",
      isActive: true,
      isProtectedOwner: false,
      createdAtMs: Date.now() - 500,
      updatedAtMs: Date.now() - 500,
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("authorized_mobiles").doc("mob_971551112222").set({
      mobileId: "mob_971551112222",
      phoneE164: "+971551112222",
      displayName: "Nadeem",
      role: "STAFF",
      staffUserId: 2,
      allowedFeaturesCsv: "MY_VEHICLE_STOCK,LPG_EXCHANGE",
      isActive: true,
      isProtectedOwner: false,
      createdAtMs: Date.now() - 500,
      updatedAtMs: Date.now() - 500,
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Security logs are immutable (update denied even for Admin)
  await assertFails(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("security_logs").doc("sec_log_001").update({
      details: "Tampered log",
    })
  );
});

test("Damaged Stock transaction types and Registered Device revocation enforce role bounds", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();

  await assertSucceeds(
    staffDb.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID],
      lastJoinInviteCode: INVITE_CODE,
      updatedAt: pastDate(1000),
    })
  );
  const members = [ADMIN_UID, STAFF_NADEEM_UID];

  // Staff CAN record VEHICLE_DAMAGED_ADD, CANNOT record STORE_DAMAGED_ADD
  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("transactions").doc("tx_veh_dmg_001").set({
      clientTxId: "tx_veh_dmg_001",
      businessDate: "2026-11-27",
      clientTimestampMs: Date.now() - 500,
      type: "VEHICLE_DAMAGED_ADD",
      productId: 1,
      vehicleId: 1,
      vehicleName: "NADEEM",
      staffId: 2,
      staffName: "Nadeem",
      quantity: 1,
      notes: "Valve leak",
      createdByUid: STAFF_NADEEM_UID,
      memberUids: members,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("transactions").doc("tx_store_dmg_hack").set({
      clientTxId: "tx_store_dmg_hack",
      businessDate: "2026-11-27",
      clientTimestampMs: Date.now() - 500,
      type: "STORE_DAMAGED_ADD",
      productId: 1,
      staffId: 2,
      staffName: "Nadeem",
      quantity: 1,
      notes: "Staff cannot mutate store damaged stock",
      createdByUid: STAFF_NADEEM_UID,
      memberUids: members,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin CAN record STORE_DAMAGED_ADD
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("transactions").doc("tx_store_dmg_001").set({
      clientTxId: "tx_store_dmg_001",
      businessDate: "2026-11-27",
      clientTimestampMs: Date.now() - 400,
      type: "STORE_DAMAGED_ADD",
      productId: 1,
      staffId: 1,
      staffName: "Ragavan",
      quantity: 2,
      notes: "Dented base",
      createdByUid: ADMIN_UID,
      memberUids: members,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Staff registers own device (isRevoked=false); Admin can revoke it
  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("registered_devices").doc("dev_nadeem_01").set({
      deviceId: "dev_nadeem_01",
      deviceLabel: "Samsung A55",
      phoneE164: "+971551112222",
      userId: 2,
      displayName: "Nadeem",
      role: "STAFF",
      sessionVersion: 1,
      isRevoked: false,
      lastActiveMs: Date.now() - 500,
      registeredAtMs: Date.now() - 500,
      ownerUid: STAFF_NADEEM_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("registered_devices").doc("dev_nadeem_01").update({
      isRevoked: true,
      sessionVersion: 2,
      updatedAt: pastDate(200),
    })
  );
});

test("Smart Fleet 3.0 enforces Staff own-GPS isolation, Owner read-only access, Admin full control, and schema bounds", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const STAFF_B_UID = "staff_arafath_002";
  const OWNER_UID = "owner_fleet_001";
  const staffADb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const staffBDb = testEnv.authenticatedContext(STAFF_B_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      activeWorkspaceId: WORKSPACE_ID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(STAFF_B_UID).set({
      userId: STAFF_B_UID,
      displayName: "Arafath",
      role: "STAFF",
      activeWorkspaceId: WORKSPACE_ID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Concord Owner",
      role: "OWNER_VIEW",
      activeWorkspaceId: WORKSPACE_ID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID, STAFF_B_UID, OWNER_UID],
      updatedAt: ts,
    });
  });

  const wsRef = (db) => db.collection("workspaces").doc(WORKSPACE_ID);

  // 1. Staff A writes own live location (Umm Al Quwain) -> SUCCEEDS
  await assertSucceeds(
    wsRef(staffADb).collection("staff_live_locations").doc("staff_2").set({
      staffDocId: "staff_2",
      ownerUid: STAFF_NADEEM_UID,
      staffId: 2,
      staffName: "Nadeem",
      vehicleId: 1,
      vehicleName: "NADEEM",
      latitude: 25.5647,
      longitude: 55.5552,
      accuracyMeters: 12.0,
      speedMps: 6.5,
      batteryPercent: 84,
      status: "MOVING",
      recordedAtMs: Date.now() - 500,
      updatedAt: ts,
    })
  );

  // Invalid latitude (> 90) is REJECTED
  await assertFails(
    wsRef(staffADb).collection("staff_live_locations").doc("staff_2_bad").set({
      staffDocId: "staff_2_bad",
      ownerUid: STAFF_NADEEM_UID,
      staffId: 2,
      staffName: "Nadeem",
      vehicleId: 1,
      vehicleName: "NADEEM",
      latitude: 125.0,
      longitude: 55.5552,
      accuracyMeters: 12.0,
      speedMps: 6.5,
      batteryPercent: 84,
      status: "MOVING",
      recordedAtMs: Date.now() - 500,
      updatedAt: ts,
    })
  );

  // Staff A can read own live location; Admin & Owner can read all; Staff B & Unauth are DENIED
  await assertSucceeds(wsRef(staffADb).collection("staff_live_locations").doc("staff_2").get());
  await assertSucceeds(wsRef(adminDb).collection("staff_live_locations").doc("staff_2").get());
  await assertSucceeds(wsRef(ownerDb).collection("staff_live_locations").doc("staff_2").get());
  await assertFails(wsRef(staffBDb).collection("staff_live_locations").doc("staff_2").get());
  await assertFails(wsRef(unauthDb).collection("staff_live_locations").doc("staff_2").get());

  // Staff B cannot spoof Staff A's live location; Owner cannot write live location
  await assertFails(
    wsRef(staffBDb).collection("staff_live_locations").doc("staff_2").update({
      latitude: 25.57,
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    wsRef(ownerDb).collection("staff_live_locations").doc("staff_owner").set({
      staffDocId: "staff_owner",
      ownerUid: OWNER_UID,
      staffId: 99,
      staffName: "Owner",
      vehicleId: 0,
      vehicleName: "",
      latitude: 25.5647,
      longitude: 55.5552,
      accuracyMeters: 10.0,
      speedMps: 0.0,
      batteryPercent: 90,
      status: "AVAILABLE",
      recordedAtMs: Date.now() - 500,
      updatedAt: ts,
    })
  );

  // 2. Staff location history is immutable (create allowed for owner; update denied; Staff B denied read)
  await assertSucceeds(
    wsRef(staffADb).collection("staff_location_history").doc("pt_2026_001").set({
      pointKey: "pt_2026_001",
      ownerUid: STAFF_NADEEM_UID,
      staffId: 2,
      staffName: "Nadeem",
      vehicleId: 1,
      vehicleName: "NADEEM",
      businessDate: "2026-12-04",
      latitude: 25.5647,
      longitude: 55.5552,
      accuracyMeters: 11.5,
      speedMps: 4.0,
      bearing: 90.0,
      batteryPercent: 83,
      mockFlagged: false,
      eventTrigger: "MOVING",
      recordedAtMs: Date.now() - 500,
      createdAt: ts,
    })
  );
  await assertFails(wsRef(staffADb).collection("staff_location_history").doc("pt_2026_001").update({ latitude: 25.58 }));
  await assertFails(wsRef(staffBDb).collection("staff_location_history").doc("pt_2026_001").get());
  await assertSucceeds(wsRef(ownerDb).collection("staff_location_history").doc("pt_2026_001").get());

  // 3. Fleet Tracking Settings: Admin-only write; Staff & Owner read-only
  await assertSucceeds(
    wsRef(adminDb).collection("fleet_tracking_settings").doc("default").set({
      settingId: "default",
      storeName: "C&A GAS Umm Al Quwain Main Store",
      storeLat: 25.5647,
      storeLng: 55.5552,
      movingIntervalSeconds: 45,
      stationaryIntervalSeconds: 180,
      prolongedStopMinutes: 20,
      routeDeviationMeters: 600,
      speedAlertKmh: 100,
      geofenceCooldownMinutes: 5,
      requireCustomerOtp: false,
      retentionDays: 90,
      updatedByUid: ADMIN_UID,
      updatedAt: ts,
    })
  );
  await assertSucceeds(wsRef(staffADb).collection("fleet_tracking_settings").doc("default").get());
  await assertSucceeds(wsRef(ownerDb).collection("fleet_tracking_settings").doc("default").get());
  await assertFails(wsRef(staffADb).collection("fleet_tracking_settings").doc("default").update({ movingIntervalSeconds: 60, updatedByUid: STAFF_NADEEM_UID, updatedAt: pastDate(100) }));
  await assertFails(wsRef(ownerDb).collection("fleet_tracking_settings").doc("default").update({ movingIntervalSeconds: 60, updatedByUid: OWNER_UID, updatedAt: pastDate(100) }));

  // 4. Fleet Dispatch Records: Admin creates; Assigned Staff updates only status/proof fields; Staff B denied
  await assertSucceeds(
    wsRef(adminDb).collection("fleet_dispatch_records").doc("disp_001").set({
      assignmentKey: "disp_001",
      ownerUid: STAFF_NADEEM_UID,
      businessDate: "2026-12-04",
      customerName: "UAQ Industrial Bakery",
      productSummary: "5x Arab Gas 22KG",
      priority: "HIGH",
      sequenceOrder: 1,
      assignedStaffId: 2,
      assignedStaffName: "Nadeem",
      vehicleId: 1,
      vehicleName: "NADEEM",
      status: "PENDING",
      customerOtpVerified: false,
      failedReason: "",
      customerFeedback: "",
      customerRating: 0,
      updatedAtMs: Date.now() - 500,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    wsRef(staffADb).collection("fleet_dispatch_records").doc("disp_001").update({
      status: "COMPLETED",
      customerOtpVerified: true,
      customerFeedback: "Fast delivery",
      customerRating: 5,
      updatedAtMs: Date.now() - 100,
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    wsRef(staffADb).collection("fleet_dispatch_records").doc("disp_001").update({
      assignedStaffId: 3,
      updatedAt: pastDate(50),
    })
  );
  await assertFails(wsRef(staffBDb).collection("fleet_dispatch_records").doc("disp_001").get());
  await assertSucceeds(wsRef(ownerDb).collection("fleet_dispatch_records").doc("disp_001").get());

  // 5. Emergency SOS Incident: Staff opens OPEN incident; cannot self-resolve; Admin acknowledges/resolves
  await assertSucceeds(
    wsRef(staffADb).collection("fleet_incidents").doc("inc_sos_001").set({
      incidentKey: "inc_sos_001",
      ownerUid: STAFF_NADEEM_UID,
      businessDate: "2026-12-04",
      incidentType: "SOS",
      severity: "CRITICAL",
      staffId: 2,
      staffName: "Nadeem",
      vehicleId: 1,
      vehicleName: "NADEEM",
      notes: "Flat tyre near UAQ industrial road",
      status: "OPEN",
      createdAtMs: Date.now() - 500,
      updatedAt: ts,
    })
  );
  await assertFails(
    wsRef(staffADb).collection("fleet_incidents").doc("inc_sos_001").update({
      status: "RESOLVED",
      updatedAt: pastDate(100),
    })
  );
  await assertSucceeds(
    wsRef(adminDb).collection("fleet_incidents").doc("inc_sos_001").update({
      status: "ACKNOWLEDGED",
      updatedAt: pastDate(100),
    })
  );
  await assertFails(wsRef(ownerDb).collection("fleet_incidents").doc("inc_sos_001").update({ status: "RESOLVED", updatedAt: pastDate(50) }));
  await assertSucceeds(wsRef(ownerDb).collection("fleet_incidents").doc("inc_sos_001").get());
});

test("Enterprise Upgrade 4.0: UAE VAT config, balanced double-entry journals, immutable audit logs, Owner read-only, Staff restrictions, and Customer Portal isolation", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const OWNER_UID = "owner_enterprise_001";
  const staffADb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const customerPortalDb = testEnv.authenticatedContext("customer_portal_uid_1").firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      activeWorkspaceId: WORKSPACE_ID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Owner",
      role: "OWNER_VIEW",
      activeWorkspaceId: WORKSPACE_ID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID],
      updatedAt: ts,
    });
  });

  const wsRef = (db) => db.collection("workspaces").doc(WORKSPACE_ID);

  // 1. UAE VAT Config: Admin writes; Owner & Staff read-only
  await assertSucceeds(
    wsRef(adminDb).collection("enterprise_vat_config").doc("default_vat").set({
      configId: "default_vat",
      companyName: "C&A GAS — Industrial & LPG Distribution",
      companyTrn: "100000000000003",
      defaultVatRatePercent: 5.0,
      deliveryChargeTaxable: true,
      defaultTaxMode: "EXCLUSIVE",
      invoicePrefix: "CA-INV",
      updatedByUid: ADMIN_UID,
      updatedAt: ts,
    })
  );
  await assertSucceeds(wsRef(ownerDb).collection("enterprise_vat_config").doc("default_vat").get());
  await assertSucceeds(wsRef(staffADb).collection("enterprise_vat_config").doc("default_vat").get());
  await assertFails(
    wsRef(staffADb).collection("enterprise_vat_config").doc("default_vat").update({
      defaultVatRatePercent: 0.0,
      updatedByUid: STAFF_NADEEM_UID,
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    wsRef(ownerDb).collection("enterprise_vat_config").doc("default_vat").update({
      defaultVatRatePercent: 10.0,
      updatedByUid: OWNER_UID,
      updatedAt: pastDate(100),
    })
  );

  // 2. Customer 360: Staff cannot assign credit limit > 0; Admin can; Owner strictly read-only; no delete
  await assertFails(
    wsRef(staffADb).collection("enterprise_customers").doc("CUST-0001").set({
      customerCode: "CUST-0001",
      ownerUid: STAFF_NADEEM_UID,
      name: "Al Noor Restaurant",
      mobileNumber: "+971501234567",
      category: "COMMERCIAL",
      status: "ACTIVE",
      deliveryArea: "Umm Al Quwain",
      creditLimitAed: 5000,
      outstandingBalanceAed: 0,
      referralCode: "CAG-ABC123",
      cashbackBalanceAed: 0,
      loyaltyPoints: 0,
      updatedAtMs: Date.now() - 500,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    wsRef(adminDb).collection("enterprise_customers").doc("CUST-0001").set({
      customerCode: "CUST-0001",
      ownerUid: ADMIN_UID,
      name: "Al Noor Restaurant",
      mobileNumber: "+971501234567",
      category: "COMMERCIAL",
      status: "ACTIVE",
      deliveryArea: "Umm Al Quwain",
      creditLimitAed: 5000,
      outstandingBalanceAed: 0,
      referralCode: "CAG-ABC123",
      cashbackBalanceAed: 0,
      loyaltyPoints: 0,
      updatedAtMs: Date.now() - 500,
      updatedAt: ts,
    })
  );
  await assertSucceeds(wsRef(ownerDb).collection("enterprise_customers").doc("CUST-0001").get());
  await assertFails(wsRef(ownerDb).collection("enterprise_customers").doc("CUST-0001").update({ creditLimitAed: 10000, updatedAt: pastDate(100) }));
  await assertFails(wsRef(adminDb).collection("enterprise_customers").doc("CUST-0001").delete());

  // 3. Payments: Immutable posted record; CARD method blocked; Staff cannot issue REFUND
  await assertFails(
    wsRef(adminDb).collection("enterprise_payments").doc("PAY-CARD-BLOCK").set({
      paymentRef: "PAY-CARD-BLOCK",
      ownerUid: ADMIN_UID,
      businessDate: "2026-12-04",
      invoiceNumber: "CA-INV-1001",
      customerName: "Al Noor Restaurant",
      amountAed: 105.0,
      method: "CARD",
      isRefund: false,
      recordedBy: "Ragavan",
      recordedAtMs: Date.now() - 500,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    wsRef(staffADb).collection("enterprise_payments").doc("PAY-0001").set({
      paymentRef: "PAY-0001",
      ownerUid: STAFF_NADEEM_UID,
      businessDate: "2026-12-04",
      invoiceNumber: "CA-INV-1001",
      customerName: "Al Noor Restaurant",
      amountAed: 105.0,
      method: "CASH",
      isRefund: false,
      recordedBy: "Nadeem",
      recordedAtMs: Date.now() - 500,
      createdAt: ts,
    })
  );
  await assertFails(wsRef(adminDb).collection("enterprise_payments").doc("PAY-0001").update({ amountAed: 50.0 }));
  await assertFails(wsRef(adminDb).collection("enterprise_payments").doc("PAY-0001").delete());

  // 4. Double-Entry Accounting Journals: Unbalanced rejected; Staff denied; Owner read-only; Immutable once posted
  await assertFails(
    wsRef(adminDb).collection("accounting_journals").doc("JRN-UNBAL").set({
      journalNumber: "JRN-UNBAL",
      ownerUid: ADMIN_UID,
      businessDate: "2026-12-04",
      description: "Unbalanced attempt",
      sourceType: "INVOICE",
      sourceRef: "CA-INV-1001",
      totalDebitAed: 105.0,
      totalCreditAed: 100.0,
      createdBy: "Ragavan",
      createdAtMs: Date.now() - 500,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    wsRef(adminDb).collection("accounting_journals").doc("JRN-00001").set({
      journalNumber: "JRN-00001",
      ownerUid: ADMIN_UID,
      businessDate: "2026-12-04",
      description: "Invoice CA-INV-1001",
      sourceType: "INVOICE",
      sourceRef: "CA-INV-1001",
      totalDebitAed: 105.0,
      totalCreditAed: 105.0,
      createdBy: "Ragavan",
      createdAtMs: Date.now() - 500,
      createdAt: ts,
    })
  );
  await assertSucceeds(wsRef(ownerDb).collection("accounting_journals").doc("JRN-00001").get());
  await assertFails(wsRef(staffADb).collection("accounting_journals").doc("JRN-00001").get());
  await assertFails(wsRef(adminDb).collection("accounting_journals").doc("JRN-00001").delete());

  // 5. Immutable Enterprise Audit Logs: Even Admin CANNOT update or delete audit logs; Staff cannot read
  await assertSucceeds(
    wsRef(adminDb).collection("enterprise_audit_logs").doc("AUD-00001").set({
      auditKey: "AUD-00001",
      actorUid: ADMIN_UID,
      actorName: "Ragavan",
      actorRole: "ADMIN",
      actionType: "INVOICE_CREATED",
      recordType: "INVOICE",
      recordId: "CA-INV-1001",
      previousValue: "",
      newValue: "AED 105.00",
      reason: "",
      timestampMs: Date.now() - 500,
      createdAt: ts,
    })
  );
  await assertSucceeds(wsRef(ownerDb).collection("enterprise_audit_logs").doc("AUD-00001").get());
  await assertFails(wsRef(staffADb).collection("enterprise_audit_logs").doc("AUD-00001").get());
  await assertFails(wsRef(adminDb).collection("enterprise_audit_logs").doc("AUD-00001").update({ reason: "Tampered" }));
  await assertFails(wsRef(adminDb).collection("enterprise_audit_logs").doc("AUD-00001").delete());

  // 6. Future Customer Portal Profile: Strictly isolated per customerUid, zero access to company workspace
  await assertSucceeds(
    customerPortalDb.collection("customer_portal_profiles").doc("customer_portal_uid_1").set({
      customerUid: "customer_portal_uid_1",
      displayName: "Al Noor Portal User",
      mobileNumber: "+971501234567",
      referralCode: "CAG-ABC123",
      updatedAt: ts,
    })
  );
  await assertFails(customerPortalDb.collection("customer_portal_profiles").doc("other_customer").get());
  await assertFails(wsRef(customerPortalDb).collection("enterprise_customers").doc("CUST-0001").get());
});

test("Four-Role Supervisor RBAC: Admin configures Supervisor permissions; Supervisor blocked from Admin settings/security; Owner read-only; Audit append-only", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const SUPERVISOR_UID = "supervisor_uid_001";
  const OWNER_UID = "owner_uid_four_role";
  const supervisorDb = testEnv.authenticatedContext(SUPERVISOR_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const wsRef = (db) => db.collection("workspaces").doc(WORKSPACE_ID);

  // Provision Staff, Supervisor, and Owner View profiles (Supervisor & Owner cannot self-escalate on create)
  await assertFails(
    supervisorDb.collection("users").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID,
      displayName: "Rogue Supervisor",
      role: "SUPERVISOR",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    supervisorDb.collection("users").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID,
      displayName: "Supervisor 1",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Owner Executive",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    staffDb.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bootstrapped Admin assigns authoritative SUPERVISOR and OWNER_VIEW roles
  await assertSucceeds(
    adminDb.collection("users").doc(SUPERVISOR_UID).update({
      role: "SUPERVISOR",
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(OWNER_UID).update({
      role: "OWNER_VIEW",
      updatedAt: pastDate(200),
    })
  );

  // Add all 4 roles to workspace members
  await assertSucceeds(
    wsRef(adminDb).update({
      memberUids: [ADMIN_UID, SUPERVISOR_UID, STAFF_NADEEM_UID, OWNER_UID],
      updatedAt: pastDate(150),
    })
  );

  // 1. Admin configures Supervisor permissions -> succeeds; Supervisor, Staff, Owner CANNOT write permissions
  await assertSucceeds(
    wsRef(adminDb).collection("supervisor_permissions").doc("sup_10").set({
      supervisorUserId: 10,
      supervisorName: "Supervisor 1",
      permissionsCsv: "TOOLBAR_SEARCH,TOOLBAR_NOTIFICATIONS,VIEW_REPORTS,APPROVE_STORE_TRANSFERS",
      updatedBy: "Ragavan",
      updatedByUid: ADMIN_UID,
      updatedAtMs: Date.now() - 400,
      updatedAt: ts,
    })
  );
  await assertSucceeds(wsRef(supervisorDb).collection("supervisor_permissions").doc("sup_10").get());
  await assertSucceeds(wsRef(ownerDb).collection("supervisor_permissions").doc("sup_10").get());
  await assertFails(wsRef(staffDb).collection("supervisor_permissions").doc("sup_10").get());
  await assertFails(
    wsRef(supervisorDb).collection("supervisor_permissions").doc("sup_10").update({
      permissionsCsv: "TOOLBAR_SEARCH,TOOLBAR_TEAM_CHAT,MANAGE_BILLING_AND_PAYMENTS",
      updatedBy: "Supervisor 1",
      updatedByUid: SUPERVISOR_UID,
      updatedAtMs: Date.now() - 100,
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    wsRef(ownerDb).collection("supervisor_permissions").doc("sup_10").update({
      permissionsCsv: "",
      updatedBy: "Owner",
      updatedByUid: OWNER_UID,
      updatedAtMs: Date.now() - 100,
      updatedAt: pastDate(100),
    })
  );
  await assertFails(wsRef(adminDb).collection("supervisor_permissions").doc("sup_10").delete());

  // 2. Supervisor CANNOT access Admin settings, modify VAT config, post accounting journals, or manage Admin/Staff accounts
  await assertSucceeds(
    wsRef(adminDb).collection("admin_settings").doc("drive_backup").set({
      settingId: "drive_backup",
      autoDriveBackupEnabled: true,
      lastDriveBackupAtMs: Date.now() - 1000,
      lastDriveFileId: "file_123",
      lastDriveBackupStatus: "OK",
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(wsRef(supervisorDb).collection("admin_settings").doc("drive_backup").get());
  await assertFails(
    wsRef(supervisorDb).collection("enterprise_vat_config").doc("default_vat").set({
      configId: "default_vat",
      companyName: "C&A GAS",
      companyTrn: "100123456700003",
      defaultVatRatePercent: 0.0,
      deliveryChargeTaxable: true,
      defaultTaxMode: "EXCLUSIVE",
      invoicePrefix: "CA-INV",
      updatedByUid: SUPERVISOR_UID,
      updatedAt: ts,
    })
  );
  await assertFails(
    wsRef(supervisorDb).collection("accounting_journals").doc("JRN-SUP-BLOCK").set({
      journalNumber: "JRN-SUP-BLOCK",
      ownerUid: SUPERVISOR_UID,
      businessDate: "2026-12-05",
      description: "Unauthorized journal",
      sourceType: "MANUAL",
      sourceRef: "MAN-1",
      totalDebitAed: 100.0,
      totalCreditAed: 100.0,
      createdBy: "Supervisor 1",
      createdAtMs: Date.now() - 300,
      createdAt: ts,
    })
  );
  await assertFails(
    wsRef(supervisorDb).collection("staff_accounts").doc("staff_99").set({
      localId: 99,
      username: "rogue_admin",
      displayName: "Rogue Admin",
      role: "ADMIN",
      pin: "9999",
      active: true,
      memberUids: [ADMIN_UID, SUPERVISOR_UID],
      updatedByUid: SUPERVISOR_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. Supervisor is STRICTLY VIEW-ONLY (same permission level as Owner) — cannot write audit logs or stock; can READ executive audit logs
  await assertFails(
    wsRef(supervisorDb).collection("enterprise_audit_logs").doc("AUD-SUP-001").set({
      auditKey: "AUD-SUP-001",
      actorUid: SUPERVISOR_UID,
      actorName: "Supervisor 1",
      actorRole: "SUPERVISOR",
      actionType: "SUPERVISOR_TOOLBAR_SEARCH",
      recordType: "SUPERVISOR_ACTION",
      recordId: "SEARCH",
      previousValue: "",
      newValue: "Authorized toolbar search",
      reason: "",
      timestampMs: Date.now() - 200,
      createdAt: ts,
    })
  );
  // Admin creates audit log; Admin, Owner, and Supervisor can all READ it (all immutable)
  await assertSucceeds(
    wsRef(adminDb).collection("enterprise_audit_logs").doc("AUD-SUP-001").set({
      auditKey: "AUD-SUP-001",
      actorUid: ADMIN_UID,
      actorName: "Ragavan",
      actorRole: "ADMIN",
      actionType: "ADMIN_AUDIT_LOG",
      recordType: "INVENTORY",
      recordId: "STOCK-1",
      previousValue: "10",
      newValue: "12",
      reason: "Physical yard recount",
      timestampMs: Date.now() - 200,
      createdAt: ts,
    })
  );
  await assertFails(
    wsRef(supervisorDb).collection("enterprise_audit_logs").doc("AUD-SUP-001").update({ reason: "Tampered" })
  );
  await assertFails(
    wsRef(supervisorDb).collection("enterprise_audit_logs").doc("AUD-SUP-001").delete()
  );
  await assertSucceeds(wsRef(adminDb).collection("enterprise_audit_logs").doc("AUD-SUP-001").get());
  await assertSucceeds(wsRef(ownerDb).collection("enterprise_audit_logs").doc("AUD-SUP-001").get());
  await assertSucceeds(wsRef(supervisorDb).collection("enterprise_audit_logs").doc("AUD-SUP-001").get());
});

test("Admin PIN salted hash is Admin-only, rejects plain-text PINs, and blocks Staff & Owner access", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const OWNER_UID = "owner_pin_check_uid";
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      activeWorkspaceId: WORKSPACE_ID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Owner",
      role: "OWNER_VIEW",
      activeWorkspaceId: WORKSPACE_ID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID],
      updatedAt: ts,
    });
  });

  const adminSettingsRef = (db) =>
    db.collection("workspaces").doc(WORKSPACE_ID).collection("admin_settings").doc("drive_backup");

  // 1. Plain-text Admin PIN is strictly rejected by Firestore rules
  await assertFails(
    adminSettingsRef(adminDb).set({
      settingId: "drive_backup",
      autoDriveBackupEnabled: true,
      lastDriveBackupAtMs: Date.now() - 1000,
      lastDriveFileId: "",
      lastDriveBackupStatus: "OK",
      adminPinHash: "1725",
      adminPinUpdatedAtMs: Date.now() - 500,
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2. Salted PBKDF2 Admin PIN hash succeeds for Admin
  await assertSucceeds(
    adminSettingsRef(adminDb).set({
      settingId: "drive_backup",
      autoDriveBackupEnabled: true,
      lastDriveBackupAtMs: Date.now() - 1000,
      lastDriveFileId: "",
      lastDriveBackupStatus: "OK",
      adminPinHash: "pbkdf2$120000$c2FsdGVkX3Bpbg==$aGFzaGVkX3Bpbg==",
      adminPinUpdatedAtMs: Date.now() - 500,
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. Admin can rotate salted PBKDF2 Admin PIN hash, but cannot replace with plain text
  await assertFails(
    adminSettingsRef(adminDb).update({
      adminPinHash: "9876",
      adminPinUpdatedAtMs: Date.now() - 200,
      updatedByUid: ADMIN_UID,
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(
    adminSettingsRef(adminDb).update({
      adminPinHash: "pbkdf2$120000$cm90YXRlZF9zYWx0$cm90YXRlZF9oYXNo",
      adminPinUpdatedAtMs: Date.now() - 200,
      updatedByUid: ADMIN_UID,
      updatedAt: pastDate(200),
    })
  );

  // 4. Staff and Owner are completely blocked from reading or modifying admin_settings / adminPinHash
  await assertFails(adminSettingsRef(staffDb).get());
  await assertFails(adminSettingsRef(ownerDb).get());
  await assertFails(
    adminSettingsRef(staffDb).update({
      adminPinHash: "pbkdf2$120000$aGFjaw==$aGFjaw==",
      updatedByUid: STAFF_NADEEM_UID,
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    adminSettingsRef(ownerDb).update({
      adminPinHash: "pbkdf2$120000$aGFjaw==$aGFjaw==",
      updatedByUid: OWNER_UID,
      updatedAt: pastDate(100),
    })
  );
});

test("Simple Staff Smart QR Batches: Staff creates immutable batch, Owner is read-only, Admin monitors all", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const OWNER_UID = "owner-qr-batch-reader";
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Owner ReadOnly",
      role: "OWNER_VIEW",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID],
      updatedAt: ts,
    });
  });

  const batchKey = "QRB-2-1733470000000-AB12CD";
  const batchPayload = {
    batchKey,
    businessDate: "2026-12-06",
    timestampMs: Date.now() - 1000,
    staffId: 2,
    staffName: "Nadeem",
    vehicleId: 1,
    vehicleName: "NADEEM",
    targetVehicleId: null,
    targetVehicleName: "",
    operationType: "CUSTOMER_DELIVERY",
    customerName: "Al Noor Hotel",
    customerPhone: "+971501234567",
    lpgReturnCompany: "",
    notes: "QR batch delivery",
    itemsJson: '[{"productId":1,"productName":"Oxygen","quantity":10}]',
    itemsSummary: "Oxygen – 10, Argon – 5, Acetylene – 3, CO2 20 KG – 4",
    totalProducts: 4,
    totalQuantity: 22,
    discrepancySummary: "",
    hasDiscrepancy: false,
    createdByUid: STAFF_NADEEM_UID,
    memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID],
    createdAt: ts,
    updatedAt: ts,
  };

  const batchRef = (db, key = batchKey) =>
    db.collection("workspaces").doc(WORKSPACE_ID).collection("staff_qr_batches").doc(key);

  // 1. Staff creates valid batch
  await assertSucceeds(batchRef(staffDb).set(batchPayload));

  // 2. Duplicate overwrite/update/delete is strictly denied (immutable batch & idempotent prevention)
  await assertFails(batchRef(staffDb).set({ ...batchPayload, totalQuantity: 99 }));
  await assertFails(batchRef(staffDb).update({ totalQuantity: 99 }));
  await assertFails(batchRef(staffDb).delete());
  await assertFails(batchRef(adminDb).delete());

  // 3. Invalid operationType or spoofed createdByUid is rejected
  await assertFails(
    batchRef(staffDb, "QRB-BAD-OP").set({
      ...batchPayload,
      batchKey: "QRB-BAD-OP",
      operationType: "HACK_STOCK",
    })
  );
  await assertFails(
    batchRef(staffDb, "QRB-SPOOF").set({
      ...batchPayload,
      batchKey: "QRB-SPOOF",
      createdByUid: ADMIN_UID,
    })
  );

  // 4. Owner View can read and list all batches, but CANNOT create/update/delete
  await assertSucceeds(batchRef(ownerDb).get());
  await assertSucceeds(
    ownerDb.collection("workspaces").doc(WORKSPACE_ID).collection("staff_qr_batches").get()
  );
  await assertFails(
    batchRef(ownerDb, "QRB-OWNER-WRITE").set({
      ...batchPayload,
      batchKey: "QRB-OWNER-WRITE",
      createdByUid: OWNER_UID,
    })
  );

  // 5. Admin can read and list all Staff QR batches
  await assertSucceeds(batchRef(adminDb).get());
  await assertSucceeds(
    adminDb.collection("workspaces").doc(WORKSPACE_ID).collection("staff_qr_batches").get()
  );

  // 6. Outsider is completely blocked
  await assertFails(batchRef(outsiderDb).get());
});

test("Vehicle QR Transfers (v9.4.0): Staff QR-only enforced, Admin manual/override/correction allowed, Owner read-only, immutable ledger", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const OWNER_UID = "owner-vtf-reader";
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Fawad",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Owner Monitor",
      role: "OWNER_VIEW",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID],
      updatedAt: ts,
    });
  });

  const transferKey = "VTFK-2-1733475000000-FAWFAZ";
  const staffQrPayload = {
    transferKey,
    referenceNumber: "VTF-20261206-FAWFAZ",
    businessDate: "2026-12-06",
    timestampMs: Date.now() - 1000,
    fromVehicleId: 1,
    fromVehicleName: "Fawad",
    toVehicleId: 2,
    toVehicleName: "Fazal",
    staffId: 2,
    staffName: "Fawad",
    staffRole: "STAFF",
    entryMode: "QR_SCAN",
    totalProducts: 1,
    totalFromFullSent: 20,
    totalFromEmptyReceived: 18,
    totalToFullReceived: 18,
    totalToEmptySent: 18,
    scannedQrCount: 38,
    summaryText: "Fawad ↔ Fazal: Oxygen 20 KG (Fawad: -20F/+18E | Fazal: +18F/-18E)",
    itemsJson: '[{"productId":1,"productName":"Oxygen 20 KG","fromFullSent":20,"fromEmptyReceived":18,"toFullReceived":18,"toEmptySent":18}]',
    hasVariance: true,
    varianceSummary: "Oxygen 20 KG: Full sent 20 vs recv 18",
    usedAdminOverride: false,
    overrideReason: "",
    correctedFromRef: "",
    notes: "Asymmetric field transfer",
    createdByUid: STAFF_NADEEM_UID,
    memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID],
    createdAt: ts,
    updatedAt: ts,
  };

  const vtfRef = (db, key = transferKey) =>
    db.collection("workspaces").doc(WORKSPACE_ID).collection("vehicle_qr_transfers").doc(key);

  // 1. Staff creates valid QR-scanned asymmetric transfer
  await assertSucceeds(vtfRef(staffDb).set(staffQrPayload));

  // 2. Duplicate overwrite, update, and delete are strictly denied (immutable transfer ledger)
  await assertFails(vtfRef(staffDb).set({ ...staffQrPayload, totalFromFullSent: 99 }));
  await assertFails(vtfRef(staffDb).update({ totalFromFullSent: 99 }));
  await assertFails(vtfRef(staffDb).delete());
  await assertFails(vtfRef(adminDb).delete());

  // 3. Staff CANNOT submit MANUAL entry, 0 scanned QR codes, Admin override, or audited correction
  await assertFails(
    vtfRef(staffDb, "VTFK-STAFF-MANUAL").set({
      ...staffQrPayload,
      transferKey: "VTFK-STAFF-MANUAL",
      referenceNumber: "VTF-20261206-MAN001",
      entryMode: "MANUAL",
    })
  );
  await assertFails(
    vtfRef(staffDb, "VTFK-STAFF-ZEROQR").set({
      ...staffQrPayload,
      transferKey: "VTFK-STAFF-ZEROQR",
      referenceNumber: "VTF-20261206-ZQR001",
      scannedQrCount: 0,
    })
  );
  await assertFails(
    vtfRef(staffDb, "VTFK-STAFF-OVERRIDE").set({
      ...staffQrPayload,
      transferKey: "VTFK-STAFF-OVERRIDE",
      referenceNumber: "VTF-20261206-OVR001",
      usedAdminOverride: true,
      overrideReason: "Trying unauthorized override",
    })
  );
  await assertFails(
    vtfRef(staffDb, "VTFK-STAFF-CORR").set({
      ...staffQrPayload,
      transferKey: "VTFK-STAFF-CORR",
      referenceNumber: "VTF-20261206-COR001",
      correctedFromRef: "VTF-20261206-FAWFAZ",
    })
  );

  // 4. Same source and destination vehicle is blocked
  await assertFails(
    vtfRef(staffDb, "VTFK-SAME-VEH").set({
      ...staffQrPayload,
      transferKey: "VTFK-SAME-VEH",
      referenceNumber: "VTF-20261206-SAM001",
      toVehicleId: 1,
    })
  );

  // 5. Admin CAN record MANUAL entry with negative-stock override + audited correction
  await assertSucceeds(
    vtfRef(adminDb, "VTFK-ADMIN-MANUAL").set({
      ...staffQrPayload,
      transferKey: "VTFK-ADMIN-MANUAL",
      referenceNumber: "VTF-20261206-ADM001",
      staffId: 1,
      staffName: "Admin",
      staffRole: "ADMIN",
      entryMode: "MANUAL",
      scannedQrCount: 0,
      usedAdminOverride: true,
      overrideReason: "Verified physical reconciliation by Admin",
      correctedFromRef: "VTF-20261206-FAWFAZ",
      createdByUid: ADMIN_UID,
    })
  );

  // 6. Owner View can read and list all transfers, but CANNOT create/update/delete
  await assertSucceeds(vtfRef(ownerDb).get());
  await assertSucceeds(
    ownerDb.collection("workspaces").doc(WORKSPACE_ID).collection("vehicle_qr_transfers").get()
  );
  await assertFails(
    vtfRef(ownerDb, "VTFK-OWNER-WRITE").set({
      ...staffQrPayload,
      transferKey: "VTFK-OWNER-WRITE",
      referenceNumber: "VTF-20261206-OWN001",
      createdByUid: OWNER_UID,
    })
  );

  // 7. Outsider is completely blocked
  await assertFails(vtfRef(outsiderDb).get());
});

test("v9.5.0 Admin Store Operations & Staff Manual Entry Access RBAC and schema validation", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const OWNER_UID = "owner-v950-reader";
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Fawad",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Owner Monitor",
      role: "OWNER_VIEW",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID],
      updatedAt: ts,
    });
  });

  const batchRef = (db, id = "ASO-BATCH-001") =>
    db.collection("workspaces").doc(WORKSPACE_ID).collection("admin_store_op_batches").doc(id);
  const policyRef = (db, id = "staff_102") =>
    db.collection("workspaces").doc(WORKSPACE_ID).collection("staff_manual_access_policies").doc(id);
  const auditRef = (db, id = "SMA-AUDIT-001") =>
    db.collection("workspaces").doc(WORKSPACE_ID).collection("staff_manual_access_history").doc(id);

  const validBatch = {
    batchKey: "ASO-BATCH-001",
    referenceNumber: "ASO-20261206-0001",
    businessDate: "2026-12-06",
    timestampMs: 1733472000000,
    operationType: "FULL_EMPTY_EXCHANGE",
    actorId: 1,
    actorName: "Main Admin",
    actorRole: "ADMIN",
    deviceInfo: "Android 14",
    sourceLabel: "Main Store",
    destinationLabel: "Walk-In Customer",
    vehicleId: 0,
    vehicleName: "",
    partyName: "Walk-In Customer",
    entryMode: "QR_SCAN",
    totalProducts: 1,
    totalFullQty: 10,
    totalEmptyQty: 8,
    exchangeBalanceQty: 2,
    scannedQrCount: 1,
    summaryText: "Oxygen 47L: 10F / 8E (Pending 2)",
    itemsJson: "[{\"productId\":1,\"productName\":\"Oxygen 47L\",\"fullQty\":10,\"emptyQty\":8}]",
    notes: "Smart exchange batch",
    createdByUid: ADMIN_UID,
    memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID],
    createdAt: ts,
    updatedAt: ts,
  };

  // 1. Admin can create & read Admin Store Operation batches; Staff & Owner cannot write
  await assertSucceeds(batchRef(adminDb).set(validBatch));
  await assertSucceeds(batchRef(adminDb).get());
  await assertSucceeds(batchRef(ownerDb).get());
  await assertFails(
    batchRef(staffDb, "ASO-STAFF-FORBIDDEN").set({
      ...validBatch,
      batchKey: "ASO-STAFF-FORBIDDEN",
      createdByUid: STAFF_NADEEM_UID,
    })
  );
  await assertFails(
    batchRef(ownerDb, "ASO-OWNER-FORBIDDEN").set({
      ...validBatch,
      batchKey: "ASO-OWNER-FORBIDDEN",
      createdByUid: OWNER_UID,
    })
  );
  await assertFails(batchRef(adminDb).delete());
  await assertFails(batchRef(outsiderDb).get());

  // 2. Staff Manual Entry Access Policy: ONLY Admin can write; Staff & Owner can read; Owner/Staff CANNOT unlock
  const validPolicy = {
    staffDocId: "staff_102",
    targetUserId: 102,
    targetUserName: "Fawad",
    targetUserRole: "STAFF",
    isUnlocked: true,
    allowedOperationsCsv: "STORE_MANUAL_ENTRY,EXCHANGE_MANUAL_ENTRY",
    grantedByAdminId: 1,
    grantedByAdminName: "Main Admin",
    grantReason: "Admin Password Verified Unlock",
    grantedAtMs: 1733472100000,
    expiresAtMs: 1733479300000,
    revokedByAdminName: "",
    revokedAtMs: 0,
    deviceInfo: "Android 14",
    updatedAtMs: 1733472100000,
    updatedByUid: ADMIN_UID,
    updatedAt: ts,
  };
  await assertSucceeds(policyRef(adminDb).set(validPolicy));
  await assertSucceeds(policyRef(staffDb).get());
  await assertSucceeds(policyRef(ownerDb).get());
  await assertFails(
    policyRef(staffDb).set({
      ...validPolicy,
      updatedByUid: STAFF_NADEEM_UID,
    })
  );
  await assertFails(
    policyRef(ownerDb).set({
      ...validPolicy,
      isUnlocked: false,
      updatedByUid: OWNER_UID,
    })
  );
  await assertFails(policyRef(adminDb).delete());
  await assertFails(policyRef(outsiderDb).get());

  // 3. Staff Manual Access History: immutable append-only audit trail
  const validAudit = {
    auditKey: "SMA-AUDIT-001",
    eventKind: "PERMISSION_GRANTED",
    targetUserId: 102,
    targetUserName: "Fawad",
    actorName: "Main Admin",
    reason: "Admin enabled staff manual entry via password verification",
    deviceInfo: "Android 14",
    timestampMs: 1733472100000,
    createdByUid: ADMIN_UID,
    createdAt: ts,
  };
  await assertSucceeds(auditRef(adminDb).set(validAudit));
  await assertSucceeds(auditRef(ownerDb).get());
  await assertFails(
    auditRef(ownerDb, "SMA-OWNER-WRITE").set({
      ...validAudit,
      auditKey: "SMA-OWNER-WRITE",
      createdByUid: OWNER_UID,
    })
  );
  await assertFails(auditRef(adminDb).update({ reason: "tampered" }));
  await assertFails(auditRef(adminDb).delete());
  await assertFails(auditRef(outsiderDb).get());
});

test("v9.6.0 Vehicle to Store Empty Return RBAC: Staff creates QR-only PENDING return, Admin confirms Store Receive, Owner/Supervisor view-only, delete denied", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const OWNER_UID = "owner-v960-reader";
  const SUPERVISOR_UID = "supervisor-v960-reader";
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const supervisorDb = testEnv.authenticatedContext(SUPERVISOR_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Owner Monitor",
      role: "OWNER_VIEW",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID,
      displayName: "Supervisor Monitor",
      role: "SUPERVISOR",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID, SUPERVISOR_UID],
      updatedAt: ts,
    });
  });

  const verRef = (db, id = "VER-BATCH-001") =>
    db.collection("workspaces").doc(WORKSPACE_ID).collection("vehicle_empty_return_batches").doc(id);

  const staffPendingReturn = {
    returnKey: "VER-BATCH-001",
    referenceNumber: "VER-20261206-0001",
    businessDate: "2026-12-06",
    submittedAtMs: 1733472000000,
    vehicleId: 1,
    vehicleName: "NADEEM",
    staffId: 2,
    staffName: "Nadeem",
    staffRole: "STAFF",
    entryMode: "QR_SCAN",
    totalScannedQty: 3,
    acceptedQty: 0,
    rejectedQty: 0,
    pendingQty: 3,
    productSummary: "Oxygen x3",
    brandSummary: "C&A GAS",
    itemsJson: "[{\"qrCodeId\":\"CA-OXY-E001\",\"decision\":\"PENDING\"}]",
    status: "PENDING",
    adminReceiverId: 0,
    adminReceiverName: "",
    confirmedAtMs: 0,
    notes: "End of route empty return",
    deviceInfo: "Android 14",
    createdByUid: STAFF_NADEEM_UID,
    memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID, SUPERVISOR_UID],
    createdAt: ts,
    updatedAt: ts,
  };

  // 1. Staff can create QR-only PENDING empty return and VEHICLE_EMPTY_RETURN_DISPATCH tx
  await assertSucceeds(verRef(staffDb).set(staffPendingReturn));
  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("transactions").doc("tx_ver_dispatch_001").set({
      clientTxId: "tx_ver_dispatch_001",
      businessDate: "2026-12-06",
      clientTimestampMs: 1733472000000,
      type: "VEHICLE_EMPTY_RETURN_DISPATCH",
      productId: 1,
      vehicleId: 1,
      vehicleName: "NADEEM",
      staffId: 2,
      staffName: "Nadeem",
      quantity: 3,
      notes: "VER-20261206-0001 dispatch",
      createdByUid: STAFF_NADEEM_UID,
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID, SUPERVISOR_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2. Staff CANNOT submit ADMIN_MANUAL or self-CONFIRMED empty returns
  await assertFails(
    verRef(staffDb, "VER-STAFF-MANUAL-HACK").set({
      ...staffPendingReturn,
      returnKey: "VER-STAFF-MANUAL-HACK",
      entryMode: "ADMIN_MANUAL",
    })
  );
  await assertFails(
    verRef(staffDb, "VER-STAFF-SELFCONFIRM").set({
      ...staffPendingReturn,
      returnKey: "VER-STAFF-SELFCONFIRM",
      status: "CONFIRMED",
      acceptedQty: 3,
      pendingQty: 0,
      adminReceiverId: 2,
      adminReceiverName: "Nadeem",
      confirmedAtMs: 1733472100000,
    })
  );

  // 3. Staff CANNOT update/confirm an existing pending return
  await assertFails(
    verRef(staffDb).update({
      status: "CONFIRMED",
      acceptedQty: 3,
      pendingQty: 0,
      adminReceiverId: 2,
      adminReceiverName: "Nadeem",
      confirmedAtMs: 1733472100000,
      updatedAt: pastDate(100),
    })
  );

  // 4. Owner and Supervisor can READ/LIST but CANNOT create, update, or delete
  await assertSucceeds(verRef(ownerDb).get());
  await assertSucceeds(verRef(supervisorDb).get());
  await assertFails(
    verRef(ownerDb, "VER-OWNER-WRITE").set({
      ...staffPendingReturn,
      returnKey: "VER-OWNER-WRITE",
      createdByUid: OWNER_UID,
    })
  );
  await assertFails(
    verRef(supervisorDb, "VER-SUP-WRITE").set({
      ...staffPendingReturn,
      returnKey: "VER-SUP-WRITE",
      createdByUid: SUPERVISOR_UID,
    })
  );

  // 5. Admin CAN confirm Store Receive (update status/acceptedQty/rejectedQty/pendingQty/adminReceiverId)
  await assertSucceeds(
    verRef(adminDb).update({
      status: "CONFIRMED",
      acceptedQty: 2,
      rejectedQty: 1,
      pendingQty: 0,
      adminReceiverId: 1,
      adminReceiverName: "Ragavan",
      confirmedAtMs: 1733472500000,
      itemsJson: "[{\"qrCodeId\":\"CA-OXY-E001\",\"decision\":\"ACCEPTED\"}]",
      updatedAt: pastDate(50),
    })
  );

  // 6. Historical return records can NEVER be deleted (even by Admin) and outsiders are blocked
  await assertFails(verRef(adminDb).delete());
  await assertFails(verRef(staffDb).delete());
  await assertFails(verRef(outsiderDb).get());
});

test("v9.7.0 Final Master RBAC & Two-Phase Full Return: Staff submits QR-only FULL return PENDING, Admin approves, Supervisor strictly View-Only identical to Owner", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const OWNER_UID = "owner-v970-view";
  const SUPERVISOR_UID = "supervisor-v970-view";
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const supervisorDb = testEnv.authenticatedContext(SUPERVISOR_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Owner Monitor",
      role: "OWNER_VIEW",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID,
      displayName: "Supervisor Monitor",
      role: "SUPERVISOR",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID, SUPERVISOR_UID],
      updatedAt: ts,
    });
  });

  const verRef = (db, id = "VFR-BATCH-001") =>
    db.collection("workspaces").doc(WORKSPACE_ID).collection("vehicle_empty_return_batches").doc(id);

  const staffPendingFullReturn = {
    returnKey: "VFR-BATCH-001",
    referenceNumber: "VFR-20261207-0001",
    businessDate: "2026-12-07",
    submittedAtMs: 1733558400000,
    vehicleId: 1,
    vehicleName: "NADEEM",
    staffId: 2,
    staffName: "Nadeem",
    staffRole: "STAFF",
    entryMode: "QR_SCAN",
    returnKind: "FULL",
    totalScannedQty: 2,
    acceptedQty: 0,
    rejectedQty: 0,
    pendingQty: 2,
    productSummary: "22 KG LPG Arab Gas x2",
    brandSummary: "Arab Gas",
    itemsJson: "[{\"qrCodeId\":\"CA-LPG22-F001\",\"decision\":\"PENDING\"}]",
    status: "PENDING",
    adminReceiverId: 0,
    adminReceiverName: "",
    confirmedAtMs: 0,
    notes: "End of shift unsold full return",
    deviceInfo: "Android 14",
    createdByUid: STAFF_NADEEM_UID,
    memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID, SUPERVISOR_UID],
    createdAt: ts,
    updatedAt: ts,
  };

  // 1. Staff creates QR-only PENDING FULL return + VEHICLE_FULL_RETURN_DISPATCH tx
  await assertSucceeds(verRef(staffDb).set(staffPendingFullReturn));
  await assertSucceeds(
    staffDb.collection("workspaces").doc(WORKSPACE_ID).collection("transactions").doc("tx_vfr_dispatch_001").set({
      clientTxId: "tx_vfr_dispatch_001",
      businessDate: "2026-12-07",
      clientTimestampMs: 1733558400000,
      type: "VEHICLE_FULL_RETURN_DISPATCH",
      productId: 1,
      vehicleId: 1,
      vehicleName: "NADEEM",
      staffId: 2,
      staffName: "Nadeem",
      quantity: 2,
      notes: "VFR-20261207-0001 full return dispatch",
      createdByUid: STAFF_NADEEM_UID,
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID, SUPERVISOR_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2. Invalid returnKind is strictly rejected
  await assertFails(
    verRef(staffDb, "VFR-BAD-KIND").set({
      ...staffPendingFullReturn,
      returnKey: "VFR-BAD-KIND",
      returnKind: "BROKEN",
    })
  );

  // 3. Supervisor is strictly View-Only identical to Owner: CANNOT write transactions, staff QR batches, or transfers, CAN read all executive collections
  await assertFails(
    supervisorDb.collection("workspaces").doc(WORKSPACE_ID).collection("transactions").doc("tx_sup_blocked").set({
      clientTxId: "tx_sup_blocked",
      businessDate: "2026-12-07",
      clientTimestampMs: 1733558400000,
      type: "VEHICLE_CUSTOMER_SALE",
      productId: 1,
      vehicleId: 1,
      vehicleName: "NADEEM",
      staffId: 10,
      staffName: "Supervisor Monitor",
      quantity: 1,
      notes: "Supervisor write attempt",
      createdByUid: SUPERVISOR_UID,
      memberUids: [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID, SUPERVISOR_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(verRef(supervisorDb).get());
  await assertSucceeds(verRef(ownerDb).get());

  // 4. Admin confirms Store Receive of FULL return (returnKind immutable)
  await assertFails(
    verRef(adminDb).update({
      returnKind: "EMPTY",
      status: "CONFIRMED",
      acceptedQty: 2,
      rejectedQty: 0,
      pendingQty: 0,
      adminReceiverId: 1,
      adminReceiverName: "Ragavan",
      confirmedAtMs: 1733558900000,
      updatedAt: pastDate(50),
    })
  );
  await assertSucceeds(
    verRef(adminDb).update({
      status: "CONFIRMED",
      acceptedQty: 2,
      rejectedQty: 0,
      pendingQty: 0,
      adminReceiverId: 1,
      adminReceiverName: "Ragavan",
      confirmedAtMs: 1733558900000,
      updatedAt: pastDate(50),
    })
  );
});

test("v9.8.0: Purchase QR batches & Empty Cylinder Return to Supplier enforce Admin-only writes, handover confirmation, Owner/Supervisor view-only, and delete denied", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const OWNER_UID = "owner-v980-view";
  const SUPERVISOR_UID = "supervisor-v980-view";
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const supervisorDb = testEnv.authenticatedContext(SUPERVISOR_UID).firestore();
  const members = [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID, SUPERVISOR_UID];

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID, displayName: "Nadeem", role: "STAFF", createdAt: ts, updatedAt: ts,
    });
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID, displayName: "Owner View", role: "OWNER_VIEW", createdAt: ts, updatedAt: ts,
    });
    await db.collection("users").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID, displayName: "Supervisor Monitor", role: "SUPERVISOR", createdAt: ts, updatedAt: ts,
    });
    await db.collection("workspaces").doc(WORKSPACE_ID).update({ memberUids: members, updatedAt: ts });
  });

  const pqRef = (db, id = "PQR-TEST-001") =>
    db.collection("workspaces").doc(WORKSPACE_ID).collection("purchase_qr_batches").doc(id);
  const srRef = (db, id = "SRET-TEST-001") =>
    db.collection("workspaces").doc(WORKSPACE_ID).collection("supplier_empty_return_batches").doc(id);

  const purchasePayload = {
    batchKey: "PQR-TEST-001",
    referenceNumber: "PUR-20261207-001",
    businessDate: "2026-12-07",
    timestampMs: 1733558400000,
    supplierId: 1,
    supplierName: "Arab Gas Supplier LLC",
    categoryName: "Cooking Gas",
    productId: 1,
    productName: "22 KG LPG",
    brandName: "Arab Gas",
    conditionStatus: "FULL",
    scannedCount: 10,
    acceptedCount: 10,
    rejectedCount: 0,
    duplicateCount: 0,
    qrSerialsCsv: "CA-P1,CA-P2",
    notes: "Purchase QR test",
    actorId: 1,
    actorName: "Ragavan",
    actorRole: "ADMIN",
    createdByUid: ADMIN_UID,
    memberUids: members,
    createdAt: ts,
    updatedAt: ts,
  };

  // Staff, Owner, Supervisor CANNOT create purchase_qr_batches
  await assertFails(pqRef(staffDb).set({ ...purchasePayload, createdByUid: STAFF_NADEEM_UID }));
  await assertFails(pqRef(ownerDb).set({ ...purchasePayload, createdByUid: OWNER_UID }));
  await assertFails(pqRef(supervisorDb).set({ ...purchasePayload, createdByUid: SUPERVISOR_UID }));

  // Admin CAN create purchase_qr_batches; Owner & Supervisor CAN read; Delete & Update DENIED
  await assertSucceeds(pqRef(adminDb).set(purchasePayload));
  await assertSucceeds(pqRef(ownerDb).get());
  await assertSucceeds(pqRef(supervisorDb).get());
  await assertFails(pqRef(adminDb).update({ acceptedCount: 11, updatedAt: pastDate(50) }));
  await assertFails(pqRef(adminDb).delete());

  const preparedSupplierReturn = {
    returnKey: "SRET-TEST-001",
    returnReference: "SR-20261207-0001",
    originalPurchaseRef: "PUR-20261207-001",
    businessDate: "2026-12-07",
    preparedAtMs: 1733558400000,
    handoverConfirmedAtMs: 0,
    supplierId: 1,
    supplierName: "Arab Gas Supplier LLC",
    categoryName: "Cooking Gas",
    productId: 1,
    productName: "22 KG LPG",
    brandName: "Arab Gas",
    cylinderCondition: "EMPTY",
    returnReason: "Empty refill return",
    plannedQty: 2,
    handoverScannedQty: 0,
    qrSerialsCsv: "",
    status: "PREPARED",
    preparedById: 1,
    preparedByName: "Ragavan",
    verifiedById: 0,
    verifiedByName: "",
    supplierReceivedByName: "",
    notes: "",
    createdByUid: ADMIN_UID,
    memberUids: members,
    createdAt: ts,
    updatedAt: ts,
  };

  // Staff/Owner/Supervisor CANNOT create supplier_empty_return_batches
  await assertFails(srRef(staffDb).set({ ...preparedSupplierReturn, createdByUid: STAFF_NADEEM_UID }));
  await assertFails(srRef(ownerDb).set({ ...preparedSupplierReturn, createdByUid: OWNER_UID }));
  await assertFails(srRef(supervisorDb).set({ ...preparedSupplierReturn, createdByUid: SUPERVISOR_UID }));

  // Admin CAN create PREPARED return, then confirm HANDOVER_CONFIRMED; Owner/Supervisor CAN read; Delete DENIED
  await assertSucceeds(srRef(adminDb).set(preparedSupplierReturn));
  await assertSucceeds(srRef(ownerDb).get());
  await assertSucceeds(srRef(supervisorDb).get());

  // Handover confirmation with 0 scanned QRs MUST FAIL
  await assertFails(
    srRef(adminDb).update({
      status: "HANDOVER_CONFIRMED",
      handoverScannedQty: 0,
      handoverConfirmedAtMs: 1733558900000,
      verifiedById: 1,
      verifiedByName: "Ragavan",
      supplierReceivedByName: "Supplier Driver",
      updatedAt: pastDate(50),
    })
  );

  // Handover confirmation with >= 1 scanned QR SUCCEEDS
  await assertSucceeds(
    srRef(adminDb).update({
      status: "HANDOVER_CONFIRMED",
      handoverScannedQty: 2,
      qrSerialsCsv: "CA-E1,CA-E2",
      handoverConfirmedAtMs: 1733558900000,
      verifiedById: 1,
      verifiedByName: "Ragavan",
      supplierReceivedByName: "Supplier Driver",
      updatedAt: pastDate(50),
    })
  );

  // Once HANDOVER_CONFIRMED, further mutation or deletion is DENIED
  await assertFails(srRef(adminDb).update({ handoverScannedQty: 3, updatedAt: pastDate(20) }));
  await assertFails(srRef(adminDb).delete());
});

test("v10.0.0 Anti-Theft rules enforce append-only audit logs, Admin-only alert/closing resolution, and zero deletions", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const OWNER_UID = "owner_at_uid";
  const SUPERVISOR_UID = "sup_at_uid";
  const members = [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID, SUPERVISOR_UID];

  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID, { email: "nadeem@example.com", email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: "owner@example.com", email_verified: true }).firestore();
  const supervisorDb = testEnv.authenticatedContext(SUPERVISOR_UID, { email: "sup@example.com", email_verified: true }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID, displayName: "Nadeem", role: "STAFF", activeWorkspaceId: WORKSPACE_ID, createdAt: ts, updatedAt: ts,
    });
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID, displayName: "Owner", role: "OWNER_VIEW", activeWorkspaceId: WORKSPACE_ID, createdAt: ts, updatedAt: ts,
    });
    await db.collection("users").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID, displayName: "Supervisor", role: "SUPERVISOR", activeWorkspaceId: WORKSPACE_ID, createdAt: ts, updatedAt: ts,
    });
    await db.collection("workspaces").doc(WORKSPACE_ID).update({ memberUids: members, updatedAt: pastDate(2000) });
  });

  const alertRef = (db) => db.collection("workspaces").doc(WORKSPACE_ID).collection("anti_theft_security_alerts").doc("SEC-TEST-001");
  const auditRef = (db, id) => db.collection("workspaces").doc(WORKSPACE_ID).collection("permanent_cylinder_audit_logs").doc(id);
  const closingRef = (db) => db.collection("workspaces").doc(WORKSPACE_ID).collection("vehicle_closing_verifications").doc("VCL-TEST-001");

  const alertPayload = {
    alertKey: "SEC-TEST-001",
    alertType: "WRONG_CYLINDER_QR",
    severity: "CRITICAL",
    businessDate: "2026-12-07",
    qrCodeId: "CAG-0001",
    details: "Wrong cylinder detected during delivery",
    isResolved: false,
    timestampMs: 1733558400000,
    createdByUid: STAFF_NADEEM_UID,
    memberUids: members,
    createdAt: ts,
  };

  // Owner & Supervisor CANNOT write alerts; Staff CAN report unresolved alert; Staff CANNOT resolve or delete
  await assertFails(ownerDb.collection("workspaces").doc(WORKSPACE_ID).collection("anti_theft_security_alerts").doc("SEC-TEST-001").set({ ...alertPayload, createdByUid: OWNER_UID }));
  await assertSucceeds(alertRef(staffDb).set(alertPayload));
  await assertFails(alertRef(staffDb).update({ isResolved: true }));
  await assertSucceeds(alertRef(adminDb).update({ isResolved: true }));
  await assertFails(alertRef(adminDb).delete());

  // Permanent audit log: Staff can append normal log, CANNOT create Admin correction, NOBODY can update or delete
  const staffAudit = {
    auditKey: "AUD-TEST-001",
    transactionRef: "DEL-001",
    isAdminCorrection: false,
    operationType: "VERIFIED_CUSTOMER_DELIVERY",
    qrCodeId: "CAG-0001",
    businessDate: "2026-12-07",
    timestampMs: 1733558400000,
    createdByUid: STAFF_NADEEM_UID,
    memberUids: members,
    createdAt: ts,
  };
  await assertSucceeds(auditRef(staffDb, "AUD-TEST-001").set(staffAudit));
  await assertFails(auditRef(staffDb, "AUD-CORR-FAKE").set({ ...staffAudit, auditKey: "AUD-CORR-FAKE", isAdminCorrection: true }));
  await assertSucceeds(auditRef(adminDb, "AUD-CORR-001").set({ ...staffAudit, auditKey: "AUD-CORR-001", isAdminCorrection: true, createdByUid: ADMIN_UID }));
  await assertFails(auditRef(adminDb, "AUD-TEST-001").update({ operationType: "TAMPERED" }));
  await assertFails(auditRef(adminDb, "AUD-TEST-001").delete());

  // Vehicle closing discrepancy: Staff can submit PENDING_ADMIN_VERIFICATION, CANNOT resolve/delete; Admin CAN resolve, CANNOT delete
  const closingPayload = {
    closingKey: "VCL-TEST-001",
    businessDate: "2026-12-07",
    vehicleId: 1,
    vehicleName: "NADEEM",
    staffId: 2,
    staffName: "Nadeem",
    status: "PENDING_ADMIN_VERIFICATION",
    timestampMs: 1733558400000,
    createdByUid: STAFF_NADEEM_UID,
    memberUids: members,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(closingRef(staffDb).set(closingPayload));
  await assertFails(closingRef(staffDb).update({ status: "ADMIN_RESOLVED", updatedAt: pastDate(50) }));
  await assertFails(closingRef(staffDb).delete());
  await assertSucceeds(closingRef(adminDb).update({ status: "ADMIN_RESOLVED", updatedAt: pastDate(50) }));
  await assertFails(closingRef(adminDb).delete());
  await assertSucceeds(closingRef(supervisorDb).get());
});

test("v11.2.0 BI & Security Rules: Sivan-only Purchase, Smart Anomalies, Reconciliation, Low Stock Thresholds, and Strictly Append-Only Audit Log", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const OWNER_UID = "owner_bi_uid";
  const SUPERVISOR_UID = "supervisor_bi_uid";
  const SIVAN_UID = "staff_sivan_uid";

  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const sivanDb = testEnv.authenticatedContext(SIVAN_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const supervisorDb = testEnv.authenticatedContext(SUPERVISOR_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const members = [ADMIN_UID, STAFF_NADEEM_UID, SIVAN_UID, OWNER_UID, SUPERVISOR_UID];

  // Seed user profiles & workspace membership using admin-side setup
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      activeWorkspaceId: WORKSPACE_ID,
      linkedStaffUsername: "nadeem",
      linkedStaffRole: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(SIVAN_UID).set({
      userId: SIVAN_UID,
      displayName: "Sivan",
      role: "STAFF",
      activeWorkspaceId: WORKSPACE_ID,
      linkedStaffUsername: "sivan",
      linkedStaffRole: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Owner Executive",
      role: "OWNER_VIEW",
      activeWorkspaceId: WORKSPACE_ID,
      linkedStaffUsername: "owner",
      linkedStaffRole: "OWNER_VIEW",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID,
      displayName: "Supervisor Executive",
      role: "SUPERVISOR",
      activeWorkspaceId: WORKSPACE_ID,
      linkedStaffUsername: "supervisor",
      linkedStaffRole: "SUPERVISOR",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: members,
      updatedAt: pastDate(1000),
    });
  });

  // 1. SIVAN PURCHASE BATCHES: Sivan CAN create PENDING_STORE_RECEIVING; other Staff (Nadeem) DENIED; Owner/Supervisor View-Only; Admin full verify; delete denied
  const sivanRef = (db, id) => db.collection("workspaces").doc(WORKSPACE_ID).collection("sivan_purchase_batches").doc(id);
  const sivanBatchPayload = {
    batchKey: "SIV-001",
    purchaseReference: "SIV-PUR-2026-001",
    brandName: "Arab Gas",
    cylinderSize: "22 KG",
    scannedCount: 5,
    acceptedCount: 0,
    status: "PENDING_STORE_RECEIVING",
    sivanStaffName: "Sivan",
    businessDate: "2026-12-09",
    createdByUid: SIVAN_UID,
    memberUids: members,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(sivanRef(sivanDb, "SIV-001").set(sivanBatchPayload));
  await assertFails(sivanRef(staffDb, "SIV-NADEEM").set({ ...sivanBatchPayload, batchKey: "SIV-NADEEM", createdByUid: STAFF_NADEEM_UID }));
  await assertFails(sivanRef(staffDb, "SIV-001").get());
  await assertFails(sivanRef(ownerDb, "SIV-OWNER").set({ ...sivanBatchPayload, batchKey: "SIV-OWNER", createdByUid: OWNER_UID }));
  await assertFails(sivanRef(supervisorDb, "SIV-SUP").set({ ...sivanBatchPayload, batchKey: "SIV-SUP", createdByUid: SUPERVISOR_UID }));
  await assertSucceeds(sivanRef(ownerDb, "SIV-001").get());
  await assertSucceeds(sivanRef(supervisorDb, "SIV-001").get());
  await assertFails(sivanRef(sivanDb, "SIV-001").update({ status: "ADMIN_VERIFIED", acceptedCount: 5, updatedAt: pastDate(500) }));
  await assertSucceeds(sivanRef(adminDb, "SIV-001").update({ status: "ADMIN_VERIFIED", acceptedCount: 5, updatedAt: pastDate(500) }));
  await assertFails(sivanRef(adminDb, "SIV-001").delete());
  await assertFails(sivanRef(outsiderDb, "SIV-001").get());
  await assertFails(sivanRef(unauthDb, "SIV-001").get());

  // 2. SMART ANOMALY ALERTS: Writable member creates PENDING_INVESTIGATION; Admin-only verification update; Owner/Supervisor view-only; delete denied
  const anomalyRef = (db, id) => db.collection("workspaces").doc(WORKSPACE_ID).collection("smart_anomaly_alerts").doc(id);
  const anomalyPayload = {
    alertKey: "ANOM-001",
    alertType: "DUPLICATE_QR",
    severity: "CRITICAL",
    businessDate: "2026-12-09",
    qrSerialNumber: "CAG-9001",
    staffName: "Nadeem",
    vehicleName: "NADEEM",
    previousStockSummary: "Full=10",
    currentStockSummary: "Full=10",
    timestampMs: Date.now() - 1000,
    details: "Duplicate QR scan detected; requires Admin investigation.",
    verificationStatus: "PENDING_INVESTIGATION",
    createdByUid: STAFF_NADEEM_UID,
    memberUids: members,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(anomalyRef(staffDb, "ANOM-001").set(anomalyPayload));
  await assertFails(anomalyRef(ownerDb, "ANOM-002").set({ ...anomalyPayload, alertKey: "ANOM-002", createdByUid: OWNER_UID }));
  await assertSucceeds(anomalyRef(ownerDb, "ANOM-001").get());
  await assertSucceeds(anomalyRef(supervisorDb, "ANOM-001").get());
  await assertFails(anomalyRef(staffDb, "ANOM-001").update({ verificationStatus: "DISMISSED_FALSE_POSITIVE", updatedAt: pastDate(400) }));
  await assertFails(anomalyRef(ownerDb, "ANOM-001").update({ verificationStatus: "CONFIRMED_ISSUE", updatedAt: pastDate(400) }));
  await assertFails(anomalyRef(supervisorDb, "ANOM-001").update({ verificationStatus: "CONFIRMED_ISSUE", updatedAt: pastDate(400) }));
  await assertSucceeds(anomalyRef(adminDb, "ANOM-001").update({ verificationStatus: "CONFIRMED_ISSUE", updatedAt: pastDate(400) }));
  await assertFails(anomalyRef(adminDb, "ANOM-001").delete());

  // 3. DAILY STOCK RECONCILIATIONS: Admin-only create/update; Owner/Supervisor read-only; Staff denied; delete denied
  const reconRef = (db, id) => db.collection("workspaces").doc(WORKSPACE_ID).collection("daily_stock_reconciliations").doc(id);
  const reconPayload = {
    reconciliationKey: "RECON-2026-12-09-STORE-LPG",
    businessDate: "2026-12-09",
    scope: "MAIN_STORE",
    vehicleId: 0,
    vehicleName: "Main Store",
    groupType: "CATEGORY",
    groupName: "LPG",
    expectedClosingFull: 20,
    recordedClosingFull: 20,
    discrepancyFull: 0,
    expectedClosingEmpty: 10,
    recordedClosingEmpty: 10,
    discrepancyEmpty: 0,
    hasDiscrepancy: false,
    verificationStatus: "PENDING_ADMIN_VERIFICATION",
    updatedByUid: ADMIN_UID,
    memberUids: members,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertFails(reconRef(staffDb, "RECON-2026-12-09-STORE-LPG").set({ ...reconPayload, updatedByUid: STAFF_NADEEM_UID }));
  await assertFails(reconRef(ownerDb, "RECON-2026-12-09-STORE-LPG").set({ ...reconPayload, updatedByUid: OWNER_UID }));
  await assertFails(reconRef(supervisorDb, "RECON-2026-12-09-STORE-LPG").set({ ...reconPayload, updatedByUid: SUPERVISOR_UID }));
  await assertSucceeds(reconRef(adminDb, "RECON-2026-12-09-STORE-LPG").set(reconPayload));
  await assertSucceeds(reconRef(ownerDb, "RECON-2026-12-09-STORE-LPG").get());
  await assertSucceeds(reconRef(supervisorDb, "RECON-2026-12-09-STORE-LPG").get());
  await assertFails(reconRef(staffDb, "RECON-2026-12-09-STORE-LPG").get());
  await assertSucceeds(reconRef(adminDb, "RECON-2026-12-09-STORE-LPG").update({ verificationStatus: "ADMIN_VERIFIED_MATCH", updatedAt: pastDate(300) }));
  await assertFails(reconRef(adminDb, "RECON-2026-12-09-STORE-LPG").delete());

  // 4. SMART LOW STOCK THRESHOLDS: Admin-only write; Executive read; Owner/Supervisor/Staff write denied; delete denied
  const threshRef = (db, id) => db.collection("workspaces").doc(WORKSPACE_ID).collection("smart_low_stock_thresholds").doc(id);
  const threshPayload = {
    thresholdKey: "BRAND_ARAB_GAS",
    scopeType: "BRAND",
    targetName: "Arab Gas",
    minFullQty: 10,
    minEmptyQty: 5,
    isEnabled: true,
    updatedByUid: ADMIN_UID,
    memberUids: members,
    updatedAt: ts,
  };
  await assertFails(threshRef(staffDb, "BRAND_ARAB_GAS").set({ ...threshPayload, updatedByUid: STAFF_NADEEM_UID }));
  await assertFails(threshRef(ownerDb, "BRAND_ARAB_GAS").set({ ...threshPayload, updatedByUid: OWNER_UID }));
  await assertFails(threshRef(supervisorDb, "BRAND_ARAB_GAS").set({ ...threshPayload, updatedByUid: SUPERVISOR_UID }));
  await assertSucceeds(threshRef(adminDb, "BRAND_ARAB_GAS").set(threshPayload));
  await assertSucceeds(threshRef(ownerDb, "BRAND_ARAB_GAS").get());
  await assertSucceeds(threshRef(supervisorDb, "BRAND_ARAB_GAS").get());
  await assertFails(threshRef(adminDb, "BRAND_ARAB_GAS").delete());

  // 5. CENTRAL SMART AUDIT LOGS: STRICTLY APPEND-ONLY (update & delete permanently denied for ALL roles including Admin!)
  const auditRef = (db, id) => db.collection("workspaces").doc(WORKSPACE_ID).collection("central_smart_audit_logs").doc(id);
  const auditPayload = {
    auditKey: "CAUD-001",
    userId: 2,
    userName: "Nadeem",
    userRole: "STAFF",
    actionPerformed: "QR_DELIVERY_COMPLETED",
    qrSerialNumber: "CAG-9001",
    productName: "Arab Gas 22KG",
    gasCategory: "LPG",
    vehicleName: "NADEEM",
    customerName: "Al Noor Restaurant",
    businessDate: "2026-12-09",
    timestampMs: Date.now() - 1000,
    previousValue: "Full=10",
    newValue: "Full=9",
    transactionRef: "TX-9001",
    verificationStatus: "RECORDED",
    createdByUid: STAFF_NADEEM_UID,
    memberUids: members,
    createdAt: ts,
  };
  await assertSucceeds(auditRef(staffDb, "CAUD-001").set(auditPayload));
  await assertFails(auditRef(ownerDb, "CAUD-OWN").set({ ...auditPayload, auditKey: "CAUD-OWN", createdByUid: OWNER_UID }));
  await assertSucceeds(auditRef(ownerDb, "CAUD-001").get());
  await assertSucceeds(auditRef(supervisorDb, "CAUD-001").get());
  await assertSucceeds(auditRef(adminDb, "CAUD-001").get());
  await assertFails(auditRef(staffDb, "CAUD-001").update({ actionPerformed: "TAMPERED" }));
  await assertFails(auditRef(adminDb, "CAUD-001").update({ actionPerformed: "TAMPERED" }));
  await assertFails(auditRef(staffDb, "CAUD-001").delete());
  await assertFails(auditRef(adminDb, "CAUD-001").delete());
  await assertFails(auditRef(outsiderDb, "CAUD-001").get());
});

test("Admin-Only Manual Sales Entry (Temporary Mode): Admin write, Owner/Supervisor view-only, Staff completely blocked, Delete denied", async () => {
  const { adminDb, ts } = await seedWorkspaceWithAdminAndInvite();
  const OWNER_UID = "owner_manual_uid";
  const SUPERVISOR_UID = "supervisor_manual_uid";
  const staffDb = testEnv.authenticatedContext(STAFF_NADEEM_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const supervisorDb = testEnv.authenticatedContext(SUPERVISOR_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const members = [ADMIN_UID, STAFF_NADEEM_UID, OWNER_UID, SUPERVISOR_UID];

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STAFF_NADEEM_UID).set({
      userId: STAFF_NADEEM_UID,
      displayName: "Nadeem",
      role: "STAFF",
      activeWorkspaceId: WORKSPACE_ID,
      linkedStaffUsername: "nadeem",
      linkedStaffRole: "STAFF",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Owner View",
      role: "OWNER_VIEW",
      activeWorkspaceId: WORKSPACE_ID,
      linkedStaffUsername: "owner",
      linkedStaffRole: "OWNER_VIEW",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(SUPERVISOR_UID).set({
      userId: SUPERVISOR_UID,
      displayName: "Supervisor",
      role: "SUPERVISOR",
      activeWorkspaceId: WORKSPACE_ID,
      linkedStaffUsername: "supervisor",
      linkedStaffRole: "SUPERVISOR",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("workspaces").doc(WORKSPACE_ID).update({
      memberUids: members,
      updatedAt: pastDate(900),
    });
  });

  // 1. OPERATING MODE in admin_settings: Admin only
  const settingsRef = (db) => db.collection("workspaces").doc(WORKSPACE_ID).collection("admin_settings").doc("drive_backup");
  await assertSucceeds(
    settingsRef(adminDb).set({
      settingId: "drive_backup",
      autoDriveBackupEnabled: false,
      lastDriveBackupAtMs: 0,
      lastDriveFileId: "",
      lastDriveBackupStatus: "Ready",
      operatingMode: "TEMPORARY_MANUAL_OPERATIONS",
      updatedByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    settingsRef(adminDb).update({
      operatingMode: "QR_OPERATIONS_READY",
      updatedByUid: ADMIN_UID,
      updatedAt: pastDate(600),
    })
  );
  await assertFails(
    settingsRef(staffDb).update({
      operatingMode: "TEMPORARY_MANUAL_OPERATIONS",
      updatedByUid: STAFF_NADEEM_UID,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    settingsRef(ownerDb).update({
      operatingMode: "TEMPORARY_MANUAL_OPERATIONS",
      updatedByUid: OWNER_UID,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    settingsRef(supervisorDb).update({
      operatingMode: "TEMPORARY_MANUAL_OPERATIONS",
      updatedByUid: SUPERVISOR_UID,
      updatedAt: pastDate(500),
    })
  );

  // 2. ADMIN MANUAL SALES: Admin create/update; Owner & Supervisor read-only; Staff CANNOT read or write; Delete DENIED
  const saleRef = (db, id) => db.collection("workspaces").doc(WORKSPACE_ID).collection("admin_manual_sales").doc(id);
  const salePayload = {
    saleKey: "msale_key_001",
    saleReference: "MSALE-20261214-ABC123",
    businessDate: "2026-12-14",
    saleTimestampMs: Date.now() - 1000,
    staffId: 2,
    staffName: "Nadeem",
    vehicleId: 1,
    vehicleName: "NADEEM",
    customerName: "Al Noor Restaurant",
    customerPhone: "+971501234567",
    totalFullDelivered: 5,
    totalEmptyCollected: 4,
    totalAmountAed: 450.0,
    amountReceivedAed: 300.0,
    outstandingBalanceAed: 150.0,
    paymentMethod: "CASH",
    notes: "Temporary manual entry",
    status: "ACTIVE",
    adminOverrideUsed: false,
    adminOverrideReason: "",
    cancellationOrCorrectionReason: "",
    itemCount: 2,
    itemsSummary: "LPG Arab Gas 22 KG (F:3/E:2); LPG Emirates Gas 22 KG (F:2/E:2)",
    createdByAdminId: 1,
    createdByAdminName: "Admin",
    createdByUid: ADMIN_UID,
    memberUids: members,
    createdAt: ts,
    updatedAt: ts,
  };

  // Staff, Owner, Supervisor CANNOT create manual sales
  await assertFails(saleRef(staffDb, "msale_staff_hack").set({ ...salePayload, saleKey: "msale_staff_hack", createdByUid: STAFF_NADEEM_UID }));
  await assertFails(saleRef(ownerDb, "msale_owner_hack").set({ ...salePayload, saleKey: "msale_owner_hack", createdByUid: OWNER_UID }));
  await assertFails(saleRef(supervisorDb, "msale_sup_hack").set({ ...salePayload, saleKey: "msale_sup_hack", createdByUid: SUPERVISOR_UID }));

  // Admin creates manual sale
  await assertSucceeds(saleRef(adminDb, "msale_key_001").set(salePayload));

  // Admin, Owner, Supervisor CAN read; Staff & Outsider CANNOT read
  await assertSucceeds(saleRef(adminDb, "msale_key_001").get());
  await assertSucceeds(saleRef(ownerDb, "msale_key_001").get());
  await assertSucceeds(saleRef(supervisorDb, "msale_key_001").get());
  await assertFails(saleRef(staffDb, "msale_key_001").get());
  await assertFails(saleRef(outsiderDb, "msale_key_001").get());

  // Admin CAN update (payment/cancel); Staff/Owner/Supervisor CANNOT update; Nobody (not even Admin) can delete
  await assertSucceeds(saleRef(adminDb, "msale_key_001").update({ amountReceivedAed: 450.0, outstandingBalanceAed: 0.0, updatedAt: pastDate(400) }));
  await assertFails(saleRef(staffDb, "msale_key_001").update({ amountReceivedAed: 0.0, updatedAt: pastDate(300) }));
  await assertFails(saleRef(ownerDb, "msale_key_001").update({ status: "CANCELLED", updatedAt: pastDate(300) }));
  await assertFails(saleRef(supervisorDb, "msale_key_001").update({ status: "CANCELLED", updatedAt: pastDate(300) }));
  await assertFails(saleRef(adminDb, "msale_key_001").delete());
  await assertFails(saleRef(staffDb, "msale_key_001").delete());

  // 3. ADMIN MANUAL STOCK ADJUSTMENTS: Admin create ONLY; Owner/Supervisor read-only; Staff denied; update & delete denied
  const adjRef = (db, id) => db.collection("workspaces").doc(WORKSPACE_ID).collection("admin_manual_stock_adjustments").doc(id);
  const adjPayload = {
    adjustmentKey: "madj_001",
    referenceNumber: "MADJ-20261214-XYZ123",
    businessDate: "2026-12-14",
    timestampMs: Date.now() - 1000,
    scope: "VEHICLE",
    vehicleName: "NADEEM",
    gasCategory: "LPG_ARAB_GAS",
    brandName: "Arab Gas",
    productId: 1,
    productName: "22 KG",
    fullDelta: -2,
    emptyDelta: 2,
    previousFull: 10,
    newFull: 8,
    previousEmpty: 3,
    newEmpty: 5,
    reason: "Physical count reconciliation after manual delivery",
    adminOverrideUsed: false,
    adminId: 1,
    adminName: "Admin",
    createdByUid: ADMIN_UID,
    memberUids: members,
    createdAt: ts,
  };
  await assertFails(adjRef(staffDb, "madj_staff").set({ ...adjPayload, adjustmentKey: "madj_staff", createdByUid: STAFF_NADEEM_UID }));
  await assertFails(adjRef(ownerDb, "madj_owner").set({ ...adjPayload, adjustmentKey: "madj_owner", createdByUid: OWNER_UID }));
  await assertFails(adjRef(supervisorDb, "madj_sup").set({ ...adjPayload, adjustmentKey: "madj_sup", createdByUid: SUPERVISOR_UID }));
  await assertSucceeds(adjRef(adminDb, "madj_001").set(adjPayload));
  await assertSucceeds(adjRef(ownerDb, "madj_001").get());
  await assertSucceeds(adjRef(supervisorDb, "madj_001").get());
  await assertFails(adjRef(staffDb, "madj_001").get());
  await assertFails(adjRef(adminDb, "madj_001").update({ reason: "Tampered reason" }));
  await assertFails(adjRef(adminDb, "madj_001").delete());

  // 4. ADMIN MANUAL SALES AUDIT LOGS: Strict append-only; Admin create; Owner/Supervisor read-only; Staff denied
  const mAuditRef = (db, id) => db.collection("workspaces").doc(WORKSPACE_ID).collection("admin_manual_sales_audit_logs").doc(id);
  const mAuditPayload = {
    auditKey: "msale_aud_001",
    saleReference: "MSALE-20261214-ABC123",
    actionType: "SALE_CREATED",
    adminId: 1,
    adminName: "Admin",
    actorRole: "ADMIN",
    businessDate: "2026-12-14",
    timestampMs: Date.now() - 1000,
    previousValuesJson: "{\"full\":10}",
    updatedValuesJson: "{\"full\":5}",
    reason: "Admin recorded manual sale",
    overrideUsed: false,
    createdByUid: ADMIN_UID,
    memberUids: members,
    createdAt: ts,
  };
  await assertFails(mAuditRef(staffDb, "msale_aud_staff").set({ ...mAuditPayload, auditKey: "msale_aud_staff", createdByUid: STAFF_NADEEM_UID }));
  await assertFails(mAuditRef(ownerDb, "msale_aud_owner").set({ ...mAuditPayload, auditKey: "msale_aud_owner", createdByUid: OWNER_UID }));
  await assertSucceeds(mAuditRef(adminDb, "msale_aud_001").set(mAuditPayload));
  await assertSucceeds(mAuditRef(ownerDb, "msale_aud_001").get());
  await assertSucceeds(mAuditRef(supervisorDb, "msale_aud_001").get());
  await assertFails(mAuditRef(staffDb, "msale_aud_001").get());
  await assertFails(mAuditRef(adminDb, "msale_aud_001").update({ reason: "Tampered" }));
  await assertFails(mAuditRef(adminDb, "msale_aud_001").delete());
});














