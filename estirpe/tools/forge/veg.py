"""Arboles, arbustos, hierbas y rocas. Las hojas son tarjetas de la celda N del atlas (capa 100+N, superficie aparte)."""
from parts import *
import mesh
cos, sin = math.cos, math.sin
def _mats():
    for i in range(16): MATS[f'lf{i}'] = dict(i=100 + i, tile=1., mean=[.25] * 3)
def card(k, c, n, w, h, cell, roll=0., N=None, tint=1., sway=.3, foot=False, bend=0.):
    """tarjeta centrada en c (o con el pie en c) cuya cara mira a n; N = normal para la luz"""
    n = unit(A(*n)); a = unit(np.cross((0, 1, 0), n)) if abs(n[1]) < .97 else A(1, 0, 0); b = np.cross(n, a); u = a * cos(roll) + b * sin(roll); v = -a * sin(roll) + b * cos(roll); c = A(*c)
    if foot: o = [(-.5, 0), (.5, 0), (.5, 1), (-.5, 1)]
    else: o = [(-.5, -.5), (.5, -.5), (.5, .5), (-.5, .5)]
    P = np.array([c + u * x * w + v * y * h for x, y in o]); P[2:] += n * bend; uv = np.array([(0, 1), (1, 1), (1, 0), (0, 0)], float); Nn = np.repeat((n if N is None else unit(A(*N)))[None], 4, 0)
    g = np.array([0, 0, 1, 1.]) * sway if foot else np.ones(4) * sway
    k.emit(P, Nn, [[0, 2, 1], [0, 3, 2]], f'lf{cell}', None, uv, u, flag=g, tint=tint); return k
def crown(k, blobs, cell, per, size, center, R, tint=(.85, 1.15), sway=.25, up=.25, cx=1.):
    """copa: racimos de tarjetas sobre elipsoides"""
    f = (1, .42, .16)[k.q]; g = (1, 1.42, 2.1)[k.q]
    for (x, y, z, r, ry) in blobs:
        n = max(2, int(per * f)); off = k.ran(0, TAU)
        for i in range(n):
            v = 1 - 2 * (i + .5) / n; v = v * .92 + .12; a = off + i * 2.399963; q = math.sqrt(max(0, 1 - v * v)); d = A(q * cos(a), v, q * sin(a)); p = A(x, y, z) + d * A(r, ry, r) * k.ran(.55, .95); N = unit(unit(p - A(*center)) + d * .5 + A(0, up, 0)); s_ = size * g * k.ran(.8, 1.2)
            card(k, p, unit(d + A(k.ran(-.5, .5), k.ran(-.3, .5), k.ran(-.5, .5))), s_ * cx, s_, cell, k.ran(0, TAU) if cx == 1. else k.ran(-.15, .15), N, k.ran(*tint), sway * (.5 + .5 * (p[1] / max(center[1] + R, .1))))
    k.crown = (A(*center), R)
def trunk(k, pts, r0, r1, mat='bark', col=None): k.tube(pts, r0, mat, col, 8, r1=r1)
def oak(k, v, cell=0, H=1.7, W=.62, blobs=9, col=None, tint=(.8, 1.2), per=30, size=.33):
    k.r = np.random.default_rng(40 + v * 7 + cell); t = H * .38; lean = (k.ran(-.08, .08), k.ran(-.08, .08)); trunk(k, [(0, -.05, 0), (lean[0] * .3, t * .55, lean[1] * .3), (lean[0], t, lean[1]), (lean[0] * 1.4, H * .72, lean[1] * 1.4)], .075, .02, col=col)
    if k.q < 2: [k.beam((cos(a) * .05, .0, sin(a) * .05), (cos(a) * .15, -.04, sin(a) * .15), .045, None, 'bark', col, 0) for a in np.arange(5) * TAU / 5 + .3]
    B = []
    for i in range(blobs):
        a = i * 2.4 + k.ran(-.3, .3); u = (i + .5) / blobs; rr = W * (.25 + .75 * math.sin(math.pi * min(1, .25 + u * .7))) * k.ran(.75, 1.05) if i < blobs - 1 else 0; y = t + (H - t) * (.18 + .68 * u); B.append((lean[0] + cos(a) * rr, y, lean[1] + sin(a) * rr, W * k.ran(.42, .58), W * k.ran(.34, .46)))
        if k.q < 2 and i % (1 + k.q) == 0: p = B[-1]; trunk(k, [(lean[0], t * (.8 + .4 * u), lean[1]), (p[0] * .55, (t + p[1]) * .5, p[2] * .55), (p[0], p[1], p[2])], .032 * (1.2 - u), .008, col=col)
    crown(k, B, cell, per, size, (lean[0], t + (H - t) * .42, lean[1]), W * 1.15, tint)
