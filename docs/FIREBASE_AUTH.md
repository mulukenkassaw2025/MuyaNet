# Firebase Authentication setup

MuyaNet uses one Firebase Authentication account and one shared
`users/{uid}` Firestore document for Customer, Technician, and Admin accounts.
All application features should use `AuthRepository` and observe its
`authState`; feature modules must not create their own Firebase sign-in flows.

## Firebase project setup

1. In Firebase Console, register the Android app with application ID
   `com.muyanet.app` and place its `google-services.json` in `MuyanetApp/app/`.
2. Enable **Email/Password** in Authentication > Sign-in method.
3. Create the Cloud Firestore database.
4. From `MuyanetApp/`, deploy the rules with `firebase deploy --only firestore:rules`.

Public registration is limited to `CUSTOMER` and `TECHNICIAN`. Customer
accounts are created as `ACTIVE`; technician accounts are created as `PENDING`
until the approval workflow activates them. Passwords are handled only by
Firebase Authentication and are never written to Firestore.
Sign-in and password resets use email and password. Phone number is collected
as contact information; Firebase's phone authentication flow (SMS
verification) is not enabled by this implementation.

## Admin provisioning

There is deliberately no public Admin registration. Provision Admin users from
a trusted environment using the Firebase Admin SDK (or Firebase Console):

1. Create the email/password account in Firebase Authentication.
2. Using the Admin SDK, create `users/{uid}` with the same `uid`, a non-empty
   `displayName`, `role: "ADMIN"`, `accountStatus: "ACTIVE"`, and Firestore
   Timestamp values for `createdAt` and `updatedAt`.

Do not grant Admin by accepting a client-supplied role. Firestore rules deny
client-created Admin profiles and prevent users from changing their own role
or account status. Admin SDK operations bypass Firestore rules and must remain
in a controlled, server-side process.

The committed Firestore rules currently protect `users` and deny access to
other collections by default. Add narrowly scoped rules for a feature's
collections before enabling that feature; never rely on navigation checks as
the only authorization boundary.
