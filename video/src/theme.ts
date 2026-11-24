import {loadFont} from '@remotion/fonts';
import {staticFile} from 'remotion';

/** Brand tokens from core/designsystem/.../Color.kt (WdColors). */
export const C = {
  background: '#E0E2E4',
  surface: '#F6F5F8',
  primary: '#988880',
  secondaryContainer: '#C8BAB6',
  iconContainer: '#C9BDB8',
  textPrimary: '#5F5552',
  textSecondary: '#6E6866',
  textTertiary: '#8D8784',
  onSecondaryContainer: '#4A403C',
  viewerBackground: '#000000',
  viewerOverlay: '#2B2624',
} as const;

export const FONT = 'Montserrat';

loadFont({
  family: FONT,
  url: staticFile('fonts/montserrat.ttf'),
  weight: '100 900',
});

export const FPS = 30;
export const WIDTH = 1080;
export const HEIGHT = 1920;
/** Keep key text inside this inset from top/bottom (Reels/TikTok/Shorts UI). */
export const SAFE_Y = 150;
export const SAFE_X = 84;
