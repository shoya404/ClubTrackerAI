# Firebase setup

## Configure a project

1. Create or select a Firebase project you control.
2. Register an Android app with application ID `com.clubtrack.ai`.
3. Download that project's `google-services.json` to `app/google-services.json` on the local machine. This project ignores the file, so it is not included in commits. Avoid sharing it with unrelated projects and restrict the associated API key to the required Android app/APIs in Google Cloud where practical.
4. In Firebase Authentication, enable Email/Password.
5. Create a Cloud Firestore database in the region appropriate for the app's users.
6. Publish the repository's `firestore.rules` through the Firebase Console or Firebase CLI after reviewing and testing them.
7. If using the remote planner, enable/configure Firebase AI Logic and the Google AI backend for the Firebase project, review applicable quotas and data handling, and confirm the model is available for that project. The app falls back to a locally assembled plan if remote generation fails.

## Account roles

Public sign-up can only create a standard `member`. Organizer/admin assignment must use a trusted Firebase Admin SDK or other protected server-side process. Never give the Android client service-account credentials or embed an administrative secret. Ensure a profile document's role is provisioned consistently with the directory role when required.

## Rules deployment

The root `firestore.rules` is the source rule file. User profile reads are limited to the account owner; the separate member directory has its own visibility rules. Registration creation/cancellation must be paired atomically with a registration-count update, and the rules cap counts at the event capacity. Before production, run emulator-based positive and negative checks for self-registration, profile access, role changes, event management, registration/cancellation/count changes, task assignment updates, and participant visibility. Rules changes are not active until deployed to the Firebase project.

The repository does not include Firebase CLI project aliases or deployment credentials. Do not place Firebase tokens or service-account JSON in this repository.

## Local configuration and public repositories

`app/google-services.json` contains project identifiers and a client API key. The key is not equivalent to a server secret, but it identifies and configures access to a specific Firebase project and must have appropriate API restrictions and Firebase rules. The file is ignored for local configuration. `local.properties` contains an SDK path and must also stay local. Keep signing keys, passwords, OAuth client secrets, service-account keys, and personal user data out of source control.

For builds, install Android SDK 35 and JDK 17+, set the local Android SDK path through Android Studio or `local.properties`, and add the Firebase config described above before invoking Gradle.
