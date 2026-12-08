const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_1";
const BOB_UID = "bob_buyer_2";
const CAROL_UID = "carol_outsider_3";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function validUserProfile(uid, displayName = "Alice Vance", storeName = "Vance Digital") {
  const ts = pastDate(5000);
  return {
    userId: uid,
    displayName,
    storeName,
    bio: "Synthwave producer & AI prompt architect.",
    membershipTier: "FREE",
    stripeSubscriptionStatus: "NONE",
    totalSalesCount: 0,
    totalSwapsCount: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validListing(sellerId, overrides = {}) {
  const ts = pastDate(5000);
  return {
    sellerId,
    sellerName: "Alice Vance",
    sellerStoreName: "Vance Digital",
    title: "Neon Horizon Synth Pack",
    description: "Original 124 BPM synthwave track generated with AI prompt and mastered with 30s preview.",
    category: "MUSIC",
    tradeMode: "HYBRID",
    visibility: "PUBLIC",
    priceCents: 1999,
    minBidCents: 1500,
    currentBidCents: 0,
    bidCount: 0,
    auctionEndsAtMillis: Date.now() + 86400000,
    swapPreferences: "Open to 2D indie games, video templates, or PDF guides.",
    aiGenerated: true,
    aiPromptUsed: "Create a dreamy retro synthwave track at 124 BPM in D minor",
    watermarked: true,
    previewDurationSec: 30,
    previewSummary: "30s synth preview ready",
    fullContent: "SYNTH_SCORE_FULL_CONTENT",
    mediaFileName: "neon_horizon.wav",
    mediaMimeType: "audio/wav",
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("listings").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("swap_offers").where("participantUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("listings").doc("list_1").set(validListing(ALICE_UID)));
});

test("User profiles enforce owner isolation, schema validation, and anti-escalation on create", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID)));

  // Reject creating profile as PRO directly
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserProfile(BOB_UID, "Bob"),
      membershipTier: "PRO",
    })
  );

  // Reject ghost field ("Shadow Update Test")
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      storeName: "Updated Store",
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Valid profile update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      storeName: "Vance Sound Lab",
      bio: "Pro AI music & game assets",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & update denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ storeName: "Hijacked", updatedAt: pastDate(1000) }));
});

test("User vault enforces strict owner subcollection isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(3000);

  const vaultItem = {
    userId: ALICE_UID,
    listingId: "list_1",
    title: "Neon Horizon Synth Pack",
    category: "MUSIC",
    acquiredVia: "CREATED",
    pricePaidCents: 0,
    fullContent: "FULL_UNWATERMARKED_DELIVERABLE",
    mediaFileName: "neon_horizon.wav",
    mediaMimeType: "audio/wav",
    createdAt: ts,
    updatedAt: ts,
  };

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("vault").doc("vault_1").set(vaultItem));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("vault").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vault").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vault").doc("vault_1").get());
});

