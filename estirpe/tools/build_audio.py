#!/usr/bin/env python3
"""Compone y sintetiza toda la musica y los efectos de Estirpe. Obra original, sin muestras de terceros.
Uso: build_audio.py [pistas...]   (sin argumentos: todo). Requiere numpy, scipy y ffmpeg.
Un mismo tema familiar (MOTIF) se escucha en todas las eras con otros instrumentos y modos."""
import sys, os, subprocess, zlib
import numpy as np
from scipy.signal import butter, sosfilt, lfilter
from scipy.io import wavfile
from multiprocessing import Pool
SR = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'assets', 'audio')
MODES = dict(minor=[0,2,3,5,7,8,10], dorian=[0,2,3,5,7,9,10], phryg=[0,1,4,5,7,8,10], major=[0,2,4,5,7,9,11], lydian=[0,2,4,6,7,9,11], mixo=[0,2,4,5,7,9,10], harm=[0,2,3,5,7,8,11], penta=[0,3,5,7,10])
def rng(*k): return np.random.default_rng(zlib.crc32(repr(k).encode()))
def hz(m): return 440.0 * 2 ** ((m - 69) / 12)
def lp(x, f, o=2): return sosfilt(butter(o, min(f, SR*.45), 'low', fs=SR, output='sos'), x)
def hp(x, f, o=2): return sosfilt(butter(o, f, 'high', fs=SR, output='sos'), x)
def bp(x, a, b, o=2): return sosfilt(butter(o, [a, b], 'band', fs=SR, output='sos'), x)
def tt(d): return np.arange(int(d * SR)) / SR
def env(n, a, r, s=1.0, d=0.0):
    e = np.ones(n) * s; a = max(1, int(a*SR)); r = max(1, int(r*SR)); d = int(d*SR)
    a = min(a, n); e[:a] = np.linspace(0, 1, a)
    if d: k = min(n, a+d); e[a:k] = np.linspace(1, s, k-a)
    r = min(r, n); e[-r:] *= np.linspace(1, 0, r) ** 1.5
    return e
CACHE = {}
def cached(f):
    def g(m, d, *a):
        k = (f.__name__, m, round(d, 3), a)
        if k not in CACHE: CACHE[k] = f(m, d, *a)
        return CACHE[k]
    return g
@cached
def pluck(m, d, bright=.5, dec=.996):
    f = hz(m); n = int(SR * max(d, 1.6)); p = SR / f - .5; N = int(p); fr = p - N;  # el filtro ya retrasa media muestra
    r = rng('pl', m); b = lp(r.uniform(-1, 1, N + 2), 1200 + 9000 * bright, 1)
    x = np.zeros(n); x[:N+2] = b[:n]
    # cuerda: retardo con filtro de media (Karplus-Strong) resuelto con lfilter
    g = dec ** (220 / f); a = np.zeros(N + 3); a[0] = 1; a[N] = -g * (1 - fr) * .5; a[N+1] = -g * .5; a[N+2] = -g * fr * .5
    y = lfilter([1.0], a, x); y = y / (np.abs(y).max() + 1e-9); return y * env(n, .001, .25)
@cached
def flute(m, d, breath=.12):
    t = tt(d + .12); f = hz(m); v = 1 + .006 * np.sin(2*np.pi*5.1*t) * np.clip(t*2.5-.3, 0, 1); ph = 2*np.pi*np.cumsum(f*v)/SR
    y = np.sin(ph) + .28*np.sin(2*ph) + .10*np.sin(3*ph) + .03*np.sin(4*ph); nz = bp(rng('fl', m).normal(0, 1, len(t)), f*.8, min(f*3.2, 15000)); y += nz * breath * 2.2
    e = env(len(t), .06, .12, .85, .1); return y * e * .6
@cached
def strings(m, d, cut=2200, att=.35):
    t = tt(d + .5); f = hz(m); y = 0; r = rng('st', m)
    for k in range(5):
        det = 2 ** (r.uniform(-9, 9) / 1200); v = 1 + .003*np.sin(2*np.pi*r.uniform(4.6, 5.6)*t + r.uniform(0, 6)); ph = np.cumsum(f*det*v)/SR + r.uniform(0, 1); y = y + 2*(ph % 1) - 1
    y = lp(y, cut, 2); y = hp(y, 80, 1); return y * env(len(t), min(att, d*.5), .5) * .16
@cached
def cello(m, d): return strings(m, d, 1100, .05) * 1.5
@cached
def brass(m, d):
    t = tt(d + .15); f = hz(m); e = env(len(t), .07, .2, .8, .2); y = 0
    for k in range(1, 12): y = y + np.sin(2*np.pi*f*k*t*(1+.0004*k)) / k * np.clip(e*1.25 - k*.055, 0, 1)
    return y * e * .42
@cached
def piano(m, d):
    n = max(d, .3) + 1.6; t = tt(n); f = hz(m); y = 0
    for k in range(1, 11):
        fk = f*k*np.sqrt(1 + .00035*k*k)
        if fk > 15000: break
        y = y + np.sin(2*np.pi*fk*t + k) * np.exp(-t*(.7 + .28*k)*(f/220)**.35) / k**1.25
    y[:900] += lp(rng('pi', m).normal(0, 1, 900), 2500) * np.linspace(.25, 0, 900); return y * env(len(t), .002, .6) * .55
@cached
def epiano(m, d):
    t = tt(d + 1.0); f = hz(m); y = np.sin(2*np.pi*f*t + 1.6*np.exp(-t*3)*np.sin(2*np.pi*f*t)) + .22*np.sin(2*np.pi*f*7*t)*np.exp(-t*9); return y * np.exp(-t*1.1) * env(len(t), .003, .5) * (1+.12*np.sin(2*np.pi*4.5*t)) * .5
