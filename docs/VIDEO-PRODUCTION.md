# Demo video: tools and plan

Status on 13 Dec 2026: the tools are installed and tested. The final video is NOT made yet.

## The plan in one line

The voice is made from the script by a free text-to-speech voice. The animation (title card, phone frame, captions, transitions) is built in code with Remotion. The app footage comes from fresh emulator screenshots and short screen recordings. You upload the result to YouTube as Unlisted yourself.

## What is installed

| Tool | What it does | Cost and license | Where |
|---|---|---|---|
| FFmpeg 9.1 | Cuts, joins and converts audio and video | Free (LGPL/GPL) | winget `Gyan.FFmpeg` |
| edge-tts 7 | Microsoft Edge neural voices (very human) | Free, but an unofficial service. Fine for a demo. Needs the internet each time. | `pip install edge-tts truststore` |
| Kokoro (kokoro-onnx 0.6.1) | Good voices that run on this PC, no internet | Free, Apache 2.0, safe to publish | `video/tools/kokoro/` (model 325 MB in `models/`, not in git) |
| Remotion | Builds the video in React code: motion, captions, transitions, audio | Free for individuals and teams of up to 3. A bigger company needs a paid license. This is a personal entry, so it is free. | `video/remotion/` |
| Remotion agent skills | Remotion's own instructions for Claude Code | Free | `video/remotion/.claude/skills/` |
| uv | Python version manager (installed, not needed in the end) | Free | winget `astral-sh.uv` |

Note on the company network: Python and Node do not trust the company's security certificate by default. The tools use the Windows certificate store (`truststore` for Python, `NODE_USE_SYSTEM_CA=1` for Node). Nothing turns security checks off.

## Voice

Listen to all 12 sample voices on one page: `video/out/voice-samples.html`. To open it, start the `video-samples` server from `.claude/launch.json`, or open the file in Chrome.

- **Edge Andrew** (warm US male) or **Edge Ava** (caring US female) sound the most human. They need the internet when we make the voice, not when you watch.
- **Kokoro Heart** (US female) or **Kokoro Michael** (US male) are a little less natural. They run offline, and the license is cleanest.
- Column 2 on the page checks the hard words: iftar, Taraweeh, Jumuah, Eid, Imam Yusuf, Rahman, Aisha. If a name sounds wrong, we spell it the way it sounds in the voice text only (for example "Ta-ra-weeh").

How to make a voice clip:

```
python video/tools/tts_edge.py en-US-AndrewMultilingualNeural "Text here." out.mp3 -6%
video/tools/kokoro/.venv/Scripts/python.exe video/tools/kokoro/tts_kokoro.py af_heart "Text here." out.wav 0.95
```

All 8 scenes in one go (it retries when the Edge service drops a request, which happens now and then):

```
cd video
python tools/make_voice.py edge en-US-AndrewMultilingualNeural -6%
python tools/make_voice.py kokoro af_heart 0.95
```

The full Andrew voice-over is 2 min 33 s (scene 1: 21 s, 2: 41 s, 3: 10 s, 4: 27 s, 5: 26 s, 6: 13 s, 7: 6 s, 8: 9 s). That leaves about 70 seconds for pauses and screen action inside the 3 min 45 s target.

Each command also writes an `.srt` file with the time of each sentence. We use it for the on-screen captions, so captions always match the voice.

## Animation (Remotion)

Remotion 4.0.549, with fonts Fraunces (headings) and Inter (text). Colours come from the app theme (green #276E5E, mint #B3E3D2, cream #F4F1EC) plus a deep green and gold used only in the video.

Set `NODE_USE_SYSTEM_CA=1` first on this network, then from `video/remotion`:

```
npx remotion studio                                                   # preview in the browser
npx remotion render TestClip ../out/test-clip-remotion.mp4 --codec=h264
npx remotion still TestClip ../out/test-clip-frame.png --frame=150
```

- The 13-second test clip (`video/out/test-clip-remotion.mp4`) took 33 seconds to render. The full 3 min 45 s video should take about 10 minutes.
- Reusable parts in `src/components/`: `TitleCard`, `PhoneFrame` (drawn in code), `Caption`, `ScreenFlow` (screen push transition), `CrescentIcon`. All timings are in `src/timeline.ts`.
- The soft background pad is made in code by `scripts/make-pad.mjs`, so it has no license questions.
- Plan for the final video: one scene per script scene, voice per scene, captions from the `.srt`, soft music under the voice, end card with the GitHub link.

## Final video (done 13 Dec)

- **Files** (in `video/out/`, not in git):
  - `A-Seat-at-the-Table-demo-Ava.mp4`: 2 min 52 s, Edge Ava voice, soft pad music.
  - `A-Seat-at-the-Table-demo-no-voice.mp4`: the same video with no voice, for a home-made voice-over. Timed script: `docs/DEMO-VIDEO-VOICEOVER.md`.
  - `A-Seat-at-the-Table-demo-Ava.srt`: captions for YouTube.
- **Code:** `video/remotion/src/demo/` (`timeline.ts` holds every screen and caption time). Compositions `DemoVideo` and `DemoVideoNoVoice`.
- **Voice:** `python tools/make_voice.py edge en-US-AvaMultilingualNeural -5% vo-ava`, copied to `remotion/public/audio/ava/`. If you change the voice, update `voiceSeconds` in `timeline.ts`.
- **Render** (in `video/remotion`, with `NODE_USE_SYSTEM_CA=1`): `npx remotion render DemoVideo ../out/A-Seat-at-the-Table-demo-Ava.mp4 --codec=h264 --crf=18`. Same for `DemoVideoNoVoice`. Each takes a few minutes.
- **App footage:** 43 fresh screenshots in `remotion/public/screens/fresh/`, taken on the emulator with `video/tools/capture.py` (wraps `tools/adb_ui.py`). The emulator clock was set to 1:30 pm (`settings put global auto_time 0`, then `cmd alarm set-time`) so the countdown says "Iftar today", then set back to automatic time. The release APK was installed fresh, so the demo data was new.
- The Map is not in the video (blank on the emulator because of the company network).

## Music

Optional. Some people prefer no music in a Ramadan video, so this is your call. Safe free sources:

- YouTube Audio Library (in YouTube Studio): pick "Attribution not required".
- Pixabay Music: no credit needed. Avoid tracks with the Content ID shield.
- Incompetech (Kevin MacLeod): free with an exact credit line in the video description.

You pick and download the track. Music plays at about 15% volume under the voice.

## Captions

The video shows short headline captions (not word for word). Upload `video/out/A-Seat-at-the-Table-demo-Ava.srt` to YouTube as subtitles.

## Publishing

- **Easiest (recommended):** you upload by hand in YouTube Studio. Set it to Unlisted, and add the `.srt` under Subtitles.
- **CLI option:** `porjo/youtubeuploader` can upload with `-privacy unlisted -caption file.srt`. It needs a Google Cloud project, the YouTube Data API and an OAuth sign-in. That is about 20 minutes of setup, so it is not worth it for one video.

## Other tools we looked at

- HyperFrames (HeyGen, HTML to video, has a Claude Code plugin): good, but not confirmed on Windows. Second choice.
- Plain FFmpeg (zoom, slide transitions, burned-in captions): the backup if Remotion fails. Works, looks more basic.
- Motion Canvas, Manim, MoviePy: weaker fit for an app demo.
- Piper voice: robotic. Chatterbox, F5, Orpheus, Dia: need a GPU or have a non-commercial license.
- ElevenLabs free tier: top quality, but non-commercial only and needs "elevenlabs.io" credited in the title.
- Windows built-in voices: only the old robotic ones work from scripts.
