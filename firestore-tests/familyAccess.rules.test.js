const fs = require("node:fs");
const path = require("node:path");
const assert = require("node:assert/strict");
const { after, before, beforeEach, test } = require("node:test");
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  query,
  serverTimestamp,
  setDoc,
  Timestamp,
  updateDoc,
  where,
  writeBatch,
} = require("firebase/firestore");

const PROJECT_ID = "ekalinga-rules-test";
const SENIOR_ID = "senior-test";
const FAMILY_ID = "family-test";
const CODE = "23456789AB";

let testEnvironment;

function inviteData(overrides = {}) {
  return {
    seniorUid: SENIOR_ID,
    seniorName: "Test Senior",
    seniorPhotoUrl: "",
    canAccessSOS: true,
    canAccessPrescriptions: true,
    canAccessMessages: true,
    canAccessAppointments: true,
    createdAt: serverTimestamp(),
    expiresAt: Timestamp.fromMillis(Date.now() + 2 * 60 * 1000),
    used: false,
    redeemedByUid: "",
    ...overrides,
  };
}

async function seedAccounts() {
  await testEnvironment.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, "users", SENIOR_ID), {
      id: SENIOR_ID,
      role: "SENIOR",
      name: "Test Senior",
      photoUrl: "",
      linkedSeniorId: "",
      linkedSeniorName: "",
      linkedSeniorPhotoUrl: "",
    });
    await setDoc(doc(db, "users", FAMILY_ID), {
      id: FAMILY_ID,
      role: "FAMILY",
      name: "Test Caregiver",
      linkedSeniorId: "",
      linkedSeniorName: "",
      linkedSeniorPhotoUrl: "",
    });
  });
}

async function createInvite(overrides = {}) {
  const db = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  await setDoc(doc(db, "familyInvites", CODE), inviteData(overrides));
}

async function redeemInvite(caregiverId = FAMILY_ID, code = CODE) {
  const db = testEnvironment.authenticatedContext(caregiverId).firestore();
  const inviteRef = doc(db, "familyInvites", code);
  const inviteSnapshot = await getDoc(inviteRef);
  const invite = inviteSnapshot.data();
  const memberRef = doc(db, "users", SENIOR_ID, "familyMembers", caregiverId);
  const summaryRef = doc(db, "users", SENIOR_ID, "familySummaries", caregiverId);
  const caregiverRef = doc(db, "users", caregiverId);
  const batch = writeBatch(db);
  batch.update(inviteRef, {
    used: true,
    redeemedByUid: caregiverId,
    redeemedAt: serverTimestamp(),
  });
  batch.set(memberRef, {
    id: caregiverId,
    seniorUserId: SENIOR_ID,
    name: "Test Caregiver",
    relationship: "Family Caregiver",
    phoneNumber: "",
    lastActive: "Linked just now",
    accessLevel: "Full Access",
    avatarInitials: "TC",
    canAccessSOS: invite.canAccessSOS,
    canAccessPrescriptions: invite.canAccessPrescriptions,
    canAccessMessages: invite.canAccessMessages,
    canAccessAppointments: invite.canAccessAppointments,
    isPrimary: true,
    inviteCode: code,
  });
  batch.set(summaryRef, {
    name: invite.seniorName,
    photoUrl: invite.seniorPhotoUrl,
    updatedAt: serverTimestamp(),
  });
  batch.update(caregiverRef, {
    linkedSeniorId: SENIOR_ID,
    linkedSeniorName: invite.seniorName,
    linkedSeniorPhotoUrl: invite.seniorPhotoUrl,
  });
  await batch.commit();
}

before(async () => {
  testEnvironment = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: "127.0.0.1",
      port: 8080,
      rules: fs.readFileSync(path.join(__dirname, "..", "firestore.rules"), "utf8"),
    },
  });
});

beforeEach(async () => {
  await testEnvironment.clearFirestore();
  await seedAccounts();
});

after(async () => {
  await testEnvironment.cleanup();
});

test("senior creates a short-lived invite, and family redeems it atomically once", async () => {
  const seniorDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  await assertSucceeds(setDoc(doc(seniorDb, "familyInvites", CODE), inviteData()));
  await redeemInvite();

  const caregiverDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  const summary = await assertSucceeds(
    getDoc(doc(caregiverDb, "users", SENIOR_ID, "familySummaries", FAMILY_ID)),
  );
  assert.equal(summary.data().name, "Test Senior");
  await assertFails(getDoc(doc(caregiverDb, "users", SENIOR_ID)));

  const seniorInviteDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  await assertFails(setDoc(doc(seniorInviteDb, "familyInvites", `${CODE}2`), inviteData()));
  await assertFails(redeemInvite());
});

