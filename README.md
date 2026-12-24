# Flekx

**Flekx** is an AI-powered, OLED-native personal fitness app built with Jetpack Compose (Material 3 Expressive). It tightly integrates a MacroFactor-style nutrition tracker, adaptive EWMA weight & TDEE analytics, watch-only Health Connect step syncing, a home-screen push-up tracker with on-device AI pose counting, a Strong/Trainerize-style gym workout logger, and a Gemini Interactions API AI Coach.

The codebase is intentionally clean, local-first, and ready for anyone to **build and customize for their own Android phone — or port natively to iPhone + Apple Watch — using their favorite coding agent**.

> **Build or port with a coding agent?** Open this repo in Antigravity, Claude Code, Codex, Cursor, Gemini CLI, or Copilot and see [**AGENTS.md**](AGENTS.md) for copy-pasteable prompts (Android device customization **and** full native iOS/SwiftUI + HealthKit + Apple Vision porting guide).

---

## Screenshots

| Home Dashboard | Home Push-Ups & Habits | 12-Month Weight Consistency |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home-dashboard.png" alt="Flekx Home Dashboard" width="240" /> | <img src="docs/screenshots/home-activity.png" alt="Flekx Home Push-Ups and Habits" width="240" /> | <img src="docs/screenshots/home-habits-weight.png" alt="Flekx 12-Month Weight Consistency" width="240" /> |

| Nutrition Tracker | 4-Day Split Workouts | AI Coach & Memory |
| :---: | :---: | :---: |
| <img src="docs/screenshots/nutrition.png" alt="Flekx Nutrition Tracker" width="240" /> | <img src="docs/screenshots/workouts.png" alt="Flekx 4-Day Split Workouts" width="240" /> | <img src="docs/screenshots/coach.png" alt="Flekx AI Coach and Memory" width="240" /> |

---

## Features

- **Material 3 Expressive OLED Home Dashboard (`TodayScreen`)**
  - Wavy calorie ring with **Eaten / Left** toggle, macro progress bars, and 7-day morphing pill strip.
  - **AI Coach** live daily brief + weekly stacked macro bar chart.
  - **Insights 2×2 tiles**: adaptive expenditure (TDEE) + sparkline, 7-day energy balance, all-targets-met adherence, and EWMA trend rate.
  - **Steps & Activity (Watch-Only Health Connect)**: filters hardware watch/band step records directly (no phone pedometer double-counting), with Source picker, Disconnect/Reconnect, and manual step editing.
  - **Push-Ups Tracker (Home Log + AI Counter)**: dedicated Home card for your daily goal (default `3 sets · 100 reps`) with `+ Log` manual 3-set entry, **AI Counter** launcher, weekly bar chart, and timestamped log entries with delete support. Push-up logs stay cleanly separated from your gym split on the Workouts tab.
  - **Habits Tracker**: persisted Room v3 `habit_logs` combining automatic detection (protein, weigh-in, steps, 100 push-ups, gym lift, sleep) with manual daily tap overrides.
  - **Weight Trend & 12-Month Consistency Grid**: EWMA trend curve + 12 months × 4 weekly dots (`4 dots = consistent month`).
- **On-Device AI Push-Up Counter (`PushUpCounterScreen`)**
  - CameraX `1.5.2` + ML Kit Pose Detection (`18.0.0-beta5`) with live skeleton overlay.
  - `3 → 2 → 1 → Go!` TTS voice countdown, loud TTS + chime on every rep and set bank, and `3 sets / 100 reps` goal celebration.
  - Live MP4 recording to `Movies/Flekx`, watermarked proof JPEG snapshot to `Pictures/Flekx`, and **From Video** gallery analyzer.
- **MacroFactor-Style Nutrition Tracker (`NutritionScreen`)**
  - Instant FTS4 food search, Quick Add, and Gemini AI meal photo/label/text scanner.
- **Strong/Trainerize-Style Workouts (`WorkoutsScreen` / `ActiveWorkoutScreen`)**
  - Active mesocycle split, trainer-day badges, `LoadBasis` tracking (stack, plates-only, per-hand, per-side, assisted), machine station tags, RIR, and rest timer.
- **AI Coach (`CoachScreen`)**
  - Powered by Gemini Interactions API (`v1/interactions`) with Markdown-rendered coaching responses, persistent memory, and local tool-calling over your nutrition/training data.
  - Bring your own Gemini API key directly in the app settings — no secrets are hardcoded.
- **Optional Cloud Sync (Firebase Auth + Firestore Enterprise)**
  - Offline-first out of the box. When `app/google-services.json` is omitted, the app builds and runs 100% locally with zero setup.
  - Add your own Firebase project (`app/google-services.json`, `.firebaserc`, and deploy `firestore.rules`) for Google Sign-In and owner-only cloud sync with server-side `db.pipeline().aggregate()` summaries.

---

## Quick Start: Build Using Your Favorite Coding Agent

1. Clone this repository:
   ```bash
   git clone https://github.com/rajmenon/flekx.git
   cd flekx
   ```
