"""Materiales PBR del juego (1024x1024, sin costuras).
Uso: python materials.py <carpeta_escaneos> <salida> [nombre...]
Cada material sale en tres WebP: _a (albedo sRGB), _n (normal), _o (R oclusion, G rugosidad, B metal, A emision).
Los escaneos de base son CC0 (Poly Haven, ambientCG); los patrones estan generados aqui."""
import sys, os, json, zlib
import numpy as np
from PIL import Image
from scipy import ndimage as ndi
from scipy.spatial import cKDTree

N = 1024
SRC = sys.argv[1] if len(sys.argv) > 1 else '.'
YY, XX = np.mgrid[0:N, 0:N].astype(np.float32)
_sc = {}

def rng(s): return np.random.default_rng(zlib.crc32(str(s).encode()))
def hx(h): return np.array([int(h[i:i+2], 16) / 255 for i in (0, 2, 4)], np.float32)
def sm(a, b, x): t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)
def mix(a, b, t):
    if np.ndim(t) == 2 and (np.ndim(a) == 3 or np.ndim(b) == 3 or np.ndim(a) == 1): t = t[..., None]
    return a * (1 - t) + b * t
def blur(a, s): return ndi.gaussian_filter(a, s, mode='wrap') if a.ndim == 2 else np.stack([ndi.gaussian_filter(a[..., i], s, mode='wrap') for i in range(a.shape[2])], -1)
def norm(a): a = a - a.min(); return a / max(a.max(), 1e-6)
def rnk(a): return (a - a.mean()) / (a.std() + 1e-6)

def noise(seed, beta=1.6, lo=1, hi=512, ax=1.0, ay=1.0):
    """ruido espectral periodico, media 0 y desviacion 1; ax/ay estiran la direccion"""
    r = rng(seed); f = np.fft.rfft2(r.standard_normal((N, N)))
    ky = np.fft.fftfreq(N)[:, None] * N * ay; kx = np.fft.rfftfreq(N)[None] * N * ax
    k = np.sqrt(kx * kx + ky * ky); k[0, 0] = 1
    f *= k ** (-beta) * (k >= lo) * np.exp(-(k / hi) ** 4); f[0, 0] = 0
    return rnk(np.fft.irfft2(f, (N, N))).astype(np.float32)

def scan(path):
    """(color, altura aproximada) de un escaneo CC0, reescalado a N"""
    if path not in _sc:
        im = Image.open(os.path.join(SRC, path)).convert('RGB')
        if im.size != (N, N): im = im.resize((N, N), Image.LANCZOS)
        c = np.asarray(im, np.float32) / 255; g = c.mean(-1)
        _sc[path] = (c, rnk(g - blur(g, 60)))
    return _sc[path]
def tint(c, h, k=1.0):
    """lleva un escaneo a un color medio conservando su detalle"""
    m = c.reshape(-1, 3).mean(0); d = c / np.maximum(m, .02); return np.clip(hx(h) * (1 + (d - 1) * k), 0, 1)
def patch(im, ids, seed):
    """cada pieza (id) toma otro trozo del escaneo: ninguna piedra se repite"""
    r = rng(seed); n = int(ids.max()) + 1; ox = r.integers(0, N, n); oy = r.integers(0, N, n)
    return im[(YY.astype(int) + oy[ids]) % N, (XX.astype(int) + ox[ids]) % N]
def per(ids, seed, a=0., b=1.): return rng(seed).uniform(a, b, int(ids.max()) + 1).astype(np.float32)[ids]

def bricks(rows, cols, off=.5, jit=0., warp=0., seed=0):
    """ids, distancia en px a la junta, u y v locales"""
    r = rng(('b', seed)); y = YY + (noise((seed, 'wy'), 2, 2, 40) * warp if warp else 0); x = XX + (noise((seed, 'wx'), 2, 2, 40) * warp if warp else 0)
    y = y % N; x = x % N
    H = N / rows; row = np.clip((y / H).astype(int), 0, rows - 1); v = y - row * H
    W = N / cols; o = (np.arange(rows) * off % 1) * W; xs = (x + o[row]) % N; c = np.clip((xs / W).astype(int), 0, cols - 1); u = xs - c * W
    if jit:
        j = r.uniform(-jit, jit, (rows, cols + 1)) * W; j[:, cols] = j[:, 0]
        l = c * W + j[row, c]; c = np.where(xs < l, c - 1, c); rr = c * W + W + j[row, np.clip(c + 1, 0, cols)]; c = np.where((xs >= rr) & (c >= 0), c + 1, c)
        cc = c % cols; l = c * W + j[row, np.clip(c, 0, cols)]; l = np.where(c < 0, -W + j[row, cols - 1], l); rr = (c + 1) * W + j[row, np.clip(c + 1, 0, cols)]
        rr = np.where(c >= cols, N + W + j[row, 1], rr); l = np.where(c >= cols, N + j[row, 0], l); u = xs - l; wd = rr - l; c = cc
    else: wd = np.full_like(u, W)
    d = np.minimum(np.minimum(u, wd - u), np.minimum(v, H - v))
    return row * cols + c, d.astype(np.float32), (u / wd).astype(np.float32), (v / H).astype(np.float32)

def voro(n, seed, relax=2, grid=0, jitter=.35, warp=0.):
    """celdas periodicas: id, distancia al borde, distancia al centro"""
    r = rng(('v', seed))
    if grid:
        g = (np.stack(np.meshgrid(np.arange(grid), np.arange(grid)), -1).reshape(-1, 2) + .5).astype(float); g[:, 0] += (g[:, 1].astype(int) % 2) * .5
        p = (g + r.uniform(-jitter, jitter, g.shape)) / grid * N
    else: p = r.uniform(0, N, (n, 2))
    q = np.stack([XX.ravel(), YY.ravel()], -1)
    if warp: q = q + np.stack([noise((seed, 1), 2, 3, 60).ravel(), noise((seed, 2), 2, 3, 60).ravel()], -1) * warp
    q = q % N
    for _ in range(relax if not grid else 0):
        s = q[::37]; t = cKDTree(p % N, boxsize=N); _, i = t.query(s); 
        dx = (s - p[i] + N / 2) % N - N / 2; cnt = np.bincount(i, minlength=len(p)); p = (p + np.stack([np.bincount(i, dx[:, k], len(p)) for k in (0, 1)], -1) / np.maximum(cnt, 1)[:, None]) % N
    p = p % N; d, i = cKDTree(p, boxsize=N).query(q, k=2, workers=-1)
    v = (p[i[:, 1]] - p[i[:, 0]] + N / 2) % N - N / 2; L = np.linalg.norm(v, axis=1); a = (q - p[i[:, 0]] + N / 2) % N - N / 2
    e = L / 2 - (a * v).sum(1) / np.maximum(L, 1e-3)
    return i[:, 0].reshape(N, N), e.reshape(N, N).astype(np.float32), d[:, 0].reshape(N, N).astype(np.float32)

