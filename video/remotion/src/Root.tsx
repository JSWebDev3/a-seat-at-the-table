import {Composition} from 'remotion';
import {TestClip} from './TestClip';

export const RemotionRoot: React.FC = () => {
  return (
    <>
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
