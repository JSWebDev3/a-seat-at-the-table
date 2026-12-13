import React from 'react';
import {
  AbsoluteFill,
  interpolate,
  spring,
  useCurrentFrame,
  useVideoConfig,
} from 'remotion';
import {TimedCaption} from '../components/Caption';
import {CrescentIcon} from '../components/CrescentIcon';
import {PhoneFrame} from '../components/PhoneFrame';
import {ScreenFlow} from '../components/ScreenFlow';
import {colors, fonts} from '../theme';
import {sec, testClip} from '../timeline';

type Props = {
  // Composition frame where this scene starts. Captions are timed on the
  // composition clock (to match the voice) and shifted by this value.
  readonly sceneStart: number;
};

const PUSH_FRAMES = 18;

const captionArea: React.CSSProperties = {
  justifyContent: 'center',
  paddingLeft: 170,
  width: 900,
};

export const AppScene: React.FC<Props> = ({sceneStart}) => {
  const {durationInFrames} = useVideoConfig();
  const at = (s: number) => sec(s) - sceneStart;
  const span = (c: {from: number; to: number}) => ({
    from: at(c.from),
    durationInFrames: sec(c.to) - sec(c.from),
  });

  const {captions} = testClip;
  const firstScreen = at(testClip.screenPush) + PUSH_FRAMES;
  const secondScreen = durationInFrames - firstScreen + PUSH_FRAMES;

  return (
    <AbsoluteFill
      style={{
        background: `linear-gradient(160deg, #FBF8F3 0%, ${colors.cream} 45%, ${colors.creamDeep} 100%)`,
      }}
    >
      <AbsoluteFill
        style={{
          background: `radial-gradient(circle at 70% 52%, ${colors.mint}66 0%, transparent 38%)`,
        }}
      />
      <BrandMark />
      <TimedCaption
        name="Caption: iftar time"
        text="Today's iftar time and a countdown"
        {...span(captions.iftarTime)}
        containerStyle={captionArea}
      />
      <TimedCaption
        name="Caption: open iftars"
        text="Open iftars near you"
        {...span(captions.openIftars)}
        containerStyle={captionArea}
      />
      <TimedCaption
        name="Caption: host types"
        text="Families, mosques and student groups"
        {...span(captions.hostTypes)}
        exitFrames={0}
        containerStyle={captionArea}
      />
      <Phone>
        <ScreenFlow
          transitionFrames={PUSH_FRAMES}
          screens={[
            {src: 'screens/13-guest-seats-v2.png', durationInFrames: firstScreen, name: 'Open iftar seats'},
            {src: 'screens/14-seat-detail-v2.png', durationInFrames: secondScreen, name: 'Seat detail'},
          ]}
        />
      </Phone>
    </AbsoluteFill>
  );
};

// Phone rises in, then zooms very slowly for the rest of the scene.
const Phone: React.FC<{readonly children: React.ReactNode}> = ({children}) => {
  const frame = useCurrentFrame();
  const {fps, durationInFrames} = useVideoConfig();
  const enter = spring({frame: frame - 6, fps, config: {damping: 200}, durationInFrames: 36});

  return (
    <AbsoluteFill style={{justifyContent: 'center', alignItems: 'center', paddingLeft: 900}}>
      <PhoneFrame
        screenWidth={380}
        style={{
          opacity: enter,
          translate: `0px ${interpolate(enter, [0, 1], [90, 0])}px`,
          scale: interpolate(frame, [0, durationInFrames], [1, 1.07]),
        }}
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
    <div
      style={{
        position: 'absolute',
        top: 96,
        left: 170,
        display: 'flex',
        alignItems: 'center',
        gap: 16,
        opacity: enter,
      }}
    >
      <CrescentIcon size={44} />
      <span
        style={{
          fontFamily: fonts.display,
          fontWeight: 600,
          fontSize: 32,
          color: colors.deepGreen,
        }}
      >
        A Seat at the Table
      </span>
    </div>
  );
};
