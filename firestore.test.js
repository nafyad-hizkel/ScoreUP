const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const assert = require("node:assert/strict");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const STUDENT_A = "student_alice_123";
const STUDENT_B = "student_bob_456";
const EDITOR_UID = "editor_teacher_789";
const TEACHER_UID = "teacher_tadesse_101";
const TEACHER_UID = "teacher_tadesse_101";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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
  await assertFails(unauthDb.collection("users").doc(STUDENT_A).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("subjects").get());
  await assertFails(
    unauthDb.collection("subjects").doc("mathematics").set({
      name: "Mathematics",
      icon: "functions",
      order: 4,
    })
  );
});

test("Student can create own profile as student only, cannot self-assign editor role", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const now = pastDate();

  // Valid Kotlin ensureUserProfile create payload (no @DocumentId id, no null photoUrl)
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).set({
      name: "Alice Bekele",
      email: "alice@example.com",
      role: "student",
      grade: 10,
      onboardingComplete: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject creating profile as editor
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_B).set({
      name: "Evil Editor",
      email: "evil@example.com",
      role: "editor",
      grade: 10,
      onboardingComplete: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject creating own profile with role 'editor'
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(STUDENT_A).delete();
  });
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).set({
      name: "Alice Bekele",
      email: "alice@example.com",
      role: "editor",
      grade: 10,
      onboardingComplete: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Student consent update succeeds only with version & timestamp, cannot alter role or createdAt", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const created = pastDate(10000);
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).set({
      name: "Alice Bekele",
      email: "alice@example.com",
      photoUrl: "https://example.com/alice.png",
      role: "student",
      grade: 10,
      onboardingComplete: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cannot flip onboardingComplete without consentVersion and consentAcceptedAt
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).update({
      onboardingComplete: true,
      updatedAt: pastDate(1000),
    })
  );

  // Valid consent acceptance payload
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).update({
      consentVersion: "1.0",
      consentAcceptedAt: pastDate(1000),
      onboardingComplete: true,
      updatedAt: pastDate(1000),
    })
  );

  // Cannot escalate role
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).update({
      role: "editor",
      updatedAt: pastDate(500),
    })
  );

  // Cannot mutate createdAt
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Cannot write future timestamp
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).update({
      consentAcceptedAt: new Date(Date.now() + 60000),
      updatedAt: pastDate(500),
    })
  );

  // Cannot add unexpected ghost field
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).update({
      isVerified: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Cross-user isolation: Student B cannot read, list, update, or delete Student A data", async () => {
  const created = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STUDENT_A).set({
      name: "Alice Bekele",
      email: "alice@example.com",
      role: "student",
      grade: 10,
      consentVersion: "1.0",
      consentAcceptedAt: created,
      onboardingComplete: true,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("users").doc(STUDENT_A).collection("subjects").doc("mathematics").set({
      subjectName: "Mathematics",
      targetScore: 90,
      progressPercent: 10,
      createdAt: created,
      updatedAt: created,
    });
  });

  const bobDb = testEnv.authenticatedContext(STUDENT_B).firestore();
  await assertFails(bobDb.collection("users").doc(STUDENT_A).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(STUDENT_A).update({ name: "Hacked", updatedAt: pastDate(1000) })
  );
  await assertFails(bobDb.collection("users").doc(STUDENT_A).delete());
  await assertFails(
    bobDb.collection("users").doc(STUDENT_A).collection("subjects").doc("mathematics").get()
  );
  await assertFails(
    bobDb.collection("users").doc(STUDENT_A).collection("subjects").get()
  );
  await assertFails(
    bobDb.collection("users").doc(STUDENT_A).collection("subjects").doc("physics").set({
      subjectName: "Physics",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});

test("Student can read/write own subjects subcollection and delete own account data", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).set({
      name: "Alice Bekele",
      email: "alice@example.com",
      role: "student",
      grade: 10,
      onboardingComplete: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Empty list query succeeds
  await assertSucceeds(aliceDb.collection("users").doc(STUDENT_A).collection("subjects").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("subjects").doc("mathematics").set({
      subjectName: "Mathematics",
      targetScore: 95,
      notesCount: 0,
      progressPercent: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("subjects").doc("mathematics").update({
      progressPercent: 25,
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("subjects").doc("mathematics").delete()
  );
  await assertSucceeds(aliceDb.collection("users").doc(STUDENT_A).delete());
});

test("Subject content: students can only read; only editors can write subjects and chapters", async () => {
  const created = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(EDITOR_UID).set({
      name: "Teacher Admin",
      email: "teacher@example.com",
      role: "editor",
      grade: 10,
      onboardingComplete: true,
      consentVersion: "1.0",
      consentAcceptedAt: created,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("users").doc(STUDENT_A).set({
      name: "Alice Bekele",
      email: "alice@example.com",
      role: "student",
      grade: 10,
      onboardingComplete: true,
      consentVersion: "1.0",
      consentAcceptedAt: created,
      createdAt: created,
      updatedAt: created,
    });
  });

  const editorDb = testEnv.authenticatedContext(EDITOR_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();

  // Editor writes subject
  await assertSucceeds(
    editorDb.collection("subjects").doc("afaan_oromoo").set({
      name: "Afaan Oromoo",
      icon: "translate",
      order: 1,
      grade: 10,
      updatedAt: pastDate(1000),
    })
  );

  // Student can read subjects and ordered list query
  await assertSucceeds(aliceDb.collection("subjects").orderBy("order", "asc").get());
  await assertSucceeds(aliceDb.collection("subjects").doc("afaan_oromoo").get());

  // Student cannot create, update, or delete subjects
  await assertFails(
    aliceDb.collection("subjects").doc("physics").set({
      name: "Physics",
      icon: "bolt",
      order: 5,
      grade: 10,
    })
  );
  await assertFails(
    aliceDb.collection("subjects").doc("afaan_oromoo").update({ name: "Modified" })
  );
  await assertFails(aliceDb.collection("subjects").doc("afaan_oromoo").delete());

  // Editor writes chapter; student can only read
  await assertSucceeds(
    editorDb.collection("subjects").doc("afaan_oromoo").collection("chapters").doc("ch_1").set({
      number: 1,
      title: "Sample Chapter",
      firstPage: 1,
      lastPage: 20,
      topics: ["Topic A", "Topic B"],
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("subjects").doc("afaan_oromoo").collection("chapters").get()
  );
  await assertFails(
    aliceDb.collection("subjects").doc("afaan_oromoo").collection("chapters").doc("ch_2").set({
      number: 2,
      title: "Unauthorized Chapter",
      firstPage: 21,
      lastPage: 40,
      topics: [],
    })
  );
  await assertFails(
    aliceDb.collection("subjects").doc("afaan_oromoo").collection("chapters").doc("ch_1").delete()
  );

  // Editor cannot write invalid page range (lastPage < firstPage)
  await assertFails(
    editorDb.collection("subjects").doc("afaan_oromoo").collection("chapters").doc("ch_bad").set({
      number: 2,
      title: "Bad Pages",
      firstPage: 30,
      lastPage: 10,
      topics: [],
    })
  );
});

test("Onboarding flow saves step-by-step, blocks password fields, and validates subject scores/hours", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const created = pastDate(15000);

  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).set({
      name: "Alice Bekele",
      email: "alice@example.com",
      role: "student",
      grade: 10,
      onboardingComplete: false,
      onboardingStep: 1,
      onboardingSubjectIndex: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Accept consent -> keeps onboardingComplete false, moves to step 1
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).update({
      consentVersion: "1.0",
      consentAcceptedAt: pastDate(10000),
      onboardingStep: 1,
      onboardingSubjectIndex: 0,
      onboardingComplete: false,
      updatedAt: pastDate(10000),
    })
  );

  // Step 1: status note + grade
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).update({
      grade: 10,
      currentStatusNote: "Feeling good about languages, practicing more math.",
      onboardingStep: 2,
      updatedAt: pastDate(9000),
    })
  );

  // Step 2: active subjects
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).update({
      activeSubjectIds: ["afaan_oromoo", "english", "mathematics"],
      onboardingStep: 3,
      updatedAt: pastDate(8000),
    })
  );

  // Step 3: per-subject assessment (taken)
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("subjects").doc("mathematics").set({
      subjectName: "Mathematics",
      rating: 4,
      lastYearScore: 84,
      lastYearNotTaken: false,
      goalScore: 95,
      targetScore: 95,
      studyHoursPerWeek: 4.5,
      createdAt: pastDate(7000),
      updatedAt: pastDate(7000),
    })
  );

  // Step 3: per-subject assessment (not taken — omits lastYearScore)
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("subjects").doc("economics").set({
      subjectName: "Economics",
      rating: 2,
      lastYearNotTaken: true,
      goalScore: 80,
      targetScore: 80,
      studyHoursPerWeek: 2.0,
      createdAt: pastDate(6000),
      updatedAt: pastDate(6000),
    })
  );

  // Reject out-of-range rating and study hours
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).collection("subjects").doc("physics").set({
      subjectName: "Physics",
      rating: 6,
      lastYearNotTaken: true,
      goalScore: 80,
      studyHoursPerWeek: 2.0,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).collection("subjects").doc("chemistry").set({
      subjectName: "Chemistry",
      rating: 3,
      lastYearNotTaken: true,
      goalScore: 80,
      studyHoursPerWeek: 80.0,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Step 4: additional note
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).update({
      additionalNote: "I study best in the early morning.",
      onboardingStep: 5,
      updatedAt: pastDate(4000),
    })
  );

  // Never allow storing any local app lock password field in Firestore
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).update({
      appLockPassword: "hashed_value",
      updatedAt: pastDate(3000),
    })
  );

  // Step 6: complete or skip lock -> onboardingComplete = true
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).update({
      onboardingStep: 6,
      onboardingComplete: true,
      updatedAt: pastDate(2000),
    })
  );
});

