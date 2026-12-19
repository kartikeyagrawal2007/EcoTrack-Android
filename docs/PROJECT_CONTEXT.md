# EcoTrack (Android) — Project Fact Sheet

This document summarizes factual technical details extracted from the EcoTrack Android repository (`README.md`, `firestore.rules`, Gradle build files, and application source/test files).

---

## 1. Project Summary

| Item | Fact |
| --- | --- |
| App name | EcoTrack |
| Application ID / package | `com.ecotrack.campus` |
| Version | `0.2.0-review2` (`versionCode = 2`) |
| Purpose | Encourage college students to build eco-friendly habits through daily campus challenges, photo-verified completions, points, streaks, a campus leaderboard, and campus event RSVPs. |
| Target users | College / campus students (branch/year selector includes `CSE`, `IT`, `ECE`, `EEE`, `Mechanical`, `Civil`, `Biotech` and `1st year`–`4th year`; mobile validation targets 10-digit Indian mobile numbers). |
| Problem solved | Tracks and verifies daily student sustainability actions on campus with shared cross-device rankings and event attendance instead of isolated or unverified self-reporting. |
| Objectives | 1. Authenticate students using mobile phone OTP.<br>2. Deliver daily rotating challenges (`Green`, `Health`, `Community`) and prevent duplicate same-day points.<br>3. Require compressed photo proof stored per completion.<br>4. Maintain a live campus top-20 leaderboard and personal completion/streak history.<br>5. List upcoming campus events with atomic RSVP attendance tracking.<br>6. Enforce authenticated access and ownership via Firestore Security Rules. |

---

## 2. Features (Per Screen)

| Screen | User Actions | Background Behaviour |
| --- | --- | --- |
| **Splash** (`SplashActivity`) | None (automatic routing on launch). | Displays AndroidX SplashScreen (`Theme.EcoTrack.Starting`). Checks `FirebaseAuth.currentUser?.uid`, `SessionManager` (`SharedPreferences`), and local SQLite `users` mirror match (`firebase_uid`). Signs out and clears session if mismatched; routes to `MainActivity` or `AuthActivity`. |
| **Auth** (`AuthActivity`) | Switch between **Sign up** and **Log in**; enter full name, branch, year (Sign up), and 10-digit mobile number (`+91`); enter 6-digit OTP; tap **Resend code** (after 30 s) or **Change number**. | Validates inputs via `Validators`. Checks `ConnectivityManager` network availability. Calls `PhoneAuthProvider.verifyPhoneNumber` (`+91` + 10 digits) and `signInWithCredential`. Post-auth checks `users/{uid}` in Firestore (`syncSignedInUser` on Log in, `signUpOrLoadExisting` on Sign up), updates local SQLite mirror, and saves session. |
| **Home** (`HomeFragment`) | View greeting, avatar initials, points badge, daily progress bar (`X of Y done today`), daily featured challenge, and remaining challenges; tap **Complete** on open challenges or **Retry** on error. | Reads `users/{uid}` (name, initials, points) and `challenges` + `completions` (`whereEqualTo("uid", uid)`) from Firestore. Shows `challengesLoading` spinner and `challengesError` retry card. Marks `completedToday` per challenge, rotates featured challenge via `dayOfYear % count`, and opens `ProofUploadSheet`. |
| **Proof Upload** (`ProofUploadSheet`) | Capture photo with system camera or choose from gallery (`PickVisualMedia`), preview image, tap **Submit proof** (or **Retry** on failure), or close sheet. | On background `ExecutorService`, copies picked URI (`FileProvider` for camera), applies EXIF orientation, scales to max `640 px` long side, compresses JPEG step-by-step under `150 KB` (`<= 200 KB` limit). On submit, checks network and runs a single Firestore transaction writing `completions/{id}`, `proofs/{id}` (`Blob`), and `FieldValue.increment(points)` on `users/{uid}`. Deletes temp file on success/dismiss; keeps preview and enables **Retry** on error. |
| **Leaderboard** (`LeaderboardFragment`) | View top 20 students ranked by points with gold/silver/bronze badges for top 3 and own row highlighted; tap **Retry** on error. | Attaches a real-time Firestore `SnapshotListener` in `onStart()` (removed in `onStop()`/`onDestroyView()`) on `users` ordered by `points` descending (`limit(20)`), breaks ties by name in `LeaderboardUtils`. If current user is outside top 20, fetches `users/{uid}` and runs `whereGreaterThan("points", ...).count()` (`AggregateSource.SERVER`), pinning their card below the list. |
| **Events** (`EventsFragment`) | View upcoming campus events (month/day badge, title, description, location, time, attendee count); tap **Count me in** / **Going** to toggle RSVP; tap **Retry** on error. | Attaches a real-time Firestore `SnapshotListener` in `onStart()` (removed in `onStop()`/`onDestroyView()`) on `events` where `startsAt >= Timestamp.now()` ordered by `startsAt` ascending. Checks `events/{id}/rsvps/{uid}` per event. On RSVP toggle, disables button for that item and runs a Firestore transaction creating/deleting `events/{id}/rsvps/{uid}` and updating `attendees` by `+1`/`-1`. |
| **Profile** (`ProfileFragment`) | View profile header, total points, completed count, day streak, and completion history with proof thumbnails; scroll list; tap **Log out** (with confirmation dialog) or **Retry** on error. | Uses a top-level `RecyclerView` with `ConcatAdapter` (`ProfileHeaderAdapter`, `HistoryAdapter`, `ProfileFooterAdapter`). Reads `users/{uid}` and `completions` (`whereEqualTo("uid", uid)`). Computes streak via `CompletionUtils.streak` / `StreakCalculator`. `HistoryAdapter` lazily fetches `proofs/{id}` only for bound visible rows with a 20-entry `LruCache<String, Bitmap>` and placeholder icon. Logout calls `FirebaseAuth.signOut()` and clears `SessionManager`. |