def dirt(c, h, k=.35, col='4a3b2a', seed='d'):
    """suciedad en los huecos y manchas grandes"""
    cav = np.clip(-(h - blur(h, 6)) * 6, 0, 1); st = sm(.4, 1.8, noise(seed, 1.8, 1, 40)); return mix(c, c * hx(col) * 1.6, np.clip(cav * k * 1.6 + st * k * .5, 0, .85))

M = {}
def mat(tile, depth=6., rough=.85, metal=0.):
    def w(f): M[f.__name__] = (f, tile, depth, rough, metal); return f
    return w
R_ = lambda x: np.clip(x, .04, 1)

# ------------------------------------------------------------------ basicos
@mat(1.0, 1.5)
def plain(): h = noise('pl', 1.2, 4); return np.clip(.78 + h * .025, 0, 1)[..., None] * np.ones(3), h * .5, .8 + h * .04, 0, 0
@mat(1.2, 9)
def daub():
    c, g = scan('fitout/wall.plaster-clay_col.webp'); h = noise('da', 1.9, 2, 200) * .5; r = rng('straw'); im = np.zeros((N, N), np.float32)
    ids, e, _ = voro(70, 'crk', 1, warp=14); cr = 1 - sm(0, 3.2, e); cr *= sm(-.2, .9, noise('crm', 2, 1, 8))
    s = noise('st1', .6, 20, 300, 1, .12) + noise('st2', .6, 20, 300, .12, 1); s = sm(2.6, 3.6, s)
    a = tint(c, 'b08a5e', .8) * (1 + h[..., None] * .10); a = mix(a, hx('d8b878'), s * .6); a = mix(a, a * .45, cr)
    return dirt(a, h, .25, seed='dd'), h * .6 + s * .35 - cr * 1.2, .93, 0, 0
@mat(1.5, 5)
def stucco():
    c, g = scan('fitout/wall.plaster-white_col.webp'); h = noise('su', 1.7, 2, 260) * .45 + g * .12; ids, e, _ = voro(26, 'suc', 1, warp=20); cr = (1 - sm(0, 2.0, e)) * sm(.5, 1.4, noise('sum', 2, 1, 8))
    a = tint(c, 'e2d9c6', .7) * (1 + h[..., None] * .035); st = sm(.3, 2.0, noise('sus', 2.0, 1, 30, .3, 1)); a = mix(a, a * hx('c9b594') * 1.12, st * .5); a = mix(a, a * .55, cr)
    return a, h - cr * .8, .88 + h * .03, 0, 0
@mat(.8, 12)
def adobe():
    i, d, u, v = bricks(12, 6, .5, .06, 5, 'ad'); n = noise('adn', 1.6, 3, 220); top = sm(2, 13, d + n * 2); c, g = scan('sandstone_cracks/diff.jpg'); a = tint(patch(c, i, 1), 'b98a5b', .55) * per(i, 2, .84, 1.12)[..., None]
    a = mix(hx('8f6b45') * (1 + n[..., None] * .06), a, top); return dirt(a, top, .3), top * (1 + per(i, 3, -.12, .12)) + n * .10, .94, 0, 0
@mat(.8, 17)
def rubble():
    i, e, dc = voro(120, 'rb', 3, warp=5); n = noise('rbn', 1.6, 4, 260); top = sm(1.5, 15, e + n * 2.0); a1, _ = scan('rock_05/diff.jpg'); a2, _ = scan('mossy_rock/diff.jpg')
    a = tint(patch(a1, i, 4), '978d7d', .75); b = tint(patch(a2, i, 5), '87837a', .5); a = np.where(per(i, 6)[..., None] < .35, b, a) * per(i, 7, .74, 1.2)[..., None]
    a = mix(hx('a89c86') * (1 + n[..., None] * .07), a, sm(.25, .6, top)); return dirt(a, top, .35), top * (1 + per(i, 8, -.25, .25)) + n * .10, .9, 0, 0
@mat(1.0, 10)
def ashlar():
    i, d, u, v = bricks(9, 5, .5, .16, 1.5, 'as'); n = noise('asn', 1.5, 3, 300); top = sm(1.2, 7.5, d + n * .9); c, _ = scan('fitout/wall.concrete_col.webp') ; s, _ = scan('fitout/wall.stone_col.webp'); s = s[::-1]
    r5, g5 = scan('rock_05/diff.jpg'); a = tint(patch(r5, i, 1), 'c6b596', .32) * per(i, 2, .86, 1.09)[..., None]; pit = sm(1.6, 2.6, noise('pit', .8, 20, 300))
    a = mix(hx('9c8e74'), a, sm(.2, .7, top)); a = mix(a, a * .72, pit * .6); return dirt(a, top, .28, '5a4c38'), top * (1 + per(i, 3, -.06, .06)) + n * .05 - pit * .18, .82, 0, 0
@mat(1.6, 4)
def marble():
    i, d, u, v = bricks(4, 2, .5, 0, 0, 'mb'); w = noise('mw', 2.2, 1, 60); vn = np.abs(patch(noise('mv', 1.9, 2, 90), i, 1)); ve = np.exp(-(vn / .055) ** 2) * sm(-.6, 1, patch(w, i, 2)); v2 = np.exp(-(np.abs(patch(noise('mv2', 1.7, 5, 200), i, 3)) / .04) ** 2) * .35
    a = hx('ece7dd') * (1 + patch(w, i, 4)[..., None] * .025) * per(i, 5, .95, 1.02)[..., None]; a = mix(a, hx('a9a6a2'), np.clip(ve * .65 + v2 * .5, 0, 1)); jt = sm(.6, 2.4, d); a = mix(hx('8d867a'), a, jt); return a, jt * .8 + noise('mr', 1.4, 4, 200) * .03, mix(.8, .30, jt) + ve * .06, 0, 0
