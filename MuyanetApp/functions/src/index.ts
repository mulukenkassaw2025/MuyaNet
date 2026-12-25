import { v2 as cloudinary } from "cloudinary";
import * as admin from "firebase-admin";
import { FieldPath, Timestamp, type QueryDocumentSnapshot } from "firebase-admin/firestore";
import { createHash } from "node:crypto";
import { defineSecret } from "firebase-functions/params";
import { HttpsError, onCall, onRequest } from "firebase-functions/v2/https";
import { onDocumentWritten } from "firebase-functions/v2/firestore";
import type { Request, Response } from "express";

admin.initializeApp();

const cloudinaryCloudName = defineSecret("CLOUDINARY_CLOUD_NAME");
const cloudinaryApiKey = defineSecret("CLOUDINARY_API_KEY");
const cloudinaryApiSecret = defineSecret("CLOUDINARY_API_SECRET");

const MAX_IMAGE_BYTES = 5 * 1024 * 1024;
const MAX_VERIFICATION_DOC_BYTES = 10 * 1024 * 1024;
const SIGNED_ACCESS_TTL_SECONDS = 300;

const IMAGE_MIME_TYPES = new Set([
  "image/jpeg",
  "image/png",
  "image/webp",
]);

const VERIFICATION_MIME_TYPES = new Set([
  "application/pdf",
  "image/jpeg",
  "image/png",
  "image/webp",
]);

const SAFE_ID_REGEX = /^[A-Za-z0-9_-]{1,128}$/;
const SAFE_FILE_ID_REGEX = /^[A-Za-z0-9._-]{1,128}$/;

type UploadPurpose = "PROFILE_PHOTO" | "PORTFOLIO_IMAGE" | "VERIFICATION_DOCUMENT";
type UserRole = "CUSTOMER" | "TECHNICIAN" | "ADMIN";
type AccountStatus = "PENDING" | "ACTIVE" | "SUSPENDED" | "DEACTIVATED";
type VerificationType = "IDENTITY" | "PROFESSIONAL";

const REQUIRED_TECHNICIAN_VERIFICATIONS: readonly VerificationType[] = [
  "IDENTITY",
  "PROFESSIONAL",
];

type NotificationType =
  | "ACCOUNT_APPROVAL"
  | "VERIFICATION_UPDATE"
  | "REVIEW_MODERATION"
  | "CUSTOMER_REVIEW"
  | "ADMIN_ALERT";

interface AuthenticatedCaller {
  uid: string;
  role: UserRole;
  accountStatus: AccountStatus;
}

class HttpError extends Error {
  constructor(public readonly status: number, message: string) {
    super(message);
  }
}

function hasCompleteTechnicianProfile(
  uid: string,
  data: Record<string, unknown>,
): boolean {
  const serviceArea = data.serviceArea;
  if (typeof serviceArea !== "object" || serviceArea === null) {
    return false;
  }
  const area = serviceArea as Record<string, unknown>;
  const hasTextList = (value: unknown): boolean => Array.isArray(value)
    && value.length > 0
    && value.every((item) => typeof item === "string" && item.trim().length > 0);
  const availabilityStatus = data.availabilityStatus;
  const workingHours = data.workingHours;
  const yearsExperience = data.yearsExperience;
  return data.uid === uid
    && typeof data.displayName === "string"
    && data.displayName.trim().length > 0
    && typeof data.biography === "string"
    && data.biography.trim().length > 0
    && hasTextList(data.serviceCategoryIds)
    && hasTextList(data.skills)
    && typeof area.city === "string"
    && area.city.trim().length > 0
    && typeof area.kebele === "string"
    && area.kebele.trim().length > 0
    && typeof data.phoneNumber === "string"
    && /^\+?[0-9]{7,20}$/.test(data.phoneNumber)
    && typeof yearsExperience === "number"
    && Number.isInteger(yearsExperience)
    && yearsExperience >= 0
    && typeof availabilityStatus === "string"
    && ["AVAILABLE", "BUSY", "OFF_DUTY"].includes(availabilityStatus)
    && Array.isArray(workingHours)
    && (availabilityStatus === "OFF_DUTY" || workingHours.length > 0);
}