---

## 3. Tech Stack

- **Language Split:**
  - **Kotlin (`ui/`):** Activities, Fragments, BottomSheetDialogFragment, RecyclerView Adapters, UI extensions.
  - **Java (`data/`, `model/`, `util/`):** Repository, SQLite helper, POJO models, validation, streak, image compression, ranking, event/completion/user utilities, and unit tests.
- **SDK & Build Tool Versions:**
  - `minSdk`: `26` (Android 8.0)
  - `targetSdk`: `35` (Android 15)
  - `compileSdk`: `35`
  - Java compatibility: `JavaVersion.VERSION_17` (`jvmTarget = "17"`)
  - Android Gradle Plugin (AGP): `8.7.3`
  - Kotlin Gradle Plugin: `2.0.21`
  - Gradle Wrapper: `8.10.2`
  - Google Services Gradle Plugin: `4.6.0` (`com.google.gms.google-services`)
  - ViewBinding: enabled (`buildFeatures.viewBinding = true`); Jetpack Compose: not used.

### Libraries (from `gradle/libs.versions.toml` and `app/build.gradle.kts`)

| Dependency | Artifact | Version |
| --- | --- | --- |
| AndroidX Core KTX | `androidx.core:core-ktx` | `1.13.1` |
| AndroidX AppCompat | `androidx.appcompat:appcompat` | `1.7.0` |
| Material Components | `com.google.android.material:material` | `1.12.0` |
| AndroidX Activity KTX | `androidx.activity:activity-ktx` | `1.9.3` |
| AndroidX Fragment KTX | `androidx.fragment:fragment-ktx` | `1.8.5` |
| AndroidX ConstraintLayout | `androidx.constraintlayout:constraintlayout` | `2.2.0` |
| AndroidX RecyclerView | `androidx.recyclerview:recyclerview` | `1.3.2` |
| AndroidX SplashScreen | `androidx.core:core-splashscreen` | `1.0.1` |
| Firebase BoM | `com.google.firebase:firebase-bom` | `34.12.0` |
| Firebase Authentication | `com.google.firebase:firebase-auth` | Managed by BoM `34.12.0` |
| Cloud Firestore | `com.google.firebase:firebase-firestore` | Managed by BoM `34.12.0` |
| ExifInterface | `androidx.exifinterface:exifinterface` | `1.3.7` |
| JUnit 4 *(unit test)* | `junit:junit` | `4.13.2` |
| AndroidX JUnit *(instrumented test)* | `androidx.test.ext:junit` | `1.2.1` |
| Espresso Core *(instrumented test)* | `androidx.test.espresso:espresso-core` | `3.6.1` |

---

## 4. Architecture

- **`ui/` (Kotlin):** Presentation layer using ViewBinding, Material 3 XML layouts, edge-to-edge system bar insets (`UiExtensions.kt`), and `Callback<T>` interfaces to receive asynchronous results.
- **`model/` (Java):** Immutable/POJO domain models (`User`, `Challenge`, `Completion`, `LeaderboardEntry`, `LeaderboardResult`, `CampusEvent`).
- **`data/` (Java):**
  - `EcoRepository`: Single data-access facade called by all UI components. Coordinates `FirebaseFirestore` queries, real-time listeners, and transactions, while maintaining the local SQLite `users` mirror.
  - `EcoDbHelper`: `SQLiteOpenHelper` (`ecotrack.db`, `DB_VERSION = 4`).