2. Open the folder in your coding agent (**Antigravity**, **Claude Code**, **Codex**, **Cursor**, **Gemini CLI**, or **GitHub Copilot**).
3. Copy and paste one of the ready-to-use prompts in [**AGENTS.md**](AGENTS.md):
   - **Prompt 1 — Android**: customize for your phone, units (`lb`/`kg`), wearable (Pixel Watch, Galaxy Watch, Garmin, Fitbit), gym split, macros, optional Firebase + Gemini key, compile a debug or signed release APK, and install via ADB.
   - **Prompt 2 — Apple iOS (iPhone + Apple Watch)**: port Flekx natively to SwiftUI + SwiftData + HealthKit + Apple Vision + `AVSpeechSynthesizer` + Firebase iOS SDK (sharing the exact same `firestore.rules` and Gemini Interactions API contract).

---

## Manual Android Build (Offline-First, Zero Cloud Setup Required)

### Prerequisites
- **JDK 17 or 21** (Android Studio's bundled JBR works great)
- **Android SDK** with Platform **36** installed (`compileSdk = 36`, required by Health Connect `1.1.0`)
- Android device running **Android 14+ (`minSdk = 34`)** — lower `minSdk` in `app/build.gradle.kts` if your device runs an older version.

### Build & Test
```bash
# macOS / Linux
./gradlew testDebugUnitTest assembleDebug --no-daemon

# Windows PowerShell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```

The debug APK is written to:
`app/build/outputs/apk/debug/app-debug.apk`

Install directly onto a connected phone via ADB:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Optional: Enable Firebase Cloud Sync
1. Create a Firebase project and enable **Authentication → Google Sign-In** and **Firestore Enterprise** (database ID `flekx-db`, or update `provideFirebaseServices` in `app/src/main/java/com/flekx/app/di/AppModule.kt`).
2. Copy `.firebaserc.example` → `.firebaserc` and fill in your project ID.
3. Update `supportEmail` in `firebase.json` to your email address.
4. Register your Android app (`com.flekx.app` + your debug/release SHA-1), download `google-services.json`, and place it at `app/google-services.json` (see `app/google-services.json.example`). It is automatically detected at build time and gitignored.
5. Deploy the owner-only security rules:
   ```bash
   firebase deploy --only firestore:rules
   ```

---

## Architecture & Pinned Stack

| Layer | Technology / Pinned Version |
| --- | --- |
| Build & Language | Gradle `8.14.4` · AGP `8.11.2` · Kotlin `2.2.20` · KSP `2.2.20-2.0.3` |
| SDK Levels | `compileSdk = 36` · `targetSdk = 35` · `minSdk = 34` (customizable) |
| UI | Jetpack Compose BOM `2024.12.01` · Material 3 · Navigation Compose `2.8.5` |
| Local DB & DI | Room `2.7.2` (schema v3 + `MIGRATION_2_3` + FTS4) · Hilt `2.58` · DataStore `1.1.1` |
| Steps / Health | `androidx.health.connect:connect-client:1.1.0` |
| Vision / Push-Up AI | CameraX `1.5.2` · ML Kit Pose Detection `18.0.0-beta5` · `guava:33.6.0-android` |
| AI Coach & Scanner | Gemini Interactions API (`POST /v1/interactions`) via OkHttp `4.12.0` |
| Cloud Sync (Optional) | Firebase BoM `34.19.0` (Auth + Firestore Enterprise `flekx-db`) · Credential Manager `1.5.0` |

### Key Source Layout
```text
app/src/main/java/com/flekx/app/
├── data/
│   ├── ai/          # GeminiInteractionsClient, FlekxAiService, FlekxCoachToolRouter
│   ├── camera/      # PushUpSnapshotSaver, PushUpVideoAnalyzer
│   ├── cloud/       # FirebaseAuthRepository, FirestoreCloudSyncRepository, FirestoreMappers
│   ├── health/      # HealthConnectRepository, StepSourceResolver (watch-only filter)
│   ├── local/       # FlekxDatabase (v3), FlekxDatabaseSeeder, DAOs, Entities
│   └── preferences/ # UserPreferencesRepository (DataStore)
├── di/              # AppModule (Room, OkHttp, optional FirebaseServices)
├── domain/
│   ├── engine/      # HomeDashboardAnalytics, NutritionMath, PushUpCounterEngine, TrainingMath
│   ├── markdown/    # MarkdownParser
│   └── model/       # Units & converters
└── ui/
    ├── coach/       # AI Coach chat UI
    ├── nutrition/   # Food search, Quick Add, AI photo/label scanner
    ├── pushup/      # Live CameraX/ML Kit Push-Up Counter + TTS + Video Analyzer
    ├── theme/       # OLED Material 3 Expressive palette & typography
    ├── today/       # Home Dashboard (Hero, Coach, Macros, Insights, Steps, Push-Ups, Habits, Weight)
    ├── trends/      # Long-term trends & Cloud Sync controls
    └── workouts/    # Mesocycle split, active workout logger, exercise library
```

---

## License

[MIT](LICENSE)