def pine(k, v):
    k.r = np.random.default_rng(90 + v); H = (2.3, 1.9, 2.7)[v % 3]; W = (.62, .55, .6)[v % 3]; trunk(k, [(0, -.05, 0), (0, H * .5, .01), (0, H * .97, 0)], .06, .008); n = (15, 9, 5)[k.q]; k.crown = (A(0, H * .45, 0), W)
    for i in range(n):
        u = i / (n - 1); y = H * (.16 + .80 * u); L = W * (1 - u) ** .8 * 1.08 + .10; m = max(3, int((9 - 4 * u) * (1, .75, .6)[k.q]))
        for j in range(m):
            a = j * TAU / m + i * .7 + k.ran(-.2, .2); d = A(cos(a), 0, sin(a)); e = A(*d) * L * 1.12 * k.ran(.85, 1.08); drop = -.28 * L - .03; w = L * (1.05, 1.3, 1.9)[k.q] + .05; s_ = A(-d[2], 0, d[0]); y0 = y + .02; t = k.ran(.75, 1.2)
            P = np.array([-s_ * w * .5 + (0, y0, 0), s_ * w * .5 + (0, y0, 0), e + s_ * w * .5 + (0, y0 + drop, 0), e - s_ * w * .5 + (0, y0 + drop, 0)]); N = unit(np.array([d * .35 + (0, 1, 0), d * .35 + (0, 1, 0), d + (0, .5, 0), d + (0, .5, 0)])); k.emit(P, N, [[0, 2, 1], [0, 3, 2]], 'lf2', None, np.array([(0, .0), (1, .0), (1, .62), (0, .62)], float), s_, flag=np.array([.03, .03, .3, .3]) * (.4 + u), tint=t)
    card(k, (0, H * .87, 0), (0, 0, 1), .22, .4, 11, 0, (0, .6, 1), .9, .2); card(k, (0, H * .87, 0), (1, 0, 0), .22, .4, 11, 0, (1, .6, 0), .9, .2)
def palm(k, v):
    k.r = np.random.default_rng(120 + v); H = (1.55, 1.95)[v % 2]; l = (.22, -.3)[v % 2]; c = A(l, H, .05); pts = [(l * u * u, H * u - .04, .05 * u) for u in np.linspace(0, 1, 7)]; trunk(k, pts, .055, .036, 'bark', 'b09a78'); n = (17, 12, 8)[k.q]; k.crown = (A(l, H - .1, .05), .8)
    for i in range(n):
        a = i * 2.399963; up = .95 - 1.25 * i / n; L = .78 * k.ran(.85, 1.1); m = (4, 3, 2)[k.q]; p = [c]; el = up; d = A(cos(a), 0, sin(a)); 
        for j in range(m): p.append(p[-1] + (d * cos(el) + A(0, sin(el), 0)) * L / m); el -= 1.5 / m
        s_ = A(-d[2], 0, d[0]); w = .36; P = []; UVs = []; N = []; F = []; G = []
        for j, q in enumerate(p): f = j / m; P += [q - s_ * w / 2 + (0, -.05 * f, 0), q + (0, .02, 0), q + s_ * w / 2 + (0, -.05 * f, 0)]; UVs += [(.02, 1 - f), (.5, 1 - f), (.98, 1 - f)]; nn = unit(A(0, 1, 0) * cos(el) + d * .3); N += [nn - s_ * .5, nn, nn + s_ * .5]; G += [.05 + .5 * f] * 3
        for j in range(m): b = j * 3; F += [[b, b+4, b+1], [b, b+3, b+4], [b+1, b+5, b+2], [b+1, b+4, b+5]]
        k.emit(np.array(P), np.array(N), F, 'lf3', None, np.array(UVs), s_, flag=np.array(G), tint=k.ran(.8, 1.2))
    if k.q == 0: [k.ball(l + cos(a) * .06, H - .05, .05 + sin(a) * .06, .032, 'plain', '6a4526', 6) for a in np.arange(5) * 1.3]
