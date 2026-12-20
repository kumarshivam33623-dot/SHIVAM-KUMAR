const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_shivam";
const ADMIN_EMAIL = "kumarshivam33623@gmail.com";
const ALICE_UID = "alice_customer_1";
const BOB_UID = "bob_customer_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 1000) {
  return new Date(Date.now() - ms);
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

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_user", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function sampleProduct(ts = nowMinus()) {
  return {
    name: "Aashirvaad Shudh Chakki Atta",
    description: "100% whole wheat chakki fresh atta",
    categoryId: "cat_staples",
    categoryName: "Atta, Rice & Dal",
    unit: "5 kg",
    price: 245,
    mrp: 275,
    stock: 40,
    emojiTag: "wheat",
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleOrder(userId, ts = nowMinus()) {
  return {
    userId,
    customerName: "Alice Sharma",
    customerEmail: "alice@example.com",
    items: [
      {
        productId: "prod_atta",
        name: "Aashirvaad Atta",
        unit: "5 kg",
        price: 245,
        quantity: 5,
      },
    ],
    subtotal: 1225,
    bulkDiscount: 61.25,
    loyaltyDiscount: 0,
    rewardBoxDiscount: 0,
    deliveryFee: 0,
    walletUsed: 0,
    totalAmount: 1163.75,
    distanceKm: 0.8,
    deliveryAddress: "14 MG Road, Near Main Chowk",
    destLat: 28.615,
    destLng: 77.211,
    riderLat: 28.6139,
    riderLng: 77.209,
    paymentMethod: "COD",
    paymentRef: "COD-DOORSTEP",
    status: "PLACED",
    deliveryBoyId: "",
    deliveryBoyName: "",
    deliveryBoyPhone: "",
    refundDestination: "",
    returnReason: "",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("products").where("active", "==", true).get());
  await assertFails(unauth.collection("categories").where("active", "==", true).get());
  await assertFails(unauth.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("deliveryBoys").get());
});

test("Email spoofing with unverified admin email is rejected", async () => {
  const spoofDb = spoofedAdminContext().firestore();
  await assertFails(spoofDb.collection("products").doc("prod_1").set(sampleProduct()));
  await assertFails(spoofDb.collection("deliveryBoys").get());
});

test("Bootstrapped admin phone +919045779716 is authorized and random phone numbers are denied", async () => {
  const adminPhoneDb = testEnv.authenticatedContext("admin_phone_uid", {
    phone_number: "+919045779716",
  }).firestore();
  const nonAdminPhoneDb = testEnv.authenticatedContext("random_phone_uid", {
    phone_number: "+919999999999",
  }).firestore();
  const ts = nowMinus();

  await assertSucceeds(adminPhoneDb.collection("products").doc("prod_phone").set(sampleProduct(ts)));
  await assertSucceeds(adminPhoneDb.collection("deliveryBoys").get());
  await assertFails(nonAdminPhoneDb.collection("products").doc("prod_bad").set(sampleProduct(ts)));
  await assertFails(nonAdminPhoneDb.collection("deliveryBoys").get());
});

