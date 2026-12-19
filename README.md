# EcoTrack (Android)

EcoTrack is an Android app that encourages college students to build eco-friendly habits. Every day the app offers small green, health and community challenges. Students verify their phone number with OTP, complete challenges by uploading a compressed photo as proof, earn points and streaks, climb the live campus leaderboard and RSVP to campus events.

Mobile Application Development project, **Review 2** build (`0.2.0-review2`).

## Screenshots

> Review 2 screenshots to be added after capturing on device:

| Login (6-digit OTP) | Home (Firestore challenges & points) | Proof upload (compressed JPEG) |
| --- | --- | --- |
| <!-- TODO: replace with docs/screenshots/review2_1_login.png --> *Pending Review 2 screenshot* | <!-- TODO: replace with docs/screenshots/review2_2_home.png --> *Pending Review 2 screenshot* | <!-- TODO: replace with docs/screenshots/review2_3_proof_upload.png --> *Pending Review 2 screenshot* |
| **Leaderboard (live top 20)** | **Events & RSVP (live count)** | **Profile (lazy proof thumbnails)** |
| <!-- TODO: replace with docs/screenshots/review2_4_leaderboard.png --> *Pending Review 2 screenshot* | <!-- TODO: replace with docs/screenshots/review2_5_events.png --> *Pending Review 2 screenshot* | <!-- TODO: replace with docs/screenshots/review2_6_profile.png --> *Pending Review 2 screenshot* |

## Features in this build

| Screen | What works |
| --- | --- |
| Splash | AndroidX SplashScreen API; checks Firebase Auth session, `SessionManager`, and matching local `firebase_uid` before routing to `MainActivity` or `AuthActivity` |
| Sign up / Log in | Name, branch, year and 10-digit Indian mobile validation; real 6-digit SMS OTP via Firebase Phone Authentication (`+91`), 30 s resend timer with `ForceResendingToken`, network/error handling, and post-sign-in `users/{uid}` check |
| Home | Reads name, initials and points from Firestore `users/{uid}`, loads the daily challenge catalog and today's completion status from Firestore with loading and retry states, and rotates the featured challenge daily |
| Proof upload | Bottom sheet that takes a photo or picks one from the gallery, shrinks it to max 640 px on the long side and compresses JPEG under 150 KB (max 200 KB); atomically writes `completions/{id}`, `proofs/{id}` and increments `users/{uid}.points`, with loading spinner and Retry on error |
| Leaderboard | Live Firestore listener showing the top 20 students ranked by points descending (ties broken by name); highlights the current user's row and pins their rank and points below the list if outside the top 20 |
| Events | Live Firestore listener showing upcoming campus events ordered by `startsAt`; atomic RSVP toggle updates `events/{id}/rsvps/{uid}` and `attendees` (`+1`/`-1`) across devices |
| Profile | Reads user details and points from `users/{uid}`, calculates completed count, history and streak from Firestore `completions`, lazily loads and caches visible proof thumbnails from `proofs/{id}`, and signs out of both Firebase Auth and `SessionManager` |

Challenges reset every day: a challenge completed today can be completed again tomorrow. On tablets the content is centred in a readable column.

## How it works

### Authentication
- `AuthActivity` validates the student's details and sends a 6-digit OTP to `+91<phone>` using `PhoneAuthProvider.verifyPhoneNumber(...)` and `FirebaseAuth.signInWithCredential(...)`.
- After sign-in, `EcoRepository` checks `users/{uid}` in Cloud Firestore:
  - **Sign up**: creates `users/{uid}` with `points = 0` if new; if `users/{uid}` already exists, keeps existing points and logs the user in with a notice.
  - **Log in**: requires `users/{uid}` to exist; otherwise signs out and prompts the student to sign up first.
- A local SQLite `users` row keyed strictly by `firebase_uid` is kept in sync as an offline fallback while the app loads.

