import {linearTiming, springTiming, TransitionSeries} from '@remotion/transitions';
import {fade} from '@remotion/transitions/fade';
import {wipe} from '@remotion/transitions/wipe';
import React from 'react';
import {AbsoluteFill} from 'remotion';
import {easeInOut} from './anim';
import {Grain, Vignette} from './components/Grain';
import {Features, FEATURES_FRAMES} from './scenes/Features';
import {Hook} from './scenes/Hook';
import {Outro, OUTRO_FRAMES} from './scenes/Outro';
import {Problem} from './scenes/Problem';
import {Showcase, SHOWCASE_FRAMES} from './scenes/Showcase';
import {Soundtrack} from './Soundtrack';

const T = 16; // scene transition length
export const HOOK_FRAMES = 106;
export const PROBLEM_FRAMES = 161;

export const PROMO_FRAMES = HOOK_FRAMES + PROBLEM_FRAMES + SHOWCASE_FRAMES + FEATURES_FRAMES + OUTRO_FRAMES - 4 * T;

const smooth = linearTiming({durationInFrames: T, easing: easeInOut});

export const WillDesignPromo: React.FC = () => (
  <AbsoluteFill style={{background: '#000'}}>
    <TransitionSeries>
      <TransitionSeries.Sequence durationInFrames={HOOK_FRAMES}>
        <Hook />
      </TransitionSeries.Sequence>
      <TransitionSeries.Transition presentation={fade()} timing={springTiming({durationInFrames: T, config: {damping: 200}})} />
      <TransitionSeries.Sequence durationInFrames={PROBLEM_FRAMES}>
        <Problem />
      </TransitionSeries.Sequence>
      <TransitionSeries.Transition presentation={wipe({direction: 'from-bottom'})} timing={smooth} />
      <TransitionSeries.Sequence durationInFrames={SHOWCASE_FRAMES}>
        <Showcase />
      </TransitionSeries.Sequence>
      <TransitionSeries.Transition presentation={wipe({direction: 'from-top'})} timing={smooth} />
      <TransitionSeries.Sequence durationInFrames={FEATURES_FRAMES}>
        <Features />
      </TransitionSeries.Sequence>
      <TransitionSeries.Transition presentation={fade()} timing={smooth} />
      <TransitionSeries.Sequence durationInFrames={OUTRO_FRAMES}>
        <Outro />
      </TransitionSeries.Sequence>
    </TransitionSeries>
    <Soundtrack durationInFrames={PROMO_FRAMES} />
    <Vignette strength={0.14} />
    <Grain opacity={0.08} />
  </AbsoluteFill>
);
