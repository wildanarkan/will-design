import React from 'react';
import {Img, staticFile} from 'remotion';

export type Screen = {src: string; landscape?: boolean; opacity: number};

/**
 * Minimal device frame. Always laid out portrait; rotate the whole phone with
 * `rotate` and mark landscape screenshots so they counter-rotate inside.
 */
export const Phone: React.FC<{
  width: number;
  screens: Screen[];
  rotate?: number;
  scale?: number;
  style?: React.CSSProperties;
  shadow?: number;
}> = ({width, screens, rotate = 0, scale = 1, style, shadow = 1}) => {
  const bezel = Math.round(width * 0.028);
  const screenW = width - bezel * 2;
  const screenH = Math.round((screenW * 1600) / 720);
  const height = screenH + bezel * 2;
  const radius = width * 0.12;
  return (
    <div
      style={{
        width,
        height,
        borderRadius: radius,
        background: 'linear-gradient(145deg, #3a3431 0%, #151211 55%, #2b2624 100%)',
        padding: bezel,
        transform: `rotate(${rotate}deg) scale(${scale})`,
        boxShadow: `0 ${60 * shadow}px ${120 * shadow}px rgba(43,38,36,${0.35 * shadow}), 0 ${12 * shadow}px ${30 * shadow}px rgba(43,38,36,${0.25 * shadow}), inset 0 0 0 2px rgba(255,255,255,0.08)`,
        ...style,
      }}
    >
      <div
        style={{
          position: 'relative',
          width: screenW,
          height: screenH,
          borderRadius: radius - bezel,
          overflow: 'hidden',
          background: '#000',
        }}
      >
        {screens.map((s) =>
          s.opacity <= 0 ? null : (
            <Img
              key={s.src}
              src={staticFile(s.src)}
              style={
                s.landscape
                  ? {
                      position: 'absolute',
                      width: screenH,
                      height: screenW,
                      left: (screenW - screenH) / 2,
                      top: (screenH - screenW) / 2,
                      transform: 'rotate(-90deg)',
                      opacity: s.opacity,
                    }
                  : {position: 'absolute', inset: 0, width: '100%', height: '100%', opacity: s.opacity}
              }
            />
          ),
        )}
        {/* glass highlight */}
        <div
          style={{
            position: 'absolute',
            inset: 0,
            background: 'linear-gradient(115deg, rgba(255,255,255,0.10) 0%, rgba(255,255,255,0) 32%)',
            pointerEvents: 'none',
          }}
        />
      </div>
    </div>
  );
};
