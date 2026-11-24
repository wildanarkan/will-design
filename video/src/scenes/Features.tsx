import React from 'react';
import {AbsoluteFill, Img, interpolate, Sequence, staticFile, useCurrentFrame} from 'remotion';
import {clamp, ease, easeInOut, outro, range} from '../anim';
import {Phone} from '../components/Phone';
import {FadeUp, Reveal} from '../components/Reveal';
import {C, FONT, SAFE_X} from '../theme';

export const FEATURES_FRAMES = 228;
const BEAT = 57;

const BEATS = [
  {title: 'Resumable downloads', sub: 'Verified with SHA-256, cached on device.'},
  {title: 'Orbit · Pan · Zoom', sub: 'Pinch, drag, or let it auto-rotate.'},
  {title: 'Pin furniture notes', sub: 'Drop labelled 3D pins in Editor mode.'},
  {title: 'Works offline', sub: 'Downloaded once, explored anywhere.'},
];

/** Furniture cut-outs from the catalog, floating at different depths (parallax). */
const FLOATERS = [
  {src: 'designs/thumbs/sofa_03.png', x: -60, y: 640, size: 330, depth: 0.5, blur: 5, rot: -8},
  {src: 'designs/thumbs/potted_plant_02.png', x: 860, y: 520, size: 300, depth: 0.85, blur: 0, rot: 6},
  {src: 'designs/thumbs/mid_century_lounge_chair.png', x: 790, y: 1420, size: 330, depth: 1.1, blur: 0, rot: -4},
  {src: 'designs/thumbs/modern_ceiling_lamp_01.png', x: 70, y: 1280, size: 260, depth: 0.35, blur: 8, rot: 10},
  {src: 'designs/thumbs/side_table_01.png', x: 40, y: 1610, size: 220, depth: 0.7, blur: 2, rot: 0},
];

const Beat: React.FC<{i: number}> = ({i}) => {
  const frame = useCurrentFrame();
  const o = i === BEATS.length - 1 ? 1 : outro(frame, BEAT + 4, 10);
  return (
    <div style={{position: 'absolute', top: 180, left: SAFE_X, right: SAFE_X, opacity: o, filter: `blur(${(1 - o) * 10}px)`}}>
      <div style={{display: 'flex', alignItems: 'baseline', gap: 22}}>
        <Reveal delay={0} duration={22}>
          <div style={{fontSize: 30, fontWeight: 700, letterSpacing: '0.22em', color: C.primary}}>{String(i + 1).padStart(2, '0')}</div>
        </Reveal>
        <div style={{height: 2, width: 70 * ease(frame, 4, 20), background: C.primary, transform: 'translateY(-10px)'}} />
      </div>
      <Reveal delay={3} duration={24} style={{marginTop: 14}}>
        <div style={{fontSize: 84, fontWeight: 800, letterSpacing: '-0.03em', color: C.textPrimary, lineHeight: 1.05}}>
          {BEATS[i].title}
        </div>
      </Reveal>
      <FadeUp delay={12} style={{marginTop: 18}}>
        <div style={{fontSize: 38, fontWeight: 500, color: C.textSecondary}}>{BEATS[i].sub}</div>
      </FadeUp>
    </div>
  );
};

/** 18–25 s: real app screenshots in a floating phone that turns to landscape for the viewer. */
export const Features: React.FC = () => {
  const frame = useCurrentFrame();
  const enter = ease(frame, 0, 34);
  const rot = range(frame, BEAT - 10, BEAT + 12, [0, 90]) - range(frame, BEAT * 3 - 10, BEAT * 3 + 12, [0, 90]);
  const scale = interpolate(rot, [0, 90], [1, 0.9]);
  // Like a real device: the screen dims while it turns, then the re-oriented UI fades in.
  const outAt = (at: number) => range(frame, at - 10, at - 2, [1, 0]);
  const inAt = (at: number) => range(frame, at + 3, at + 11, [0, 1]);
  const cross = (at: number) => range(frame, at - 4, at + 6, [0, 1], easeInOut);
  const r1 = BEAT + 1;
  const r2 = BEAT * 3 + 1;
  const b = cross(BEAT * 2);
  const float = Math.sin(frame / 22) * 10;

  return (
    <AbsoluteFill style={{background: `linear-gradient(180deg, ${C.surface} 0%, ${C.background} 100%)`, fontFamily: FONT, overflow: 'hidden'}}>
      {FLOATERS.map((f) => (
        <Img
          key={f.src}
          src={staticFile(f.src)}
          style={{
            position: 'absolute',
            left: f.x,
            top: f.y - frame * 1.3 * f.depth + (1 - enter) * 200 * f.depth,
            width: f.size,
            height: f.size,
            objectFit: 'contain',
            filter: `blur(${f.blur}px) drop-shadow(0 30px 30px rgba(95,85,82,0.18))`,
            opacity: 0.85 * enter,
            transform: `rotate(${f.rot + frame * 0.03 * f.depth}deg)`,
          }}
        />
      ))}

      <AbsoluteFill style={{alignItems: 'center', justifyContent: 'center'}}>
        <div style={{transform: `translateY(${150 + float + (1 - enter) * 900}px)`}}>
          <Phone
            width={500}
            rotate={rot}
            scale={scale}
            screens={[
              {src: 'screens/13_detail_downloading.png', opacity: outAt(r1)},
              {src: 'screens/04_viewer_view_mode.png', landscape: true, opacity: inAt(r1) * (1 - b)},
              {src: 'screens/11_pin_info_sheet.png', landscape: true, opacity: b * outAt(r2)},
              {src: 'screens/14_detail_cached.png', opacity: inAt(r2)},
            ]}
          />
        </div>
      </AbsoluteFill>

      {BEATS.map((_, i) => (
        <Sequence key={i} from={i * BEAT} durationInFrames={i === BEATS.length - 1 ? FEATURES_FRAMES - i * BEAT : BEAT + 4} layout="none">
          <Beat i={i} />
        </Sequence>
      ))}

      {/* Progress */}
      <div style={{position: 'absolute', bottom: 160, left: SAFE_X, right: SAFE_X, display: 'flex', gap: 14}}>
        {BEATS.map((_, i) => {
          const p = interpolate(frame, [i * BEAT, (i + 1) * BEAT], [0, 1], clamp);
          return (
            <div key={i} style={{flex: 1, height: 6, borderRadius: 3, background: 'rgba(152,136,128,0.22)', overflow: 'hidden'}}>
              <div style={{width: `${p * 100}%`, height: '100%', background: C.primary}} />
            </div>
          );
        })}
      </div>
    </AbsoluteFill>
  );
};
