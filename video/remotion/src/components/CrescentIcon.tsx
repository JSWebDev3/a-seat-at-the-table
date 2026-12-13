import React, {useId} from 'react';
import {colors} from '../theme';

type Props = {
  readonly size?: number;
  readonly color?: string;
  readonly style?: React.CSSProperties;
};

// A simple crescent with a small star, drawn as a masked circle.
export const CrescentIcon: React.FC<Props> = ({
  size = 96,
  color = colors.gold,
  style,
}) => {
  const maskId = useId();
  return (
    <svg width={size} height={size} viewBox="0 0 100 100" style={style}>
      <defs>
        <mask id={maskId}>
          <rect width="100" height="100" fill="white" />
          <circle cx="62" cy="40" r="34" fill="black" />
        </mask>
      </defs>
      <circle cx="46" cy="52" r="38" fill={color} mask={`url(#${maskId})`} />
      <path
        d="M78 22 L80.4 28.6 L87 31 L80.4 33.4 L78 40 L75.6 33.4 L69 31 L75.6 28.6 Z"
        fill={color}
      />
    </svg>
  );
};