test("Admin can manage categories, products, and delivery boys; customers cannot tamper", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowMinus();

  // Admin creates category
  await assertSucceeds(
    adminDb.collection("categories").doc("cat_staples").set({
      name: "Atta, Rice & Dal",
      iconName: "grain",
      sortOrder: 1,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin creates product
  await assertSucceeds(adminDb.collection("products").doc("prod_atta").set(sampleProduct(ts)));

  // Customer can list active products (matching Kotlin query)
  await assertSucceeds(aliceDb.collection("products").where("active", "==", true).get());
  // Customer cannot run unfiltered list query on products
  await assertFails(aliceDb.collection("products").get());
  // Customer cannot edit product price or delete product
  await assertFails(
    aliceDb.collection("products").doc("prod_atta").update({ price: 1, updatedAt: nowMinus(500) })
  );
  await assertFails(aliceDb.collection("products").doc("prod_atta").delete());

  // Admin manages delivery boy; customer is completely blocked
  await assertSucceeds(
    adminDb.collection("deliveryBoys").doc("boy_1").set({
      name: "Raju Kumar",
      phone: "9876543210",
      vehicleNumber: "DL-04-AB-1234",
      available: true,
      activeDeliveries: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(aliceDb.collection("deliveryBoys").get());
  await assertFails(aliceDb.collection("deliveryBoys").doc("boy_1").get());
});

test("User profile prevents self-granting wallet balance or points and isolates PII", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowMinus();

  // Reject spoofed starting wallet balance
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@example.com",
      phone: "9999999999",
      walletBalance: 5000,
      loyaltyPoints: 0,
      completedOrdersCount: 0,
      unclaimedRewardBoxes: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid initial profile with zeroed balances succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@example.com",
      phone: "9999999999",
      walletBalance: 0,
      loyaltyPoints: 0,
      completedOrdersCount: 0,
      unclaimedRewardBoxes: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot read Alice's PII or list users
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Shadow update with ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      name: "Alice Updated",
      isAdmin: true,
      updatedAt: nowMinus(500),
    })
  );
});

test("6th order unlocks reward box and claiming grants bounded cashback", async () => {
  const ts = nowMinus(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@example.com",
      phone: "9999999999",
      walletBalance: 50,
      loyaltyPoints: 100,
      completedOrdersCount: 5,
      unclaimedRewardBoxes: 0,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // 6th order increments completedOrdersCount 5->6 and unclaimedRewardBoxes 0->1
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      walletBalance: 50,
      loyaltyPoints: 120,
      completedOrdersCount: 6,
      unclaimedRewardBoxes: 1,
      updatedAt: nowMinus(500),
    })
  );

  // Claiming reward box consumes 1 box and adds Rs 75 cashback
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      walletBalance: 125,
      loyaltyPoints: 120,
      unclaimedRewardBoxes: 0,
      updatedAt: nowMinus(200),
    })
  );

  // Trying to claim again with 0 boxes fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      walletBalance: 200,
      loyaltyPoints: 120,
      unclaimedRewardBoxes: 0,
      updatedAt: nowMinus(100),
    })
  );
});

test("Orders enforce ownership and atomic wallet-only return refund", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = adminContext().firestore();
  const ts = nowMinus(10000);

  // Seed user profile
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      name: "Alice",
      email: "alice@example.com",
      phone: "9999999999",
      walletBalance: 100,
      loyaltyPoints: 50,
      completedOrdersCount: 1,
      unclaimedRewardBoxes: 0,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Reject non-COD new orders (UPI, CARD, WALLET)
  await assertFails(
    aliceDb.collection("orders").doc("ord_upi").set({
      ...sampleOrder(ALICE_UID, ts),
      paymentMethod: "UPI",
      paymentRef: "UPI-881234",
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("ord_card").set({
      ...sampleOrder(ALICE_UID, ts),
      paymentMethod: "CARD",
      paymentRef: "CARD-1234",
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("ord_wallet").set({
      ...sampleOrder(ALICE_UID, ts),
      paymentMethod: "WALLET",
      paymentRef: "WALLET-FULL",
    })
  );

  // Alice places COD order
  await assertSucceeds(aliceDb.collection("orders").doc("ord_1").set(sampleOrder(ALICE_UID, ts)));

  // Alice's scoped query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("orders").get());

  // Bob cannot read Alice's order
  await assertFails(bobDb.collection("orders").doc("ord_1").get());

  // Admin marks order DELIVERED
  await assertSucceeds(
    adminDb.collection("orders").doc("ord_1").update({
      status: "DELIVERED",
      updatedAt: nowMinus(2000),
    })
  );

  // Reject return trying to send refund to BANK
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "RETURNED",
      refundDestination: "BANK",
      returnReason: "Damaged pack",
      updatedAt: nowMinus(1000),
    })
  );

  // Atomic batch: DELIVERED -> RETURNED (WALLET) + credit exact totalAmount to user wallet
  const batch = aliceDb.batch();
  batch.update(aliceDb.collection("orders").doc("ord_1"), {
    status: "RETURNED",
    refundDestination: "WALLET",
    returnReason: "Missing item in bag",
    updatedAt: nowMinus(500),
  });
  batch.update(aliceDb.collection("users").doc(ALICE_UID), {
    walletBalance: 100 + 1163.75,
    lastRefundOrderId: "ord_1",
    updatedAt: nowMinus(500),
  });
  batch.set(
    aliceDb.collection("users").doc(ALICE_UID).collection("walletTransactions").doc("tx_ref_1"),
    {
      type: "CREDIT_REFUND",
      amount: 1163.75,
      description: "Wallet refund for returned order ord_1",
      orderId: "ord_1",
      createdAt: nowMinus(500),
    }
  );
  await assertSucceeds(batch.commit());

  // Second refund attempt on already-RETURNED order fails (terminal state lock)
  await assertFails(
    aliceDb.collection("orders").doc("ord_1").update({
      status: "RETURNED",
      refundDestination: "WALLET",
      returnReason: "Duplicate refund attempt",
      updatedAt: nowMinus(100),
    })
  );
});

