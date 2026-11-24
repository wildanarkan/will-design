// Synthesises the promo's soundtrack and sound effects from scratch (no samples,
// no downloads), so the audio is original work of this repo and fully licence-clear.
// Deterministic: a seeded PRNG drives all noise, so every run writes identical files.
//
//   node scripts/make-audio.mjs   ->  public/audio/{music,whoosh,swish,pop,tick,chime,riser,boom}.wav
import {mkdirSync, writeFileSync} from 'node:fs';
import {dirname, join, resolve} from 'node:path';
import {fileURLToPath} from 'node:url';

const SR = 48000;
const out = join(resolve(dirname(fileURLToPath(import.meta.url)), '..'), 'public', 'audio');
mkdirSync(out, {recursive: true});

// ---------------------------------------------------------------- utilities
let seed = 0x5eed1234;
const rand = () => {
  // mulberry32
  seed |= 0;
  seed = (seed + 0x6d2b79f5) | 0;
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
};
const noise = () => rand() * 2 - 1;
const TAU = Math.PI * 2;
const mtof = (m) => 440 * 2 ** ((m - 69) / 12);
const buf = (sec) => [new Float32Array(Math.ceil(sec * SR)), new Float32Array(Math.ceil(sec * SR))];
const smooth = (x) => x * x * (3 - 2 * x);
const clamp01 = (x) => Math.min(1, Math.max(0, x));

/** Equal-power pan, p in [-1, 1]. */
const pan = (p) => [Math.cos(((p + 1) * Math.PI) / 4), Math.sin(((p + 1) * Math.PI) / 4)];

/** Chamberlin state-variable filter; returns {lp, bp, hp}. */
const svf = () => {
  let low = 0;
  let band = 0;
  return (x, cutoff, q = 0.7) => {
    const f = 2 * Math.sin((Math.PI * Math.min(cutoff, SR / 6)) / SR);
    low += f * band;
    const high = x - low - (1 / q) * band;
    band += f * high;
    return {lp: low, bp: band, hp: high};
  };
};

/** Schroeder reverb (4 combs + 2 allpasses per channel), in place on a stereo send. */
const reverb = ([l, r], {size = 1, damp = 0.35, fb = 0.8} = {}) => {
  const run = (x, spread) => {
    const y = new Float32Array(x.length);
    for (const d of [1557, 1617, 1491, 1422]) {
      const len = Math.round((d + spread) * size);
      const line = new Float32Array(len);
      let i = 0;
      let lpState = 0;
      for (let n = 0; n < x.length; n++) {
        const o = line[i];
        lpState = o * (1 - damp) + lpState * damp;
        line[i] = x[n] + lpState * fb;
        y[n] += o * 0.25;
        i = (i + 1) % len;
      }
    }
    for (const d of [225, 556]) {
      const len = Math.round((d + spread) * size);
      const line = new Float32Array(len);
      let i = 0;
      for (let n = 0; n < y.length; n++) {
        const b = line[i];
        const v = y[n] + b * 0.5;
        line[i] = v;
        y[n] = b - v * 0.5;
        i = (i + 1) % len;
      }
    }
    return y;
  };
  return [run(l, 0), run(r, 23)];
};

const mixInto = (dst, src, gain = 1, offset = 0) => {
  for (let c = 0; c < 2; c++) {
    for (let n = 0; n < src[c].length && n + offset < dst[c].length; n++) dst[c][n + offset] += src[c][n] * gain;
  }
};

const normalize = (b, peakDb = -1) => {
  let peak = 0;
  for (const ch of b) for (const v of ch) peak = Math.max(peak, Math.abs(v));
  const g = peak > 0 ? 10 ** (peakDb / 20) / peak : 1;
  for (const ch of b) for (let n = 0; n < ch.length; n++) ch[n] *= g;
  return b;
};

/** Gentle tanh limiter on the master bus. */
const softClip = (b, drive = 1.2) => {
  for (const ch of b) for (let n = 0; n < ch.length; n++) ch[n] = Math.tanh(ch[n] * drive) / Math.tanh(drive);
  return b;
};

