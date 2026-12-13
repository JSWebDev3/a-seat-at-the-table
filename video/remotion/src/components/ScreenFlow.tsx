import React from 'react';
import {Img, staticFile} from 'remotion';
import {springTiming, TransitionSeries} from '@remotion/transitions';
import {slide} from '@remotion/transitions/slide';

export type Screen = {
  // Path inside public/, for example "screens/13-guest-seats-v2.png".
  readonly src: string;
  readonly durationInFrames: number;
  readonly name?: string;
};

type Props = {
  readonly screens: readonly Screen[];
  readonly transitionFrames?: number;
};

// App screenshots shown one after another inside a PhoneFrame, joined by a
// smooth push (the next screen slides in from the right and pushes the old one out).
// Note: each transition overlaps two screens, so total length is
// sum(durations) - transitionFrames * (screens.length - 1).
export const ScreenFlow: React.FC<Props> = ({screens, transitionFrames = 18}) => {
  return (
    <TransitionSeries>
      {screens.map((screen, i) => (
        <React.Fragment key={screen.src + i}>
          {i > 0 ? (
            <TransitionSeries.Transition
              presentation={slide({direction: 'from-right'})}
              timing={springTiming({
                config: {damping: 200},
                durationInFrames: transitionFrames,
              })}
            />
          ) : null}
          <TransitionSeries.Sequence
            durationInFrames={screen.durationInFrames}
            name={screen.name ?? screen.src}
          >
            <Img
              src={staticFile(screen.src)}
              style={{width: '100%', height: '100%', objectFit: 'cover'}}
            />
          </TransitionSeries.Sequence>
        </React.Fragment>
      ))}
    </TransitionSeries>
  );
};
