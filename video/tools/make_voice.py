"""Make the voice-over for every scene in scenes.json with one voice.

Usage (from the video folder):
  python tools/make_voice.py edge en-US-AndrewMultilingualNeural -6%
  python tools/make_voice.py kokoro af_heart 0.95
  python tools/make_voice.py edge en-US-AvaMultilingualNeural -5% vo-ava
Writes out/vo/scene-N.(mp3|wav) and scene-N.srt, one pair per scene.
The optional last argument picks another folder inside out/.
"""
import json
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
VIDEO = HERE.parent
engine, voice, setting = sys.argv[1], sys.argv[2], sys.argv[3]
out = VIDEO / "out" / (sys.argv[4] if len(sys.argv) > 4 else "vo")
out.mkdir(parents=True, exist_ok=True)
for scene in json.loads((VIDEO / "scenes.json").read_text(encoding="utf-8")):
    if engine == "edge":
        cmd = [sys.executable, str(HERE / "tts_edge.py"), voice, scene["voice"], str(out / f"scene-{scene['id']}.mp3"), setting]
    else:
        cmd = [str(HERE / "kokoro" / ".venv" / "Scripts" / "python.exe"), str(HERE / "kokoro" / "tts_kokoro.py"),
               voice, scene["voice"], str(out / f"scene-{scene['id']}.wav"), setting]
    for attempt in range(3):  # the Edge service sometimes drops a request; try again
        if subprocess.run(cmd).returncode == 0:
            break
    print(f"scene {scene['id']} done")
