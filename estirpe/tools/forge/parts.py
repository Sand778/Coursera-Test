"""Piezas grandes: bloques con plantas de ventanas, naves, barcos, cultivos, maquinaria."""
from kit import *
from houses import house, dark
class P(K):
    def ground(s, w, d=None, mat='paving', col=None, h=.02, x=0, z=0): return s.box(x, 0, z, w, h, d or w, mat, col, bev=0)
    def block(s, x, z, w, h, d, wall=('stucco', None), fl=2, n=4, m=3, kind='panewood', fr='timber', fc=None, sill=None, ww=.5, wh=.52, y0=0., arch=False, lintel=None, door=.0, plinth=None, quoin=None, band=None, shut=None, up=.24, back=True, dc='5b3a26', dbl=True, skipf=(), prot=.02):
        """caja con hileras de ventanas en los cuatro lados; door = ancho de la puerta central"""
        with s.at(x, y0, z):
            s.box(0, 0, 0, w, h, d, *wall)
            if plinth: s.box(0, 0, 0, w + .03, min(.1, h * .15), d + .03, *plinth, bev=.004)
            if band: [s.box(0, h * j / fl - .012, 0, w + .03, .026, d + .03, *band, bev=.003) for j in range(1, fl)]
            if quoin and s.q == 0:
                c = max(3, round(h / .09)); [s.box(q * w/2, h * i / c, r * d/2, .08 if i % 2 else .058, h / c - .004, .058 if i % 2 else .08, *quoin, bev=.003) for i in range(c) for q in (-1, 1) for r in (-1, 1)]
            f = h / fl; dn = n // 2 if n % 2 else None
            for j in range(fl):
                y = j * f + f * up; H = f * wh; k = kind if isinstance(kind, str) else kind[j % len(kind)]
                for r in (1, -1):
                    if r < 0 and not back: continue
                    for i in range(n):
                        X = -w/2 + w * (i + .5) / n
                        if (r > 0 and j == 0 and door and abs(X) < door / 2 + w / n * ww * .5) or (r, j, i) in skipf: continue
                        s.win(X, y, r * d/2, w / n * ww, H, 0 if r > 0 else PI, k, fr, fc, sill, shut, lintel, arch, prot=prot)
                for q in (-1, 1): [s.win(q * w/2, y, -d/2 + d * (i + .5) / m, d / m * ww, H, q * PI/2, k, fr, fc, sill, None, lintel, arch, prot=prot) for i in range(m)] if m else None
            if door: s.door(0, 0, d/2, door, min(f * .82, door * 1.9), 0, 'boards', dc, (sill or ('ashlar', None))[0], (sill or ('ashlar', None))[1], arch, ('ashlar', None), dbl)
        return s
    def loft(s, secs, mat, col=None, close=True, flag=0., flip=False, two=False):
        """superficie por secciones (listas de puntos con igual numero)"""
        P = np.array(secs, float); m, n = P.shape[:2]; du = np.gradient(P, axis=1); dv = np.gradient(P, axis=0); N = unit(np.cross(du, dv)); c = P.mean((0, 1)); 
        if flip == 'auto': flip = (N * (P - P.mean(1, keepdims=True))).sum() < 0
        else: flip = not flip
        if flip: N = -N
        t = max(MATS[mat]['tile'], .01); lu = np.concatenate([np.zeros((m, 1)), np.cumsum(np.linalg.norm(np.diff(P, axis=1), axis=-1), 1)], 1); lv = np.concatenate([np.zeros((1, n)), np.cumsum(np.linalg.norm(np.diff(P, axis=0), axis=-1), 0)], 0); uv = np.stack([lv / t, lu / t], -1).reshape(-1, 2)
        i = (np.arange(m - 1)[:, None] * n + np.arange(n - 1)[None]).ravel(); F = np.concatenate([np.stack([i, i + 1, i + n + 1], -1), np.stack([i, i + n + 1, i + n], -1)]); Q = P.reshape(-1, 3); NN = N.reshape(-1, 3); T = unit(dv).reshape(-1, 3)
        for sg in ((1, -1) if two else (1,)): s.emit(Q + NN * .009 * (sg if two else 0), NN * sg, _fw(Q, F, NN * sg), mat, col, uv, T, flag)
        return s
    def hull(s, L, W, H, mat, col=None, deck=('boards', None), sheer=.12, bow=.5, stern=.3, full=.75, y=0., keel=.0, gun=None, red=None):
        """casco: proa en +z. y = linea de flotacion; H puntal"""
        ns = (17, 9, 5)[s.q]; nr = (7, 4, 3)[s.q]; S = []; R = []
        def pt(u, v):        # u -1 popa .. 1 proa, v 0 quilla .. 1 borda
            e = (1 - abs(u) ** (2.6 if u > 0 else 5.5)) if True else 1; b = W/2 * max(e, .0) ** (.8 if u > 0 else .55) * (.10 + .90 * v ** (1 - full)) ; yy = -H * .4 + H * v + sheer * H * (max(u, 0) ** 2 * bow * 4 + max(-u, 0) ** 2.5 * stern * 4) * v; zz = u * L/2 + (bow * .28 * H * v * max(u, 0) - stern * .2 * H * v * max(-u, 0)); return b, yy + y, zz
        us = np.linspace(-1, 1, ns); vs = np.linspace(0, 1, nr) ** 1.0
        for sg in (-1, 1): s.loft([[(sg * pt(u, v)[0], pt(u, v)[1], pt(u, v)[2]) for v in vs] for u in us], mat, col, flip=sg > 0)
        if red and s.q < 2:
            for sg in (-1, 1): s.loft([[(sg * (pt(u, v)[0] + .003), pt(u, v)[1], pt(u, v)[2]) for v in (0, .2, .4)] for u in us], 'paint', red, flip=sg > 0)
        dk = [[(-pt(u, .86)[0] * .97, pt(u, .86)[1], pt(u, .86)[2]), (pt(u, .86)[0] * .97, pt(u, .86)[1], pt(u, .86)[2])] for u in us]; s.loft(dk, *deck, flip=True)
        if s.q < 2:
            for sg in (-1, 1): s.tube([(sg * pt(u, 1)[0], pt(u, 1)[1], pt(u, 1)[2]) for u in us], .012 * (L ** .5), gun[0] if gun else mat, gun[1] if gun else col, 5)
            for sg in (-1, 1): s.loft([[(sg * pt(u, v)[0] * .97, pt(u, v)[1], pt(u, v)[2]) for v in (.86, 1)] for u in us], mat, col, flip=sg < 0)
        return lambda u: (pt(u, .86)[1], pt(u, .9)[0], pt(u, .9)[2])
    def sail(s, x, y, z, w, h, col='efe6d2', belly=.12, top=.86, emblem=None):
        s.cloth((x - w/2 * top, y + h, z), (x + w/2 * top, y + h, z), (x + w/2, y, z), (x - w/2, y, z), 'linen', col, 8, 5, (0, 0, belly), .0); s.beam((x - w/2 * top - .03, y + h + .01, z), (x + w/2 * top + .03, y + h + .01, z), .018, None, 'timber', None, 0)
        if emblem and s.q < 2: s.lathe(x, y + h * .45, z + belly * 1.02, [(0, 0), (0, 0)], 'plain') if False else s.cloth((x - w * .09, y + h * .8, z + belly * .7), (x + w * .09, y + h * .8, z + belly * .7), (x + w * .09, y + h * .15, z + belly * .72), (x - w * .09, y + h * .15, z + belly * .72), 'velvet', emblem, 2, 4, (0, 0, belly * .38))
        return s
    def lateen(s, x, y, z, w, h, col='efe6d2', a=0.):
        with s.at(x, y, z, a): s.poly([(-.01, h * .28, -w * .5), (.0, h * 1.02, w * .25), (.06, .02, w * .55)], 'linen', col, two=True); s.beam((-.012, h * .24, -w * .56), (-.0, h * 1.08, w * .30), .016, None, 'timber', None, 0)
        return s
    def shed(s, x, z, w, d, h, roof=('thatch', None), a=0., rh=None, posts=3, col=None, flat=False, back=None, wall=('wattle', None)):
        with s.at(x, 0, z, a):
            for i in range(posts):
                for q in (-1, 1): X = -w/2 + w * i / (posts - 1); s.beam((X, 0, q * d/2), (X, h * (1 if not flat or q > 0 else 1.22), q * d/2), .036, None, 'timber', col)
            [s.beam((-w/2 - .04, h * (1 if not flat or q > 0 else 1.22), q * d/2), (w/2 + .04, h * (1 if not flat or q > 0 else 1.22), q * d/2), .032, None, 'timber', col) for q in (-1, 1)]
            if flat: s.slope((-w/2 - .06, h + .0, d/2 + .08), (w/2 + .06, h + .0, d/2 + .08), (w/2 + .06, h * 1.26, -d/2 - .05), (-w/2 - .06, h * 1.26, -d/2 - .05), roof[0], roof[1], None, 2, .012, under=('boards', '6b5138'))
            else: s.gable(0, h + .01, 0, w, rh or d * .45, d, roof[0], roof[1], wall, .07, False, .02 if roof[0] == 'thatch' else 0, .02 if roof[0] == 'thatch' else .012)
            if back: s.box(0, 0, -d/2, w, h, .04, *back, bev=0)
        return s
    def sawtooth(s, x, y, z, w, d, n, h, wall, roof=('corrug', None)):
        W = w / n
        for i in range(n):
            X = x - w/2 + W * i; pr = [(X, y), (X + W, y), (X, y + h)] ; s.prism([(p[0], p[1]) for p in pr], z - d/2, z + d/2, *wall)
            s.slope((X + W + .01, y - .0, z + d/2 + .02), (X + W + .01, y - .0, z - d/2 - .02), (X, y + h + .01, z - d/2 - .02), (X, y + h + .01, z + d/2 + .02), roof[0], roof[1], 1, 1, .012)
            c = max(2, int(d / .3)); [s.win(X - .002, y + h * .14, z - d/2 + d * (j + .5) / c, d / c * .86, h * .74, -PI/2, 'panemod', 'steel', '3a3f42') for j in range(c)]
        return s
    def stack(s, x, z, r, h, mat='brick', col=None, y=0., band=None, lip=True):
        s.mark('stack', x, y + h + .04, z)
        s.lathe(x, y, z, [(r * 1.5, 0), (r * 1.45, h * .1), (r * 1.12, h * .13), (r * .8, h * .93)] + ([(r * 1.0, h * .95), (r * 1.0, h)] if lip else [(r * .78, h)]) + [(r * .62, h), (r * .62, h - .06)], mat, col, 14)
        if band: [s.lathe(x, y + h * v, z, [(r * (1.12 - .33 * v), 0), (r * (1.12 - .33 * v) , .0), (r * (1.14 - .33 * v), .0), (r * (1.13 - .33 * v), h * .07)], 'paint', band, 14, cap=False) for v in (.7, .84)]
        return s
    def tank(s, x, z, r, h, mat='steel', col=None, y=0., dome=.25, legs=False, bands=True):
        if legs: [s.beam((x + math.cos(a) * r * .8, y, z + math.sin(a) * r * .8), (x + math.cos(a) * r * .8, y + .16, z + math.sin(a) * r * .8), .026, None, 'steel', '6a6f73', 0) for a in (.8, 2.4, 3.9, 5.5)]; y += .14
        s.lathe(x, y, z, [(r, 0), (r, h), (r * .9, h + r * dome * .5), (r * .5, h + r * dome * .9), (0, h + r * dome)], mat, col, 18)
        if bands and s.q == 0: [s.ring(x, y + h * v, z, r + .002, .006, 'steel', None, 18, 0, 4) for v in (.25, .5, .75)]; s.ladder(x, y, z + r + .015, h)
        return s
    def ladder(s, x, y, z, h, w=.05):
        if s.q: return s
        [s.beam((x + q * w/2, y, z), (x + q * w/2, y + h, z), .007, None, 'steel', '55595d', 0) for q in (-1, 1)]; [s.beam((x - w/2, y + i * .05, z), (x + w/2, y + i * .05, z), .005, None, 'steel', '55595d', 0) for i in range(1, int(h / .05))]; return s
    def crop(s, x, z, w, d, kind='wheat', rows=None, gap=.11, a=0.):
        """bancal con surcos y plantas"""
        C = dict(wheat=('thatch', 'd6b04e', .17), green=('hedge', '6f9a3a', .10), cabbage=('hedge', '7fae5a', .07), corn=('hedge', '7a9a3a', .26), cotton=('hedge', '5f7f3a', .13), vine=('hedge', '6a8f3a', .19), wild=('hedge', '7f8f45', .12), rice=('hedge', '9ab84a', .11))[kind]
        with s.at(x, 0, z, a):
            s.box(0, 0, 0, w, .025, d, 'soil', None, bev=0); n = rows or max(2, int(d / gap)); 
            for i in range(n):
                Z = -d/2 + d * (i + .5) / n
                if s.q == 2: s.box(0, .02, Z, w * .96, C[2] * .8, d / n * .6, C[0], C[1], bev=0); continue
                s.prism([(Z - d / n * .4, .0), (Z + d / n * .4, .0), (Z, .045)], -w/2 + .01, w/2 - .01, 'soil', None) if False else s.beam((-w/2 + .02, .025, Z), (w/2 - .02, .025, Z), d / n * .55, .035, 'soil', None, 0)
                m = int(w / (.05 if kind in ('wheat', 'rice') else .1)) // (1 + s.q); 
                for j in range(m):
                    X = -w/2 + w * (j + .5) / m + s.ran(-.012, .012); h = C[2] * s.ran(.82, 1.15); t = s.ran(.86, 1.14)
                    if kind in ('cabbage', 'cotton', 'wild'): s.lathe(X, .03, Z, [(h * .2, 0), (h * .5, h * .35), (h * .36, h * .75), (0, h)], C[0], C[1], 6, wob=h * .08, cap=False, flag=.1); kind == 'cotton' and s.q == 0 and [s.ball(X + s.ran(-.03, .03), .03 + h * s.ran(.5, .95), Z + s.ran(-.03, .03), .013, 'linen', 'f4f0e4', 4) for _ in range(3)]
                    elif kind == 'vine': s.lathe(X, .0, Z, [(.012, 0), (.012, h * .5)], 'timber', None, 4, cap=False); s.rock(X, h * .4, Z, .11, h * .7, .075, C[0], C[1], n=1, rough=.3, flat=False)
                    else:
                        for q in range(3): b = q * 2.1 + j; r = h * .16; s.poly([(X + math.cos(b) * .008, .03, Z + math.sin(b) * .008), (X - math.cos(b) * .008, .03, Z - math.sin(b) * .008), (X + math.cos(b + 1) * r, h, Z + math.sin(b + 1) * r)], C[0], C[1], two=True, flag=.0 if False else .3)
        return s
    def gear(s, x, y, z, r, a=0., mat='rivet', col=None, t=.04, n=12):
        with s.at(x, y, z, a, rx=PI/2): s.cyl(0, -t/2, 0, r * .86, r * .86, t, mat, col, 18); [s.box(math.cos(i * TAU / n) * r * .92, -t/2, math.sin(i * TAU / n) * r * .92, r * .16, t, r * .22, mat, col, -i * TAU / n, 0) for i in range(n)] if s.q == 0 else None; s.cyl(0, -t * .8, 0, r * .16, r * .16, t * 1.6, 'steel', None, 8)
        return s
    def crane(s, x, z, h=1.2, a=0., col='d9a12e', reach=.8):
        with s.at(x, 0, z, a): s.truss((0, 0, 0), (0, h, 0), .07, max(4, int(h / .12)), .009, 'paint', col); s.truss((0, h, -.22), (0, h, reach), .05, max(4, int(reach / .1)), .008, 'paint', col); s.box(0, h - .05, .04, .07, .07, .07, 'paint', col, bev=.004); s.box(0, h - .06, -.2, .08, .09, .08, 'concrete', None, bev=0); s.beam((0, h, reach * .8), (0, h * .45, reach * .8), .005, None, 'steel', '33373a', 0); s.box(0, h * .4, reach * .8, .07, .05, .07, 'paint', '33373a', bev=0)
        return s
    def woodcrane(s, x, z, h=.8, a=0.):
        with s.at(x, 0, z, a): s.beam((0, 0, 0), (0, h, 0), .06, None, 'timber', None); s.beam((0, h * .95, -.12), (0, h * 1.15, .45), .045, None, 'timber', None); s.beam((0, h * .45, 0), (0, h * 1.03, .22), .035, None, 'timber', None); s.beam((0, h * 1.14, .43), (0, h * .4, .43), .006, None, 'linen', '8a7a5a', 0); s.crate(0, .43, .1, h * .3); s.wheel(.05, h * .3, 0, .13, PI/2)
        return s
    def container(s, x, z, y=0., a=0., col=None):
        with s.at(x, y, z, a): s.box(0, 0, 0, .14, .14, .38, 'corrug', col or s.pick(['b0442f', '2f6a8a', '3f7a4a', 'c98a2e', '7a7f84', '8a3a5a']), bev=.003)
        return s
    def pipes(s, pts, r=.02, n=1, mat='steel', col=None, gap=.055):
        for i in range(n): s.tube([(p[0], p[1] + i * gap, p[2]) for p in pts], r, mat, col, 7)
        return s
    def pylon(s, x, z, h=1.1, a=0.):
        with s.at(x, 0, z, a): s.truss((0, 0, 0), (0, h, 0), .09, 6, .008, 'steel', '8a8f93'); [s.beam((-.22 * k, h * y, 0), (.22 * k, h * y, 0), .014, None, 'steel', '8a8f93', 0) for y, k in ((.98, .7), (.82, 1))]; [s.lathe(q * .2 * k, h * y - .07, 0, [(.012, 0), (.014, .02), (.01, .03), (.014, .045), (.006, .07)], 'plain', '6a4a3a', 6) for y, k in ((.98, .7), (.82, 1)) for q in (-1, 1)]
        return s
    def rail(s, a, b, col=None):
        a, b = A(a[0], 0, a[1]), A(b[0], 0, b[1]); d = unit(b - a); p = A(-d[2], 0, d[0]) * .05; L = np.linalg.norm(b - a); n = int(L / .07)
        if s.q == 0: [s.beam(a + d * (i + .5) * .07 - p * 1.6 + A(0, .008, 0), a + d * (i + .5) * .07 + p * 1.6 + A(0, .008, 0), .025, .014, 'timber', '4a3a2c', 0) for i in range(n)]
        [s.beam(a + p * q + A(0, .024, 0), b + p * q + A(0, .024, 0), .01, .016, 'steel', '7a7470', 0) for q in (-1, 1)]; return s
    def robot(s, x, z, h=.32, a=0., col='d8dee4', eye='43d0e8'):
        with s.at(x, 0, z, a, h):
            [s.lathe(q * .09, 0, 0, [(.05, 0), (.035, .06), (.04, .2), (.05, .24), (.045, .44)], 'hull', col, 8) for q in (-1, 1)]; s.lathe(0, .42, 0, [(.09, 0), (.12, .08), (.17, .3), (.12, .37), (.04, .39)], 'hull', col, 12, ell=.68); s.ball(0, .88, 0, .075, 'hull', col, 10, 1.15); s.box(0, .87, .055, .1, .025, .04, 'neon', eye, bev=0); s.box(0, .64, .1, .05, .05, .02, 'neon', eye, bev=0)
            [s.beam((q * .19, .74, 0), (q * .23, .52, .02), .06, None, 'tech', None, 0) or s.beam((q * .23, .52, .02), (q * .21, .34, .1), .05, None, 'hull', col, 0) for q in (-1, 1)]
        return s
    def tentmil(s, x, z, w=.34, d=.4, h=.24, col='d8cba8', a=0.):
        with s.at(x, 0, z, a): [s.cloth((-w/2 * q, 0, -d/2), (-w/2 * q, 0, d/2), (0, h, d/2), (0, h, -d/2), 'linen', col, 4, 3, (0, -.012, 0)) for q in (-1, 1)]; s.poly([(-w/2, 0, -d/2), (w/2, 0, -d/2), (0, h, -d/2)], 'linen', dark(col, .9), two=True); s.poly([(-w/2, 0, d/2), (-.03, 0, d/2 + .01), (0, h, d/2)], 'linen', dark(col, .95), two=True); s.poly([(-.03, 0, d/2 - .02), (w/2, 0, d/2 - .02), (0, h * .98, d/2 - .02)], 'plain', '2a231c'); s.beam((0, 0, d/2 + .02), (0, h * 1.12, d/2 + .02), .014, None, 'timber', None, 0)
        return s
    def rack(s, x, z, a=0., kind='spear', w=.36):
        with s.at(x, 0, z, a):
            [s.beam((q * w/2, 0, 0), (q * w/2, .2, 0), .022, None, 'timber', None, 0) for q in (-1, 1)]; s.beam((-w/2, .19, 0), (w/2, .19, 0), .02, None, 'timber', None, 0)
            for i in range(6): X = -w * .4 + w * .8 * i / 5; (s.beam((X, 0, .06), (X, .42, -.03), .01, None, 'timber', None, 0), s.lathe(X, .41, -.032, [(.012, 0), (.014, .02), (0, .06)], 'steel' if kind != 'stone' else 'rock', None, 5, cap=False)) if kind in ('spear', 'stone') else s.beam((X, 0, .05), (X, .26, -.01), .014, .02, 'timber' if kind == 'gun' else 'steel', '4a3324' if kind == 'gun' else None, 0)
        return s
    def shield(s, x, y, z, r=.07, a=0., col='8f2f3a', rect=False):
        with s.at(x, y, z, a, rx=PI/2 - .1):
            if rect: s.box(0, 0, 0, r * 1.5, .012, r * 2.4, 'velvet', col, bev=.004)
            else: s.lathe(0, 0, 0, [(r, 0), (r * .96, .012), (r * .3, .02)], 'velvet', col, 14); s.ring(0, .008, 0, r, .006, 'bronze', None, 14, 0, 4)
            s.lathe(0, .012, 0, [(r * .28, 0), (r * .2, .02), (0, .026)], 'bronze', None, 8)
        return s
    def target(s, x, z, a=0.):
        with s.at(x, 0, z, a): [s.beam((q * .07, 0, -.05), (0, .3, 0), .018, None, 'timber', None, 0) for q in (-1, 1)]; s.at(0, .2, .02, rx=PI/2 - .12); s.lathe(0, 0, 0, [(.11, 0), (.11, .02), (0, .022)], 'thatch', 'd6b04e', 14); [s.lathe(0, .022 + i * .001, 0, [(r, 0), (0, .0005)], 'paint', c, 14, cap=False) for i, (r, c) in enumerate(((.085, 'e8e2d0'), (.055, 'b03a2e'), (.025, 'e8c84a')))]; s.M = s.st.pop()
        return s
    def cannon(s, x, z, a=0., k=1., mat='bronze', col=None):
        with s.at(x, 0, z, a, k):
            s.at(0, .1, -.08, rx=PI/2 - .1); s.lathe(0, 0, 0, [(.0, -.03), (.022, -.02), (.018, 0), (.045, .01), (.043, .1), (.034, .12), (.03, .3), (.038, .31), (.036, .34), (.018, .34), (.018, .3)], mat, col, 12); s.M = s.st.pop()
            [s.wheel(q * .065, .07, .0, .07, PI/2) for q in (-1, 1)]; [s.beam((q * .03, .08, .02), (q * .025, .015, -.26), .022, None, 'timber', None, 0) for q in (-1, 1)]
        return s
    def tankv(s, x, z, a=0., col='5a6a3a', k=1.):
        with s.at(x, 0, z, a, k):
            s.prism([(-.24, .06), (.2, .06), (.27, .11), (.2, .15), (-.24, .15)], -.13, .13, 'rivet', col) if False else None
            s.at(0, 0, 0, -PI/2); s.prism([(-.25, .05), (.2, .05), (.28, .11), (.18, .155), (-.25, .155)], -.085, .085, 'rivet', col); [s.prism([(-.27, .04), (-.2, .0), (.2, .0), (.29, .05), (.26, .1), (-.26, .1)], q * .11 - .03, q * .11 + .03, 'corrug', '3a3c38') for q in (-1, 1)]; [s.box(0, .1, q * .115, .5, .02, .075, 'rivet', col, bev=.003) for q in (-1, 1)]; s.M = s.st.pop()
            s.lathe(0, .15, -.03, [(.105, 0), (.1, .05), (.06, .075), (0, .078)], 'rivet', col, 12, ell=1.15); s.at(0, .185, .06, rx=PI/2 - .04); s.lathe(0, 0, 0, [(.02, 0), (.014, .08), (.013, .34), (.018, .345), (.018, .38), (.008, .38)], 'steel', dark(col, .8), 8); s.M = s.st.pop(); s.lathe(.035, .22, -.06, [(.03, 0), (.028, .015), (0, .018)], 'rivet', col, 9)
            if s.q == 0: [s.at(sx * .143, .045, zz, rz=PI/2).cyl(0, -.004, 0, .032, .032, .008, 'rivet', dark(col, .85), 9) or setattr(s, 'M', s.st.pop()) for sx in (-1, 1) for zz in (-.18, -.09, 0, .09, .18)]
        return s
    def plane(s, x, y, z, a=0., col='8f9a94', k=1., e=8):
        with s.at(x, y, z, a, k):
            s.at(0, .07, -.32, rx=PI/2); s.lathe(0, 0, 0, [(.02, 0), (.035, .05), (.045, .25), (.04, .45), (.012, .62), (0, .66)], 'hull' if e > 8 else 'paint', col, 10, ell=.85); s.M = s.st.pop()
            for q in (-1, 1): s.at(0, .065, 0); W = [(q * .03, .08), (q * .34, -.12), (q * .34, -.19), (q * .03, -.16)]; [s.poly([(p[0], .004 * r, p[1]) for p in (W if (r > 0) == (q < 0) else W[::-1])], 'hull' if e > 8 else 'paint', col) for r in (-1, 1)]; [s.poly([(q * .02, .004 * r, -.24), (q * .13, .004 * r, -.32), (q * .13, .004 * r, -.35), (q * .02, .004 * r, -.32)][::(1 if (r > 0) == (q < 0) else -1)], 'hull' if e > 8 else 'paint', col) for r in (-1, 1)]; s.M = s.st.pop()
            s.poly([(0, .1, -.2), (0, .22, -.33), (0, .1, -.32)], 'hull' if e > 8 else 'paint', col, two=True); s.at(0, .105, .12); s.ball(0, 0, 0, .03, 'curtain', '26323a', 8, .7); s.M = s.st.pop(); [s.lathe(q * .05, 0, zz, [(.018, 0), (.018, .012), (.006, .02), (.006, .06)], 'plain', '1d1d1f', 6) for q, zz in ((-1, -.05), (1, -.05), (0, .2))] if y < .05 else None
        return s
def _fw(Pt, F, N):
    n = np.cross(Pt[F[:, 1]] - Pt[F[:, 0]], Pt[F[:, 2]] - Pt[F[:, 0]]); f = (n * N[F].mean(1)).sum(-1) > 0; F = F.copy(); F[f] = F[f][:, [0, 2, 1]]; return F