test("only senior accounts can create invites and roles cannot be escalated", async () => {
  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  await assertFails(setDoc(doc(familyDb, "familyInvites", CODE), inviteData()));
  await assertFails(updateDoc(doc(familyDb, "users", FAMILY_ID), { role: "SENIOR" }));
});

test("caregiver can relink with a fresh invite after a stale link", async () => {
  await testEnvironment.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await updateDoc(doc(db, "users", FAMILY_ID), {
      linkedSeniorId: "retired-senior",
      linkedSeniorName: "Retired Senior",
      linkedSeniorPhotoUrl: "",
    });
    await setDoc(doc(db, "users", "retired-senior", "familySummaries", FAMILY_ID), {
      name: "Retired Senior",
      photoUrl: "",
    });
  });
  await createInvite();
  await redeemInvite();
});

test("caregiver can switch links with a fresh invite and loses prior senior access", async () => {
  await testEnvironment.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, "users", "previous-senior"), {
      id: "previous-senior",
      role: "SENIOR",
    });
    await updateDoc(doc(db, "users", FAMILY_ID), {
      linkedSeniorId: "previous-senior",
      linkedSeniorName: "Previous Senior",
      linkedSeniorPhotoUrl: "",
    });
    await setDoc(doc(db, "users", "previous-senior", "familyMembers", FAMILY_ID), {
      id: FAMILY_ID,
      seniorUserId: "previous-senior",
    });
    await setDoc(doc(db, "users", "previous-senior", "familySummaries", FAMILY_ID), {
      name: "Previous Senior",
      photoUrl: "",
    });
  });
  await createInvite();
  await redeemInvite();

  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  await assertFails(
    getDoc(doc(familyDb, "users", "previous-senior", "familySummaries", FAMILY_ID)),
  );
});

test("caregiver can redeem a fresh invite over stale membership and summary documents", async () => {
  await testEnvironment.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, "users", SENIOR_ID, "familyMembers", FAMILY_ID), {
      id: FAMILY_ID,
      seniorUserId: SENIOR_ID,
      name: "Old caregiver entry",
    });
    await setDoc(doc(db, "users", SENIOR_ID, "familySummaries", FAMILY_ID), {
      name: "Old senior entry",
      photoUrl: "",
    });
  });
  await createInvite();
  await redeemInvite();

  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  const member = await assertSucceeds(
    getDoc(doc(familyDb, "users", SENIOR_ID, "familyMembers", FAMILY_ID)),
  );
  assert.equal(member.data().inviteCode, CODE);
  assert.equal(member.data().canAccessAppointments, true);
});

test("invite creation rejects a code with an expiry beyond the two-minute window", async () => {
  const seniorDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  await assertFails(setDoc(
    doc(seniorDb, "familyInvites", CODE),
    inviteData({ expiresAt: Timestamp.fromMillis(Date.now() + 3 * 60 * 1000) }),
  ));
});

test("invite rules accept the app's 10-character code and reject legacy 20-character codes", async () => {
  const seniorDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  await assertSucceeds(setDoc(doc(seniorDb, "familyInvites", CODE), inviteData()));
  await assertFails(setDoc(
    doc(seniorDb, "familyInvites", "23456789ABCDEFGHJKLM"),
    inviteData(),
  ));
});

test("users can manage only their own valid notifications", async () => {
  const seniorDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  const notification = doc(seniorDb, "users", SENIOR_ID, "notifications", "notification-1");
  await assertSucceeds(setDoc(notification, {
    id: "notification-1",
    userId: SENIOR_ID,
    title: "Medication reminder",
    message: "Time to take medication.",
    type: "ALERT",
    timestamp: Date.now(),
    isRead: false,
  }));
  await assertSucceeds(getDocs(collection(seniorDb, "users", SENIOR_ID, "notifications")));
  await assertSucceeds(updateDoc(notification, { isRead: true }));

  await assertFails(updateDoc(notification, { title: "Changed by another account" }));
  await assertFails(setDoc(
    doc(seniorDb, "users", SENIOR_ID, "notifications", "spoofed"),
    {
      id: "spoofed",
      userId: FAMILY_ID,
      title: "Spoofed notification",
      message: "Invalid owner.",
      type: "ALERT",
      timestamp: Date.now(),
      isRead: false,
    },
  ));

  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  const familyNotification = doc(
    familyDb,
    "users",
    SENIOR_ID,
    "notifications",
    "notification-1",
  );
  await assertFails(getDoc(familyNotification));
  await assertFails(updateDoc(familyNotification, { isRead: true }));
  await assertFails(deleteDoc(familyNotification));
  await assertSucceeds(deleteDoc(notification));
});