function isAlreadyExistsError(error: unknown): boolean {
  return typeof error === "object"
    && error !== null
    && "code" in error
    && (error.code === 6 || error.code === "already-exists");
}

async function createNotification(
  recipientUid: string,
  eventId: string,
  title: string,
  message: string,
  type: NotificationType,
): Promise<void> {
  const notificationId = createHash("sha256")
    .update(`${eventId}:${recipientUid}`)
    .digest("hex");
  const reference = admin.firestore().collection("notifications").doc(notificationId);
  try {
    await reference.create({
      notificationId,
      recipientUid,
      title,
      message,
      type,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
      isRead: false,
      pushSentAt: null,
    });
  } catch (error) {
    if (!isAlreadyExistsError(error)) {
      throw error;
    }
  }
  const notification = await reference.get();
  if (notification.get("pushSentAt")) {
    return;
  }
  const sent = await sendPushNotification(recipientUid, {
    notificationId,
    title,
    body: message,
    type,
  });
  if (sent) {
    await reference.update({ pushSentAt: admin.firestore.FieldValue.serverTimestamp() });
  }
}

async function sendPushNotification(
  recipientUid: string,
  data: Record<string, string>,
): Promise<boolean> {
  const tokenCollection = admin.firestore()
    .collection("users")
    .doc(recipientUid)
    .collection("fcmTokens");
  const tokenSnapshots = await tokenCollection.get();
  const tokenDocuments = tokenSnapshots.docs.filter((document) => {
    const token = document.get("token");
    return typeof token === "string" && token.length > 0;
  });
  if (tokenDocuments.length === 0) {
    return false;
  }

  let delivered = false;
  for (let offset = 0; offset < tokenDocuments.length; offset += 500) {
    const batch = tokenDocuments.slice(offset, offset + 500);
    const response = await admin.messaging().sendEachForMulticast({
      tokens: batch.map((document) => document.get("token") as string),
      data,
      android: { priority: "high" },
    });
    delivered ||= response.successCount > 0;

    const staleTokenDeletes = batch.flatMap((document, index) => {
      const errorCode = response.responses[index]?.error?.code;
      return errorCode === "messaging/registration-token-not-registered" ||
        errorCode === "messaging/invalid-registration-token"
        ? [document.ref.delete()]
        : [];
    });
    await Promise.all(staleTokenDeletes);

    if (response.successCount === 0) {
      const retryableError = response.responses.find((item) =>
        item.error &&
        item.error.code !== "messaging/registration-token-not-registered" &&
        item.error.code !== "messaging/invalid-registration-token",
      )?.error;
      if (retryableError) {
        throw retryableError;
      }
    }
  }
  return delivered;
}

async function notifyActiveAdmins(
  eventId: string,
  title: string,
  message: string,
): Promise<void> {
  const admins = await admin.firestore()
    .collection("users")
    .where("role", "==", "ADMIN")
    .where("accountStatus", "==", "ACTIVE")
    .get();
  await Promise.all(admins.docs.map((document) =>
    createNotification(document.id, eventId, title, message, "ADMIN_ALERT"),
  ));
}