def _brick(col, mort, seed, src, k, rows=22, cols=7, var=.2):
    i, d, u, v = bricks(rows, cols, .5, .05, 1.8, seed); n = noise((seed, 'n'), 1.3, 6, 400); top = sm(1.8, 6.5, d + n * 1.1); c, g = scan(src); a = tint(patch(c, i, seed), col, k) * per(i, (seed, 2), 1 - var, 1 + var * .8)[..., None]
    hue = per(i, (seed, 3), -1, 1)[..., None]; a = a * (1 + hue * np.array([.06, -.02, -.07])); bk = per(i, (seed, 4)) > .93; a = np.where(bk[..., None], a * .62, a)
    m = hx(mort) * (1 + n[..., None] * .06); a = mix(m, a, sm(.2, .65, top)); return dirt(a, top, .25, '40342a', seed), top * (1 + per(i, (seed, 5), -.14, .14)) + n * .09, .88, 0, 0
@mat(.8, 10)
def brick(): return _brick('9a5a45', 'b8ab97', 'bk', 'rock_05/diff.jpg', .45)
@mat(.8, 10)
def brickpale(): return _brick('c9b08a', 'd3c8b2', 'bp', 'rock_05/diff.jpg', .38, var=.13)
@mat(1.0, 16)
def cobble():
    i, e, dc = voro(0, 'cb', grid=13, jitter=.22, warp=4); n = noise('cbn', 1.5, 5, 300); top = sm(1, 24, e + n * 1.6) ** .7; c, _ = scan('rock_05/diff.jpg'); a = tint(patch(c, i, 1), '8d877d', .5) * per(i, 2, .72, 1.16)[..., None]
    a = mix(hx('5e5342') * (1 + n[..., None] * .1), a, sm(.15, .5, top)); return dirt(a, top, .3), top * (1 + per(i, 3, -.2, .2)) + n * .05, .8 - top * .15, 0, 0
@mat(1.4, 9)
def flag():
    i, e, dc = voro(26, 'fl', 3, warp=2); n = noise('fln', 1.6, 3, 300); top = sm(2, 9, e + n * 1.2); c, _ = scan('rock_05/diff.jpg'); a = tint(patch(c, i, 1), 'a79c88', .42) * per(i, 2, .8, 1.1)[..., None]
    a = mix(hx('6f6448'), a, sm(.2, .6, top)); return dirt(a, top, .3), top * (1 + per(i, 3, -.1, .1)) + n * .07, .84, 0, 0
@mat(1.0, 5)
def paving():
    i, d, u, v = bricks(6, 6, 0, 0, 0, 'pv'); n = noise('pvn', 1.4, 4, 400); top = sm(.8, 4, d); c, _ = scan('fitout/floor.concrete_col.webp'); a = np.clip(hx('a9a59d') * (1 + n[..., None] * .06) * per(i, 2, .88, 1.06)[..., None], 0, 1); a = mix(hx('59554e'), a, top); return dirt(a, top, .18), top + n * .06, .8, 0, 0
# ------------------------------------------------------------------ madera
@mat(.7, 10)
def planks():
    c, g = scan('brown_planks/diff.jpg'); _, d = scan('brown_planks/ao.jpg'); d = np.asarray(Image.open(os.path.join(SRC, 'brown_planks/ao.jpg')).convert('L').resize((N, N)), np.float32) / 255; return tint(c, '8a6a48', 1.0), sm(.2, .95, d) + g * .06, .82, 0, 0
@mat(.9, 8)
def boards(): 
    c, g = scan('WoodFloor041/col.jpg'); d = np.asarray(Image.open(os.path.join(SRC, 'WoodFloor041/ao.jpg')).convert('L').resize((N, N)), np.float32) / 255; return tint(c, '7a5c3e', .9), sm(.3, 1, d) + g * .08, .8, 0, 0
@mat(.6, 5)
def timber():
    c, g = scan('Wood027/col.jpg'); n = noise('tm', 1.2, 4, 500, .06, 1); ck = sm(1.5, 2.6, noise('tmc', 1.2, 6, 200, .04, 1)); a = tint(c, '6d4c30', .7) * (1 + n[..., None] * .13); a = mix(a, a * .4, ck); return a, n * .28 - ck * .9, .84, 0, 0
@mat(.8, 24)
def logs():
    r = 7; H = N / r; v = (YY + noise('lgw', 2, 1, 6) * 4) % N; i = np.clip((v / H).astype(int), 0, r - 1); t = (v - i * H) / H * 2 - 1; h = np.sqrt(np.clip(1 - t * t, 0, 1)); c, g = scan('bark_brown/diff.jpg'); a = tint(patch(np.swapaxes(c, 0, 1), i, 1), '735338', .75) * per(i, 2, .85, 1.12)[..., None]
    n = noise('lgn', 1.2, 4, 400, .1, 1); a = mix(a * .3, a, sm(.1, .55, h)); return a * (1 + n[..., None] * .08), h + n * .05, .88, 0, 0
@mat(.55, 14)
def bark(): c, g = scan('bark_brown/diff.jpg'); d = np.asarray(Image.open(os.path.join(SRC, 'bark_brown/disp.jpg')).convert('L').resize((N, N)), np.float32) / 255; return tint(c, '6a5743', .85), norm(d) + g * .05, .92, 0, 0
@mat(.8, 20)
def thatch():
    f = noise('th1', .45, 10, 500, .035, 1) + noise('th2', .5, 30, 500, .06, 1) * .6; f = rnk(f); lay = (YY / N * 6 + noise('thl', 1.8, 2, 40) * .10) % 1; L = lay ** .6
    k = norm(noise('thc', 1.4, 2, 300, .10, 1)); a = mix(hx('6b5430'), hx('cda864'), np.clip(k * .7 + f * .14 + .12, 0, 1)); a = a * (.62 + .45 * L)[..., None]; a = mix(a, a * hx('9a8f7a') * 1.4, sm(.3, 1.8, noise('thm', 2, 1, 12)) * .5); return a, L * .55 + f * .16, .95, 0, 0
@mat(1.0, 5)
def hide():
    c, g = scan('fitout/fabric.leather_col.webp'); n = noise('hd', 2.0, 1, 60); i, e, _ = voro(7, 'hdv', 2, warp=16); a = tint(c, 'a5764c', .7) * per(i, 1, .76, 1.18)[..., None]; a = mix(a, a * hx('6a4a34') * 1.5, sm(0, 1.6, n) * .55); se = 1 - sm(1, 5, e); st = se * (np.sin((XX + YY) * .32) > 0); a = mix(a, a * .45, se * .8); a = mix(a, hx('d9c39a'), (1 - sm(4, 8, e)) * (np.sin((XX - YY) * .22) > .55) * .6); return a, n * .25 - se * .8 + g * .04, .8, 0, 0
