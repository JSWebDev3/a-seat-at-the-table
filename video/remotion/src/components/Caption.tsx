import React from 'react';
import {
  AbsoluteFill,
  interpolate,
  Sequence,
  spring,
  useCurrentFrame,
  useVideoConfig,
} from 'remotion';
import {colors, fonts} from '../theme';

type CaptionProps = {
  readonly text: string;
  // Optional small label above the caption, for example "Step 1".
  readonly kicker?: string;
  // Frames used to fade the caption out at the end of its sequence.
  readonly exitFrames?: number;
  // Visible length in frames. Defaults to the enclosing timeline length.
  readonly durationInFrames?: number;
  readonly style?: React.CSSProperties;
};

// Lower-third style caption: a gold bar grows, then the text rises in.
// Place it inside a <Sequence> (or use <TimedCaption>) to set when it shows.
export const Caption: React.FC<CaptionProps> = ({
  text,
  kicker,
  exitFrames = 10,
  durationInFrames: visibleFrames,
  style,
}) => {
  const frame = useCurrentFrame();
  const {fps, durationInFrames: timelineFrames} = useVideoConfig();
  const durationInFrames = visibleFrames ?? timelineFrames;

  const enter = spring({frame, fps, config: {damping: 200}, durationInFrames: 24});
  const bar = spring({frame, fps, config: {damping: 200}, durationInFrames: 18});
  // exitFrames = 0 keeps the caption on screen until its sequence ends.
  const exit =
    exitFrames > 0
      ? interpolate(frame, [durationInFrames - exitFrames, durationInFrames], [0, 1], {
          extrapolateLeft: 'clamp',
          extrapolateRight: 'clamp',
        })
      : 0;

  return (
    <div
      style={{
        display: 'flex',
        flexDirection: 'column',
        gap: 22,
        opacity: 1 - exit,
        translate: `0px ${interpolate(exit, [0, 1], [0, -24])}px`,
        ...style,
      }}
    >
      <div
        style={{
          width: interpolate(bar, [0, 1], [0, 72]),
          height: 4,
          borderRadius: 2,
          backgroundColor: colors.gold,
        }}
      />
      {kicker ? (
        <div
          style={{
            fontFamily: fonts.body,
            fontWeight: 600,
            fontSize: 26,
            letterSpacing: 3,
            textTransform: 'uppercase',
            color: colors.green,
            opacity: enter,
          }}
        >
          {kicker}
        </div>
      ) : null}
      <div
        style={{
          fontFamily: fonts.display,
          fontWeight: 400,
          fontSize: 76,
          lineHeight: 1.12,
          letterSpacing: -0.5,
          color: colors.deepGreen,
          opacity: enter,
          translate: `0px ${interpolate(enter, [0, 1], [36, 0])}px`,
        }}
      >
        {text}
      </div>
    </div>
  );
};

type TimedCaptionProps = Omit<CaptionProps, 'durationInFrames'> & {
  readonly from: number;
  readonly durationInFrames: number;
  readonly name?: string;
  // Where the caption block sits inside the frame.
  readonly containerStyle?: React.CSSProperties;
};

// Convenience wrapper: a Caption that appears at `from` for `durationInFrames`.
export const TimedCaption: React.FC<TimedCaptionProps> = ({
  from,
  durationInFrames,
  name,
  containerStyle,
  ...caption
}) => (
  <Sequence from={from} durationInFrames={durationInFrames} name={name ?? caption.text}>
    <AbsoluteFill style={containerStyle}>
      <Caption {...caption} durationInFrames={durationInFrames} />
    </AbsoluteFill>
  </Sequence>
);
