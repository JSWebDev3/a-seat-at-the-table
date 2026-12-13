import {loadFont as loadFraunces} from '@remotion/google-fonts/Fraunces';
import {loadFont as loadInter} from '@remotion/google-fonts/Inter';

// Palette based on the app theme (core/ui/theme/Theme.kt):
// secondary #276E5E, secondaryContainer #B3E3D2, background #F4F1EC,
// surfaceVariant #E9E3DA, tertiary #9A4A2E. Deep green and gold are
// video-only accents built around those.
export const colors = {
  deepGreen: '#0F3A31',
  green: '#276E5E',
  mint: '#B3E3D2',
  cream: '#F4F1EC',
  creamDeep: '#E9E3DA',
  gold: '#C9A45C',
  goldSoft: '#E6CF9E',
  terracotta: '#9A4A2E',
  ink: '#1C1B1A',
  inkSoft: '#4A4640',
} as const;

const fraunces = loadFraunces('normal', {
  weights: ['400', '600'],
  subsets: ['latin'],
});

const inter = loadInter('normal', {
  weights: ['400', '500', '600'],
  subsets: ['latin'],
});

export const fonts = {
  display: `${fraunces.fontFamily}, Georgia, serif`,
  body: `${inter.fontFamily}, "Segoe UI", sans-serif`,
} as const;