@cached
def harpsi(m, d): y = pluck(m, d, .98, .9965); z = pluck(m+12, d, .98, .996); n = min(len(y), len(z)); return hp(y[:n]*.7 + z[:n]*.35, 220, 1) * .9
@cached
def organ(m, d):
    t = tt(d + .12); f = hz(m); y = 0
    for k, a in [(.5,.5),(1,1),(2,.6),(3,.28),(4,.34),(6,.12),(8,.12)]: y = y + a*np.sin(2*np.pi*f*k*t + k)
    return y * env(len(t), .05, .15) * .22
@cached
def bell(m, d):
    t = tt(3.4); f = hz(m); y = 0
    for r, a, q in [(1,1,1.0),(2.01,.5,1.6),(2.76,.42,2.2),(5.4,.22,3.6),(8.9,.09,6)]: y = y + a*np.sin(2*np.pi*f*r*t)*np.exp(-t*q)
    return y * env(len(t), .002, .6) * .42
@cached
def pad(m, d, cut=1400):
    t = tt(d + 1.4); f = hz(m); r = rng('pa', m); y = 0
    for k in range(6): det = 2 ** (r.uniform(-12, 12)/1200); ph = f*det*t + r.uniform(0, 1); y = y + 2*np.abs(2*(ph % 1)-1)-1 + .3*np.sin(2*np.pi*f*2*det*t)
    y = lp(y, cut, 2) * (1 + .15*np.sin(2*np.pi*.17*t + m)); return y * env(len(t), min(1.2, d*.5), 1.4) * .11
@cached
def synth(m, d, cut=2600):
    t = tt(d + .25); f = hz(m); y = (2*((f*t) % 1)-1) + (2*((f*1.004*t) % 1)-1); y = lp(y, cut, 2) * np.exp(-t*3.2); return y * env(len(t), .004, .2) * .3
@cached
def bass(m, d): t = tt(d + .1); f = hz(m); y = np.sin(2*np.pi*f*t) + .35*np.sin(4*np.pi*f*t) + .12*np.sin(6*np.pi*f*t); return y * env(len(t), .012, .12, .75, .3) * .5
@cached
def choir(m, d):
    t = tt(d + .6); f = hz(m); r = rng('ch', m); y = 0
    for k in range(4): v = 1 + .005*np.sin(2*np.pi*r.uniform(4.5, 6)*t + r.uniform(0, 6)); ph = np.cumsum(f*2**(r.uniform(-8, 8)/1200)*v)/SR; y = y + 2*(ph % 1)-1
    y = bp(y, 500, 900, 1)*1.2 + bp(y, 950, 1250, 1)*.8 + bp(y, 2500, 2900, 1)*.25; return y * env(len(t), .4, .6) * .22
def drum(kind, vel=1.0):
    k = ('dr', kind)
    if k not in CACHE:
        r = rng(*k)
        def mem(f0, f1, q, d, nz, nf): t = tt(d); f = f1 + (f0-f1)*np.exp(-t*q); return np.sin(2*np.pi*np.cumsum(f)/SR)*np.exp(-t*(4.2/d)) + nz*lp(r.normal(0, 1, len(t)), nf)*np.exp(-t*60)
        CACHE[k] = {'deep': lambda: mem(150, 52, 26, .95, .5, 900), 'taiko': lambda: mem(190, 72, 22, .7, .8, 1800), 'frame': lambda: mem(230, 118, 30, .42, .5, 2800), 'hand': lambda: mem(420, 235, 40, .20, .5, 5000), 'kick': lambda: mem(170, 47, 34, .42, .2, 3000),
            'stick': lambda: bp(r.normal(0, 1, int(.06*SR)), 1800, 5200)*np.exp(-tt(.06)*90)*2.2, 'shake': lambda: hp(r.normal(0, 1, int(.09*SR)), 5200)*np.exp(-((tt(.09)-.03)/.022)**2)*.6, 'snare': lambda: (bp(r.normal(0, 1, int(.22*SR)), 900, 8000)*1.3 + .6*np.sin(2*np.pi*185*tt(.22)))*np.exp(-tt(.22)*22),
            'hat': lambda: hp(r.normal(0, 1, int(.05*SR)), 8000)*np.exp(-tt(.05)*95)*.6, 'anvil': lambda: sum(np.sin(2*np.pi*f*tt(.7))*np.exp(-tt(.7)*q) for f, q in [(1870,9),(2740,11),(4210,15),(5630,20)])*.35, 'brush': lambda: bp(r.normal(0, 1, int(.16*SR)), 2500, 9000)*np.sin(np.pi*tt(.16)/.16)**2*.4, 'crash': lambda: hp(r.normal(0, 1, int(1.8*SR)), 3500)*np.exp(-tt(1.8)*2.6)*.5}[kind]()
    return CACHE[k] * vel
def wind(n, seed, lo=200, hi=900, sp=.05):
    r = rng('wi', seed); x = np.fft.rfft(r.normal(0, 1, n)); f = np.fft.rfftfreq(n, 1/SR); x *= np.exp(-((np.log(np.maximum(f, 1)) - np.log(np.sqrt(lo*hi))) / np.log(hi/lo) * 2)**2); y = np.fft.irfft(x, n); y /= np.abs(y).max()
    t = np.arange(n)/n; m = .55 + .28*np.sin(2*np.pi*(max(1, int(n/SR*sp))*t) + 1) + .17*np.sin(2*np.pi*(max(2, int(n/SR*sp*2.7))*t)); return y * m