const writeWav = (name, [l, r]) => {
  const n = l.length;
  const data = Buffer.alloc(44 + n * 4);
  data.write('RIFF', 0);
  data.writeUInt32LE(36 + n * 4, 4);
  data.write('WAVEfmt ', 8);
  data.writeUInt32LE(16, 16);
  data.writeUInt16LE(1, 20); // PCM
  data.writeUInt16LE(2, 22); // stereo
  data.writeUInt32LE(SR, 24);
  data.writeUInt32LE(SR * 4, 28);
  data.writeUInt16LE(4, 32);
  data.writeUInt16LE(16, 34);
  data.write('data', 36);
  data.writeUInt32LE(n * 4, 40);
  for (let i = 0; i < n; i++) {
    data.writeInt16LE(Math.round(Math.max(-1, Math.min(1, l[i])) * 32767), 44 + i * 4);
    data.writeInt16LE(Math.round(Math.max(-1, Math.min(1, r[i])) * 32767), 46 + i * 4);
  }
  writeFileSync(join(out, `${name}.wav`), data);
  console.log(`♪ ${name}.wav ${(n / SR).toFixed(2)} s`);
};

// ---------------------------------------------------------------- music
// 100 BPM, D major, warm minimal pop-ambient. Sections follow the video's scenes:
//   0–3 s hook (pad swell) · 3–7.8 s problem (light pulse) · 7.8–24.7 s showcase/features (full groove)
//   24.7–30 s outro (pad + bell, fade).
const music = () => {
  const LEN = 30;
  const BEAT = 60 / 100;
  const STEP = BEAT / 4; // 16th
  const T_PULSE = 3.0;
  const T_FULL = 7.83; // showcase cut (frame 235)
  const T_OUTRO = 24.67; // outro cut (frame 740)

  const chords = [
    {root: 38, notes: [50, 54, 57, 61, 64]}, // Dmaj9
    {root: 35, notes: [47, 50, 54, 57, 61]}, // Bm9
    {root: 31, notes: [55, 59, 62, 66, 69]}, // Gmaj9
    {root: 33, notes: [52, 57, 59, 61, 64]}, // A6/9
    {root: 38, notes: [50, 54, 57, 61, 64]}, // Dmaj9
    {root: 31, notes: [55, 59, 62, 66, 69]}, // Gmaj9
    {root: 38, notes: [50, 57, 62, 64, 66]}, // D add9 (resolve)
  ];
  const CH = 4 * BEAT * 2; // two bars per chord = 4.8 s
  const chordAt = (t) => chords[Math.min(chords.length - 1, Math.floor(t / CH))];

  const dry = buf(LEN);
  const send = buf(LEN);
  const N = dry[0].length;

  // Sidechain envelope from the kick pattern (ducks pad + bass for a modern pump).
  const duck = new Float32Array(N).fill(1);
  const kicks = [];
  for (let t = 0; t < LEN; t += BEAT) {
    const beatInBar = Math.round(t / BEAT) % 4;
    if (t >= T_FULL - 0.01 && t < T_OUTRO - 0.05) kicks.push(t);
    else if (t >= T_PULSE - 0.01 && t < T_FULL && (beatInBar === 0 || beatInBar === 2)) kicks.push(t);
  }
  for (const k of kicks) {
    const s = Math.round(k * SR);
    for (let n = 0; n < 0.4 * SR && s + n < N; n++) {
      const d = 1 - 0.45 * Math.exp(-n / (0.09 * SR));
      duck[s + n] = Math.min(duck[s + n], d);
    }
  }

  // Master envelope: swell in, fade out.
  const master = (t) => smooth(clamp01(t / 2.2)) * (1 - smooth(clamp01((t - 27.6) / 2.4)));

  // --- pad: additive, detuned, slow chord crossfades through a darkening low-pass
  const padF = [svf(), svf()];
  for (let n = 0; n < N; n++) {
    const t = n / SR;
    let l = 0;
    let r = 0;
    for (let ci = 0; ci < chords.length; ci++) {
      const start = ci * CH;
      const end = ci === chords.length - 1 ? LEN : start + CH;
      if (t < start - 0.01 || t > end + 1.6) continue;
      const env = smooth(clamp01((t - start + 0.6) / 1.2)) * (1 - smooth(clamp01((t - end) / 1.6)));
      if (env <= 0) continue;
      chords[ci].notes.forEach((m, vi) => {
        const f = mtof(m);
        for (const [det, p] of [[-0.006, -0.7], [0, 0], [0.006, 0.7]]) {
          const ph = TAU * f * (1 + det) * t + vi * 1.7;
          const v = (Math.sin(ph) + 0.35 * Math.sin(2 * ph) + 0.12 * Math.sin(3 * ph)) * env * 0.06;
          const [gl, gr] = pan(p * 0.8);
          l += v * gl;
          r += v * gr;
        }
      });
    }
    const cutoff = 900 + 700 * Math.sin(TAU * t / 12) ** 2;
    const lo = padF[0](l, cutoff).lp * duck[n] * master(t);
    const ro = padF[1](r, cutoff).lp * duck[n] * master(t);
    dry[0][n] += lo;
    dry[1][n] += ro;
    send[0][n] += lo * 0.8;
    send[1][n] += ro * 0.8;
  }

  // --- sub bass on chord roots (from the pulse section on)
  const bassF = svf();
  for (let n = 0; n < N; n++) {
    const t = n / SR;
    const on = smooth(clamp01((t - T_PULSE + 0.4) / 1.2)) * (1 - smooth(clamp01((t - T_OUTRO - 1) / 3)));
    if (on <= 0) continue;
    const f = mtof(chordAt(t).root);
    // 2nd/3rd harmonics keep the bass audible on phone speakers.
    const v = bassF(Math.sin(TAU * f * t) + 0.6 * Math.sin(TAU * 2 * f * t) + 0.25 * Math.sin(TAU * 3 * f * t), 320).lp * 0.13 * on * duck[n];
    dry[0][n] += v;
    dry[1][n] += v;
  }

  // --- kick: pitched sine drop, soft
  for (const k of kicks) {
    const s = Math.round(k * SR);
    let ph = 0;
    for (let n = 0; n < 0.45 * SR && s + n < N; n++) {
      const tt = n / SR;
      const f = 52 + 110 * Math.exp(-tt / 0.025);
      ph += (TAU * f) / SR;
      const v = (Math.sin(ph) + 0.35 * Math.sin(2 * ph) * Math.exp(-tt / 0.05)) * Math.exp(-tt / 0.14) * 0.42 * (k < T_FULL ? 0.7 : 1);
      dry[0][s + n] += v;
      dry[1][s + n] += v;
    }
  }

  // --- snaps on 2 & 4 (full section), shaker 8ths (pulse + full)
  for (let t = T_PULSE; t < T_OUTRO - 0.05; t += BEAT / 2) {
    const s = Math.round(t * SR);
    const idx = Math.round((t - T_PULSE) / (BEAT / 2));
    const off = idx % 2 === 1;
    // shaker
    const hf = svf();
    const shakerGain = (off ? 0.12 : 0.07) * (t < T_FULL ? 0.8 : 1);
    const [hl, hr] = pan(off ? 0.35 : -0.35);
    for (let n = 0; n < 0.07 * SR && s + n < N; n++) {
      const v = hf(noise(), 7000, 0.8).hp * Math.exp(-n / (0.018 * SR)) * shakerGain;
      dry[0][s + n] += v * hl;
      dry[1][s + n] += v * hr;
    }
    // snap on beats 2 and 4
    const beatIdx = Math.round(t / BEAT);
    if (!off && t >= T_FULL - 0.01 && beatIdx % 2 === 1) {
      const sf = svf();
      for (let n = 0; n < 0.25 * SR && s + n < N; n++) {
        const tt = n / SR;
        const env = Math.exp(-tt / 0.05) + 0.4 * Math.exp(-Math.max(0, tt - 0.012) / 0.03) * (tt > 0.012 ? 1 : 0);
        const v = sf(noise(), 1800, 1.2).bp * env * 0.22;
        dry[0][s + n] += v;
        dry[1][s + n] += v;
        send[0][s + n] += v * 0.6;
        send[1][s + n] += v * 0.6;
      }
    }
  }

  // --- pluck arpeggio (16ths) with ping-pong delay, full section only
  const arp = buf(LEN);
  const pattern = [0, 2, 4, 1, 3, 4, 2, 0, 4, 3, 1, 2, 0, 4, 2, 3];
  let step = 0;
  for (let t = T_FULL; t < T_OUTRO + 1.2; t += STEP, step++) {
    if (step % 16 === 15 || (step % 8 === 6 && step % 32 > 16)) continue; // breathing room
    const c = chordAt(t);
    const m = c.notes[pattern[step % 16]] + 12;
    const f = mtof(m);
    const s = Math.round(t * SR);
    const accent = step % 4 === 0 ? 1 : 0.7;
    const fade = 1 - smooth(clamp01((t - T_OUTRO) / 1.2));
    const [gl, gr] = pan(Math.sin(step * 0.9) * 0.5);
    for (let n = 0; n < 0.5 * SR && s + n < N; n++) {
      const tt = n / SR;
      const env = (1 - Math.exp(-tt / 0.002)) * Math.exp(-tt / 0.14);
      const v = (Math.sin(TAU * f * tt) + 0.25 * Math.sin(TAU * 2 * f * tt) * Math.exp(-tt / 0.04)) * env * 0.17 * accent * fade;
      arp[0][s + n] += v * gl;
      arp[1][s + n] += v * gr;
    }
  }
  // ping-pong delay, dotted 8th
  const D = Math.round(BEAT * 0.75 * SR);
  const dl = new Float32Array(N);
  const dr = new Float32Array(N);
  for (let n = 0; n < N; n++) {
    const inL = arp[0][n];
    const inR = arp[1][n];
    dl[n] = inL + (n >= D ? dr[n - D] * 0.38 : 0);
    dr[n] = inR + (n >= D ? dl[n - D] * 0.38 : 0);
  }
  for (let n = 0; n < N; n++) {
    const t = n / SR;
    const l = (arp[0][n] + (dl[n] - arp[0][n]) * 0.55) * master(t);
    const r = (arp[1][n] + (dr[n] - arp[1][n]) * 0.55) * master(t);
    dry[0][n] += l;
    dry[1][n] += r;
    send[0][n] += l * 0.5;
    send[1][n] += r * 0.5;
  }

  // --- outro bell motif
  const bell = [
    [T_OUTRO + 0.05, 74],
    [T_OUTRO + 0.65, 78],
    [T_OUTRO + 1.25, 81],
    [T_OUTRO + 2.45, 85],
  ];
  for (const [t0, m] of bell) {
    const f = mtof(m);
    const s = Math.round(t0 * SR);
    for (let n = 0; n < 3.5 * SR && s + n < N; n++) {
      const tt = n / SR;
      let v = 0;
      [[1, 1, 1.4], [2.0, 0.35, 0.7], [3.01, 0.18, 0.4], [4.2, 0.08, 0.25]].forEach(([ratio, amp, dec]) => {
        v += Math.sin(TAU * f * ratio * tt) * amp * Math.exp(-tt / dec);
      });
      v *= (1 - Math.exp(-tt / 0.003)) * 0.13 * master(t0 + tt);
      dry[0][s + n] += v * 0.9;
      dry[1][s + n] += v;
      send[0][s + n] += v;
      send[1][s + n] += v;
    }
  }

  mixInto(dry, reverb(send, {size: 1.25, fb: 0.82}), 0.45);
  // final master fade (reverb tail included)
  for (let n = 0; n < N; n++) {
    const t = n / SR;
    const g = 1 - smooth(clamp01((t - 28.4) / 1.55));
    dry[0][n] *= g;
    dry[1][n] *= g;
  }
  return normalize(softClip(normalize(dry, -2), 1.3), -1.5);
};

