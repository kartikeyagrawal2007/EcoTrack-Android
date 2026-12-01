# EcoTrack (Android)

EcoTrack is an Android app that encourages college students to build eco-friendly habits. Every day the app offers small green, health and community challenges. Students complete a challenge by uploading a photo as proof, earn points, climb the campus leaderboard and sign up for campus events like clean-up drives.

Mobile Application Development project, **Review 1** build.

## Screenshots

| Login | Home | Proof upload |
| --- | --- | --- |
| <img src="docs/screenshots/1_login.png" width="240"> | <img src="docs/screenshots/2_home.png" width="240"> | <img src="docs/screenshots/3_proof_upload.png" width="240"> |
| **Leaderboard** | **Events** | **Profile** |
| <img src="docs/screenshots/4_leaderboard.png" width="240"> | <img src="docs/screenshots/5_events.png" width="240"> | <img src="docs/screenshots/6_profile.png" width="240"> |

## Features in this build

| Screen | What works |
| --- | --- |
| Splash | AndroidX SplashScreen API; skips login if a session already exists |
| Sign up / Log in | Name, branch, year and mobile number with validation; 4-digit OTP with auto-advance boxes, 30 s resend timer and wrong-code handling; detects an existing account on sign-up and an unknown number on login |
| Home | Greeting, total points, today's progress bar, a highlighted challenge that rotates daily, and the rest of today's challenges |
| Proof upload | Bottom sheet that takes a photo with the camera or picks one from the gallery (Photo Picker, no storage permission needed); photo is saved in private app storage |
| Leaderboard | Students ranked by points, gold/silver/bronze for the top 3, your own row highlighted |
| Events | Upcoming campus events with date, place and time; RSVP toggle updates the attendee count |
| Profile | Points, challenges completed, day streak, history with proof thumbnails, log out |

Challenges reset every day: a challenge completed today can be completed again tomorrow. On tablets the content is centred in a readable column.

## Tech stack

- **Languages:** Kotlin (UI layer) and Java (models, database, utilities)
- **UI:** XML layouts, ViewBinding, Material Components (Material 3), RecyclerView, Fragments, BottomNavigationView, BottomSheetDialogFragment
- **Storage:** SQLite through `SQLiteOpenHelper`, SharedPreferences for the session
- **Media:** Activity Result APIs (`PickVisualMedia`, `TakePicture`) and `FileProvider`
- **Build:** Gradle Kotlin DSL with a version catalog, AGP 8.7, compileSdk 35, minSdk 26
- **Tests:** JUnit 4 unit tests for validation and streak logic

## Project structure

```
app/src/main/java/com/ecotrack/campus/
├── model/            Java  - Challenge, User, LeaderboardEntry, CampusEvent, Completion
├── data/             Java  - EcoDbHelper (schema + seed data), EcoRepository (all queries)
├── util/             Java  - SessionManager, Validators, StreakCalculator, ImageUtils
└── ui/               Kotlin
    ├── SplashActivity.kt, MainActivity.kt
    ├── auth/         AuthActivity (sign up, log in, OTP)
    ├── home/         HomeFragment, ChallengeAdapter
    ├── proof/        ProofUploadSheet
    ├── leaderboard/  LeaderboardFragment, LeaderboardAdapter
    ├── events/       EventsFragment, EventAdapter
    ├── profile/      ProfileFragment, HistoryAdapter
    └── common/       UiExtensions
```

### Database schema

| Table | Purpose |
| --- | --- |
| `users` | Registered students (name, phone, department) |
| `challenges` | Challenge catalogue (title, description, category, points) |
| `completions` | One row per challenge completed per day, with the proof photo path; unique on (user, challenge, day) |
| `leaderboard_peers` | Other students shown on the leaderboard |
| `events` | Campus events |
| `rsvps` | Which user is going to which event |

## Running the project

1. Open the project folder in **Android Studio** (Ladybug 2024.2 or newer).
2. Let Gradle sync finish.
3. Run the `app` configuration on an emulator or a phone running Android 8.0 or newer.

Unit tests: `./gradlew testDebugUnitTest`

### Demo notes

- There is no SMS gateway yet. After you tap **Send OTP**, the code appears at the bottom of the screen; tap **Fill in** or type it.
- Leaderboard peers and events are sample data seeded on first launch. Event dates are set relative to the install date so there are always upcoming events.

## Planned for Review 2

- Firebase Authentication (real OTP over SMS, Google sign-in)
- Cloud Firestore so the leaderboard and events are shared across devices
- Admin/faculty view to verify proof photos before points are awarded
- Push notification reminder for the daily challenge
- Room + ViewModel + coroutines in place of the hand-written SQLite layer
- Dark theme
