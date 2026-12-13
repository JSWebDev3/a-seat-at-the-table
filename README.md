# A Seat at the Table

No one should break their fast alone. This Android app helps people who are alone in Ramadan (new Muslims, students, newcomers, people living alone) find an open iftar seat with a family, a mosque or a student group near them.

Built for the Ramadan non-profit competition, **Social Good** track. The research behind the idea is in [../ramadan-problem-research.md](../ramadan-problem-research.md).

| Sign in | Open seats | Seat detail | Host view |
|---|---|---|---|
| ![](docs/screenshots/01-sign-in.png) | ![](docs/screenshots/02-guest-seats.png) | ![](docs/screenshots/03-seat-detail.png) | ![](docs/screenshots/06-host-accepted.png) |

| Accepted (address shown) | Waiting for approval | Mosque approvals | Offer seats |
|---|---|---|---|
| ![](docs/screenshots/07-guest-accepted.png) | ![](docs/screenshots/08-pending-host.png) | ![](docs/screenshots/10-approvals.png) | ![](docs/screenshots/11-post-seats.png) |

| Say thank you | Iftar reminder | Updates | Mosque reports |
|---|---|---|---|
| ![](docs/screenshots/16-thank-you-sheet.png) | ![](docs/screenshots/19-reminder-sample.png) | ![](docs/screenshots/21-host-updates.png) | ![](docs/screenshots/29-admin-reports.png) |

| Map view (by area, until the Maps key is added) | List with the List / Map switch |
|---|---|
| ![](docs/screenshots/31-map-no-key.png) | ![](docs/screenshots/32-list-with-toggle.png) |

| Prayers (Taraweeh, Jumuah, Eid) | Driver: answer a ride request | Rider: accepted, pickup shown | Ask for a ride |
|---|---|---|---|
| ![](docs/screenshots/33-prayers-taraweeh.png) | ![](docs/screenshots/35-driver-request.png) | ![](docs/screenshots/37-rider-accepted.png) | ![](docs/screenshots/38-ask-ride-dialog.png) |

| Report or block on a ride | Block, said plainly | Safety: call 911 first | Sign-up: 18 or older |
|---|---|---|---|
| ![](docs/screenshots/40-ride-menu.png) | ![](docs/screenshots/42-block-confirm.png) | ![](docs/screenshots/45-safety-emergency.png) | ![](docs/screenshots/47-signup-18plus.png) |

| Large font (200%) | Large font: report dialog | Dark mode | Dark mode: Safety |
|---|---|---|---|
| ![](docs/screenshots/51-bigfont-prayers.png) | ![](docs/screenshots/54-bigfont-report-dialog.png) | ![](docs/screenshots/55-dark-place.png) | ![](docs/screenshots/56-dark-safety.png) |

Tablet: list and detail side by side.

![](docs/screenshots/30-tablet-list-detail.png)

## How it works

1. **Hosts** (a family, a mosque or a student group) pick a partner mosque when they sign up.
2. The **mosque admin approves** the host. Until then, the host cannot post seats.
3. Approved hosts **offer seats**: day, time, how many seats, area, the exact address, and notes.
4. **Guests** browse open seats and send a request (how many people, plus an optional "salaam" message).
5. The host **accepts or declines**. The guest only sees the **exact address after being accepted**.
6. Safety: "Mosque iftars only" option for a guest's first visit, a "Report a problem" button, and a safety guide.
7. **Reminders:** 30 minutes before iftar (with the address), and a nudge after to **say thank you** to the host.
8. Hosts can **edit or remove** a seat; guests who asked are told. Mosque admins see **reports** and can remove an iftar.
9. **Map view:** one pin per area with the number of open iftars, inside a soft circle. Never an exact address.
10. **Prayers and rides:** Taraweeh, Jumuah and Eid places near you, with **free carpools** from mosque-approved drivers. The pickup point is shared only after the driver accepts. One ride per driver per day, and drivers confirm a valid licence and insurance.
11. **Report and block on rides:** riders can report the driver, and drivers can report a rider. Reports go to the mosque teams, who can remove the ride. **Block** works both ways: you stop seeing each other's iftars and rides, and open requests between you are closed. Unblock any time in Profile.
12. **Adults only:** accounts are for people 18 or older. Children come along with a parent or guardian. The Safety screen starts with **"In an emergency, call 911 first"**.
13. **Iftar countdown:** the iftar list starts with today's iftar time for your area and a countdown. It is worked out on the phone from the sunset, with a note to check with your mosque.
14. **Table details:** languages spoken, food options (all halal) and the home (step-free, pets, small kids). Guests filter by them with **More filters** and can add allergies or food needs to a request.
15. **Share my plans:** once accepted, a guest can send the iftar details to someone they trust, and gets a "Home safe?" reminder after.
16. **Waitlist:** full iftars take a waitlist. When seats open, the first group that fits moves up and both sides are told.
17. **Trusted host:** hosts with 3 or more thank-you notes get a badge, and guests see how many people they have welcomed.
18. **Repeat iftars:** hosts can post on several days at once ("Next 7 days", "Every Friday"), with the time following the sunset each day.
19. **Accessible:** every button has a label for TalkBack, tap targets are big enough, labels stay whole at 200% font size, and every colour pair passes WCAG AA contrast in light and dark mode (checked with `tools/a11y_scan.py` and `tools/contrast_check.py`).

## Try it (demo accounts)

The sign-in screen has four one-tap demo accounts:

