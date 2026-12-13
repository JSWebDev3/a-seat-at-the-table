"""Make a voice-over clip with Microsoft Edge neural voices (free, online).

Uses the Windows certificate store (truststore) so the company network's
TLS inspection certificate is trusted, same as the browser.

Usage: python tts_edge.py VOICE "text" out.mp3 [rate like +0% or -5%]
Writes out.mp3 and out.srt (sentence timings for captions).
"""
import asyncio
import sys

import truststore

truststore.inject_into_ssl()
import edge_tts  # noqa: E402


async def main(voice: str, text: str, out: str, rate: str) -> None:
    com = edge_tts.Communicate(text, voice, rate=rate)
    subs = edge_tts.SubMaker()
    with open(out, "wb") as f:
        async for chunk in com.stream():
            if chunk["type"] == "audio":
                f.write(chunk["data"])
            elif chunk["type"] in ("WordBoundary", "SentenceBoundary"):
                subs.feed(chunk)
    with open(out.rsplit(".", 1)[0] + ".srt", "w", encoding="utf-8") as f:
        f.write(subs.get_srt())


if __name__ == "__main__":
    rate = sys.argv[4] if len(sys.argv) > 4 else "+0%"
    asyncio.run(main(sys.argv[1], sys.argv[2], sys.argv[3], rate))
