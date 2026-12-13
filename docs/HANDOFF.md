# Handoff: A Seat at the Table

**Written:** Sun 13 Dec 2026, late morning (Toronto time).
**Deadline:** **today, Sun 13 Dec 2026, 11:59 pm ET** (Ramadan Global Buildathon on BuildGood, Social Good track). You can edit the submission until the deadline, even after you submit.
**Read this first.** It says where everything is and what is left. Longer history and build notes are in [PROGRESS.md](PROGRESS.md).

---

## 1. Status at a glance

| Area | Status |
|---|---|
| Android app | Done. All features built, checked on the emulator. |
| Tests | 67 unit tests and 9 UI tests, all passing (13 Dec). |
| Release APK | Built 13 Dec with the Maps key, signed with the debug key (fine for Appetize, not for the Play Store). |
| Appetize (live app link) | **https://appetize.io/app/b_dah6i5jvujdsxcnj2no7oeigoa** (new account, uploaded 13 Dec 1:31 pm). Use this link in the portal. **Everything works, including the real Google map** (checked 13 Dec). Older links are not used: b_z5sffs3hrgdeem7bdkfu5wzyfa (same account, old build, Map crashes) and b_plhpwiizzbrq7zojbsa3jcfx54 (first account). |
| Submission text | Done: [SUBMISSION.md](SUBMISSION.md), every field within the portal's limits. |
| Demo video | Script done: [DEMO-VIDEO-SCRIPT.md](DEMO-VIDEO-SCRIPT.md). **Not recorded yet.** |
| Code on GitHub | **Not done.** All commits are local only. Commit email must be changed first (see section 4). |
| Google Play | **Paused.** New accounts need a real Android phone to verify. Not needed for the buildathon. |

---

## 2. What is left today, in order

| # | Task | Who | Notes |
|---|---|---|---|
| 1 | Tidy Appetize | You | Set the **Debug log** permission on app b_z5sffs3hrgdeem7bdkfu5wzyfa back to signed-in only, or delete that app (it has the old build that crashes on Map). Keep b_dah6i5jvujdsxcnj2no7oeigoa. |
| 2 | Record the demo video, upload to YouTube as **Unlisted** | You | Follow [DEMO-VIDEO-SCRIPT.md](DEMO-VIDEO-SCRIPT.md). It skips the Map. Record before 4:30 pm so the countdown shows "Iftar today". Reset demo data before each take. |
| 3 | Change the commit email to your personal email | Claude, with your OK | Tell Claude which email. |
| 4 | Create an empty **public** GitHub repo and push | You create it, Claude pushes when you say "push" | Then paste the repo link in the portal. |
| 5 | Paste everything into the portal and submit | You | Text in [SUBMISSION.md](SUBMISSION.md). Checklist at its end. |
| 6 | Build name in the portal | You | It is now "ASeatAtTheTable". Suggest "A Seat at the Table" with spaces, to match the app, video and text. Keep it if the portal refuses spaces. |

---

## 3. The Map crash on Appetize (fixed and checked)

**What happened.** On Appetize, sign in as Aisha, tap **Map**: the app closed. The rest of the app worked.