test("users can manage only their own emergency contacts and chat history", async () => {
  const seniorDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  const contact = doc(seniorDb, "users", SENIOR_ID, "emergencyContacts", "contact-1");
  const message = doc(seniorDb, "users", SENIOR_ID, "chatHistory", "message-1");
  await assertSucceeds(setDoc(contact, {
    id: "contact-1",
    userId: SENIOR_ID,
    name: "Emergency Contact",
    phoneNumber: "555-0100",
    relationship: "Family",
    isPrimary: true,
    avatarInitials: "EC",
  }));
  await assertSucceeds(setDoc(message, {
    id: "message-1",
    userId: SENIOR_ID,
    role: "user",
    message: "How should I store this medicine?",
    timestamp: Date.now(),
  }));
  await assertSucceeds(getDoc(contact));
  await assertSucceeds(getDoc(message));

  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  await assertFails(getDoc(doc(familyDb, "users", SENIOR_ID, "emergencyContacts", "contact-1")));
  await assertFails(getDoc(doc(familyDb, "users", SENIOR_ID, "chatHistory", "message-1")));
  await assertFails(setDoc(
    doc(familyDb, "users", SENIOR_ID, "chatHistory", "forged"),
    {
      id: "forged",
      userId: FAMILY_ID,
      role: "user",
      message: "A cross-account write.",
      timestamp: Date.now(),
    },
  ));
  await assertSucceeds(deleteDoc(contact));
  await assertSucceeds(deleteDoc(message));
});

test("senior can create SOS incidents, linked SOS-enabled family can acknowledge, and others cannot", async () => {
  await createInvite();
  await redeemInvite();
  const seniorDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  const incident = doc(seniorDb, "users", SENIOR_ID, "sosIncidents", "incident-1");
  const incidentData = {
    id: "incident-1",
    seniorUserId: SENIOR_ID,
    seniorName: "Test Senior",
    status: "ACTIVE",
    latitude: 14.6,
    longitude: 120.98,
    locationLabel: "Manila",
    createdAt: Date.now(),
    acknowledgedByUid: "",
    acknowledgedByName: "",
    acknowledgedAt: 0,
    resolvedAt: 0,
  };
  await assertSucceeds(setDoc(incident, incidentData));
  await assertSucceeds(updateDoc(incident, {
    latitude: 14.61,
    longitude: 120.99,
    locationLabel: "Updated location",
  }));

  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  const visibleIncidents = await assertSucceeds(
    getDocs(query(
      collection(familyDb, "users", SENIOR_ID, "sosIncidents"),
      where("status", "==", "ACTIVE"),
    )),
  );
  assert.equal(visibleIncidents.size, 1);
  await assertSucceeds(updateDoc(doc(familyDb, "users", SENIOR_ID, "sosIncidents", "incident-1"), {
    acknowledgedByUid: FAMILY_ID,
    acknowledgedByName: "Test Caregiver",
    acknowledgedAt: Date.now(),
  }));
  await assertFails(updateDoc(doc(familyDb, "users", SENIOR_ID, "sosIncidents", "incident-1"), {
    status: "RESOLVED",
    resolvedAt: Date.now(),
  }));

  const otherUserDb = testEnvironment.authenticatedContext("other-user").firestore();
  await assertFails(getDoc(doc(otherUserDb, "users", SENIOR_ID, "sosIncidents", "incident-1")));
  await assertFails(setDoc(
    doc(otherUserDb, "users", SENIOR_ID, "sosIncidents", "forged"),
    { ...incidentData, id: "forged" },
  ));
});

test("family SOS access can be disabled and notification tokens stay private to their owner", async () => {
  await createInvite({ canAccessSOS: false });
  await redeemInvite();
  const seniorDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  const incident = doc(seniorDb, "users", SENIOR_ID, "sosIncidents", "private-incident");
  await assertSucceeds(setDoc(incident, {
    id: "private-incident",
    seniorUserId: SENIOR_ID,
    seniorName: "Test Senior",
    status: "ACTIVE",
    latitude: null,
    longitude: null,
    locationLabel: "Location unavailable",
    createdAt: Date.now(),
    acknowledgedByUid: "",
    acknowledgedByName: "",
    acknowledgedAt: 0,
    resolvedAt: 0,
  }));

  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  await assertFails(getDoc(doc(familyDb, "users", SENIOR_ID, "sosIncidents", "private-incident")));

  const ownedToken = doc(familyDb, "users", FAMILY_ID, "fcmTokens", "device-1");
  await assertSucceeds(setDoc(ownedToken, { token: "fcm-test-token", updatedAt: serverTimestamp() }));
  await assertFails(getDoc(doc(seniorDb, "users", FAMILY_ID, "fcmTokens", "device-1")));
  await assertFails(setDoc(
    doc(seniorDb, "users", FAMILY_ID, "fcmTokens", "forged"),
    { token: "forged-token", updatedAt: serverTimestamp() },
  ));
});