// ---------------------------------------------------------------- sound effects
/** Air whoosh: band-passed noise with a sweeping centre and a moving pan. */
const whoosh = (dur, f0, f1, f2, {q = 1.2, panFrom = -0.6, panTo = 0.6, peak = 0.45} = {}) => {
  const b = buf(dur);
  const fl = svf();
  const fr = svf();
  const N = b[0].length;
  for (let n = 0; n < N; n++) {
    const x = n / N;
    const env = Math.sin(Math.PI * clamp01(x / peak) * 0.5) ** 2 * (x < peak ? 1 : Math.exp(-(x - peak) * 6));
    const f = x < peak ? f0 * (f1 / f0) ** (x / peak) : f1 * (f2 / f1) ** ((x - peak) / (1 - peak));
    const [gl, gr] = pan(panFrom + (panTo - panFrom) * smooth(x));
    const nz = noise();
    b[0][n] = fl(nz, f, q).bp * env * gl;
    b[1][n] = fr(nz * 0.8 + noise() * 0.2, f * 1.03, q).bp * env * gr;
  }
  mixInto(b, reverb(b.map((c) => c.slice()), {size: 0.6, fb: 0.6}), 0.25);
  return normalize(b, -3);
};

const pop = () => {
  const b = buf(0.3);
  for (let n = 0; n < b[0].length; n++) {
    const t = n / SR;
    const f = 520 + 380 * (1 - Math.exp(-t / 0.02));
    const v = Math.sin(TAU * f * t) * Math.exp(-t / 0.05) * (1 - Math.exp(-t / 0.001)) + 0.15 * noise() * Math.exp(-t / 0.004);
    b[0][n] = v;
    b[1][n] = v;
  }
  return normalize(b, -4);
};

