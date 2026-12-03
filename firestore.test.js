const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

test("Unauthenticated user cannot read or write user profiles or watchHistory", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("watchHistory").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("watchHistory").doc("movie_550").set({
      userId: ALICE_UID,
      tmdbId: 550,
      type: "movie",
      title: "Clube da Luta",
      progress: 120,
      duration: 8340,
      percentage: 1.4,
      lastWatched: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Authenticated user can create and read own UserProfile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);
  const now = new Date();

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      displayName: "Alice Silva",
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(profileRef.get());
});

test("Authenticated user cannot list all users or read/write another user's profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Silva",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(),
    })
  );
});

test("Authenticated user can create, update, list, and delete own watchHistory", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const itemRef = aliceDb.collection("users").doc(ALICE_UID).collection("watchHistory").doc("movie_550");
  const now = new Date();

  await assertSucceeds(
    itemRef.set({
      userId: ALICE_UID,
      tmdbId: 550,
      type: "movie",
      title: "Clube da Luta",
      posterPath: "/pB8BM7pdSp6B6Ih7QZ4DrQ3PmJK.jpg",
      progress: 320,
      duration: 8340,
      percentage: 3.8,
      lastWatched: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    itemRef.update({
      progress: 640,
      percentage: 7.6,
      lastWatched: Date.now() + 1000,
      updatedAt: new Date(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchHistory").get()
  );

  await assertSucceeds(itemRef.delete());
});

test("Cross-user watchHistory access and shadow/ghost fields are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceItemRef = aliceDb.collection("users").doc(ALICE_UID).collection("watchHistory").doc("tv_1399_s1_e1");
  const now = new Date();

  await assertSucceeds(
    aliceItemRef.set({
      userId: ALICE_UID,
      tmdbId: 1399,
      type: "tv",
      title: "Game of Thrones",
      seasonNumber: 1,
      episodeNumber: 1,
      episodeTitle: "O Inverno Está Chegando",
      progress: 100,
      duration: 3600,
      percentage: 2.7,
      lastWatched: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("watchHistory").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("watchHistory").doc("tv_1399_s1_e1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("watchHistory").doc("tv_1399_s1_e1").delete());

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchHistory").doc("movie_999").set({
      userId: ALICE_UID,
      tmdbId: 999,
      type: "movie",
      title: "Shadow Test",
      progress: 10,
      duration: 100,
      percentage: 10,
      lastWatched: Date.now(),
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});
