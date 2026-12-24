# AGENTS.md — Build, Customize & Port Flekx with Any Coding Agent

This file gives coding agents (**Antigravity**, **Claude Code**, **OpenAI Codex**, **Cursor**, **Gemini CLI**, **GitHub Copilot**) exact instructions, file maps, version pins, and copy-pasteable prompts to:

1. **Compile and personalize Flekx as an Android APK** for any specific Android phone & wearable.
2. **Port Flekx natively to Apple iOS (iPhone + Apple Watch)** using this repository as the functional, mathematical, UI, and cloud-schema specification.

---

## 1. Repository Customization Map (Android)

When adapting Flekx for a specific user or device, modify only the targeted files below:

| What to Customize | File | Key Symbols / Details |
| --- | --- | --- |
| Package ID / App Name | `app/build.gradle.kts`, `app/src/main/res/values/strings.xml` | `applicationId`, `app_name` |
| Supported Android OS | `app/build.gradle.kts` | `minSdk` (default `34`; lower to `28`–`33` if needed, verify Health Connect availability check) |
| Units (`lb` vs `kg`) | `app/src/main/java/com/flekx/app/domain/model/Units.kt`, `data/preferences/UserPreferencesRepository.kt` | `WeightUnit`, default preference |
| Default Gym Split, Exercises & Macros | `app/src/main/java/com/flekx/app/data/local/FlekxDatabaseSeeder.kt` | `seedHouseOfGainzTemplates(...)`, `buildCoreExercises()`, `buildStapleFoods()`, default `NutritionTargetEntity`, `CoachMemoryEntity` |
| Wearable Step Source Filtering | `app/src/main/java/com/flekx/app/data/health/StepSourceResolver.kt`, `HealthConnectRepository.kt` | `computeWatchOnlyStepsByDate(...)`, `friendlySourceName(...)`, `SOURCE_AUTO` (watch-only) vs `SOURCE_MERGED` |
| Daily Step Goal | `app/src/main/java/com/flekx/app/data/preferences/UserPreferencesRepository.kt` | `dailyStepGoal` default (`10_000`) |
| Daily Push-Up Goal | `app/src/main/java/com/flekx/app/ui/today/TodayScreen.kt`, `ui/pushup/PushUpCounterViewModel.kt`, `domain/engine/HomeDashboardAnalytics.kt` | `goalReps = 100`, `goalSetsCount = 3`, `Spec("pushups", ...)` |
| Push-Up Rep Detection Thresholds | `app/src/main/java/com/flekx/app/domain/engine/PushUpCounterEngine.kt` | Elbow angle hysteresis & set-auto-bank timeout |
| AI Coach Model & Endpoint | `app/src/main/java/com/flekx/app/data/ai/GeminiInteractionsClient.kt` | `INTERACTIONS_URL`, `DEFAULT_MODEL` |
| Optional Firebase Project & DB ID | `firebase.json`, `.firebaserc`, `app/google-services.json`, `app/src/main/java/com/flekx/app/di/AppModule.kt` | `FirebaseFirestore.getInstance("flekx-db")` (`"(default)"` if using Standard edition) |
| OLED Color Palette | `app/src/main/java/com/flekx/app/ui/theme/Color.kt` | `OledBlack`, `Surface1..4`, `NeonLime`, `NeonCyan`, `MacroAmber`, `MacroCoral` |

---

## 2. Known Android Toolchain Gotchas (Do Not Break These!)