const tick = () => {
  const b = buf(0.12);
  const f = svf();
  for (let n = 0; n < b[0].length; n++) {
    const t = n / SR;
    const v = Math.sin(TAU * 2400 * t) * Math.exp(-t / 0.012) * 0.7 + f(noise(), 5000, 1).bp * Math.exp(-t / 0.005);
    b[0][n] = v;
    b[1][n] = v;
  }
  return normalize(b, -6);
};

/** Glassy bell chord for the logo (D major add9). */
const chime = () => {
  const b = buf(3.2);
  const notes = [74, 78, 81, 88];
  notes.forEach((m, i) => {
    const f = mtof(m);
    const s = Math.round(i * 0.045 * SR);
    const [gl, gr] = pan(-0.4 + i * 0.27);
    for (let n = 0; s + n < b[0].length; n++) {
      const t = n / SR;
      let v = 0;
      [[1, 1, 1.2], [2.0, 0.3, 0.5], [2.76, 0.12, 0.3], [5.4, 0.05, 0.12]].forEach(([ratio, amp, dec]) => {
        v += Math.sin(TAU * f * ratio * t) * amp * Math.exp(-t / dec);
      });
      v *= 1 - Math.exp(-t / 0.002);
      b[0][s + n] += v * gl;
      b[1][s + n] += v * gr;
    }
  });
  mixInto(b, reverb(b.map((c) => c.slice()), {size: 1.1, fb: 0.78}), 0.5);
  return normalize(b, -3);
};

