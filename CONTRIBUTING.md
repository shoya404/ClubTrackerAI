# Contributing

## Getting started

1. Install Android Studio, Android SDK 35, and JDK 17 or newer.
2. Clone or download the repository and configure a Firebase project as described in [Firebase setup](docs/FIREBASE_SETUP.md).
3. Keep `local.properties`, `app/google-services.json`, signing files, and personal data local.
4. Build and run the relevant checks before proposing changes:

   ```bash
   ./gradlew assembleDebug
   ./gradlew test
   ```

   For UI changes, run `./gradlew connectedAndroidTest` on an emulator/device when available.

## Change guidelines

- Keep UI state in ViewModels and Firebase access in the repository/auth layer.
- Maintain consistency among Kotlin serialization/mapping, Firestore paths, and security rules.
- Treat Firestore rules as required security controls; never loosen a rule just to make a client operation pass.
- Public account creation must remain least privilege. Use trusted server-side provisioning for organizer roles.
- Do not describe the Room definitions as offline functionality unless the active data path is implemented.
- Keep changes focused, use clear names, remove unused imports, and avoid unrelated dependency changes.
- Do not add screenshots unless captured from the running app; remove personal details before sharing.

## Pull request checklist

- Explain the behavior change and any Firestore schema/rule impact.
- Include actual build/test commands and results, including environment limitations.
- Check that no credentials, personal data, local paths, IDE caches, or build outputs were added.
- Update the relevant documentation when workflows or data paths change.
