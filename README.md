# MoveAndTrack

An Android fitness and nutrition tracking app built with Kotlin, Firebase Auth, and Cloud Firestore.

## Prerequisites

- Android Studio (Hedgehog or newer)
- JDK 11+
- A Firebase project with **Authentication** (Google Sign-In) and **Firestore** enabled
- The `google-services.json` file placed in the `app/` directory

## Running the app

1. Clone or unzip the project and open it in Android Studio.
2. Place your `google-services.json` in `app/`.
3. Connect a device or start an emulator (API 22+).
4. Run the app via **Run > Run 'app'**, or from the terminal:

```bash
./gradlew installDebug
```

## Building an APK

```bash
./gradlew assembleDebug    # debug APK
./gradlew assembleRelease  # release APK
```

Output is in `app/build/outputs/apk/`.

## Notes

- Authentication requires a Google account.
- All data is stored in Firestore under the signed-in user's UID — no local database.
