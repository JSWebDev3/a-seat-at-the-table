import React from 'react';
import {Audio} from '@remotion/media';
import {
  AbsoluteFill,
  interpolate,
  Sequence,
  spring,
  staticFile,
  useCurrentFrame,
  useVideoConfig,
} from 'remotion';
import {TimedCaption} from '../components/Caption';
import {CrescentIcon} from '../components/CrescentIcon';
import {PhoneFrame} from '../components/PhoneFrame';
import {ScreenFlow, type Screen} from '../components/ScreenFlow';
import {TitleCard} from '../components/TitleCard';
import {colors, fonts} from '../theme';
import {EndCard} from './EndCard';
import {ProblemCard} from './ProblemCard';
import {
  cueTime,
  END_CARD_AT,
  LEAD,
  SCENE_START,
  SCENES,
  sec,
  TOTAL_SECONDS,
  voiceTime,
} from './timeline';

export type DemoVideoProps = {
  // false renders the same video with no voice, for a home-made voice-over.
  readonly voice: boolean;
};

const PUSH = 16; // frames for the slide between two app screens
const OVERLAY_FADE = 18;
const TITLE_AT = 19.36; // scene 1: "This is A Seat at the Table."

const appStart = SCENE_START[1];
const endCardStart = cueTime(SCENES.length - 1, END_CARD_AT);

// Every app screen on one clock, from scene 2 to the end card.
const allScreens: Screen[] = (() => {
  const cues = SCENES.flatMap((sc, i) => sc.screens.map((c) => ({t: cueTime(i, c.at), src: c.src})));
  return cues.map((c, i) => {
    const next = i + 1 < cues.length ? cues[i + 1].t : TOTAL_SECONDS;
    const extra = i + 1 < cues.length ? PUSH : 0;
    return {src: c.src, durationInFrames: sec(next) - sec(c.t) + extra, name: c.src.split('/').pop()};
  });
})();

// Captions: each stays until the next one in its scene, or the end of the scene.
const allCaptions = SCENES.flatMap((sc, i) => {
  const sceneEnd = i + 1 < SCENES.length ? SCENE_START[i + 1] : endCardStart;
  return sc.captions.map((b, j) => {
    const from = cueTime(i, b.at);
    const to = j + 1 < sc.captions.length ? cueTime(i, sc.captions[j + 1].at) : sceneEnd;
    return {key: `${sc.id}-${j}`, text: b.text, kicker: sc.kicker, from: sec(from), durationInFrames: sec(to) - sec(from)};
  });
});

const captionArea: React.CSSProperties = {justifyContent: 'center', paddingLeft: 170, width: 960};

export const DemoVideo: React.FC<DemoVideoProps> = ({voice}) => {
  return (
    <AbsoluteFill>
      <AppBackground />
      <Sequence name="Brand mark" from={sec(appStart)}>
        <BrandMark />
      </Sequence>
      {allCaptions.map((c) => (
        <TimedCaption
          key={c.key}
          name={`Caption: ${c.text}`}
          text={c.text}
          kicker={c.kicker || undefined}
          from={c.from}
          durationInFrames={c.durationInFrames}
          containerStyle={captionArea}
        />
      ))}
      <Sequence name="Phone" from={sec(appStart)}>
        <Phone>
          <ScreenFlow screens={allScreens} transitionFrames={PUSH} />
        </Phone>
      </Sequence>

      <Sequence name="Scene 1: problem and title" durationInFrames={sec(appStart) + OVERLAY_FADE}>
        <FadeOut>
          <ProblemCard />
          <Sequence name="Title card" from={sec(LEAD + TITLE_AT) - 6}>
            <FadeIn>
              <TitleCard title="A Seat at the Table" tagline="No one should break their fast alone." />
            </FadeIn>
          </Sequence>
        </FadeOut>
      </Sequence>

      <Sequence name="End card" from={sec(endCardStart)}>
        <FadeIn>
          <EndCard />
        </FadeIn>
      </Sequence>

      {voice
        ? SCENES.map((sc, i) => (
            <Sequence key={sc.id} name={`Voice ${sc.id}`} from={sec(voiceTime(i))}>
              <Audio src={staticFile(`audio/ava/scene-${sc.id}.mp3`)} />
            </Sequence>
          ))
        : null}
      <BackgroundPad />
    </AbsoluteFill>
  );
};

const FadeIn: React.FC<{readonly children: React.ReactNode}> = ({children}) => {
  const frame = useCurrentFrame();
  return (
    <AbsoluteFill style={{opacity: interpolate(frame, [0, OVERLAY_FADE], [0, 1], {extrapolateRight: 'clamp'})}}>
      {children}
    </AbsoluteFill>
  );
};

const FadeOut: React.FC<{readonly children: React.ReactNode}> = ({children}) => {
  const frame = useCurrentFrame();
  const {durationInFrames} = useVideoConfig();
  return (
    <AbsoluteFill
      style={{
        opacity: interpolate(frame, [durationInFrames - OVERLAY_FADE, durationInFrames], [1, 0], {
          extrapolateLeft: 'clamp',
          extrapolateRight: 'clamp',
        }),
      }}
    >
      {children}
    </AbsoluteFill>
  );
};

const AppBackground: React.FC = () => (
  <AbsoluteFill
    style={{background: `linear-gradient(160deg, #FBF8F3 0%, ${colors.cream} 45%, ${colors.creamDeep} 100%)`}}
  >
    <AbsoluteFill style={{background: `radial-gradient(circle at 72% 52%, ${colors.mint}66 0%, transparent 38%)`}} />
  </AbsoluteFill>
);

// Phone rises in once, then floats very gently.
const Phone: React.FC<{readonly children: React.ReactNode}> = ({children}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const enter = spring({frame: frame - 4, fps, config: {damping: 200}, durationInFrames: 36});
  const float = Math.sin(frame / (fps * 3)) * 5;
  return (
    <AbsoluteFill style={{justifyContent: 'center', alignItems: 'center', paddingLeft: 960}}>
      <PhoneFrame
        screenWidth={420}
        style={{opacity: enter, translate: `0px ${interpolate(enter, [0, 1], [90, 0]) + float}px`}}
      >
        {children}
      </PhoneFrame>
    </AbsoluteFill>
  );
};

const BrandMark: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const enter = spring({frame: frame - 10, fps, config: {damping: 200}, durationInFrames: 30});
  return (
    <div style={{position: 'absolute', top: 96, left: 170, display: 'flex', alignItems: 'center', gap: 16, opacity: enter}}>
      <CrescentIcon size={44} />
      <span style={{fontFamily: fonts.display, fontWeight: 600, fontSize: 32, color: colors.deepGreen}}>
        A Seat at the Table
      </span>
    </div>
  );
};

// Soft synthesized pad (scripts/make-pad.mjs, 200 s), faded in and out.
const BackgroundPad: React.FC = () => {
  const frame = useCurrentFrame();
  const {durationInFrames, fps} = useVideoConfig();
  return (
    <Audio
      name="Background pad"
      src={staticFile('audio/pad-long.mp3')}
      volume={interpolate(frame, [0, fps * 2, durationInFrames - fps * 3, durationInFrames], [0, 0.3, 0.3, 0], {
        extrapolateLeft: 'clamp',
        extrapolateRight: 'clamp',
      })}
    />
  );
};
