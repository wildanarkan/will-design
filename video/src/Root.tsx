import React from 'react';
import {Composition} from 'remotion';
import {HEIGHT, WIDTH, FPS} from './theme';
import {PROMO_FRAMES, WillDesignPromo} from './WillDesignPromo';

export const RemotionRoot: React.FC = () => (
  <>
    <Composition
      id="WillDesignPromo"
      component={WillDesignPromo}
      durationInFrames={PROMO_FRAMES}
      fps={FPS}
      width={WIDTH}
      height={HEIGHT}
    />
  </>
);