async function synchronizeTechnicianDiscoverability(uid: string): Promise<void> {
  const database = admin.firestore();
  const profileRef = database.collection("technicianProfiles").doc(uid);
  const userRef = database.collection("users").doc(uid);
  const verificationQuery = database.collection("verificationRequests")
    .where("technicianUid", "==", uid);

  await database.runTransaction(async (transaction) => {
    const [userSnapshot, profileSnapshot, verificationSnapshot] = await Promise.all([
      transaction.get(userRef),
      transaction.get(profileRef),
      transaction.get(verificationQuery),
    ]);
    if (!profileSnapshot.exists) {
      return;
    }

    const user = userSnapshot.data();
    const profile = (profileSnapshot.data() ?? {}) as Record<string, unknown>;
    const latestStatusByType = new Map<VerificationType, {
      status: string;
      submittedAtMillis: number;
    }>();
    for (const request of verificationSnapshot.docs) {
      const type = request.get("verificationType") as VerificationType | undefined;
      if (!type || !REQUIRED_TECHNICIAN_VERIFICATIONS.includes(type)) {
        continue;
      }
      const timestamp = request.get("submittedAt");
      if (!(timestamp instanceof Timestamp)) {
        continue;
      }
      const submittedAtMillis = timestamp.toMillis();
      const current = latestStatusByType.get(type);
      if (!current || submittedAtMillis >= current.submittedAtMillis) {
        latestStatusByType.set(type, {
          status: String(request.get("status") ?? ""),
          submittedAtMillis,
        });
      }
    }

    const isActiveTechnician = user?.role === "TECHNICIAN"
      && user?.accountStatus === "ACTIVE";
    const hasApprovedVerifications = REQUIRED_TECHNICIAN_VERIFICATIONS.every(
      (type) => latestStatusByType.get(type)?.status === "APPROVED",
    );
    const isDiscoverable = isActiveTechnician
      && hasCompleteTechnicianProfile(uid, profile)
      && hasApprovedVerifications;

    if (profile.isDiscoverable !== isDiscoverable) {
      transaction.update(profileRef, { isDiscoverable });
    }
  });
}

export const syncDirectoryEligibilityFromUser = onDocumentWritten(
  { document: "users/{uid}", retry: true },
  async (event) => synchronizeTechnicianDiscoverability(event.params.uid),
);

export const syncDirectoryEligibilityFromProfile = onDocumentWritten(
  { document: "technicianProfiles/{uid}", retry: true },
  async (event) => synchronizeTechnicianDiscoverability(event.params.uid),
);

export const syncDirectoryEligibilityFromVerification = onDocumentWritten(
  { document: "verificationRequests/{requestId}", retry: true },
  async (event) => {
    const verification = event.data?.after.data() ?? event.data?.before.data();
    const uid = verification?.technicianUid;
    if (typeof uid === "string" && uid.length > 0) {
      await synchronizeTechnicianDiscoverability(uid);
    }
  },
);

export const notifyUsersAboutRegistrationAndStatus = onDocumentWritten(
  { document: "users/{uid}", retry: true },
  async (event) => {
    const before = event.data?.before;
    const after = event.data?.after;
    if (!after?.exists) {
      return;
    }

    const user = after.data();
    if (!user) {
      return;
    }
    const displayName = typeof user.displayName === "string" && user.displayName.trim()
      ? user.displayName.trim()
      : "A user";
    if (!before?.exists) {
      if (user.role === "CUSTOMER" || user.role === "TECHNICIAN") {
        const roleLabel = user.role === "CUSTOMER" ? "customer" : "technician";
        await notifyActiveAdmins(
          event.id,
          `New ${roleLabel} registration`,
          `${displayName} registered as a ${roleLabel}.`,
        );
      }
      return;
    }

    const previousStatus = before.get("accountStatus");
    const newStatus = user.accountStatus;
    if (previousStatus === newStatus ||
      (user.role !== "CUSTOMER" && user.role !== "TECHNICIAN")
    ) {
      return;
    }

    const approved = newStatus === "ACTIVE";
    await createNotification(
      event.params.uid,
      event.id,
      approved ? "Account Approved" : "Account Status Updated",
      approved
        ? "Your account has been approved and is now active."
        : `An administrator changed your account status to ${String(newStatus).toLowerCase()}.`,
      "ACCOUNT_APPROVAL",
    );
  },
);

