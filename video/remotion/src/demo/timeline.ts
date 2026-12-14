// Timeline for the full demo video. All times are in seconds.
// Cue times inside a scene are counted from the start of that scene's voice
// line (sentence starts come from the Edge TTS subtitle files in out/vo-ava).
// The no-voice version uses the exact same timeline, so a person can record
// their own voice over it with DEMO-VIDEO-VOICEOVER.md.

export const FPS = 30;
export const LEAD = 0.6; // quiet time at the start of each scene, before the voice
export const TAIL = 1.0; // quiet time after the voice, before the next scene
export const TITLE_HOLD = 2.0; // extra time on the title card at the end of scene 1
export const END_HOLD = 4.5; // extra time on the end card

type Cue = {readonly at: number; readonly src: string};
type Beat = {readonly at: number; readonly text: string};

export type SceneDef = {
  readonly id: number;
  readonly kicker: string;
  readonly voiceSeconds: number; // length of out/vo-ava/scene-N.mp3
  readonly screens: readonly Cue[];
  readonly captions: readonly Beat[];
};

const s = (name: string) => `screens/fresh/${name}.png`;

export const SCENES: readonly SceneDef[] = [
  {
    id: 1,
    kicker: '',
    voiceSeconds: 21.36,
    screens: [],
    captions: [], // scene 1 is the full-screen problem card, see ProblemCard.tsx
  },
  {
    id: 2,
    kicker: 'The guest',
    voiceSeconds: 40.27,
    screens: [
      {at: 0, src: s('s1-signin')},
      {at: 2.0, src: s('s2-01-list')},
      {at: 10.3, src: s('s2-02-scrolled')},
      {at: 19.3, src: s('s2-03-filters')},
      {at: 22.0, src: s('s2-04-somali')},
      {at: 24.2, src: s('s2-05-filtered')},
      {at: 26.5, src: s('s2-06-detail')},
      {at: 34.3, src: s('s2-08-form')},
      {at: 38.0, src: s('s2-09-sent')},
    ],
    captions: [
      {at: 0, text: 'Aisha is new to the city'},
      {at: 2.0, text: "Today's iftar time, worked out on the phone"},
      {at: 10.3, text: 'Open iftars near you'},
      {at: 15.6, text: 'Every host is approved by a local mosque'},
      {at: 19.3, text: 'Filter by language, food and the home'},
      {at: 26.5, text: 'The area only. The address comes after a yes.'},
      {at: 36.5, text: 'Ask for a seat, with a note about food'},
    ],
  },
  {
    id: 3,
    kicker: 'The waitlist',
    voiceSeconds: 11.06,
    screens: [
      {at: 0, src: s('s3-01-tomorrow')},
      {at: 1.6, src: s('s3-02-full')},
      {at: 3.4, src: s('s3-04-join')},
      {at: 5.8, src: s('s3-05-waitlisted')},
    ],
    captions: [
      {at: 0, text: "Tomorrow's iftar is full"},
      {at: 3.4, text: 'Join the waitlist'},
      {at: 6.3, text: 'A seat opens, she moves up. The host still decides.'},
    ],
  },
  {
    id: 4,
    kicker: 'The host',
    voiceSeconds: 27.31,
    screens: [
      {at: 0, src: s('s4-01-requests')},
      {at: 5.2, src: s('s4-02-accepted')},
      {at: 7.0, src: s('s4-04-edit')},
      {at: 9.2, src: s('s4-05-seats4')},
      {at: 11.2, src: s('s4-06-moved-up')},
      {at: 14.8, src: s('s4-07-accepted2')},
      {at: 17.0, src: s('s4-08-offer')},
      {at: 18.6, src: s('s4-09-friday')},
      {at: 24.8, src: s('s4-11-posted')},
    ],
    captions: [
      {at: 0, text: 'Accept, with food needs in view'},
      {at: 7.0, text: 'Add seats at any time'},
      {at: 11.2, text: 'The waitlist moves up on its own'},
      {at: 17.0, text: 'Every Friday, in one tap'},
      {at: 20.8, text: 'Times follow the sunset each day'},
    ],
  },
  {
    id: 5,
    kicker: 'Safety and thanks',
    voiceSeconds: 26.26,
    screens: [
      {at: 0, src: s('s5-01-updates')},
      {at: 2.4, src: s('s5-03-address')},
      {at: 4.2, src: s('s5-04-share-btn')},
      {at: 6.6, src: s('s5-05-sharesheet')},
      {at: 10.2, src: s('s5-06-shared')},
      {at: 14.9, src: s('s5-07-thanks-sheet')},
      {at: 17.2, src: s('s5-08-thanked')},
      {at: 18.4, src: s('s5-09-trusted')},
    ],
    captions: [
      {at: 0, text: 'Accepted. Now she can see the address.'},
      {at: 4.2, text: 'Share my plans with someone you trust'},
      {at: 10.2, text: 'A reminder to say: home safe'},
      {at: 14.9, text: 'Say thank you'},
      {at: 18.2, text: 'Thank-you notes, not star ratings'},
    ],
  },
  {
    id: 6,
    kicker: 'The mosque',
    voiceSeconds: 11.98,
    screens: [
      {at: 0, src: s('s6-02-approvals')},
      {at: 4.6, src: s('s6-03-approved')},
      {at: 6.8, src: s('s6-04-reports')},
    ],
    captions: [
      {at: 0, text: 'The mosque is the trust layer'},
      {at: 2.2, text: 'The imam approves every host'},
      {at: 7.6, text: 'Report or block. Adults only.'},
    ],
  },
  {
    id: 7,
    kicker: 'Getting to the mosque',
    voiceSeconds: 6.38,
    screens: [
      {at: 0, src: s('s7-01-prayers')},
      {at: 3.0, src: s('s7-02-carpool')},
    ],
    captions: [{at: 0, text: 'Free carpools to Taraweeh, Jumuah and Eid'}],
  },
  {
    id: 8,
    kicker: '',
    voiceSeconds: 8.57,
    screens: [{at: 0, src: s('s2-01-list')}],
    captions: [{at: 0, text: 'No one should break their fast alone'}],
  },
];

export const END_CARD_AT = 2.35; // scene 8: the end card comes in with "A Seat at the Table makes it simple..."

const sceneLength = (sc: SceneDef) =>
  LEAD + sc.voiceSeconds + TAIL + (sc.id === 1 ? TITLE_HOLD : 0) + (sc.id === 8 ? END_HOLD : 0);

// Start time of every scene on the video clock.
export const SCENE_START: readonly number[] = SCENES.reduce<number[]>(
  (acc, sc, i) => [...acc, i === 0 ? 0 : acc[i - 1] + sceneLength(SCENES[i - 1])],
  [],
);

export const TOTAL_SECONDS =
  SCENE_START[SCENES.length - 1] + sceneLength(SCENES[SCENES.length - 1]);

// Video clock time of a cue inside scene `index`. Cue 0 starts with the scene.
export const cueTime = (index: number, at: number) =>
  at === 0 ? SCENE_START[index] : SCENE_START[index] + LEAD + at;

export const voiceTime = (index: number) => SCENE_START[index] + LEAD;

export const sec = (t: number) => Math.round(t * FPS);
