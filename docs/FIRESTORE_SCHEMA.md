# MuyaNet Firestore schema

**Status: Draft for team review.** This document proposes the initial Firestore
collections and field contract. It has not yet been reviewed or approved by the
team.

The schema follows the project proposal's discovery-directory scope: customers
find technicians and contact them directly. The initial version does not store
service bookings, appointments, or payments.

## Conventions

- Use plural, lower-camel-case collection names: `users`,
  `technicianProfiles`, `serviceCategories`.
- Use lower-camel-case field names.
- Use Firebase Authentication UIDs as document IDs for user-owned records.
- Store relationships as document ID strings, not nested copies of another
  document.
- Store dates as Firestore `Timestamp` values in UTC. Names ending in `At`
  represent timestamps.
- Store enum values as uppercase strings matching the Kotlin enum names.
- Use `null` or omit optional fields; do not use empty strings to mean missing.
- Keep verification document paths (`public_id`) and metadata in Firestore,
  never document bytes. Verification assets use private Cloudinary delivery and
  short-lived, authenticated signed URLs for viewing.

## Collections

| Collection | Document ID | Purpose |
| --- | --- | --- |
| `users` | Firebase Auth UID | Shared account and role data for customers, technicians, and admins. |
| `customerProfiles` | Same UID as `users` | Optional customer-specific data. |
| `technicianProfiles` | Same UID as `users` | Public professional directory profile. |
| `serviceCategories` | Stable category ID | Categories used to classify and find technicians. |
| `verificationRequests` | Firestore-generated ID | Technician identity/professional verification submissions and decisions. |
| `reviews` | Firestore-generated ID | Customer-submitted ratings and feedback. |
| `favorites` | `{customerUid}_{technicianUid}` | A customer's saved technician; deterministic ID prevents duplicate pairs. |
| `complaints` | Firestore-generated ID | Customer reports requiring administrative review. |

No separate `adminProfiles` collection is proposed. An admin has a `users`
document with role `ADMIN`; add a profile collection only if admins acquire
product-specific profile fields.

## Document fields

### `users/{uid}`

One document per Firebase Authentication account. The document ID and `uid`
field must match.

| Field | Firestore type | Required | Meaning |
| --- | --- | --- | --- |
| `uid` | string | Yes | Firebase Authentication UID. |
| `displayName` | string | Yes | Name shown in the app. |
| `role` | string enum | Yes | `CUSTOMER`, `TECHNICIAN`, or `ADMIN`. |
| `accountStatus` | string enum | Yes | `PENDING`, `ACTIVE`, `SUSPENDED`, or `DEACTIVATED`. |
| `phoneNumber` | string | Yes for public registration | Contact number, preferably normalized to E.164. |
| `city` | string | Yes for public registration | Account holder's city. |
| `address` | string | Yes for public registration | Customer address or technician service address; private to the account holder and admins. |
| `email` | string | No | Email mirrored from Firebase Authentication; readable by the owner and active admins. |
| `photoUrl` | string | No | Profile image URL, if available. |
| `createdAt` | Timestamp | Yes | Account creation time. |
| `updatedAt` | Timestamp | Yes | Last account update time. |

For technicians, the account phone number remains owner/admin-readable here and
is also copied to `technicianProfiles/{uid}.phoneNumber` as the technician's
public contact number.

Public clients may create only their own `CUSTOMER` or `TECHNICIAN` account
profiles under the corresponding role/status constraints in
`MuyanetApp/firestore.rules`. Active admins may update their own display name,
phone number, and profile photo, and may change customer or technician
`accountStatus` values through the restricted account-management rules. Admins
cannot modify their own role, account status, or email fields in Firestore.
Password resets are handled by Firebase Authentication.

The `syncAdminAccountEmails` callable mirrors missing email addresses from
Firebase Authentication into legacy user documents. Admin roles must be
provisioned by a trusted operation. Clients must not be allowed to promote
themselves to `ADMIN`. Authorization must also be enforced by Firebase Security
Rules and, where appropriate, trusted server-side claims; hiding admin UI is
not authorization.

### `customerProfiles/{uid}`

Optional customer-specific record, with the same document ID as
`users/{uid}`.

| Field | Firestore type | Required | Meaning |
| --- | --- | --- | --- |
| `uid` | string | Yes | Owner's Firebase Authentication UID. |
| `defaultAddress` | string | No | Only collect if a concrete feature needs it. The MVP has no booking flow, so this should normally be omitted. |

Reviews, favorites, and complaints refer to the customer through `customerUid`
or `reporterUid`; they do not duplicate this profile.

### `technicianProfiles/{uid}`