export const notifyUsersAboutVerificationChanges = onDocumentWritten(
  { document: "verificationRequests/{requestId}", retry: true },
  async (event) => {
    const before = event.data?.before;
    const after = event.data?.after;
    if (!after?.exists) {
      return;
    }
    const request = after.data();
    if (!request) {
      return;
    }
    if (!before?.exists && request.status === "PENDING") {
      const verificationType = typeof request.verificationType === "string"
        ? request.verificationType.toLowerCase()
        : "technician";
      await notifyActiveAdmins(
        event.id,
        "New Verification Request",
        `A technician submitted a ${verificationType} verification request.`,
      );
      return;
    }

    const previousStatus = before?.get("status");
    if (previousStatus !== "PENDING" ||
      (request.status !== "APPROVED" && request.status !== "REJECTED") ||
      typeof request.technicianUid !== "string"
    ) {
      return;
    }
    const approved = request.status === "APPROVED";
    const rejectionReason = typeof request.rejectionReason === "string"
      ? request.rejectionReason
      : "None provided";
    await createNotification(
      request.technicianUid,
      event.id,
      approved ? "Verification Approved" : "Verification Rejected",
      approved
        ? "Your verification submission has been approved."
        : `Your verification submission was rejected. Reason: ${rejectionReason}`,
      "VERIFICATION_UPDATE",
    );
  },
);

export const notifyUsersAboutCustomerReviews = onDocumentWritten(
  { document: "reviews/{reviewId}", retry: true },
  async (event) => {
    const before = event.data?.before;
    const after = event.data?.after;
    if (!after?.exists) {
      return;
    }
    const review = after.data();
    if (!review) {
      return;
    }
    const previousStatus = before?.get("moderationStatus");
    if (review.moderationStatus === "PENDING" &&
      (!before?.exists || previousStatus !== "PENDING")
    ) {
      await notifyActiveAdmins(
        event.id,
        "New Customer Review",
        "A customer submitted a review for a technician.",
      );
      return;
    }

    if (!before?.exists ||
      previousStatus !== "PENDING" ||
      (review.moderationStatus !== "APPROVED" && review.moderationStatus !== "REJECTED") ||
      typeof review.technicianUid !== "string"
    ) {
      return;
    }
    if (review.moderationStatus === "APPROVED") {
      const rating = typeof review.rating === "number" ? review.rating : null;
      await createNotification(
        review.technicianUid,
        event.id,
        "New Customer Review",
        rating === null
          ? "A customer review has been approved and published to your profile."
          : `A customer review (${rating}/5) has been approved and published to your profile.`,
        "CUSTOMER_REVIEW",
      );
    } else {
      await createNotification(
        review.technicianUid,
        event.id,
        "Review Rejected",
        "A customer review on your profile was rejected by an administrator.",
        "REVIEW_MODERATION",
      );
    }
  },
);

export const backfillTechnicianDirectoryEligibility = onCall(
  { region: "us-central1" },
  async (request) => {
    const uid = request.auth?.uid;
    if (!uid) {
      throw new HttpsError("unauthenticated", "Sign in as an administrator.");
    }
    const adminSnapshot = await admin.firestore().collection("users").doc(uid).get();
    if (adminSnapshot.get("role") !== "ADMIN" ||
      adminSnapshot.get("accountStatus") !== "ACTIVE"
    ) {
      throw new HttpsError("permission-denied", "An active administrator is required.");
    }

    const profiles = admin.firestore().collection("technicianProfiles");
    let cursor: QueryDocumentSnapshot | undefined;
    let processedProfiles = 0;
    while (true) {
      let query = profiles.orderBy(FieldPath.documentId()).limit(100);
      if (cursor) {
        query = query.startAfter(cursor);
      }
      const page = await query.get();
      if (page.empty) {
        break;
      }
      await Promise.all(
        page.docs.map((profile) => synchronizeTechnicianDiscoverability(profile.id)),
      );
      processedProfiles += page.size;
      cursor = page.docs[page.docs.length - 1];
      if (page.size < 100) {
        break;
      }
    }
    return { processedProfiles };
  },
);