@mat(.5, 16)
def wattle():
    q = 12; W = N / q; col = np.floor(XX / W); r = 26; H = N / r; row = np.floor(YY / H); s = np.where((col + row) % 2 == 0, 1, -1); b = np.sin(np.pi * (XX / W % 1)) * s; t = (YY / H % 1) * 2 - 1; h = np.sqrt(np.clip(1 - t * t, 0, 1)) * (.62 + .38 * b); i = (row.astype(int) * 1); n = noise('wt', 1, 6, 400, .1, 1); a = hx('9a7446') * per(i, 1, .75, 1.2)[..., None] * (1 + n[..., None] * .12); return mix(a * .22, a, sm(.08, .5, h)), h + n * .05, .9, 0, 0
# ------------------------------------------------------------------ cubiertas
def _shingle(rows, cols, col, seed, var, jit, lift=.75, rnd=0., src='rock_05/diff.jpg', k=.35, hue=.05, edge=2.4):
    i, d, u, v = bricks(rows, cols, .5, jit, 0, seed); H = N / rows; W = N / cols; n = noise((seed, 'n'), 1.4, 4, 400); vv = v + per(i, (seed, 9), -.05, .05)
    e = np.minimum(u, 1 - u) * W; gap = sm(.6, edge, e); foot = 1 - v
    if rnd: arc = np.sqrt(np.clip(1 - (u * 2 - 1) ** 2, 0, 1)); cut = sm(-.03, .03, (1 - v) - (1 - arc) * rnd); 
    else: cut = sm(.0, .05, 1 - vv)
    c, _ = scan(src); a = tint(patch(c, i, seed), col, k) * per(i, (seed, 2), 1 - var, 1 + var)[..., None]; a = a * (1 + per(i, (seed, 3), -1, 1)[..., None] * np.array([hue, 0, -hue])); h = lift * v + .25; h = h * cut * gap + n * .03
    a = mix(a * .32, a, np.clip(cut * gap, 0, 1)); a = a * (.72 + .28 * sm(0, .35, v))[..., None]; return dirt(a, h, .2, '3f3a30', seed), h, .85, 0, 0
@mat(.8, 13)
def tileflat(): return _shingle(14, 12, '99563f', 'tf', .16, 0, rnd=.0)
@mat(.8, 13)
def tilescale(): return _shingle(14, 12, '8d5341', 'ts', .16, 0, rnd=.55)
@mat(.8, 11)
def slate(): return _shingle(14, 9, '626970', 'sl', .17, .12, k=.5)
@mat(.8, 13)
def shingle(): return _shingle(12, 11, '7d684f', 'sh', .2, .22, src='brown_planks/diff.jpg', k=.5)
@mat(.7, 24)
def tileround():
    cols, rows = 12, 7; W = N / cols; H = N / rows; x = XX / W; ci = np.floor(x).astype(int) % cols; t = (x % 1); up = t < .56; tt = np.where(up, t / .56, (t - .56) / .44); arch = np.where(up, np.sqrt(np.clip(1 - (tt * 2 - 1) ** 2, 0, 1)), -.30 * np.sqrt(np.clip(1 - (tt * 2 - 1) ** 2, 0, 1)) + .12)
    y = YY / H + np.where(up, .0, .5); ri = np.floor(y).astype(int) % rows; v = y % 1; i = ri * cols * 2 + ci * 2 + up; n = noise('trn', 1.4, 4, 400); h = np.clip(arch, 0, 1) * .72 + v * .22 + .03; edge = sm(0, .07, 1 - v)
    c, _ = scan('rock_05/diff.jpg'); a = tint(patch(c, i, 1), 'b26f4c', .38) * per(i, 2, .76, 1.18)[..., None]; a = a * (1 + per(i, 3, -1, 1)[..., None] * np.array([.05, .0, -.08])); a = mix(a * .28, a, sm(.02, .35, h) * (.35 + .65 * edge)); li = sm(1.0, 2.2, noise('trl', 1.6, 6, 200)); a = mix(a, hx('a8a27e'), li * .3); return a, h * (.86 + .14 * edge) + n * .02, .86, 0, 0
def _seam(col, seed, n_, rough, metal, stain):
    W = N / n_; t = (XX / W) % 1; i = np.floor(XX / W).astype(int); se = np.exp(-((t - .5) * W / 5.0) ** 2); H = N / 3; row = np.floor((YY + (i % 2) * H / 2) / H).astype(int) % 3; jt = 1 - sm(.5, 2.4, np.minimum((YY + (i % 2) * H / 2) % H, H - (YY + (i % 2) * H / 2) % H)); ids = row * n_ + i
    w = noise((seed, 1), 1.7, 2, 200, .25, 1); a = hx(col) * (1 + w[..., None] * .06) * per(ids, seed, .88, 1.08)[..., None]; a = mix(a, hx(stain), sm(.6, 2.2, noise((seed, 2), 1.8, 1, 90, .15, 1)) * .55); a = mix(a, a * .55, jt); return a, se - jt * .25 + w * .03, rough + w * .05, metal, 0
@mat(1.0, 9)
def copper(): return _seam('6fa08c', 'co', 8, .62, .15, '4d6f63')
@mat(1.0, 9)
def zinc(): return _seam('7f888e', 'zn', 8, .48, .6, '5e6468')
# ------------------------------------------------------------------ industrial
@mat(1.6, 3)
def concrete():
    c, g = scan('fitout/wall.plaster-white_col.webp'); f, gf = scan('fitout/floor.concrete_col.webp'); n = noise('cn', 1.7, 1, 300); a = hx('a9a8a2') * (1 + n[..., None] * .05 + g[..., None] * .03); st = sm(.5, 2.2, noise('cns', 1.8, 1, 60, .2, 1)); a = mix(a, a * .72, st * .6); p = sm(2.0, 2.8, noise('cnp', .7, 20, 300)); return mix(a, a * .6, p), n * .12 - p * .8, .86, 0, 0