One document per technician, with the same document ID as `users/{uid}`.
Fields used for public discovery must not include private verification
documents or reviewer-only notes.

| Field | Firestore type | Required | Meaning |
| --- | --- | --- | --- |
| `uid` | string | Yes | Owner's Firebase Authentication UID. |
| `displayName` | string | Yes | Technician's public professional name; copied from the account name on profile save. |
| `photoUrl` | string or null | Yes | Public profile-photo URL when one is set; otherwise `null`. |
| `biography` | string | No | Public professional introduction. |
| `serviceCategoryIds` | array of strings | Yes | IDs of documents in `serviceCategories`. |
| `skills` | array of strings | Yes | Technician-maintained professional skills; each entry is a non-empty skill name. |
| `yearsExperience` | integer | No | Non-negative years of experience. |
| `qualifications` | array of strings | No | Publicly displayable qualifications; do not put ID-document data here. |
| `serviceArea` | map | Yes | `{city: string, kebele: string}`; use only the location precision needed for discovery. |
| `phoneNumber` | string | Yes | Technician's public contact number, kept in sync with `users.phoneNumber`. |
| `telegramUsername` | string | No | Public Telegram username without the leading `@`. |
| `availabilityStatus` | string enum | Yes | `AVAILABLE`, `BUSY`, or `OFF_DUTY`; newly registered technicians default to `OFF_DUTY`. Customer discovery filters and sorts profiles using this field. |
| `workingHours` | array of maps | Yes | Each entry: `{dayOfWeek: string, startLocalTime: string, endLocalTime: string}`. Days use uppercase weekday names and times use 24-hour `HH:mm` local time. Available or Busy technicians must have at least one valid working day; Off Duty technicians may have an empty list. |
| `isDiscoverable` | boolean | Server-managed | True only when the technician profile is complete, the account status is `ACTIVE`, and the latest Identity and Professional verification requests are both `APPROVED`. Clients cannot set or change this field. |
| `createdAt` | Timestamp | Yes | Profile creation time. |
| `updatedAt` | Timestamp | Yes | Last profile update time. |

The technician dashboard derives its average rating and review count from
approved `reviews`. These aggregate values are not stored in the technician
profile or accepted from client writes.

### `favorites/{customerUid}_{technicianUid}`

One deterministic document per customer-technician pair prevents duplicate
favorites.

| Field | Firestore type | Required | Meaning |
| --- | --- | --- | --- |
| `customerUid` | string | Yes | UID of the active customer who saved the technician. |
| `technicianUid` | string | Yes | UID of the discoverable technician. |
| `createdAt` | Timestamp | Yes | Time the favorite was created. |

Customers may read and delete only their own favorites. Creating duplicates is
idempotent; favorite records cannot be updated. Customer favorites list the
saved technician UIDs and fetch profiles only while those technicians remain
discoverable.

### `technicianProfiles/{uid}/portfolioImages/{imageId}`

One metadata document per portfolio image. Store the image asset at
`technicianPortfolios/{uid}/{imageId}` in Cloudinary via an unsigned upload preset.

| Field | Firestore type | Required | Meaning |
| --- | --- | --- | --- |
| `imageId` | string | Yes | Same as the Firestore document ID. |
| `storagePath` | string | Yes | Technician-owned Cloudinary `public_id` (`technicianPortfolios/{uid}/{imageId}`). |
| `downloadUrl` | string | Yes | Cloudinary `secure_url` (`https://res.cloudinary.com/.../image/upload/...`) used by authenticated profile viewers. |
| `contentType` | string enum | Yes | `image/jpeg`, `image/png`, or `image/webp`. |
| `sizeBytes` | integer | Yes | File size, greater than zero and at most 5 MiB. |
| `createdAt` | Timestamp | Yes | Upload time. |

Only the owning technician may create or delete portfolio metadata in Firestore.
Authenticated users may read portfolio metadata and images through technician
profiles. The Cloudinary unsigned preset and Firestore rules enforce allowed
Cloudinary URL format, content types, and size limits.

### `serviceCategories/{categoryId}`

Categories are maintained by admins. Use stable, readable IDs such as
`electrician` or `appliance-repair`.

| Field | Firestore type | Required | Meaning |
| --- | --- | --- | --- |
| `categoryName` | string | Yes | Default-language category name. |
| `categoryNameAm` | string | No | Amharic category name. |
| `description` | string | No | Short category description. |
| `iconName` | string | No | Optional icon identifier used by the app. |
| `status` | string enum | Yes | `ACTIVE` or `INACTIVE`. |
| `createdAt` | Timestamp | Yes | Creation time. |
| `updatedAt` | Timestamp | Yes | Last update time. |

