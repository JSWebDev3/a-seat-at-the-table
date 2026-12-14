# BuildGood submission: ready-to-paste text

Ramadan Global Buildathon, Social Good track. **Deadline: Sun 13 Dec 2026, 11:59 pm ET.** You can edit the submission until the deadline, even after you submit.

Each box below matches one field on the portal. Copy the text inside the box. Limits from the portal are in brackets. Lines marked **YOU** need something only you can do.

---

## 1. Build name [100 characters]

The portal still says "PakorayForIftarPlease". Change it to:

```text
A Seat at the Table
```

## 2. In one line [160 characters]

Pick one. Option A is my pick.

```text
Find an open seat at a local iftar, hosted by families and groups your mosque has approved, so no one has to break their fast alone.
```

Option B (shorter):

```text
No one should break their fast alone. Find a seat at an iftar near you, hosted by mosque-approved families.
```

## 3. Live app link

**YOU:** upload the release APK to Appetize and paste the public app link here. It must open in a private browser window with no sign-in. Steps are in section 9 below.

```text
https://appetize.io/app/b_dah6i5jvujdsxcnj2no7oeigoa
```

## 4. Code link

**YOU:** push the code to a public GitHub repo first. Before that, the commit email has to be set to your personal email (ask me and I will do it). Then paste:

```text
https://github.com/<your-username>/a-seat-at-the-table
```

## 5. How judges sign in

Choose **"Another way in"** and paste this:

```text
No password needed. The sign-in screen has one-tap demo accounts under "Try a demo account".

1. Tap "Aisha" (guest). Browse iftars, open one, ask for a seat. Tap "Tomorrow", open the full Rahman family iftar and join the waitlist.
2. Go to Profile, tap "Sign out", then tap "The Rahman family" (host). Open Requests and accept a request. Tap "Offer seats" to post an iftar on several days.
3. Sign out and tap "Imam Yusuf" (mosque admin). Profile, then "Host approvals" to approve a new host, and "Reports".

All data is demo data saved on the device. To start again: Profile, then "Reset demo data".
```

## 6. Demo video

The video is ready: `video/out/A-Seat-at-the-Table-demo-Ava.mp4` (2 min 52 s, Ava voice). There is also a no-voice copy (`video/out/A-Seat-at-the-Table-demo-no-voice.mp4`) with a timed script in [DEMO-VIDEO-VOICEOVER.md](DEMO-VIDEO-VOICEOVER.md), if you want to use your own voice.

**YOU:** upload it to YouTube as **Unlisted** (not Private, or judges cannot open it), add the captions file `video/out/A-Seat-at-the-Table-demo-Ava.srt` under Subtitles, and paste the link here.

YouTube title:

```text
A Seat at the Table: no one breaks their fast alone (Ramadan Buildathon demo)
```

YouTube description:

```text
A Seat at the Table helps people who would otherwise eat iftar alone find an open seat at a local iftar, hosted by families and groups their mosque has approved.

Built in one week for the Ramadan Global Buildathon (Social Good track). Native Android app.

Try it in your browser: https://appetize.io/app/b_dah6i5jvujdsxcnj2no7oeigoa
```

## 7. The Ramadan need [2000 characters]

```text
Iftar is meant to be shared. But every Ramadan, many people break their fast alone, night after night. New Muslims whose families are not Muslim. International students. Newcomers and refugees who don't know anyone yet. Older people who live alone.

For them, Ramadan can be the loneliest month of the year, because everyone around them seems to be with family. SBS ran a piece on why Ramadan can be the loneliest time of the year. Religion News and NPR have told the stories of converts eating iftar alone in front of a TV. There is even a Facebook group called "Alone in Ramadan".

Help exists, but it is hard to reach. Big open iftars run on set dates, mostly in big cities. Mosque iftars are hard to find out about, and walking in alone feels awkward. Online groups give support, but no real table to sit at.

At the same time, many families would happily set one more plate, if they knew someone needed it and felt safe saying yes.

There is no simple way to say "I am alone tonight, is there a seat near me?" and get a yes. A Seat at the Table is that way. Hosts offer seats at their iftar. Guests ask for one. The local mosque approves every host first, and a guest only sees the address after the host says yes.
```

## 8. Who it's for [2000 characters]

