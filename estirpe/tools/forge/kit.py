"""Piezas de arquitectura y atrezo que usan los edificios. Frente = +z. Una persona mide ~0.30."""
from mesh import *
PI = math.pi
class K(B):
    # ------------------------------------------------ huecos
    def win(s, x, y, z, w, h, a=0., kind='panewood', fr='timber', fc=None, sill=None, shut=None, lintel=None, arch=False, box=False, prot=.02):
        """ventana sobre un muro cuyo exterior mira al angulo a (0 = +z)"""
        with s.at(x, y, z, a):
            f = -(.05 + .95 * s.ran()); e = .004
            if arch and s.q < 2:
                n = 8 if s.q == 0 else 5; t = np.linspace(0, PI, n + 1); pts = [(-w/2, 0), (w/2, 0)] + [(math.cos(q) * w/2, h - w/2 + math.sin(q) * w/2) for q in t]
                s.poly([(p[0], p[1], e) for p in pts], kind, None, uv=[(.5 + p[0] / w, 1 - p[1] / h) for p in pts], flag=f)
                if s.q == 0 and fr:
                    pa = [(math.cos(q) * (w/2 + .012), h - w/2 + math.sin(q) * (w/2 + .012), e) for q in t]; s.tube(pa, .014, fr, fc, 5); s.beam((-w/2 - .012, 0, e), (-w/2 - .012, h - w/2, e), .026, prot, fr, fc, 0); s.beam((w/2 + .012, 0, e), (w/2 + .012, h - w/2, e), .026, prot, fr, fc, 0)
            else:
                s.poly([(-w/2, 0, e), (w/2, 0, e), (w/2, h, e), (-w/2, h, e)], kind, None, uv=[(0, 1), (1, 1), (1, 0), (0, 0)], flag=f)
                if s.q == 0 and fr:
                    b = .022
                    for q in (-1, 1): s.box(q * (w/2 + b/2), -b, 0, b, h + 2*b, prot * 2, fr, fc, bev=0)
                    s.box(0, h, 0, w, b, prot * 2, fr, fc, bev=0); s.box(0, -b, 0, w, b, prot * 2, fr, fc, bev=0)
            if s.q == 0:
                if sill: s.box(0, -.035, .01, w + .08, .022, .07, *sill, bev=0)
                if lintel: s.box(0, h + (.02 if not arch else .03), .006, w + .09, .035, .05, *lintel, bev=0)
                if box: s.box(0, -.03, .035, w, .035, .05, 'timber', None, bev=0); s.box(0, .0, .035, w * .94, .03, .045, 'hedge', s.pick(['b0506a', '8fae4a', 'c96a4a']), bev=0)
            if shut and s.q < 2:
                for q in (-1, 1):
                    with s.at(q * (w/2 + .012), 0, .012, -q * .22): s.box(q * w * .25, 0, 0, w * .5, h, .014, 'planks', shut, bev=0)
        return s
    def door(s, x, y, z, w=.17, h=.34, a=0., mat='boards', col='5b4030', fr='timber', fc=None, arch=False, step=None, double=False):
        with s.at(x, y, z, a):
            if arch and s.q < 2:
                t = np.linspace(0, PI, 9 if s.q == 0 else 5); s.poly([(-w/2, 0, .006), (w/2, 0, .006)] + [(math.cos(q) * w/2, h - w/2 + math.sin(q) * w/2, .006) for q in t], mat, col)
                if s.q == 0:
                    for q in (-1, 1): s.box(q * (w/2 + .02), 0, 0, .04, h - w/2, .05, fr, fc, bev=.005)
                    s.tube([(math.cos(q) * (w/2 + .02), h - w/2 + math.sin(q) * (w/2 + .02), .004) for q in t], .022, fr, fc, 6)
            else:
                s.box(0, 0, 0, w, h, .02, mat, col, bev=0)
                if s.q == 0:
                    for q in (-1, 1): s.box(q * (w/2 + .015), 0, 0, .03, h + .03, .045, fr, fc, bev=0)
                    s.box(0, h, 0, w, .03, .045, fr, fc, bev=0)
            if s.q == 0:
                if double: s.box(0, 0, .008, .008, h - (w/2 if arch else 0), .012, 'plain', '2a2018', bev=0)
                s.ball(w * .3, h * .45, .02, .011, 'bronze', None, 5)
            if step: s.box(0, -.0, .05, w + .12, .03, .12, *step, bev=.006); s.box(0, -.0, .09, w + .18, .016, .16, *step, bev=.004)
        return s
    # ------------------------------------------------ cubiertas
    def gable(s, x, y, z, w, h, d, mat, col=None, wall=None, over=.07, turn=False, sag=0., t=.012, rows=None, ridge=True, barge=('timber', None), segs=None, curl=0., raft=True, jit=.18):
        with s.at(x, y, z, PI/2 if turn else 0):
            if turn: w, d = d, w
            W = w/2 + over; D = d/2 + over; dy = -h * over / (d/2); sg = segs or (4 if sag or curl else 1)
            for q in (1, -1): s.slope((-W, dy, q * D), (W, dy, q * D), (W, h, 0), (-W, h, 0), mat, col, rows, sg, t, sag, jit, curl, under=('boards', '6b5138'))
            if wall:
                for q in (-1, 1): s.prism([(-d/2, 0), (d/2, 0), (0, h * .97)], -.02, .02, *wall) if False else s._tri(q * (w/2 - .004), d, h * .985, q, wall)
            if ridge:
                if mat in ('thatch',): s.tube([(-W * .99 + 2 * W * .99 * i / 5, h - .0 - sag * (1 - (2 * i / 5 - 1) ** 2), 0) for i in range(6)], .045, mat, col, 7)
                elif s.q < 2: s.tube([(-W + 2 * W * i / 5, h + .004 - sag * (1 - (2 * i / 5 - 1) ** 2), 0) for i in range(6)] if sag else [(-W, h + .004, 0), (W, h + .004, 0)], .022, mat if mat not in ('copper', 'zinc') else mat, col, 6)
            if barge and s.q == 0:
                for q in (-1, 1):
                    for k in (-1, 1): s.beam((q * (W - .008), dy - .012, k * D), (q * (W - .008), h - .008, 0), .018, .045, *barge)
            if raft and s.q == 0 and mat not in ('copper', 'zinc', 'thatch'):
                for q in (-1, 1):
                    n = max(3, int(w / .2))
                    for i in range(n): X = -w/2 + w * (i + .5) / n; s.beam((X, dy * .2 - .03, q * (d/2 - .02)), (X, dy - .03, q * (D - .012)), .022, .03, 'timber', None, 0)
        return s
    def _tri(s, x, d, h, q, wall):
        P = [(x, 0, -d/2), (x, 0, d/2), (x, h, 0)]; s.poly(P if q < 0 else [P[1], P[0], P[2]], *wall); s.poly(P if q > 0 else [P[1], P[0], P[2]], *wall); return s
    def hip(s, x, y, z, w, h, d, mat, col=None, over=.07, t=.012, rows=None, curl=0., ridge=None, tip=None, sag=0.):
        """cuatro aguas; ridge = largo de cumbrera (por defecto w - d); curl > 0 levanta aleros a la manera asiatica"""
        r = max(w - d, 0) if ridge is None else ridge; k = over / (min(w, d) / 2); W, D, dy = w/2 + over, d/2 + over, -h * k * (0 if curl else 1); sg = 8 if curl else 1
        with s.at(x, y, z):
            a, b = (-r/2, h, 0), (r/2, h, 0)
            for q in (1, -1): s.slope((-W, dy, q * D), (W, dy, q * D), b, a, mat, col, rows, sg, t, 0, .12, curl, under=('boards', '6b5138'))
            for q, c in ((1, b), (-1, a)): s.slope((q * W, dy, -D), (q * W, dy, D), c, c, mat, col, rows, sg, t, 0, .12, curl, under=('boards', '6b5138'))
            if s.q < 2:
                for sx in (-1, 1):
                    for sz in (-1, 1):
                        e = (sx * r/2, h + .004, 0); f = (sx * W, dy + .008, sz * D); s.tube([tuple(A(*f) * (1 - v) + A(*e) * v + A(0, curl * ((1 - v) ** 2.2 - .55 * v * (1 - v)), 0)) for v in ((0, .15, .35, .6, 1) if curl else (0, 1))], .016, mat, col, 5)
                if r > .02: s.tube([(-r/2, h + .006, 0), (r/2, h + .006, 0)], .022, mat, col, 6)
            if tip and s.q < 2: s.lathe(0, h, 0, [(.03, 0), (.045, .03), (.02, .06), (.03, .09), (.0, .16)], *tip, n=8)
        return s
    def conecap(s, x, y, z, r, h, mat, col=None, n=16, flare=.12, rows=None, t=.01):
        """cono con hiladas"""
        m = rows or max(3, round(h / .085)); m = m if s.q == 0 else (2 if s.q == 1 else 1); pr = []
        for i in range(m): a, b = i / m, (i + 1) / m; f = lambda v: r * (1 - v) * (1 + flare * (1 - v) ** 3 - flare * .3 * math.sin(v * PI)); pr += [(f(a) + (t if m > 1 else 0), h * a), (max(f(b), 0) + (.0015 if i < m - 1 else 0), h * b)]
        return s.lathe(x, y, z, pr, mat, col, n, smooth=False if False else True, cap=False)
    def chimney(s, x, y, z, h, mat='brick', col=None, w=.11, d=None, pots=1):
        s.mark('smoke', x, y + h + .04, z)
        d = d or w; s.box(x, y, z, w, h, d, mat, col); s.box(x, y + h, z, w + .035, .025, d + .035, mat, col, bev=.004); s.box(x, y + h + .025, z, w * .8, .012, d * .8, 'plain', '2b2623', bev=0)
        for i in range(pots): s.lathe(x + (i - (pots - 1) / 2) * w * .5, y + h + .03, z, [(.022, 0), (.018, .05), (.023, .055), (.023, .07), (.014, .07)], 'tileflat', '9a5a45', 7)
        return s
    def dormer(s, x, y, z, w, h, d, mat, col, wall, a=0., kind='panewood', fc=None):
        with s.at(x, y, z, a):
            s.box(0, 0, -d/2, w, h, d, *wall, bev=0); s.gable(0, h, -d/2, w, w * .45, d, mat, col, wall, .025, True, rows=2, raft=False, barge=None); s.win(0, h * .18, .0, w * .62, h * .7, 0, kind, 'timber', fc)
        return s
    # ------------------------------------------------ piedra y ordenes clasicos
    def column(s, x, y, z, h, r=.045, mat='marble', col=None, order='ionic', n=14):
        if s.q == 2: return s.cyl(x, y, z, r, r * .9, h, mat, col, 5, False)
        b = r * 1.5; s.box(x, y, z, b * 2, r * .45, b * 2, mat, col, bev=.003); ch = r * 1.5
        s.lathe(x, y + r * .45, z, [(r * 1.4, 0), (r * 1.42, r * .25), (r * 1.15, r * .45), (r * 1.2, r * .65), (r, r * .8), (r * .98, h * .35), (r * .84, h - ch - r * .45)] + ([(r * .95, h - ch - r * .4), (r * .86, h - ch - r * .3), (r * 1.35, h - r * .95)] if order != 'corinth' else [(r * .95, h - ch - r * .4), (r * .82, h - ch - r * .3), (r * 1.1, h - ch * .8), (r * .95, h - ch * .78), (r * 1.25, h - ch * .5), (r * 1.1, h - ch * .47), (r * 1.55, h - r * .95)]), mat, col, n)
        s.box(x, y + h - r * .5, z, r * 3, r * .5, r * 3, mat, col, bev=.003)
        if order == 'ionic' and s.q == 0:
            for q in (-1, 1): s.at(x + q * r * 1.15, y + h - r * .95, z - r * 1.2, rx=PI/2).cyl(0, 0, 0, r * .42, r * .42, r * 2.4, mat, col, 8); s.M = s.st.pop()
        return s
    def colonnade(s, a, b, n, y, h, r=.045, **k):
        for i in range(n): t = i / max(n - 1, 1); s.column(a[0] + (b[0] - a[0]) * t, y, a[1] + (b[1] - a[1]) * t, h, r, **k)
        return s
    def cornice(s, x, y, z, w, d, mat='marble', col=None, p=.05, h=.07):
        for i, (o, t) in enumerate(((.35, .3), (.7, .3), (1, .4))): s.box(x, y + h * sum((.3, .3, .4)[:i]), z, w + 2 * p * o, h * t, d + 2 * p * o, mat, col, bev=.003)
        if s.q == 0:
            n = int(w / .09); m = int(d / .09)
            for i in range(n):
                for q in (-1, 1): s.box(x - w/2 + w * (i + .5) / n, y + h * .32, z + q * (d/2 + p * .55), .03, h * .26, p * .5, mat, col, bev=0)
            for i in range(m):
                for q in (-1, 1): s.box(x + q * (w/2 + p * .55), y + h * .32, z - d/2 + d * (i + .5) / m, p * .5, h * .26, .03, mat, col, bev=0)
        return s
    def pediment(s, x, y, z, w, h, d, mat='marble', col=None, roof=('tileround', None), fill=('relief', None)):
        """fronton: triangulo con molduras y tejado; frente +z"""
        s.gable(x, y, z, w, h, d, roof[0], roof[1], fill, .05, True, barge=(mat, col), raft=False)
        if s.q < 2:
            for q in (-1, 1): s.beam((x + q * (w/2 + .05), y - .01, z + d/2 + .05), (x, y + h - .0, z + d/2 + .05), .05, .055, mat, col)
        return s
    def steps(s, x, y, z, w, h, d, n=5, mat='ashlar', col=None, sides=False):
        """escalinata que baja hacia +z desde el borde z"""
        if s.q == 2: n = 2
        for i in range(n): s.box(x, y, z + d * (i + .5) / n, w + (2 * d * (i + 1) / n if sides else 0), h * (1 - i / n), d / n + .002, mat, col, bev=.004)
        return s
    def battlement(s, x, y, z, w, d, mat, col=None, m=.09, h=.09, th=.05, sides='nsew'):
        for ax, L, o in ((0, w, d), (1, d, w)):
            n = max(2, int(L / (m * 1.75)))
            for q, nm in ((1, 's' if ax == 0 else 'e'), (-1, 'n' if ax == 0 else 'w')):
                if nm not in sides: continue
                for i in range(n):
                    t = -L/2 + L * (i + .5) / n; p = (t, q * (o/2 - th/2)) if ax == 0 else (q * (o/2 - th/2), t); ww = (L / n * .58, th) if ax == 0 else (th, L / n * .58); s.box(x + p[0], y, z + p[1], ww[0], h, ww[1], mat, col, bev=.005)
                p = (0, q * (o/2 - th/2)) if ax == 0 else (q * (o/2 - th/2), 0); s.box(x + p[0], y - .001, z + p[1], L if ax == 0 else th, h * .42, th if ax == 0 else L, mat, col, bev=.004)
        return s
    def tower(s, x, z, r, h, mat, col=None, cap=None, y=0., n=18, slits=True, corb=True, ch=None, flag=None):
        s.lathe(x, y, z, [(r * 1.14, 0), (r * 1.02, h * .12), (r, h * .16), (r * .98, h * .84)] + ([(r * 1.16, h * .92), (r * 1.18, h * .92), (r * 1.18, h)] if corb else [(r * .98, h)]), mat, col, n); R = r * (1.18 if corb else .98)
        if corb and s.q == 0:
            for i in range(12): a = i * TAU / 12; s.box(x + math.cos(a) * r * 1.06, y + h * .85, z + math.sin(a) * r * 1.06, .035, h * .07, .05, mat, col, -a + PI/2, 0)
        m = 9 if s.q == 0 else 6
        for i in range(m): a = i * TAU / m; s.box(x + math.cos(a) * (R - .022), y + h, z + math.sin(a) * (R - .022), TAU * R / m * .56, .085, .045, mat, col, -a + PI/2, .004)
        if cap: s.lathe(x, y + h * .99, z, [(R * .8, 0), (R * .8, .11)], mat, col, n); s.conecap(x, y + h + .09, z, R * 1.02, ch or r * 2.3, cap[0], cap[1], n); s.lathe(x, y + h + .08 + (ch or r * 2.3), z, [(.02, 0), (.028, .03), (.008, .06), (.005, .16), (0, .17)], 'gold', None, 6)
        if slits and s.q == 0:
            for i in range(4): a = i * PI/2 + .4; s.box(x + math.cos(a) * r * .99, y + h * (.35 + .12 * (i % 2)), z + math.sin(a) * r * .99, .02, .1, .02, 'plain', '1c1714', -a + PI/2, 0)
        if flag: s.pennant(x, y + h + .1 + (ch or r * 2.3 if cap else 0), z, flag)
        return s
    def arch(s, x, y, z, w, h, d, t, mat, col=None, a=0., n=9):
        """arco exento: dos pilares y dovelas"""
        with s.at(x, y, z, a):
            r = w/2; H = h - r
            for q in (-1, 1): s.box(q * (r + t/2), 0, 0, t, H, d, mat, col, bev=.006)
            n = n if s.q == 0 else 5
            for i in range(n):
                a0, a1 = PI * i / n, PI * (i + 1) / n; g = .015 if s.q == 0 else 0; a0 += g; a1 -= g; p = [(math.cos(q) * R, H + math.sin(q) * R) for q, R in ((a0, r), (a0, r + t), (a1, r + t), (a1, r))]; s.prism(p, -d/2 * (1.06 if i == n // 2 else 1), d/2 * (1.06 if i == n // 2 else 1), mat, col, tint=.93 + .14 * ((i * 7) % 3) / 2)
        return s
    def niche(s, x, y, z, w, h, a=0., col='2a241f', fr=('ashlar', None)):
        with s.at(x, y, z, a):
            t = np.linspace(0, PI, 7); s.poly([(-w/2, 0, .004), (w/2, 0, .004)] + [(math.cos(q) * w/2, h - w/2 + math.sin(q) * w/2, .004) for q in t], 'plain', col)
            if s.q == 0:
                s.tube([(math.cos(q) * (w/2 + .012), h - w/2 + math.sin(q) * (w/2 + .012), .004) for q in t], .016, *fr, n=5)
                for q in (-1, 1): s.box(q * (w/2 + .012), 0, 0, .03, h - w/2, .03, *fr, bev=0)
        return s
    # ------------------------------------------------ atrezo
    def fire(s, x, z, k=1., y=0., stones=True):
        s.mark('fire', x, y + .1 * k, z)
        if stones:
            for i in range(8): a = i * TAU / 8; s.rock(x + math.cos(a) * .13 * k, y, z + math.sin(a) * .13 * k, .075 * k, .06 * k, .07 * k, 'rock', None, n=0)
        for i in range(4): a = i * .8; s.beam((x - math.cos(a) * .1 * k, y + .015, z - math.sin(a) * .1 * k), (x + math.cos(a) * .02 * k, y + .10 * k, z + math.sin(a) * .02 * k), .026 * k, None, 'timber', '4a3222', 0)
        s.lathe(x, y + .02, z, [(.075 * k, 0), (.085 * k, .05 * k), (.045 * k, .15 * k), (0, .27 * k)], 'neon', 'ff7a1c', 6, wob=.16, cap=False, flag=.5); s.lathe(x + .015 * k, y + .02, z + .01, [(.045 * k, 0), (.05 * k, .04 * k), (0, .18 * k)], 'neon', 'ffd05a', 5, cap=False, flag=.4); return s
    def torch(s, x, y, z, h=.4): s.mark('torch', x, y + h + .05, z); s.beam((x, y, z), (x, y + h, z), .02, None, 'timber', None, 0); s.lathe(x, y + h, z, [(.014, -.02), (.03, .02), (.026, .05), (0, .12)], 'neon', 'ff8a2c', 6, cap=False); return s
    def pole_flag(s, x, z, h=1.3, col='8f2f3a', w=.34, hh=.22, y=0., mat='timber'):
        s.lathe(x, y, z, [(.022, 0), (.014, h)], mat, None, 6); s.ball(x, y + h + .015, z, .024, 'gold', None, 7); s.cloth((x + .015, y + h - .02, z), (x + w, y + h - .03, z), (x + w * .96, y + h - hh - .02, z), (x + .015, y + h - hh, z), 'linen', col, 6, 3, (0, 0, .03), 1.); return s
    def pennant(s, x, y, z, col='8f2f3a'): s.lathe(x, y, z, [(.008, 0), (.006, .3)], 'timber', None, 4); s.cloth((x, y + .29, z), (x + .24, y + .25, z), (x + .24, y + .23, z), (x, y + .16, z), 'linen', col, 5, 2, (0, 0, .02), 1.); return s
    def hanging(s, x, y, z, w, h, col, a=0., trim=None):
        """estandarte colgado de una pared"""
        with s.at(x, y, z, a):
            s.beam((-w/2 - .03, 0, .02), (w/2 + .03, 0, .02), .014, None, 'gold', None, 0); s.poly([(-w/2, 0, .024), (w/2, 0, .024), (w/2, -h * .85, .03), (0, -h, .032), (-w/2, -h * .85, .03)], 'velvet', col, two=True)
            if trim and s.q == 0: s.poly([(-w * .22, -h * .3, .033), (0, -h * .18, .033), (w * .22, -h * .3, .033), (0, -h * .56, .034)], 'gold', trim)
        return s
    def barrel(s, x, z, r=.055, h=.13, y=0., col=None):
        s.lathe(x, y, z, [(r * .82, 0), (r, h * .35), (r, h * .65), (r * .82, h), (r * .72, h), (r * .72, h * .95)], 'boards', col or '7d5a3a', 9)
        if s.q == 0:
            for t in (.2, .8): s.lathe(x, y + h * t - .008, z, [(r * .955, 0), (r * .955, .014)], 'rivet', '55504a', 9, cap=False)
        return s
    def crate(s, x, z, w=.13, y=0., a=0., col=None, mat='planks'):
        with s.at(x, y, z, a):
            s.box(0, 0, 0, w, w * .9, w, mat, col, bev=0)
            if s.q == 0:
                for q in (-1, 1):
                    for r in (-1, 1): s.box(q * w/2, 0, r * w/2, .016, w * .92, .016, 'timber', None, bev=0)
        return s
    def sack(s, x, z, r=.06, y=0., col='c9b48a'): return s.lathe(x, y, z, [(r * .7, 0), (r, r * .5), (r * .9, r * 1.1), (r * .4, r * 1.6), (r * .22, r * 1.75), (r * .34, r * 2)], 'linen', col, 8, ell=.85)
    def pot(s, x, z, h=.12, y=0., col='a8633f', mat='tileflat', slim=False):
        r = h * (.3 if slim else .42); return s.lathe(x, y, z, [(r * .45, 0), (r * .95, h * .35), (r, h * .55), (r * .55, h * .82), (r * .42, h * .9), (r * .6, h), (r * .4, h * .97)], mat if mat != 'tileflat' else 'plain', col, 10)
    def basket(s, x, z, r=.06, h=.07, y=0., fill='c98a3c'): s.lathe(x, y, z, [(r * .75, 0), (r, h), (r * .85, h), (r * .85, h * .85)], 'wattle', None, 9); s.lathe(x, y + h * .8, z, [(r * .85, 0), (r * .5, h * .4), (0, h * .5)], 'coal', fill, 8, cap=False); return s
    def logpile(s, x, z, n=4, L=.5, r=.042, a=0., y=0.):
        with s.at(x, y, z, a):
            for j in range(n if s.q < 2 else 2):
                for i in range(n - j): X = (i - (n - j - 1) / 2) * r * 2.02; s.at(X, r + j * r * 1.74, -L/2 + s.ran(-.02, .02), rx=PI/2); s.cyl(0, 0, 0, r, r, L, 'bark', None, 8, False); s.lathe(0, L, 0, [(r, 0), (0, .001)], 'timber', 'c49a68', 8, cap=False); s.lathe(0, 0, 0, [(r, 0), (0, -.001)], 'timber', 'c49a68', 8, cap=False); s.M = s.st.pop()
        return s
    def hay(s, x, z, r=.16, h=.24): s.lathe(x, 0, z, [(r * .9, 0), (r * 1.06, h * .25), (r * .8, h * .65), (r * .3, h * .95), (0, h)], 'thatch', 'cfae62', 11, wob=.04, cap=False); s.beam((x, h * .8, z), (x, h * 1.15, z), .014, None, 'timber', None, 0); return s
    def fence(s, pts, h=.16, col=None, gap=.2, mat='timber'):
        for a, b in zip(pts[:-1], pts[1:]):
            L = math.dist(a, b); n = max(1, round(L / gap))
            for i in range(n + 1): t = i / n; s.box(a[0] + (b[0] - a[0]) * t, 0, a[1] + (b[1] - a[1]) * t, .026, h * s.ran(.95, 1.12), .026, mat, col, s.ran(0, .4), 0)
            for y in (h * .4, h * .8): s.beam((a[0], y, a[1]), (b[0], y + s.ran(-.01, .01), b[1]), .016, .024, mat, col, 0)
        return s
    def wheel(s, x, y, z, r, a=0., mat='timber', col=None, sp=8, t=.022):
        with s.at(x, y, z, a, rx=PI/2):
            s.ring(0, 0, 0, r, t * .7, mat, col, 18, 0, 5); s.cyl(0, -t, 0, t * 1.4, t * 1.4, t * 2, mat, col, 7)
            if s.q < 2:
                for i in range(sp // (1 + s.q)): q = i * TAU / (sp // (1 + s.q)); s.beam((0, 0, 0), (math.cos(q) * r, 0, math.sin(q) * r), t * .6, None, mat, col, 0)
        return s
    def cart(s, x, z, a=0., load=None, col=None):
        with s.at(x, 0, z, a):
            s.box(0, .09, 0, .2, .02, .34, 'boards', col, bev=0)
            for q in (-1, 1): s.box(q * .1, .1, 0, .016, .08, .34, 'planks', col, bev=0); s.wheel(q * .125, .085, -.02, .085, PI/2); s.beam((q * .07, .1, .17), (q * .05, .06, .42), .018, None, 'timber', col, 0)
            s.box(0, .1, -.17, .2, .08, .016, 'planks', col, bev=0)
            if load: s.lathe(0, .11, 0, [(.09, 0), (.095, .05), (.04, .11), (0, .12)], load[0], load[1], 9, ell=1.5, cap=False)
        return s
    def well(s, x, z, mat='rubble', col=None):
        s.lathe(x, 0, z, [(.13, 0), (.125, .13), (.135, .13), (.135, .155), (.09, .155), (.09, .06)], mat, col, 12); s.lathe(x, .07, z, [(.09, 0), (0, .001)], 'plain', '1d2a30', 10, cap=False)
        for q in (-1, 1): s.beam((x + q * .12, .12, z), (x + q * .12, .4, z), .022, None, 'timber', None, 0)
        s.at(x - .13, .33, z, rz=-PI/2).cyl(0, 0, 0, .016, .016, .26, 'timber', None, 6); s.M = s.st.pop(); s.gable(x, .39, z, .3, .1, .22, 'shingle', None, None, .02, rows=2, raft=False); return s
    def stall(s, x, z, w=.5, d=.34, a=0., col='a83c30', goods=0, h=.42, frame=None):
        with s.at(x, 0, z, a):
            for q in (-1, 1):
                for r, hh in ((1, h), (-1, h * 1.15)): s.beam((q * w/2, 0, r * d/2), (q * w/2, hh, r * d/2), .022, None, 'timber', frame, 0)
            s.box(0, .13, d * .1, w * .96, .025, d * .55, 'boards', frame, bev=0); s.box(0, 0, d * .36, w * .94, .13, .015, 'planks', frame, bev=0)
            n = 6 if s.q == 0 else 1; o = .06
            for i in range(n):
                a0, a1 = -w/2 - .03 + (w + .06) * i / n, -w/2 - .03 + (w + .06) * (i + 1) / n; c = col if i % 2 == 0 else 'efe6d2'; s.slope((a0, h - .01, d/2 + o), (a1, h - .01, d/2 + o), (a1, h * 1.17, -d/2 - .02), (a0, h * 1.17, -d/2 - .02), 'linen', c, 1, 2, .004, curl=0); s.poly([(a0, h - .012, d/2 + o), (a1, h - .012, d/2 + o), ((a0 + a1)/2, h - .06, d/2 + o + .004)], 'linen', c, two=True)
            for i in range(4): X = -w * .36 + i * w * .24; g = (goods + i) % 5; (s.basket(X, d * .1, .045, .04, .155, ['c0392b', 'd9a12e', '7a9a3a', 'c96a2e', '8a4a7a'][g]) if i % 2 == goods % 2 else (s.pot(X, d * .1, .1, .155, s.pick(['a8633f', '3f6f86', 'c9a56a'])) if g % 2 else s.box(X, .155, d * .1, .09, .035 + .02 * (g % 3), .09, 'velvet', ['8f2f3a', '2f5f8a', 'c9a24b', '3f7a4a', '6a3f7a'][g])))
        return s
    def statue(s, x, y, z, h=.5, mat='marble', col=None, base=('ashlar', None), arm=True):
        """figura togada sobre pedestal"""
        b = h * .3; s.box(x, y, z, b * 1.15, h * .06, b * 1.15, *base, bev=.004); s.box(x, y + h * .06, z, b * .9, h * .26, b * .9, *base, bev=.005); s.box(x, y + h * .32, z, b * 1.05, h * .04, b * 1.05, *base, bev=.004); k = h * .62; o = y + h * .36
        s.lathe(x, o, z, [(k * .15, 0), (k * .13, k * .3), (k * .105, k * .5), (k * .14, k * .72), (k * .10, k * .82), (k * .045, k * .85), (k * .045, k * .88)], mat, col, 10, ell=.72, cap=False); s.ball(x, o + k * .945, z, k * .065, mat, col, 9, 1.25)
        if arm and s.q < 2: s.beam((x + k * .13, o + k * .76, z), (x + k * .24, o + k * 1.0, z + k * .1), k * .055, None, mat, col); s.beam((x - k * .13, o + k * .76, z), (x - k * .12, o + k * .45, z + k * .12), k * .055, None, mat, col); s.beam((x + k * .24, o + k * .5, z + k * .1), (x + k * .24, o + k * 1.25, z + k * .1), k * .02, None, 'bronze', None, 0)
        return s
    def lamp(s, x, z, h=.42, col='2f3236', light='ffd58a'): s.mark('lamp', x, h + .04, z); s.lathe(x, 0, z, [(.026, 0), (.016, .05), (.009, .08), (.008, h)], 'rivet', col, 6); s.lathe(x, h, z, [(.012, 0), (.026, .015), (.032, .065), (.012, .075)], 'neon', light, 6); s.lathe(x, h + .072, z, [(.04, 0), (.012, .025), (0, .045)], 'rivet', col, 6, cap=False); return s
    def lampmod(s, x, z, h=.55, a=0.): s.mark('lamp', x + math.cos(a) * .14, h, z + math.sin(a) * .14); s.lathe(x, 0, z, [(.012, 0), (.008, h)], 'steel', '9aa0a4', 6); s.beam((x, h, z), (x + math.cos(a) * .14, h + .03, z + math.sin(a) * .14), .012, None, 'steel', '9aa0a4', 0); s.box(x + math.cos(a) * .16, h + .012, z + math.sin(a) * .16, .07, .012, .035, 'neon', 'fff0cf', -a, 0); return s
    def topiary(s, x, z, r=.075, h=.2, col='5b7a35', pot=True):
        if pot: s.lathe(x, 0, z, [(r * .55, 0), (r * .75, h * .3), (r * .85, h * .3), (r * .85, h * .36), (r * .6, h * .36)], 'plain', 'a8633f', 9)
        return s.lathe(x, h * .3, z, [(r * .6, 0), (r, h * .22), (r * .8, h * .5), (r * .3, h * .85), (0, h * .95)], 'hedge', col, 9, wob=.06, cap=False)
    def bench(s, x, z, a=0., w=.22): 
        with s.at(x, 0, z, a): s.box(0, .055, 0, w, .014, .06, 'boards', None, bev=0); [s.box(q * w * .38, 0, 0, .016, .055, .05, 'timber', None, bev=0) for q in (-1, 1)]
        return s
    def car(s, x, z, a=0., col='b83a30', k=1., e=8, van=False):
        with s.at(x, 0, z, a, k):
            if e == 7: s.box(0, .055, 0, .11, .05, .26, 'paint', col, bev=.01); s.box(0, .1, -.05, .105, .075, .13, 'paint', '23262a', bev=.006); s.box(0, .07, .15, .07, .045, .06, 'paint', col, bev=.008)
            elif van: s.box(0, .04, 0, .13, .12, .32, 'paint', col, bev=.014); s.box(0, .1, .151, .115, .05, .012, 'curtain', '2a3a44', bev=0); s.box(0, .045, .16, .11, .012, .01, 'neon', 'fff2d0', bev=0)
            else:
                pr = [(-.15, .035), (.155, .035), (.16, .07), (.145, .082), (.07, .09), (.03, .13), (-.075, .13), (-.115, .092), (-.155, .085)] if e < 9 else [(-.15, .04), (.16, .04), (.165, .06), (.08, .1), (.0, .125), (-.09, .11), (-.155, .07)]
                s.at(0, 0, 0, -PI/2); s.prism(pr, -.06, .06, 'paint' if e < 9 else 'hull', col); s.prism([(.066, .088), (.032, .122), (-.07, .122), (-.108, .092)] if e < 9 else [(.09, .088), (0, .118), (-.08, .104), (-.1, .085)], -.0615, .0615, 'curtain', '22303a'); s.M = s.st.pop(); s.box(0, .055, .158, .1, .014, .006, 'neon', 'fff2d0', bev=0); s.box(0, .06, -.153, .1, .012, .006, 'neon', 'ff3a2a', bev=0)
            if e < 10 and s.q < 2:
                for q in (-1, 1):
                    for r in (-.09, .095): s.at(q * .058, .03, r, rz=PI/2).cyl(0, -.011, 0, .03, .03, .022, 'plain', '1d1d1f', 9).cyl(0, -.013, 0, .016, .016, .026, 'steel', None, 7); s.M = s.st.pop()
        return s
    def ac(s, x, y, z, w=.12): s.box(x, y, z, w, .07, w, 'paint', 'c4c8ca', bev=.004); s.lathe(x, y + .07, z, [(w * .36, 0), (w * .36, .008), (w * .3, .008), (w * .3, .002)], 'steel', '5a5f63', 9); return s
    def truss(s, a, b, w=.08, n=6, t=.012, mat='steel', col=None):
        a, b = A(*a), A(*b); y = unit(b - a); x = unit(np.cross(y, A(0, 1, 0) if abs(y[1]) < .9 else A(1, 0, 0))); z = np.cross(x, y); c = [(x * i + z * j) * w/2 for i, j in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
        for q in c: s.beam(a + q, b + q, t, None, mat, col, 0)
        if s.q < 2:
            for i in range(n):
                for j in range(4): p = a + (b - a) * i / n; r = a + (b - a) * (i + 1) / n; s.beam(p + c[j], r + c[(j + 1) % 4], t * .7, None, mat, col, 0) if i % 2 else s.beam(p + c[(j + 1) % 4], r + c[j], t * .7, None, mat, col, 0)
        return s
    def tree(s, x, z, h=.5, col='5b7a35'):
        """arbolito de calle dentro de un edificio"""
        s.lathe(x, 0, z, [(.022, 0), (.015, h * .5)], 'bark', None, 6, cap=False)
        for i in range(4): a = i * 2.2 + s.ran(); s.rock(x + math.cos(a) * h * .13, h * (.5 + .1 * (i % 3)), z + math.sin(a) * h * .13, h * .42, h * .38, h * .42, 'hedge', col, n=1, rough=.3, flat=False)
        return s
    def animal(s, x, z, col='7a5a42', a=0., k=1., kind='cow'):
        with s.at(x, 0, z, a, k):
            L, H, W = dict(cow=(.24, .2, .1), sheep=(.17, .15, .095), pig=(.18, .13, .09), horse=(.27, .27, .09), goat=(.17, .17, .07), hen=(.06, .06, .05))[kind]; m = 'velvet' if kind != 'sheep' else 'linen'; leg = H * .52
            s.at(0, leg + W * .42, -L/2, rx=PI/2); s.lathe(0, 0, 0, [(W * .22, 0), (W * .5, L * .12), (W * .52, L * .5), (W * .47, L * .85), (W * .3, L)], m, col, 9, ell=1.15); s.M = s.st.pop()
            for q in (-1, 1):
                for r in (-1, 1): s.lathe(q * W * .3, 0, r * L * .36, [(W * .1, 0), (W * .11, leg * .5), (W * .17, leg * 1.15)], m, '3a2c22' if kind != 'sheep' else '4a4038', 5, cap=False)
            ny = leg + W * .7; hy = ny + H * (.45 if kind == 'horse' else .14); s.beam((0, ny, L * .42), (0, hy, L * .62), W * .36, W * .5, m, col); s.beam((0, hy + W * .1, L * .56), (0, hy - W * (.35 if kind == 'horse' else .15), L * .56 + W * .95), W * .34, W * .38, m, col if kind != 'sheep' else '3a3230')
            if kind in ('cow', 'goat') and s.q == 0:
                for q in (-1, 1): s.beam((q * W * .15, hy + W * .3, L * .6), (q * W * .4, hy + W * .65, L * .6), .012, None, 'plain', 'd8cdb4', 0)
            s.beam((0, ny, -L * .5), (0, leg * .7, -L * .58), .012, None, m, '3a2c22', 0)
        return s