class Mix:
    """Mezcla circular: lo que suena mas alla del final vuelve al principio, asi el bucle no tiene costura."""
    def __init__(s, secs): s.n = int(secs*SR); s.dry = np.zeros((2, s.n)); s.wet = np.zeros((2, s.n))
    def add(s, y, at, vol=1.0, pan=0.0, send=.3):
        i = int(at*SR) % s.n; g = np.array([np.cos((pan+1)*np.pi/4), np.sin((pan+1)*np.pi/4)]) * vol; y = y[:s.n]; k = min(len(y), s.n - i)
        for c in (0, 1):
            s.dry[c, i:i+k] += y[:k]*g[c]; s.wet[c, i:i+k] += y[:k]*g[c]*send
            if k < len(y): s.dry[c, :len(y)-k] += y[k:]*g[c]; s.wet[c, :len(y)-k] += y[k:]*g[c]*send
    def render(s, size=2.6, damp=4200, wet=.9, gain=.89):
        out = s.dry.copy()
        for c in (0, 1):
            r = rng('ir', c); t = tt(size); ir = r.normal(0, 1, len(t)) * np.exp(-t*6.2/size); ir[:int(.012*SR)] *= .2; ir = lp(ir, damp, 1); ir = hp(ir, 160, 1); ir /= np.sqrt((ir**2).sum()); m = s.n; h = np.zeros(m); L = min(m, len(ir)); h[:L] = ir[:L]
            out[c] += np.fft.irfft(np.fft.rfft(s.wet[c]) * np.fft.rfft(h), m) * wet
        out = np.stack([hp(np.concatenate([o[-SR:], o]), 32, 1)[SR:] for o in out]); rms = np.sqrt((out**2).mean()); out = out / rms * .105; out = np.tanh(out*1.05)/1.05; pk = np.abs(out).max(); return out * min(1.0, gain/pk)
# el tema de la familia: (grado, duracion en pulsos). Dos frases de 4 compases y una seccion contrastante
MOTIF = [(0,1),(4,2),(5,1),(4,1),(2,1),(3,2),(4,2),(3,1),(2,1),(1,3),(0,1)]
ANSWER = [(0,1),(4,2),(5,1),(7,2),(6,1),(5,1),(4,2),(2,1),(1,1),(0,4)]
BRIDGE = [(7,2),(6,1),(5,1),(6,2),(4,2),(5,2),(4,1),(3,1),(4,4)]
def note(root, mode, deg):
    m = MODES[mode]; o, d = divmod(deg, len(m)); return root + 12*o + m[d]
class Song:
    def __init__(s, bpm, bars, root, mode, beats=4): s.b = 60/bpm; s.bt = beats; s.bars = bars; s.root = root; s.mode = mode; s.m = Mix(bars*beats*s.b); s.r = rng('song', bpm, root, mode)
    def at(s, bar, beat=0.0): return (bar*s.bt + beat)*s.b
    def tune(s, seq, bar, inst, vol, oct=0, pan=0., send=.4, scale=1.0, tr=0, hum=.012, *a):
        t = 0
        for d, l in seq: s.m.add(inst(note(s.root + 12*oct, s.mode, d + tr), l*scale*s.b*.96), s.at(bar, t) + s.r.uniform(0, hum), vol*s.r.uniform(.88, 1.05), pan, send); t += l*scale
        return t
    def chord(s, bar, deg, inst, vol, oct=-1, bars=1.0, tones=(0,2,4), pan=.35, send=.5):
        for i, t in enumerate(tones): s.m.add(inst(note(s.root + 12*oct, s.mode, deg + t), bars*s.bt*s.b), s.at(bar), vol, (i/(max(1, len(tones)-1))*2-1)*pan, send)
    def arp(s, bar, deg, inst, vol, pat, step=.5, oct=0, pan=.3, send=.35):
        n = int(s.bt/step)
        for i in range(n):
            p = pat[i % len(pat)]
            if p is None: continue
            s.m.add(inst(note(s.root + 12*oct, s.mode, deg + p), step*s.b*1.6), s.at(bar, i*step) + s.r.uniform(0, .008), vol*(1.0 if i % 2 == 0 else .78)*s.r.uniform(.9, 1.05), pan*np.sin(i*1.7), send)
    def beat(s, bar, pat, vol=1.0, pan=0., send=.25):
        for k, st, v in pat: s.m.add(drum(k), s.at(bar, st) + s.r.uniform(0, .006), vol*v*s.r.uniform(.85, 1.05), pan if k not in ('shake','hat') else .35, send)
def era1():
    s = Song(66, 24, 62, 'minor'); s.m.dry += wind(s.m.n, 1)*.10; p = lambda q: [({0:0,1:2,2:3,3:4,4:4,5:4,6:6,7:7}.get(d, d), l) for d, l in q]
    for b in range(24):
        if b >= 2: s.beat(b, [('deep',0,.55),('hand',1.5,.22),('deep',2.5,.32),('hand',3,.20)] + ([('stick',3.5,.12),('shake',1,.3)] if b % 2 else []))
        if b % 4 == 0: s.m.add(choir(38, 4*4*s.b*.9), s.at(b), .26, -.2, .6); s.m.add(choir(45, 4*4*s.b*.9), s.at(b), .16, .2, .6)
    f = lambda m, d: flute(m, d, .30)
    s.tune(p(MOTIF), 4, f, .34, 0, -.15, .8); s.tune(p(ANSWER), 8, f, .34, 0, -.15, .8); s.tune(p(BRIDGE), 13, f, .28, 0, .2, .9); s.tune(p(ANSWER), 18, f, .34, 0, -.1, .8); return s.m.render(3.6, 3000)
def era2():
    s = Song(84, 28, 57, 'phryg'); ly = lambda m, d: pluck(m, d, .45, .9955); pr = [0,0,1,0,3,1,0,0]
    for b in range(28):
        s.arp(b, pr[b % 8], ly, .30, [0,4,7,4,9,7,4,2]); s.beat(b, [('frame',0,.5),('hand',1,.22),('hand',1.5,.26),('frame',2.5,.40),('hand',3,.24),('shake',.5,.3),('shake',2,.3),('shake',3.5,.3)] if b >= 4 else [('frame',0,.4)])
        if b % 4 == 0: s.m.add(strings(45, 4*4*s.b*.95, 700), s.at(b), .5, 0, .5)
    f = lambda m, d: flute(m, d, .16)
    s.tune(MOTIF, 4, f, .30, 1, -.2, .6); s.tune(ANSWER, 8, f, .30, 1, -.2, .6); s.tune(BRIDGE, 14, ly, .42, 1, .25, .5); s.tune(ANSWER, 20, f, .30, 1, -.2, .6); s.tune(ANSWER, 20, ly, .30, 0, .3, .5); return s.m.render(2.6, 4000)
