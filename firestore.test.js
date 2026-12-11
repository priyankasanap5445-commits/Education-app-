const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_priyanka_uid";
const ADMIN_EMAIL = "priyankasanap5445@gmail.com";
const STUDENT_ALICE_UID = "student_alice_uid";
const STUDENT_BOB_UID = "student_bob_uid";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
}

function studentContext(uid = STUDENT_ALICE_UID, email = "student@example.com") {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  });
}

function validVideoPayload(authorId = ADMIN_UID, now = new Date(Date.now() - 2000)) {
  return {
    title: "Chapter 1: Knowing Our Numbers",
    description: "Learn place value, Indian and international number systems for Class 6 Maths.",
    subject: "MATHEMATICS",
    chapterNumber: 1,
    mediaType: "VIDEO",
    mediaUrl: "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
    durationMinutes: 18,
    grade: "CLASS_6",
    published: true,
    authorId,
    authorName: "Class 6 Admin",
    createdAt: now,
    updatedAt: now,
  };
}

function validPhotoPayload(authorId = ADMIN_UID, now = new Date(Date.now() - 2000)) {
  return {
    title: "Photosynthesis Diagram Notes",
    description: "Labeled diagram showing how plants prepare food using sunlight.",
    subject: "SCIENCE",
    chapterNumber: 4,
    mediaType: "PHOTO",
    mediaUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/",
    grade: "CLASS_6",
    published: true,
    authorId,
    authorName: "Class 6 Admin",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user: cannot read or write lessons or user profiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb
      .collection("lessons")
      .where("grade", "==", "CLASS_6")
      .where("published", "==", true)
      .get()
  );
  await assertFails(
    unauthDb.collection("lessons").doc("lesson_1").set(validVideoPayload())
  );
  await assertFails(unauthDb.collection("users").doc(STUDENT_ALICE_UID).get());
});

test("Verified Admin: can create, partial-update, and delete VIDEO and PHOTO lessons", async () => {
  const adminDb = adminContext().firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    adminDb.collection("lessons").doc("lesson_video_1").set(validVideoPayload(ADMIN_UID, created))
  );
  await assertSucceeds(
    adminDb.collection("lessons").doc("lesson_photo_1").set(validPhotoPayload(ADMIN_UID, created))
  );

  await assertSucceeds(
    adminDb.collection("lessons").doc("lesson_video_1").update({
      title: "Chapter 1: Knowing Our Numbers (Updated)",
      durationMinutes: 22,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId `id` injection or immutable field mutation
  await assertFails(
    adminDb.collection("lessons").doc("lesson_bad_id").set({
      ...validVideoPayload(ADMIN_UID, created),
      id: "lesson_bad_id",
    })
  );
  await assertFails(
    adminDb.collection("lessons").doc("lesson_video_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    adminDb.collection("lessons").doc("lesson_future").set(
      validPhotoPayload(ADMIN_UID, new Date(Date.now() + 60000))
    )
  );

  await assertSucceeds(adminDb.collection("lessons").doc("lesson_photo_1").delete());
});

test("Student and Spoofed Admin: can read published Class 6 lessons, CANNOT create, update, or delete", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("lessons").doc("lesson_1").set(validVideoPayload());
  });

  const aliceDb = studentContext(STUDENT_ALICE_UID, "alice@gmail.com").firestore();
  const spoofDb = spoofedAdminContext().firestore();

  // Filtered query matching Kotlin repository succeeds
  await assertSucceeds(
    aliceDb
      .collection("lessons")
      .where("grade", "==", "CLASS_6")
      .where("published", "==", true)
      .get()
  );
  await assertSucceeds(aliceDb.collection("lessons").doc("lesson_1").get());

  // Unfiltered list query by student fails
  await assertFails(aliceDb.collection("lessons").get());

  // Student write attempts fail
  await assertFails(
    aliceDb.collection("lessons").doc("student_upload").set(validPhotoPayload(STUDENT_ALICE_UID))
  );
  await assertFails(
    aliceDb.collection("lessons").doc("lesson_1").update({
      title: "Hacked Title",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("lessons").doc("lesson_1").delete());

  // Email spoofing (email_verified: false) fails all admin writes
  await assertFails(
    spoofDb.collection("lessons").doc("spoof_upload").set(validPhotoPayload("spoof_uid"))
  );
  await assertFails(
    spoofDb.collection("lessons").doc("lesson_1").delete()
  );
});

test("User profile & progress: owner-isolated and blocks role escalation", async () => {
  const aliceDb = studentContext(STUDENT_ALICE_UID, "alice@gmail.com").firestore();
  const bobDb = studentContext(STUDENT_BOB_UID, "bob@gmail.com").firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(STUDENT_ALICE_UID).set({
      userId: STUDENT_ALICE_UID,
      displayName: "Alice",
      role: "STUDENT",
      grade: "CLASS_6",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student cannot escalate to ADMIN
  await assertFails(
    aliceDb.collection("users").doc(STUDENT_ALICE_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Student can manage own progress subcollection
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(STUDENT_ALICE_UID)
      .collection("progress")
      .doc("lesson_1")
      .set({
        lessonId: "lesson_1",
        completed: true,
        bookmarked: true,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Empty progress list succeeds for owner
  await assertSucceeds(
    bobDb.collection("users").doc(STUDENT_BOB_UID).collection("progress").get()
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(STUDENT_ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(STUDENT_ALICE_UID).collection("progress").get()
  );
});