1. **JDK**: Use **JDK 17 or 21** (Android Studio's bundled `jbr` works cleanly).
2. **`compileSdk = 36` is required** by `androidx.health.connect:connect-client:1.1.0`. Do not downgrade `compileSdk` below 36.
3. **Keep `implementation("com.google.guava:guava:33.6.0-android")`** in `app/build.gradle.kts`. Firebase transitively pulls `listenablefuture:9999.0-empty-to-avoid-conflict-with-guava`, which masks CameraX's `ListenableFuture` unless Guava Android is explicitly declared.
4. **Version matrix is pinned intentionally**:
   - Gradle `8.14.4` · AGP `8.11.2` · Kotlin `2.2.20` · KSP `2.2.20-2.0.3`
   - Hilt `2.58` · Room `2.7.2` (schema v3 + `MIGRATION_2_3` + FTS4)
   - `firebase-bom:34.19.0` (do **not** jump to `firebase-bom:35+` without upgrading Kotlin/KSP/Hilt/AGP together).
5. **Conditional Google Services plugin**: `app/build.gradle.kts` only applies `com.google.gms.google-services` when `app/google-services.json` exists. Offline builds work out of the box with zero Firebase config; `FirebaseServices` gracefully exposes `null` `auth`/`db`.
6. **Never edit `firestore.rules` carelessly**: all data lives under `users/{uid}` with strict owner-only validation and range checks. If you add new synced fields or collections, update both `FirestoreMappers.kt` and `firestore.rules` together.
7. **Always verify before installing**:
   ```bash
   # macOS / Linux
   ./gradlew testDebugUnitTest assembleDebug --no-daemon

   # Windows PowerShell
   $env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
   $env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
   .\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
   ```

---

## 3. Copy-Paste Prompt 1 — Build & Customize Android APK for Your Device

Paste this into your coding agent inside the cloned `flekx` directory:

```text
You are helping me customize, build, and install Flekx (this Android repo) for my specific device.
First read AGENTS.md and README.md. Then ask me briefly for:
1. My Android phone model and OS version (so you can confirm/adjust minSdk in app/build.gradle.kts).
2. Preferred units (lb or kg), daily step goal, and daily push-up goal (default: 3 sets / 100 reps).
3. My wearable for steps (e.g., Pixel Watch, Galaxy Watch, Garmin, Fitbit, or phone-only) so you can configure StepSourceResolver.kt accordingly.
4. My workout split, gym equipment, and starting daily calorie/macro targets (to update FlekxDatabaseSeeder.kt).
5. Whether I want:
   - Offline-only APK (fastest, no Firebase setup needed), OR
   - Cloud sync with my own Firebase project (guide me to create google-services.json, .firebaserc, set supportEmail in firebase.json, and deploy firestore.rules).
6. Debug APK or signed release APK (if release, create a local gitignored keystore with keytool and configure signingConfigs cleanly without committing secrets).

After I answer:
- Apply the minimal edits needed (do NOT downgrade compileSdk below 36 or remove com.google.guava:guava:33.6.0-android).
- Keep all secrets (google-services.json, .firebaserc, *.jks, *.keystore, local.properties) untracked.
- Run `gradlew testDebugUnitTest assembleDebug --no-daemon` (or assembleRelease) and fix any issues until all tests pass.
- Report the exact APK path and install it onto my phone with `adb install -r` (or explain wireless debugging / file transfer if no device is attached).
```

---

## 4. Copy-Paste Prompt 2 — Port & Compile Native iOS App (iPhone + Apple Watch)

Paste this into your coding agent (on macOS with Xcode installed) inside the cloned `flekx` directory:

```text
Use this Android repository (Flekx) as the complete specification to create and compile a native SwiftUI iOS app (for iPhone + Apple Watch steps) in a new sibling directory `../flekx-ios`.

First inspect these exact source files to preserve all behavior, math, and design:
- UI & Colors: app/src/main/java/com/flekx/app/ui/theme/Color.kt, ui/today/TodayScreen.kt, DashboardPanels.kt, DashboardCharts.kt
- Analytics & Math: domain/engine/HomeDashboardAnalytics.kt, NutritionMath.kt, TrainingMath.kt, PushUpCounterEngine.kt, SnapshotAnalytics.kt
- Local Schema: data/local/FlekxDatabase.kt and data/local/entity/*.kt
- AI & Tools: data/ai/GeminiInteractionsClient.kt, FlekxAiService.kt, FlekxCoachToolRouter.kt
- Step Filtering: data/health/StepSourceResolver.kt
- Cloud Schema & Security: data/cloud/FirestoreMappers.kt and firestore.rules

Map each subsystem 1-to-1 to native Apple frameworks:
1. **UI**: SwiftUI (iOS 17+), OLED black `#0B0C0E`, cards `#15171A`/`#1C1F24`, accents `#D6FF3F` (lime) & `#38E8FF` (cyan), `.monospacedDigit()`, Swift Charts for weekly stacked macro bars, steps bars, push-ups bars, and EWMA weight trend curve. Include the 12-month × 4-weekly-dots consistency grid and the Home-screen Push-Ups card (keeping push-up logs out of the gym Workouts tab).
2. **Local Database**: SwiftData `@Model` classes matching Room v3 entities (`FoodItem`, `FoodLogEntry`, `NutritionTarget`, `Exercise`, `Program`, `WorkoutTemplate`, `WorkoutSession`, `LoggedSet`, `DailyMetrics`, `HabitLog`, `CoachMemory`, `CoachMessage`). Seed defaults cleanly on first launch.
3. **Steps (Apple Watch Only — No Double-Counting)**: Use HealthKit (`HKHealthStore`, `HKQuantityType(.stepCount)`). Filter `HKQuantitySample` records to isolate Apple Watch (`sample.device?.model` contains `"Watch"`, fallback to user-selected `HKSourceRevision`) so iPhone pedometer steps are never double-counted. Add a Source picker + manual step override matching Flekx.
4. **AI Push-Up Counter**: Build with `AVCaptureSession` + Apple Vision `VNDetectHumanBodyPoseRequest` using the exact elbow/shoulder angle hysteresis and auto-bank logic from `PushUpCounterEngine.kt`. Add `AVSpeechSynthesizer` for the `3 → 2 → 1 → Go!` voice countdown and loud per-rep/set-bank cues + haptics, video recording with `AVAssetWriter` (`PHPhotoLibrary` save), and a watermarked proof photo saved to Photos and logged to the Home Push-Up card. Include a `PhotosPicker` + `AVAssetImageGenerator` "From Video" analyzer.
5. **AI Coach & Food Scanner**: Implement `GeminiInteractionsClient` using `URLSession` calling `POST https://generativelanguage.googleapis.com/v1/interactions` with header `x-goog-api-key` (stored securely in iOS Keychain, entered in Settings). Support Markdown rendering and the same function-calling tool loop from `FlekxCoachToolRouter.kt`.
6. **Optional Cross-Platform Cloud Sync**: Add Firebase iOS SDK (`FirebaseAuth`, `FirebaseFirestore`) via SwiftPM pointing to the exact same `flekx-db` Firestore database and `users/{uid}` schema in `firestore.rules` (make it optional when `GoogleService-Info.plist` is absent so offline builds succeed immediately).
7. **Project & Signing**: Generate an Xcode project (e.g. via `xcodegen` or SwiftPM app target), configure `NSCameraUsageDescription`, `NSMicrophoneUsageDescription`, `NSPhotoLibraryAddUsageDescription`, `NSHealthShareUsageDescription`, and HealthKit capability. Ask me for my Bundle ID and Apple Team ID (free Personal Team works for 7-day sideloading to my own iPhone via USB, or paid Developer account for TestFlight).
8. **Verify**: Run unit tests (`xcodebuild test`) covering `NutritionMath`, `TrainingMath`, `PushUpCounterEngine`, `HomeDashboardAnalytics`, and watch-only step filtering, then build and install to my connected iPhone/simulator with `xcodebuild` / Xcode.
```

---

## 5. Android ↔ iOS Subsystem Reference

| Capability | Flekx Android | Native iOS Equivalent |
| --- | --- | --- |
| UI Framework | Jetpack Compose (M3 Expressive) | SwiftUI (iOS 17+) |
| Charts | Compose `Canvas` | Swift Charts + `Canvas` (wavy ring) |
| Local Persistence | Room `2.7.2` + DataStore | SwiftData + UserDefaults / Keychain |
| Watch-Only Steps | Health Connect `1.1.0` (`Device.TYPE_WATCH`) | HealthKit (`HKQuantitySample.device?.model`) |
| Live Pose & Recording | CameraX `1.5.2` + ML Kit Pose | `AVCaptureSession` + Vision `VNDetectHumanBodyPoseRequest` + `AVAssetWriter` |
| Voice Cues | Android `TextToSpeech` + `ToneGenerator` | `AVSpeechSynthesizer` + `AudioServicesPlaySystemSound` |
| Proof Photos / Videos | `MediaStore` (`Pictures/Flekx`, `Movies/Flekx`) | `PHPhotoLibrary` |
| AI Coach & Scanner | OkHttp → Gemini Interactions API (`v1`) | `URLSession` → Gemini Interactions API (`v1`) |
| Cloud Auth & DB | Firebase Auth + Firestore Enterprise (`flekx-db`) | Firebase iOS SDK (same `firestore.rules` & schema) |

---

## 6. Security & Hygiene Rules for Agents

- **Never commit** `local.properties`, `app/google-services.json`, `GoogleService-Info.plist`, `.firebaserc`, `*.jks`, `*.keystore`, `*.apk`, `*.aab`, or API keys.
- **Never hardcode** a Gemini API key in source code or `BuildConfig`. Always read user-supplied keys from secure device storage (DataStore/Keystore on Android, Keychain on iOS).
- Run `git diff --cached` before committing to confirm zero secrets or personal emails are staged.
