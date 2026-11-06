# ENIGMA Owner Dashboard Android app

A standalone Android app project for the ENIGMA owner dashboard. It does not modify or deploy the ENIGMA website.

## Build remotely with GitHub Actions

1. Create a **private** GitHub repository named `enigma-owner-dashboard-android`.
2. Upload the contents of this project ZIP to the repository root (not the ZIP file itself).
3. Open the repository's **Actions** tab and allow workflows if GitHub asks.
4. Run **Build ENIGMA Owner Dashboard APK** using **Run workflow** (or push to `main`/`master`).
5. Open the completed workflow run, find **Artifacts**, and download `enigma-owner-dashboard-apk`.
6. Extract the artifact ZIP and install `app-debug.apk` on your Android phone. Android may ask you to allow installs from the browser/file manager you used.

## Firebase configuration

The app uses the public Firebase project API key for Firebase Authentication REST sign-in, then sends the Firebase ID token to the callable HTTPS functions. It does not contain a service-account key or private server credential, and does not require `google-services.json` or a Firebase Android app registration.

The app signs in with Firebase Authentication, then calls `getOwnerDashboardAccess`. The backend must already have the callable functions deployed in `us-central1`, and your account must already be listed in `enigmaAdmins/{uid}`. Installing the APK does not grant owner access.

## Important notes

- This workflow creates a **debug-signed APK** for private testing. It is installable, but it is not a release-signed Play Store package.
- No Firebase Hosting deployment, Cloud Functions deployment, Firestore rules change, or production website edit is performed.
- The summary function currently reports the number of user profile documents under `activeUsers`; the app labels this accurately as registered user profiles. Its `totalMoola` value is currently a placeholder and is shown as not calculated when it is zero.
- Before using financial or lockdown controls, confirm that callable function argument names and backend behavior match the current production implementation.
- The first version intentionally keeps the dashboard simple and vertically scrollable. The launcher currently uses Android's default icon; custom TradePost-matching ENIGMA artwork can be added as a separate asset update.
