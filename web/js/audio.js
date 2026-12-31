// Sonidos sintetizados: no hay archivos de audio.
let ctx = null, on = true, out = null;
const last = {};
export function setSound(v) { on = v; }
export function unlock() {
  if (!ctx) { const A = window.AudioContext || window.webkitAudioContext; if (!A) return; ctx = new A(); out = ctx.createGain(); out.gain.value = 0.5; const c = ctx.createDynamicsCompressor(); out.connect(c); c.connect(ctx.destination); }
  if (ctx.state === 'suspended') ctx.resume();
}
export function quiet(v) { if (ctx) v ? ctx.suspend() : ctx.resume(); }
function tone(f, at, len, vol, type = 'sine', to) {
  const o = ctx.createOscillator(), g = ctx.createGain(), t = ctx.currentTime + at; o.type = type; o.frequency.setValueAtTime(f, t); if (to) o.frequency.exponentialRampToValueAtTime(to, t + len);
  g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(vol, t + 0.008); g.gain.exponentialRampToValueAtTime(0.0005, t + len); o.connect(g); g.connect(out); o.start(t); o.stop(t + len + 0.02);
}
function noise(at, len, vol, freq) {
  const n = Math.floor(ctx.sampleRate * len), b = ctx.createBuffer(1, n, ctx.sampleRate), d = b.getChannelData(0); for (let i = 0; i < n; i++) d[i] = (Math.random() * 2 - 1) * Math.pow(1 - i / n, 2);
  const s = ctx.createBufferSource(), f = ctx.createBiquadFilter(), g = ctx.createGain(); s.buffer = b; f.type = 'bandpass'; f.frequency.value = freq; f.Q.value = 0.8; g.gain.value = vol; s.connect(f); f.connect(g); g.connect(out); s.start(ctx.currentTime + at);
}
const pluck = (f, at, v = 0.22) => { tone(f, at, 0.9, v, 'triangle'); tone(f * 2, at, 0.4, v * 0.35); };
const S = {
  tap: () => tone(620, 0, 0.05, 0.08),
  coin: (q) => { tone(1240, 0, 0.12, 0.13 * q); tone(1860, 0.05, 0.2, 0.11 * q); },
  drum: () => { tone(150, 0, 0.22, 0.4, 'sine', 60); noise(0, 0.08, 0.2, 900); },
  hit: () => { noise(0, 0.06, 0.22, 2400 + Math.random() * 1500); tone(200 + Math.random() * 80, 0, 0.07, 0.1, 'triangle'); },
  war: () => { [0, 0.18, 0.36].forEach((t) => tone(130, t, 0.3, 0.4, 'sine', 55)); tone(196, 0.1, 0.8, 0.09, 'sawtooth'); },
  bad: () => { tone(260, 0, 0.35, 0.2, 'triangle', 150); tone(196, 0.14, 0.5, 0.16, 'triangle', 110); },
  good: () => [392, 523, 659].forEach((f, i) => pluck(f, i * 0.08, 0.17)),
  ask: () => [440, 587].forEach((f, i) => pluck(f, i * 0.12, 0.16)),
  rank: () => [294, 370, 440, 587, 740, 880].forEach((f, i) => pluck(f, i * 0.12, 0.24)),
  crown: () => { [294, 370, 440, 587, 740, 880, 1175].forEach((f, i) => pluck(f, i * 0.15, 0.24)); [147, 220, 294].forEach((f) => tone(f, 1.05, 2.4, 0.16, 'triangle')); },
};
const GAP = { coin: 90, hit: 110, tap: 40 };
export function play(id, q = 1) {
  if (!on || !ctx || ctx.state !== 'running') return;
  const n = performance.now(); if (n - (last[id] || 0) < (GAP[id] || 200)) return; last[id] = n;
  try { S[id](q); } catch (e) { /* el sonido nunca debe detener el juego */ }
}