def acacia(k, v):
    k.r = np.random.default_rng(150 + v); H = (1.35, 1.7)[v % 2]; B = []
    trunk(k, [(0, -.05, 0), (.04, H * .35, 0), (.02, H * .55, .02)], .06, .035)
    for i in range(6): a = i * TAU / 6 + k.ran(-.3, .3); r = .52 * k.ran(.7, 1.15); p = (cos(a) * r, H * k.ran(.86, 1.0), sin(a) * r); trunk(k, [(.02, H * .5, .02), (p[0] * .5, H * .74, p[2] * .5), p], .025, .008) if k.q < 2 else None; B.append((*p, .42, .10))
    B.append((0, H * 1.03, 0, .42, .1)); crown(k, B, 8, 26, .4, (0, H * .55, 0), .9, (.85, 1.15), .2, .9)
def cypress(k, v):
    k.r = np.random.default_rng(170 + v); H = 2.1; trunk(k, [(0, -.05, 0), (0, H * .4, 0), (0, H * .9, 0)], .045, .01); B = [(0, H * (.12 + .82 * u), 0, .21 * math.sin(math.pi * min(1, .28 + u * .7)) + .03, .16) for u in np.linspace(0, 1, 9)]; crown(k, B, 11, 26, .23, (0, H * .5, 0), .55, (1.2, 1.7), .12, .3)
def dead(k, v): k.r = np.random.default_rng(180 + v); H = 1.3; trunk(k, [(0, -.05, 0), (.03, H * .5, 0), (0, H, .02)], .05, .01, 'bark', '8a7a68'); [trunk(k, [(0, H * y, 0), (cos(a) * r * .5, H * y + .12, sin(a) * r * .5), (cos(a) * r, H * y + .3, sin(a) * r)], .022, .005, 'bark', '8a7a68') for y, a, r in ((.45, .5, .35), (.55, 2.6, .4), (.68, 4.4, .32), (.78, 1.4, .25))]; [trunk(k, [(cos(a) * r * u, H * y + .3 * u, sin(a) * r * u), (cos(a + d) * r * (u + .35), H * y + .3 * u + .16, sin(a + d) * r * (u + .35))], .009, .003, 'bark', '8a7a68') for y, a, r in ((.45, .5, .35), (.55, 2.6, .4), (.68, 4.4, .32), (.78, 1.4, .25)) for u, d in ((.5, .5), (.75, -.5), (.95, .4)) if k.q < 2]; k.crown = (A(0, H, 0), 5)
def bush(k, v, cell=10): k.r = np.random.default_rng(200 + v); B = [(cos(a) * .16, .13, sin(a) * .16, .17, .15) for a in np.arange(4) * TAU / 4 + v] + [(0, .23, 0, .16, .13)]; crown(k, B, cell, 20, .22, (0, .02, 0), .42, (.8, 1.2), .15, .5)
def fern(k, v, cell=7, s_=.5): k.r = np.random.default_rng(220 + v); n = (7, 5, 3)[k.q]; k.crown = (A(0, 0, 0), .4); [card(k, (cos(a) * .04, -.02, sin(a) * .04), (cos(a) * .8, .55, sin(a) * .8), s_ * 1.15, s_, cell, 0, (cos(a) * .4, 1, sin(a) * .4), k.ran(.75, 1.2), .22, True) for a in np.arange(n) * TAU / n + v]
def banana(k, v): k.r = np.random.default_rng(230 + v); H = .55; trunk(k, [(0, -.03, 0), (.02, H * .5, 0), (0, H, 0)], .045, .025, 'plain', '8aa050'); k.crown = (A(0, H * .6, 0), .7); [card(k, (0, H * .8 + i * .015, 0), (cos(a) * .8, .5 - .05 * i, sin(a) * .8), .95, .8, 12, 0, (cos(a) * .4, 1, sin(a) * .4), k.ran(.8, 1.2), .3, True) for i, a in enumerate(np.arange((7, 5, 4)[k.q]) * 2.4)]
def tuft(k, v, cell=4, w=.42, h_=.24, n=4):
    # tarjetas cruzadas mas una o dos echadas hacia fuera, para que la mata tenga cuerpo tambien desde arriba
    k.r = np.random.default_rng(240 + v * 3 + cell); k.crown = (A(0, -.4, 0), .8); m = (n, n, n - 1)[k.q]; e = (2, 1, 0)[k.q]
    for i in range(m): a = i * math.pi / m + k.ran(-.2, .2); card(k, (k.ran(-.07, .07), -.012, k.ran(-.07, .07)), (cos(a), .12 * (-1) ** i, sin(a)), w * k.ran(.8, 1.15), h_ * k.ran(.85, 1.2), cell, 0, (cos(a) * .15, 1, sin(a) * .15), k.ran(.8, 1.2), .35, True)
    for i in range(e): a = i * 2.6 + k.ran(0, 1); card(k, (cos(a) * .05, -.012, sin(a) * .05), (cos(a), -.75, sin(a)), w * k.ran(.7, .95), h_ * k.ran(.8, 1.), cell, 0, (cos(a) * .3, 1, sin(a) * .3), k.ran(.8, 1.1), .35, True)