def era3():
    s = Song(92, 28, 50, 'dorian'); ly = lambda m, d: pluck(m, d, .6, .996); pr = [0,6,3,0,0,2,6,0]
    for b in range(28):
        s.arp(b, pr[b % 8], ly, .26, [0,7,4,7,2,7,4,9], .5, 1); s.beat(b, [('taiko',0,.55),('taiko',1.5,.3),('frame',2,.4),('taiko',3,.36),('stick',.5,.16),('stick',2.5,.16),('anvil',3.5,.05)] if b >= 2 else [])
        s.chord(b, pr[b % 8], cello, .34, 0, 1, (0,4), .2)
    s.tune(MOTIF, 4, brass, .34, 1, -.1, .6); s.tune(ANSWER, 8, brass, .34, 1, -.1, .6); s.tune(BRIDGE, 13, lambda m, d: flute(m, d, .12), .30, 2, .25, .6); s.tune(ANSWER, 19, brass, .32, 1, -.1, .6); s.tune(ANSWER, 19, strings, .6, 2, .2, .6); return s.m.render(2.8, 4200)
def era4():
    s = Song(76, 24, 55, 'lydian'); hr = lambda m, d: pluck(m, d, .35, .9975); pr = [0,1,4,0,5,3,4,0]
    for b in range(24):
        s.arp(b, pr[b % 8], hr, .30, [0,2,4,7,9,7,4,2]); s.chord(b, pr[b % 8], strings, .42, 0, 1, (0,4,9), .5)
        if b >= 8: s.beat(b, [('frame',0,.3),('shake',1,.2),('hand',2.5,.16),('shake',3,.2)])
    s.tune(MOTIF, 4, lambda m, d: flute(m, d, .08), .30, 1, -.2, .7); s.tune(ANSWER, 8, lambda m, d: flute(m, d, .08), .30, 1, -.2, .7); s.tune(BRIDGE, 13, strings, .75, 1, .2, .6); s.tune(ANSWER, 18, flute, .28, 1, -.2, .7); s.tune(ANSWER, 18, choir, .34, 1, .2, .7); return s.m.render(3.2, 4600)
def era5():
    s = Song(104, 40, 50, 'dorian', 3); lu = lambda m, d: pluck(m, d, .7, .9945); pr = [0,0,6,6,2,3,4,0]; q = [(d, l*.75) for d, l in MOTIF]; a = [(d, l*.75) for d, l in ANSWER]
    for b in range(40):
        s.arp(b, pr[b % 8], lu, .30, [0,4,7,9,7,4], .5, 1); s.beat(b, [('frame',0,.42),('hand',1,.2),('hand',2,.2),('shake',1.5,.25)] if b >= 4 else [])
        if b % 2 == 0: s.chord(b, pr[b % 8], organ, .20, 0, 2, (0,4,7), .3, .7)
    vi = lambda m, d: strings(m, d, 3000, .08)
    s.tune(MOTIF, 4, vi, .85, 2, -.2, .5, .75); s.tune(ANSWER, 8, vi, .85, 2, -.2, .5, .75); s.tune(BRIDGE, 14, flute, .28, 2, .3, .6, .75); s.tune(MOTIF, 20, vi, .8, 2, -.2, .5, .75); s.tune(ANSWER, 24, flute, .28, 2, .3, .6, .75); s.tune(ANSWER, 32, vi, .85, 2, -.2, .5, .75); s.tune(ANSWER, 32, flute, .2, 2, .3, .6, .75, 2); return s.m.render(3.4, 3800)
def era6():
    s = Song(88, 28, 57, 'harm'); pr = [0,3,4,0,5,3,4,0]
    for b in range(28):
        s.arp(b, pr[b % 8], harpsi, .24, [0,2,4,7,4,2,4,7,9,7,4,2,4,7,4,2], .25, 0, .35, .25); s.chord(b, pr[b % 8], cello, .34, -1, 1, (0,), 0)
        if b >= 8: s.chord(b, pr[b % 8], strings, .34, 0, 1, (0,2,4), .5)
    vi = lambda m, d: strings(m, d, 3600, .07)
    s.tune(MOTIF, 4, vi, .9, 1, -.25, .5); s.tune(ANSWER, 8, vi, .9, 1, -.25, .5); s.tune(MOTIF, 9, vi, .5, 1, .35, .5, 1, 2); s.tune(BRIDGE, 14, flute, .28, 1, .25, .5); s.tune(ANSWER, 20, vi, .9, 1, -.25, .5); s.tune(ANSWER, 20, brass, .18, 0, .2, .5); return s.m.render(2.4, 5200)
def era7():
    s = Song(100, 32, 53, 'minor'); pr = [0,0,5,5,3,3,4,4]
    for b in range(32):
        s.arp(b, pr[b % 8], piano, .30, [0,4,7,4,9,4,7,4], .5, 0, .25, .3); s.arp(b, pr[b % 8], cello, .30, [0,None,0,0,None,0,0,None], .5, -1, 0, .2)
        if b >= 4: s.beat(b, [('kick',0,.4),('anvil',1,.10),('kick',2,.34),('anvil',3,.12),('stick',.5,.10),('stick',1.5,.10),('stick',2.5,.10),('stick',3.5,.10)])
        if b >= 12: s.chord(b, pr[b % 8], strings, .36, 0, 1, (0,2,4), .5)
    s.tune(MOTIF, 4, piano, .52, 1, -.1, .4); s.tune(ANSWER, 8, piano, .52, 1, -.1, .4); s.tune(MOTIF, 14, brass, .28, 0, .2, .5); s.tune(BRIDGE, 18, strings, .8, 1, -.2, .5); s.tune(ANSWER, 24, brass, .28, 0, .2, .5); s.tune(ANSWER, 24, piano, .46, 1, -.1, .4); return s.m.render(2.2, 4800)