export const syncAdminAccountEmails = onCall(
  { region: "us-central1" },
  async (request) => {
    const adminUid = request.auth?.uid;
    if (!adminUid) {
      throw new HttpsError("unauthenticated", "Sign in as an administrator.");
    }

    const database = admin.firestore();
    const adminSnapshot = await database.collection("users").doc(adminUid).get();
    if (adminSnapshot.get("role") !== "ADMIN" ||
      adminSnapshot.get("accountStatus") !== "ACTIVE"
    ) {
      throw new HttpsError("permission-denied", "An active administrator is required.");
    }

    const requestedUids: unknown = request.data?.uids;
    if (!Array.isArray(requestedUids) ||
      requestedUids.length < 1 ||
      requestedUids.length > 100 ||
      !requestedUids.every((uid) => typeof uid === "string" && SAFE_ID_REGEX.test(uid))
    ) {
      throw new HttpsError("invalid-argument", "Provide up to 100 valid account IDs.");
    }

    const uids = [...new Set(requestedUids as string[])];
    const accounts = await Promise.all(uids.map(async (uid) => {
      const accountRef = database.collection("users").doc(uid);
      const accountSnapshot = await accountRef.get();
      const role = accountSnapshot.get("role");
      if (!accountSnapshot.exists || (role !== "CUSTOMER" && role !== "TECHNICIAN")) {
        throw new HttpsError("not-found", "A requested customer or technician account was not found.");
      }

      const authUser = await admin.auth().getUser(uid);
      const email = authUser.email ?? null;
      if (accountSnapshot.get("email") !== email) {
        await accountRef.update({ email });
      }
      return { uid, email };
    }));

    return { accounts };
  },
);

export const getSignedVerificationDocumentUrl = onCall(
  {
    region: "us-central1",
    secrets: [cloudinaryCloudName, cloudinaryApiKey, cloudinaryApiSecret],
  },
  async (request) => {
    const uid = request.auth?.uid;
    if (!uid) {
      throw new HttpsError("unauthenticated", "Sign in to view verification documents.");
    }

    const userSnapshot = await admin.firestore().collection("users").doc(uid).get();
    const role = userSnapshot.get("role");
    const accountStatus = userSnapshot.get("accountStatus");
    if (
      !userSnapshot.exists ||
      (role !== "CUSTOMER" && role !== "TECHNICIAN" && role !== "ADMIN") ||
      (accountStatus !== "PENDING" &&
        accountStatus !== "ACTIVE" &&
        accountStatus !== "SUSPENDED" &&
        accountStatus !== "DEACTIVATED")
    ) {
      throw new HttpsError("permission-denied", "The account is not authorized.");
    }
    if (accountStatus === "SUSPENDED" || accountStatus === "DEACTIVATED") {
      throw new HttpsError("permission-denied", "This account is currently restricted.");
    }

    const body = (
      request.data && typeof request.data === "object"
        ? request.data
        : {}
    ) as Record<string, unknown>;
    try {
      return await handleGetSignedVerificationUrl(
        { uid, role, accountStatus },
        body,
      );
    } catch (error) {
      if (error instanceof HttpError) {
        const code = error.status === 400
          ? "invalid-argument"
          : error.status === 404
            ? "not-found"
            : error.status === 403
              ? "permission-denied"
              : "internal";
        throw new HttpsError(code, error.message);
      }
      throw error;
    }
  },
);

function getCloudinaryCredentials(): {
  cloudName: string;
  apiKey: string;
  apiSecret: string;
} {
  const cloudName = (cloudinaryCloudName.value() || process.env.CLOUDINARY_CLOUD_NAME || "").trim();
  const apiKey = (cloudinaryApiKey.value() || process.env.CLOUDINARY_API_KEY || "").trim();
  const apiSecret = (cloudinaryApiSecret.value() || process.env.CLOUDINARY_API_SECRET || "").trim();

  if (!cloudName || !apiKey || !apiSecret) {
    throw new HttpError(
      500,
      "Cloudinary backend secrets are not configured."
    );
  }

  cloudinary.config({
    cloud_name: cloudName,
    api_key: apiKey,
    api_secret: apiSecret,
    secure: true,
  });

  return { cloudName, apiKey, apiSecret };
}

