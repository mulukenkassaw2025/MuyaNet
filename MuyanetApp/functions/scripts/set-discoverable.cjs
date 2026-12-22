/**
 * One-time migration: sets isDiscoverable based on account status.
 * - technicianProfiles where users.accountStatus == ACTIVE  → isDiscoverable: true
 * - technicianProfiles where users.accountStatus != ACTIVE  → isDiscoverable: false
 *
 * Usage:
 *   npm run migrate:discoverable -- --project YOUR_PROJECT_ID
 */

const { applicationDefault, initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");

function getProjectId() {
  const idx = process.argv.indexOf("--project");
  const id = idx >= 0 ? process.argv[idx + 1] : undefined;
  if (!id || id.startsWith("--")) {
    throw new Error(
      "Usage: npm run migrate:discoverable -- --project YOUR_PROJECT_ID"
    );
  }
  return id;
}

async function run() {
  const app = initializeApp({
    credential: applicationDefault(),
    projectId: getProjectId(),
  });
  const db = getFirestore(app);

  const profiles = await db.collection("technicianProfiles").get();
  console.log(`Found ${profiles.size} technician profile(s).`);

  let setTrue = 0;
  let setFalse = 0;
  let skipped = 0;

  for (const profileDoc of profiles.docs) {
    const uid = profileDoc.id;
    const userDoc = await db.collection("users").doc(uid).get();
    if (!userDoc.exists) {
      console.log(`  ? No users/${uid} document found, skipping.`);
      skipped++;
      continue;
    }

    const accountStatus = userDoc.data().accountStatus;
    const shouldBeDiscoverable = accountStatus === "ACTIVE";
    const currentDiscoverable = profileDoc.data().isDiscoverable;

    if (currentDiscoverable === shouldBeDiscoverable) {
      skipped++;
      continue;
    }

    await profileDoc.ref.update({ isDiscoverable: shouldBeDiscoverable });
    if (shouldBeDiscoverable) {
      console.log(`  ✓ SET discoverable=true  : ${uid} (status: ${accountStatus})`);
      setTrue++;
    } else {
      console.log(`  — SET discoverable=false : ${uid} (status: ${accountStatus})`);
      setFalse++;
    }
  }

  console.log(
    `\nDone. discoverable=true: ${setTrue}, discoverable=false: ${setFalse}, skipped: ${skipped}`
  );
  await app.delete();
}

run().catch((err) => {
  console.error("Migration failed:", err);
  process.exitCode = 1;
});
