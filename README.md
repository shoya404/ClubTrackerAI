# ClubTrack AI

ClubTrack AI is an Android application for coordinating a college club. It brings event planning, participant registration, task tracking, and a member directory into one Jetpack Compose interface. The application uses Firebase Authentication for accounts and Cloud Firestore for shared live data. Its AI Event Planner uses Firebase AI Logic with a local fallback plan when generation is unavailable.

> **Implementation status:** Email/password authentication, profile creation, event and task workflows, directory screens, registration/cancellation repository operations, and the AI planner are present in the source. Registration operations are not currently connected to the Compose UI. Deployment and live Firebase behavior depend on configuring the Firebase project and publishing `firestore.rules`. No test or device result is implied by this documentation.

## Goals

- Give club organizers a central view of upcoming events and operational work.
- Let signed-in members browse events, register, and follow club activity.
- Keep member and organizer permissions enforced in Firestore rules as well as in the UI.
- Turn an event idea into a structured plan and optionally create its event/tasks.

## Features

| Feature | Current implementation |
| --- | --- |
| Account access | Firebase Email/Password sign-in and registration; Firebase Auth retains the session |
| Profile and directory | Firestore user profile and member document; searchable directory; organizer management controls |
| Dashboard | Live summaries and navigation to events, tasks, directory, and planner |
| Events | Organizer event creation, edit/delete, search/filter, and details; repository transaction methods and rules support registration/cancellation, but the current Compose screens do not expose these actions |
| Tasks | Live list, filters/search, create/edit, status changes, and organizer deletion |
| AI Event Planner | Firebase AI Logic (`gemini-2.5-flash`) structured plan generation; local fallback; create event and tasks from plan |
| UI states | Shared loading, error, and empty-state components where wired by screens |

The repository does not contain genuine runtime screenshots yet. Add screenshots captured from a configured app in `docs/screenshots/`; do not use mockups as runtime evidence.

## Technology

- Kotlin, Android SDK 35, minimum Android 8.0 (API 26)
- Jetpack Compose, Material 3, Navigation Compose
- ViewModel, StateFlow, Kotlin Coroutines and Flow
- Firebase Authentication, Cloud Firestore, Firebase AI Logic
- Room entities/DAOs and KSP are configured, but the live repository currently reads and writes Firebase; Room is not an active offline cache.
- Gradle Kotlin DSL and version catalog (`gradle/libs.versions.toml`)

## Architecture

The app is organized by feature and responsibility. `MainActivity` obtains app-scoped services from `ClubTrackApplication`, builds ViewModels, and starts the Compose navigation graph.

```mermaid
flowchart TD
  UI[Compose screens] --> VM[ViewModels and StateFlow]
  VM --> Repo[ClubRepository]
  VM --> Auth[AuthManager]
  Auth --> Repo
  Repo --> FirebaseAuth[Firebase Authentication]
  Repo --> Firestore[Cloud Firestore]
  Planner[AiPlannerEngine] --> FirebaseAI[Firebase AI Logic]
  Planner --> Fallback[Local plan fallback]
  VM --> Planner
```

See [Architecture](docs/ARCHITECTURE.md) for navigation and package responsibilities.

## Authentication and authorization

New public accounts receive the least-privilege `member` role. Authentication is handled by Firebase Auth; passwords are not stored in Firestore. The repository creates a `users/{uid}` profile and a `members/{uid}` directory record. An existing profile is loaded on sign-in. Privileged roles must be assigned through a trusted administrative process; never grant a role by editing a client-only value.

Firestore rules are in [`firestore.rules`](firestore.rules). They are security boundaries, not a substitute for Firebase Console setup. Review [Firebase setup](docs/FIREBASE_SETUP.md) and [database schema](docs/DATABASE_SCHEMA.md) before deployment.

## Project layout

```text
app/src/main/java/com/clubtrack/ai/
├── data/       # Firebase repository, auth, models, optional Room definitions, AI engine
├── ui/
│   ├── components/
│   ├── navigation/
│   ├── screens/
│   ├── theme/
│   └── viewmodels/
├── ClubTrackApplication.kt
└── MainActivity.kt
docs/           # Architecture, schema, Firebase setup, screenshots
release/        # Locally generated APKs, if produced
```

## Build and run

Requirements: Android Studio with Android SDK 35, JDK 17 or newer, and network access to resolve Gradle dependencies. The checked-out source intentionally excludes the developer-specific `local.properties` and Firebase config.

1. Create a Firebase project and register Android package `com.clubtrack.ai`.
2. Enable Email/Password in Firebase Authentication and create a Cloud Firestore database.
3. Add the Firebase Android configuration file as `app/google-services.json` locally. Keep it out of Git (the project `.gitignore` does this).
4. Configure and publish the root `firestore.rules` in Firebase Console. Set up any trusted organizer account through a secure administrative path.
5. Open the project in Android Studio or run:

   ```bash
   ./gradlew clean
   ./gradlew assembleDebug
   ./gradlew assembleRelease
   ./gradlew test
   ./gradlew connectedAndroidTest
   ```

`connectedAndroidTest` requires a connected device or running emulator. Firebase sign-in, Firestore, and remote AI calls require the corresponding Firebase services and network connectivity. The release build uses the existing Android Gradle configuration; it is not configured with a private release signing key.

Install a debug APK with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If a release artifact is generated, it belongs in `release/`. Confirm its package/version and signing state before distributing it. Release installation may require enabling installation from the chosen file manager.

## Screenshots

Put genuine device captures in `docs/screenshots/` and link them here. Capture login, registration, dashboard, event list/detail and registration, tasks, directory, and AI planner when those flows are available in the configured Firebase project. Do not include real member data, email addresses, or account details.

## Testing

The repository includes JVM unit tests in `app/src/test`. Android UI test dependencies and instrumentation setup are present. Execute the commands above in the target environment and record only the tasks that actually pass. Emulator tests and Firebase integration require a configured Android SDK/device and Firebase project.

## APK download

The locally produced `release/ClubTrackAI-1.0-unsigned.apk` is an unsigned release build. It is not installable as a normal signed distribution until you sign it with your own private release key. Do not commit the signing key or its passwords. Package ID is `com.clubtrack.ai`, version is `1.0` (code 1), and minimum Android version is API 26.

## Roadmap

- Add automated Firestore rules tests for member/organizer permission boundaries.
- Add UI instrumentation coverage for authentication and key workflows.
- Connect event registration and cancellation repository operations to the event detail UI.
- Add an intentional offline cache/synchronization strategy (Room definitions alone do not provide one today).
- Improve secure organizer provisioning and event registration policy validation.
- Add verified, privacy-safe screenshots after device review.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Please include reproducible verification details and keep Firebase credentials, personal data, build outputs, and local machine settings out of commits.

## License

No license file was present when this repository was reviewed. Add a license only after selecting the terms under which the project may be used.
