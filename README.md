# A Seat at the Table

No one should break their fast alone. This Android app helps people who are alone in Ramadan (new Muslims, students, newcomers, people living alone) find an open iftar seat with a family, a mosque or a student group near them.

Built for the Ramadan non-profit competition, **Social Good** track. The research behind the idea is in [../ramadan-problem-research.md](../ramadan-problem-research.md).

| Sign in | Open seats | Seat detail | Host view |
|---|---|---|---|
| ![](docs/screenshots/01-sign-in.png) | ![](docs/screenshots/02-guest-seats.png) | ![](docs/screenshots/03-seat-detail.png) | ![](docs/screenshots/06-host-accepted.png) |

| Accepted (address shown) | Waiting for approval | Mosque approvals | Offer seats |
|---|---|---|---|
| ![](docs/screenshots/07-guest-accepted.png) | ![](docs/screenshots/08-pending-host.png) | ![](docs/screenshots/10-approvals.png) | ![](docs/screenshots/11-post-seats.png) |

## How it works

1. **Hosts** (a family, a mosque or a student group) pick a partner mosque when they sign up.
2. The **mosque admin approves** the host. Until then, the host cannot post seats.
3. Approved hosts **offer seats**: day, time, how many seats, area, the exact address, and notes.
4. **Guests** browse open seats and send a request (how many people, plus an optional "salaam" message).
5. The host **accepts or declines**. The guest only sees the **exact address after being accepted**.
6. Safety: "Mosque iftars only" option for a guest's first visit, a "Report a problem" button, and a safety guide.

## Try it (demo accounts)

The sign-in screen has four one-tap demo accounts:

| Account | What to try |
|---|---|
| Aisha (guest) | Browse seats, filter, send a request, see the address once accepted |
| The Rahman family (approved host) | See requests, accept or decline, offer new seats |
| The Ali family (host waiting for approval) | See the "waiting for approval" banner |
| Imam Yusuf (mosque admin) | Profile > Host approvals: approve the Ali family |

You can also type any new email to create your own guest or host profile.

**Demo mode:** all data lives in memory on the phone and resets when the app closes. There is no backend yet.

## Tech stack

Latest stable versions as of 7 Dec 2026, all in [gradle/libs.versions.toml](gradle/libs.versions.toml).

| Area | Choice |
|---|---|
| Language and UI | Kotlin 2.5, Jetpack Compose (BOM 2026.12.00) |
| Design | Material 3 Expressive (`MaterialExpressiveTheme`, expressive motion, flexible app bars, shape-morphing buttons, `MaterialShapes` badges), Material Symbols icons |
| Navigation | Navigation 3 with type-safe `@Serializable` keys, adaptive `NavigationSuiteScaffold` (bottom bar on phones, rail on tablets), predictive back |
| Architecture | One ViewModel per screen exposing a `StateFlow` UI state, Hilt for dependency injection, repository interface |
| Text input | State-based `TextFieldState` text fields |
| Other | Splash screen API, edge to edge, dynamic colour ready (off by default to keep the brand colours) |
| Build | AGP 9.5, Gradle 9.9, version catalog, single build (no flavors, no environment picker) |
| Tests | JUnit, kotlinx-coroutines-test, Turbine |

### Project layout

```
app/src/main/java/com/seatatthetable/app/
  core/data/        models, AppRepository interface, FakeRepository (demo data + all business rules), filters
  core/ui/          theme, shared components, Messenger (snackbars)
  navigation/       Navigation 3 keys and the app shell
  feature/auth/     sign in, profile setup, session
  feature/seats/    seat list, seat detail, offer seats
  feature/requests/ guest and host request lists
  feature/profile/  profile, host approvals, safety guide
```

All business rules (who can post, seat counts, address privacy, approvals) live in `FakeRepository` and are covered by unit tests. A real backend only needs a new `AppRepository` implementation, bound in `core/data/DataModule.kt`.

## Build and run

Open the `seat-at-the-table` folder in Android Studio and press Run. Or from a terminal:

```powershell
.\gradlew testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

**Windows note:** if Gradle fails with `Unable to establish loopback connection`, your temp folder path has a short `~1` name in it. Point TEMP and TMP at a plain folder first, for example:

```powershell
$env:TEMP="C:\gtmp"; $env:TMP="C:\gtmp"; $env:JAVA_TOOL_OPTIONS="-Djdk.net.unixdomain.tmpdir=C:/gtmp"
```

## Next steps (days 2 to 5)

Full status, build gotchas and the day by day task list are in [docs/PROGRESS.md](docs/PROGRESS.md).

- Real backend (for example Firebase Auth and Firestore) behind `AppRepository`
- Reminder before iftar, and a "thank your host" message after
- Map view of open seats
- Launch partner: one real mosque or student group to seed real seats