def cover(k, v): k.r = np.random.default_rng(260 + v); k.crown = (A(0, -.4, 0), .8); [card(k, (k.ran(-.12, .12), .012 + .01 * i, k.ran(-.12, .12)), (k.ran(-.1, .1), 1, k.ran(-.1, .1)), .4, .4, 15, k.ran(0, 6), (0, 1, 0), k.ran(.8, 1.2), .05) for i in range((4, 3, 2)[k.q])]
def rocks(k, v):
    k.r = np.random.default_rng(280 + v); n = (3, 1, 5, 4)[v % 4]; k.crown = (A(0, 0, 0), 9)
    for i in range(n): a = i * 2.4 + v; s_ = (.42, .75, .2, .3)[v % 4] * k.ran(.6, 1.1) * (1 - .12 * i); r = 0 if i == 0 else .28 * (1 + v % 2); k.rock(cos(a) * r, -.05 * s_, sin(a) * r, s_ * 1.2, s_ * k.ran(.65, .95), s_, 'rock', ('9a958a', '8d8a82', 'a59a86', '847f78')[v % 4], n=(2, 1, 0)[k.q] if n > 1 else (3, 2, 1)[k.q], rough=.24)
def log(k, v): k.at(0, .055, 0, .4, rz=PI/2); k.cyl(0, -.35, 0, .06, .05, .7, 'bark', None, 9); k.M = k.st.pop(); k.lathe(.35, 0, .22, [(.09, 0), (.075, .1), (0, .101)], 'bark', None, 9); k.crown = (A(0, 0, 0), 9)
LIST = [(f'tr_oak{v}', oak, (v,)) for v in range(3)] + [(f'tr_birch{v}', oak, (v, 1, 1.85, .46, 8, 'd8d4c8', (.85, 1.2), 28, .27)) for v in range(2)] + [('tr_cherry0', oak, (1, 13, 1.35, .56, 8, '5a4638', (.95, 1.25), 30, .30)), ('tr_jungle0', oak, (4, 0, 2.6, .85, 11, '8a7a62', (.55, .95), 32, .42)), ('tr_jungle1', oak, (5, 10, 2.2, .7, 10, '7a6a52', (.6, 1.), 32, .36))] + [(f'tr_pine{v}', pine, (v,)) for v in range(3)] + [(f'tr_palm{v}', palm, (v,)) for v in range(2)] + [(f'tr_acacia{v}', acacia, (v,)) for v in range(2)] + [('tr_cypress0', cypress, (0,)), ('tr_dead0', dead, (0,))] + [(f'tr_bush{v}', bush, (v,)) for v in range(2)] + [('tr_fern0', fern, (0,)), ('tr_banana0', banana, (0,)), ('gr_tuft0', tuft, (0,)), ('gr_tuft1', tuft, (1, 4, .3, .16, 3)), ('gr_dry0', tuft, (0, 5)), ('gr_dry1', tuft, (1, 5, .3, .17, 3)), ('gr_flower0', tuft, (0, 6, .36, .22)), ('gr_reed0', tuft, (0, 9, .4, .46)), ('gr_cover0', cover, (0,))] + [(f'rk{v}', rocks, (v,)) for v in range(4)] + [('rk_log', log, (0,))]
def ao(k, d):
    """sombra propia de la copa: mas oscuro hacia dentro y hacia abajo"""
    c, R = getattr(k, 'crown', (A(0, 0, 0), 9)); q = (d['P'] - c) / R; dist = np.linalg.norm(q, axis=1); lf = d['L'] >= 100
    d['AO'] = np.where(lf, np.clip(.30 + .62 * dist + .22 * q[:, 1], .22, 1), np.clip(1.05 - .55 * np.clip(1.15 - dist, 0, 1), .3, 1)); return d
