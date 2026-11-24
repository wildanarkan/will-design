import React from 'react';
import {interpolate} from 'remotion';
import {clamp, easeOut} from '../anim';
import {C} from '../theme';

/**
 * Isometric cube mark, same geometry as WdLogo.kt.
 * `draw` 0→1 strokes the outline, `fill` 0→1 fades in the faces.
 */
export const Logo: React.FC<{size: number; draw?: number; fill?: number; stroke?: string}> = ({
  size,
  draw = 1,
  fill = 1,
  stroke = C.textPrimary,
}) => {
  const p = (x: number, y: number) => `${x * 100},${y * 100}`;
  const top = p(0.5, 0.06);
  const tl = p(0.1, 0.28);
  const tr = p(0.9, 0.28);
  const bl = p(0.1, 0.72);
  const br = p(0.9, 0.72);
  const c = p(0.5, 0.5);
  const bottom = p(0.5, 0.94);
  const faces = [
    {pts: [top, tr, c, tl], color: C.surface},
    {pts: [tl, c, bottom, bl], color: C.iconContainer},
    {pts: [tr, c, bottom, br], color: C.primary},
  ];
  const len = 260;
  return (
    <svg width={size} height={size} viewBox="0 0 100 100" style={{overflow: 'visible'}}>
      {faces.map((f, i) => {
        const fi = interpolate(fill, [i * 0.2, 0.6 + i * 0.2], [0, 1], {...clamp, easing: easeOut});
        return (
          <polygon
            key={i}
            points={f.pts.join(' ')}
            fill={f.color}
            fillOpacity={fi}
            stroke={stroke}
            strokeWidth={6}
            strokeLinejoin="round"
            strokeDasharray={len}
            strokeDashoffset={len * (1 - draw)}
          />
        );
      })}
    </svg>
  );
};