To populate a new project with starter categories, run
`npm run seed:categories -- --project YOUR_FIREBASE_PROJECT_ID` from
`MuyanetApp/functions` using Firebase Admin Application Default Credentials.
The seeder creates missing documents only and leaves existing categories
unchanged. Starter IDs include `plumbing`, `electrical`, `carpentry`,
`cleaning`, `painting`, `hvac`, `appliance-repair`, `masonry`, `automotive`,
`it`, `security`, and `gardening`.

Active categories are returned to customers and may be added to new technician
profiles. Deactivating a category hides it from new selections without deleting
the category document or removing its ID from existing technician profiles.
Technicians may retain or remove a previously selected inactive category when
editing their profile, but cannot add it to a profile that did not already use
it. Administrators may create, edit, activate, and deactivate categories;
category documents are not deleted so existing profile references remain
intact.

### `verificationRequests/{requestId}`

Create a new document for each submission; do not overwrite prior decisions.
Only the owning technician and authorized admins may access request details.

| Field | Firestore type | Required | Meaning |
| --- | --- | --- | --- |
| `requestId` | string | Yes | Same as the Firestore document ID. |
| `technicianUid` | string | Yes | UID of the technician being verified. |
| `verificationType` | string enum | Yes | `IDENTITY` or `PROFESSIONAL`. |
| `documentPaths` | array of strings | Yes | Private Cloudinary `public_id` paths for submitted evidence. |
| `documentMetadata` | array of maps | Yes | Per-document `fileName`, `contentType`, `sizeBytes`, and `storagePath`; paths must match `documentPaths`. |
| `status` | string enum | Yes | `PENDING`, `APPROVED`, or `REJECTED`. |
| `submittedAt` | Timestamp | Yes | Submission time. |
| `reviewedByUid` | string | No | Admin UID that made the decision. |
| `reviewedAt` | Timestamp | No | Decision time. |
| `rejectionReason` | string | No | User-facing explanation when rejected. |

Store evidence under a private Cloudinary `public_id` such as
`verificationDocuments/{technicianUid}/{requestId}/{fileId}`. The
`getSignedVerificationDocumentUrl` callable checks the authenticated account
and request ownership/admin access before returning a short-lived URL.
Verification status is derived from the latest request for each verification
type; no request means `NOT_SUBMITTED`. Technicians can create only `PENDING`
requests and cannot update or delete submitted requests. Active administrators
may review only pending requests, recording their UID and review timestamp.
Rejections require a non-empty reason of at most 1,000 characters; approvals
clear the rejection reason. Resubmission creates a new request, preserving the
previous decision and its evidence.

### `reviews/{reviewId}`

Reviews are community feedback, not verified proof of a transaction. The
customer must attest that they received service; the app must not describe
that attestation as an independently verified booking.

| Field | Firestore type | Required | Meaning |
| --- | --- | --- | --- |
| `customerUid` | string | Yes | UID of the customer who wrote the review. |
| `technicianUid` | string | Yes | UID of the reviewed technician. |
| `customerAttestedService` | boolean | Yes | Customer confirms they received service. |
| `rating` | integer | Yes | Overall score from 1 to 5. |
| `qualityOfWork` | integer | No | Score from 1 to 5. |
| `punctuality` | integer | No | Score from 1 to 5. |
| `priceFairness` | integer | No | Score from 1 to 5. |
| `comment` | string | No | Optional written feedback, limited to 1,000 characters. |
| `moderationStatus` | string enum | Yes | `PENDING`, `APPROVED`, or `REJECTED`. |
| `createdAt` | Timestamp | Yes | Submission time. |
| `updatedAt` | Timestamp | Yes | Last moderation/edit time. |
| `reviewedByUid` | string | No | Admin UID that made the latest moderation decision. |
| `reviewedAt` | Timestamp | No | Time of the latest moderation decision. |

The implementation limits reviews to one per customer-technician pair using
`{customerUid}_{technicianUid}` as the document ID. Customers may edit or delete
their review; each edit returns it to `PENDING` moderation. Customers must
attest that they received service, but this is not independently verified.
Only approved reviews are visible to other customers or included in technician
rating averages. Administrators may approve or reject pending reviews.

### `favorites/{customerUid}_{technicianUid}`

One document per customer-technician pair.

| Field | Firestore type | Required | Meaning |
| --- | --- | --- | --- |
| `customerUid` | string | Yes | UID of the customer who saved the technician. |
| `technicianUid` | string | Yes | UID of the saved technician. |
| `createdAt` | Timestamp | Yes | Time the favorite was created. |