- **`util/` (Java):** Stateless utility classes (`Validators`, `StreakCalculator`, `ImageUtils`, `CompletionUtils`, `LeaderboardUtils`, `UserUtils`, `EventUtils`) plus `SessionManager` (`SharedPreferences` wrapper storing `firebase_uid` and `user_id`).
- **What still uses local SQLite and why:**
  - `users` table (local mirror keyed by `firebase_uid`): kept as a fast local fallback while Firestore `users/{uid}` is loading in `HomeFragment` and `ProfileFragment`, and validated on cold start in `SplashActivity`.
  - Legacy `challenges` and `completions` tables remain defined in `EcoDbHelper` (`challenges` seeded on DB creation), though active reads/writes for challenges, completions, leaderboard, and events now go through Cloud Firestore (`leaderboard_peers` was dropped in DB v3; `events` and `rsvps` were dropped in DB v4).

### Data Flow Diagram

```text
Kotlin UI (Activity / Fragment / BottomSheet / Adapter)
   │  reads session (firebase_uid) via SessionManager
   │  passes EcoRepository.Callback<T> / holds ListenerRegistration
   ▼
EcoRepository (Java)
   ├──► Cloud Firestore (users, challenges, completions, proofs, events, rsvps)
   │       └── real-time listeners, queries, runTransaction, aggregate count()
   └──► EcoDbHelper / SQLite (users local mirror keyed by firebase_uid)
           └── fast offline placeholder on Home / Profile / Splash check
```

---

## 5. Authentication Flow (Step by Step)

1. **Splash Routing (`SplashActivity`):**
   - Checks `SessionManager.isLoggedIn` (`firebase_uid != null && user_id != -1L`), `FirebaseAuth.getInstance().currentUser?.uid == session.firebaseUid`, and `UserUtils.matchesFirebaseUid(localUser, authUid)`.
   - If invalid or signed out, calls `FirebaseAuth.signOut()`, clears `SessionManager`, and opens `AuthActivity`; otherwise opens `MainActivity`.
2. **Phone & Details Entry (`AuthActivity` Step 1):**
   - **Sign up mode:** requires valid name (`Validators.isValidName`: 2–40 chars, letters/spaces/dots/apostrophes), selected branch, selected year, and 10-digit Indian mobile (`[6-9]\d{9}`).
   - **Log in mode:** requires valid 10-digit mobile number.
   - Verifies network via `ConnectivityManager` (`NET_CAPABILITY_INTERNET`), then calls `PhoneAuthProvider.verifyPhoneNumber` with `"+91" + phone`, `60s` timeout, and callbacks.
3. **OTP Verification (`AuthActivity` Step 2):**
   - `onCodeSent` saves `verificationId` and `ForceResendingToken`, displays 6 single-digit `EditText` boxes (`otp1`–`otp6`) with auto-advance and backspace-to-previous navigation, and starts a `30s` `CountDownTimer` before enabling **Resend code** (which passes `setForceResendingToken`).
   - `onVerificationCompleted` handles instant/auto-verification if triggered by Play Services.
   - Submitting the 6-digit code builds `PhoneAuthProvider.getCredential(verificationId, entered)` and calls `FirebaseAuth.signInWithCredential`.
4. **Error Handling:**
   - Local input errors appear on `TextInputLayout.error`.
   - `FirebaseNetworkException` or offline pre-check shows `"No internet connection. Check your network and try again."`.
   - `FirebaseAuthInvalidCredentialsException` during `onVerificationFailed` shows invalid mobile error; during `signInWithCredential` shows wrong-code error under OTP boxes, clears the 6 boxes, and refocuses `otp1`.
   - `FirebaseTooManyRequestsException` shows rate-limit message.
5. **Post-Sign-In Account Check & UID Handling:**
   - **Log in mode (`syncSignedInUser`):** fetches `users/{uid}`. If missing, signs out of `FirebaseAuth`, clears `SessionManager`, returns to Step 1, and shows `"No account uses this number. Sign up first."`. If present, syncs local SQLite mirror by `firebase_uid` without overwriting `points`.
   - **Sign up mode (`signUpOrLoadExisting`):** fetches `users/{uid}`. If it already exists, leaves Firestore untouched (preserving `points`), syncs local mirror, displays toast `"This number already had an account. Logged you in."`, and logs in. If new, creates `users/{uid}` with `points = 0` and creates local mirror row.
   - Stores `(firebaseUid, localUserId)` in `SessionManager` and launches `MainActivity`.
