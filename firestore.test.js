const { describe, it, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-waifueng-5718c9e2-0468-4717-9f1c-3df762af7e87";

const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

const validWeights = {
  personality: 0.25,
  appearanceStyle: 0.2,
  archetype: 0.2,
  behavior: 0.15,
  universeAtmosphere: 0.1,
  narrativeRole: 0.1,
};

function makePrefs(userId, overrides = {}) {
  const now = new Date();
  return {
    userId,
    themeMode: "DARK",
    density: "COMFORTABLE",
    animationsEnabled: true,
    serverUrl: "http://10.0.2.2:8000",
    weights: { ...validWeights },
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makeFavorite(userId, overrides = {}) {
  const now = new Date();
  return {
    userId,
    slug: "violet-evergarden",
    name: "Violet Evergarden",
    universe: "Violet Evergarden",
    archetype: "kuudere",
    description: "Auto Memory Doll learning human emotions.",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makeRating(userId, score = 9, overrides = {}) {
  const now = new Date();
  return {
    userId,
    score,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makeFeedback(userId, value = "like", overrides = {}) {
  const now = new Date();
  return {
    userId,
    value,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makeHistory(userId, overrides = {}) {
  return {
    userId,
    modelVersion: "0.4.0",
    thresholdApplied: 52.5,
    resultCount: 20,
    createdAt: new Date(),
    ...overrides,
  };
}

let testEnv;

describe("Waifu Engine Firestore Security Rules", () => {
  before(async () => {
    const [host, portStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        databaseId: DATABASE_ID,
        rules: fs.readFileSync("firestore.rules", "utf8"),
        host,
        port: Number(portStr),
      },
    });
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  after(async () => {
    if (testEnv) {
      await testEnv.cleanup();
    }
  });

  it("denies all unauthenticated reads and writes", async () => {
    const unauthDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
    await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
    await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(makePrefs(ALICE_UID)));
    await assertFails(
      unauthDb.collection("users").doc(ALICE_UID).collection("favorites").doc("char_1").get()
    );
    await assertFails(
      unauthDb.collection("users").doc(ALICE_UID).collection("favorites").get()
    );
  });

  it("denies listing root /users collection", async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
    await assertFails(aliceDb.collection("users").get());
  });

  it("denies cross-user access between Alice and Bob", async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
    const bobDb = testEnv.authenticatedContext(BOB_UID).firestore(DATABASE_ID);

    await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(makePrefs(ALICE_UID)));
    await assertSucceeds(
      aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("char_1").set(makeFavorite(ALICE_UID))
    );
    await assertSucceeds(
      aliceDb.collection("users").doc(ALICE_UID).collection("ratings").doc("char_1").set(makeRating(ALICE_UID, 8))
    );
    await assertSucceeds(
      aliceDb.collection("users").doc(ALICE_UID).collection("feedback").doc("char_1").set(makeFeedback(ALICE_UID, "like"))
    );
    await assertSucceeds(
      aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("sess_1").set(makeHistory(ALICE_UID))
    );

    await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
    await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ themeMode: "LIGHT" }));
    await assertFails(bobDb.collection("users").doc(ALICE_UID).delete());
    await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favorites").get());
    await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ratings").doc("char_1").get());
    await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("feedback").doc("char_1").set(makeFeedback(ALICE_UID, "dislike")));
    await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("history").doc("sess_1").get());
  });

  it("validates UserPreferences schema, immutability, future timestamps, and extra fields", async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
    const ref = aliceDb.collection("users").doc(ALICE_UID);

    // Valid create
    const createdAt = new Date(Date.now() - 5000);
    await assertSucceeds(ref.set(makePrefs(ALICE_UID, { createdAt, updatedAt: createdAt })));

    // Valid partial update preserving userId & createdAt
    await assertSucceeds(
      ref.update({
        themeMode: "CYBERPUNK",
        density: "COMPACT",
        animationsEnabled: false,
        updatedAt: new Date(),
      })
    );

    // Reject immutable createdAt modification
    await assertFails(ref.update({ createdAt: new Date(), updatedAt: new Date() }));

    // Reject immutable userId modification
    await assertFails(ref.update({ userId: BOB_UID, updatedAt: new Date() }));

    // Reject ghost/extra field (e.g. raw JWT or @DocumentId "id")
    await assertFails(ref.update({ jwtToken: "secret", updatedAt: new Date() }));
    await assertFails(ref.update({ id: ALICE_UID, updatedAt: new Date() }));

    // Reject invalid theme enum
    await assertFails(ref.update({ themeMode: "RAINBOW", updatedAt: new Date() }));

    // Reject out-of-range weight
    await assertFails(
      ref.update({
        weights: { ...validWeights, personality: 1.5 },
        updatedAt: new Date(),
      })
    );

    // Reject future timestamp
    await assertFails(ref.update({ updatedAt: new Date(Date.now() + 3600 * 1000) }));
  });

  it("validates favorites, optional fields, list query, and invalid IDs", async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
    const favCol = aliceDb.collection("users").doc(ALICE_UID).collection("favorites");

    // Valid create with minimal required fields (optional omitted)
    const now = new Date();
    await assertSucceeds(
      favCol.doc("char_minimal").set({
        userId: ALICE_UID,
        slug: "char-minimal",
        name: "Minimal Character",
        createdAt: now,
        updatedAt: now,
      })
    );

    // Valid list query
    await assertSucceeds(favCol.get());

    // Reject oversized ID (>128 chars)
    await assertFails(favCol.doc("a".repeat(129)).set(makeFavorite(ALICE_UID)));

    // Reject wrong userId payload
    await assertFails(favCol.doc("char_spoof").set(makeFavorite(BOB_UID)));

    // Reject extra field
    await assertFails(favCol.doc("char_extra").set(makeFavorite(ALICE_UID, { extra: true })));

    // Valid delete
    await assertSucceeds(favCol.doc("char_minimal").delete());
  });

  it("validates ratings bounds (1..10) and feedback enums", async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
    const ratingsCol = aliceDb.collection("users").doc(ALICE_UID).collection("ratings");
    const feedbackCol = aliceDb.collection("users").doc(ALICE_UID).collection("feedback");

    await assertFails(ratingsCol.doc("c1").set(makeRating(ALICE_UID, 0)));
    await assertFails(ratingsCol.doc("c1").set(makeRating(ALICE_UID, 11)));
    await assertFails(ratingsCol.doc("c1").set(makeRating(ALICE_UID, 7.5)));
    await assertSucceeds(ratingsCol.doc("c1").set(makeRating(ALICE_UID, 10)));
    await assertSucceeds(ratingsCol.doc("c1").update({ score: 6, updatedAt: new Date() }));

    await assertFails(feedbackCol.doc("c1").set(makeFeedback(ALICE_UID, "love")));
    await assertSucceeds(feedbackCol.doc("c1").set(makeFeedback(ALICE_UID, "not_interested")));
    await assertSucceeds(feedbackCol.doc("c1").update({ value: "neutral", updatedAt: new Date() }));
  });

  it("enforces append-only recommendation history", async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore(DATABASE_ID);
    const histRef = aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("sess_100");

    await assertSucceeds(histRef.set(makeHistory(ALICE_UID)));
    await assertFails(histRef.update({ resultCount: 99 }));
    await assertFails(
      aliceDb
        .collection("users")
        .doc(ALICE_UID)
        .collection("history")
        .doc("sess_bad")
        .set(makeHistory(ALICE_UID, { thresholdApplied: 150 }))
    );
    await assertSucceeds(histRef.delete());
  });
});
