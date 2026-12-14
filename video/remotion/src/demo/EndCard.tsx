import React from 'react';
import {AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {CrescentIcon} from '../components/CrescentIcon';
import {colors, fonts} from '../theme';

// Closing card: app name, the promise, and what it is.
export const EndCard: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps, durationInFrames} = useVideoConfig();
  const rise = (delay: number) => spring({frame: frame - delay, fps, config: {damping: 200}, durationInFrames: 30});
  const a = rise(0);
  const b = rise(8);
  const c = rise(20);
  const d = rise(40);

  return (
    <AbsoluteFill
      style={{
        background: `radial-gradient(ellipse 80% 70% at 50% 45%, #1E5A4C 0%, ${colors.deepGreen} 70%, #0A2B24 100%)`,
        justifyContent: 'center',
        alignItems: 'center',
      }}
    >
      <AbsoluteFill
        style={{
          background: `radial-gradient(circle at 50% 30%, ${colors.gold}22 0%, transparent 45%)`,
          scale: interpolate(frame, [0, durationInFrames], [1, 1.1]),
        }}
      />
      <div style={{display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 30}}>
        <CrescentIcon size={100} style={{opacity: a, translate: `0px ${interpolate(a, [0, 1], [24, 0])}px`}} />
        <div
          style={{
            fontFamily: fonts.display,
            fontWeight: 600,
            fontSize: 118,
            color: colors.cream,
            letterSpacing: -1,
            opacity: b,
            translate: `0px ${interpolate(b, [0, 1], [36, 0])}px`,
          }}
        >
          A Seat at the Table
        </div>
        <div style={{width: interpolate(c, [0, 1], [0, 120]), height: 3, borderRadius: 2, backgroundColor: colors.gold}} />
        <div style={{fontFamily: fonts.display, fontSize: 56, color: colors.goldSoft, opacity: c}}>
          There's room for you here.
        </div>
        <div
          style={{
            marginTop: 40,
            fontFamily: fonts.body,
            fontSize: 30,
            letterSpacing: 2,
            color: colors.mint,
            opacity: d,
          }}
        >
          Native Android app. Built in one week for the Ramadan Global Buildathon.
        </div>
      </div>
    </AbsoluteFill>
  );
};
