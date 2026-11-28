const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_kai_123";
const BOB_UID = "bob_kai_456";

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

test("Unauthenticated user cannot read or write any Kai Browser collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("history").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("passwords").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("extensions").get());
});

test("Owner can create and partially update UserProfile; invalid fields and ghost keys are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Kai Explorer",
      email: "alice@example.com",
      accentTheme: "CRIMSON",
      appFont: "VAZIRMATN",
      searchEngine: "GOOGLE",
      layoutDir: "AUTO",
      adBlockEnabled: true,
      httpsOnlyEnabled: true,
      dnsLeakProtection: true,
      webRtcBlockEnabled: true,
      sleepTabsAfterMinutes: 5,
      injectFontToWeb: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accentTheme: "CYAN",
      appFont: "SPACE_GROTESK",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost key / privilege escalation / immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accentTheme: "ROSE",
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Owner can manage bookmarks, history, passwords, and extensions; @DocumentId 'id' key rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Bookmarks create & update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").set({
      userId: ALICE_UID,
      title: "DuckDuckGo",
      url: "https://duckduckgo.com",
      category: "Speed Dial",
      pinnedToSidebar: true,
      accentHex: "#FF3D68",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").update({
      pinnedToSidebar: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_bad").set({
      id: "bm_bad",
      userId: ALICE_UID,
      title: "Invalid",
      url: "https://example.com",
      category: "Speed Dial",
      pinnedToSidebar: false,
      accentHex: "#FF3D68",
      createdAt: now,
      updatedAt: now,
    })
  );

  // History create & list
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("hist_1").set({
      userId: ALICE_UID,
      title: "Rust Web Engine",
      url: "https://www.google.com/search?q=rust",
      searchQuery: "rust",
      engineName: "Google",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").get()
  );

  // Passwords vault create & update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("passwords").doc("pw_1").set({
      userId: ALICE_UID,
      siteName: "GitHub",
      siteUrl: "https://github.com",
      username: "alice",
      secretValue: "ENCv1:abc123==",
      notes: "2FA active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Extensions create & toggle
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("extensions").doc("ext_1").set({
      userId: ALICE_UID,
      name: "Midnight Reader",
      description: "Soft OLED dark stylesheet",
      scriptBody: "document.documentElement.style.filter='invert(0.9)';",
      enabled: true,
      matchHost: "*",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("extensions").doc("ext_1").update({
      enabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot read or mutate Alice's profile, bookmarks, history, passwords, or extensions", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const now = new Date(Date.now() - 5000);
    await db.collection("users").doc(ALICE_UID).collection("passwords").doc("pw_alice").set({
      userId: ALICE_UID,
      siteName: "Proton",
      siteUrl: "https://proton.me",
      username: "alice",
      secretValue: "ENCv1:secret",
      notes: "",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(ALICE_UID).collection("history").doc("h_alice").set({
      userId: ALICE_UID,
      title: "Private Search",
      url: "https://duckduckgo.com/?q=kai",
      searchQuery: "kai",
      engineName: "DuckDuckGo",
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("passwords").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("passwords").doc("pw_alice").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("history").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_hack").set({
    userId: BOB_UID,
    title: "Hack",
    url: "https://evil.test",
    category: "Speed Dial",
    pinnedToSidebar: true,
    accentHex: "#FF0000",
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));
});
