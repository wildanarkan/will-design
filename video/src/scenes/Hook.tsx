import React from 'react';
import {AbsoluteFill, useCurrentFrame} from 'remotion';
import {ease, range} from '../anim';
import {Logo} from '../components/Logo';
import {FadeUp, Reveal} from '../components/Reveal';
import {C, FONT} from '../theme';

/** 0–3 s: logo mark draws in, wordmark reveals behind a mask, tagline settles. */
export const Hook: React.FC = () => {
  const frame = useCurrentFrame();
  const draw = range(frame, 0, 24, [0, 1]);
  const fill = range(frame, 12, 40, [0, 1]);
  const lift = ease(frame, 22, 30);
  const line = ease(frame, 30, 30);
  // Slow push-in over the whole hook for life.
  const push = 1 + frame * 0.0009;
  const word = 'WILL DESIGN'.split('');

  return (
    <AbsoluteFill
      style={{
        background: `radial-gradient(ellipse 90% 60% at 50% 46%, ${C.surface} 0%, ${C.background} 70%)`,
        fontFamily: FONT,
      }}
    >
      {/* Oversized ghost mark for depth (parallax: moves slower than foreground). */}
      <AbsoluteFill style={{alignItems: 'center', justifyContent: 'center', opacity: 0.06 * draw}}>
        <div style={{transform: `translateY(${-40 - frame * 0.4}px) scale(${1.15 + frame * 0.0015}) rotate(${-6 + frame * 0.05}deg)`}}>
          <Logo size={1300} draw={1} fill={0} stroke={C.textPrimary} />
        </div>
      </AbsoluteFill>

      <AbsoluteFill style={{alignItems: 'center', justifyContent: 'center', transform: `scale(${push})`}}>
        <div style={{transform: `translateY(${(1 - lift) * 90}px)`}}>
          <Logo size={190} draw={draw} fill={fill} />
        </div>
        <div style={{height: 64}} />
        <div style={{display: 'flex', fontWeight: 700, fontSize: 104, letterSpacing: `${0.14 - 0.04 * lift}em`, color: C.textPrimary}}>
          {word.map((ch, i) => (
            <Reveal key={i} delay={22 + i * 1.6} duration={24}>
              <span style={{display: 'inline-block', minWidth: ch === ' ' ? '0.32em' : undefined}}>{ch}</span>
            </Reveal>
          ))}
        </div>
        <div
          style={{
            marginTop: 34,
            height: 3,
            width: 520 * line,
            background: `linear-gradient(90deg, rgba(152,136,128,0), ${C.primary}, rgba(152,136,128,0))`,
          }}
        />
        <FadeUp delay={42} style={{marginTop: 34}}>
          <div style={{fontSize: 46, fontWeight: 500, color: C.textSecondary, letterSpacing: '0.02em'}}>
            Explore interiors in <span style={{fontWeight: 800, color: C.primary}}>3D</span>
          </div>
        </FadeUp>
      </AbsoluteFill>
    </AbsoluteFill>
  );
};