def era8():
    s = Song(82, 28, 51, 'major'); pr = [0,5,3,4,2,5,1,4]
    for b in range(28):
        s.chord(b, pr[b % 8], epiano, .28, 0, .55, (0,2,4,6), .45, .35); s.m.add(epiano(note(51, 'major', pr[b % 8] + 4), 1), s.at(b, 2.5), .20, .2, .35); d = note(39, 'major', pr[b % 8]); s.m.add(bass(d, 1.4*s.b), s.at(b), .5, 0, .1); s.m.add(bass(d + 7, .8*s.b), s.at(b, 2), .4, 0, .1); s.m.add(bass(d + 12, .5*s.b), s.at(b, 3.5), .32, 0, .1)
        if b >= 4: s.beat(b, [('kick',0,.42),('brush',1,.55),('kick',2.5,.32),('brush',3,.55),('hat',0,.3),('hat',.66,.2),('hat',1,.3),('hat',1.66,.2),('hat',2,.3),('hat',2.66,.2),('hat',3,.3),('hat',3.66,.2)], .9, 0, .12)
        if b >= 12: s.chord(b, pr[b % 8], strings, .26, 1, 1, (0,4), .5)
    s.tune(MOTIF, 4, piano, .46, 1, -.1, .35); s.tune(ANSWER, 8, piano, .46, 1, -.1, .35); s.tune(BRIDGE, 14, brass, .22, 1, .15, .45); s.tune(ANSWER, 20, strings, .7, 1, -.1, .5); s.tune(ANSWER, 20, piano, .34, 2, .2, .4); return s.m.render(1.8, 5200)