test("caregivers can read and upload only the senior data allowed by sharing permissions", async () => {
  await createInvite();
  await redeemInvite();
  const seniorDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  await assertSucceeds(setDoc(doc(seniorDb, "users", SENIOR_ID, "healthRecords", "senior-record"), {
    id: "senior-record",
    userId: SENIOR_ID,
    uploadedBy: SENIOR_ID,
    title: "Senior upload",
  }));
  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();

  await assertSucceeds(getDocs(collection(familyDb, "users", SENIOR_ID, "healthRecords")));
  await assertFails(getDoc(doc(familyDb, "users", "another-senior", "healthRecords", "private-record")));
  await assertFails(updateDoc(
    doc(familyDb, "users", SENIOR_ID, "healthRecords", "senior-record"),
    { title: "Unauthorized edit" },
  ));
  await assertSucceeds(setDoc(doc(familyDb, "users", SENIOR_ID, "healthRecords", "record-1"), {
    id: "record-1",
    userId: SENIOR_ID,
    uploadedBy: FAMILY_ID,
    title: "Caregiver upload",
  }));
  await assertSucceeds(updateDoc(
    doc(familyDb, "users", SENIOR_ID, "healthRecords", "record-1"),
    { title: "Caregiver metadata edit" },
  ));
  await assertSucceeds(setDoc(doc(familyDb, "users", SENIOR_ID, "appointments", "appointment-1"), {
    id: "appointment-1",
    userId: SENIOR_ID,
    doctorName: "Test Doctor",
  }));
  await assertSucceeds(setDoc(doc(familyDb, "users", SENIOR_ID, "medications", "medication-1"), {
    id: "medication-1",
    userId: SENIOR_ID,
    name: "Test medication",
  }));

  await assertFails(setDoc(doc(familyDb, "users", SENIOR_ID, "healthRecords", "spoofed"), {
    id: "spoofed",
    userId: SENIOR_ID,
    uploadedBy: "another-account",
  }));
  await assertFails(deleteDoc(doc(familyDb, "users", SENIOR_ID, "healthRecords", "record-1")));

  await assertSucceeds(updateDoc(
    doc(seniorDb, "users", SENIOR_ID, "familyMembers", FAMILY_ID),
    { canAccessMessages: false },
  ));
  await assertFails(getDoc(doc(familyDb, "users", SENIOR_ID, "healthRecords", "record-1")));
  await assertFails(setDoc(doc(familyDb, "users", SENIOR_ID, "healthRecords", "record-2"), {
    id: "record-2",
    userId: SENIOR_ID,
    uploadedBy: FAMILY_ID,
  }));
});

test("linked Family can log activity and only the senior can read the activity log", async () => {
  await createInvite();
  await redeemInvite();
  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  for (const [activityId, activityType, iconType, message] of [
    ["activity-1", "DASHBOARD_VIEW", "VIEW", "A Family member opened your shared dashboard."],
    ["activity-2", "RECORD_ADDED", "CONFIRM", "Family member added a health record: Lab results."],
    ["activity-3", "APPOINTMENT_ADDED", "CONFIRM", "Family member added an appointment: Dr. Test."],
    ["activity-4", "MEDICATION_ADDED", "CONFIRM", "Family member added a medication: Medicine."],
    ["activity-5", "MEDICATION_UPDATED", "CONFIRM", "Family member updated a medication: Medicine."],
  ]) {
    await assertSucceeds(setDoc(
      doc(familyDb, "users", SENIOR_ID, "familyActivity", activityId),
      {
        id: activityId,
        seniorUserId: SENIOR_ID,
        actorUid: FAMILY_ID,
        activityType,
        message,
        iconType,
        timestamp: serverTimestamp(),
      },
    ));
  }
  await assertFails(getDocs(collection(familyDb, "users", SENIOR_ID, "familyActivity")));

  const seniorDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  const activityLogs = await assertSucceeds(
    getDocs(collection(seniorDb, "users", SENIOR_ID, "familyActivity")),
  );
  assert.equal(activityLogs.size, 5);
  assert.ok(activityLogs.docs.every((entry) => entry.data().actorUid === FAMILY_ID));

  await assertFails(setDoc(
    doc(familyDb, "users", SENIOR_ID, "familyActivity", "spoofed"),
    {
      id: "spoofed",
      seniorUserId: SENIOR_ID,
      actorUid: "another-account",
      activityType: "DASHBOARD_VIEW",
      message: "A Family member opened your shared dashboard.",
      iconType: "VIEW",
      timestamp: serverTimestamp(),
    },
  ));
});