@mat(1.6, 8)
def concpanel():
    a, h, r, m, e = concrete(); i, d, u, v = bricks(4, 3, 0, 0, 0, 'cp'); j = sm(1.5, 5, d); ho = np.minimum.reduce([np.hypot((u - x) * N / 3, (v - y) * N / 4) for x in (.15, .85) for y in (.18, .82)]); hole = 1 - sm(4, 6.5, ho); a = a * per(i, 1, .9, 1.05)[..., None]; a = mix(a * .45, a, j); a = mix(a, a * .35, hole); return a, j + h * .3 - hole, r, 0, 0
@mat(1.6, 5)
def asphalt(): n = noise('ap', .25, 30, 512); w = noise('apw', 1.8, 1, 40); a = hx('47494b') * (1 + n[..., None] * .16 + w[..., None] * .07); i, e, _ = voro(16, 'apc', 1, warp=26); cr = (1 - sm(0, 2.2, e)) * sm(.6, 1.5, noise('apm', 2, 1, 7)); return mix(a, a * .4, cr), n * .3 - cr, .88 - sm(.8, 2, w) * .2, 0, 0
@mat(.7, 20)
def corrug(): 
    t = np.sin(XX / N * TAU * 16); w = noise('cg', 1.7, 1, 200, .2, 1); a = hx('9aa3a7') * (1 + w[..., None] * .05); ru = sm(.9, 2.3, noise('cgr', 1.6, 2, 200, .3, 1)); a = mix(a, hx('8a5a3a'), ru * .6); y = np.minimum(YY % (N / 2), N / 2 - YY % (N / 2)); return mix(a * .6, a, sm(1, 4, y)), t * .5 + .5, .5 + ru * .35, .55 * (1 - ru * .7), 0
TAU = 2 * np.pi
@mat(1.0, 2)
def steel(): c, g = scan('Metal009/col.jpg'); n = noise('se', 1.5, 1, 200); return tint(c, 'a8adb1', .7) * (1 + n[..., None] * .03), n * .06, .36 + n * .05, .9, 0
@mat(1.0, 2)
def paint(): n = noise('pt', 1.8, 1, 200); s = sm(1.8, 2.8, noise('pts', 1.2, 8, 300)); a = hx('c9cbcc') * (1 + n[..., None] * .03); return mix(a, a * .72, s * .5), n * .06 - s * .15, .42 + n * .04 + s * .2, .05, 0
@mat(.9, 8)
def rivet():
    i, d, u, v = bricks(4, 3, .5, 0, 0, 'rv'); W = N / 3; H = N / 4; j = sm(1, 4, d); rx = np.minimum(u, 1 - u) * W; ry = np.minimum(v, 1 - v) * H; px = np.abs((u * W + 14) % 28 - 14); py = np.abs((v * H + 14) % 28 - 14); ri = np.maximum(1 - sm(4, 6.5, np.hypot(px, ry - 14)), 1 - sm(4, 6.5, np.hypot(py, rx - 14))); n = noise('rvn', 1.7, 1, 300); ru = sm(.3, 1.9, noise('rvr', 1.6, 2, 200))
    a = hx('565a5d') * per(i, 1, .86, 1.12)[..., None] * (1 + n[..., None] * .06); a = mix(a, hx('7c4a2c'), ru * .65); a = mix(a * .4, a, j); return a, j * .7 + ri * .7 + n * .04, .55 + ru * .3, .7 * (1 - ru), 0
@mat(.6, 7)
def gold(): i, e, dc = voro(0, 'go', grid=16, jitter=.4); n = noise('gon', 1.6, 2, 200); return hx('dba53c') * (1 + n[..., None] * .05), -(dc / 40) ** 2 * .4 + n * .1, .26 + np.abs(n) * .05, 1.0, 0
@mat(.8, 8)
def bronze(): n = noise('bz', 1.7, 1, 260); p = sm(.4, 1.9, noise('bzp', 1.7, 2, 160)); a = mix(hx('8a6236') * (1 + n[..., None] * .06), hx('5f8f7c'), p * .75); return a, n * .12, .42 + p * .4, .85 * (1 - p), 0
# ------------------------------------------------------------------ vidrio y ventanas (A = luz de noche)
def _lit(i, seed, f=.55): return (per(i, (seed, 'l')) < f) * per(i, (seed, 'm'), .45, 1)
@mat(1.0, 7)
def curtain():
    i, d, u, v = bricks(12, 10, 0, 0, 0, 'cu'); fr = 1 - sm(4, 5.5, d); sp = v > .74; a = hx('5f8094') * per(i, 1, .9, 1.1)[..., None] * (.85 + .3 * (1 - v))[..., None]; a = np.where(sp[..., None], hx('3f5563') * np.ones(3), a); a = mix(a, hx('b9c0c4'), fr); return a, fr, mix(np.where(sp, .35, .07), .4, fr), mix(np.full((N, N), .35, np.float32), .8, fr), (1 - fr) * ~sp * _lit(i, 'cu') * (.6 + .4 * v)
@mat(1.0, 10)
def bandwin():
    i, d, u, v = bricks(8, 14, 0, 0, 0, 'bw'); g = (v > .42) & (v < .92); fr = np.where(g, 1 - sm(3, 4.5, np.minimum(np.minimum(u, 1 - u) * N / 14, np.minimum(v - .42, .92 - v) * N / 8)), 0); n = noise('bwn', 1.7, 2, 260); a = hx('cfcbc1') * (1 + n[..., None] * .045); a = np.where(g[..., None], hx('4a6272') * per(i, 1, .7, 1.25)[..., None], a); a = mix(a, hx('8a8f92'), fr * g); return a, np.where(g, fr * .5, 1.0), np.where(g & (fr < .5), .1, .82), np.where(g, .3, 0), g * (1 - fr) * _lit(i, 'bw', .5)