```text
Guests: anyone 18 or older who would otherwise eat iftar alone. New Muslims, students far from home, people who just moved to the city, refugees, and older people who live alone. Children come with a parent or guardian.

Hosts: families with room at their table, mosques running community iftars, and student groups. Every host picks a partner mosque, and the mosque approves them before they can post a single seat.

Mosque teams: the imam or volunteers approve hosts, see reports, and can remove an iftar or a ride. They are the trust layer that makes it safe for strangers to share a meal.

The app also covers the rest of the evening: Taraweeh, Jumuah and Eid places near you, with free carpools from mosque-approved drivers, so people without a car can still get to the mosque.
```

## 9. Key decisions (optional) [2000 characters]

```text
Trust comes from the mosque, not from strangers' ratings. A host cannot post until their partner mosque approves them. Hosts earn a "Trusted host" badge from guests' thank-you notes, not star ratings, so there are no public bad reviews of someone's home.

Privacy first. The map and list show the area only. The exact address appears only after the host accepts. Ride pickup points work the same way.

Safety without surveillance. "Share my plans" lets a guest send the iftar details to someone they trust using their own messaging app. The app sends nothing itself. It then reminds them to say they got home safe. Anyone can report or block, and blocking works both ways. Accounts are 18+, and the safety screen starts with "In an emergency, call 911 first".

The host stays in control. When a seat opens on a full iftar, the first guest on the waitlist moves up to a normal request. The host still decides.

Works offline where it can. Iftar time comes from the sunset, worked out on the phone (NOAA formula), so no prayer-time service or internet is needed. It always says "Sunset time. Check with your mosque."

Free, always. No payments anywhere. Carpools are free rides between community members.

Built to be finished in a week. Native Android, one demo city (Toronto), and demo data saved on the phone. All the rules (seat counts, approvals, address privacy, waitlist) are in one place with 67 unit tests, so a real backend can replace the demo data without changing the screens.
```

## 10. Accessibility (optional) [2000 characters]

```text
Every button and icon has a label for TalkBack. Accept and Decline buttons say whose request they are ("Accept Omar"), so a screen reader user knows which one they are pressing.

Tap targets are at least 48 dp. Text stays whole and readable at 200% font size: we found and fixed two places that broke (the bottom bar and the prayer type toggle).

Every colour pair passes WCAG AA contrast in both light and dark mode. We check this with a script (tools/contrast_check.py), plus an automatic scan of each screen (tools/a11y_scan.py).

Plain words throughout: short sentences, no jargon, dates written out in full in messages that people share.

Still to do: a full walk-through with a real TalkBack user, and more languages in the app itself (hosts can already say which languages are spoken at their table).
```

## 11. Tools, data and credits (optional) [2000 characters]

```text
Built with: Kotlin, Jetpack Compose with Material 3 Expressive, Navigation 3, Hilt, Kotlin coroutines and Flow, DataStore with kotlinx-serialization (demo data saved on the phone), WorkManager (local reminders), Google Maps for Compose (area map), and R8 for a small release build (2.4 MB).

Tests: 67 unit tests (JUnit, kotlinx-coroutines-test, Turbine) and 9 Compose UI tests on the Android emulator.

Data: all people, homes and iftars in the app are made-up demo data. The demo city is Toronto, with rough area centres only. Sunset times use the public NOAA solar calculation formulas. Icons are Material Symbols (Apache 2.0).

AI: built with Claude Code (Anthropic) as a coding assistant. Product decisions, research and testing were reviewed by me.

Demo video: made with Remotion (code-based video), FFmpeg, and a Microsoft Edge neural text-to-speech voice (Ava). The background music is a soft tone generated in code, so no third-party music is used.

Research: news and charity reports on loneliness in Ramadan (SBS, Religion News, NPR, AboutIslam) and existing efforts like OpenIftar and the Ramadan Tent Project.
```

---

## Before you press Submit (checklist)

- [ ] Build name changed to "A Seat at the Table"
- [ ] **Maps key** added to `local.properties`, then build the release APK again. Without it, the Map tab is blank for judges. If there is no key in time, say in the notes that the map needs a key and skip it in the video.
- [ ] Release APK built: `.\gradlew assembleRelease`, file at `app\build\outputs\apk\release\app-release.apk`. Appetize does not need the Play Store signing key.
- [ ] Appetize: upload the APK, choose Android, open the public link in a private window, tap "Aisha", check the list loads.
- [ ] Commit email changed to your personal email, then pushed to a public GitHub repo (only when you say so)
- [ ] Video on YouTube as Unlisted, 4 minutes or less, link opens in a private window
- [ ] All boxes pasted, draft saved, then Submit
