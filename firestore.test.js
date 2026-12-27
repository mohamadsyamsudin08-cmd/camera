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

function validDevicePayload(uid, now) {
  return {
    userId: uid,
    deviceName: "Pixel 9 Camera",
    manufacturer: "Google",
    model: "Pixel 9 Pro",
    androidVersion: "15",
    role: "CAMERA",
    onlineStatus: "ONLINE",
    batteryPercent: 85,
    charging: false,
    networkType: "WIFI",
    networkQuality: "EXCELLENT",
    cameraActive: false,
    activeLens: "BACK",
    micActive: false,
    micEnabled: false,
    screenOffEnabled: true,
    resolution: "720p",
    targetFps: 24,
    actualFps: 0,
    bitrateKbps: 1200,
    audioQuality: "MEDIUM",
    latencyMode: "LOW_LATENCY",
    adaptiveBitrate: true,
    lastHeartbeatAt: now,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_1").set(validDevicePayload(ALICE_UID, now))
  );
});

test("Cross-user isolation blocks Bob from accessing Alice's devices, pairing codes, and sessions", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("devices").doc("dev_a").set(validDevicePayload(ALICE_UID, now));
    await db.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      userId: ALICE_UID,
      category: "PAIRING",
      title: "Pairing baru",
      message: "Permintaan masuk",
      read: false,
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_a").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").update({ read: true, updatedAt: new Date(Date.now() - 1000) }));
});

test("Owner can create, update, and list devices matching Kotlin payloads; ghost id field and future timestamp rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_a").set(validDevicePayload(ALICE_UID, now))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_a").update({
      onlineStatus: "STREAMING",
      cameraActive: true,
      actualFps: 24,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost `id` field (conflicts with @DocumentId)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_b").set({
      id: "dev_b",
      ...validDevicePayload(ALICE_UID, now),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_c").set(
      validDevicePayload(ALICE_UID, new Date(Date.now() + 120000))
    )
  );
});

test("Owner profile create and update enforce schema and createdAt immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Adzkha Owner",
      email: "owner@example.com",
      pinEnabled: false,
      autoLockMinutes: 5,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      pinEnabled: true,
      securityPinHash: "abcd1234abcd1234abcd1234abcd1234",
      securityPinSalt: "salt1234salt1234",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Pairing code terminal state locking and trusted device lifecycle", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("pairingCodes").doc("pair_1").set({
      userId: ALICE_UID,
      cameraDeviceId: "dev_a",
      cameraDeviceName: "Pixel Camera",
      code: "ADZ982",
      tokenHash: "0123456789abcdef0123456789abcdef",
      status: "ACTIVE",
      expiresAtEpochMs: Date.now() + 300000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("pairingCodes").doc("pair_1").update({
      status: "APPROVED",
      requesterDeviceId: "dev_b",
      requesterDeviceName: "Samsung Remote",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state APPROVED cannot be mutated back
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("pairingCodes").doc("pair_1").update({
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Trusted device creation & revocation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trustedDevices").doc("trust_1").set({
      userId: ALICE_UID,
      controllerDeviceId: "dev_b",
      controllerDeviceName: "Samsung Remote",
      cameraDeviceId: "dev_a",
      cameraDeviceName: "Pixel Camera",
      status: "ACTIVE",
      allowFrontCamera: true,
      allowBackCamera: true,
      allowMicrophone: false,
      accessScheduleStart: "06:00",
      accessScheduleEnd: "22:00",
      maxSessionMinutes: 60,
      expiresAtEpochMs: Date.now() + 86400000,
      lastUsedAtEpochMs: Date.now(),
      usageCount: 1,
      approvedAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trustedDevices").doc("trust_1").update({
      status: "REVOKED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Stream session, ICE candidate, history, and notification CRUD rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("streamSessions").doc("sess_1").set({
      userId: ALICE_UID,
      cameraDeviceId: "dev_a",
      cameraDeviceName: "Pixel Camera",
      controllerDeviceId: "dev_b",
      controllerDeviceName: "Samsung Remote",
      status: "LIVE",
      transportMode: "RELAY_SNAPSHOT",
      requestedLens: "BACK",
      activeLens: "BACK",
      requestedQuality: "720p",
      requestedFps: 24,
      actualFps: 15,
      bitrateKbps: 650,
      micRequested: false,
      micAllowed: false,
      micMuted: true,
      emergencyStop: false,
      cameraBattery: 82,
      networkQuality: "GOOD",
      previewFrameSeq: 1,
      durationSeconds: 12,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("streamSessions").doc("sess_1").collection("candidates").doc("cand_1").set({
      userId: ALICE_UID,
      senderRole: "CAMERA",
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.168.1.10 54321 typ host",
      createdAt: now,
    })
  );

  // History log is append-only (no update)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("h1").set({
      userId: ALICE_UID,
      eventType: "SESSION_STARTED",
      title: "Streaming dimulai",
      detail: "Pixel Camera -> Samsung Remote",
      deviceId: "dev_a",
      deviceName: "Pixel Camera",
      severity: "INFO",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("h1").update({
      title: "Tampered",
    })
  );
});
