import {linearTiming, TransitionSeries} from '@remotion/transitions';
import {wipe} from '@remotion/transitions/wipe';
import React from 'react';
import {AbsoluteFill, interpolate, useCurrentFrame} from 'remotion';
import {clamp, ease, easeInOut, pop, range} from '../anim';
import {design, Design, modelFile, spec} from '../catalog';
import {Reveal} from '../components/Reveal';
import {Room3D} from '../components/Room3D';
import {C, FONT, HEIGHT, SAFE_X, WIDTH} from '../theme';

const SHOTS = [
  {id: 'industrial-loft-living', yaw: [-1.05, -0.35], pitch: -0.5, zoom: [1.16, 1.02]},
  {id: 'modern-bed-room', yaw: [0.15, -0.55], pitch: -0.48, zoom: [1.1, 0.98]},
  {id: 'focus-workspace', yaw: [-0.9, -0.2], pitch: -0.52, zoom: [1.18, 1.04]},
] as const;

export const SHOT_FRAMES = 115;
export const SHOT_TRANSITION = 18;
export const SHOWCASE_FRAMES = SHOT_FRAMES * SHOTS.length - SHOT_TRANSITION * (SHOTS.length - 1);

const Pill: React.FC<{children: React.ReactNode; dark?: boolean}> = ({children, dark}) => (
  <div
    style={{
      display: 'inline-flex',
      alignItems: 'center',
      gap: 14,
      padding: '14px 28px',
      borderRadius: 999,
      fontSize: 30,
      fontWeight: 600,
      letterSpacing: '0.02em',
      background: dark ? 'rgba(246,245,248,0.08)' : C.secondaryContainer,
      color: dark ? C.surface : C.onSecondaryContainer,
      border: dark ? '1.5px solid rgba(246,245,248,0.16)' : 'none',
    }}
  >
    {children}
  </div>
);

const SpecCard: React.FC<{label: string; value: string; delay: number}> = ({label, value, delay}) => {
  const frame = useCurrentFrame();
  const t = pop(frame, delay);
  const o = ease(frame, delay, 18);
  return (
    <div
      style={{
        opacity: o,
        transform: `translateY(${(1 - t) * 60}px) scale(${0.94 + 0.06 * t})`,
        background: 'rgba(43,38,36,0.62)',
        backdropFilter: 'blur(18px)',
        border: '1.5px solid rgba(246,245,248,0.10)',
        borderRadius: 30,
        padding: '22px 30px',
        display: 'flex',
        alignItems: 'center',
        gap: 24,
      }}
    >
      <div style={{width: 10, height: 52, borderRadius: 5, background: C.primary, flexShrink: 0}} />
      <div style={{minWidth: 0}}>
        <div style={{fontSize: 24, fontWeight: 600, letterSpacing: '0.12em', textTransform: 'uppercase', color: C.secondaryContainer}}>
          {label}
        </div>
        <div style={{fontSize: 33, fontWeight: 600, color: C.surface, marginTop: 6, lineHeight: 1.25}}>{value}</div>
      </div>
    </div>
  );
};