### `complaints/{complaintId}`

| Field | Firestore type | Required | Meaning |
| --- | --- | --- | --- |
| `reporterUid` | string | Yes | UID of the customer who submitted the complaint. |
| `technicianUid` | string | Yes | UID of the technician being reported. |
| `reviewId` | string | No | Related review ID, if the complaint concerns a review. |
| `complaintType` | string enum | Yes | `PROFILE`, `REVIEW`, `CONDUCT`, or `OTHER`. |
| `description` | string | Yes | Customer-provided explanation. |
| `status` | string enum | Yes | `OPEN`, `UNDER_REVIEW`, `RESOLVED`, or `DISMISSED`. |
| `submittedAt` | Timestamp | Yes | Submission time. |
| `resolvedAt` | Timestamp | No | Resolution time. |
| `handledByUid` | string | No | Admin UID that handled the complaint. |

## Relationships

```text
Firebase Authentication UID
  └── users/{uid}
       ├── customerProfiles/{uid}     (CUSTOMER only; optional)
       └── technicianProfiles/{uid}   (TECHNICIAN only)

technicianProfiles/{uid}.serviceCategoryIds[]
  └── serviceCategories/{categoryId}

verificationRequests/{requestId}.technicianUid
  └── technicianProfiles/{uid}

reviews/{reviewId}.customerUid
  └── users/{uid} (role CUSTOMER)
reviews/{reviewId}.technicianUid
  └── technicianProfiles/{uid}

favorites/{customerUid}_{technicianUid}
  ├── customerUid   └── users/{uid}
  └── technicianUid └── technicianProfiles/{uid}

complaints/{complaintId}.reporterUid
  └── users/{uid} (role CUSTOMER)
complaints/{complaintId}.technicianUid
  └── technicianProfiles/{uid}
```

Documents store IDs rather than Firestore `DocumentReference` values so the
same identifiers work in Kotlin models, serialized data, and queries. A
technician has exactly one `users` document and one `technicianProfiles`
document. An admin has a `users` document and no profile document in this
proposal.

## Access and privacy requirements

- Customers may read technician profiles only when `isDiscoverable` is true,
  active categories, and approved reviews. They may create their own favorites,
  reviews, and complaints, but may not approve or moderate them.
- Technicians may edit their own permitted public profile fields and submit
  verification requests. They may read their own verification status and
  feedback; they cannot read another technician's private evidence or dashboard
  data.
- Only authorized admins may change roles/account status, manage categories,
  decide verification requests, moderate reviews, or resolve complaints.
- Do not allow clients to directly write derived technician ratings or
  verification decision fields.
- Restrict unsigned Cloudinary upload presets by allowed formats and maximum
  file sizes, and enforce Firestore ownership rules on metadata documents.
  Unsigned verification uploads do not provide private access control.
- Avoid collecting a customer's address or precise location unless a feature
  requires it. The initial product scope does not include booking a technician.

These are schema-level requirements; they must be enforced by Firestore and
Storage Security Rules, not only by app UI checks. Cloud Functions maintain
`technicianProfiles/{uid}.isDiscoverable` when account, profile, or verification
data changes. After deploying the function, an active administrator must invoke
`backfillTechnicianDirectoryEligibility` once to initialize existing profiles.

## Team review checklist

The following decisions need explicit team agreement before treating this
schema as approved:

- Confirm these collection names and whether customer profiles need a separate
  collection.
- Confirm if a customer address is needed at all.
- Confirm service-area precision and whether a technician can serve multiple
  city/Kebele areas.
- Confirm whether reviews are limited to one per customer-technician pair and
  whether customers must attest to having received service.
- Confirm verification types, status transitions, evidence retention, and who
  can read reviewer notes.
- Confirm the admin provisioning approach and the role/account-status write
  permissions.

## Current implementation alignment

The Kotlin models currently define `User`, `CustomerProfile`, and
`TechnicianProfile`, and `UserFirestoreMapper` maps those models. The technician
profile mapper stores `serviceArea` as a map containing `city` and `kebele`,
and stores working schedules as weekday/time maps. The profile screen and
Firestore rules validate availability status and working-hour entries. Cloud
Functions maintain the server-managed discovery flag; the customer directory
pages discoverable profiles and derives displayed ratings from approved
reviews. Customer reviews use deterministic customer-technician IDs; edits
return them to moderation, and active admins moderate them from the account
screen. Customers save technicians in deterministic `favorites` documents,
which are shared across Explore and the Favorites tab. Other proposed
collections and fields in this document may not yet be implemented.
