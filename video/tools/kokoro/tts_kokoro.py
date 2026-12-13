"""Make a voice-over clip with Kokoro (free, Apache 2.0, runs offline on the CPU).

Speaks one sentence at a time, adds a short pause between sentences,
and writes exact sentence timings to an SRT file for captions.

Usage: .venv/Scripts/python.exe tts_kokoro.py VOICE "text" out.wav [speed] [lang]
Example voices: af_heart, af_bella, am_michael, am_fenrir, bf_emma, bm_george
"""
import re
import sys
import time
from pathlib import Path

import numpy as np
import soundfile as sf
from kokoro_onnx import Kokoro

MODELS = Path(__file__).parent / "models"
PAUSE_S = 0.35


def srt_time(t: float) -> str:
    ms = int(round(t * 1000))
    h, ms = divmod(ms, 3_600_000)
    m, ms = divmod(ms, 60_000)
    s, ms = divmod(ms, 1000)
    return f"{h:02}:{m:02}:{s:02},{ms:03}"


def main(voice: str, text: str, out: str, speed: float, lang: str) -> None:
    kokoro = Kokoro(str(MODELS / "kokoro-v1.0.onnx"), str(MODELS / "voices-v1.0.bin"))
    sentences = [s.strip() for s in re.split(r"(?<=[.!?])\s+", text) if s.strip()]
    parts, cues, t, sr = [], [], 0.0, 24000
    for i, sentence in enumerate(sentences, 1):
        samples, sr = kokoro.create(sentence, voice=voice, speed=speed, lang=lang)
        dur = len(samples) / sr
        cues.append(f"{i}\n{srt_time(t)} --> {srt_time(t + dur)}\n{sentence}\n")
        parts += [samples, np.zeros(int(PAUSE_S * sr), dtype=samples.dtype)]
        t += dur + PAUSE_S
    sf.write(out, np.concatenate(parts), sr)
    Path(out).with_suffix(".srt").write_text("\n".join(cues), encoding="utf-8")


if __name__ == "__main__":
    args = sys.argv[1:]
    speed = float(args[3]) if len(args) > 3 else 0.95
    lang = args[4] if len(args) > 4 else ("en-gb" if args[0].startswith("b") else "en-us")
    start = time.time()
    main(args[0], args[1], args[2], speed, lang)
    print(f"{args[2]} done in {time.time() - start:.1f}s")