**Cause (from Appetize's debug log, 13 Dec).**
- `FATAL EXCEPTION ... java.lang.NoClassDefFoundError: Failed resolution of: Lorg/apache/http/ProtocolVersion`, thrown inside Google Play services' maps module **22.50.14** (December 2022).
- Appetize's phones (Android 13 and 15) carry that old copy of Google Play services. The old map code still uses Android's old Apache HTTP library, which apps that target new Android versions do not load unless they ask for it.
- Our own emulator has a new Play services, so it never crashed there.

**Fix.** One line in `app/src/main/AndroidManifest.xml`, Google's documented fix:
`<uses-library android:name="org.apache.http.legacy" android:required="false" />`
Built into the release APK on 13 Dec at 1:30 pm. 67 unit tests pass.

**Also kept:** the earlier safety check (commit 9ca47b5). If a phone has no Google Play services, or one that is too old, the Map tab shows the same iftars as an area list instead of the map.

**Checked on Appetize (13 Dec).** New build at https://appetize.io/app/b_dah6i5jvujdsxcnj2no7oeigoa , Pixel 7, Android 13: Aisha, Map shows the real Toronto street map. No crash.

**Note for future uploads.** In the Appetize dashboard, upload a new build **onto the existing app** so the link stays the same. Uploading as a new app makes a new link, and the portal must then be updated.

**If the map still fails on Appetize**, fall back to the safe build: put `#` in front of `MAPS_API_KEY=` in `local.properties`, run `.\gradlew assembleRelease`, upload, then remove the `#`. The Map tab then shows the area list. (Optional: in `AreaMap.kt`, soften the no-key note "The map is almost ready. It turns on once the Google Maps key is added.")

**How we got the log (for next time).** Appetize hides device logs unless you are signed in as the owner, or the app's **App Permissions, Debug log** setting allows anyone with the link. Open the app link with `?debug=true`, reproduce, then Developer Tools, Debug Logs. An Appetize API token (kept as `tkn` in `local.properties`, never in git) can list apps, but on this plan it cannot download logs.

---

## 4. Decisions made (do not redo)

- **Name:** "A Seat at the Table" (an app called just "SEAT" already exists on the Play Store).
- **Android only, native Kotlin and Jetpack Compose.** No iPhone app for now. You have no Android phone, so all demos run on the emulator or Appetize.
- **No backend.** Demo data is saved on the phone (DataStore). "Reset demo data" in Profile brings back the sample data. Firebase is shelved.
- **Live app link = Appetize**, not Google Play. Play needs a real phone to verify a new account and 12 testers for 14 days before public release. Pick it up after the buildathon with a borrowed phone.
- **No signing key needed now.** The release APK uses the debug key, which Appetize accepts.
- **Maps key** is restricted to package `com.seatatthetable.app` and the debug SHA-1 `E9:A5:5B:13:CC:85:87:80:4A:92:7D:D3:21:E5:4E:B5:19:3C:75:50`. If a real signing key is added later, add its SHA-1 to the key too.
- **Commit email:** must be set to your personal email before any push. Claude only does this with your OK, and only pushes when you say so.
- **Personal accounts only** in this project. No work accounts or work test users.

---

## 5. Where things are

| What | Where |
|---|---|
| Code | `C:\Code\npp-qa\seat-at-the-table` (git root is `C:\Code\npp-qa`, branch `main`, no remote yet) |
| Release APK | `app\build\outputs\apk\release\app-release.apk` |
| Maps key, Appetize link | `local.properties` (**not in git**; never commit it) |
| Submission text | [SUBMISSION.md](SUBMISSION.md) |
| Video script | [DEMO-VIDEO-SCRIPT.md](DEMO-VIDEO-SCRIPT.md) |
| Full progress, build gotchas, feature list | [PROGRESS.md](PROGRESS.md) |
| Legal and safety research | [liability-research.md](liability-research.md) |
| Problem research (why this idea) | `C:\Code\npp-qa\ramadan-problem-research.md` |
| Screenshots | [screenshots](screenshots) |

**Never in git:** `local.properties`, `keystore.properties`, `google-services.json`. All three are in `.gitignore`.

---

## 6. How to build, test and run

Run these in PowerShell from `C:\Code\npp-qa\seat-at-the-table`:

```powershell
.\gradlew testDebugUnitTest assembleDebug
```

```powershell
.\gradlew assembleRelease
```

```powershell
.\gradlew connectedDebugAndroidTest
```

(The last one needs the emulator open.)

**Gotchas.**
- **Emulator:** use only **Medium_Phone_API_36.1**. Never cold boot it or wipe its data. It opens straight on the app.
- **Map blank on the emulator:** the office network's Zscaler filter blocks Google's map servers for the emulator ("Trust anchor for certification path not found"). The key is fine. Do not try to work around Zscaler.
- **"Number of loaded files in snapshots differs"** when running tests after a release build: delete `app\build\kspCaches\debugAndroidTest` and run again.
- **Appetize device logs** are only visible when signed in to Appetize as the owner.
- **Countdown card:** after sunset it switches to "Iftar tomorrow". Sample iftars are dated from when the demo data was made, so reset demo data if "today" iftars look old.

---

## 7. What was built (short)

Full list in [PROGRESS.md](PROGRESS.md) and [../README.md](../README.md).

- **Guests:** browse open iftars (list and area map), filters (day, family, sisters only, mosque only, languages, food, step-free, no pets), ask for a seat with food needs, waitlist for full iftars, address shown only after the host accepts, reminders, "Share my plans" with a "Home safe?" reminder, say thank you.
- **Hosts:** must be approved by their mosque, offer seats on one or many days (time follows the sunset), accept or decline, edit or remove, "Trusted host" badge after 3 thank-you notes.
- **Mosque admins:** approve hosts, handle reports, remove iftars or rides.
- **Prayers tab:** Taraweeh, Jumuah and Eid places, free carpools from approved drivers.
- **Safety:** report and block (both ways), 18+ sign-up, "call 911 first" card.
- **Iftar countdown:** sunset worked out on the phone (NOAA formula), no internet needed.
- **Accessibility:** TalkBack labels, 48 dp tap targets, works at 200% font, WCAG AA contrast in light and dark.

**Commits (all local, newest first):** 9ca47b5 map fallback, d1cedb5 submission text and video script, d88f1d8 six community features, 32da79d UI tests, 09f0c23 saved data and release build, ea991e7 accessibility, df0d4fe ride safety, 49abc59 docs, ac6f44a Prayers tab, 83cf602 map view, 8728d19 docs, cb9baa8 day 2 features, f5f9303 docs, c0f32f4 first version.

---

## 8. After the buildathon

- Find out the real cause of the Appetize map crash (needs the Appetize debug log).
- Google Play: borrow an Android phone to verify the account, then closed testing with 12 testers for 14 days.
- Real backend (for example Firebase) behind `AppRepository`.
- One real mosque or student group as a launch partner.
- A TalkBack walk-through by a real screen reader user. Urdu and Arabic in the app.
- Legal steps in [liability-research.md](liability-research.md).
