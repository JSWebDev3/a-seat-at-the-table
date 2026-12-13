# A Seat at the Table: Progress and Next Tasks

**Last updated:** 13 December 2026 (submission day). **For the current state and what is left, read [HANDOFF.md](HANDOFF.md) first.**
**Competition:** Ramadan non-profit competition, Social Good track. Application accepted. Day 1 = 7 Dec 2026. **Submission deadline: Sun 13 Dec 2026, 11:59 pm ET.**
**Idea:** help people who are alone in Ramadan find an open iftar seat with an approved family, mosque or student group. Research: [../../ramadan-problem-research.md](../../ramadan-problem-research.md) (idea #1).

---

## Start here (next session)
0. **Read [HANDOFF.md](HANDOFF.md).** It has today's status, the open Appetize map crash, and the steps left before the deadline. The list below is older build notes.
1. Open the **Medium_Phone_API_36.1** emulator from Android Studio's Device Manager. It opens straight on our app. Do not cold boot it or wipe it (see "Emulator" in section 2).
2. Build and install: `.\gradlew testDebugUnitTest assembleDebug`, then `adb install -r app\build\outputs\apk\debug\app-debug.apk`. UI tests (emulator running): `.\gradlew connectedDebugAndroidTest`.
3. Waiting on the user:
   - the **Google Maps API key** (promised for 9 Dec, steps in "Map view" in section 3)
   - **charity or mosque umbrella, insurance, lawyer:** people work, not code (see [liability-research.md](liability-research.md))
   - **Firebase** (shelved) and the **signing key** for the release APK (the build is ready for it: copy `keystore.properties.example` to `keystore.properties` and fill it in)
4. Next build work, in order:
   - check the real map once the key is in
   - day 5 items in section 3
   - one TalkBack walk-through by a person with the phone (the automated checks are done, see "Accessibility checks" in section 1)
   - other ideas offered on 9 Dec, not started: demo prep (richer data, 60-second script, recorded video from the emulator), Urdu or Arabic
5. To demo the newest features:
   - **Data stays after a restart:** ask for a seat, close the app (swipe it away), open it again. You are still signed in and the request is there. Profile, "Reset demo data" brings back the sample data.
   - **Ride safety as Aisha:** Prayers, Al-Noor Taraweeh, three-dot menu on the Rahman family's ride: Report a problem, or Block. After a block the ride is gone. Profile, Blocked people: Unblock.
   - **Reports as Imam Yusuf:** Profile, Reports. Ride reports sit next to iftar reports, with "Remove ride".
   - **Safety screen:** "Call 911 first" card at the top. The button opens the phone app with 911 filled in; it does not call.
   - **Sign-up:** type a new email. "Create profile" stays off until "I am 18 or older" is ticked.
   - **Prayers tab as the Rahman family:** accept Omar's ride request, then offer a ride.
   - **Iftars, Map:** iftars grouped by area until the key is added.

---

## 1. Where we are

| Item | Status |
|---|---|
| Android app, all core screens | Done |
| Business rules + unit tests (67) | Done, all passing |
| UI tests on the emulator (9) | Done, all passing (10 Dec) |
| Six community features (countdown, table details, share my plans, waitlist, trusted host, repeat iftars) | Built and checked on the emulator 10 Dec |
| Data saved on the phone (survives a restart) | Done 9 Dec |
| Release build (R8 shrinking, signing from a local file) | Done 9 Dec. Needs the user's signing key for a Play Store build. |
| Day 3 to 4 features (no backend needed) | Done on 8 Dec (see below) |
| Map view (area pins) | Built 8 Dec, waiting for the Maps key |
| Prayers tab (Taraweeh, Jumuah, Eid) + free carpools | Built and checked on the emulator 8 Dec |
| Liability research | Done 8 Dec ([liability-research.md](liability-research.md)) |
| Ride safety: report, block, emergency card, 18+ sign-up | Built and checked on the emulator 9 Dec |
| Accessibility checks (labels, tap size, 200% font, dark mode contrast) | Done 9 Dec, fixes in. A spoken TalkBack walk-through still needs a person. |
| Checked on emulator, screenshots | Done ([screenshots](screenshots)) |
| README | Done ([../README.md](../README.md)) |
| Emulator | Fixed on 8 Dec: Medium_Phone_API_36.1 now opens on our app, not an old app from an earlier project. See section 2. |
| Git | Local repo at `C:\Code\npp-qa`, branch `main`, commits are local only. **Nothing pushed.** No remote set. |
| Backend | **Shelved for now (user's call on 8 Dec).** Demo data is saved on the phone (see "Added on day 3"). |

### What works today (demo data)
- Sign in by email, or one-tap demo accounts: Aisha (guest), The Rahman family (approved host), The Ali family (host waiting for approval), Imam Yusuf (mosque admin).
- New profile setup: guest or host. Hosts pick a host type (family, mosque, student group) and a partner mosque, and start as **waiting for approval**.
- Seat list with filters: day (all, today, tomorrow), family friendly, sisters only, mosque iftars only (guests), my seats (hosts).
- Seat detail: the exact address is hidden until the host accepts. Request form with party size and a "salaam" message.
- Host: accept or decline requests (seat count goes down), offer new seats (only once approved).
- Mosque admin: approve or reject hosts who picked their mosque.
- Guest can cancel; cancelling an accepted request gives the seats back.
- Report a problem dialog, safety guide, sign out.

### Added on day 2 (8 Dec)
- **Hosts edit or remove a seat** (pencil and bin icons on their seat). Edit can't go below seats already given out. Guests who asked are told; their request shows "Iftar cancelled".
- **Mosque admin reports:** Profile > Reports. Mark as handled, or remove the iftar. One demo report is seeded.
- **Updates screen** (bell on the Iftars screen, with a badge): requests, replies, changes, removals, thank-you notes, approvals.
- **Say thank you** after the iftar: bottom sheet with one-tap messages. The host sees it on the request and in Updates. A demo seat from yesterday lets Aisha try it straight away.
- **Iftar reminders** (WorkManager + notifications): guest 30 min before (with the address), host 1 hour before, thank-you nudge 2 hours after. Tapping one opens the iftar. Profile has an on/off switch and "Show a sample reminder" for the demo video. Notification permission is asked in context.
- **Iftar time is a real time now** (`LocalTime`), picked with the Material 3 time picker dialog.
- **Modern motion:** card-to-detail container transform and the host badge flies between screens (shared elements), shared-axis screen transitions on the expressive motion scheme, predictive back shrink, fade-through between tabs, FAB that shrinks to an icon on scroll and animates in and out, animated counts and status pills, address "unlock" animation, list item animations, haptics on accept and on thank you, splash exit animation.
- **Loading states:** Material 3 Expressive `LoadingIndicator` on first load and inside buttons while saving. The demo repository waits 450 ms per write so these show.
- **Tablets and foldables:** list and detail side by side (Navigation 3 list-detail scene); the navigation rail stays visible.
- **Badges** on the Requests tab: requests to answer (hosts) or hosts to thank (guests).
- **Accessibility:** headings on section titles, live count on steppers, clear labels on icon buttons and the bell.
- **Real app icon:** a round table with a crescent and four seats, one open (gold). Themed (monochrome) icon for Android 13+.
- **Prayers tab: Taraweeh, Jumuah and Eid places, with free carpools (built 8 Dec).**
  - Connected toggle for Taraweeh / Jumuah / Eid. Each place shows times, address (public, it's a mosque or Eid ground), parking, notes, sisters' section, wheelchair access, and a "Directions" button (opens the phone's maps app, no API key needed).
  - **Carpools:** approved hosts and mosque admins can offer a ride (day, leaving time, free seats, leaving-from area, pickup point, ride back too, sisters only). Riders ask for 1 to 3 seats with a salaam note. The driver accepts or declines. The **pickup point is shared only after the driver accepts** (same idea as the iftar address).
  - Rules (from the liability research): rides are **free** (no payments in the app), **one ride per driver per day** (Ontario carpool rule), and the driver must **confirm a valid licence and car insurance**. Jumuah rides only on Fridays, Eid rides only on Eid day, Taraweeh any night in the next two weeks.
  - Updates and a badge on the Prayers tab for ride requests, accepts, declines, cancels and removals. Removing a ride tells everyone who asked. The mosque admin of that place can also remove a ride.
  - Code: `core/data/Community.kt`, `FakeCommunityRepository.kt` (separate from iftars), `feature/prayers/`. Demo data: 3 Taraweeh, 3 Jumuah and 2 Eid places, 3 rides, 2 ride requests.
  - Not yet: a map of prayer places.
- **Map view (built 8 Dec, waiting for the key):** List / Map switch on the Iftars screen (Material 3 Expressive connected toggle buttons). The map shows one pin per area with the number of open iftars, inside a soft 1.5 km circle. Never an exact address. Tap a pin to see that area's iftars in a panel; tap one to open it. Areas the map does not know yet show as chips at the top. **Without a key** the Map view shows the same iftars grouped by area, with a "The map is almost ready" card, so the demo still works.

### Added on day 3 (9 Dec)
- **Report a problem for rides.** Three-dot menu on a ride (riders report the driver) and on each request row (the driver reports a rider who asked). Reports go to the team of the place's mosque **and** of the mosque that approved the driver. They show on the Reports screen next to iftar reports, with "Remove ride". The report dialog says "If someone is in danger, call 911 first."
- **Block.** Same menu. Works both ways: you don't see each other's iftars or rides, and you can't ask each other. Open requests between the two are closed (seats go back). Nobody is told who blocked whom. Profile, "Blocked people" lists them with Unblock.
- **Emergency card** at the top of Safety: "In an emergency, call 911 first", with a "Call 911" button that opens the phone app with 911 filled in (it never calls by itself). Safety also has new "For everyone" and "For rides" sections.
- **18+ rule at sign-up.** "I am 18 or older" must be ticked to create a profile, and the repository checks it too. Under 18: a parent or guardian makes the account and brings them as part of their group.
- **Code:** `core/ui/SafetyUi.kt` (report dialog, block dialog, three-dot menu, emergency card), `RideReport` and `canManageRide` in `Community.kt`, `blockedIds` on `User`, `blockUser` in both repositories. 9 new unit tests.

### Data saved on the phone, UI tests, release build (9 Dec, later)
- **Data survives a restart.** `core/data/LocalStore.kt` saves all iftar, ride and sign-in data to one JSON file with DataStore, a short moment after each change. On start it loads the file; the splash screen waits for it (a few milliseconds). A broken or old-format file is ignored and the app starts from the demo data. `SavedState.VERSION` must go up if the saved shape changes in a way old files can't load.
- **Reset demo data:** Profile, "Reset demo data" (with a confirm dialog) clears everything and signs out. Useful before a demo, and because the sample iftars are dated from the day the data was first made (after a few days, "today" iftars are in the past: reset to fix).
- **UI tests** in `app/src/androidTest` (Compose UI tests with Hilt). `TestDataModule` gives each test fresh demo data with no delay and never saves, so tests never touch demo data. Covered: a guest asks for a seat, a host posts an iftar, a host accepts a request, the full carpool loop (Aisha asks, signs out, the driver accepts her request), the 18+ rule on sign-up, and a start-up smoke test. The tests also check the data behind the screen, not just the text. Run with the emulator open: `.\gradlew connectedDebugAndroidTest`.
- **Accept and Decline buttons now say whose request they are** to TalkBack ("Accept Omar"), on iftar requests and ride requests. The UI tests found this: with two requests on screen, both buttons were just "Accept".
- **Release build:** R8 code and resource shrinking is on (release APK 2.4 MB, debug 17 MB). Checked on the emulator: sign-in, iftar detail, seat request, Prayers, restart with saved data, reset. Signing reads `keystore.properties` (gitignored) or `SEAT_KEYSTORE_FILE`, `SEAT_KEYSTORE_PASSWORD`, `SEAT_KEY_ALIAS`, `SEAT_KEY_PASSWORD`. Without them the release build is signed with the debug key (works on an emulator, refused by the Play Store) and Gradle prints a warning.
- **Code:** `LocalStore.kt` (with `DemoStore` interface and date serializers), `snapshot()` / `restore()` / `resetToDemo()` on both fake repositories, `@Serializable` on the models, `app/proguard-rules.pro`, `keystore.properties.example`. 4 new unit tests in `SavedStateTest`.

### Six community features (10 Dec)
- **Iftar time and countdown.** The top of the iftar list shows today's iftar time for your area and a live countdown ("In 2 h 14 min"). The time is worked out on the phone from the sunset (NOAA formula in `core/data/SunTimes.kt`, rounded up to the next minute), so no internet or prayer-time service is needed. It says "Sunset time. Check with your mosque." Sample iftars now use the real sunset time too.
- **Table details.** Hosts say which languages are spoken, food options (vegetarian, nut-free, gluten-free, dairy-free; all food is halal) and about the home (step-free entry, pets, small kids). Guests see these on the card and the detail ("At this table"), and can filter with **More filters** (first chip in the row): languages (any of), food (all of), step-free, no pets. Guests can add "Allergies or food needs" to a request; the host sees it on the request.
- **Share my plans.** Once a guest is accepted, a card lets them send the host name, mosque, date, time and address to a friend or family member with any app (Android share sheet). The app then adds a **"Home safe?"** reminder 3 hours after iftar. Nothing is sent by the app itself.
- **Waitlist.** A full iftar shows "Full: waitlist open". Guests can join the waitlist (with message and food needs) and see their place. When seats open (the host adds seats, an accepted guest cancels, or a block frees seats), the first group that fits moves up to a normal request, and the guest and host are told. Leaving the waitlist does not bother the host.
- **Trusted host badge.** A host with 3 or more thank-you notes gets a "Trusted host" pill. The detail shows "Welcomed N guests before, M thank-you notes". Sample history: Al-Noor is trusted; the Rahman family becomes trusted after Aisha says thank you for yesterday.
- **Repeat an iftar.** When offering seats, hosts can pick several days, "Next 7 days" or "Every Friday" (up to 14 days). The time follows the sunset each day unless the host sets a time. All days are checked first, so it posts all or nothing. A new iftar starts with the address and table details from the host's last one.
- **Also fixed:** the host's Requests tab now shows waiting requests first, then upcoming iftars, then past ones (newest first). Before, past accepted guests could sit above a waiting request.
- **Code:** `SunTimes.kt`, `Areas.iftarTime`, `FoodTag` / `Language` / `HomeTag` / `HostStats` / `waitlistPosition` in `Models.kt`, `postSeats`, `joinWaitlist`, `markPlansShared`, `promoteWaitlist` in `FakeRepository`, `MoreFiltersSheet`, `IftarCountdownCard`, `SharePlansCard` in `SeatsScreens.kt`. 13 new unit tests (`SunTimesTest`, `TableFeaturesTest`) and 3 new UI tests (waitlist, more filters, countdown).
- **Saved data:** new fields have defaults, so data saved before this change still loads. Use "Reset demo data" to get the new sample history.

### Accessibility checks (9 Dec)
How: `tools/a11y_scan.py` reads each screen's accessibility tree on the emulator and flags tappable things with no label or too small. `-r` prints what TalkBack reads, in order. `tools/contrast_check.py` checks every text and background pair in `Theme.kt` against WCAG AA (4.5:1 for text).
- **Labels and tap size:** all main screens for guest, host, driver and admin scan clean. Fixed: the switches on Profile, Offer seats and Offer ride had no label for TalkBack (the label was a separate text). The whole row is now one switch. Same fix for the licence checkbox on Offer ride.
- **Large font (200%):** fixed the bottom bar ("Requests" broke into two lines) and the Taraweeh / Jumuah / Eid toggle (cut off). They now shrink to fit (`FitText` in `Components.kt`). Everything else wraps and scrolls fine. Screenshots 50 to 54.
- **Dark mode and contrast:** all pairs pass in both themes after one fix: the light-mode green (`secondary`) was a little too light for the selected bottom bar label (4.2:1). Darkened from `#2E7D6B` to `#276E5E` (now 5.2:1). Screenshots 55 and 56.
- **TalkBack:** turned on and checked that focus works, but adb swipes do not count as TalkBack gestures, so a spoken walk-through needs a person with the phone. The reading order from `a11y_scan.py -r` looks right (name, time, menu, details, main button).

### Decisions made (do not redo)
- **Native Kotlin + Jetpack Compose.** Latest stable libraries only, versions checked on Google Maven / Maven Central on 7 Dec 2026. **Do not copy setup, versions or patterns from older apps.**
- **No environment picker and no build flavors.** One build.
- Material 3 Expressive, Navigation 3, Hilt, one ViewModel per screen with `StateFlow` UI state, `TextFieldState` text fields, Material Symbols icons (vector drawables in `res/drawable/ic_*.xml`).
- Brand colours live in `core/ui/theme/Theme.kt` (purple primary, warm sand background). Dynamic colour is supported but off.
- All business rules live in `FakeRepository` behind the `AppRepository` interface. A backend only needs a new `AppRepository` implementation bound in `core/data/DataModule.kt`.

### Versions in use (`gradle/libs.versions.toml`)
AGP 9.5.3, Kotlin 2.5.0, KSP 2.3.15, Gradle 9.9.3, Compose BOM 2026.12.00 (Material 3 1.5.0), Navigation 3 1.2.2, Material 3 adaptive Navigation 3 1.3.0, WorkManager 2.12.0, Lifecycle 2.11.1, Activity 1.13.0, Core 1.19.1, Splashscreen 1.2.0, Hilt 2.61 (+ androidx.hilt 1.4.0), Maps Compose 9.0.1, Play services Maps 20.1.0, Coroutines 1.11.0, Serialization 1.13.0, compileSdk 37.2, targetSdk 37, minSdk 26.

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
5. **Emulator keyboard** may pop a "Try out your stylus" sheet or a handwriting toolbar that eats typed text. Not an app bug. Fix on the emulator: `adb shell settings put secure stylus_handwriting_enabled 0` (done on Medium_Phone on 8 Dec). After typing with `adb_ui.py text`, close the keyboard (`adb shell input keyevent 4`) before tapping lower on the screen, or the taps land on keys.
9. **Black screenshots** mean the emulator screen went to sleep. Wake it with `adb shell input keyevent 224`. The screen timeout was set to 30 minutes on 9 Dec.
10. **Tapping a dialog right as it opens** can land outside it and close it. Wait a second after opening a dialog before tapping inside it.
6. The "Offer seats" FAB now has a content description, so `python tools\adb_ui.py tap "Offer seats"` works. The tool also matches content descriptions, and `=TEXT` taps an exact match (useful when a dialog title and its button share a word).
7. **Checking animations:** screenshots are too slow for transitions. Slow them down with `adb shell settings put global animator_duration_scale 10`, take screenshots, then set it back to `1`.
8. **Tablet check without a tablet emulator:** `adb shell wm size 2400x1600` and `adb shell wm density 240`, then `wm size reset` and `wm density reset`.

### Emulator (fixed on 8 Dec, read before touching it)
**What the user saw:** the Medium_Phone emulator opened on an app from an earlier project, showing its environment picker. Our app never had a picker.

**Why:** the emulator starts from a saved Quick Boot snapshot. That snapshot was from 24 March 2026 and had that other app open on its environment picker.

**Fix:** our app was opened and a new snapshot was saved (`adb emu avd snapshot save default_boot`), then checked by closing and restarting the emulator. It now opens on our sign-in screen in about 20 seconds. The other app is still installed on the emulator; only the saved screen changed.

**Things to know:**
1. **Cold boots crash on this PC.** Any cold boot (or `-wipe-data`) of the Android 36.1 image loops forever: `surfaceflinger` aborts with `hasReadColorBufferDma` every few seconds. Tried and failed: GPU on, software graphics (`swiftshader_indirect`), `-feature -GLDMA,-GLDMA2`. Medium_Phone works only because it restores its snapshot. **Never cold boot or wipe Medium_Phone.**
2. **Quick Boot saves on close.** Whatever app is open when you close the emulator is what you see next time. Open our app before closing. Or start it with `-no-snapshot-save` so the saved screen never changes.
3. **Animations:** the old snapshot had window and transition animations set to 0 (probably for test automation). They are set back to 1 now. If transitions look missing, check `adb shell settings get global transition_animation_scale`.
4. **Android 17 emulator:** "Seat at the Table (Android 17)" (`Seat_Android_17`, image `android-37.0` Google Play x86_64, emulator 37.3.10) was created on 8 Dec but hangs on the Google logo before Android starts (adb stays "offline"). Kept in Device Manager in case a later emulator update fixes it. Google has no 37.1 or 37.2 phone image yet.
5. **Backup:** the old snapshot is at `C:\Users\aneeqkhan\.android\avd\Medium_Phone_snapshot_backup_2026-03-24` (2.1 GB). To restore it, close the emulator and copy it back over `Medium_Phone.avd\snapshots\default_boot`. Safe to delete if nobody needs it.
6. **The AVD name is `Medium_Phone_API_36.1`** (not `Medium_Phone`), even though its folder is `Medium_Phone.avd`.
7. **Always put a time limit on boot waits** in scripts. A wait loop with no limit ran for 1.5 hours on 8 Dec while the emulator was boot looping.

### Handy commands
- Build and test: `.\gradlew testDebugUnitTest assembleDebug` (from `seat-at-the-table`)
- If a test build fails with "Number of loaded files in snapshots differs" (KSP cache, happens after a release build): delete `app\build\kspCaches\debugAndroidTest` and run again.
- UI tests (emulator open): `.\gradlew connectedDebugAndroidTest`. One class: add `-Pandroid.testInstrumentationRunnerArguments.class=com.seatatthetable.app.MainFlowsTest`
- Release APK: `.\gradlew assembleRelease`, output `app\build\outputs\apk\release\app-release.apk`
- Emulator: `emulator -avd Medium_Phone_API_36.1 -no-snapshot-save -no-audio` (start it from your home folder; never `-wipe-data`)
- Install and launch: `adb install -r app\build\outputs\apk\debug\app-debug.apk` then `adb shell am start -n com.seatatthetable.app/.MainActivity`
- Scripted taps and screenshots: `python tools\adb_ui.py tap "Aisha"`, `python tools\adb_ui.py shot 02-guest-seats`
- Accessibility scan of the open screen: `python tools\a11y_scan.py NAME -r`. Contrast: `python tools\contrast_check.py`
- Large font: `adb shell settings put system font_scale 2.0` (back with `1.0`). Dark mode: `adb shell cmd uimode night yes` (back with `no`).

---

## 3. Upcoming tasks

### Firebase backend (shelved on 8 Dec, pick up when the user says)
The user first chose this for day 2, then asked to shelve it and do the other items first.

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
- [ ] Tests: keep the 67 unit tests and the UI tests green; add rules tests if the emulator is set up.

### Day 3: trust and reminders
- [x] Reminder notification before iftar for accepted guests and hosts (WorkManager, local). FCM push comes with the backend.
- [x] "Thank your host" message after iftar.
- [x] Reports go to the mosque admin (list screen for admins).
- [x] Hosts can edit or remove a seat; guests are told if it is removed.

### Day 4: discovery and polish
- [x] Map view of open seats, area pins on Google Maps (built 8 Dec). Area coordinates live in `core/data/Areas.kt` (demo city: Toronto). Tested without a key only.
- [ ] **Add the Google Maps key (user, 9 Dec)** and check the real map on the emulator.

#### Map view: adding the key (simple steps)
1. In Google Cloud console, pick or make a project (personal or team) and turn on billing.
2. Turn on **Maps SDK for Android** for that project.
3. Make an API key. Under **Application restrictions** pick **Android apps** and add:
   - Package name: `com.seatatthetable.app`
   - SHA-1 (this PC's debug key): `E9:A5:5B:13:CC:85:87:80:4A:92:7D:D3:21:E5:4E:B5:19:3C:75:50`
   Under **API restrictions** pick only **Maps SDK for Android**.
4. Open `seat-at-the-table/local.properties` (it is gitignored) and add one line: `MAPS_API_KEY=your-key-here`
5. Rebuild and install. The Map view now shows the real map. Nothing else needs to change.
- Never commit the key. It only lives in `local.properties` (or the `MAPS_API_KEY` environment variable).
- The release APK will have its own SHA-1 once the signing key is decided; add it to the same API key then.
- New seats with an area name that is not in `Areas.kt` still show up, as chips above the map. Add more areas there if needed.

#### Google Maps cost (checked 8 Dec 2026)
| What | Free | After that |
|---|---|---|
| Map in an Android app (Maps SDK for Android) | Unlimited | Free |
| Address lookup (Geocoding) | 10,000 a month | $5.00 per 1,000 |
| Place search (Places Autocomplete) | 10,000 a month | $2.83 per 1,000 |
| Place details (Essentials) | 10,000 a month | $5.00 per 1,000 |

- Even the free map needs a Google Cloud **billing account with a card** and an API key. That must be set up by the user, not Claude.
- For our use (area pins from fixed coordinates, no address search) the cost would be **$0**.
- Sources: [Google Maps pricing](https://developers.google.com/maps/billing-and-pricing/pricing), [Maps SDK for Android usage and billing](https://developers.google.com/maps/documentation/android-sdk/usage-and-billing).
- [x] Empty and loading states (Expressive `LoadingIndicator`). Error states come with the network backend.
- [x] Accessibility pass, first round: headings, labels, live regions.
- [x] Accessibility pass, second round (9 Dec): label and tap size scan, 200% font, dark mode contrast. Still to do: a spoken TalkBack walk-through by a person.
- [x] Tablet layout check: navigation rail plus list-detail two-pane.
- [x] Real app icon (adaptive + themed).

### Prayers and carpools (added 8 Dec)
- [x] Taraweeh, Jumuah and Eid places with times, address, directions.
- [x] Free carpools: offer, ask, accept or decline, cancel, remove, updates, badge.
- [x] Liability research ([liability-research.md](liability-research.md)) and the first rules from it (free rides, one ride a day, licence and insurance confirmation).
- [x] Report a problem and block for rides; emergency card ("Call 911 first") in Safety (9 Dec).
- [x] 18+ rule at sign-up; minors only with a parent or guardian (9 Dec).
- [ ] Ask the user: run under a registered charity or a mosque's umbrella? (Needs a lawyer and an insurance broker, see the research.)
- [ ] Firestore model for places, carpools and ride requests when the backend comes back (pickup point in its own private document, like the address).

### Day 5: demo and submit
- [ ] Launch partner: one real mosque or student group to seed real seats.
- [ ] Seed realistic demo data in Firebase.
- [x] Submission text for every portal field, with character counts checked: [SUBMISSION.md](SUBMISSION.md) (10 Dec). Includes the before-you-submit checklist.
- [x] Demo video script, 8 scenes, under 4 minutes: [DEMO-VIDEO-SCRIPT.md](DEMO-VIDEO-SCRIPT.md) (10 Dec).
- [ ] **User:** record the video, upload to YouTube as Unlisted.
- [x] **User:** Appetize account and first upload (13 Dec). The app runs there, but the Map tab crashed on Appetize's Pixel 7 / Android 13 (probably an old copy of Google Play services; Appetize hides device logs unless you are signed in as the owner).
- [x] Fix (13 Dec): the Map tab checks Google Play services first. If it is missing or too old, it shows the same iftars as an area list with a short note, instead of crashing. Tested on the emulator with Play services turned off.
- [ ] **User:** upload the new release APK to the same Appetize app (keeps the same link), then check the Map tab there.
- [x] Release build set up: R8 shrinking, signing read from `keystore.properties` or env vars (9 Dec).
- [ ] Signed release APK: **needs the user's key** (where it lives is the user's call; never committed). Then add the release SHA-1 to the Maps key.
- [ ] Final README and screenshots.
- [ ] Push to a remote **only when the user asks**.

---

## 4. Rules to keep following
- Never push or open PRs unless the user asks. Commit locally as work goes.
- No em dashes in code, docs, commits or chat.
- Never put secrets in tracked files (`google-services.json` stays gitignored).
- Never cold boot or wipe the Medium_Phone emulator, and time-limit every wait (section 2).
- This is a personal hackathon project. Use personal accounts only, never work accounts or work test users.
