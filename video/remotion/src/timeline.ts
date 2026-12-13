// All timings for the TestClip in seconds on the composition clock.
// Voice cue times come from ffmpeg silencedetect on test-clip-andrew.mp3,
// shifted by voiceStart.
export const FPS = 30;

export const testClip = {
  duration: 13,
  voiceStart: 1.0,
  title: {duration: 2.6},
  titleTransition: 0.8,
  captions: {
    iftarTime: {from: 3.55, to: 7.1}, // "The app opens with today's iftar time, and a countdown."
    openIftars: {from: 7.25, to: 9.2}, // "She sees open iftars near her:"
    hostTypes: {from: 9.5, to: 13}, // "families, mosques and student groups."
  },
  screenPush: 9.0, // switch the phone to the seat detail screen
} as const;

export const sec = (s: number) => Math.round(s * FPS);
