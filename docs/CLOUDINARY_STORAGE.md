# Cloudinary File Storage Setup (Firebase Spark Plan)

MuyaNet uses **Cloudinary unsigned upload presets** for file uploads while keeping **Firebase Authentication**, **Cloud Firestore**, and **Firebase Cloud Messaging** unchanged on the Firebase Spark plan (no Cloud Functions or external signing backend required).

## Architecture

- **Android client**: [`CloudinaryStorageService.kt`](../MuyanetApp/app/src/main/java/com/muyanet/app/data/remote/CloudinaryStorageService.kt)
  - Validates MIME type, magic bytes, and size limits locally before uploading.
  - Uploads directly to Cloudinary (`https://api.cloudinary.com/v1_1/<cloudName>/<resourceType>/upload`) using purpose-specific **unsigned upload presets** configured via `local.properties` / `BuildConfig`.
  - Never stores or uses the Cloudinary API Secret in the Android app.
  - Supports temporary asset cleanup (`POST /v1_1/<cloudName>/delete_by_token`) within 10 minutes of upload when presets return a `delete_token` (used when Firestore metadata writes fail or are cancelled).

## Security Note on Verification Documents

> **Important:** Unsigned Cloudinary uploads use Cloudinary's standard `upload` delivery type and **do not provide private access control**. Anyone who knows or guesses a verification asset URL can read it. True private delivery (`type="private"` with short-lived signed download URLs) requires a trusted server-side signing backend with your Cloudinary API Secret.

## Required Cloudinary Unsigned Upload Presets

Create **three restricted unsigned upload presets** in the Cloudinary Console (**Settings -> Upload -> Upload presets -> Add upload preset**):

| Purpose | `local.properties` Key | Signing Mode | Asset Folder / Prefix | Allowed Formats | Max File Size | Public ID & Cleanup Settings |
| --- | --- | --- | --- | --- | --- | --- |
| Profile photos | `CLOUDINARY_PROFILE_UPLOAD_PRESET` | **Unsigned** | `profilePhotos` | `jpg, png, webp` | `5 MB` (`5242880`) | **Use filename or externally defined Public ID**: ON, **Overwrite**: OFF, **Return delete token**: ON |
| Portfolio images | `CLOUDINARY_PORTFOLIO_UPLOAD_PRESET` | **Unsigned** | `technicianPortfolios` | `jpg, png, webp` | `5 MB` (`5242880`) | **Use filename or externally defined Public ID**: ON, **Unique filename**: OFF, **Overwrite**: OFF, **Return delete token**: ON |
| Verification documents | `CLOUDINARY_VERIFICATION_UPLOAD_PRESET` | **Unsigned** | `verificationDocuments` | `pdf, jpg, png, webp` | `10 MB` (`10485760`) | **Use filename or externally defined Public ID**: ON, **Unique filename**: OFF, **Overwrite**: OFF, **Return delete token**: ON |

> **Important Cloudinary Dynamic Folder setting:** Keep **"Use asset folder as public ID prefix"** **disabled** (or leave the preset folder empty), because the Android client already sends the full scoped `public_id` (`profilePhotos/{uid}/profile-...`, `technicianPortfolios/{uid}/{imageId}`, `verificationDocuments/{uid}/{requestId}/{fileId}`) required by `firestore.rules`.

## Local Configuration

Add your Cloudinary cloud name and unsigned preset names to `MuyanetApp/local.properties` (git-ignored; never add `CLOUDINARY_API_SECRET`):

```properties
CLOUDINARY_CLOUD_NAME=your_cloud_name
CLOUDINARY_PROFILE_UPLOAD_PRESET=your_profile_unsigned_preset
CLOUDINARY_PORTFOLIO_UPLOAD_PRESET=your_portfolio_unsigned_preset
CLOUDINARY_VERIFICATION_UPLOAD_PRESET=your_verification_unsigned_preset
```

Then sync Gradle and rebuild the app so `BuildConfig` picks up the values.

## Deletion & Replacement Behavior

- **Profile photo replacement**: Each upload generates a unique `public_id` under `profilePhotos/{uid}/profile-<uuid>` (because unsigned uploads cannot overwrite existing public IDs) and updates `users/{uid}.photoUrl` and `technicianProfiles/{uid}.photoUrl`.
- **Upload failure rollback**: If saving metadata to Firestore fails right after upload, `TechnicianRepository` cleans up the newly uploaded Cloudinary asset via `delete_by_token` (when enabled on the preset).
- **Portfolio image deletion**: Deleting an older portfolio photo removes its Firestore document from `technicianProfiles/{uid}/portfolioImages/{imageId}` (unsigned clients cannot call Cloudinary's signed `destroy` API after the 10-minute `delete_token` window expires).