test("Product reviews and support tickets enforce user ownership", async () => {
  const adminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowMinus(5000);

  await assertSucceeds(adminDb.collection("products").doc("prod_atta").set(sampleProduct(ts)));

  // Alice adds review
  await assertSucceeds(
    aliceDb.collection("products").doc("prod_atta").collection("reviews").doc("rev_1").set({
      userId: ALICE_UID,
      userName: "Alice",
      rating: 5,
      comment: "Super fresh chakki atta!",
      verified: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can read verified reviews, cannot delete Alice's review
  await assertSucceeds(
    bobDb.collection("products").doc("prod_atta").collection("reviews").where("verified", "==", true).get()
  );
  await assertFails(
    bobDb.collection("products").doc("prod_atta").collection("reviews").doc("rev_1").delete()
  );

  // Alice creates support ticket and message
  await assertSucceeds(
    aliceDb.collection("supportTickets").doc("tkt_1").set({
      userId: ALICE_UID,
      customerName: "Alice",
      orderId: "ord_1",
      subject: "Missing 1kg sugar packet",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("supportTickets").doc("tkt_1").collection("messages").doc("msg_1").set({
      ticketOwnerId: ALICE_UID,
      senderId: ALICE_UID,
      senderRole: "CUSTOMER",
      text: "Uploaded unboxing photo showing missing sugar.",
      mediaType: "PHOTO",
      mediaLabel: "unboxing_photo.jpg",
      createdAt: nowMinus(1000),
    })
  );

  // Bob cannot read Alice's support ticket or messages
  await assertFails(bobDb.collection("supportTickets").doc("tkt_1").get());
  await assertFails(
    bobDb.collection("supportTickets").doc("tkt_1").collection("messages").where("ticketOwnerId", "==", ALICE_UID).get()
  );
});

test("Only super admin can manage /admins; secondary admins cannot escalate or delete admins", async () => {
  const ts = nowMinus(5000);
  const SECONDARY_ADMIN_UID = "sec_admin_1";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(SECONDARY_ADMIN_UID).set({
      email: "helper@chhotabazaar.in",
      name: "Store Helper",
      createdAt: ts,
    });
  });

  const superAdminDb = adminContext().firestore();
  const secondaryDb = testEnv.authenticatedContext(SECONDARY_ADMIN_UID, {
    email: "helper@chhotabazaar.in",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Secondary admin can read admin roster and manage inventory
  await assertSucceeds(secondaryDb.collection("admins").get());
  await assertSucceeds(secondaryDb.collection("products").doc("prod_sec").set(sampleProduct(ts)));

  // Secondary admin CANNOT create, update, or delete docs in /admins
  await assertFails(
    secondaryDb.collection("admins").doc("rogue_admin").set({
      email: "rogue@example.com",
      name: "Rogue",
      createdAt: ts,
    })
  );
  await assertFails(
    secondaryDb.collection("admins").doc(SECONDARY_ADMIN_UID).update({ name: "Owner" })
  );
  await assertFails(secondaryDb.collection("admins").doc(SECONDARY_ADMIN_UID).delete());

  // Customer CANNOT read or write /admins
  await assertFails(aliceDb.collection("admins").get());
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      email: "alice@example.com",
      name: "Alice",
      createdAt: ts,
    })
  );

  // Super admin CAN create, update, and delete secondary admins
  await assertSucceeds(
    superAdminDb.collection("admins").doc("new_admin").set({
      email: "manager@chhotabazaar.in",
      name: "Store Manager",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    superAdminDb.collection("admins").doc("new_admin").update({ name: "Senior Manager" })
  );
  await assertSucceeds(superAdminDb.collection("admins").doc("new_admin").delete());
});

test("Order paymentMethod is immutable after creation even for admins", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = adminContext().firestore();
  const ts = nowMinus(5000);

  await assertSucceeds(aliceDb.collection("orders").doc("ord_cod").set(sampleOrder(ALICE_UID, ts)));

  await assertFails(
    adminDb.collection("orders").doc("ord_cod").update({
      paymentMethod: "UPI",
      updatedAt: nowMinus(1000),
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("ord_cod").update({
      paymentMethod: "CARD",
      updatedAt: nowMinus(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("orders").doc("ord_cod").update({
      status: "PACKED",
      updatedAt: nowMinus(1000),
    })
  );
});

