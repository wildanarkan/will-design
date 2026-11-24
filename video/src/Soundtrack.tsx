import React from 'react';
import {Html5Audio, interpolate, Sequence, staticFile} from 'remotion';
import {clamp} from './anim';
import {SHOT_FRAMES, SHOT_TRANSITION} from './scenes/Showcase';

/**
 * Original soundtrack + sound effects, synthesised by scripts/make-audio.mjs
 * (no third-party audio). SFX cues are placed on the frames where the visuals land.
 */
type Sfx = 'whoosh' | 'swish' | 'pop' | 'tick' | 'chime' | 'riser' | 'boom';
type Cue = {at: number; sfx: Sfx; volume: number};

// Scene starts on the master timeline (see WillDesignPromo.tsx).
const PROBLEM = 90;
const SHOWCASE = 235;
const SHOT = SHOT_FRAMES - SHOT_TRANSITION;
const FEATURES = 528;
const BEAT = 57;
const OUTRO = 740;

const CUES: Cue[] = [
  // Hook: logo resolves, wordmark sweeps in
  {at: 10, sfx: 'chime', volume: 0.55},
  {at: 21, sfx: 'swish', volume: 0.35},
  // Problem: headline lines, phone rises
  {at: PROBLEM - 6, sfx: 'whoosh', volume: 0.45},
  ...[4, 12, 20].map((d) => ({at: PROBLEM + d, sfx: 'tick' as const, volume: 0.45})),
  {at: PROBLEM + 64, sfx: 'whoosh', volume: 0.4},
  // Into the dark 3D showcase
  {at: SHOWCASE - 39, sfx: 'riser', volume: 0.45},
  {at: SHOWCASE, sfx: 'boom', volume: 0.7},
  ...[0, 1, 2].flatMap((i) => [
    ...(i > 0 ? [{at: SHOWCASE + i * SHOT - 4, sfx: 'whoosh' as const, volume: 0.45}] : []),
    ...[30, 39, 48].map((d) => ({at: SHOWCASE + i * SHOT + d, sfx: 'pop' as const, volume: 0.28})),
  ]),
  // Features: back to light, one tick per callout, swish when the phone turns
  {at: FEATURES - 6, sfx: 'whoosh', volume: 0.45},
  ...[0, 1, 2, 3].map((i) => ({at: FEATURES + i * BEAT + 2, sfx: 'tick' as const, volume: 0.5})),
  {at: FEATURES + BEAT - 10, sfx: 'swish', volume: 0.5},
  {at: FEATURES + BEAT * 3 - 10, sfx: 'swish', volume: 0.5},
  // Outro: logo lock-up and pills
  {at: OUTRO - 6, sfx: 'whoosh', volume: 0.35},
  {at: OUTRO + 4, sfx: 'chime', volume: 0.5},
  {at: OUTRO + 40, sfx: 'pop', volume: 0.3},
  {at: OUTRO + 46, sfx: 'pop', volume: 0.3},
];

export const Soundtrack: React.FC<{durationInFrames: number}> = ({durationInFrames}) => (
  <>
    <Html5Audio
      src={staticFile('audio/music.wav')}
      volume={(f) => 0.8 * interpolate(f, [durationInFrames - 20, durationInFrames - 1], [1, 0], clamp)}
    />
    {CUES.map((c, i) => (
      <Sequence key={i} from={c.at} layout="none" name={`sfx-${c.sfx}`}>
        <Html5Audio src={staticFile(`audio/${c.sfx}.wav`)} volume={c.volume} />
      </Sequence>
    ))}
  </>
);
