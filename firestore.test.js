const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_customer_1";
const BOB_UID = "bob_customer_2";
const ADMIN_UID = "super_admin_1";
const ADMIN_EMAIL = "bonfaceotwori1999@gmail.com";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("loan_products").get());
  await assertFails(unauthDb.collection("loan_applications").where("userId", "==", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice",
      email: "alice@example.com",
      phone: "254712345678",
      nationalId: "33445566",
      role: "CUSTOMER",
      accountStatus: "ACTIVE",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Customer registration blocks self-assigned ADMIN role and allows valid CUSTOMER creation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const ts = new Date(Date.now() - 2000);

  // Privilege escalation attempt blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Mwangi",
      email: "alice@example.com",
      phone: "254712345678",
      nationalId: "33445566",
      role: "ADMIN",
      accountStatus: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid customer create succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Mwangi",
      email: "alice@example.com",
      phone: "254712345678",
      nationalId: "33445566",
      role: "CUSTOMER",
      accountStatus: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Ghost field / shadow update blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "SUPER_ADMIN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation on profiles, loan applications, approved loans, and M-Pesa payments", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("profiles").doc("default").set({
      userId: BOB_UID,
      residentialAddress: "Westlands, Nairobi",
      employmentStatus: "EMPLOYED",
      employerOrBusinessName: "Safaricom",
      monthlyIncomeKes: 85000,
      existingObligationsKes: 10000,
      nextOfKinName: "Mary Doe",
      nextOfKinPhone: "254700000001",
      nextOfKinRelationship: "Sister",
      creditScore: 710,
      loanLimitKes: 75000,
      loyaltyPoints: 120,
      referralCode: "KOPA-BOB",
      kycStatus: "VERIFIED",
      phoneVerified: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("loan_applications").doc("app_bob").set({
      userId: BOB_UID,
      productId: "prod_personal",
      productName: "Personal Loan",
      requestedAmountKes: 20000,
      durationDays: 30,
      repaymentFrequency: "MONTHLY",
      interestMethod: "REDUCING_BALANCE",
      purpose: "Inventory restock",
      calculatedTotalRepayableKes: 22400,
      assessmentScore: 710,
      status: "APPROVED",
      decisionType: "AUTO",
      decisionReason: "Eligible",
      agreementAccepted: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("profiles").doc("default").get());
  await assertFails(aliceDb.collection("loan_applications").doc("app_bob").get());
  // Unfiltered list query fails
  await assertFails(aliceDb.collection("loan_applications").get());
  // Filtered query matching Alice's own UID succeeds
  await assertSucceeds(aliceDb.collection("loan_applications").where("userId", "==", ALICE_UID).get());
});

test("Email spoofing test: unverified admin email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(
    spoofDb.collection("system_settings").doc("GLOBAL").set({
      paybillNumber: "999999",
      autoApprovalEnabled: true,
      autoApproveMinScore: 300,
      autoApproveMaxAmountKes: 1000000,
      remindersEnabled: true,
      updatedAt: ts,
    })
  );

  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    realAdminDb.collection("system_settings").doc("GLOBAL").set({
      paybillNumber: "174379",
      autoApprovalEnabled: true,
      autoApproveMinScore: 640,
      autoApproveMaxAmountKes: 50000,
      remindersEnabled: true,
      updatedAt: ts,
    })
  );
});

test("Customer loan application, M-Pesa payment, and loan repayment lifecycle", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("loan_applications").doc("app_1").set({
      userId: ALICE_UID,
      productId: "prod_emergency",
      productName: "Emergency Loan",
      requestedAmountKes: 10000,
      durationDays: 30,
      repaymentFrequency: "MONTHLY",
      interestMethod: "FLAT_RATE",
      purpose: "Medical bill",
      calculatedTotalRepayableKes: 11200,
      assessmentScore: 690,
      status: "APPROVED",
      decisionType: "AUTO",
      decisionReason: "Meets affordability & score",
      agreementAccepted: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("approved_loans").doc("loan_1").set({
      userId: ALICE_UID,
      applicationId: "app_1",
      accountNumber: "KS-100001",
      productName: "Emergency Loan",
      principalKes: 10000,
      totalPayableKes: 11200,
      amountRepaidKes: 0,
      outstandingBalanceKes: 11200,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("mpesa_payments").doc("pay_1").set({
      userId: ALICE_UID,
      loanId: "loan_1",
      phoneNumber: "254712345678",
      amountKes: 11200,
      checkoutRequestId: "ws_CO_12345",
      status: "STK_INITIATED",
      paymentType: "FULL_SETTLEMENT",
      reconciled: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("mpesa_payments").doc("pay_1").update({
      mpesaReceiptNumber: "UAB8K9X2MP",
      status: "CONFIRMED",
      reconciled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("approved_loans").doc("loan_1").update({
      amountRepaidKes: 11200,
      outstandingBalanceKes: 0,
      status: "SETTLED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
