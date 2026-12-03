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

function validProjectPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    appName: "WikiApp",
    packageName: "com.web2apk.wikiapp",
    websiteUrl: "https://wikipedia.org",
    description: "Free encyclopedia web wrapper",
    versionName: "1.0.0",
    versionCode: 1,
    primaryColorHex: "#00D2B8",
    chromeMode: "TOP_BAR",
    orientationMode: "AUTO",
    userAgentMode: "MOBILE",
    customUserAgent: "",
    jsEnabled: true,
    domStorageEnabled: true,
    pullToRefreshEnabled: true,
    showProgressBar: true,
    zoomControlsEnabled: false,
    openExternalInBrowser: true,
    customCss: "",
    customJs: "",
    offlineHtml: "<html><body>Offline</body></html>",
    permissions: ["INTERNET"],
    createdAt: past,
    updatedAt: past,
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

test("Unauthenticated user: cannot read, list, or write projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );
});

test("Authenticated owner: valid create, optional faviconUrl, list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectsRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects");

  // Create without optional faviconUrl
  await assertSucceeds(projectsRef.doc("proj_1").set(validProjectPayload(ALICE_UID)));

  // Create with optional faviconUrl
  await assertSucceeds(
    projectsRef.doc("proj_2").set(
      validProjectPayload(ALICE_UID, {
        appName: "DocsApp",
        faviconUrl: "https://example.com/favicon.ico",
      })
    )
  );

  // List user's own subcollection
  await assertSucceeds(projectsRef.get());

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    projectsRef.doc("proj_1").update({
      appName: "WikiReader",
      versionCode: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete own project
  await assertSucceeds(projectsRef.doc("proj_2").delete());
});

test("Authenticated user: cannot access or modify another user's projects", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("projects")
      .doc("bob_proj")
      .set(validProjectPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobProjects = aliceDb.collection("users").doc(BOB_UID).collection("projects");

  await assertFails(bobProjects.get());
  await assertFails(bobProjects.doc("bob_proj").get());
  await assertFails(bobProjects.doc("bob_proj").update({ appName: "Hijacked" }));
  await assertFails(bobProjects.doc("bob_proj").delete());
  await assertFails(bobProjects.doc("alice_in_bob").set(validProjectPayload(ALICE_UID)));
});

test("Security invariants: reject @DocumentId field, ghost keys, immutable mutations, and invalid schemas", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectsRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects");

  await assertSucceeds(projectsRef.doc("proj_1").set(validProjectPayload(ALICE_UID)));

  // Reject @DocumentId "id" stored inside document body
  await assertFails(
    projectsRef.doc("proj_bad_id").set(validProjectPayload(ALICE_UID, { id: "proj_bad_id" }))
  );

  // Reject shadow/ghost field
  await assertFails(
    projectsRef.doc("proj_ghost").set(validProjectPayload(ALICE_UID, { isVerified: true }))
  );

  // Reject immutable createdAt or userId change on update
  await assertFails(
    projectsRef.doc("proj_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    projectsRef.doc("proj_1").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject oversized appName (>30 chars)
  await assertFails(
    projectsRef
      .doc("proj_long")
      .set(validProjectPayload(ALICE_UID, { appName: "A".repeat(31) }))
  );

  // Reject invalid packageName
  await assertFails(
    projectsRef
      .doc("proj_pkg")
      .set(validProjectPayload(ALICE_UID, { packageName: "InvalidPackage" }))
  );

  // Reject tampered future timestamp
  await assertFails(
    projectsRef
      .doc("proj_future")
      .set(validProjectPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Reject empty permissions list
  await assertFails(
    projectsRef.doc("proj_perm").set(validProjectPayload(ALICE_UID, { permissions: [] }))
  );
});