async function authenticateCaller(req: Request): Promise<AuthenticatedCaller> {
  const authHeader = req.headers.authorization;
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    throw new HttpError(401, "Missing or invalid Authorization header.");
  }

  const idToken = authHeader.slice("Bearer ".length).trim();
  if (!idToken) {
    throw new HttpError(401, "Missing Firebase ID token.");
  }

  let decoded: admin.auth.DecodedIdToken;
  try {
    decoded = await admin.auth().verifyIdToken(idToken, true);
  } catch {
    throw new HttpError(401, "Invalid or expired Firebase ID token.");
  }

  const userSnap = await admin.firestore().collection("users").doc(decoded.uid).get();
  if (!userSnap.exists) {
    throw new HttpError(403, "User profile was not found.");
  }

  const data = userSnap.data() ?? {};
  const role = data.role as UserRole | undefined;
  const accountStatus = data.accountStatus as AccountStatus | undefined;

  if (!role || !accountStatus) {
    throw new HttpError(403, "User role or status is invalid.");
  }
  if (accountStatus === "SUSPENDED" || accountStatus === "DEACTIVATED") {
    throw new HttpError(403, "Your account is currently unavailable.");
  }

  return {
    uid: decoded.uid,
    role,
    accountStatus,
  };
}

function mimeToExtension(contentType: string): string {
  switch (contentType) {
    case "application/pdf":
      return "pdf";
    case "image/jpeg":
      return "jpg";
    case "image/png":
      return "png";
    case "image/webp":
      return "webp";
    default:
      throw new HttpError(400, "Unsupported content type.");
  }
}

async function handleSignUpload(
  caller: AuthenticatedCaller,
  body: Record<string, unknown>
): Promise<Record<string, unknown>> {
  const { cloudName, apiKey, apiSecret } = getCloudinaryCredentials();

  const purpose = body.purpose as UploadPurpose | undefined;
  const contentType = typeof body.contentType === "string" ? body.contentType.trim().toLowerCase() : "";
  const sizeBytes = typeof body.sizeBytes === "number" ? body.sizeBytes : -1;

  if (!purpose || !["PROFILE_PHOTO", "PORTFOLIO_IMAGE", "VERIFICATION_DOCUMENT"].includes(purpose)) {
    throw new HttpError(400, "Invalid upload purpose.");
  }

  const timestamp = Math.floor(Date.now() / 1000);
  let publicId: string;
  let resourceType: "image" | "raw" = "image";
  let deliveryType: "upload" | "private" = "upload";
  const paramsToSign: Record<string, string | number | boolean> = {
    timestamp,
  };

  if (purpose === "PROFILE_PHOTO") {
    if (!IMAGE_MIME_TYPES.has(contentType)) {
      throw new HttpError(400, "Profile photos must be JPEG, PNG, or WebP.");
    }
    if (!Number.isInteger(sizeBytes) || sizeBytes < 1 || sizeBytes > MAX_IMAGE_BYTES) {
      throw new HttpError(400, "Profile photos must be 5 MB or smaller.");
    }
    publicId = `profilePhotos/${caller.uid}/profile`;
    resourceType = "image";
    deliveryType = "upload";
    paramsToSign.public_id = publicId;
    paramsToSign.type = deliveryType;
    paramsToSign.overwrite = "true";
    paramsToSign.invalidate = "true";
    paramsToSign.allowed_formats = "jpg,png,webp";
  } else if (purpose === "PORTFOLIO_IMAGE") {
    if (caller.role !== "TECHNICIAN") {
      throw new HttpError(403, "Only technician accounts can upload portfolio images.");
    }
    if (!IMAGE_MIME_TYPES.has(contentType)) {
      throw new HttpError(400, "Portfolio images must be JPEG, PNG, or WebP.");
    }
    if (!Number.isInteger(sizeBytes) || sizeBytes < 1 || sizeBytes > MAX_IMAGE_BYTES) {
      throw new HttpError(400, "Portfolio images must be 5 MB or smaller.");
    }
    const imageId = typeof body.imageId === "string" ? body.imageId.trim() : "";
    if (!SAFE_ID_REGEX.test(imageId)) {
      throw new HttpError(400, "Invalid portfolio imageId.");
    }

    publicId = `technicianPortfolios/${caller.uid}/${imageId}`;
    resourceType = "image";
    deliveryType = "upload";
    paramsToSign.public_id = publicId;
    paramsToSign.type = deliveryType;
    paramsToSign.overwrite = "false";
    paramsToSign.allowed_formats = "jpg,png,webp";
  } else {
    if (caller.role !== "TECHNICIAN") {
      throw new HttpError(403, "Only technician accounts can upload verification documents.");
    }
    if (!VERIFICATION_MIME_TYPES.has(contentType)) {
      throw new HttpError(400, "Verification documents must be PDF, JPEG, PNG, or WebP.");
    }
    if (!Number.isInteger(sizeBytes) || sizeBytes < 1 || sizeBytes > MAX_VERIFICATION_DOC_BYTES) {
      throw new HttpError(400, "Verification documents must be 10 MB or smaller.");
    }
    const requestId = typeof body.requestId === "string" ? body.requestId.trim() : "";
    const fileId = typeof body.fileId === "string" ? body.fileId.trim() : "";
    if (!SAFE_ID_REGEX.test(requestId) || !SAFE_FILE_ID_REGEX.test(fileId) || fileId.includes("..")) {
      throw new HttpError(400, "Invalid verification requestId or fileId.");
    }

    const requestSnap = await admin.firestore().collection("verificationRequests").doc(requestId).get();
    if (requestSnap.exists) {
      throw new HttpError(409, "Verification request already exists.");
    }

    const baseId = fileId.replace(/\.(pdf|jpe?g|png|webp)$/i, "");
    resourceType = contentType === "application/pdf" ? "raw" : "image";
    publicId = resourceType === "raw"
      ? `verificationDocuments/${caller.uid}/${requestId}/${baseId}.pdf`
      : `verificationDocuments/${caller.uid}/${requestId}/${baseId}`;
    // Private delivery type ensures verification documents are never publicly accessible via raw URL.
    deliveryType = "private";
    paramsToSign.public_id = publicId;
    paramsToSign.type = deliveryType;
    paramsToSign.overwrite = "false";
    if (resourceType === "image") {
      paramsToSign.allowed_formats = "jpg,png,webp";
    }
  }

  const signature = cloudinary.utils.api_sign_request(paramsToSign, apiSecret);

  return {
    cloudName,
    apiKey,
    timestamp,
    signature,
    publicId,
    resourceType,
    deliveryType,
    uploadUrl: `https://api.cloudinary.com/v1_1/${cloudName}/${resourceType}/upload`,
    params: paramsToSign,
  };
}

