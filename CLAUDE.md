# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build Commands

```bash
./gradlew assembleDebug          # Build debug APK
./gradlew assembleRelease        # Build release APK
./gradlew test                   # Run unit tests
./gradlew connectedAndroidTest   # Run instrumentation tests (requires device/emulator)
./gradlew lint                   # Run lint analysis
./gradlew installDebug           # Build and install debug APK on connected device
./gradlew clean                  # Clean build outputs
```

## Architecture

Single-module Android app (`com.example.moveandtrack`) for fitness/nutrition tracking. **View-based UI** (no Jetpack Compose), **ViewBinding** enabled, targeting API 24–36.

**Backend**: Firebase Auth (Google Sign-In) + Cloud Firestore. No local Room database — all persistence goes through Firestore directly.

**Key architectural patterns**:
- Fragment-based navigation driven by a `BottomNavigationView` inside `MainActivity`. Fragments switch via `supportFragmentManager.commit()` (no Jetpack Navigation component).
- Partial MVVM: `FoodLogViewModel` + `FoodLogRepository` exist for food log state, but most screens still make Firebase calls directly from Activities/Fragments.
- No dependency injection framework — Firebase is instantiated directly wherever needed.
- Async operations use callbacks (not Coroutines or Flow).

**Package layout**:
- `ui/` — Activities, Fragments, custom views (`MacroRingView`)
- `model/` — Data classes, `FoodLogViewModel`, `FoodLogRepository`, RecyclerView adapters; also contains some Activities that belong to the food feature (`FoodSearchActivity`, `CreateAlimentActivity`)
- `data/model/` — Firestore-mapped data classes (`Food`, `Meal`, `DayLog`, `UserProfile`, `Workout`)
- `data/repository/` — Repository classes

**Firestore schema**:
```
users/{uid}/
  profile/          ← calorie/macro targets
  foodLogs/{date}/  ← DayLog objects (meals list)
  journal/{yyyy-MM-dd}/
    breakfast, lunch, dinner  ← arrays of Food items

foods/              ← global food database
custom_aliments/    ← user-created foods
```

**Food tracking flow**: HomeFragment loads targets from user profile → "Add Food" button starts `FoodSearchActivity` via Intent → result returned via `onActivityResult` (deprecated API still in use) → food saved to `journal/{date}/{meal}` in Firestore → macros recalculated client-side → `MacroRingView` updated.

**Authentication flow**: `SplashActivity` checks `FirebaseAuth.currentUser` → routes to `AuthActivity` (Google Sign-In) or `MainActivity`.

## Key Libraries

- Firebase Auth + Firestore (BOM-managed)
- Google Play Services Auth 21.0.0
- Material Design 1.12.0
- AndroidX Fragment KTX 1.6.0, Activity 1.12.2
- JUnit 4, Espresso 3.7.0

Dependencies are managed via the version catalog at `gradle/libs.versions.toml`.