test("Content review gating: students only read reviewed items; editors read, write, and review all", async () => {
  const created = pastDate(15000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(EDITOR_UID).set({
      name: "Teacher Admin",
      email: "teacher@example.com",
      role: "editor",
      grade: 10,
      onboardingComplete: true,
      consentVersion: "1.0",
      consentAcceptedAt: created,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("users").doc(STUDENT_A).set({
      name: "Alice Bekele",
      email: "alice@example.com",
      role: "student",
      grade: 10,
      onboardingComplete: true,
      consentVersion: "1.0",
      consentAcceptedAt: created,
      createdAt: created,
      updatedAt: created,
    });
  });

  const editorDb = testEnv.authenticatedContext(EDITOR_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const contentRef = editorDb.collection("subjects").doc("mathematics").collection("content");

  // Editor imports a draft question (reviewed: false)
  await assertSucceeds(
    contentRef.doc("q_draft").set({
      subject: "Mathematics",
      chapter: "Chapter 1",
      type: "question",
      topic: "Linear equations",
      pageStart: 1,
      pageEnd: 3,
      difficulty: "easy",
      title: "Solve 2x = 8",
      body: "Divide by 2 to get x = 4.",
      options: ["x = 2", "x = 4", "x = 6", "x = 8"],
      answerIndex: 1,
      reviewed: false,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Student CANNOT read unreviewed item or list without reviewed filter
  await assertFails(
    aliceDb.collection("subjects").doc("mathematics").collection("content").doc("q_draft").get()
  );
  await assertFails(
    aliceDb.collection("subjects").doc("mathematics").collection("content").get()
  );

  // Student CAN run reviewed == true query (returns empty list before review)
  const beforeReview = await assertSucceeds(
    aliceDb.collection("subjects").doc("mathematics").collection("content")
      .where("reviewed", "==", true).get()
  );
  if (beforeReview.size !== 0) throw new Error("Unreviewed item leaked to student!");

  // Student CANNOT create or mark items reviewed
  await assertFails(
    aliceDb.collection("subjects").doc("mathematics").collection("content").doc("q_draft").update({
      reviewed: true,
      updatedAt: pastDate(2000),
    })
  );

  // Editor marks item as reviewed
  await assertSucceeds(
    contentRef.doc("q_draft").update({
      reviewed: true,
      reviewedBy: EDITOR_UID,
      reviewedAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Now student CAN get and list the reviewed item
  await assertSucceeds(
    aliceDb.collection("subjects").doc("mathematics").collection("content").doc("q_draft").get()
  );
  const afterReview = await assertSucceeds(
    aliceDb.collection("subjects").doc("mathematics").collection("content")
      .where("reviewed", "==", true).get()
  );
  if (afterReview.size !== 1) throw new Error("Reviewed item not visible to student!");

  // Reject invalid video URL (non-http/https)
  await assertFails(
    contentRef.doc("bad_video").set({
      subject: "Mathematics",
      chapter: "Chapter 1",
      type: "video",
      topic: "Linear equations",
      title: "Bad link",
      url: "javascript:alert(1)",
      source: "Channel",
      reviewed: false,
    })
  );
});

test("Student quiz attempts, reading sessions, and revision items are strictly private to owner", async () => {
  const created = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(STUDENT_A).set({
      name: "Alice Bekele",
      email: "alice@example.com",
      role: "student",
      grade: 10,
      onboardingComplete: true,
      consentVersion: "1.0",
      consentAcceptedAt: created,
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const bobDb = testEnv.authenticatedContext(STUDENT_B).firestore();

  // Owner updates lastStudied pointer & activeSubjectIds
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).update({
      activeSubjectIds: ["mathematics", "physics"],
      lastStudiedSubjectId: "mathematics",
      lastStudiedActivity: "quiz",
      lastStudiedAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Owner creates quiz attempt (immutable)
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("quizAttempts").doc("att_1").set({
      subjectId: "mathematics",
      score: 4,
      totalQuestions: 5,
      percentage: 80,
      difficulty: "easy",
      topics: ["Linear equations"],
      missedQuestionIds: ["q_5"],
      createdAt: pastDate(1500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).collection("quizAttempts").doc("att_1").update({
      score: 5,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(STUDENT_A).collection("quizAttempts").get()
  );

  // Owner creates reading session
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("readingSessions").doc("rs_1").set({
      subjectId: "mathematics",
      durationSeconds: 900,
      minutes: 15,
      weekKey: "2026-W52",
      createdAt: pastDate(1500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(STUDENT_A).collection("readingSessions").get()
  );

  // Owner creates and updates revision item
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("revisionItems").doc("rev_1").set({
      subjectId: "mathematics",
      contentId: "q_5",
      sourceType: "question",
      topic: "Linear equations",
      chapter: "Sample Chapter",
      title: "Solve 3x = 9",
      body: "Divide by 3 -> x = 3",
      options: ["x = 1", "x = 2", "x = 3", "x = 4"],
      answerIndex: 2,
      pageStart: 1,
      pageEnd: 2,
      consecutiveCorrect: 0,
      due: true,
      createdAt: pastDate(1500),
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("revisionItems").doc("rev_1").update({
      consecutiveCorrect: 2,
      due: false,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(STUDENT_A).collection("revisionItems").get()
  );
});

test("Study events and permanent achievements are strictly private and immutable", async () => {
  const created = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(STUDENT_A).set({
      name: "Alice Bekele",
      email: "alice@example.com",
      role: "student",
      grade: 10,
      onboardingComplete: true,
      consentVersion: "1.0",
      consentAcceptedAt: created,
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const bobDb = testEnv.authenticatedContext(STUDENT_B).firestore();

  // Valid study event
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("studyEvents").doc("ev_1").set({
      subjectId: "mathematics",
      type: "flashcard_set",
      dateKey: "2026-12-23",
      createdAt: pastDate(1500),
    })
  );
  // Invalid event type rejected
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).collection("studyEvents").doc("ev_bad").set({
      subjectId: "mathematics",
      type: "app_open",
      dateKey: "2026-12-23",
      createdAt: pastDate(1500),
    })
  );
  // Cross-user read denied
  await assertFails(
    bobDb.collection("users").doc(STUDENT_A).collection("studyEvents").get()
  );

  // Permanent achievement create succeeds, update denied, unknown badge rejected
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).collection("achievements").doc("first_quiz").set({
      code: "first_quiz",
      earnedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).collection("achievements").doc("first_quiz").update({
      earnedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).collection("achievements").doc("fake_badge").set({
      code: "fake_badge",
      earnedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(STUDENT_A).collection("achievements").get()
  );
});

test("Anonymous rankings enforce zero PII, hide ownership map, and allow owner-only updates/deletes", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const bobDb = testEnv.authenticatedContext(STUDENT_B).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const rankId = "rand_rank_8f2a9c1b";
  const now = pastDate(2000);

  // Atomic batch creates rankOwnership + zero-PII ranking record
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("rankOwnership").doc(rankId), {
    ownerUid: STUDENT_A,
    createdAt: now,
  });
  batch.set(aliceDb.collection("rankings").doc(rankId), {
    overallScore: 84.5,
    subjectBest: { mathematics: 88.0, physics: 81.0 },
    subjectCount: 2,
    grade: 10,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Unauthenticated cannot read rankings
  await assertFails(unauthDb.collection("rankings").get());

  // Signed-in Bob can read anonymous rankings list, but CANNOT read rankOwnership to de-anonymize Alice
  await assertSucceeds(bobDb.collection("rankings").get());
  await assertFails(bobDb.collection("rankOwnership").doc(rankId).get());
  await assertFails(aliceDb.collection("rankOwnership").doc(rankId).get());

  // Bob CANNOT modify or delete Alice's anonymous ranking record
  await assertFails(
    bobDb.collection("rankings").doc(rankId).update({
      overallScore: 10.0,
      subjectBest: { mathematics: 10.0 },
      subjectCount: 1,
      grade: 10,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("rankings").doc(rankId).delete());

  // Alice CANNOT include PII (name/email/uid) in ranking record
  await assertFails(
    aliceDb.collection("rankings").doc(rankId).update({
      overallScore: 90.0,
      subjectBest: { mathematics: 90.0 },
      subjectCount: 1,
      grade: 10,
      name: "Alice Bekele",
      updatedAt: pastDate(1000),
    })
  );

  // Alice CAN update and delete her own anonymous record
  await assertSucceeds(
    aliceDb.collection("rankings").doc(rankId).update({
      overallScore: 90.0,
      subjectBest: { mathematics: 90.0, physics: 90.0 },
      subjectCount: 2,
      grade: 10,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(aliceDb.collection("rankings").doc(rankId).delete());
  await assertSucceeds(aliceDb.collection("rankOwnership").doc(rankId).delete());
});

test("Friends privacy: non-friend denied personal & friendProfile data, mutual accept required, remove/block revokes immediately", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const bobDb = testEnv.authenticatedContext(STUDENT_B).firestore();
  const charlieUid = "student_charlie_999";
  const charlieDb = testEnv.authenticatedContext(charlieUid).firestore();
  const pairId = [STUDENT_A, STUDENT_B].sort().join("_");
  const now = pastDate(5000);

  // Seed Alice's private user doc (already onboarded) via admin helper
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(STUDENT_A).set({
      name: "Alice Bekele",
      email: "alice@example.com",
      role: "student",
      grade: 10,
      onboardingComplete: true,
      consentVersion: "2.0",
      consentAcceptedAt: now,
      friendsEnabled: true,
      friendCode: "ALIC2345",
      createdAt: now,
      updatedAt: now,
    });
  });
  await assertSucceeds(
    aliceDb.collection("friendCodes").doc("ALIC2345").set({
      ownerUid: STUDENT_A,
      enabled: true,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("friendProfiles").doc(STUDENT_A).set({
      displayName: "Alice",
      overallScore: 86.0,
      overallRank: 1,
      overallTotal: 10,
      subjectBest: { mathematics: 86.0 },
      friendsEnabled: true,
      updatedAt: now,
    })
  );

  // Reject storing email or self-ratings inside friendProfiles
  await assertFails(
    aliceDb.collection("friendProfiles").doc(STUDENT_A).update({
      email: "alice@example.com",
      updatedAt: pastDate(1000),
    })
  );

  // Non-friend Charlie CANNOT list friendCodes, CANNOT list friendProfiles, CANNOT read Alice's friendProfile or private user doc
  await assertFails(charlieDb.collection("friendCodes").get());
  await assertFails(charlieDb.collection("friendProfiles").get());
  await assertFails(charlieDb.collection("friendProfiles").doc(STUDENT_A).get());
  await assertFails(charlieDb.collection("users").doc(STUDENT_A).get());
  await assertFails(charlieDb.collection("users").doc(STUDENT_A).collection("subjects").get());
  await assertFails(charlieDb.collection("users").doc(STUDENT_A).collection("quizAttempts").get());

  // Bob CANNOT send a request without Alice's valid friend code
  await assertFails(
    bobDb.collection("friendships").doc(pairId).set({
      users: [STUDENT_A, STUDENT_B].sort(),
      requesterUid: STUDENT_B,
      receiverUid: STUDENT_A,
      status: "pending",
      targetCode: "WRONG999",
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Bob sends pending request WITH Alice's active code
  await assertSucceeds(
    bobDb.collection("friendships").doc(pairId).set({
      users: [STUDENT_A, STUDENT_B].sort(),
      requesterUid: STUDENT_B,
      receiverUid: STUDENT_A,
      status: "pending",
      targetCode: "ALIC2345",
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Requester Bob CANNOT self-accept and CANNOT read Alice's friendProfile while still pending
  await assertFails(
    bobDb.collection("friendships").doc(pairId).update({
      status: "accepted",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("friendProfiles").doc(STUDENT_A).get());

  // Receiver Alice accepts -> Bob can NOW read minimal friendProfile, STILL cannot read Alice's private user doc!
  await assertSucceeds(
    aliceDb.collection("friendships").doc(pairId).update({
      status: "accepted",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(bobDb.collection("friendProfiles").doc(STUDENT_A).get());
  await assertFails(bobDb.collection("users").doc(STUDENT_A).get());
  await assertFails(bobDb.collection("users").doc(STUDENT_A).collection("quizAttempts").get());
  await assertFails(charlieDb.collection("friendProfiles").doc(STUDENT_A).get());

  // Alice blocks Bob -> Bob's access to Alice's friendProfile ends IMMEDIATELY and Bob CANNOT delete the block
  await assertSucceeds(
    aliceDb.collection("friendships").doc(pairId).update({
      status: "blocked",
      blockedBy: STUDENT_A,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("friendProfiles").doc(STUDENT_A).get());
  await assertFails(bobDb.collection("friendships").doc(pairId).delete());

  // Alice can unblock/delete the link
  await assertSucceeds(aliceDb.collection("friendships").doc(pairId).delete());
});

test("Teacher Link: 2 students + 1 editor + 1 teacher strict class-scoped privacy and revocation", async () => {
  const TEACHER_UID = "teacher_hana_321";
  const CLASS_ID = "class_10a_math";
  const JOIN_CODE = "MATH10AA";
  const now = pastDate(5000);

  // Seed Alice (will join), Bob (will NOT join), Editor, and Teacher via Admin helper
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STUDENT_A).set({
      name: "Alice Bekele",
      email: "alice@example.com",
      role: "student",
      grade: 10,
      onboardingComplete: true,
      consentVersion: "3.0",
      consentAcceptedAt: now,
      currentStatusNote: "Private comment Alice",
      additionalNote: "Very private note",
      activeSubjectIds: ["mathematics", "physics"],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(STUDENT_B).set({
      name: "Bob Tadesse",
      email: "bob@example.com",
      role: "student",
      grade: 10,
      onboardingComplete: true,
      consentVersion: "3.0",
      consentAcceptedAt: now,
      activeSubjectIds: ["english"],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(EDITOR_UID).set({
      name: "Editor Admin",
      email: "editor@example.com",
      role: "editor",
      grade: 10,
      onboardingComplete: true,
      consentVersion: "3.0",
      consentAcceptedAt: now,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(TEACHER_UID).set({
      name: "Teacher Hana",
      email: "hana@example.com",
      role: "teacher",
      grade: 10,
      onboardingComplete: true,
      consentVersion: "3.0",
      consentAcceptedAt: now,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(STUDENT_A).collection("subjects").doc("mathematics").set({
      subjectName: "Mathematics",
      rating: 4,
      goalScore: 90,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(STUDENT_A).collection("quizAttempts").doc("qa_1").set({
      subjectId: "mathematics",
      score: 9,
      totalQuestions: 10,
      percentage: 90,
      difficulty: "mixed",
      topics: ["Linear equations"],
      missedQuestionIds: [],
      createdAt: now,
    });
    await db.collection("users").doc(STUDENT_A).collection("readingSessions").doc("rs_1").set({
      subjectId: "mathematics",
      durationSeconds: 1200,
      minutes: 20,
      weekKey: "2026-W52",
      createdAt: now,
    });
    await db.collection("users").doc(STUDENT_A).collection("revisionItems").doc("rv_1").set({
      subjectId: "mathematics",
      contentId: "q_1",
      sourceType: "question",
      topic: "Algebra",
      title: "Sample",
      body: "Body",
      consecutiveCorrect: 0,
      due: true,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(STUDENT_B).collection("subjects").doc("english").set({
      subjectName: "English",
      rating: 3,
      goalScore: 80,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const bobDb = testEnv.authenticatedContext(STUDENT_B).firestore();
  const editorDb = testEnv.authenticatedContext(EDITOR_UID).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();

  // Student CANNOT self-assign teacher role
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_A).update({
      role: "teacher",
      updatedAt: pastDate(1000),
    })
  );

  // Teacher creates class and exact-lookup join code; student & editor cannot create classes
  await assertFails(
    aliceDb.collection("classes").doc("fake_class").set({
      name: "Fake",
      joinCode: "FAKE1234",
      teacherIds: [STUDENT_A],
      teacherName: "Alice",
      grade: 10,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    teacherDb.collection("classes").doc(CLASS_ID).set({
      name: "Grade 10A Mathematics",
      joinCode: JOIN_CODE,
      teacherIds: [TEACHER_UID],
      teacherName: "Teacher Hana",
      grade: 10,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    teacherDb.collection("classCodes").doc(JOIN_CODE).set({
      classId: CLASS_ID,
      className: "Grade 10A Mathematics",
      teacherName: "Teacher Hana",
      teacherIds: [TEACHER_UID],
      grade: 10,
    })
  );

  // Students can look up exact joinCode, CANNOT list all classCodes
  await assertSucceeds(aliceDb.collection("classCodes").doc(JOIN_CODE).get());
  await assertFails(aliceDb.collection("classCodes").get());

  // Teacher CANNOT read Alice's data before she joins
  await assertFails(teacherDb.collection("users").doc(STUDENT_A).collection("subjects").get());
  await assertFails(teacherDb.collection("users").doc(STUDENT_A).collection("quizAttempts").get());

  // Alice joins class via batch (classMemberships + teacherSummaries)
  const membershipId = `${CLASS_ID}_${STUDENT_A}`;
  const joinBatch = aliceDb.batch();
  joinBatch.set(aliceDb.collection("classMemberships").doc(membershipId), {
    classId: CLASS_ID,
    studentUid: STUDENT_A,
    studentName: "Alice Bekele",
    grade: 10,
    className: "Grade 10A Mathematics",
    teacherName: "Teacher Hana",
    teacherIds: [TEACHER_UID],
    joinCode: JOIN_CODE,
    joinedAt: pastDate(1000),
  });
  joinBatch.set(aliceDb.collection("teacherSummaries").doc(STUDENT_A), {
    studentUid: STUDENT_A,
    name: "Alice Bekele",
    grade: 10,
    activeSubjectIds: ["mathematics", "physics"],
    teacherIds: [TEACHER_UID],
    classIds: [CLASS_ID],
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(joinBatch.commit());

  // Student CANNOT sneak email or private comment into teacherSummaries
  await assertFails(
    aliceDb.collection("teacherSummaries").doc(STUDENT_A).update({
      email: "alice@example.com",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("teacherSummaries").doc(STUDENT_A).update({
      currentStatusNote: "Private",
      updatedAt: pastDate(500),
    })
  );

  // Teacher CAN read enrolled Alice's allowed summary, subjects, quizAttempts, readingSessions
  await assertSucceeds(teacherDb.collection("teacherSummaries").doc(STUDENT_A).get());
  await assertSucceeds(teacherDb.collection("users").doc(STUDENT_A).collection("subjects").get());
  await assertSucceeds(teacherDb.collection("users").doc(STUDENT_A).collection("quizAttempts").get());
  await assertSucceeds(teacherDb.collection("users").doc(STUDENT_A).collection("readingSessions").get());
  await assertSucceeds(
    teacherDb.collection("classMemberships").where("teacherIds", "array-contains", TEACHER_UID).get()
  );

  // Teacher CANNOT read Alice's private users/{uid} (email, comments, friendCode), revisionItems, studyEvents, achievements, or friend lists
  await assertFails(teacherDb.collection("users").doc(STUDENT_A).get());
  await assertFails(teacherDb.collection("users").doc(STUDENT_A).collection("revisionItems").get());
  await assertFails(teacherDb.collection("users").doc(STUDENT_A).collection("studyEvents").get());
  await assertFails(teacherDb.collection("users").doc(STUDENT_A).collection("achievements").get());
  await assertFails(teacherDb.collection("friendProfiles").doc(STUDENT_A).get());

  // Teacher CANNOT read non-enrolled Bob or Bob's data
  await assertFails(teacherDb.collection("users").doc(STUDENT_B).collection("subjects").get());
  await assertFails(bobDb.collection("teacherSummaries").doc(STUDENT_A).get());

  // Teacher CANNOT modify shared curriculum (only Editor can)
  await assertFails(
    teacherDb.collection("subjects").doc("mathematics").set({
      name: "Mathematics",
      icon: "functions",
      order: 4,
      grade: 10,
    })
  );
  await assertSucceeds(
    editorDb.collection("subjects").doc("mathematics").set({
      name: "Mathematics",
      icon: "functions",
      order: 4,
      grade: 10,
    })
  );
  // Editor CANNOT read student private records or teacherSummaries
  await assertFails(editorDb.collection("teacherSummaries").doc(STUDENT_A).get());
  await assertFails(editorDb.collection("users").doc(STUDENT_A).collection("subjects").get());

  // Alice leaves class -> deletes membership & teacherSummary -> teacher access ENDS IMMEDIATELY
  const leaveBatch = aliceDb.batch();
  leaveBatch.delete(aliceDb.collection("classMemberships").doc(membershipId));
  leaveBatch.delete(aliceDb.collection("teacherSummaries").doc(STUDENT_A));
  await assertSucceeds(leaveBatch.commit());

  await assertFails(teacherDb.collection("teacherSummaries").doc(STUDENT_A).get());
  await assertFails(teacherDb.collection("users").doc(STUDENT_A).collection("subjects").get());
  await assertFails(teacherDb.collection("users").doc(STUDENT_A).collection("quizAttempts").get());
});

test("subject book metadata is readable by students, writable only by editors, and validated", async () => {
  const TEACHER_UID = "teacher_hana_321";
  const editorDb = testEnv.authenticatedContext(EDITOR_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(STUDENT_A).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(EDITOR_UID).set({
      name: "Editor Admin",
      email: "editor@example.com",
      grade: 10,
      role: "editor",
      onboardingComplete: true,
      consentVersion: "3.0",
      consentAcceptedAt: pastDate(5000),
      activeSubjectIds: [],
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
    await adminDb.collection("users").doc(STUDENT_A).set({
      name: "Alice Bekele",
      email: "alice@example.com",
      grade: 10,
      role: "student",
      onboardingComplete: true,
      consentVersion: "3.0",
      consentAcceptedAt: pastDate(5000),
      activeSubjectIds: ["english"],
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
    await adminDb.collection("users").doc(TEACHER_UID).set({
      name: "Teacher Tadesse",
      email: "teacher@example.com",
      grade: 10,
      role: "teacher",
      onboardingComplete: true,
      consentVersion: "3.0",
      consentAcceptedAt: pastDate(5000),
      activeSubjectIds: [],
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
  });

  const driveUrl = "https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQrStUvWxYz/view?usp=sharing";

  // Editor CAN set English textbook book metadata with offset 10
  await assertSucceeds(
    editorDb.collection("subjects").doc("english").set({
      name: "English",
      icon: "menu_book",
      order: 2,
      grade: 10,
      bookTitle: "English for Ethiopia Grade 10 Student Textbook",
      bookUrl: driveUrl,
      bookPageOffset: 10,
    })
  );

  // Student CAN read book metadata on subjects/english
  const engDoc = await assertSucceeds(aliceDb.collection("subjects").doc("english").get());
  assert.strictEqual(engDoc.data().bookPageOffset, 10);
  assert.strictEqual(engDoc.data().bookUrl, driveUrl);

  // Student CAN save lastStudiedActivity = "book"
  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_A).update({
      lastStudiedSubjectId: "english",
      lastStudiedActivity: "book",
      updatedAt: pastDate(1000),
    })
  );

  // Student and Teacher CANNOT change subject book fields
  await assertFails(
    aliceDb.collection("subjects").doc("english").update({
      bookUrl: "https://example.com/fake.pdf",
    })
  );
  await assertFails(
    teacherDb.collection("subjects").doc("english").update({
      bookPageOffset: 5,
    })
  );

  // Editor CANNOT save unsafe URL schemes or out-of-range offsets
  await assertFails(
    editorDb.collection("subjects").doc("english").update({
      bookUrl: "javascript:alert(1)",
    })
  );
  await assertFails(
    editorDb.collection("subjects").doc("english").update({
      bookUrl: "file:///sdcard/book.pdf",
    })
  );
  await assertFails(
    editorDb.collection("subjects").doc("english").update({
      bookPageOffset: 999,
    })
  );

  // Editor CAN clear bookUrl to empty string
  await assertSucceeds(
    editorDb.collection("subjects").doc("english").update({
      bookTitle: "",
      bookUrl: "",
      bookPageOffset: 0,
    })
  );
});

test("15. Book annotations: strictly owner-only highlights and comment pins with validation", async () => {
  const aliceDb = testEnv.authenticatedContext(STUDENT_A, { email: "alice@example.com" }).firestore();
  const bobDb = testEnv.authenticatedContext(STUDENT_B, { email: "bob@example.com" }).firestore();
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID, { email: "teacher@example.com" }).firestore();
  const editorDb = testEnv.authenticatedContext(EDITOR_UID, { email: "editor@example.com" }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(STUDENT_A).set({
      name: "Alice Abebe",
      email: "alice@example.com",
      grade: 10,
      role: "student",
      onboardingComplete: true,
      consentVersion: "3.0",
      consentAcceptedAt: pastDate(5000),
      activeSubjectIds: ["english"],
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
    await adminDb.collection("users").doc(TEACHER_UID).set({
      name: "Teacher Tadesse",
      email: "teacher@example.com",
      grade: 10,
      role: "teacher",
      onboardingComplete: true,
      consentVersion: "3.0",
      consentAcceptedAt: pastDate(5000),
      activeSubjectIds: [],
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
    await adminDb.collection("users").doc(EDITOR_UID).set({
      name: "Editor Eleni",
      email: "editor@example.com",
      grade: 10,
      role: "editor",
      onboardingComplete: true,
      consentVersion: "3.0",
      consentAcceptedAt: pastDate(5000),
      activeSubjectIds: [],
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
    await adminDb.collection("teacherSummaries").doc(STUDENT_A).set({
      studentUid: STUDENT_A,
      name: "Alice Abebe",
      grade: 10,
      activeSubjectIds: ["english"],
      teacherIds: [TEACHER_UID],
      classIds: ["class_10a"],
      updatedAt: pastDate(5000),
    });
  });

  const aliceCol = aliceDb.collection("users").doc(STUDENT_A).collection("bookAnnotations");
  const validHighlight = {
    subjectId: "english",
    type: "highlight",
    pageNumber: 11,
    x: 0.1,
    y: 0.2,
    width: 0.5,
    height: 0.08,
    color: "yellow",
    text: "",
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  };
  const validComment = {
    subjectId: "english",
    type: "comment",
    pageNumber: 12,
    x: 0.4,
    y: 0.35,
    width: 0,
    height: 0,
    color: "blue",
    text: "Remember the difference between short and long vowels.",
    createdAt: pastDate(2000),
    updatedAt: pastDate(2000),
  };

  // Owner CAN create highlight and comment
  await assertSucceeds(aliceCol.doc("hl_1").set(validHighlight));
  await assertSucceeds(aliceCol.doc("cm_1").set(validComment));

  // Owner CAN read and list own annotations
  await assertSucceeds(aliceCol.doc("hl_1").get());
  await assertSucceeds(aliceCol.where("subjectId", "==", "english").get());

  // Owner CAN update text, color, updatedAt
  await assertSucceeds(
    aliceCol.doc("cm_1").update({
      text: "Updated note on vowel sounds.",
      color: "green",
      updatedAt: pastDate(1000),
    })
  );

  // Owner CANNOT mutate immutable fields (coordinates, pageNumber, type, subjectId, createdAt)
  await assertFails(aliceCol.doc("cm_1").update({ pageNumber: 15, updatedAt: pastDate(500) }));
  await assertFails(aliceCol.doc("cm_1").update({ x: 0.2, updatedAt: pastDate(500) }));
  await assertFails(aliceCol.doc("cm_1").update({ type: "highlight", updatedAt: pastDate(500) }));
  await assertFails(aliceCol.doc("cm_1").update({ subjectId: "physics", updatedAt: pastDate(500) }));
  await assertFails(aliceCol.doc("cm_1").update({ createdAt: pastDate(500), updatedAt: pastDate(500) }));

  // Other student, teacher, editor, and unauthenticated CANNOT read, list, create, update, or delete
  for (const db of [bobDb, teacherDb, editorDb, unauthDb]) {
    const otherCol = db.collection("users").doc(STUDENT_A).collection("bookAnnotations");
    await assertFails(otherCol.doc("hl_1").get());
    await assertFails(otherCol.get());
    await assertFails(otherCol.doc("evil_1").set(validHighlight));
    await assertFails(otherCol.doc("cm_1").update({ text: "Tampered", updatedAt: pastDate(500) }));
    await assertFails(otherCol.doc("hl_1").delete());
  }

  // Validation rejects out-of-range coordinates, invalid type/color/pageNumber, empty comment, >1000 chars
  await assertFails(aliceCol.doc("bad_bounds").set({ ...validHighlight, x: 0.7, width: 0.5 }));
  await assertFails(aliceCol.doc("bad_neg").set({ ...validHighlight, y: -0.1 }));
  await assertFails(aliceCol.doc("bad_type").set({ ...validHighlight, type: "drawing" }));
  await assertFails(aliceCol.doc("bad_color").set({ ...validHighlight, color: "purple" }));
  await assertFails(aliceCol.doc("bad_page_zero").set({ ...validHighlight, pageNumber: 0 }));
  await assertFails(aliceCol.doc("bad_page_big").set({ ...validHighlight, pageNumber: 5001 }));
  await assertFails(aliceCol.doc("bad_empty_comment").set({ ...validComment, text: "" }));
  await assertFails(aliceCol.doc("bad_long_comment").set({ ...validComment, text: "a".repeat(1001) }));

  // Owner CAN delete annotations
  await assertSucceeds(aliceCol.doc("hl_1").delete());
  await assertSucceeds(aliceCol.doc("cm_1").delete());
});



