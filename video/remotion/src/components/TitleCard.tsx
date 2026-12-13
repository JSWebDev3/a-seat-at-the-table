import React from 'react';
import {
  AbsoluteFill,
  interpolate,
  spring,
  useCurrentFrame,
  useVideoConfig,
} from 'remotion';
import {colors, fonts} from '../theme';
import {CrescentIcon} from './CrescentIcon';

type Props = {
  readonly title: string;
  readonly tagline: string;
};

// Opening card: crescent, app name and tagline rise in one after another.
export const TitleCard: React.FC<Props> = ({title, tagline}) => {
  const frame = useCurrentFrame();
  const {fps, durationInFrames} = useVideoConfig();

  const rise = (delay: number) =>
    spring({frame: frame - delay, fps, config: {damping: 200}, durationInFrames: 30});

  const icon = rise(0);
  const heading = rise(6);
  const line = rise(14);

  return (
    <AbsoluteFill
      style={{
        background: `radial-gradient(ellipse 80% 70% at 50% 45%, #1E5A4C 0%, ${colors.deepGreen} 70%, #0A2B24 100%)`,
        justifyContent: 'center',
        alignItems: 'center',
      }}
    >
      {/* Slow drift of a warm glow keeps the background alive. */}
      <AbsoluteFill
        style={{
          background: `radial-gradient(circle at 50% 30%, ${colors.gold}22 0%, transparent 45%)`,
          scale: interpolate(frame, [0, durationInFrames], [1, 1.12]),
        }}
      />
      <div
        style={{
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          gap: 28,
        }}
      >
        <CrescentIcon
          size={110}
          style={{
            opacity: icon,
            translate: `0px ${interpolate(icon, [0, 1], [24, 0])}px`,
            rotate: `${interpolate(icon, [0, 1], [-18, 0])}deg`,
          }}
        />
        <h1
          style={{
            margin: 0,
            fontFamily: fonts.display,
            fontWeight: 600,
            fontSize: 124,
            letterSpacing: -1,
            color: colors.cream,
            opacity: heading,
            translate: `0px ${interpolate(heading, [0, 1], [40, 0])}px`,
          }}
        >
          {title}
        </h1>
        <div
          style={{
            width: interpolate(line, [0, 1], [0, 120]),
            height: 3,
            borderRadius: 2,
            backgroundColor: colors.gold,
          }}
        />
        <p
          style={{
            margin: 0,
            fontFamily: fonts.body,
            fontWeight: 400,
            fontSize: 46,
            color: colors.goldSoft,
            opacity: line,
            translate: `0px ${interpolate(line, [0, 1], [28, 0])}px`,
          }}
        >
          {tagline}
        </p>
      </div>
    </AbsoluteFill>
  );
};
