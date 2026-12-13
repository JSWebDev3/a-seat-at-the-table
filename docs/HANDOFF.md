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
| Appetize (live app link) | Uploaded and public: https://appetize.io/app/b_plhpwiizzbrq7zojbsa3jcfx54 . Everything works **except the Map tab, which crashes** (see section 3). |
| Submission text | Done: [SUBMISSION.md](SUBMISSION.md), every field within the portal's limits. |
| Demo video | Script done: [DEMO-VIDEO-SCRIPT.md](DEMO-VIDEO-SCRIPT.md). **Not recorded yet.** |
| Code on GitHub | **Not done.** All commits are local only. Commit email must be changed first (see section 4). |
| Google Play | **Paused.** New accounts need a real Android phone to verify. Not needed for the buildathon. |

---

## 2. What is left today, in order

| # | Task | Who | Notes |
|---|---|---|---|
| 1 | Decide what to do about the Map crash on Appetize | You | Options in section 3. The quick safe option takes about 15 minutes. |
| 2 | Record the demo video, upload to YouTube as **Unlisted** | You | Follow [DEMO-VIDEO-SCRIPT.md](DEMO-VIDEO-SCRIPT.md). It skips the Map. Record before 4:30 pm so the countdown shows "Iftar today". Reset demo data before each take. |
| 3 | Change the commit email to your personal email | Claude, with your OK | Tell Claude which email. |
| 4 | Create an empty **public** GitHub repo and push | You create it, Claude pushes when you say "push" | Then paste the repo link in the portal. |
| 5 | Paste everything into the portal and submit | You | Text in [SUBMISSION.md](SUBMISSION.md). Checklist at its end. |
| 6 | Build name in the portal | You | It is now "ASeatAtTheTable". Suggest "A Seat at the Table" with spaces, to match the app, video and text. Keep it if the portal refuses spaces. |

---

## 3. Open issue: the Map tab crashes on Appetize

**What happens.** On Appetize, sign in as Aisha, tap **Map**: the app closes and the phone shows its home screen. The rest of the app works (sign-in, list, countdown, requests, and so on).

**What we checked (13 Dec).**
- Crashes on Appetize's Pixel 7 with **Android 13** and with **Android 15**. So it is not one Android version.
- Appetize's phones **do** have Google Play services (the Google Maps and Chrome apps are on the home screen).
- We added a safety check (commit 9ca47b5): if Google Play services is missing or too old, the Map tab shows the area list instead. Tested on our emulator with Play services turned off: no crash, list shown. On Appetize the check passes (Play services is there), and the crash still happens after it.
- On our own emulator the map does **not** crash. It stays blank only because the office network's Zscaler filter blocks the map download (see section 6). So we have no place where the real map loads.
- We could not read the crash log. Appetize only shows device logs to the app's owner when signed in.

**Most likely cause (not proven).** Appetize's virtual phones draw graphics in software. Google's map renderer can crash on that. If so, no code change on our side can make the real map work there.

**Options.**

| Option | What it means | Effort |
|---|---|---|
| A. Safe Appetize build (recommended for tonight) | Build the Appetize APK **without** the Maps key. The Map tab then shows the same iftars as an area list and never loads Google Maps, so no crash. Upload it to the same Appetize app (the link stays the same). | About 15 minutes |
| B. Read the crash log first | You sign in to appetize.io in Chrome, open the app, Developer Tools, Debug Logs, Enable, then reproduce. Send the log lines to Claude. May show a fixable cause. | 20 to 40 minutes, may end in option A anyway |
| C. Leave it | Judges who tap Map see the app close. | None, but looks bad |

**How to do option A.**
1. Open `local.properties` and put `#` in front of the `MAPS_API_KEY=` line (this turns it off; do not delete the key).
2. Optional but better: change the note judges will see. In `app/src/main/java/com/seatatthetable/app/feature/seats/AreaMap.kt`, the no-key text says "The map is almost ready. It turns on once the Google Maps key is added." Change it to something neutral, for example "Open iftars by area" and "Here are the open iftars, grouped by area. The exact address is shared once the host accepts."
3. Build: `.\gradlew assembleRelease`. File: `app\build\outputs\apk\release\app-release.apk`.
4. Upload it to the same app in the Appetize dashboard. Check: Aisha, Map shows the list.
5. Remove the `#` again afterwards so local builds have the key.
6. In [SUBMISSION.md](SUBMISSION.md), nothing has to change: the text says the map shows areas only, never an exact address.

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
