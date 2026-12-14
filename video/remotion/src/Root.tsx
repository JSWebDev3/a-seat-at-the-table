import {Composition} from 'remotion';
import {DemoVideo} from './demo/DemoVideo';
import {FPS, sec, TOTAL_SECONDS} from './demo/timeline';
import {TestClip} from './TestClip';

export const RemotionRoot: React.FC = () => {
  return (
    <>
      <Composition
        id="DemoVideo"
        component={DemoVideo}
        durationInFrames={sec(TOTAL_SECONDS)}
        fps={FPS}
        width={1920}
        height={1080}
        defaultProps={{voice: true}}
      />
      <Composition
        id="DemoVideoNoVoice"
        component={DemoVideo}
        durationInFrames={sec(TOTAL_SECONDS)}
        fps={FPS}
        width={1920}
        height={1080}
        defaultProps={{voice: false}}
      />
      <Composition
        id="TestClip"
        component={TestClip}
        durationInFrames={390}
        fps={30}
        width={1920}
        height={1080}
      />
    </>
  );
};
