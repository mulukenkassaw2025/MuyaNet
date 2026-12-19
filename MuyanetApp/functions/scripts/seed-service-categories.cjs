const { applicationDefault, initializeApp } = require("firebase-admin/app");
const { FieldValue, getFirestore } = require("firebase-admin/firestore");

const categories = [
  {
    id: "plumbing",
    categoryName: "Plumbing",
    description: "Water pipes, drains, sinks, and plumbing repairs.",
    iconName: "plumbing",
  },
  {
    id: "electrical",
    categoryName: "Electrical",
    description: "Electrical wiring, lighting, and power repairs.",
    iconName: "electrical",
  },
  {
    id: "carpentry",
    categoryName: "Carpentry",
    description: "Woodwork, furniture, cabinets, and joinery.",
    iconName: "carpentry",
  },
  {
    id: "cleaning",
    categoryName: "Home Cleaning",
    description: "Home cleaning and housekeeping services.",
    iconName: "cleaning",
  },
  {
    id: "painting",
    categoryName: "Painting",
    description: "Interior, exterior, and decorative painting.",
    iconName: "painting",
  },
  {
    id: "hvac",
    categoryName: "HVAC and Refrigeration",
    description: "Air conditioning, heating, ventilation, and refrigeration.",
    iconName: "hvac",
  },
  {
    id: "appliance-repair",
    categoryName: "Appliance Repair",
    description: "Repair and maintenance for household appliances.",
    iconName: "appliance",
  },
  {
    id: "masonry",
    categoryName: "Masonry and Tiling",
    description: "Brickwork, concrete, roofing, and tile installation.",
    iconName: "masonry",
  },
  {
    id: "automotive",
    categoryName: "Automotive Repair",
    description: "Vehicle maintenance and mechanical repairs.",
    iconName: "automotive",
  },
  {
    id: "it",
    categoryName: "Computer and Network Support",
    description: "Computer, phone, Wi-Fi, and network support.",
    iconName: "it",
  },
  {
    id: "security",
    categoryName: "Security and Locksmith Services",
    description: "Locks, gates, alarms, and security cameras.",
    iconName: "security",
  },
  {
    id: "gardening",
    categoryName: "Gardening and Landscaping",
    description: "Garden care, lawn maintenance, and landscaping.",
    iconName: "gardening",
  },
];

function getProjectId() {
  const projectFlagIndex = process.argv.indexOf("--project");
  const projectId = projectFlagIndex >= 0
    ? process.argv[projectFlagIndex + 1]
    : undefined;

  if (!projectId || projectId.startsWith("--")) {
    throw new Error(
      "Pass the Firebase project explicitly: npm run seed:categories -- --project YOUR_PROJECT_ID",
    );
  }

  return projectId;
}

async function seedServiceCategories() {
  const app = initializeApp({
    credential: applicationDefault(),
    projectId: getProjectId(),
  });
  const firestore = getFirestore(app);

  try {
    const result = await firestore.runTransaction(async (transaction) => {
      const entries = [];
      for (const category of categories) {
        const reference = firestore.collection("serviceCategories").doc(category.id);
        const snapshot = await transaction.get(reference);
        entries.push({ category, reference, exists: snapshot.exists });
      }

      let created = 0;
      let alreadyPresent = 0;

      for (const { category, reference, exists } of entries) {
        if (exists) {
          alreadyPresent += 1;
          continue;
        }

        transaction.create(reference, {
          categoryName: category.categoryName,
          description: category.description,
          iconName: category.iconName,
          status: "ACTIVE",
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        });
        created += 1;
      }

      return { created, alreadyPresent };
    });

    console.log(
      `Service category seed complete: created ${result.created}, left ${result.alreadyPresent} existing documents unchanged.`,
    );
  } finally {
    await app.delete();
  }
}

seedServiceCategories().catch((error) => {
  console.error("Could not seed service categories:", error);
  process.exitCode = 1;
});
