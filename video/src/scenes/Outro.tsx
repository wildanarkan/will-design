import React from 'react';
import {AbsoluteFill, useCurrentFrame} from 'remotion';
import {ease, outro, pop, range} from '../anim';
import {Logo} from '../components/Logo';
import {FadeUp, Reveal} from '../components/Reveal';
import {C, FONT} from '../theme';

export const OUTRO_FRAMES = 160;

/** 25–30 s: logo lock-up, tagline, platform line, clean fade. */
export const Outro: React.FC = () => {
  const frame = useCurrentFrame();
  const mark = pop(frame, 4);
  const fade = outro(frame, OUTRO_FRAMES, 26);
  const ring = ease(frame, 0, 60);

  return (
    <AbsoluteFill style={{background: C.background, fontFamily: FONT}}>
      <AbsoluteFill
        style={{
          opacity: fade,
          alignItems: 'center',
          justifyContent: 'center',
          transform: `scale(${1 + (1 - fade) * 0.04})`,
          filter: `blur(${(1 - fade) * 6}px)`,
        }}
      >
        {/* Concentric rings for depth */}
        {[0, 1, 2].map((i) => (
          <div
            key={i}
            style={{
              position: 'absolute',
              width: 560 + i * 300,
              height: 560 + i * 300,
              borderRadius: '50%',
              border: `2px solid rgba(152,136,128,${0.22 - i * 0.06})`,
              transform: `translateY(-170px) scale(${0.6 + 0.4 * ring + frame * 0.0006 * (i + 1)})`,
              opacity: ring,
            }}
          />
        ))}
        <div style={{transform: `translateY(-60px) scale(${0.6 + 0.4 * mark}) rotate(${(1 - mark) * -30}deg)`, opacity: mark}}>
          <Logo size={230} />
        </div>
        <div style={{height: 70}} />
        <Reveal delay={14} duration={28}>
          <div style={{fontWeight: 800, fontSize: 112, letterSpacing: '0.08em', color: C.textPrimary}}>WILL DESIGN</div>
        </Reveal>
        <FadeUp delay={26} style={{marginTop: 22}}>
          <div style={{fontSize: 46, fontWeight: 500, color: C.textSecondary}}>
            Explore interiors in <span style={{fontWeight: 800, color: C.primary}}>3D</span>
          </div>
        </FadeUp>
        <div style={{display: 'flex', gap: 18, marginTop: 70}}>
          {['Android', 'CC0 3D content'].map((t, i) => {
            const p = pop(frame, 40 + i * 6);
            return (
              <div
                key={t}
                style={{
                  padding: '18px 34px',
                  borderRadius: 999,
                  fontSize: 32,
                  fontWeight: 600,
                  background: i === 0 ? C.primary : C.secondaryContainer,
                  color: i === 0 ? '#FFFFFF' : C.onSecondaryContainer,
                  transform: `translateY(${(1 - p) * 40}px)`,
                  opacity: range(frame, 40 + i * 6, 52 + i * 6, [0, 1]),
                }}
              >
                {t}
              </div>
            );
          })}
        </div>
      </AbsoluteFill>
    </AbsoluteFill>
  );
};