6. **Log Out (`ProfileFragment`):**
   - Shows confirmation dialog, calls `FirebaseAuth.getInstance().signOut()`, clears all `SharedPreferences` keys (`prefs.edit().clear().apply()`), and launches `AuthActivity` with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK`.

---

## 6. Firestore Data Model

| Collection | Document ID Format | Fields & Types | Read Access (`firestore.rules`) | Write Access (`firestore.rules`) |
| --- | --- | --- | --- | --- |
| `users` | `{uid}` (Firebase Auth UID) | `name` (`string`, 2–60)<br>`phone` (`string`, `^[6-9]\d{9}$`)<br>`department` (`string`, 1–40)<br>`year` (`string`, 0–30)<br>`points` (`int`, `0..1000000`)<br>`lastCompletionId` (`string`, optional) | Any signed-in user (`request.auth != null`). | **Create:** owner only (`request.auth.uid == uid`), `points == 0`.<br>**Update:** owner only, valid schema; `points` unchanged or increased by exactly `getAfter(completions/{lastCompletionId}).points` for a completion created in the same write.<br>**Delete:** denied. |
| `challenges` | `{challengeId}` (`c1`..`c8`) | `title` (`string`)<br>`description` (`string`)<br>`category` (`string`: `Green`, `Health`, `Community`)<br>`points` (`number`) | Any signed-in user. | All client writes denied (seeded/managed in Firebase Console). |
| `completions` | `{uid}_{challengeId}_{yyyy-MM-dd}` | `uid` (`string`, `== request.auth.uid`)<br>`challengeId` (`string`, 1–40)<br>`date` (`string`, `yyyy-MM-dd`)<br>`proofPath` (`string`, `"proofs/{id}"`, 1–500)<br>`points` (`int`, `1..1000`) | **List:** own docs only (`resource.data.uid == request.auth.uid`).<br>**Get:** own docs, or non-existent doc whose ID matches `^{uid}_.+_\d{4}-\d{2}-\d{2}$`. | **Create:** signed-in owner only, exact 5 fields, ID must equal `{uid}_{challengeId}_{date}`.<br>**Update / Delete:** denied. |
| `proofs` | `{completionId}` (`{uid}_{challengeId}_{yyyy-MM-dd}`) | `uid` (`string`, `== request.auth.uid`)<br>`completionId` (`string`, `== proofId`)<br>`image` (`bytes`, `1..204800` bytes)<br>`createdAt` (`timestamp`, `== request.time`) | Owner only (`resource.data.uid == request.auth.uid`). | **Create:** owner only, exact 4 fields, valid completion ID, `image` `<= 200 KB`, server timestamp.<br>**Update / Delete:** denied. |
| `events` | `{eventId}` (`e1`..`e4`) | `title` (`string`)<br>`description` (`string`)<br>`location` (`string`)<br>`startsAt` (`timestamp`)<br>`attendees` (`int`, `>= 0`) | Any signed-in user. | **Create / Delete:** denied.<br>**Update:** signed-in user updating **only** `attendees` by `+1` or `-1` (`>= 0`) paired with `rsvps/{uid}` create/delete in the same write. |
| `events/{eventId}/rsvps` | `{uid}` (Firebase Auth UID) | `uid` (`string`, `== request.auth.uid`)<br>`createdAt` (`timestamp`, `== request.time`) | **Get:** owner (`request.auth.uid == uid`), even if doc does not exist.<br>**List:** own docs (`resource.data.uid == request.auth.uid`). | **Create:** owner only, parent event exists, exact 2 fields, server timestamp.<br>**Update:** denied.<br>**Delete:** owner only. |

---

## 7. Business Rules and Algorithms

- **Daily Challenge Rotation (`EcoRepository.featuredIndex`):**
  - `LocalDate.now().getDayOfYear() % challengeCount` selects one featured challenge per day so all students see the same highlighted challenge on a given date.
  - Remaining challenges are sorted with uncompleted-today challenges first (`sortedBy { it.isCompletedToday }`).
- **Points & Anti-Double-Points (`EcoRepository.completeChallenge` & `CompletionUtils.documentId`):**
  - Each completion uses deterministic ID `{uid}_{challengeId}_{yyyy-MM-dd}`.
  - Inside `firestore.runTransaction`, the client reads `completions/{docId}` first: if `exists()`, it returns `false` without creating a proof or incrementing points. Otherwise it creates `completions/{docId}`, creates `proofs/{docId}`, and increments `users/{uid}.points` via `FieldValue.increment(points)`.
  - Challenges reset daily because tomorrow's date produces a new document ID.
- **Streak Calculation (`StreakCalculator.currentStreak` & `CompletionUtils.streak`):**
  - Collects unique `LocalDate` values from the user's `completions`.
  - Starts cursor at `today` if completed today, otherwise `today.minusDays(1)` (so yesterday's streak stays active until the end of today).
  - Counts backwards day by day while `days.contains(cursor)`.
- **Leaderboard Ranking & Tie-Breaking (`LeaderboardUtils.rankEntries`):**
  - Queries Firestore `users` ordered by `points` descending (`limit(20)`).
  - Sorts in Java by `points` descending, then `name` ascending (`compareToIgnoreCase`), then `currentUser` flag, and assigns sequential 1-based ranks (`1..20`).
  - If current user is not in the top 20, fetches `users/{uid}` and counts users with strictly greater points (`whereGreaterThan("points", myPoints).count()`), clamping outside-top rank to `>= 21` (or `20+` if count fails).
- **RSVP Counting (`EcoRepository.toggleRsvp` & `EventUtils`):**
  - Filters upcoming events (`startsAtMillis >= nowMillis`) sorted by `startsAtMillis` ascending, then `title` ascending (`compareToIgnoreCase`).
  - Single transaction checks `events/{id}/rsvps/{uid}`: if absent, creates RSVP doc and `FieldValue.increment(1)`; if present (and `attendees > 0`), deletes RSVP doc and `FieldValue.increment(-1)`.
- **Image Compression (`ImageUtils`):**
  - Applies EXIF rotation (`90`/`180`/`270` degrees).
  - Scales keeping aspect ratio so long side `<= 640 px` (`scaleDimensions`).
  - Steps JPEG quality through `{85, 75, 65, 55, 45, 35, 25, 15}` until size `<= 150 KB` (`153,600` bytes).
  - If still above `150 KB` at quality `15` (or above `200 KB`), falls back across max dimensions `{640, 480, 320}` and accepts `<= 200 KB` (`204,800` bytes); fails if still `> 200 KB`.

---

## 8. Design Decisions & Rationale

| Decision | Reason |
| --- | --- |
| Firestore transactions for completion + proof + points, and for RSVP + attendee count | Guarantees atomicity so a completion never exists without its proof photo or double-awards points, and `events.attendees` stays consistent with `rsvps/{uid}` documents. |
| Deterministic document IDs (`{uid}_{challengeId}_{yyyy-MM-dd}` and `rsvps/{uid}`) | Enforces one completion per challenge per day and one RSVP per user per event structurally in both client logic and security rules. |
| Storing compressed JPEG `Blob`s in `proofs/{id}` instead of Firebase Storage | Firebase Storage requires the paid Blaze billing plan; Firestore allows prototype image storage on the free Spark plan without adding Storage billing. |
| Separating `proofs/{id}` from `completions/{id}` + lazy `LruCache` loading | Keeps `completions` documents small and fast for Home progress/done checks and Profile stats, while Profile history fetches `proofs/{id}` only for visible rows (`ConcatAdapter` + 20-item `LruCache`). |
| Real-time `SnapshotListener` on Leaderboard and Events (removed in `onStop`/`onDestroyView`) | Automatically reflects point changes and RSVP count updates across devices while avoiding background listener leaks when the user leaves the screen. |
| Pinning Firebase BoM to `34.12.0` | Newer BoMs (`34.13.0`+ and `35.3.0`) bundle `firebase-auth` compiled with Kotlin metadata `2.3.0`/`2.4.0`, which fails to compile under the project's Kotlin `2.0.21`. |
| Single-field Firestore queries with in-memory sorting (`completions`, leaderboard ties) | Avoids composite index requirements (`FAILED_PRECONDITION`) for `completions` (`uid` + `date`) and `users` (`points` + `name`). |
| Retaining SQLite `users` table keyed strictly by `firebase_uid` | Provides instant header fallback while Firestore loads and avoids phone-number collisions across account switches. |

---

## 9. Security Rules (`firestore.rules`) Explained in Plain Words

- **Default rule:** Everything is denied (`allow read, write: if false`) unless matched below.
- **`users/{uid}`:** Any signed-in student can read user profiles (so the leaderboard works). A student can create only their own profile (and must start at `0` points) and update only their own profile (valid name, 10-digit Indian mobile, department, year). Points can only go up by the exact points of a new completion written in the same transaction. A completion's points must equal its challenge's points, and its date must be today (with time-zone slack), so back-dated completions are rejected. Nobody can delete user documents.
- **`challenges/{challengeId}`:** Any signed-in student can read challenges; nobody can create, edit, or delete challenges from the app.
- **`completions/{completionId}`:** A student can query only their own completion records (`uid == request.auth.uid`) and check before creating whether `{uid}_..._{date}` already exists. They can create a completion only for themselves, with valid fields and matching ID `uid_challengeId_date`. Updates and deletes are blocked.
- **`proofs/{proofId}`:** A student can read only their own proof documents and create one only for themselves under a valid `uid_challengeId_yyyy-MM-dd` ID, with exact fields (`uid`, `completionId`, `image`, `createdAt`), `image` as `bytes` up to `200 KB`, and server timestamp. Updates and deletes are blocked.
- **`events/{eventId}`:** Signed-in students can read events. Nobody can create or delete events from the app. A signed-in student can update **only** `attendees` (staying `>= 0`), and only by `+1` if their `rsvps/{uid}` doc does not exist before the write and exists after it, or `-1` if their `rsvps/{uid}` doc exists before and is deleted by the write.
- **`events/{eventId}/rsvps/{uid}`:** A student can read/list only their own RSVP docs (and check existence of their own doc even before creating it). They can create or delete only their own `rsvps/{uid}` doc on an existing event, with valid `uid` and server timestamp; updates are blocked.

---

## 10. Testing & Quality Checks

### Unit Tests (`app/src/test/java/com/ecotrack/campus/util/`)
Total observed unit tests: **29 passed, 0 failed, 0 errors, 0 skipped** (`./gradlew :app:testDebugUnitTest`).

| Test Class | Tests | What It Covers |
| --- | --- | --- |
| `ValidatorsTest` | 4 | Valid/invalid Indian mobile numbers (`[6-9]\d{9}`), full names (length 2–40, allowed characters), and 6-digit OTPs (`\d{6}`). |
| `StreakCalculatorTest` | 5 | Empty completions (0 streak), consecutive days ending today, streak surviving until end of today when last completion was yesterday, broken streak, and duplicate same-day completions. |
| `CompletionUtilsTest` | 5 | Deterministic `uid_challengeId_yyyy-MM-dd` document IDs + invalid argument checks, `proofs/{id}` path formatting/extraction, filtering completed IDs by date, streak calculation from `Completion` objects, and newest-first history sorting. |
| `ImageUtilsTest` | 4 | Aspect-ratio scaling to `640 px` for landscape/portrait/smaller images, step-down JPEG quality loop stopping under `150 KB`, accepting `150–200 KB` at lowest quality, and returning `null` above `200 KB`. |
| `LeaderboardUtilsTest` | 4 | Sorting points descending, case-insensitive name tie-breaking, capping at top 20 with 1-based ranks, finding current user in top 20 vs absent, and empty input. |
| `UserUtilsTest` | 4 | Strict `firebaseUid` matching (rejecting same-phone rows with different/null UID), ignoring mismatched local fallback when merging Firestore profile, preserving local ID when UID matches, and department/year formatting & splitting. |
| `EventUtilsTest` | 3 | Filtering out past events while keeping boundary/future events, chronological sorting + case-insensitive title tie-breaking, and safe RSVP attendee increment/decrement (`>= 0`). |

### Instrumented Tests
- `app/src/androidTest/` does not exist in the repository (`junit` and `espresso-core` dependencies are declared in `app/build.gradle.kts`, with no instrumented test classes written yet).

### Android Lint (`./gradlew :app:lintDebug`)
- Result: **0 errors, 43 warnings**:
  - `AndroidGradlePluginVersion` (3x) & `GradleDependency` (33x) in `gradle/libs.versions.toml`: newer versions exist for AGP, AndroidX libraries, Firebase BoM, JUnit, and Espresso (pinned intentionally).
  - `ExifInterface` (1x) in `ImageUtils.java`: suggests `androidx.exifinterface.media.ExifInterface` instead of `android.media.ExifInterface`.
  - `PluralsCandidate` (4x) in `strings.xml`: `%d` strings (`today_progress`, `points_value`, `points_plus`, `attendees_count`).
  - `ObsoleteSdkInt` (1x) on `res/mipmap-anydpi-v26` (`minSdk = 26`).
  - `UnusedResources` (1x) in `strings.xml`: `error_account_exists`.

### Manual Testing Status
- **Environment:** Testing has been performed on the **Android emulator only** (real-device multi-phone verification is not yet recorded in the repository).
- **Executed manual test log:** UNKNOWN: an executed manual test case log for Review 2 is not stored in the repository (`README.md` or test files).

---

## 11. Problems Met & How They Were Solved

*(Recorded from codebase comments, `README.md`, `firestore.rules`, and build files)*

1. **Firebase BoM vs. Kotlin `2.0.21` incompatibility:** Newer Firebase BoMs (`34.13.0`+ / `35.3.0`) include `firebase-auth` compiled with newer Kotlin metadata (`2.3.0`/`2.4.0`), failing Kotlin `2.0.21` compilation. Solved by pinning `firebaseBom = "34.12.0"` in `gradle/libs.versions.toml`.
2. **Firebase Storage billing requirement:** Firebase Storage requires a Blaze plan. Solved by shrinking/JPEG-compressing proof photos in `ImageUtils` (`<= 640 px`, target `< 150 KB`, max `200 KB`) and storing them as `Blob`s in `proofs/{completionId}` rather than using `firebase-storage`.
3. **Wrong local user greeting/initials after account switch:** Matching local SQLite `users` rows by `phone` (and a `UNIQUE(phone)` constraint) plus reading Home/Profile names only from SQLite caused stale names when switching accounts on the same number. Solved by removing `UNIQUE(phone)` on fresh schemas, matching strictly by `firebase_uid`, cleaning conflicting legacy rows on `SQLiteConstraintException`, validating `FirebaseAuth.currentUser.uid` in `SplashActivity`, and reading authoritative profiles from Firestore `users/{uid}` (`UserUtils`, `HomeFragment`, `ProfileFragment`).
4. **Pre-OTP query & client challenge seeding blocked by security rules:** Querying `users` by phone before OTP sign-in and batch-seeding `challenges` from the client fail under `firestore.rules`. Solved by moving the existing-account check to post-`signInWithCredential` (`AuthActivity` / `EcoRepository`) and catching `PERMISSION_DENIED` quietly in `seedChallengesInFirestore` with `EcoDbHelper.defaultChallenges()` fallback.
5. **Firestore rules blocking existence checks on non-existent docs:** Reading `resource.data.uid` when `resource == null` fails `PERMISSION_DENIED` inside `completeChallenge` and `observeUpcomingEvents`. Solved by splitting `get` and `list` rules on `completions` and `events/{id}/rsvps/{uid}` and allowing `resource == null` for owner-scoped `get`.
6. **Eager thumbnail loading in `NestedScrollView`:** A `wrap_content` `RecyclerView` inside `NestedScrollView` binds all history items at once. Solved by converting `ProfileFragment` to a top-level `RecyclerView` with `ConcatAdapter` and loading `proofs/{id}` lazily per bound visible row with a 20-item `LruCache` and view-tag checks.
7. **SQLite schema evolution:** Handled via `EcoDbHelper.onUpgrade` across `DB_VERSION` `1 -> 2 -> 3 -> 4` (adding `firebase_uid`, dropping `leaderboard_peers`, dropping `rsvps` and `events`).
8. **Edge-to-edge & Material 3 surface tinting:** Handled system bar / IME padding on Android 15 via `UiExtensions.applySystemBarInsets` and disabled M3 green surface elevation tinting via `elevationOverlayEnabled = false` and neutral `colorSurfaceContainer*` tokens in `themes.xml`.
9. **Gradle `8.10.2` JDK requirement:** Documented in `README.md` to configure Android Studio / CLI to use JDK 17 or JDK 21 (fails on JDK 25/26).

---

## 12. Known Limitations & Future Work

- **Known limitations:**
  - **Client-side points updates:** `users/{uid}.points` is incremented by the client, but rules tie every increase to a new same-day completion whose points match the challenge, so arbitrary point writes are rejected.
  - **Phone numbers readable by signed-in users:** `users/{uid}` stores `phone` alongside `name`, `department`, `year`, and `points`, and is readable by any signed-in user for leaderboard display. Splitting private PII into a separate owner-only collection is needed before broad release.
  - **Prototype photo storage in Firestore:** Storing compressed `Blob`s in `proofs/{id}` is a prototype workaround to avoid Blaze-plan Storage and is not intended for large-scale media hosting.
  - **No faculty/admin approval view:** Proof photos are displayed in the student's own history without moderation or approval workflows.
  - **Emulator-only verification so far:** Real multi-device testing and Review 2 screenshot capture remain pending.
- **Planned / Future Work:**
  - Admin/faculty review screen to approve/reject proof photos before awarding points and create campus events.
  - Split public leaderboard fields from private PII (`phone`) and move point increments server-side (Cloud Functions).
  - Migrate proof photos to Firebase Storage once billing is enabled.
  - Daily challenge reminder notifications (`WorkManager` + `POST_NOTIFICATIONS` on Android 13+).
  - Badges/achievements, dark theme, and Room/ViewModel/coroutines if offline architecture is expanded.

---

## 13. Setup Steps for a New Developer

1. Clone the repository and open the project folder in **Android Studio** (Ladybug 2024.2 or newer).
2. Set the Gradle JDK in Android Studio (**Settings → Build, Execution, Deployment → Build Tools → Gradle**) to **JDK 17 or JDK 21** (do not use JDK 25/26 with Gradle `8.10.2`).
3. Obtain `google-services.json` privately from a teammate and place it at `app/google-services.json` (`google-services.json` is in `.gitignore` and must never be committed).
4. If setting up a fresh Firebase project:
   - Register Android app `com.ecotrack.campus` and add your debug SHA-1 fingerprint (`./gradlew signingReport`).
   - Enable **Authentication → Sign-in method → Phone** (optionally configure test phone numbers for demoing without real SMS).
   - Create **Cloud Firestore**, publish `firestore.rules`, and manually create `challenges` (`c1`–`c8`) and `events` (`e1`–`e4`, with `startsAt` as `timestamp` and `attendees` as `number`).
5. Sync Gradle (without upgrading AGP `8.7.3`, Kotlin `2.0.21`, Gradle `8.10.2`, or Firebase BoM `34.12.0`).
6. Run unit tests (`./gradlew :app:testDebugUnitTest`), Lint (`./gradlew :app:lintDebug`), and launch the `app` configuration on an Android 8.0+ (API 26+) emulator or device.

---

## 14. Folder Structure

```text
EcoTrack-Android/
├── build.gradle.kts                      Root Gradle plugins (AGP, Kotlin, Google Services)
├── settings.gradle.kts                   Repositories and :app module include
├── firestore.rules                       Cloud Firestore Security Rules
├── README.md                             Project documentation and Review 2 setup guide
├── docs/
│   ├── PROJECT_CONTEXT.md                This factual reference sheet
│   └── screenshots/                      Review 1 PNGs (1_login.png .. 6_profile.png)
├── gradle/
│   ├── libs.versions.toml                Version catalog (plugins and library versions)
│   └── wrapper/gradle-wrapper.properties Gradle wrapper configuration (8.10.2)
└── app/
    ├── build.gradle.kts                  App module config (SDK 26..35, version 0.2.0-review2)
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml       Permissions, activities, FileProvider
        │   ├── java/com/ecotrack/campus/
        │   │   ├── data/
        │   │   │   ├── EcoDbHelper.java  SQLite schema (v4) & defaultChallenges()
        │   │   │   └── EcoRepository.java Firestore + local users mirror repository
        │   │   ├── model/                User, Challenge, Completion, LeaderboardEntry,
        │   │   │                         LeaderboardResult, CampusEvent
        │   │   ├── util/                 SessionManager, Validators, StreakCalculator,
        │   │   │                         ImageUtils, CompletionUtils, LeaderboardUtils,
        │   │   │                         UserUtils, EventUtils
        │   │   └── ui/
        │   │       ├── SplashActivity.kt, MainActivity.kt
        │   │       ├── auth/AuthActivity.kt
        │   │       ├── home/HomeFragment.kt, ChallengeAdapter.kt
        │   │       ├── proof/ProofUploadSheet.kt
        │   │       ├── leaderboard/LeaderboardFragment.kt, LeaderboardAdapter.kt
        │   │       ├── events/EventsFragment.kt, EventAdapter.kt
        │   │       ├── profile/ProfileFragment.kt, HistoryAdapter.kt
        │   │       └── common/UiExtensions.kt
        │   └── res/                      Layouts, Material 3 themes, colors, strings, drawables
        └── test/java/com/ecotrack/campus/util/
            ├── CompletionUtilsTest.java
            ├── EventUtilsTest.java
            ├── ImageUtilsTest.java
            ├── LeaderboardUtilsTest.java
            ├── StreakCalculatorTest.java
            ├── UserUtilsTest.java
            └── ValidatorsTest.java