async function handleDeleteAsset(
  caller: AuthenticatedCaller,
  body: Record<string, unknown>
): Promise<Record<string, unknown>> {
  getCloudinaryCredentials();

  const publicId = typeof body.publicId === "string" ? body.publicId.trim() : "";
  const resourceType = body.resourceType === "raw" ? "raw" : "image";
  const deliveryType = body.deliveryType === "private" ? "private" : "upload";

  if (!publicId || publicId.includes("..")) {
    throw new HttpError(400, "Invalid asset publicId.");
  }

  const portfolioPrefix = `technicianPortfolios/${caller.uid}/`;
  const verificationPrefix = `verificationDocuments/${caller.uid}/`;
  const profileId = `profilePhotos/${caller.uid}/profile`;

  let authorized = false;
  if (publicId === profileId) {
    authorized = true;
  } else if (caller.role === "TECHNICIAN" && publicId.startsWith(portfolioPrefix)) {
    const suffix = publicId.slice(portfolioPrefix.length);
    authorized = SAFE_ID_REGEX.test(suffix);
  } else if (caller.role === "TECHNICIAN" && publicId.startsWith(verificationPrefix)) {
    const rest = publicId.slice(verificationPrefix.length);
    const parts = rest.split("/");
    if (parts.length === 2 && SAFE_ID_REGEX.test(parts[0]) && SAFE_FILE_ID_REGEX.test(parts[1])) {
      const requestSnap = await admin.firestore().collection("verificationRequests").doc(parts[0]).get();
      authorized = !requestSnap.exists;
    }
  } else if (caller.role === "ADMIN" && caller.accountStatus === "ACTIVE") {
    authorized = true;
  }

  if (!authorized) {
    throw new HttpError(403, "You are not authorized to delete this asset.");
  }

  const result = await cloudinary.uploader.destroy(publicId, {
    resource_type: resourceType,
    type: deliveryType,
    invalidate: true,
  });

  return {
    result: result?.result ?? "ok",
  };
}

