import {Easing, interpolate, spring} from 'remotion';
import {FPS} from './theme';

export const clamp = {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'} as const;

/** Soft, premium spring (no visible overshoot). */
export const ease = (frame: number, delay = 0, durationInFrames = 26) =>
  spring({frame: frame - delay, fps: FPS, durationInFrames, config: {damping: 200}});

/** Slightly livelier spring for UI elements. */
export const pop = (frame: number, delay = 0) =>
  spring({frame: frame - delay, fps: FPS, config: {damping: 16, mass: 0.7, stiffness: 120}});

export const easeInOut = Easing.bezier(0.65, 0, 0.35, 1);
export const easeOut = Easing.bezier(0.16, 1, 0.3, 1);

export const range = (frame: number, from: number, to: number, out: [number, number], easing = easeInOut) =>
  interpolate(frame, [from, to], out, {...clamp, easing});

/** Fade-out multiplier for the last `len` frames of a scene. */
export const outro = (frame: number, duration: number, len = 14) =>
  interpolate(frame, [duration - len, duration], [1, 0], {...clamp, easing: Easing.in(Easing.cubic)});