test("only a senior can manage their own prescription records", async () => {
  const seniorDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  const prescription = doc(seniorDb, "users", SENIOR_ID, "prescriptions", "rx-1");
  await assertSucceeds(setDoc(prescription, {
    id: "rx-1",
    userId: SENIOR_ID,
    doctorName: "Dr. Ramon Cruz",
    status: "Active",
  }));
  await assertSucceeds(deleteDoc(prescription));

  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  await assertFails(getDoc(doc(familyDb, "users", SENIOR_ID, "prescriptions", "rx-1")));
  await assertFails(deleteDoc(doc(familyDb, "users", SENIOR_ID, "prescriptions", "rx-1")));
});

test("senior records per-dose medication status and shared caregiver can read it", async () => {
  await createInvite();
  await redeemInvite();
  const seniorDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  const doseLog = doc(
    seniorDb,
    "users",
    SENIOR_ID,
    "medicationDoseLogs",
    "medication-1_2026-10-07_0800AM",
  );
  await assertSucceeds(setDoc(doseLog, {
    id: "medication-1_2026-10-07_0800AM",
    userId: SENIOR_ID,
    medicationId: "medication-1",
    doseDate: "2026-10-07",
    scheduledTime: "08:00 AM",
    takenAt: serverTimestamp(),
    takenByUid: SENIOR_ID,
  }));

  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  const familyDoseLog = await assertSucceeds(getDoc(doc(
    familyDb,
    "users",
    SENIOR_ID,
    "medicationDoseLogs",
    "medication-1_2026-10-07_0800AM",
  )));
  assert.equal(familyDoseLog.data().scheduledTime, "08:00 AM");
  await assertFails(setDoc(
    doc(familyDb, "users", SENIOR_ID, "medicationDoseLogs", "spoofed"),
    {
      id: "spoofed",
      userId: SENIOR_ID,
      medicationId: "medication-1",
      doseDate: "2026-10-07",
      scheduledTime: "08:00 AM",
      takenAt: serverTimestamp(),
      takenByUid: FAMILY_ID,
    },
  ));
});

test("caregiver cannot read dose logs when prescription sharing is disabled", async () => {
  await createInvite({ canAccessPrescriptions: false });
  await redeemInvite();

  const seniorDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  await assertSucceeds(setDoc(
    doc(seniorDb, "users", SENIOR_ID, "medicationDoseLogs", "dose-1"),
    {
      id: "dose-1",
      userId: SENIOR_ID,
      medicationId: "medication-1",
      doseDate: "2026-10-07",
      scheduledTime: "08:00 AM",
      takenAt: serverTimestamp(),
      takenByUid: SENIOR_ID,
    },
  ));

  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  await assertFails(getDoc(
    doc(familyDb, "users", SENIOR_ID, "medicationDoseLogs", "dose-1"),
  ));
});

test("a senior can revoke caregiver access and the caregiver cannot read afterward", async () => {
  await createInvite();
  await redeemInvite();
  const seniorDb = testEnvironment.authenticatedContext(SENIOR_ID).firestore();
  const batch = writeBatch(seniorDb);
  batch.delete(doc(seniorDb, "users", SENIOR_ID, "familyMembers", FAMILY_ID));
  batch.delete(doc(seniorDb, "users", SENIOR_ID, "familySummaries", FAMILY_ID));
  batch.update(doc(seniorDb, "users", FAMILY_ID), {
    linkedSeniorId: "",
    linkedSeniorName: "",
    linkedSeniorPhotoUrl: "",
  });
  await assertSucceeds(batch.commit());

  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  await assertFails(getDoc(doc(familyDb, "users", SENIOR_ID, "appointments", "appointment-1")));
});

test("invite documents cannot be listed and expired invites cannot be redeemed", async () => {
  await testEnvironment.withSecurityRulesDisabled(async (context) => {
    await setDoc(
      doc(context.firestore(), "familyInvites", CODE),
      inviteData({ expiresAt: Timestamp.fromMillis(Date.now() - 1_000) }),
    );
  });

  const familyDb = testEnvironment.authenticatedContext(FAMILY_ID).firestore();
  await assertFails(getDocs(collection(familyDb, "familyInvites")));
  await assertFails(redeemInvite());
});