```

---

## 15. Screenshots Available & Needed

- **Existing in `docs/screenshots/` (captured for Review 1):**
  - `1_login.png`
  - `2_home.png`
  - `3_proof_upload.png`
  - `4_leaderboard.png`
  - `5_events.png`
  - `6_profile.png`
- **Needed for Review 2 (`README.md` placeholders):**
  - `review2_1_login.png` — 6-digit Firebase Phone OTP entry screen (`AuthActivity`)
  - `review2_2_home.png` — Home screen with Firestore `users/{uid}` points & challenges
  - `review2_3_proof_upload.png` — Proof upload bottom sheet with photo preview
  - `review2_4_leaderboard.png` — Live Firestore top-20 leaderboard
  - `review2_5_events.png` — Firestore upcoming events with active RSVP toggle
  - `review2_6_profile.png` — Profile stats, streak, and lazily loaded `proofs/{id}` thumbnails

---

## 16. Open Items

- **Team members:** TO BE FILLED BY TEAM
- **Project guide name & designation:** TO BE FILLED BY TEAM
- **College / Department:** TO BE FILLED BY TEAM
- **Project / Review dates:** TO BE FILLED BY TEAM
- **Firestore database region & project console details:** UNKNOWN: Firestore region and Firebase project identifiers are not recorded in tracked source, `README.md`, `firestore.rules`, or build files (excluded intentionally from `README.md` and `.gitignore`).
