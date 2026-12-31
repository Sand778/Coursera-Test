// Sonido sintetizado: efectos y una música generativa que cambia con cada era.
let ctx = null, master, music, fxG, verb, on = true, mus = true, era = 0, timer = null, nextT = 0, step = 0;
const SC = [[0, 3, 5, 7, 10], [0, 1, 4, 5, 7, 8], [0, 2, 4, 7, 9], [0, 2, 3, 5, 7, 9, 10], [0, 2, 4, 5, 7, 9, 11], [0, 2, 3, 5, 7, 8, 11], [0, 2, 4, 6, 7, 9, 11], [0, 2, 3, 7, 9, 10], [0, 2, 4, 6, 7, 11]];
const ROOT = [110, 116.5, 130.8, 123.5, 130.8, 110, 130.8, 103.8, 98];
export function setOn(v) { on = v; if (master) master.gain.setTargetAtTime(v ? .8 : 0, ctx.currentTime, .05); }
export function setMusic(v) { mus = v; if (music) music.gain.setTargetAtTime(v ? .34 : 0, ctx.currentTime, .3); }
export function setEra(e) { era = e; }
export function unlock() {
  if (ctx) { if (ctx.state === 'suspended') ctx.resume(); return; }
  const AC = window.AudioContext || window.webkitAudioContext; if (!AC) return;
  ctx = new AC(); master = ctx.createGain(); master.gain.value = on ? .8 : 0; const cmp = ctx.createDynamicsCompressor(); master.connect(cmp); cmp.connect(ctx.destination);
  verb = ctx.createConvolver(); const n = ctx.sampleRate * 2.6, b = ctx.createBuffer(2, n, ctx.sampleRate); for (let c = 0; c < 2; c++) { const d = b.getChannelData(c); for (let i = 0; i < n; i++) d[i] = (Math.random() * 2 - 1) * Math.pow(1 - i / n, 2.8); } verb.buffer = b; const vg = ctx.createGain(); vg.gain.value = .5; verb.connect(vg); vg.connect(master);
  music = ctx.createGain(); music.gain.value = mus ? .34 : 0; music.connect(master); music.connect(verb); fxG = ctx.createGain(); fxG.gain.value = .7; fxG.connect(master); fxG.connect(verb);
  nextT = ctx.currentTime + .5; timer = setInterval(sched, 220);
}
export function suspend() { if (ctx) ctx.suspend(); }
export function resume() { if (ctx) ctx.resume(); }
function tone(out, f, t, d, type, v, o = {}) { const a = ctx.createOscillator(), g = ctx.createGain(); a.type = type; a.frequency.setValueAtTime(f, t); if (o.to) a.frequency.exponentialRampToValueAtTime(o.to, t + d); g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(v, t + (o.a || .01)); g.gain.exponentialRampToValueAtTime(.0008, t + d); let n = a; if (o.lp) { const q = ctx.createBiquadFilter(); q.type = 'lowpass'; q.frequency.value = o.lp; a.connect(q); n = q; } n.connect(g); g.connect(out); a.start(t); a.stop(t + d + .05); }
let nb; function noise(out, t, d, v, f0, f1, type = 'lowpass', a = .01) { if (!nb) { nb = ctx.createBuffer(1, ctx.sampleRate * 2, ctx.sampleRate); const q = nb.getChannelData(0); for (let i = 0; i < q.length; i++) q[i] = Math.random() * 2 - 1; } const s = ctx.createBufferSource(); s.buffer = nb; s.loop = true; const q = ctx.createBiquadFilter(); q.type = type; q.frequency.setValueAtTime(f0, t); q.frequency.exponentialRampToValueAtTime(f1, t + d); const g = ctx.createGain(); g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(v, t + a); g.gain.exponentialRampToValueAtTime(.0008, t + d); s.connect(q); q.connect(g); g.connect(out); s.start(t, Math.random()); s.stop(t + d + .05); }
function sched() {
  if (!ctx || ctx.state !== 'running') return;
  while (nextT < ctx.currentTime + .6) {
    const sc = SC[era], r = ROOT[era], beat = [.62, .5, .56, .6, .42, .38, .44, .3, .5][era], t = nextT, n = (o = 0) => r * Math.pow(2, (sc[(Math.random() * sc.length) | 0] + 12 * o) / 12);
    if (mus && on) {
      if (step % 16 === 0) { for (const k of [0, 2, 4]) tone(music, r * Math.pow(2, sc[k % sc.length] / 12), t, beat * 15, era >= 7 ? 'sawtooth' : 'triangle', .06, { a: beat * 4, lp: era >= 7 ? 520 : 420 }); }
      if (era === 0) { if (step % 8 === 0 || step % 8 === 3) tone(music, 82, t, .42, 'sine', .5, { to: 44 }); if (Math.random() < .2) tone(music, n(2), t, 1.5, 'sine', .1, { a: .12 }); }
      else if (era === 1) { if (step % 8 === 0 || step % 8 === 5) tone(music, 96, t, .3, 'sine', .4, { to: 52 }); if (Math.random() < .34) tone(music, n(2), t, .9, 'triangle', .13); }
      else if (era === 2) { if (Math.random() < .42) tone(music, n(2), t, 1.1, 'triangle', .13); if (step % 4 === 0) tone(music, r, t, .8, 'triangle', .14); }
      else if (era === 3) { if (Math.random() < .45) tone(music, n(1 + (Math.random() < .5 ? 1 : 0)), t, .8, 'sawtooth', .07, { lp: 1500 }); if (step % 32 === 0) { tone(music, r * 4, t, 4, 'sine', .14); tone(music, r * 5.4, t, 3, 'sine', .05); } }
      else if (era === 4) { if (Math.random() < .6) tone(music, n(2), t, .5, 'sawtooth', .06, { lp: 2400 }); if (step % 2 === 0) tone(music, n(1), t, .5, 'triangle', .08); }
      else if (era === 5) { if (step % 2 === 0) noise(music, t, .1, .06, 3000, 900, 'bandpass'); if (step % 4 === 0) tone(music, r / 1, t, .24, 'square', .05, { lp: 300 }); if (Math.random() < .36) tone(music, n(2), t, 1.2, 'triangle', .12); }
      else if (era === 6) { if (step % 4 === 0) tone(music, [r, r * 1.5, r * 1.33, r * 1.12][(step / 4 | 0) % 4], t, .5, 'triangle', .2, { lp: 500 }); if (step % 4 === 2) noise(music, t, .07, .05, 7000, 5000, 'highpass'); if (Math.random() < .36) tone(music, n(2), t, .7, 'sine', .13); }
      else if (era === 7) { if (step % 2 === 0 || Math.random() < .3) tone(music, n(2), t, .26, 'square', .035, { lp: 2600 }); if (step % 8 === 0) tone(music, 60, t, .3, 'sine', .35, { to: 36 }); }
      else { if (Math.random() < .4) { const f = n(3); tone(music, f, t, 2.4, 'sine', .08, { a: .05 }); tone(music, f * 1.004, t + .18, 2.2, 'sine', .05, { a: .05 }); } }
    }
    step++; nextT += beat;
  }
  if (nextT < ctx.currentTime - 1) nextT = ctx.currentTime + .2;
}
const last = {};
export function sfx(n) {
  if (!ctx || !on || ctx.state !== 'running') return; const t = ctx.currentTime; if (last[n] && t - last[n] < .12) return; last[n] = t; const o = fxG;
  switch (n) {
    case 'tap': tone(o, 520, t, .06, 'square', .05, { lp: 1800 }); break;
    case 'open': tone(o, 330, t, .1, 'triangle', .14); tone(o, 494, t + .05, .14, 'triangle', .12); break;
    case 'no': tone(o, 180, t, .16, 'square', .07, { to: 120, lp: 900 }); break;
    case 'chime': [659, 880, 1318].forEach((f, i) => tone(o, f, t + i * .07, .9, 'sine', .13)); break;
    case 'found': tone(o, 392, t, .3, 'triangle', .14); tone(o, 587, t + .1, .5, 'triangle', .13); break;
    case 'choir': [220, 277, 330, 440].forEach((f, i) => { tone(o, f, t, 2.4, 'sawtooth', .035, { a: .5, lp: 900 }); tone(o, f * 1.005, t, 2.4, 'triangle', .05, { a: .6 }); }); break;
    case 'thunder': noise(o, t, .12, .8, 6000, 900, 'highpass', .001); noise(o, t + .03, 2, .9, 900, 60); break;
    case 'quake': noise(o, t, 2.6, 1, 180, 40, 'lowpass', .2); break;
    case 'boom': noise(o, t, 3, 1, 1200, 35, 'lowpass', .005); tone(o, 90, t, 1.8, 'sine', .9, { to: 24 }); break;
    case 'whoosh': noise(o, t, 2, .3, 300, 3800, 'bandpass', 1.2); break;
    case 'launch': noise(o, t, 6, .8, 160, 900, 'lowpass', 1.4); break;
    case 'rain': noise(o, t, 4, .13, 5200, 3600, 'highpass', .6); break;
    case 'wave': noise(o, t, 3, .6, 260, 1500, 'lowpass', 1); break;
    case 'wind': noise(o, t, 2.2, .2, 500, 1300, 'bandpass', .8); break;
    case 'low': tone(o, 74, t, 1.8, 'sawtooth', .16, { lp: 260, a: .3 }); tone(o, 78, t, 1.8, 'sawtooth', .12, { lp: 260, a: .3 }); break;
    case 'drum': [0, .18, .36].forEach(d => tone(o, 110, t + d, .35, 'sine', .5, { to: 48 })); break;
    case 'horn': tone(o, 196, t, .9, 'sawtooth', .1, { lp: 900, a: .06 }); tone(o, 294, t + .22, 1, 'sawtooth', .09, { lp: 1000, a: .06 }); break;
    case 'clash': noise(o, t, .12, .14, 5200, 3000, 'bandpass', .001); break;
    case 'era': [262, 330, 392, 523, 659].forEach((f, i) => tone(o, f, t + i * .13, 1.8, 'triangle', .15)); break;
    case 'dig': noise(o, t, .12, .16, 700, 220, 'lowpass', .005); break;
    case 'pray': [523, 494].forEach((f, i) => tone(o, f, t + i * .2, .8, 'sine', .12)); break;
  }
}
