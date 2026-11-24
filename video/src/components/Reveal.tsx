import React from 'react';
import {useCurrentFrame} from 'remotion';
import {ease} from '../anim';

/** Masked line reveal: content slides up from behind an invisible edge. */
export const Reveal: React.FC<{
  delay?: number;
  duration?: number;
  children: React.ReactNode;
  style?: React.CSSProperties;
  from?: number;
}> = ({delay = 0, duration = 26, children, style, from = 110}) => {
  const frame = useCurrentFrame();
  const t = ease(frame, delay, duration);
  return (
    <div style={{overflow: 'hidden', paddingBottom: '0.08em', marginBottom: '-0.08em', ...style}}>
      <div style={{transform: `translateY(${(1 - t) * from}%)`, filter: `blur(${(1 - t) * 6}px)`}}>{children}</div>
    </div>
  );
};

/** Fade + rise + de-blur. */
export const FadeUp: React.FC<{delay?: number; distance?: number; children: React.ReactNode; style?: React.CSSProperties}> = ({
  delay = 0,
  distance = 30,
  children,
  style,
}) => {
  const frame = useCurrentFrame();
  const t = ease(frame, delay, 24);
  return (
    <div style={{opacity: t, transform: `translateY(${(1 - t) * distance}px)`, filter: `blur(${(1 - t) * 8}px)`, ...style}}>
      {children}
    </div>
  );
};