def era9():
    s = Song(112, 36, 52, 'minor'); pr = [0,0,5,5,2,2,6,6]
    for b in range(36):
        s.arp(b, pr[b % 8], lambda m, d: synth(m, d, 1500 + 1300*np.sin(b/36*np.pi)**2//200*200), .24, [0,4,7,9,11,9,7,4,2,4,7,11,9,7,4,2], .25, 1, .55, .4); s.m.add(bass(note(40, 'minor', pr[b % 8]), 3.4*s.b), s.at(b), .42, 0, .05)
        if b % 2 == 0: s.chord(b, pr[b % 8], pad, .75, 0, 2, (0,2,4,8), .6, .6)
        if b >= 6: s.beat(b, [('kick',0,.42),('kick',2,.38),('hat',.5,.35),('hat',1.5,.35),('hat',2.5,.35),('hat',3.5,.35)] + ([('snare',1,.16),('snare',3,.16)] if b >= 14 else []), .9, 0, .12)
    s.tune(MOTIF, 8, epiano, .42, 1, -.2, .6); s.tune(ANSWER, 12, epiano, .42, 1, -.2, .6); s.tune(BRIDGE, 18, bell, .20, 1, .25, .7); s.tune(ANSWER, 26, epiano, .42, 1, -.2, .6); s.tune(ANSWER, 26, strings, .5, 1, .2, .6); return s.m.render(2.8, 6000)
def era10():
    s = Song(58, 20, 50, 'lydian'); pr = [0,1,5,4,3,1,0,0]; s.m.dry += wind(s.m.n, 4, 60, 300)*.05
    for b in range(20):
        s.chord(b, pr[b % 8], lambda m, d: pad(m, d, 1900), .95, 0, 1, (0,4,8,11), .7, .8); s.m.add(bass(note(38, 'lydian', pr[b % 8]) - 0, 3.8*s.b), s.at(b), .30, 0, .1); s.arp(b, pr[b % 8], bell, .075, [14,None,11,9,None,16,None,11], .5, 0, .8, .9)
        if b >= 6: s.arp(b, pr[b % 8], lambda m, d: synth(m, d, 1200), .11, [0,4,7,11], .25, 1, .7, .6)
    s.tune(MOTIF, 3, choir, .55, 1, -.2, .9); s.tune(ANSWER, 7, choir, .55, 1, -.2, .9); s.tune(BRIDGE, 11, strings, .8, 1, .2, .8); s.tune(ANSWER, 15, choir, .5, 1, -.2, .9); s.tune(ANSWER, 15, brass, .20, 1, .2, .9); return s.m.render(5.2, 6500)
def menu():
    s = Song(72, 28, 50, 'dorian'); hr = lambda m, d: pluck(m, d, .4, .997); pr = [0,6,3,0,5,6,0,0]
    for b in range(28):
        s.arp(b, pr[b % 8], hr, .28, [0,4,7,9,11,9,7,4], .5, 1); s.chord(b, pr[b % 8], strings, .40, 0, 1, (0,4,7), .5)
        if b >= 12: s.beat(b, [('deep',0,.42),('taiko',2.5,.22),('deep',3,.22)])
        if b >= 20: s.chord(b, pr[b % 8], choir, .28, 1, 1, (0,4), .5)
    s.tune(MOTIF, 4, lambda m, d: flute(m, d, .14), .32, 2, -.15, .8); s.tune(ANSWER, 8, lambda m, d: flute(m, d, .14), .32, 2, -.15, .8); s.tune(BRIDGE, 13, cello, .8, 1, .2, .6); s.tune(MOTIF, 18, brass, .34, 1, -.1, .6); s.tune(ANSWER, 22, brass, .36, 1, -.1, .6); s.tune(ANSWER, 22, strings, .7, 2, .2, .6); return s.m.render(3.6, 4600)
def battle():
    s = Song(132, 32, 50, 'harm'); pr = [0,0,5,5,3,3,4,4]
    for b in range(32):
        s.beat(b, [('taiko',0,.62),('taiko',.75,.3),('taiko',1.5,.42),('deep',2,.6),('taiko',2.75,.3),('taiko',3,.42),('taiko',3.5,.42),('stick',1,.2),('stick',2.5,.2)]); s.arp(b, pr[b % 8], cello, .36, [0,0,7,0,0,4,0,2], .5, 0, .15, .2)
        if b % 2 == 0: s.chord(b, pr[b % 8], brass, .22, 0, 1.6, (0,4,7), .4, .5)
        if b % 8 == 0: s.m.add(drum('crash'), s.at(b), .28, .2, .4)
    s.tune(MOTIF, 4, brass, .36, 1, -.1, .5); s.tune(ANSWER, 8, brass, .36, 1, -.1, .5); s.tune(BRIDGE, 16, strings, .9, 2, .2, .5); s.tune(BRIDGE, 16, brass, .22, 1, -.2, .5); s.tune(ANSWER, 24, brass, .38, 1, -.1, .5); s.tune(ANSWER, 24, choir, .5, 1, .2, .6); return s.m.render(2.4, 4600)
def ending():
    s = Song(62, 24, 50, 'major'); pr = [0,4,5,3,0,1,4,0]
    for b in range(24):
        s.arp(b, pr[b % 8], piano, .30, [0,4,7,9,11,9,7,4], .5, 0, .2, .5)
        if b >= 8: s.chord(b, pr[b % 8], strings, .46, 0, 1, (0,4,9), .5, .6)
    s.tune(MOTIF, 3, piano, .55, 1, -.05, .5); s.tune(ANSWER, 7, piano, .55, 1, -.05, .5); s.tune(BRIDGE, 12, strings, .9, 1, -.15, .6); s.tune(ANSWER, 17, strings, .9, 1, -.15, .6); s.tune(ANSWER, 17, flute, .22, 2, .2, .7); s.tune(ANSWER, 17, choir, .3, 1, .2, .8); return s.m.render(3.8, 4800)
MUSIC = dict(era1=era1, era2=era2, era3=era3, era4=era4, era5=era5, era6=era6, era7=era7, era8=era8, era9=era9, era10=era10, menu=menu, battle=battle, ending=ending)
# ------------------------------------------------------------------ efectos
def seq(l, secs, size=1.6, wet=.6, damp=5000):
    m = np.zeros(int(secs*SR))
    for y, at, v in l: i = int(at*SR); k = min(len(y), len(m)-i); m[i:i+k] += y[:k]*v
    r = rng('irs'); t = tt(size); ir = lp(r.normal(0, 1, len(t))*np.exp(-t*7/size), damp, 1); ir /= np.sqrt((ir**2).sum()); n = len(m)+len(ir); w = np.fft.irfft(np.fft.rfft(m, n)*np.fft.rfft(ir, n), n)[:len(m)]; return m + w*wet
def sfx():
    r = rng('fx'); nz = lambda d: r.normal(0, 1, int(d*SR)); ch = lambda ms, inst, d, v, at=0., gap=0.: [(inst(m, d), at+i*gap, v) for i, m in enumerate(ms)]
    page = bp(nz(.38), 1400, 7500)*np.sin(np.pi*tt(.38)/.38)**1.6*(1+.6*np.sin(2*np.pi*23*tt(.38))) ; hit = lambda f, q, d: np.sin(2*np.pi*f*tt(d))*np.exp(-tt(d)*q)
    wood = lambda f: hit(f, 60, .12) + .5*hit(f*2.3, 90, .12) + lp(nz(.12), 2500)*np.exp(-tt(.12)*120)*.5
    coin = lambda f: sum(hit(f*k, q, .5)*a for k, q, a in [(1,14,1),(1.52,18,.7),(2.63,24,.5),(3.9,34,.3)])
    clash = lambda: (sum(hit(f*r.uniform(.9, 1.1), 16, .35) for f in (1900, 2750, 3900, 5200))*.35 + hp(nz(.35), 3000)*np.exp(-tt(.35)*28)*.6); shout = lambda: bp(nz(1.6), 350, 1500)*np.sin(np.pi*tt(1.6)/1.6)**.7*(.7+.3*np.sin(2*np.pi*7*tt(1.6)))
    t3 = tt(3.4); rocket = lp(nz(3.4), 420, 2)*np.clip(t3*1.2, 0, 1)*np.exp(-np.clip(t3-1.6, 0, 9)*1.1)*2.6 + bp(nz(3.4), 600, 3500)*np.clip(t3*.9, 0, 1)*np.exp(-np.clip(t3-1.3, 0, 9)*1.6)*.7
    F = {'tick': (seq([(wood(1500), 0, .5)], .16, .3, .1), .28), 'click': (seq([(wood(820), 0, .8), (wood(1250), .018, .35)], .22, .35, .15), .42), 'page': (seq([(page, 0, 1), (page[::-1]*.5, .1, .5)], .7, .6, .2), .5), 'no': (seq([(cello(43, .16), 0, 1.2), (cello(42, .3), .13, 1.2), (wood(190), 0, .7)], .9, .8, .3), .5),
        'good': (seq(ch([74, 78, 81, 86], lambda m, d: pluck(m, d, .6, .996), .5, .55, 0, .065) + [(bell(86, 1), .2, .25)], 1.9, 1.4, .5), .55), 'coins': (seq([(coin(2300*r.uniform(.85, 1.2)), i*.055 + r.uniform(0, .03), r.uniform(.4, .9)) for i in range(8)], 1.1, .7, .25), .5), 'build': (seq([(wood(330), 0, 1), (wood(420), .16, .8), (wood(300), .32, 1), (CACHE.get(1) if False else drum('anvil'), .33, .5), (lp(nz(.3), 900)*np.exp(-tt(.3)*14), .32, .8)], 1.1, .8, .35), .6),
        'stamp': (seq([(drum('deep'), 0, .9), (wood(240), .0, 1), (page[:int(.1*SR)], .02, .3)], .8, .7, .3), .6), 'march': (seq([(drum('snare'), t, v) for t, v in [(0,.5),(.14,.25),(.28,.5),(.42,.5),(.56,.7)]] + [(drum('taiko'), 0, .8), (drum('taiko'), .56, 1)], 1.6, 1.1, .4), .6), 'event': (seq(ch([62, 69, 74], bell, 1, .34, 0, .11) + [(pluck(50, 1, .4, .997), 0, .8)], 3.0, 2.2, .7), .55),
        'fanfare': (seq(ch([62, 62, 62], brass, .13, .7, 0, .16) + [(brass(69, .95), .48, .8), (brass(66, .95), .48, .6), (brass(62, .95), .48, .6), (brass(74, 1.3), 1.05, .8), (drum('taiko'), 0, .7), (drum('taiko'), .48, .9), (drum('deep'), 1.05, 1), (drum('crash'), 1.05, .35)], 3.6, 2.4, .7), .7), 'bell': (seq([(bell(50, 1), 0, 1), (bell(38, 1), 0, .8), (bell(50, 1), 1.5, .6)], 5.0, 3.4, .8), .6), 'horn': (seq([(brass(50, 1.3), 0, 1), (brass(57, 1.3), .02, .6), (brass(50, .2), 1.4, .7), (brass(57, 1.4), 1.62, 1), (brass(62, 1.4), 1.62, .5)], 4.4, 2.8, .8), .7),
        'battle': (seq([(clash(), r.uniform(0, 1.5), r.uniform(.3, .9)) for _ in range(16)] + [(drum('taiko'), i*.21, .7) for i in range(8)] + [(shout(), 0, 1.3), (shout(), .5, .9), (lp(nz(1.8), 500)*np.exp(-tt(1.8)*1.4), 0, .7)], 2.7, 1.3, .4), .75), 'victory': (seq([(brass(m, l), t, .7) for m, t, l in [(62,0,.2),(66,.2,.2),(69,.4,.2),(74,.6,.9),(69,.6,.9),(73,1.55,.25),(74,1.8,.25),(78,2.05,1.6),(74,2.05,1.6),(69,2.05,1.6),(50,2.05,1.6)]] + [(drum('deep'), t, .9) for t in (.6, 2.05)] + [(drum('crash'), 2.05, .5)] + ch([74, 78, 81], choir, 1.6, .5, 2.05), 5.0, 2.8, .7), .75),
        'defeat': (seq([(cello(m, l), t, 1.2) for m, t, l in [(57,0,.6),(53,.6,.6),(52,1.2,.6),(50,1.8,1.9),(38,1.8,1.9)]] + [(drum('deep'), 1.8, .9), (bell(38, 1), 1.8, .5)], 5.0, 3.0, .8), .65), 'rocket': (seq([(rocket, 0, 1)], 4.2, 1.6, .4), .8)}
    tb = tt(5.2); cr = np.zeros(len(tb)); rt = rng('trueno')
    for _ in range(26): i0 = int(rt.uniform(0, 1.5)**1.4*SR); q = tt(rt.uniform(.05, .35)); w = hp(rt.normal(0, 1, len(q)), 300)*np.exp(-q*rt.uniform(12, 40)); cr[i0:i0+len(q)] += w[:len(cr)-i0]*rt.uniform(.1, .7)*np.exp(-i0/SR*1.6)
    roll = lp(rt.normal(0, 1, len(tb)), 110, 3)*np.clip(tb*3, 0, 1)*np.exp(-tb*.75)*(1 + .7*lp(rt.normal(0, 1, len(tb)), 3, 1)*60); F['thunder'] = (seq([(cr, 0, .5), (roll/np.abs(roll).max(), .05, 1.6)], 6.5, 3.0, .7, 1800), .85)
    hoe = lambda f: hit(f, 26, .25)*.8 + lp(nz(.25), 1500)*np.exp(-tt(.25)*45)*.8; F['fall'] = (seq([(hoe(90), 0, 1), (hoe(70), .12, .8), (hoe(110), .31, .6), (lp(nz(2.2), 700)*np.exp(-tt(2.2)*2.2), .05, .9)] + [(wood(r.uniform(160, 420)), r.uniform(.1, 1.3), r.uniform(.1, .5)) for _ in range(14)], 2.8, 1.4, .4), .7)
    F['chant'] = (seq(ch([50, 57, 62], choir, 2.4, .5, 0, .35) + [(bell(62, 1), 0, .4), (bell(74, 1), 1.1, .2)], 5.0, 3.6, .9), .6)
    F['cheer'] = (seq([(shout()*1.0, r.uniform(0, .5), r.uniform(.3, .8)) for _ in range(5)] + [(bp(nz(2.4), 900, 5000)*np.sin(np.pi*tt(2.4)/2.4)*(.6+.4*r.random()), .1, .5)], 3.0, 1.4, .4), .5)
    for i, m in enumerate([62, 65, 67, 69, 74]): F['glyph%d' % i] = (seq([(flute(m, .4, .25), 0, .8), (drum('hand'), 0, .5), (pluck(m-12, .6, .3, .995), 0, .5)], 1.5, 1.6, .7), .5)
    os.makedirs(OUT + '/sfx', exist_ok=True)
    for k, (y, g) in F.items():
        y = y / (np.abs(y).max() + 1e-9) * g; f = min(len(y), int(.03*SR)); y[-f:] *= np.linspace(1, 0, f); wavfile.write(f'{OUT}/sfx/{k}.wav', SR, (y*32767).astype(np.int16))
    return 'efectos %d' % len(F)
def ambient():
    n = int(38*SR); r = rng('amb'); m = Mix(38); m.dry[0] += wind(n, 11, 250, 1400, .08)*.5; m.dry[1] += wind(n, 12, 250, 1400, .08)*.5
    for i in range(46):
        f0 = r.uniform(2300, 4800); d = r.uniform(.05, .16); k = r.integers(1, 5); t0 = r.uniform(0, 38); pan = r.uniform(-.9, .9); v = r.uniform(.04, .16)
        for j in range(k): t = tt(d); f = f0*(1 + r.uniform(-.25, .3)*t/d + .06*np.sin(2*np.pi*28*t)); m.add(np.sin(2*np.pi*np.cumsum(f)/SR)*np.sin(np.pi*t/d)**2, t0 + j*d*1.5, v, pan, .5)
    save('music/amb_tierra', m.render(1.8, 6000)*.55); m = Mix(30); n = int(30*SR)
    for c in (0, 1): m.dry[c] += wind(n, 21+c, 150, 1100, .10)*.9 + wind(n, 31+c, 900, 5000, .13)*.35
    save('music/amb_mar', m.render(1.4, 5000)*.6); return 'ambiente'
def layers():
    # capas que se mezclan en la ciudad segun el tiempo, la hora y la era
    S = 24; n = int(S*SR); r = rng('capas')
    def loop(m, name, g, size=1.0, damp=7000): save('music/' + name, m.render(size, damp)*g)
    m = Mix(S)
    for c in (0, 1): w = r.normal(0, 1, n); m.dry[c] += (hp(lp(w, 9000), 900)*.16 + bp(w, 250, 900)*.12)*(1 + .15*np.sin(2*np.pi*3*tt(S)/S + c))
    for _ in range(1500): f = r.uniform(900, 4200); q = tt(.03); m.add(np.sin(2*np.pi*f*q*(1 + q*6))*np.exp(-q*160), r.uniform(0, S-.1), r.uniform(.02, .14), r.uniform(-1, 1), .1)
    loop(m, 'cap_lluvia', .6); m = Mix(S)
    for k in range(7):
        f = r.uniform(3900, 5200); per = r.choice([.8, 1.0, 1.2, 1.5]); pan = r.uniform(-1, 1); v = r.uniform(.03, .10); ph = r.uniform(0, per)
        for i in range(int(S/per)):
            if r.random() < .12: continue
            for j in range(3): q = tt(.045); m.add(np.sin(2*np.pi*f*q)*np.sin(np.pi*q/.045)**2, min(ph + i*per + j*.06, S-.2), v, pan, .15)
    for _ in range(7): f = r.uniform(330, 460); q = tt(.5); m.add(np.sin(2*np.pi*f*q)*np.sin(np.pi*q/.5)**1.5, r.uniform(0, S-2), .06, r.uniform(-.8, .8), .9); 
    m.dry += np.stack([wind(n, 61, 150, 700, .06), wind(n, 62, 150, 700, .06)])*.25; loop(m, 'cap_noche', .7); m = Mix(S)
    for c in (0, 1): m.dry[c] += bp(r.normal(0, 1, n), 180, 700)*.10*(1 + .3*np.sin(2*np.pi*2*tt(S)/S + c*2))
    for _ in range(90): d = r.uniform(.12, .4); q = tt(d); f = r.uniform(140, 330)*(1 + .12*np.sin(np.pi*q/d)); y = sum(np.sin(2*np.pi*np.cumsum(f)*h/SR)/h for h in range(1, 8)); y = bp(y, r.uniform(350, 600), r.uniform(900, 1900)); m.add(y*np.sin(np.pi*q/d), r.uniform(0, S-1), r.uniform(.02, .09), r.uniform(-1, 1), .8)
    for _ in range(26): t0 = r.uniform(0, S-2); f = r.uniform(900, 2300); pan = r.uniform(-1, 1); [m.add(np.sin(2*np.pi*f*tt(.12))*np.exp(-tt(.12)*42), t0 + j*.38, .06, pan, .6) for j in range(int(r.integers(2, 6)))]
    loop(m, 'cap_gente', .8, 1.6, 4000); m = Mix(S)
    for c in (0, 1): m.dry[c] += lp(r.normal(0, 1, n), 160)*.55 + bp(r.normal(0, 1, n), 300, 1400)*.05
    for _ in range(16): d = r.uniform(3, 6); q = tt(d); e = np.sin(np.pi*q/d)**2; f = r.uniform(60, 105)*(1.08 - .16*q/d); y = (sum(np.sin(2*np.pi*np.cumsum(f)*h/SR)/h for h in range(1, 6))*.2 + bp(r.normal(0, 1, len(q)), 400, 2200)*.25)*e; m.add(y, r.uniform(0, S-d), r.uniform(.2, .5), r.uniform(-1, 1), .3)
    for _ in range(5): y = sum(np.sin(2*np.pi*f*tt(.35)) for f in (392, 494))*env(int(.35*SR), .02, .08); m.add(y[:int(.35*SR)], r.uniform(0, S-1), .03, r.uniform(-1, 1), 1.0)
    loop(m, 'cap_motor', .7, 1.4, 3000); return 'capas'
def save(name, y):
    p = f'{OUT}/{name}'; w = p + '.tmp.wav'; wavfile.write(w, SR, (np.clip(y.T, -1, 1)*32767).astype(np.int16)); subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-i', w, '-c:a', 'libvorbis', '-q:a', '4', p + '.ogg'], check=True); os.remove(w)
def job(k):
    if k == 'sfx': return sfx()
    if k == 'amb': return ambient()
    if k == 'cap': return layers()
    y = MUSIC[k](); os.makedirs(OUT + '/music', exist_ok=True); save('music/' + k, y); return '%s %.0f s pico %.2f rms %.3f' % (k, y.shape[1]/SR, np.abs(y).max(), np.sqrt((y**2).mean()))
if __name__ == '__main__':
    w = sys.argv[1:] or ['sfx', 'amb', 'cap'] + list(MUSIC)
    with Pool(3) as p:
        for x in p.imap_unordered(job, w): print(x, flush=True)