const Shot: React.FC<{d: Design; index: number; cfg: (typeof SHOTS)[number]}> = ({d, index, cfg}) => {
  const frame = useCurrentFrame();
  const t = interpolate(frame, [0, SHOT_FRAMES], [0, 1], {...clamp, easing: easeInOut});
  const yaw = interpolate(t, [0, 1], [...cfg.yaw]);
  const zoom = interpolate(t, [0, 1], [...cfg.zoom]);
  const roomIn = ease(frame, 0, 34);
  const words = d.title.split(' ');
  // Break the title into two balanced lines.
  const cut = Math.ceil(words.length / 2);
  const lines = words.length > 2 ? [words.slice(0, cut).join(' '), words.slice(cut).join(' ')] : [d.title];

  return (
    <AbsoluteFill
      style={{
        background: `radial-gradient(ellipse 110% 60% at 50% 52%, ${C.viewerOverlay} 0%, #120f0e 62%, ${C.viewerBackground} 100%)`,
        fontFamily: FONT,
      }}
    >
      {/* Floor glow */}
      <AbsoluteFill
        style={{
          background: 'radial-gradient(ellipse 60% 16% at 50% 66%, rgba(200,186,182,0.20) 0%, rgba(0,0,0,0) 100%)',
          opacity: roomIn,
        }}
      />
      <AbsoluteFill style={{opacity: roomIn, transform: `translateY(${(1 - roomIn) * 80}px)`}}>
        <Room3D
          model={modelFile(d)}
          width={WIDTH}
          height={HEIGHT}
          orbit={{yaw, pitch: cfg.pitch, zoom, lift: -0.02}}
        />
      </AbsoluteFill>

      {/* Header */}
      <div style={{position: 'absolute', top: 190, left: SAFE_X, right: SAFE_X}}>
        <div style={{display: 'flex', alignItems: 'center', gap: 22, opacity: ease(frame, 4, 20)}}>
          <div style={{fontSize: 28, fontWeight: 700, letterSpacing: '0.2em', color: C.primary}}>
            {String(index + 1).padStart(2, '0')} / {String(SHOTS.length).padStart(2, '0')}
          </div>
          <div style={{height: 2, width: 90 * ease(frame, 8, 24), background: C.primary}} />
          <Pill dark>{d.style}</Pill>
        </div>
        <div style={{marginTop: 30, fontSize: 82, fontWeight: 800, lineHeight: 1.04, letterSpacing: '-0.03em', color: C.surface}}>
          {lines.map((l, i) => (
            <Reveal key={l} delay={8 + i * 6} duration={26}>
              {l}
            </Reveal>
          ))}
        </div>
      </div>

      {/* Specs from catalog.json */}
      <div style={{position: 'absolute', bottom: 170, left: SAFE_X, right: SAFE_X, display: 'flex', flexDirection: 'column', gap: 18}}>
        {(['DIMENSIONS', 'MATERIALS', 'LIGHTING'] as const).map((icon, i) => {
          const s = spec(d, icon);
          return <SpecCard key={icon} label={s.label} value={s.value} delay={30 + i * 9} />;
        })}
      </div>

      {/* Orbit hint */}
      <OrbitHint frame={frame} />
    </AbsoluteFill>
  );
};

const OrbitHint: React.FC<{frame: number}> = ({frame}) => {
  const o = range(frame, 20, 40, [0, 1]) * range(frame, SHOT_FRAMES - 26, SHOT_FRAMES - 10, [1, 0]);
  const sweep = (frame * 2.2) % 360;
  return (
    <div style={{position: 'absolute', right: SAFE_X, top: 214, opacity: o * 0.9}}>
      <svg width={64} height={64} viewBox="0 0 64 64">
        <circle cx={32} cy={32} r={26} fill="none" stroke="rgba(246,245,248,0.18)" strokeWidth={3} />
        <circle
          cx={32}
          cy={32}
          r={26}
          fill="none"
          stroke={C.secondaryContainer}
          strokeWidth={3.5}
          strokeLinecap="round"
          strokeDasharray="40 200"
          transform={`rotate(${sweep} 32 32)`}
        />
        <text x={32} y={39} textAnchor="middle" fontFamily={FONT} fontWeight={800} fontSize={19} fill={C.surface}>
          3D
        </text>
      </svg>
    </div>
  );
};

/** 8–18 s: real GLBs from the catalog, orbiting, with catalog specs. */
export const Showcase: React.FC = () => (
  <TransitionSeries>
    {SHOTS.map((cfg, i) => (
      <React.Fragment key={cfg.id}>
        {i > 0 && (
          <TransitionSeries.Transition
            presentation={wipe({direction: 'from-right'})}
            timing={linearTiming({durationInFrames: SHOT_TRANSITION, easing: easeInOut})}
          />
        )}
        <TransitionSeries.Sequence durationInFrames={SHOT_FRAMES}>
          <Shot d={design(cfg.id)} index={i} cfg={cfg} />
        </TransitionSeries.Sequence>
      </React.Fragment>
    ))}
  </TransitionSeries>
);
