import React from 'react';
import {Audio} from '@remotion/media';
import {interpolate, staticFile, useCurrentFrame, useVideoConfig} from 'remotion';
import {springTiming, TransitionSeries} from '@remotion/transitions';
import {fade} from '@remotion/transitions/fade';
import {TitleCard} from './components/TitleCard';
import {AppScene} from './scenes/AppScene';
import {sec, testClip} from './timeline';

// Style test: title card, then the phone with captions synced to the voice.
export const TestClip: React.FC = () => {
  const {durationInFrames} = useVideoConfig();
  const titleFrames = sec(testClip.title.duration);
  const fadeFrames = sec(testClip.titleTransition);
  const sceneStart = titleFrames - fadeFrames;

  return (
    <>
      <TransitionSeries>
        <TransitionSeries.Sequence name="Title card" durationInFrames={titleFrames}>
          <TitleCard
            title="A Seat at the Table"
            tagline="No one should break their fast alone."
          />
        </TransitionSeries.Sequence>
        <TransitionSeries.Transition
          presentation={fade()}
          timing={springTiming({config: {damping: 200}, durationInFrames: fadeFrames})}
        />
        <TransitionSeries.Sequence
          name="App scene"
          durationInFrames={durationInFrames - sceneStart}
        >
          <AppScene sceneStart={sceneStart} />
        </TransitionSeries.Sequence>
      </TransitionSeries>
      <Audio name="Voice-over" src={staticFile('audio/test-clip-andrew.mp3')} from={sec(testClip.voiceStart)} />
      <BackgroundPad />
    </>
  );
};

// Very soft synthesized pad (see scripts/make-pad.mjs), faded in and out.
const BackgroundPad: React.FC = () => {
  const frame = useCurrentFrame();
  const {durationInFrames, fps} = useVideoConfig();
  return (
    <Audio
      name="Background pad"
      src={staticFile('audio/pad.wav')}
      volume={interpolate(
        frame,
        [0, fps, durationInFrames - fps, durationInFrames],
        [0, 0.35, 0.35, 0],
        {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'},
      )}
    />
  );
};
