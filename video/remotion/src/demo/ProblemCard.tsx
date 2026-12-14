import React from 'react';
import {AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {colors, fonts} from '../theme';
import {FPS, LEAD} from './timeline';

// Scene 1: the problem, as calm kinetic type on deep green.
// Times are seconds from the start of the scene and follow the voice line.
const v = (t: number) => Math.round((LEAD + t) * FPS);

const PEOPLE = [
  {at: 3.78, text: "New Muslims whose families aren't Muslim"},
  {at: 6.68, text: 'Students far from home'},
  {at: 8.63, text: 'Newcomers to the city'},
  {at: 10.34, text: 'Older people who live alone'},
];
const FAMILIES_AT = 12.3;

export const ProblemCard: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const rise = (from: number) => spring({frame: frame - from, fps, config: {damping: 200}, durationInFrames: 28});

  const headline = rise(v(0));
  // The first block leaves when the "families" line starts.
  const firstOut = interpolate(frame, [v(FAMILIES_AT) - 12, v(FAMILIES_AT) + 6], [1, 0], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });
  const families = rise(v(FAMILIES_AT) + 6);

  return (
    <AbsoluteFill
      style={{
        background: `radial-gradient(ellipse 90% 80% at 30% 40%, #1E5A4C 0%, ${colors.deepGreen} 65%, #0A2B24 100%)`,
      }}
    >
      <AbsoluteFill
        style={{
          background: `radial-gradient(circle at 80% 20%, ${colors.gold}1f 0%, transparent 40%)`,
          scale: interpolate(frame, [0, v(20)], [1, 1.15]),
        }}
      />
      <AbsoluteFill style={{padding: '150px 190px', opacity: firstOut}}>
        <div
          style={{
            fontFamily: fonts.display,
            fontSize: 80,
            lineHeight: 1.12,
            color: colors.cream,
            maxWidth: 1300,
            opacity: headline,
            translate: `0px ${interpolate(headline, [0, 1], [40, 0])}px`,
          }}
        >
          Every Ramadan, many people break their fast <span style={{color: colors.goldSoft}}>alone</span>.
        </div>
        <div style={{marginTop: 70, display: 'flex', flexDirection: 'column', gap: 30}}>
          {PEOPLE.map((p) => {
            const r = rise(v(p.at));
            return (
              <div
                key={p.text}
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: 28,
                  opacity: r,
                  translate: `${interpolate(r, [0, 1], [-40, 0])}px 0px`,
                }}
              >
                <div style={{width: 14, height: 14, borderRadius: 7, backgroundColor: colors.gold}} />
                <div style={{fontFamily: fonts.body, fontSize: 50, color: colors.cream, fontWeight: 400}}>{p.text}</div>
              </div>
            );
          })}
        </div>
      </AbsoluteFill>
      <AbsoluteFill style={{justifyContent: 'center', alignItems: 'center', padding: 200}}>
        <div
          style={{
            fontFamily: fonts.display,
            fontSize: 84,
            lineHeight: 1.15,
            textAlign: 'center',
            color: colors.cream,
            maxWidth: 1400,
            opacity: families,
            translate: `0px ${interpolate(families, [0, 1], [40, 0])}px`,
          }}
        >
          And many families would happily set{' '}
          <span style={{color: colors.goldSoft}}>one more plate</span>.
        </div>
      </AbsoluteFill>
    </AbsoluteFill>
  );
};