def _pane(cols, rows, bar, fr, seed, glass='34474f'):
    b = 38; x = np.minimum(XX, N - XX); y = np.minimum(YY, N - YY); o = np.minimum(x, y); f = o < b; W = (N - 2 * b) / cols; H = (N - 2 * b) / rows; u = (XX - b) % W; v = (YY - b) % H; m = np.minimum(np.minimum(u, W - u), np.minimum(v, H - v)); br = 1 - sm(bar, bar + 3, m); i = (np.clip((YY - b) // H, 0, rows - 1) * cols + np.clip((XX - b) // W, 0, cols - 1)).astype(int); k = np.maximum(br, f); n = noise((seed, 1), 1.6, 1, 60)
    g = hx(glass) * per(i, seed, .75, 1.3)[..., None] * (1 + .18 * n[..., None] + .5 * sm(.35, .0, np.abs((XX + YY) / N - .9))[..., None] * .5); a = mix(g, hx(fr) * (1 + noise((seed, 2), 1.3, 4, 300)[..., None] * .05), k); glow = .72 + .28 * (1 - np.hypot(XX / N - .5, YY / N - .6)); return a, k * 1.0, mix(.09, .7, k), mix(.25, 0., k), (1 - k) * glow
@mat(0, 12)
def panewood(): return _pane(2, 3, 13, '6b4d32', 'pw')
@mat(0, 12)
def panewhite(): return _pane(3, 4, 9, 'e6e2d8', 'pt')
@mat(0, 12)
def panemod(): return _pane(2, 1, 11, '3c4145', 'pm', '40586a')
@mat(0, 9)
def panelead():
    a1 = (XX + YY * .75) % 128; a2 = (XX - YY * .75) % 128; m = np.minimum(np.minimum(a1, 128 - a1), np.minimum(a2, 128 - a2)); i = (((XX + YY * .75) // 128).astype(int) + 9) * 40 + ((XX - YY * .75) // 128).astype(int) + 9; b = 34; f = np.minimum(np.minimum(XX, N - XX), np.minimum(YY, N - YY)) < b; k = np.maximum(1 - sm(5, 8, m), f); g = mix(hx('5b6b4e'), hx('8a7a45'), per(i, 1))* per(i, 2, .7, 1.3)[..., None]; a = mix(g, hx('3a332c'), k); return a, k, mix(.15, .6, k), k * .3, (1 - k)
@mat(0, 9)
def stained():
    i, e, _ = voro(90, 'sg', 2); k = 1 - sm(4, 7, e); f = np.minimum(np.minimum(XX, N - XX), np.minimum(YY, N - YY)) < 30; k = np.maximum(k, f); pal = np.array([hx(c) for c in ['a8282e', '2c4f9a', 'd9a52c', '2f7d56', '7a3f8c', 'd8d2b0', '1f7a94', 'c25f2a']]); a = pal[rng('sgc').integers(0, 8, int(i.max()) + 1)][i] * per(i, 2, .8, 1.15)[..., None]; r = np.hypot(XX - N / 2, YY - N * .42); ro = np.abs(r - 250) < 9; k = np.maximum(k, ro); return mix(a, hx('26221f'), k), k, mix(.2, .6, k), k * .3, (1 - k)
# ------------------------------------------------------------------ futuro
@mat(1.4, 6)
def hull():
    i, d, u, v = bricks(5, 4, .5, .22, 0, 'hu'); j = sm(1.5, 4.5, d); i2, d2, _, _ = bricks(20, 16, .5, .3, 0, 'hu2'); sub = per(i, 7) < .35; j2 = np.where(sub, sm(.8, 2.4, d2), 1); n = noise('hun', 1.7, 1, 200); a = hx('dfe3e8') * per(i, 1, .9, 1.03)[..., None] * (1 + n[..., None] * .015); a = np.where((per(i, 2) < .12)[..., None], a * hx('9fb2c4') * 1.1, a); a = mix(a * .35, a, j * (.45 + .55 * j2)); return a, j * .8 + j2 * .25 * per(i, 3, .6, 1), .32 + per(i, 4, 0, .16), .25, 0
@mat(1.4, 14)
def tech():
    i, d, u, v = bricks(7, 6, .5, .3, 0, 'te'); i2, d2, u2, v2 = bricks(28, 22, .5, .35, 0, 'te2'); j = sm(1.5, 5, d); lv = per(i, 1) * .5 + per(i2, 2) * .5 * (per(i, 3) < .6); a = hx('39434f') * per(i, 4, .75, 1.3)[..., None] * per(i2, 5, .88, 1.12)[..., None]; a = mix(a * .35, a, j * sm(.4, 2.2, d2)); lt = (per(i2, 6) < .035) & (d2 > 4); a = np.where(lt[..., None], hx('7fe6ff'), a); return a, lv * j, .42, .6, lt * 1.0
@mat(1.0, 8)
def hexa():
    s = N / 12; hh = N / 14; q = YY / hh; r = np.floor(q).astype(int); best = np.full((N, N), 1e9, np.float32); sec = best.copy(); ib = np.zeros((N, N), int)
    for dr in (-1, 0, 1):
        rr = r + dr; cx0 = (rr % 2) * .5; c = np.floor(XX / s - cx0); 
        for dc in (0, 1):
            cc = c + dc; px = (cc + cx0) * s; py = (rr + .5) * hh; dd = np.hypot(XX - px, YY - py); idd = (rr % 14) * 12 + (cc.astype(int) % 12); m = dd < best; sec = np.where(m, best, np.minimum(sec, dd)); ib = np.where(m, idd, ib); best = np.where(m, dd, best)
    e = (sec - best) / 2; j = sm(2, 6, e); gl = (1 - sm(1, 3.2, e)) * sm(.0, 1., noise('hxm', 2, 1, 8)); a = hx('4a4f78') * per(ib, 1, .75, 1.25)[..., None]; a = mix(a * .4, a, j); a = mix(a, hx('b9a4ff'), gl); return a, j * (.8 + per(ib, 2, 0, .3)), .28, .45, gl
@mat(.6, 3)
def solar():
    i, d, u, v = bricks(4, 6, 0, 0, 0, 'so'); fr = 1 - sm(4, 6, d); g = np.minimum(XX % 28, 28 - XX % 28) < 1.2; a = hx('1d2f5e') * per(i, 1, .85, 1.2)[..., None] * (1 + noise('son', 1.2, 4, 200)[..., None] * .08); a = np.where(g[..., None], hx('8fa3c4'), a); return mix(a, hx('c9ced3'), fr), fr, mix(.12, .4, fr), mix(np.full((N, N), .4, np.float32), .8, fr), 0
@mat(1.0, 1)
def neon(): return np.ones((N, N, 3), np.float32) * .92, np.zeros((N, N)), .3, 0, 1
@mat(1.2, 6)
def energy(): n = np.abs(noise('en', 1.9, 1, 60)); k = np.exp(-(n / .22) ** 2); a = mix(hx('8a8fa8') * np.ones((N, N, 3)), hx('ffffff'), k); return a, k, .2, 0, .25 + .75 * k
# ------------------------------------------------------------------ telas y adornos
@mat(.5, 5)
def linen(): c, g = scan('fitout/fabric.linen_col.webp'); s = np.sin(XX / N * TAU * 90) * np.sin(YY / N * TAU * 90); f = noise('ln', 1.8, 1, 20); return tint(c, 'd9ccb0', 1.0) * (1 + f[..., None] * .04), s * .3 + g * .12 + f * .3, .92, 0, 0
@mat(.5, 4)
def velvet(): c, g = scan('fitout/fabric.velvet_col.webp'); f = noise('vv', 1.8, 1, 20); return tint(c, 'b8b0a8', .8) * (1 + f[..., None] * .05), g * .08 + f * .3, .82, 0, 0
@mat(.5, 6)
def azulejo():
    q = 4; s = N / q; u = (XX % s) / s * 2 - 1; v = (YY % s) / s * 2 - 1; d = np.minimum(1 - np.abs(u), 1 - np.abs(v)) * s / 2; r = np.hypot(u, v); t = np.arctan2(v, u); p = np.cos(t * 4) * .22 + .52; f = (np.abs(r - p) < .07) | (r < .16) | (np.abs(r - 1.05) < .10) | ((np.abs(np.abs(u) - np.abs(v)) < .05) & (r > .72)); y = (np.abs(r - .28) < .05); a = np.where(f[..., None], hx('2a5a9a'), hx('eef0ea')); a = np.where(y[..., None], hx('d9a12e'), a); a = blur(a, .9) * (1 + noise('az', 1.6, 2, 100)[..., None] * .03); j = sm(2, 5, d); return mix(hx('a39a88'), a, j), j, mix(.85, .16, j), 0, 0
@mat(.7, 14)
def relief():
    r = rng('rl'); q = 6; s = N // q; h = np.zeros((N, N), np.float32); ly, lx = np.mgrid[0:s, 0:s].astype(np.float32); lx = lx / s * 2 - 1; ly = ly / s * 2 - 1; R = np.hypot(lx, ly); T = np.arctan2(ly, lx)
    for j in range(q):
        for i in range(q):
            k = r.integers(0, 7); a = r.uniform(0, TAU)
            f = [lambda: np.abs(R - .55 - .1 * np.cos(T * r.integers(3, 8))) - .09, lambda: np.abs(((T + a) / TAU % 1) * .5 + .12 - (R * 1.0) % .5) - .07, lambda: np.minimum(np.abs(R - .7) - .08, np.hypot(lx, ly) - .25), lambda: np.minimum(np.maximum(np.abs(lx) - .12, np.abs(ly) - .72), np.maximum(np.abs(ly + .25) - .11, np.abs(lx) - .5)), lambda: np.minimum(np.abs(np.abs(lx) + np.abs(ly) - .62) - .09, R - .2), lambda: np.minimum(np.maximum(np.abs(ly - .3 * np.sin(lx * 5)) - .1, np.abs(lx) - .75), np.hypot(lx - .4, ly + .45) - .16), lambda: np.maximum(np.abs(np.abs(lx) - .45 + .3 * ly) - .1, np.abs(ly) - .7)][k]()
            h[j * s:(j + 1) * s, i * s:(i + 1) * s] = np.maximum(1 - sm(-.02, .07, f), 1 - sm(.0, .05, .95 - np.maximum(np.abs(lx), np.abs(ly))))
    n = noise('rln', 1.5, 3, 300); c, _ = scan('rock_05/diff.jpg'); a = tint(c, 'c2ab82', .35) * (.66 + .4 * h)[..., None]; return dirt(a, h, .3), h + n * .06, .86, 0, 0
@mat(.6, 3)
def mosaic(): i, d, u, v = bricks(18, 18, 0, .08, 0, 'mo'); j = sm(1, 3.5, d); pal = np.array([hx(c) for c in ['e6dcc4', 'e6dcc4', 'c9a24b', '2f6f7a', '9b3b2c', 'e6dcc4']]); x = (i % 18); y = i // 18; p = ((np.abs(x - 9) + np.abs(y - 9)) // 2) % 6; a = pal[p] * per(i, 1, .84, 1.1)[..., None]; return mix(hx('8a806c'), a, j), j, mix(.85, .35, j), 0, 0
# ------------------------------------------------------------------ suelos
@mat(3.0, 14)
def grass():
    f = noise('g1', .35, 40, 512) * .6 + noise('g2', 1.0, 8, 200) * .5; w = noise('g3', 1.9, 1, 24); s = noise('g4', .5, 60, 512, .5, .5); a = mix(hx('3f5a22'), hx('86a046'), np.clip(.45 + f * .16 + w * .10 + s * .05, 0, 1)); a = mix(a, hx('b3a864'), sm(1.0, 2.4, noise('g5', 1.2, 6, 160)) * .4); return a, f * .35, .93, 0, 0
@mat(3.0, 12)
def drygrass(): f = noise('dg1', .4, 40, 512) * .6 + noise('dg2', 1.0, 8, 200) * .5; w = noise('dg3', 1.9, 1, 24); a = mix(hx('84703e'), hx('cdb878'), np.clip(.45 + f * .17 + w * .12, 0, 1)); return a, f * .35, .94, 0, 0
@mat(3.0, 9)
def dirt_(): c, g = scan('forrest_ground/diff.jpg'); n = noise('dt', 1.7, 1, 200); return tint(c, '8b6c4a', 1.0) * (1 + n[..., None] * .08), g * .15 + n * .2, .94, 0, 0
@mat(3.0, 9)
def forest(): c, g = scan('forrest_ground/diff.jpg'); i, e, d = voro(1500, 'fr', 0); n = noise('frn', 1.6, 2, 200); lf = per(i, 1) < .45; pal = np.array([hx(x) for x in ['6a4a28', '7d5a2c', '4f4a26', '8a6a34', '55401f']]); a = tint(c, '5b4a30', 1.0) * (1 + n[..., None] * .1); a = np.where((lf & (e > 1.5) & (d < 17))[..., None], pal[rng('frp').integers(0, 5, int(i.max()) + 1)][i], a); return a, np.where(lf, .4 - d / 60, 0) + n * .15, .95, 0, 0
@mat(3.0, 9)
def sand(): c, g = scan('sandstone_cracks/diff.jpg'); rp = np.sin((YY + noise('sr', 2, 1, 12) * 26) / N * TAU * 22); f = noise('sf', .2, 60, 512); w = noise('sw', 1.9, 1, 20); return hx('d2b684') * (1 + rp[..., None] * .025 + f[..., None] * .035 + w[..., None] * .05), rp * .3 + f * .08, .95, 0, 0
@mat(2.6, 22)
def rock(): c, g = scan('mossy_rock/diff.jpg'); b, g2 = scan('rock_05/diff.jpg'); d = np.asarray(Image.open(os.path.join(SRC, 'rock_05/disp.jpg')).convert('L').resize((N, N)), np.float32) / 255; n = noise('rk', 1.8, 1, 200); t = sm(-.3, 1.3, noise('rkm', 1.9, 1, 12)); a = mix(tint(b, '8b8378', .85), tint(c, '7f7d74', .6), t); return a, norm(d) * .8 + n * .12, .9, 0, 0
@mat(3.0, 6)
def snow(): c, g = scan('Snow004/col.jpg'); n = noise('sn', 1.9, 1, 100); return np.clip(tint(c, 'e9eff4', .5), 0, 1), n * .3 + noise('sn2', .3, 80, 512) * .05, .75, 0, 0
@mat(1.6, 16)
def gravel(): i, e, d = voro(0, 'gr', grid=46, jitter=.45); c, _ = scan('rock_05/diff.jpg'); h = sm(0, 8, e); a = tint(patch(c, i, 1), '9a9184', .5) * per(i, 2, .6, 1.25)[..., None]; return mix(a * .35, a, sm(.1, .6, h)), h * per(i, 3, .6, 1), .9, 0, 0
@mat(1.2, 22)
def soil(): t = np.sin(YY / N * TAU * 8 + noise('sow', 2, 1, 8) * .25); n = noise('son2', 1.2, 4, 400); c, g = scan('forrest_ground/diff.jpg'); a = tint(c, '6b4b30', 1.0) * (.82 + .22 * t)[..., None] * (1 + n[..., None] * .12); return a, t * .5 + n * .16, .95, 0, 0
@mat(.8, 26)
def coal(): i, e, d = voro(420, 'cl', 1); c, _ = scan('rock_05/diff.jpg'); h = sm(0, 22, e) * per(i, 1, .5, 1); gx = per(i, 2, -1, 1) * (XX % 64) / 64; a = tint(patch(c, i, 3), '6d675f', .5) * per(i, 4, .6, 1.3)[..., None]; return mix(a * .25, a, sm(.05, .4, h)), h + gx * .1, .6, 0, 0
@mat(.7, 26)
def hedge(): i, e, d = voro(900, 'he', 0); h = np.clip(1 - d / 24, 0, 1) * per(i, 1, .4, 1); a = mix(hx('2f4a1c'), hx('7d9a45'), np.clip(per(i, 2) * .7 + h * .4, 0, 1)); return a * (.45 + .6 * h)[..., None], h, .85, 0, 0
@mat(1.6, 10)
def road(): c, g = scan('forrest_ground/diff.jpg'); n = noise('rd', 1.7, 1, 200); i, e, d = voro(420, 'rds', 1); st = (per(i, 1) < .32) * sm(2, 9, e - 4); a = tint(c, '9a7f5c', 1.0) * (1 + n[..., None] * .09); a = mix(a, hx('a59a88') * per(i, 2, .75, 1.1)[..., None], st * .8); return a, n * .2 + st * .6, .93, 0, 0

def finish(name):
    f, tile, depth, rough, metal = M[name]; a, h, r, m, e = f(); a = np.clip(a, 0, 1).astype(np.float32); h = np.asarray(h, np.float32); one = np.ones((N, N), np.float32); r = R_(np.asarray(r, np.float32) * one); m = np.clip(np.asarray(m, np.float32) * one, 0, 1); e = np.clip(np.asarray(e, np.float32) * one, 0, 1)
    z = blur(h, .7) * depth; gx = (np.roll(z, -1, 1) - np.roll(z, 1, 1)) * .5; gy = (np.roll(z, -1, 0) - np.roll(z, 1, 0)) * .5; n = np.stack([-gx, gy, np.ones_like(gx)], -1); n /= np.linalg.norm(n, axis=-1, keepdims=True)
    ao = np.ones((N, N), np.float32)
    for s, k in ((3, .05), (9, .06), (22, .05)): ao -= np.clip(blur(z, s) - z, 0, 20) * k
    ao = np.clip(ao, .25, 1); r = np.clip(np.sqrt(r * r + .25 * blur(1 - n[..., 2], 1)), .04, 1)
    q = lambda x: (np.clip(x, 0, 1) * 255 + .5).astype(np.uint8); return q(a), q(n * .5 + .5), q(np.stack([ao, r, m, e], -1)), tile

ORDER = ['plain','daub','stucco','adobe','rubble','ashlar','marble','brick','brickpale','cobble','flag','paving','planks','boards','timber','logs','bark','thatch','hide','wattle','tileflat','tilescale','slate','shingle','tileround','copper','zinc','concrete','concpanel','asphalt','corrug','steel','paint','rivet','gold','bronze','curtain','bandwin','panewood','panewhite','panemod','panelead','stained','hull','tech','hexa','solar','neon','energy','linen','velvet','azulejo','relief','mosaic','grass','drygrass','dirt_','forest','sand','rock','snow','gravel','soil','coal','hedge','road']
def job(k):
    out = sys.argv[2]; a, n, o, tile = finish(k)
    Image.fromarray(a).save(f'{out}/{k}_a.webp', quality=93, method=5); Image.fromarray(n).save(f'{out}/{k}_n.webp', quality=95, method=5); Image.fromarray(o, 'RGBA').save(f'{out}/{k}_o.webp', quality=92, alpha_quality=95, exact=True, method=5)
    l = (a / 255.) ; l = np.where(l <= .04045, l / 12.92, ((l + .055) / 1.055) ** 2.4).reshape(-1, 3).mean(0); return k, tile, [round(float(x), 4) for x in l]
if __name__ == '__main__':
    assert sorted(ORDER) == sorted(M), set(ORDER) ^ set(M)
    from multiprocessing import Pool
    out = sys.argv[2]; os.makedirs(out, exist_ok=True); ks = sys.argv[3:] or ORDER
    with Pool(4) as p: res = p.map(job, ks, 1)
    j = json.load(open(out + '/mats.json')) if os.path.exists(out + '/mats.json') else {}
    for k, t, l in res: j[k] = dict(tile=t, mean=l)
    j = {k: dict(i=i, **{q: j[k][q] for q in ('tile', 'mean')}) for i, k in enumerate(ORDER) if k in j}; json.dump(j, open(out + '/mats.json', 'w'), indent=0)