### Cloud Firestore data model
Proof photos are stored as compressed JPEG `Blob`s inside Cloud Firestore (`proofs/{completionId}`) rather than Firebase Storage, because Firebase Storage requires a paid Blaze billing plan. Keeping image bytes in `proofs` keeps `completions` lightweight so Home, Profile stats and Leaderboard reads stay small and fast.

| Collection / Path | Document ID | Fields |
| --- | --- | --- |
| `users/{uid}` | Firebase Auth `uid` | `name` (string), `phone` (string), `department` (string), `year` (string), `points` (number) |
| `challenges/{challengeId}` | `c1`..`c8` | `title` (string), `description` (string), `category` (string), `points` (number) |
| `completions/{id}` | `{uid}_{challengeId}_{yyyy-MM-dd}` | `uid` (string), `challengeId` (string), `date` (string), `proofPath` (`"proofs/{id}"`), `points` (number) |
| `proofs/{id}` | `{uid}_{challengeId}_{yyyy-MM-dd}` | `uid` (string), `completionId` (string), `image` (bytes, <= 200 KB), `createdAt` (timestamp) |
| `events/{eventId}` | `e1`..`e4` | `title` (string), `description` (string), `location` (string), `startsAt` (timestamp), `attendees` (number) |
| `events/{eventId}/rsvps/{uid}` | Firebase Auth `uid` | `uid` (string), `createdAt` (timestamp) |

### Security rules summary (`firestore.rules`)
- **Default deny**: all unspecified paths are blocked (`allow read, write: if false`).
- **`users/{uid}`**: readable by any signed-in student (for the leaderboard); only the owner (`request.auth.uid == uid`) can create (with `points == 0`) or update their own document; `points` can only rise by exactly the points of a completion created in the same write (named by `lastCompletionId`); no deletes.
- **`challenges/{id}`**: readable by signed-in students; all client writes blocked (managed from the Firebase Console).
- **`completions/{id}`**: students can list/read only their own completions (`uid == request.auth.uid`, plus existence checks for their own `{uid}_..._{date}` key); can create once per day with matching ID and valid fields; no updates or deletes.
- **`proofs/{id}`**: students can read only their own proof documents and create them only with valid `uid_challengeId_yyyy-MM-dd` IDs, exact allowed fields, and `image` bytes `<= 200 KB`; no updates or deletes.
- **`events/{id}` & `events/{id}/rsvps/{uid}`**: signed-in students can read events (no client create/delete) and update only `attendees` by `+1` or `-1` (`>= 0`) atomically alongside creating or deleting their own `rsvps/{uid}` document.

## Tech stack

- **Languages:** Kotlin (`ui/` layer) and Java (`data/`, `model/`, `util/` layers)
- **UI:** XML layouts, ViewBinding, Material Components (Material 3), RecyclerView (`ListAdapter`, `ConcatAdapter`), Fragments, BottomNavigationView, BottomSheetDialogFragment
- **Backend & Storage:** Firebase Authentication (Phone OTP), Cloud Firestore (with offline persistence), `SharedPreferences` for session metadata, SQLite (`EcoDbHelper`) only for the local `users` mirror
- **Media:** Activity Result APIs (`PickVisualMedia`, `TakePicture`), `FileProvider`, `ExifInterface`, and JPEG quality/dimension compression (`ImageUtils`)
- **Build:** Gradle Kotlin DSL with version catalog (`gradle/libs.versions.toml`), AGP `8.7.3`, Kotlin `2.0.21`, Gradle `8.10.2`, Firebase BoM `34.12.0`, `compileSdk 35`, `minSdk 26`
- **Tests:** JUnit 4 unit tests (`29` tests across validation, streak, completion, user matching, image compression, leaderboard ranking, and event helpers)

## Project structure