async function handleGetSignedVerificationUrl(
  caller: AuthenticatedCaller,
  body: Record<string, unknown>
): Promise<Record<string, unknown>> {
  getCloudinaryCredentials();

  const requestId = typeof body.requestId === "string" ? body.requestId.trim() : "";
  const storagePath = typeof body.storagePath === "string" ? body.storagePath.trim() : "";

  if (!SAFE_ID_REGEX.test(requestId) || !storagePath || storagePath.includes("..")) {
    throw new HttpError(400, "Invalid requestId or storagePath.");
  }

  const requestSnap = await admin.firestore().collection("verificationRequests").doc(requestId).get();
  if (!requestSnap.exists) {
    throw new HttpError(404, "Verification request not found.");
  }

  const requestData = requestSnap.data() ?? {};
  const isOwner = requestData.technicianUid === caller.uid;
  const isActiveAdmin = caller.role === "ADMIN" && caller.accountStatus === "ACTIVE";
  if (!isOwner && !isActiveAdmin) {
    throw new HttpError(403, "You are not authorized to access this verification document.");
  }

  const documentPaths = Array.isArray(requestData.documentPaths)
    ? (requestData.documentPaths as unknown[])
    : [];
  if (!documentPaths.includes(storagePath)) {
    throw new HttpError(404, "Document does not belong to this verification request.");
  }

  const documentMetadata = Array.isArray(requestData.documentMetadata)
    ? (requestData.documentMetadata as Array<Record<string, unknown>>)
    : [];
  const docMeta = documentMetadata.find((entry) => entry.storagePath === storagePath);
  const contentType = typeof docMeta?.contentType === "string" ? docMeta.contentType : "";
  const isPdf = contentType === "application/pdf" || storagePath.toLowerCase().endsWith(".pdf");
  const resourceType = isPdf ? "raw" : "image";
  const format = isPdf ? "" : (contentType ? mimeToExtension(contentType) : "");
  const expiresAtSeconds = Math.floor(Date.now() / 1000) + SIGNED_ACCESS_TTL_SECONDS;

  const signedUrl = cloudinary.utils.private_download_url(storagePath, format, {
    resource_type: resourceType,
    type: "private",
    expires_at: expiresAtSeconds,
  });

  return {
    signedUrl,
    expiresAtMillis: expiresAtSeconds * 1000,
  };
}

export const cloudinaryApi = onRequest(
  {
    region: "us-central1",
    secrets: [cloudinaryCloudName, cloudinaryApiKey, cloudinaryApiSecret],
  },
  async (req: Request, res: Response) => {
    try {
      if (req.method !== "POST") {
        res.status(405).json({ error: "Method not allowed." });
        return;
      }

      const caller = await authenticateCaller(req);
      const body = (req.body && typeof req.body === "object" ? req.body : {}) as Record<string, unknown>;
      const path = (req.path || "/").replace(/\/+$/, "") || "/";

      let payload: Record<string, unknown>;
      if (path === "/sign-upload") {
        payload = await handleSignUpload(caller, body);
      } else if (path === "/delete-asset") {
        payload = await handleDeleteAsset(caller, body);
      } else if (path === "/signed-verification-url") {
        payload = await handleGetSignedVerificationUrl(caller, body);
      } else {
        throw new HttpError(404, `Unknown route: ${path}`);
      }

      res.status(200).json(payload);
    } catch (error) {
      if (error instanceof HttpError) {
        res.status(error.status).json({ error: error.message });
        return;
      }
      console.error("Unhandled cloudinaryApi error:", error);
      res.status(500).json({ error: "Internal server error." });
    }
  }
);
