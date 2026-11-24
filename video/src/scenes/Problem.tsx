import React from 'react';
import {AbsoluteFill, interpolate, useCurrentFrame} from 'remotion';
import {ease, range} from '../anim';
import {Phone} from '../components/Phone';
import {Reveal} from '../components/Reveal';
import {C, FONT, SAFE_X} from '../theme';

const LINES: {text: React.ReactNode; delay: number}[] = [
  {text: 'See the room', delay: 4},
  {text: <span style={{color: C.primary}}>before</span>, delay: 12},
  {text: 'it’s built.', delay: 20},
];

/** 3–8 s: kinetic headline, then it docks to the top while the app rises in. */
export const Problem: React.FC = () => {
  const frame = useCurrentFrame();
  const dock = range(frame, 62, 92, [0, 1]);
  const phoneIn = ease(frame, 66, 40);

  const size = interpolate(dock, [0, 1], [128, 76]);
  const top = interpolate(dock, [0, 1], [640, 190]);

  return (
    <AbsoluteFill style={{background: C.background, fontFamily: FONT, overflow: 'hidden'}}>
      {/* Warm light bloom behind the phone */}
      <AbsoluteFill
        style={{
          background: `radial-gradient(circle at 50% 78%, rgba(200,186,182,${0.9 * phoneIn}) 0%, rgba(224,226,228,0) 55%)`,
        }}
      />
      <div style={{position: 'absolute', left: SAFE_X, top, right: SAFE_X}}>
        <div style={{fontSize: size, fontWeight: 800, color: C.textPrimary, lineHeight: 1.02, letterSpacing: '-0.035em'}}>
          {LINES.map((l, i) => (
            <Reveal key={i} delay={l.delay} duration={28}>
              {l.text}
            </Reveal>
          ))}
        </div>
        <div
          style={{
            marginTop: interpolate(dock, [0, 1], [44, 22]),
            fontSize: interpolate(dock, [0, 1], [42, 34]),
            fontWeight: 500,
            color: C.textSecondary,
            lineHeight: 1.35,
            maxWidth: 860,
            opacity: range(frame, 30, 52, [0, 1]),
            transform: `translateY(${range(frame, 30, 52, [24, 0])}px)`,
          }}
        >
          Interior designs as interactive 3D models — on your phone.
        </div>
      </div>

      <AbsoluteFill style={{alignItems: 'center'}}>
        <div
          style={{
            position: 'absolute',
            top: 720 + (1 - phoneIn) * 1300,
            transform: `rotate(${(1 - phoneIn) * 8 - 2 + frame * 0.012}deg)`,
          }}
        >
          <Phone width={540} screens={[{src: 'screens/02_catalog_loaded.png', opacity: 1}]} />
        </div>
      </AbsoluteFill>
    </AbsoluteFill>
  );
};
