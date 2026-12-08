# A Seat at the Table: Progress and Next Tasks

**Last updated:** 7 December 2026, end of day 1 of 5
**Competition:** Ramadan non-profit competition, Social Good track. Application accepted. Day 1 = 7 Dec 2026, so the last build day is 11 Dec 2026.
**Idea:** help people who are alone in Ramadan find an open iftar seat with an approved family, mosque or student group. Research: [../../ramadan-problem-research.md](../../ramadan-problem-research.md) (idea #1).

---

## 1. Where we are

| Item | Status |
|---|---|
| Android app, all core screens | Done |
| Business rules + unit tests (16) | Done, all passing |
| Checked on emulator, screenshots | Done ([screenshots](screenshots)) |
| README | Done ([../README.md](../README.md)) |
| Git | Local repo at `C:\Code\npp-qa`, branch `main`, commits are local only. **Nothing pushed.** No remote set. |
| Backend | **Not started.** Data is in memory and resets when the app closes. |

### What works today (demo data)
- Sign in by email, or one-tap demo accounts: Aisha (guest), The Rahman family (approved host), The Ali family (host waiting for approval), Imam Yusuf (mosque admin).
- New profile setup: guest or host. Hosts pick a host type (family, mosque, student group) and a partner mosque, and start as **waiting for approval**.
- Seat list with filters: day (all, today, tomorrow), family friendly, sisters only, mosque iftars only (guests), my seats (hosts).
- Seat detail: the exact address is hidden until the host accepts. Request form with party size and a "salaam" message.
- Host: accept or decline requests (seat count goes down), offer new seats (only once approved).
- Mosque admin: approve or reject hosts who picked their mosque.
- Guest can cancel; cancelling an accepted request gives the seats back.
- Report a problem dialog, safety guide, sign out.

### Decisions made (do not redo)
- **Native Kotlin + Jetpack Compose.** Latest stable libraries only, versions checked on Google Maven / Maven Central on 7 Dec 2026. **Do not copy setup, versions or patterns from older apps.**
- **No environment picker and no build flavors.** One build.
- Material 3 Expressive, Navigation 3, Hilt, one ViewModel per screen with `StateFlow` UI state, `TextFieldState` text fields, Material Symbols icons (vector drawables in `res/drawable/ic_*.xml`).
- Brand colours live in `core/ui/theme/Theme.kt` (purple primary, warm sand background). Dynamic colour is supported but off.
- All business rules live in `FakeRepository` behind the `AppRepository` interface. A backend only needs a new `AppRepository` implementation bound in `core/data/DataModule.kt`.

### Versions in use (`gradle/libs.versions.toml`)
AGP 9.5.3, Kotlin 2.5.0, KSP 2.3.15, Gradle 9.9.3, Compose BOM 2026.12.00 (Material 3 1.5.0), Navigation 3 1.2.2, Lifecycle 2.11.1, Activity 1.13.0, Core 1.19.1, Splashscreen 1.2.0, Hilt 2.61 (+ androidx.hilt 1.4.0), Coroutines 1.11.0, Serialization 1.13.0, compileSdk 37.2, targetSdk 37, minSdk 26.

---

## 2. Gotchas found on day 1

1. **Gradle "Unable to establish loopback connection"** on this PC: the temp path contains `ANEEQK~1`. Before command-line builds, set:
   ```
   JAVA_HOME = C:\Program Files\Android\Android Studio\jbr
   TEMP = TMP = C:\Users\aneeqkhan\.gtmp
   JAVA_TOOL_OPTIONS = -Djdk.net.unixdomain.tmpdir=C:/Users/aneeqkhan/.gtmp
   ```
   From Claude Code's Bash tool, Gradle and adb also need the sandbox turned off (they open local sockets).
2. **Hilt 2.61 cannot read Kotlin 2.5 metadata.** Fixed by adding `ksp(libs.kotlin.metadata.jvm)` (version follows Kotlin). Remove when Hilt ships a newer reader.
3. **adb locks folders:** if the emulator or adb is first started from inside `app/build/...`, Gradle cannot clean test results. Start the emulator from your home folder. Fix: `adb kill-server`.
4. **`local.properties`** must use forward slashes: `sdk.dir=C\:/Users/aneeqkhan/AppData/Local/Android/Sdk` (gitignored).
5. **Emulator keyboard** may pop a "Try out your stylus" sheet when typing via adb. Not an app bug; avoid typing in scripted checks or press Cancel.
6. The Extended FAB ("Offer seats") does not show its text in a uiautomator dump; tap by coordinates (about 850, 1990 on the Medium Phone emulator).

### Handy commands
- Build and test: `.\gradlew testDebugUnitTest assembleDebug` (from `seat-at-the-table`)
- Emulator: `emulator -avd Medium_Phone_API_36.1 -no-snapshot-save -no-boot-anim -no-audio`
- Install and launch: `adb install -r app\build\outputs\apk\debug\app-debug.apk` then `adb shell am start -n com.seatatthetable.app/.MainActivity`
- Scripted taps and screenshots: `python tools\adb_ui.py tap "Aisha"`, `python tools\adb_ui.py shot 02-guest-seats`

---

## 3. Upcoming tasks

### Day 2 (next): Firebase backend
The user chose this as the day 2 focus.

**Needs the user first (Claude must not do these):**
- [ ] Create a Firebase project in the Firebase console (personal or team account) and add an Android app with package `com.seatatthetable.app`.
- [ ] Download `google-services.json` into `seat-at-the-table/app/` (it is gitignored).
- [ ] Enable Authentication (Email link and/or Google sign-in) and Firestore.

**Build work:**
- [ ] Look up the latest stable Firebase BoM, `google-services` plugin and Firebase versions at the time (do not guess).
- [ ] Add them to the version catalog; apply the `com.google.gms.google-services` plugin.
- [ ] `FirebaseRepository : AppRepository`. Keep `FakeRepository` for tests and demo mode.
- [ ] Firestore data model:
  - `users/{uid}`: name, email, role, area, mosqueId, hostType, approval, mosqueIftarOnly, isMosqueAdmin
  - `mosques/{id}`: name, area
  - `seats/{id}`: public fields only (host, date, time, area, totalSeats, seatsLeft, notes, tags)
  - `seats/{id}/private/details`: **address** (Firestore rules cannot hide single fields, so the address must live in its own document)
  - `requests/{id}`: seatId, hostId, guestId, guestName, partySize, message, status
  - `reports/{id}`
- [ ] **Security rules** that copy the FakeRepository rules: only approved hosts write seats; only the host answers a request; address readable only by the host or a guest with an ACCEPTED request; only the mosque admin of that mosque changes `approval`; users cannot set their own `approval` or `isMosqueAdmin`.
- [ ] Accept and cancel use a **Firestore transaction** so `seatsLeft` never goes wrong.
- [ ] Real-time listeners mapped to the existing `StateFlow`s (UI should not need changes).
- [ ] Sign-in: replace the email-only step with Firebase Auth. Keep the demo account buttons, but only in demo mode.
- [ ] Demo or real switch: a simple setting or build-time default inside the one build. **Not an environment picker and not flavors.**
- [ ] Seed script or admin screen for the 3 demo mosques.
- [ ] Optional: Firebase Emulator Suite for local testing (needs the `firebase` CLI through npm).
- [ ] Tests: keep the 16 unit tests green; add rules tests if the emulator is set up.

### Day 3: trust and reminders
- [ ] Reminder notification before iftar for accepted guests and hosts (WorkManager or FCM).
- [ ] "Thank your host" message after iftar.
- [ ] Reports go to the mosque admin (list screen for admins).
- [ ] Hosts can edit or remove a seat; guests are told if it is removed.

### Day 4: discovery and polish
- [ ] Map view of open seats (area level only, never the exact address).
- [ ] Empty, loading and error states for the network backend (Expressive `LoadingIndicator`).
- [ ] Accessibility pass: TalkBack labels, font scaling, contrast in dark mode.
- [ ] Tablet layout check (navigation rail).
- [ ] Real app icon.

### Day 5: demo and submit
- [ ] Launch partner: one real mosque or student group to seed real seats.
- [ ] Seed realistic demo data in Firebase.
- [ ] Record the 60-second demo (story in the research doc: Aisha, day 3 of Ramadan).
- [ ] Signed release APK; final README and screenshots.
- [ ] Push to a remote **only when the user asks**.

---

## 4. Rules to keep following
- Never push or open PRs unless the user asks. Commit locally as work goes.
- No em dashes in code, docs, commits or chat.
- Never put secrets in tracked files (`google-services.json` stays gitignored).
- This is a personal hackathon project. Use personal accounts only, never work accounts or work test users.