```
app/src/main/java/com/ecotrack/campus/
├── model/            Java  - Challenge, User, LeaderboardEntry, LeaderboardResult, CampusEvent, Completion
├── data/             Java  - EcoRepository (Auth/Firestore/SQLite bridge), EcoDbHelper (local users mirror)
├── util/             Java  - SessionManager, Validators, StreakCalculator, ImageUtils,
│                             CompletionUtils, LeaderboardUtils, UserUtils, EventUtils
└── ui/               Kotlin
    ├── SplashActivity.kt, MainActivity.kt
    ├── auth/         AuthActivity (Firebase Phone OTP, sign up / log in)
    ├── home/         HomeFragment, ChallengeAdapter
    ├── proof/        ProofUploadSheet (compression + atomic completion upload)
    ├── leaderboard/  LeaderboardFragment, LeaderboardAdapter
    ├── events/       EventsFragment, EventAdapter
    ├── profile/      ProfileFragment, HistoryAdapter (lazy thumbnail cache)
    └── common/       UiExtensions
```

## Firebase & local setup

1. Clone the repository and open it in **Android Studio** (Ladybug 2024.2 or newer).
2. Obtain `google-services.json` **privately** from a team member and place it at `app/google-services.json`.
   - `google-services.json` is listed in `.gitignore` and must never be committed or posted publicly.
3. If setting up a new Firebase project:
   - Register Android app `com.ecotrack.campus` in Firebase Console and add your debug SHA-1 (`./gradlew signingReport`).
   - Enable **Authentication → Sign-in method → Phone** and add test phone numbers + 6-digit codes for demoing without real SMS charges.
   - Create **Cloud Firestore** database, seed the `challenges` (`c1`–`c8`) and `events` (`e1`–`e4`) collections in Firebase Console, and publish `firestore.rules`.
4. Ensure Android Studio's Gradle JDK is set to **JDK 17 or JDK 21** (Gradle 8.10.2 does not run on JDK 25/26).
5. Run the `app` configuration on an emulator or phone running Android 8.0+ (API 26+).

### Useful Gradle commands (with JDK 21)
- Build debug APK: `./gradlew :app:assembleDebug`
- Run unit tests: `./gradlew :app:testDebugUnitTest`
- Run Android Lint: `./gradlew :app:lintDebug`

## Known limitations

- **Client-side points updates:** `users/{uid}.points` is incremented from the client inside the completion transaction; a modified client could alter its own `points` value until points updates are validated strictly via rules or moved to Cloud Functions.
- **Phone numbers readable by signed-in users:** `users/{uid}` currently stores `phone` alongside `name`, `department`, `year`, and `points`, and is readable by any signed-in user for the leaderboard. Splitting private contact info into a separate owner-only collection is recommended before public release.
- **Prototype photo storage in Firestore:** Storing JPEG `Blob`s inside `proofs/{id}` avoids requiring a Firebase Blaze plan for Storage, but is intended for a small prototype rather than large-scale media hosting.
- **No faculty/admin view yet:** Submitted proofs are stored and displayed in the student's history without an admin approval/rejection workflow or push reminders.

## Credit-ready proofs (Review 2+)

- **Camera only.** Proofs are taken live; the gallery option was removed.
- **Recorded with each proof:** capture time, GPS position and accuracy, whether the position is a mock location, whether it is inside the campus boundary (`util/ProofMeta.java`, centre and radius set there), device model and app version.
- **Automatic checks (flag only):** on-device ML Kit labels compared with words expected for the challenge, and a perceptual photo hash. Cloud Functions flag a hash already used by anyone (`functions/index.js`).
- **Faculty review:** accounts with the `admin` claim see **Review proofs** on the Profile tab. Approving makes the proof count towards `approvedPoints`; rejecting removes its points from the leaderboard total. Students see *Pending review* or *Rejected* in their history.
- **Credit export:** `node functions/scripts/export-credits.js <from> <to>` writes a CSV of approved points and credits per student (rule in `functions/lib/credits.js`: 100 points = 1 credit, max 4 per semester; change once the college agrees).
- **Audit log:** every submission, decision and export is written to the `audit` collection, which no app user can read.
- **Setup:** `cd functions && npm install`, deploy with `firebase deploy --only functions,firestore:rules` (Functions need the Blaze plan). Make a faculty account with `node functions/scripts/make-admin.js <uid>`.
- **Not built yet:** Play Integrity checks, college-email or USN verification and a student appeal flow need decisions and accounts from the college.