| Account | What to try |
|---|---|
| Aisha (guest) | See the iftar countdown. Browse seats, use More filters (try Somali), send a request with food needs. Tomorrow: join the waitlist for the full Rahman iftar. My requests: say thank you for yesterday's iftar (the Rahman family then shows "Trusted host"), and "Share my plans" on an accepted iftar. Prayers: report or block a driver from the three-dot menu on a ride |
| The Rahman family (approved host) | See requests, accept or decline, offer new seats on several days ("Every Friday"). Add seats to tomorrow's full iftar to move a waitlisted guest up. Prayers: accept Omar's ride request, offer a ride |
| The Ali family (host waiting for approval) | See the "waiting for approval" banner |
| Imam Yusuf (mosque admin) | Profile > Host approvals: approve the Ali family. Profile > Reports: handle iftar and ride reports |

You can also type any new email to create your own guest or host profile.

**Demo mode:** there is no backend yet. All data is saved on the phone, so it stays after the app closes. Profile, "Reset demo data" brings back the sample data.

## Tech stack

Latest stable versions as of 7 Dec 2026, all in [gradle/libs.versions.toml](gradle/libs.versions.toml).

| Area | Choice |
|---|---|
| Language and UI | Kotlin 2.5, Jetpack Compose (BOM 2026.12.00) |
| Design | Material 3 Expressive (`MaterialExpressiveTheme`, expressive motion, flexible app bars, shape-morphing buttons, `LoadingIndicator`, `MaterialShapes` badges, time picker dialog, bottom sheet), Material Symbols icons, adaptive + themed app icon |
| Motion | Shared element container transform (card to detail), shared-axis screen transitions, predictive back, fade-through tabs, animated FAB, animated content and list items, haptics |
| Navigation | Navigation 3 with type-safe `@Serializable` keys, list-detail scenes on tablets, adaptive `NavigationSuiteScaffold` (bottom bar on phones, rail on tablets), predictive back |
| Background work | WorkManager for iftar reminders, notification deep links |
| Maps | Maps Compose 9 (Google Maps SDK for Android): area pins, circles, composable markers. Key from `local.properties`, never in git |
| Architecture | One ViewModel per screen exposing a `StateFlow` UI state, Hilt for dependency injection, repository interface |
| Text input | State-based `TextFieldState` text fields |
| Other | Splash screen API, edge to edge, dynamic colour ready (off by default to keep the brand colours) |
| Build | AGP 9.5, Gradle 9.9, version catalog, single build (no flavors, no environment picker) |
| Saving | DataStore with kotlinx.serialization JSON (demo data survives a restart) |
| Tests | JUnit, kotlinx-coroutines-test, Turbine (67 unit tests). Compose UI tests with Hilt on the emulator (9 tests). Accessibility scan and WCAG contrast check scripts in `tools/` |
| Release | R8 code and resource shrinking (2.4 MB APK), signing from a local `keystore.properties` |

### Project layout

```
app/src/main/java/com/seatatthetable/app/
  core/data/        models, AppRepository interface, FakeRepository (demo data + all business rules), filters
  core/ui/          theme, shared components, Messenger (snackbars)
  navigation/       Navigation 3 keys and the app shell
  feature/auth/     sign in, profile setup, session
  feature/seats/    seat list, seat detail, offer seats
  feature/requests/ guest and host request lists
  feature/profile/  profile, host approvals, reports, safety guide
  feature/updates/  in-app updates (requests, replies, thank-you notes)
  feature/prayers/  Taraweeh, Jumuah and Eid places, carpools, offer a ride
  core/reminders/   reminder planning, WorkManager worker, notifications, deep links
```

All business rules (who can post, seat counts, address privacy, approvals) live in `FakeRepository` and are covered by unit tests. A real backend only needs a new `AppRepository` implementation, bound in `core/data/DataModule.kt`.

## Build and run

Open the `seat-at-the-table` folder in Android Studio and press Run. Or from a terminal:

```powershell
.\gradlew testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

**UI tests** (with the emulator open): `.\gradlew connectedDebugAndroidTest`. Each test starts from fresh demo data and never touches what you saved on the phone.

**Release build:** `.\gradlew assembleRelease`. To sign it for the Play Store, copy `keystore.properties.example` to `keystore.properties` (gitignored) and fill it in. Never commit the key or its passwords. Without that file the release build uses the debug key, which is fine for trying it on an emulator.

**Google Maps key (optional):** add `MAPS_API_KEY=your-key` to `local.properties` (gitignored). Without it the app still builds, and the Map view lists open iftars by area instead. Setup steps are in [docs/PROGRESS.md](docs/PROGRESS.md) ("Map view: adding the key").

**Emulator:** use the Medium Phone (API 36.1) emulator from Android Studio's Device Manager. On the build PC, cold booting the emulator crashes, so it relies on its saved Quick Boot snapshot. Don't wipe it. Details are in [docs/PROGRESS.md](docs/PROGRESS.md), section 2.

**Windows note:** if Gradle fails with `Unable to establish loopback connection`, your temp folder path has a short `~1` name in it. Point TEMP and TMP at a plain folder first, for example:

```powershell
$env:TEMP="C:\gtmp"; $env:TMP="C:\gtmp"; $env:JAVA_TOOL_OPTIONS="-Djdk.net.unixdomain.tmpdir=C:/gtmp"
```

## Next steps (days 3 to 5)

Current status and what is left: [docs/HANDOFF.md](docs/HANDOFF.md). Full history, build gotchas and the day by day task list: [docs/PROGRESS.md](docs/PROGRESS.md).

- Add the Google Maps key so the map view shows the real map (built and waiting for the key)
- The legal and insurance steps in [docs/liability-research.md](docs/liability-research.md) (report, block and the 18+ rule are built)
- Real backend (for example Firebase Auth and Firestore) behind `AppRepository` (on hold for now)
- Launch partner: one real mosque or student group to seed real seats
- Signed release APK (the build is ready, it needs the signing key) and a 60-second demo video
