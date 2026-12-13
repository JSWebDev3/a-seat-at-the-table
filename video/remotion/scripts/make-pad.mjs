// Synthesizes a very soft, warm background pad as a 16-bit stereo WAV.
// No downloads: everything is generated from sine waves.
// Usage: node scripts/make-pad.mjs [seconds] [outFile]
import {writeFileSync, mkdirSync} from 'node:fs';
import {dirname} from 'node:path';

const seconds = Number(process.argv[2] ?? 14);
const outFile = process.argv[3] ?? 'public/audio/pad.wav';
const sampleRate = 44100;
const frames = Math.round(seconds * sampleRate);

// D major add9 voicing, low and open so it sits under the voice.
const notes = [146.83, 220.0, 293.66, 329.63, 369.99];
const noteGain = [0.9, 0.7, 0.5, 0.35, 0.3];
const detune = 0.0018; // small chorus between left and right

const left = new Float32Array(frames);
const right = new Float32Array(frames);

for (let i = 0; i < frames; i++) {
  const t = i / sampleRate;
  let l = 0;
  let r = 0;
  notes.forEach((f, n) => {
    // Each note breathes at its own slow rate.
    const swell = 0.75 + 0.25 * Math.sin(2 * Math.PI * (0.07 + n * 0.023) * t + n);
    const g = noteGain[n] * swell;
    const base = 2 * Math.PI * f * t;
    l += g * (Math.sin(base * (1 - detune)) + 0.12 * Math.sin(2 * base));
    r += g * (Math.sin(base * (1 + detune)) + 0.12 * Math.sin(2 * base));
  });
  // Slow fade in and out.
  const fadeIn = Math.min(1, t / 2.5);
  const fadeOut = Math.min(1, (seconds - t) / 2.5);
  const env = Math.sin((Math.PI / 2) * Math.max(0, Math.min(fadeIn, fadeOut)));
  left[i] = l * env;
  right[i] = r * env;
}

// Normalize to about -18 dBFS peak.
let peak = 0;
for (let i = 0; i < frames; i++) {
  peak = Math.max(peak, Math.abs(left[i]), Math.abs(right[i]));
}
const target = Math.pow(10, -18 / 20);
const scale = peak > 0 ? target / peak : 0;

const dataBytes = frames * 2 * 2;
const buf = Buffer.alloc(44 + dataBytes);
buf.write('RIFF', 0);
buf.writeUInt32LE(36 + dataBytes, 4);
buf.write('WAVE', 8);
buf.write('fmt ', 12);
buf.writeUInt32LE(16, 16);
buf.writeUInt16LE(1, 20); // PCM
buf.writeUInt16LE(2, 22); // stereo
buf.writeUInt32LE(sampleRate, 24);
buf.writeUInt32LE(sampleRate * 4, 28);
buf.writeUInt16LE(4, 32);
buf.writeUInt16LE(16, 34);
buf.write('data', 36);
buf.writeUInt32LE(dataBytes, 40);
for (let i = 0; i < frames; i++) {
  buf.writeInt16LE(Math.round(left[i] * scale * 32767), 44 + i * 4);
  buf.writeInt16LE(Math.round(right[i] * scale * 32767), 44 + i * 4 + 2);
}

mkdirSync(dirname(outFile), {recursive: true});
writeFileSync(outFile, buf);
console.log(`Wrote ${outFile} (${seconds}s)`);