test("Listings enforce query alignment, auction bidding, buy now, and terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Reject extra @DocumentId `id` field
  await assertFails(
    aliceDb.collection("listings").doc("list_bad").set({
      id: "list_bad",
      ...validListing(ALICE_UID),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("listings").doc("list_future").set(
      validListing(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Valid listing creation
  await assertSucceeds(aliceDb.collection("listings").doc("list_1").set(validListing(ALICE_UID)));

  // Filtered Kotlin queries succeed; unfiltered list query fails
  await assertSucceeds(bobDb.collection("listings").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(aliceDb.collection("listings").where("sellerId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("listings").get());

  // Bob places valid higher bid + bid log
  await assertSucceeds(
    bobDb.collection("listings").doc("list_1").update({
      currentBidCents: 2200,
      highestBidderId: BOB_UID,
      highestBidderName: "Bob Buyer",
      bidCount: 1,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("listings").doc("list_1").collection("bids").doc("bid_1").set({
      listingId: "list_1",
      listingSellerId: ALICE_UID,
      bidderId: BOB_UID,
      bidderName: "Bob Buyer",
      amountCents: 2200,
      publicBid: true,
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("listings").doc("list_1").collection("bids").where("publicBid", "==", true).get()
  );

  // Seller cannot bid on own listing; lower bid rejected
  await assertFails(
    aliceDb.collection("listings").doc("list_1").update({
      currentBidCents: 2500,
      highestBidderId: ALICE_UID,
      highestBidderName: "Alice",
      bidCount: 2,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("listings").doc("list_1").update({
      currentBidCents: 2100,
      highestBidderId: BOB_UID,
      highestBidderName: "Bob Buyer",
      bidCount: 2,
      updatedAt: pastDate(500),
    })
  );

  // Bob purchases via Buy Now -> terminal state SOLD
  await assertSucceeds(
    bobDb.collection("listings").doc("list_1").update({
      buyerId: BOB_UID,
      visibility: "SOLD",
      updatedAt: pastDate(500),
    })
  );

  // Terminal state lock: no updates allowed once SOLD
  await assertFails(
    aliceDb.collection("listings").doc("list_1").update({
      title: "Tampered After Sold",
      updatedAt: pastDate(100),
    })
  );
});

test("P2P Swap Offers enforce participant scoping, relational existence, and atomic batch swap", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();

  await assertSucceeds(aliceDb.collection("listings").doc("alice_item").set(validListing(ALICE_UID, { priceCents: 2500 })));
  await assertSucceeds(bobDb.collection("listings").doc("bob_item").set(validListing(BOB_UID, { sellerName: "Bob", title: "Pixel Quest 2D Game", category: "GAME_2D", priceCents: 1800 })));

  const ts = pastDate(3000);
  const swapPayload = {
    proposerId: BOB_UID,
    proposerName: "Bob Buyer",
    recipientId: ALICE_UID,
    recipientName: "Alice Vance",
    participantUids: [BOB_UID, ALICE_UID],
    targetListingId: "alice_item",
    targetListingTitle: "Neon Horizon Synth Pack",
    targetValueCents: 2500,
    offeredListingId: "bob_item",
    offeredListingTitle: "Pixel Quest 2D Game",
    offeredValueCents: 1800,
    valueComparison: "LESSER",
    cashDifferenceCents: 700,
    message: "Offering my 2D game + $7.00 difference!",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  };

  await assertSucceeds(bobDb.collection("swap_offers").doc("swap_1").set(swapPayload));

  // Participants can query; outsider Carol cannot
  await assertSucceeds(aliceDb.collection("swap_offers").where("participantUids", "array-contains", ALICE_UID).get());
  await assertFails(carolDb.collection("swap_offers").doc("swap_1").get());
  await assertFails(carolDb.collection("swap_offers").get());

  // Fake swap completion without accepting swap offer is denied
  await assertFails(
    carolDb.collection("listings").doc("alice_item").update({
      buyerId: CAROL_UID,
      visibility: "SWAPPED",
      swapOfferId: "swap_1",
      updatedAt: pastDate(500),
    })
  );

  // Atomic batch swap acceptance by Alice (recipient)
  const batch = aliceDb.batch();
  const nowTs = pastDate(500);
  batch.update(aliceDb.collection("swap_offers").doc("swap_1"), {
    status: "ACCEPTED",
    updatedAt: nowTs,
  });
  batch.update(aliceDb.collection("listings").doc("alice_item"), {
    buyerId: BOB_UID,
    visibility: "SWAPPED",
    swapOfferId: "swap_1",
    updatedAt: nowTs,
  });
  batch.update(aliceDb.collection("listings").doc("bob_item"), {
    buyerId: ALICE_UID,
    visibility: "SWAPPED",
    swapOfferId: "swap_1",
    updatedAt: nowTs,
  });
  await assertSucceeds(batch.commit());

  // Terminal state lock on swap_offer: cannot modify after ACCEPTED
  await assertFails(
    bobDb.collection("swap_offers").doc("swap_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(100),
    })
  );
});