/** Tension riser that peaks at its end (place so it ends on the cut). */
const riser = () => {
  const dur = 1.3;
  const b = buf(dur);
  const fl = svf();
  const fr = svf();
  const N = b[0].length;
  let ph = 0;
  for (let n = 0; n < N; n++) {
    const x = n / N;
    const env = x ** 2.2 * (x > 0.97 ? (1 - x) / 0.03 : 1);
    const f = 300 * (6000 / 300) ** x;
    ph += (TAU * (220 + 660 * x * x)) / SR;
    const tone = Math.sin(ph) * 0.25;
    b[0][n] = (fl(noise(), f, 2).bp + tone) * env;
    b[1][n] = (fr(noise(), f * 1.05, 2).bp + tone) * env;
  }
  return normalize(b, -3);
};

/** Soft cinematic sub thump. */
const boom = () => {
  const b = buf(1.6);
  let ph = 0;
  const f = svf();
  for (let n = 0; n < b[0].length; n++) {
    const t = n / SR;
    ph += (TAU * (38 + 42 * Math.exp(-t / 0.08))) / SR;
    const v = Math.sin(ph) * Math.exp(-t / 0.45) * (1 - Math.exp(-t / 0.004)) + f(noise(), 400, 0.7).lp * Math.exp(-t / 0.06) * 0.6;
    b[0][n] = v;
    b[1][n] = v;
  }
  return normalize(b, -2);
};

writeWav('music', music());
writeWav('whoosh', whoosh(0.8, 250, 2600, 700));
writeWav('swish', whoosh(0.45, 900, 4200, 2200, {q: 1.6, panFrom: 0.5, panTo: -0.5, peak: 0.35}));
writeWav('pop', pop());
writeWav('tick', tick());
writeWav('chime', chime());
writeWav('riser', riser());
writeWav('boom', boom());
