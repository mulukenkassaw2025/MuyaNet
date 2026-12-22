const { applicationDefault, initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { FieldValue, getFirestore } = require("firebase-admin/firestore");

function readFlag(name) {
  const flagIndex = process.argv.indexOf(name);
  const value = flagIndex >= 0 ? process.argv[flagIndex + 1] : undefined;
  return value && !value.startsWith("--") ? value : undefined;
}

function readArguments() {
  const projectId = readFlag("--project");
  if (!projectId) {
    throw new Error(
      "Pass the Firebase project explicitly: npm run seed:admin -- --project YOUR_PROJECT_ID --email admin@example.com",
    );
  }

  const email = readFlag("--email");
  const displayName = readFlag("--display-name") || "MuyaNet Admin";
  const password =
    readFlag("--password") || process.env.MUYANET_ADMIN_PASSWORD || undefined;

  if (password && password.length < 6) {
    throw new Error("The admin password must be at least 6 characters long.");
  }

  if (!email) {
    throw new Error(
      "Pass the admin email explicitly: npm run seed:admin -- --project YOUR_PROJECT_ID --email admin@example.com",
    );
  }

  return { projectId, email, displayName, password };
}

async function ensureAuthUser(auth, email, displayName, password) {
  try {
    const created = await auth.createUser({ email, displayName, password });
    console.log(`Created Firebase Auth user ${created.uid} for ${email}.`);
    return created.uid;
  } catch (error) {
    if (error.code !== "auth/email-already-exists") {
      throw error;
    }
  }

  const existing = await auth.getUserByEmail(email);
  if (password) {
    await auth.updateUser(existing.uid, { password });
    console.log(`Updated the password for existing auth user ${existing.uid}.`);
  }
  return existing.uid;
}

async function seedAdmin() {
  const { projectId, email, displayName, password } = readArguments();

  const app = initializeApp({
    credential: applicationDefault(),
    projectId,
  });
  const auth = getAuth(app);
  const firestore = getFirestore(app);

  try {
    const uid = await ensureAuthUser(auth, email, displayName, password);
    const userReference = firestore.collection("users").doc(uid);

    await firestore.runTransaction(async (transaction) => {
      const snapshot = await transaction.get(userReference);
      if (snapshot.exists) {
        throw new Error(
          `users/${uid} already exists. Review it in the Firebase Console before re-running the admin seed.`,
        );
      }

      transaction.create(userReference, {
        uid,
        displayName,
        role: "ADMIN",
        accountStatus: "ACTIVE",
        email,
        phoneNumber: null,
        city: null,
        address: null,
        photoUrl: null,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
    });

    console.log(`Admin seed complete: users/${uid} created with role ADMIN.`);
    console.log(`Sign in the app with ${email} and the password you provided.`);
  } finally {
    await app.delete();
  }
}

seedAdmin().catch((error) => {
  console.error("Could not seed the admin user:", error);
  process.exitCode = 1;
});
