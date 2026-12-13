import React from 'react';

type Props = {
  // Width of the visible screen in px. Height follows the screen aspect.
  readonly screenWidth?: number;
  // Screen aspect as height / width. Default matches 1080x2400 screenshots.
  readonly aspect?: number;
  readonly bezel?: number;
  readonly style?: React.CSSProperties;
  readonly children: React.ReactNode;
};

// A modern Android phone drawn in CSS: dark rounded body, thin bezel,
// punch-hole camera, side buttons and a soft layered shadow.
export const PhoneFrame: React.FC<Props> = ({
  screenWidth = 400,
  aspect = 2400 / 1080,
  bezel = 14,
  style,
  children,
}) => {
  const screenHeight = screenWidth * aspect;
  const outerRadius = screenWidth * 0.115;
  const innerRadius = outerRadius - bezel * 0.75;
  const hole = screenWidth * 0.04;

  return (
    <div
      style={{
        position: 'relative',
        width: screenWidth + bezel * 2,
        height: screenHeight + bezel * 2,
        ...style,
      }}
    >
      {/* Side buttons sit behind the body so only their edge shows. */}
      <div style={button({right: -3, top: screenHeight * 0.2, height: screenHeight * 0.09})} />
      <div style={button({right: -3, top: screenHeight * 0.33, height: screenHeight * 0.16})} />
      <div
        style={{
          position: 'absolute',
          inset: 0,
          borderRadius: outerRadius,
          background: 'linear-gradient(145deg, #2A2A2E 0%, #141416 55%, #0B0B0C 100%)',
          boxShadow: [
            '0 60px 120px -20px rgba(15, 58, 49, 0.35)',
            '0 30px 60px -10px rgba(0, 0, 0, 0.25)',
            'inset 0 0 0 1.5px rgba(255, 255, 255, 0.08)',
          ].join(', '),
        }}
      />
      <div
        style={{
          position: 'absolute',
          left: bezel,
          top: bezel,
          width: screenWidth,
          height: screenHeight,
          borderRadius: innerRadius,
          overflow: 'hidden',
          backgroundColor: '#000',
        }}
      >
        {children}
        {/* Punch-hole camera. */}
        <div
          style={{
            position: 'absolute',
            top: hole * 0.9,
            left: '50%',
            width: hole,
            height: hole,
            marginLeft: -hole / 2,
            borderRadius: '50%',
            background: 'radial-gradient(circle at 35% 35%, #2C3138 0%, #050506 60%)',
            boxShadow: '0 0 0 2px rgba(0, 0, 0, 0.6)',
          }}
        />
        {/* Faint glass reflection. */}
        <div
          style={{
            position: 'absolute',
            inset: 0,
            background:
              'linear-gradient(120deg, rgba(255,255,255,0.07) 0%, rgba(255,255,255,0) 35%)',
            pointerEvents: 'none',
          }}
        />
      </div>
    </div>
  );
};

const button = ({
  right,
  top,
  height,
}: {
  right: number;
  top: number;
  height: number;
}): React.CSSProperties => ({
  position: 'absolute',
  right,
  top,
  width: 6,
  height,
  borderRadius: 3,
  backgroundColor: '#1A1A1C',
});
