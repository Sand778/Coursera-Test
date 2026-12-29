"""Reliquias de la casa: dieciseis objetos de vitrina, cada uno sobre su peana."""
from parts import *
sin, cos, pi = math.sin, math.cos, math.pi
def base(k, r=.34, cus=True, sq=False):
    if sq: k.box(0, 0, 0, r * 2, .07, r * 1.5, 'timber', '3a2418', bev=.012); k.box(0, .07, 0, r * 1.84, .02, r * 1.34, 'gold', None, bev=.004); k.box(0, .09, 0, r * 1.76, .03, r * 1.26, 'velvet', '6e1420', bev=.012)
    else:
        k.lathe(0, 0, 0, [(r, 0), (r, .025), (r * .93, .045), (r * .93, .075), (r * .97, .085), (r * .97, .10), (r * .9, .11)], 'timber', '3a2418', 40); k.lathe(0, .098, 0, [(r * .972, 0), (r * .985, .006), (r * .972, .012)], 'gold', None, 40, cap=False)
        if cus: k.lathe(0, .11, 0, [(r * .9, 0), (r * .86, .022), (r * .5, .034), (0, .036)], 'velvet', '6e1420', 40)
    return .145 if not sq else .12
def gems(k, y, r, n, s, cols, a0=0., out=.0, mat='stained'):
    for i in range(n): a = a0 + TAU * i / n; k.lathe(cos(a) * (r + out), y, sin(a) * (r + out), [(0, -s), (s * .8, -s * .4), (s, 0), (s * .8, s * .4), (0, s)], mat, cols[i % len(cols)], 8); 
def stand(k, y, h, w=.05):
    k.lathe(0, y, 0, [(.10, 0), (.09, .02), (.03, .035), (.022, h * .5), (.03, h * .8), (.05, h)], 'gold', None, 18)
def spear(k):
    y = base(k); 
    for x in (-.13, .13): k.beam((x, y, 0), (x, y + .44, 0), .03, None, 'timber', '3a2418'); k.tube([(x - .035, y + .47, 0), (x - .02, y + .435, 0), (x + .02, y + .435, 0), (x + .035, y + .47, 0)], .012, 'gold', None, 8)
    with k.at(0, y + .475, 0, 0, 1, 0, 1.38):
        k.tube([(0, -.72, 0), (.004, -.2, .004), (-.003, .3, 0), (0, .62, 0)], .017, 'bark', '8a6440', 12); k.lathe(0, .40, 0, [(.021, 0), (.024, .02), (.024, .14), (.020, .17)], 'linen', 'b03a2a', 12)
        for j in range(7): k.ring(0, .41 + j * .022, 0, .023, .005, 'hide', 'c9a468', 16, 0, 5)
        L = .30; pts = [(0, .86), (.026, .80), (.046, .72), (.050, .66), (.034, .60), (.016, .57), (-.016, .57), (-.034, .60), (-.050, .66), (-.046, .72), (-.026, .80)]
        c = (0, .70)
        for s in (1, -1):
            for i in range(len(pts)): a, b = pts[i], pts[(i + 1) % len(pts)]; P = [(a[0], a[1], 0), (b[0], b[1], 0), (c[0] * .5 + (a[0] + b[0]) * .14, c[1] * .4 + (a[1] + b[1]) * .3, .016 * s)]; k.poly(P if s < 0 else P[::-1], 'slate', '4a4f58', two=True); Q = [(b[0], b[1], 0), P[2], (0, .70, .019 * s)]; k.poly(Q, 'slate', '39404a', two=True); Q2 = [P[2], (a[0], a[1], 0), (0, .70, .019 * s)]; k.poly(Q2, 'slate', '39404a', two=True)
        for i in range(5): a = i * 1.26; k.cloth((cos(a) * .02, .40, sin(a) * .02), (cos(a) * .02 + .03, .40, sin(a) * .02), (cos(a) * .07 + .03, .24, sin(a) * .07), (cos(a) * .07, .23, sin(a) * .07), 'linen', ('e8dcc0', 'b03a2a', '2f2a24')[i % 3], 2, 4, (0, 0, .01))
def idol(k):
    y = base(k); c = '7f8f7c'; m = 'rock'; k.lathe(0, y, 0, [(.13, 0), (.15, .03), (.12, .07)], 'marble', '6f6a5c', 24)
    with k.at(0, y + .06, 0):       # buho de piedra verde con ojos de oro
        k.lathe(0, 0, 0, [(.09, 0), (.13, .03), (.158, .13), (.155, .24), (.128, .32), (.120, .35), (.142, .40), (.150, .47), (.128, .545), (.07, .585), (0, .595)], m, c, 40, ell=.86)
        for s in (-1, 1):
            k.lathe(s * .092, .545, .0, [(.045, -.03), (.030, .03), (0, .10)], m, c, 12, ell=.7)
            with k.at(s * .060, .468, .112, 0, 1, pi / 2 - .12): k.lathe(0, 0, 0, [(.056, -.012), (.056, .008), (.044, .014), (.040, .006), (0, .006)], 'gold', None, 28); k.dome(0, .008, 0, .026, 'stained', 'e07a18', 18, .7, False, 6); k.dome(0, .022, 0, .012, 'plain', '0c0a08', 12, .8, False, 4)
            for j in range(5):         # alas en capas
                h = .29 - j * .050; a = s * (1.05 + .05 * j); R = lambda q: float(np.interp(q, [.03, .13, .24, .32, .35], [.13, .158, .155, .128, .120])) + .001; W = lambda t, q: (sin(a + s * t) * R(q), q, cos(a + s * t) * R(q) * .86); k.tube([W(-.62, h + .035), W(-.25, h - .012), W(.2, h - .022), W(.6, h + .012)], .017, m, ('6f806c', '8c9c86')[j % 2], 8, r1=.008)
            for j in range(3): k.lathe(s * .055 + (j - 1) * .026, .008, .128, [(.013, 0), (.014, .012), (0, .034)], 'gold', None, 8)
        k.lathe(0, .418, .134, [(0, -.040), (.014, -.012), (.020, .012), (0, .034)], 'gold', None, 10)
        for j in range(4):             # pecho tallado
            for i in range(4 - j % 2): x = (i - (3 - j % 2) / 2) * .042; h = .285 - j * .046; z = .133 * math.sqrt(max(.05, 1 - (x / .16) ** 2)); k.tube([(x - .017, h, z), (x, h - .018, z + .007), (x + .017, h, z)], .0055, 'gold' if j == 0 else m, None if j == 0 else 'b4bfa8', 6)
        k.ring(0, .352, 0, .123, .010, 'gold', None, 36, 0, 8); [k.ball(sin(a) * .128, .335, cos(a) * .110, .013, 'azulejo', '2f8f96', 10) for a in np.linspace(-1.2, 1.2, 9)]
def vase(k):
    y = base(k); P = [(.075, 0), (.08, .015), (.055, .035), (.09, .09), (.165, .22), (.185, .33), (.165, .43), (.10, .50), (.065, .54), (.058, .60), (.085, .645), (.09, .655), (.078, .655), (.05, .60)]
    k.lathe(0, y, 0, P, 'stucco', 'c4622e', 48)
    for a, b, c in ((.10, .125, '1d1511'), (.175, .20, '1d1511'), (.30, .325, '1d1511'), (.40, .415, '1d1511'), (.495, .515, '1d1511')):
        f = lambda t: np.interp(t, [p[1] for p in P[:10]], [p[0] for p in P[:10]]) + .0022
        k.lathe(0, y, 0, [(f(t), t) for t in np.linspace(a, b, 4)], 'plain', c, 48, cap=False)
    f = lambda t: np.interp(t, [p[1] for p in P[:10]], [p[0] for p in P[:10]]) + .003
    for i in range(24):   # greca
        a = TAU * i / 24
        for (u0, v0), (u1, v1) in (((0, .335), (0, .39)), ((0, .39), (.13, .39)), ((.13, .39), (.13, .355)), ((.13, .355), (.06, .355)), ((.19, .335), (.19, .39))): 
            p = lambda u, v: (cos(a + u) * f(v), y + v, sin(a + u) * f(v)); k.tube([p(u0, v0), p(u1, v1)], .0045, 'plain', '1d1511', 5)
    for i in range(9):    # figuras
        a = TAU * i / 9; p = lambda u, v, o=0: (cos(a + u) * (f(v) + o), y + v, sin(a + u) * (f(v) + o))
        k.ball(*p(0, .288), .013, 'plain', '1d1511', 8); k.tube([p(0, .275), p(.02, .245), p(.03, .235)], .013, 'plain', '1d1511', 6, r1=.008); k.tube([p(.03, .238), p(.10, .208)], .006, 'plain', '1d1511', 5); k.tube([p(.03, .238), p(-.04, .208)], .006, 'plain', '1d1511', 5); k.tube([p(.01, .265), p(.13, .272)], .005, 'plain', '1d1511', 5); k.tube([p(.13, .205), p(.13, .298)], .003, 'plain', '1d1511', 5)
    for s in (0, pi): k.tube([(cos(s) * .058, y + .585, 0), (cos(s) * .125, y + .60, 0), (cos(s) * .165, y + .54, 0), (cos(s) * .150, y + .44, 0)], .013, 'stucco', '1d1511', 10)
def mask(k):
    y = base(k); stand(k, y, .20)
    with k.at(0, y + .43, 0):
        n = 34; m = 26; V = {}
        def h(u, v):
            x = u * .19 * (1 - .28 * max(0, -v) ** 1.6 - .10 * max(0, v)); yy = v * .27; r = min(1, math.hypot(u, v * .96)); z = .15 * math.sqrt(max(0, 1 - r ** 2.2))
            g = lambda a, b, s, t: math.exp(-((u - a) / s) ** 2 - ((v - b) / t) ** 2)
            z += .052 * g(0, .02, .10, .26) + .03 * g(0, -.16, .15, .08) - .035 * (g(.38, .14, .20, .10) + g(-.38, .14, .20, .10)) + .022 * (g(.38, .30, .26, .06) + g(-.38, .30, .26, .06)) + .018 * (g(.45, -.15, .2, .16) + g(-.45, -.15, .2, .16)) + .020 * (g(0, -.42, .22, .045) + g(0, -.54, .18, .045)) - .018 * g(0, -.48, .20, .02) + .02 * g(0, -.76, .2, .12)
            return x, yy, z
        P = []; F = []
        for j in range(m + 1):
            for i in range(n + 1):
                v = -1 + 2 * j / m; w = math.sqrt(max(0, 1 - v * v)) ; u = (-1 + 2 * i / n) * w; P.append(h(u, v))
        for j in range(m):
            for i in range(n): a = j * (n + 1) + i; F += [(a, a + 1, a + n + 2), (a, a + n + 2, a + n + 1)]
        P = np.array(P); F = np.array(F); N = np.zeros_like(P); fn = np.cross(P[F[:, 1]] - P[F[:, 0]], P[F[:, 2]] - P[F[:, 0]])
        for q in range(3): np.add.at(N, F[:, q], fn)
        N /= np.linalg.norm(N, axis=1)[:, None] + 1e-9
        if N[:, 2].sum() < 0: N = -N
        else: F = F[:, ::-1]
        k.emit(P, N, F, 'gold'); B = P.copy(); B[:, 2] = B[:, 2] * .8 - .02; k.emit(B, -N, F[:, ::-1], 'bronze', '6a4a24')
        for s in (-1, 1):
            k.dome(s * .068, .040, .115, .024, 'marble', None, 16, .62, True, 6); k.ball(s * .068, .040, .130, .0125, 'plain', '0c0a0a', 10); k.tube([(s * .030, .040, .137), (s * .068, .058, .142), (s * .115, .038, .108)], .0055, 'azulejo', '1f3f8f', 6); k.tube([(s * .028, .088, .150), (s * .07, .104, .143), (s * .122, .084, .102)], .0075, 'azulejo', '1f3f8f', 6)
            k.ring(s * .185, -.07, .0, .03, .007, 'gold', None, 20, pi / 2, 6)
        for i in range(17): a = pi * (.02 + .96 * i / 16); r = .235; x, yy = cos(a) * .20, sin(a) * .27; k.beam((x, yy, .015), (cos(a) * .285, sin(a) * .37, .0), .026, .012, 'gold' if i % 2 else 'azulejo', None if i % 2 else '1f3f8f')
        k.tube([(cos(a) * .20, sin(a) * .275, .02) for a in np.linspace(0, pi, 24)], .012, 'gold', None, 8); k.lathe(0, .30, .03, [(0, -.03), (.022, -.012), (.026, 0), (.022, .012), (0, .03)], 'stained', 'b01020', 12)
def tablet(k):
    y = base(k, sq=True); k.box(0, y, .05, .30, .03, .05, 'gold', None, bev=.006)
    with k.at(0, y + .015, .02, 0, 1, -.16):
        T = [(-.19, 0), (.19, 0), (.20, .30), (.185, .46), (.12, .54), (0, .57), (-.12, .54), (-.185, .46), (-.20, .30)]; k.prism(T, -.028, .028, 'rock', 'c9ab7a'); r = np.random.default_rng(4)
        for j in range(11):
            yy = .045 + j * .033; x = -.165
            while x < .155:
                w = float(r.uniform(.010, .026)); q = int(r.integers(4)); c = '4a3a24'
                if q == 0: k.tube([(x, yy, .030), (x + w, yy + .012, .030)], .0028, 'plain', c, 4)
                elif q == 1: k.tube([(x + w / 2, yy - .008, .030), (x + w / 2, yy + .012, .030)], .003, 'plain', c, 4); k.tube([(x, yy + .010, .030), (x + w, yy + .010, .030)], .0026, 'plain', c, 4)
                elif q == 2: k.poly([(x, yy + .012, .0292), (x, yy - .004, .0292), (x + .012, yy + .004, .0292)], 'plain', c, two=True); k.tube([(x + .008, yy + .004, .030), (x + w + .006, yy + .004, .030)], .0022, 'plain', c, 4)
                else: k.ring(x + w / 2, yy + .003, .030, w * .34, .0024, 'plain', c, 10, pi / 2, 4)
                x += w + .013
            k.tube([(-.172, yy - .0145, .0290), (.172, yy - .0145, .0290)], .0013, 'plain', '6a5538', 4)
        k.ring(0, .475, .028, .040, .005, 'gold', None, 24, pi / 2, 6); [k.beam((cos(a) * .044, .475 + sin(a) * .044, .029), (cos(a) * .064, .475 + sin(a) * .064, .029), .006, .003, 'gold') for a in np.linspace(0, TAU, 13)[:-1]]
def blade(k, L, w, t, mat='steel', col=None, y=0., taper=.72):
    S = 14; 
    for s in (1, -1):
        for i in range(S):
            a, b = i / S, (i + 1) / S; wa = w * (1 - (1 - taper) * a) if a < .86 else w * taper * (1 - (a - .86) / .14) ** .7; wb = w * (1 - (1 - taper) * b) if b < .86 else w * taper * max(0, 1 - (b - .86) / .14) ** .7
            for e in (1, -1): Q = [(0, y + a * L, t * s), (e * wa, y + a * L, 0), (e * wb, y + b * L, 0), (0, y + b * L, t * s * (1 if b < 1 else 0))]; k.poly(Q if e * s > 0 else Q[::-1], mat, col)
def sword(k):
    y = base(k, sq=True)
    for x in (-.2, .2): k.beam((x, y, 0), (x, y + .30, 0), .028, None, 'timber', '3a2418'); k.tube([(x, y + .36, .045), (x, y + .31, .03), (x, y + .30, 0), (x, y + .31, -.03), (x, y + .36, -.045)], .011, 'gold', None, 8)
    with k.at(.42, y + .345, 0, 0, 1, 0, pi / 2):
        with k.at(0, 0, 0, pi / 2): 
            blade(k, .74, .034, .0085, 'steel', 'dfe6ec', .16); k.box(0, .16, 0, .012, .50, .0205, 'steel', '8f9aa4', bev=.003)
            k.tube([(-.13, .168, 0), (-.10, .150, 0), (0, .145, 0), (.10, .150, 0), (.13, .168, 0)], .015, 'gold', None, 10); [k.ball(s * .135, .172, 0, .021, 'gold', None, 14) for s in (-1, 1)]; k.lathe(0, .135, 0, [(.03, 0), (.034, .012), (.03, .026)], 'gold', None, 20, ell=.6)
            k.lathe(0, 0, 0, [(.016, 0), (.021, .06), (.016, .135)], 'hide', '5a1f1a', 14); pts = [(cos(t * 9) * .0205, .008 + t * .12, sin(t * 9) * .0205) for t in np.linspace(0, 1, 60)] if k.q == 0 else [(.02, .01, 0), (.02, .13, 0)]; k.tube(pts, .0028, 'gold', None, 5)
            k.dome(0, -.022, 0, .032, 'gold', None, 20, 1, True, 8); [k.lathe(0, -.022, s * .030, [(0, -.016), (.012, -.008), (.015, 0), (.012, .008), (0, .016)], 'stained', 'b01020', 10) for s in (-1, 1)]; k.lathe(0, .148, .017, [(0, -.011), (.010, 0), (0, .011)], 'stained', '1840b0', 8)
def crown(k):
    y = base(k); R = .17; k.lathe(0, y, 0, [(R + .012, 0), (R + .016, .012), (R + .008, .02), (R + .006, .07), (R + .014, .078), (R + .010, .09), (R - .004, .09), (R - .006, 0)], 'gold', None, 64)
    k.lathe(0, y + .01, 0, [(R - .008, 0), (R - .012, .10), (R - .05, .17), (R - .10, .20), (0, .205)], 'velvet', '7a1020', 40); k.lathe(0, y - .012, 0, [(R - .006, 0), (R + .034, .004), (R + .038, .016), (R + .02, .026), (R + .004, .026)], 'linen', 'f4efe2', 48, wob=.03)
    gems(k, y + .046, R + .012, 8, .018, ('c01028', '1c48c0', '109050'), 0., .004); gems(k, y + .046, R + .012, 8, .009, ('f4f0e8',), pi / 8, .003, 'marble')
    for i in range(8):
        a = TAU * i / 8
        with k.at(cos(a) * (R + .004), y + .088, sin(a) * (R + .004), -a + pi / 2):
            if i % 2 == 0: k.prism([(-.018, 0), (.018, 0), (.012, .03), (.044, .052), (.036, .078), (.012, .066), (.010, .092), (0, .118), (-.010, .092), (-.012, .066), (-.036, .078), (-.044, .052), (-.012, .03)], -.005, .005, 'gold'); k.ball(0, .056, .007, .010, 'stained', 'c01028', 10); k.ball(0, .125, 0, .010, 'marble', 'f8f4ea', 12)
            else: k.lathe(0, 0, 0, [(.012, 0), (.006, .02), (.005, .045)], 'gold', None, 10); k.ball(0, .056, 0, .013, 'marble', 'f8f4ea', 14)
    for a in (0, pi / 2): k.tube([(cos(a) * r, y + h, sin(a) * r) for r, h in ((R, .17), (R + .004, .235), (R * .72, .295), (R * .3, .30), (0, .275), (-R * .3, .30), (-R * .72, .295), (-R - .004, .235), (-R, .17))], .011, 'gold', None, 8); [k.ball(cos(a) * r * s, y + h + .012, sin(a) * r * s, .007, 'marble', 'f8f4ea', 8) for s in (-1, 1) for r, h in ((R + .002, .22), (R * .86, .27), (R * .62, .30), (R * .4, .302))]
    k.dome(0, y + .305, 0, .028, 'gold', None, 20, 1, True, 8); k.box(0, y + .33, 0, .012, .055, .012, 'gold', None, bev=.002); k.box(0, y + .352, 0, .040, .012, .012, 'gold', None, bev=.002)
def helm(k):
    y = base(k); stand(k, y, .16); 
    with k.at(0, y + .14, 0):
        k.lathe(0, 0, 0, [(.155, .02), (.150, .06), (.162, .16), (.160, .26), (.135, .345), (.085, .40), (.03, .425), (0, .428)], 'steel', 'c9d0d6', 48, ell=1.14); k.lathe(0, 0, 0, [(.150, .02), (.157, .16), (.13, .34)], 'plain', '14100e', 40, ell=1.14, cap=False)
        k.lathe(0, 0, 0, [(.166, .175), (.172, .185), (.172, .205), (.164, .215)], 'gold', None, 48, ell=1.14, cap=False)
        for s in (-1, 1): k.box(s * .062, .150, .178, .075, .016, .012, 'plain', '080606', r=s * .38, bev=0); 
        k.prism([(-.018, .02), (.018, .02), (.024, .16), (.03, .22), (0, .25), (-.03, .22), (-.024, .16)], .178, .196, 'gold')
        for s in (-1, 1): [k.ball(s * (.045 + .022 * i), .075 + .018 * j, .180 - .010 * i - .004 * i * i, .005, 'plain', '080606', 6) for i in range(3) for j in range(3)]
        k.tube([(0, .20, .190), (0, .33, .165), (0, .42, .07), (0, .432, -.02), (0, .38, -.12), (0, .26, -.178), (0, .08, -.176)], .012, 'gold', None, 8)
        for i in range(26):
            t = i / 25; a = -.35 + t * 2.4; p = (0, .27 + cos(a) * .165, -sin(a) * .17 * 1.05); d = (0, cos(a), -sin(a)); L = .15 + .03 * sin(t * 9)
            for s in (-1, 0, 1): k.cloth((p[0] - .006 + s * .008, p[1], p[2]), (p[0] + .006 + s * .008, p[1], p[2]), (s * .022 + .007, p[1] + d[1] * L, p[2] + d[2] * L - .03), (s * .022 - .007, p[1] + d[1] * L, p[2] + d[2] * L - .03), 'velvet', 'a01822', 1, 4, (0, .01, -.02))
def chalice(k):
    y = base(k); k.lathe(0, y, 0, [(.125, 0), (.13, .010), (.115, .022), (.055, .05), (.028, .10), (.022, .15), (.045, .175), (.055, .195), (.045, .215), (.022, .24), (.024, .27), (.07, .295), (.125, .345), (.150, .42), (.155, .52), (.160, .535), (.150, .535), (.142, .42), (.115, .355), (.05, .312), (0, .305)], 'gold', None, 56)
    k.lathe(0, y, 0, [(.146, .485), (0, .487)], 'plain', '4a0814', 40); gems(k, y + .195, .054, 6, .014, ('c01028', '1c48c0'), 0., .003); gems(k, y + .45, .152, 8, .019, ('c01028', '109050', '1c48c0'), 0., .003)
    for i in range(8): a = TAU * (i + .5) / 8; k.tube([(cos(a) * .128, y + .345, sin(a) * .128), (cos(a + .2) * .150, y + .40, sin(a + .2) * .150), (cos(a) * .157, y + .45, sin(a) * .157), (cos(a - .2) * .157, y + .49, sin(a - .2) * .157), (cos(a) * .160, y + .52, sin(a) * .160)], .005, 'gold', None, 6)
    k.ring(0, y + .505, 0, .158, .005, 'gold', None, 48, 0, 6); [k.ball(cos(a) * .122, y + .018, sin(a) * .122, .006, 'marble', 'f8f4ea', 8) for a in np.linspace(0, TAU, 25)[:-1]]
def book(k):
    y = base(k, sq=True)
    with k.at(0, y + .26, 0, 0, 1, -.95):
        W, H, D = .25, .36, .05
        for s in (-1, 1):
            k.box(s * .005 if 0 else 0, 0, s * D / 2, W * 2 if 0 else W, .001, .001, 'plain') if 0 else None
        k.box(0, -H / 2, -D / 2 - .008, W, H, .014, 'hide', '5a1c18', bev=.005); k.box(0, -H / 2, D / 2 + .008, W, H, .014, 'hide', '5a1c18', bev=.005); k.box(.006, -H / 2 + .012, 0, W - .022, H - .024, D + .002, 'curtain' if 0 else 'linen', 'e8dcb8', bev=.002)
        k.lathe(-W / 2, -H / 2, 0, [(D / 2 + .014, 0), (D / 2 + .014, H)], 'hide', '5a1c18', 20, arc=pi, a0=pi / 2); [k.lathe(-W / 2, -H / 2 + h, 0, [(D / 2 + .015, 0), (D / 2 + .021, .008), (D / 2 + .021, .014), (D / 2 + .015, .022)], 'hide', '6a2a20', 20, arc=pi, a0=pi / 2, cap=False) for h in (.05, .13, .21, .29)]
        z = D / 2 + .017
        for sx in (-1, 1):
            for sy in (-1, 1): k.prism([(0, 0), (.05 * -sx, 0), (.034 * -sx, .016 * -sy), (.016 * -sx, .034 * -sy), (0, .05 * -sy)][::(1 if sx * sy < 0 else -1)], z - .004, z + .004, 'gold', None, sx * W / 2 * 1.0, sy * H / 2); k.dome(sx * (W / 2 - .018), sy * (H / 2 - .018), z + .002, .008, 'gold', None, 12, 1, True, 5)
        k.ring(0, 0, z, .055, .006, 'gold', None, 36, pi / 2, 6); k.ring(0, 0, z, .036, .003, 'gold', None, 30, pi / 2, 6); k.dome(0, 0, z, .022, 'stained', '1c48c0', 18, 1, True, 6); [k.beam((cos(a) * .026, sin(a) * .026, z), (cos(a) * .074, sin(a) * .074, z), .008, .005, 'gold') for a in np.linspace(0, TAU, 9)[:-1]]
        for a, b in (((-W / 2 + .02, -H / 2 + .06), (-W / 2 + .02, H / 2 - .06)), ((W / 2 - .02, -H / 2 + .06), (W / 2 - .02, H / 2 - .06)), ((-W / 2 + .06, -H / 2 + .02), (W / 2 - .06, -H / 2 + .02)), ((-W / 2 + .06, H / 2 - .02), (W / 2 - .06, H / 2 - .02))): k.tube([(*a, z - .001), (*b, z - .001)], .0025, 'gold', None, 5)
        for h in (-.09, .09): k.box(W / 2 + .004, h - .013, 0, .010, .026, D + .034, 'gold', None, bev=.003)
    k.prism([(-.15, 0), (.15, 0), (.10, .02), (-.10, .02)], -.02, .02, 'timber', '3a2418', 0, y); k.beam((-.09, y + .02, .16), (-.09, y + .05, .06), .02, None, 'timber', '3a2418'); k.beam((.09, y + .02, .16), (.09, y + .05, .06), .02, None, 'timber', '3a2418'); k.beam((0, y, -.16), (0, y + .30, -.05), .03, None, 'timber', '3a2418'); k.box(0, y + .02, .165, .26, .035, .02, 'timber', '3a2418', bev=.004)
def banner(k):
    y = base(k); k.lathe(0, y - .02, 0, [(.05, 0), (.045, .04), (.02, .06)], 'gold', None, 20); k.beam((0, y, 0), (0, y + .92, 0), .018, None, 'timber', '4a2f1e'); k.lathe(0, y + .92, 0, [(.014, 0), (.024, .012), (.012, .026), (.026, .045), (.018, .075), (0, .12)], 'gold', None, 16); k.beam((-.21, y + .86, .012), (.21, y + .86, .012), .016, None, 'gold'); [k.ball(s * .215, y + .86, .012, .017, 'gold', None, 12) for s in (-1, 1)]
    nu, nv = (26, 26) if k.q == 0 else (10, 10); P = []; N = []; F = []
    for j in range(nv + 1):
        for i in range(nu + 1): u, v = i / nu, j / nv; x = (u - .5) * .38; yy = y + .85 - v * (.52 + .09 * abs(math.sin(u * pi * 2.5))); z = .022 + .026 * v * sin(u * 11 + v * 2) + .02 * v; P.append((x, yy, z)); d = .026 * v * cos(u * 11 + v * 2) * 11 / .38; N.append((-d, .02, 1))
    for j in range(nv):
        for i in range(nu): a = j * (nu + 1) + i; F += [(a, a + nu + 1, a + nu + 2), (a, a + nu + 2, a + 1)]
    P, N, F = np.array(P), np.array(N, float), np.array(F); N /= np.linalg.norm(N, axis=1)[:, None]; k.emit(P, N, F[:, ::-1], 'velvet', '8a1826'); k.emit(P - N * .004, -N, F, 'velvet', '4a0c14')
    def on(u, v, o=.004): i, j = int(round(u * nu)), int(round(v * nv)); q = j * (nu + 1) + i; return tuple(P[q] + N[q] * o)
    k.tube([on(0, t) for t in np.linspace(0, 1, 12)], .006, 'gold', None, 6); k.tube([on(1, t) for t in np.linspace(0, 1, 12)], .006, 'gold', None, 6); k.tube([on(t, 1) for t in np.linspace(0, 1, nu + 1)], .006, 'gold', None, 6)
    c = on(.5, .42, 0); k.ring(c[0], c[1], c[2] + .014, .075, .007, 'gold', None, 36, pi / 2, 6)
    with k.at(c[0], c[1] - .06, c[2]): k.prism([(0, 0), (.028, .03), (.05, .075), (.035, .10), (.022, .085), (.012, .12), (0, .10), (-.012, .12), (-.022, .085), (-.035, .10), (-.05, .075), (-.028, .03)], .008, .018, 'gold')
    [k.tube([on(t, 1, 0), (on(t, 1, 0)[0], on(t, 1, 0)[1] - .03, on(t, 1, 0)[2])], .004, 'gold', None, 5) for t in np.linspace(0, 1, 20)]
def astrolabe(k):
    y = base(k); stand(k, y, .12); 
    with k.at(0, y + .36, 0):
        k.ring(0, 0, 0, .215, .014, 'gold', None, 72, pi / 2, 10); k.lathe(0, 0, 0, [(0, -.006)], 'gold') if 0 else None
        with k.at(0, 0, 0, 0, 1, pi / 2): k.lathe(0, -.007, 0, [(.205, 0), (.205, .010), (0, .010)], 'bronze', 'c09040', 72); k.lathe(0, -.010, 0, [(.205, 0), (0, -.0005)], 'bronze', 'c09040', 72)
        for i in range(72): a = TAU * i / 72; r = .178 if i % 6 else .168; k.beam((cos(a) * r, sin(a) * r, .005), (cos(a) * .200, sin(a) * .200, .005), .0024 if i % 6 else .004, .002, 'plain', '3a2410')
        k.ring(0, 0, .005, .165, .003, 'plain', '3a2410', 60, pi / 2, 5); k.ring(.0, .030, .008, .095, .0055, 'gold', None, 48, pi / 2, 6); k.ring(0, 0, .008, .135, .005, 'gold', None, 56, pi / 2, 6); k.beam((-.135, 0, .008), (.135, 0, .008), .008, .004, 'gold')
        for i in range(13): a = TAU * i / 13 + .3; r0 = .098; x, z_ = cos(a) * r0, .030 + sin(a) * r0; k.tube([(x, z_, .010), (x + cos(a + .5) * .014, z_ + sin(a + .5) * .014, .010), (x + cos(a) * .030, z_ + sin(a) * .030, .010)], .003, 'gold', None, 5, r1=.0012)
        with k.at(0, 0, .014, 0, 1, 0, .62): k.prism([(-.200, -.004), (-.19, -.012), (-.03, -.010), (0, -.020), (.03, -.010), (.19, -.012), (.200, -.004), (.200, .004), (.03, .010), (0, .020), (-.03, .010), (-.200, .004)], 0, .005, 'gold'); [k.box(s * .155, -.014, .005, .010, .028, .020, 'gold', None, bev=.001) for s in (-1, 1)]
        k.dome(0, 0, .018, .014, 'gold', None, 16, 1, True, 6); k.prism([(-.05, .205), (.05, .205), (.035, .245), (.015, .262), (-.015, .262), (-.035, .245)], -.008, .008, 'gold'); k.ring(0, .285, 0, .025, .006, 'gold', None, 24, pi / 2, 8)
def painting(k):
    y = base(k, sq=True); k.beam((-.13, y, .06), (0, y + .72, -.06), .02, None, 'timber', '4a2f1e'); k.beam((.13, y, .06), (0, y + .72, -.06), .02, None, 'timber', '4a2f1e'); k.beam((0, y, -.16), (0, y + .70, -.06), .02, None, 'timber', '4a2f1e'); k.box(0, y + .10, .055, .34, .022, .05, 'timber', '4a2f1e', bev=.004)
    with k.at(0, y + .125, .045, 0, 1, -.15):
        W, H = .40, .50; k.box(0, 0, -.012, W, H, .012, 'timber', '3a2418', bev=0)
        for a, b in (((-W / 2, 0), (W / 2, 0)), ((-W / 2, H), (W / 2, H)), ((-W / 2, 0), (-W / 2, H)), ((W / 2, 0), (W / 2, H))): k.beam((*a, 0), (*b, 0), .040, .030, 'gold', None, .008); k.tube([(a[0] * .93, a[1] if a[0] * b[0] < 0 else a[1], .016), (b[0] * .93, b[1], .016)], .006, 'gold', None, 6)
        for sx in (-1, 1): [k.dome(sx * W / 2, yy, .010, .034, 'gold', None, 14, 1, True, 5) for yy in (0, H)]
        for i in range(9): t = (i + .5) / 9; [k.dome((t - .5) * W, yy, .014, .012, 'gold', None, 10, 1, True, 4) for yy in (0, H)]; [k.dome(sx * W / 2, t * H, .014, .012, 'gold', None, 10, 1, True, 4) for sx in (-1, 1)]
        def d(cx, cy, rx, ry, c, z, n=28, a0=0., a1=TAU): k.poly([(cx + cos(a) * rx, cy + sin(a) * ry, z) for a in np.linspace(a0, a1, n + 1)[:-1 if a1 - a0 > 6 else None]], 'plain', c)
        w, h = W / 2 - .018, H; k.poly([(-w, .018, .002), (w, .018, .002), (w, H * .46, .002), (-w, H * .46, .002)], 'plain', '4a4a2e'); k.poly([(-w, H * .46, .002), (w, H * .46, .002), (w, H - .018, .002), (-w, H - .018, .002)], 'plain', '8a7a52'); k.poly([(-w, H * .46, .003), (-.06, H * .46, .003), (-.10, H * .56, .003), (-.14, H * .53, .003), (-w, H * .60, .003)], 'plain', '5a6a5e'); k.poly([(.05, H * .46, .003), (w, H * .46, .003), (w, H * .62, .003), (.13, H * .55, .003), (.09, H * .57, .003)], 'plain', '566656')
        d(0, .245, .082, .115, '1e120c', .004); k.poly([(-.135, .018, .005), (.135, .018, .005), (.12, .13, .005), (.05, .185, .005), (-.05, .185, .005), (-.12, .13, .005)], 'plain', '5a1420'); k.poly([(-.05, .185, .0055), (.05, .185, .0055), (.03, .125, .0055), (0, .110, .0055), (-.03, .125, .0055)], 'plain', 'd8b088'); d(0, .215, .024, .05, 'c89a70', .006); d(0, .285, .050, .066, 'e0b890', .0065); d(.012, .285, .038, .060, 'e8c49c', .0068); d(0, .342, .055, .026, '1e120c', .0072)
        for s in (-1, 1): d(s * .019, .293, .0105, .0048, 'f4ece0', .0075, 14); d(s * .019, .293, .0048, .0048, '2a1a10', .0080, 12); k.tube([(s * .008, .306, .0078), (s * .02, .310, .0078), (s * .032, .304, .0078)], .0016, 'plain', '2a1a10', 4)
        k.tube([(.001, .300, .0080), (.005, .274, .0084), (-.004, .271, .0080)], .0016, 'plain', 'a87850', 4); d(0, .254, .0125, .0040, 'a8483c', .0078, 14); k.tube([(-.045, .186, .008), (-.02, .160, .008), (0, .152, .008), (.02, .160, .008), (.045, .186, .008)], .003, 'gold', None, 5); k.lathe(0, .143, .008, [(0, -.010), (.008, 0), (0, .010)], 'stained', '1c48c0', 8); d(-.02, .055, .055, .022, 'd8b088', .0072); d(.03, .048, .05, .018, 'cfa47c', .0076)
def clock(k):
    y = base(k); g = 'gold'; k.box(0, y - .01, 0, .30, .03, .18, 'timber', '3a2418', bev=.006); k.box(0, y + .02, 0, .26, .014, .15, g, None, bev=.004)
    for sx in (-1, 1):
        for sz in (-1, 1): k.lathe(sx * .10, y + .034, sz * .05, [(.018, 0), (.018, .012), (.010, .02), (.009, .16), (.018, .17), (.018, .18)], g, None, 14)
    k.box(0, y + .214, 0, .26, .016, .15, g, None, bev=.004)
    k.tube([(0, y + .21, 0), (0, y + .10, .0)], .003, g, None, 6); 
    with k.at(0, y + .09, 0, 0, 1, pi / 2): k.lathe(0, -.006, 0, [(0, 0), (.034, .002), (.034, .010), (0, .012)], g, None, 28)
    with k.at(0, y + .39, 0):
        with k.at(0, 0, 0, 0, 1, pi / 2): k.lathe(0, -.05, 0, [(0, 0), (.13, 0), (.150, .012), (.150, .085), (.158, .094), (.150, .104), (.128, .104)], g, None, 56, cap=False); k.lathe(0, .052, 0, [(.13, 0), (0, .001)], 'marble', 'f4eedc', 48)
        for i in range(12): a = TAU * i / 12; r = .098; k.beam((sin(a) * r, cos(a) * r, .0545), (sin(a) * .118, cos(a) * .118, .0545), .010 if i % 3 == 0 else .005, .003, 'plain', '14100e')
        [k.beam((sin(a) * .121, cos(a) * .121, .0545), (sin(a) * .125, cos(a) * .125, .0545), .0018, .002, 'plain', '14100e') for a in np.linspace(0, TAU, 61)[:-1]]
        k.prism([(-.004, -.02), (.004, -.02), (.006, .05), (0, .068), (-.006, .05)], .057, .060, 'plain', '14202e'); 
        with k.at(0, 0, 0, 0, 1, 0, -1.15): k.prism([(-.003, -.024), (.003, -.024), (.0045, .08), (0, .102), (-.0045, .08)], .061, .063, 'plain', '14202e')
        k.dome(0, 0, .063, .008, g, None, 12, 1, True, 5); k.lathe(0, .150, 0, [(.05, 0), (.055, .012), (.03, .022), (.022, .05), (.034, .062), (.02, .082), (0, .11)], g, None, 24)
        for s in (-1, 1): k.tube([(s * .09, -.165, .0), (s * .165, -.12, 0), (s * .20, -.03, 0), (s * .178, .05, 0), (s * .19, .10, 0), (s * .165, .12, 0)], .013, g, None, 10, r1=.007); k.ball(s * .163, .122, 0, .014, g, None, 12)
def crystal(k):
    y = base(k, cus=False); k.lathe(0, y - .04, 0, [(.20, 0), (.21, .02), (.17, .045), (.11, .05)], 'steel', '4a5058', 48); k.ring(0, y - .015, 0, .205, .006, 'neon', '6ae0ff', 60, 0, 6); k.ring(0, y + .012, 0, .13, .005, 'neon', '6ae0ff', 48, 0, 6)
    for i in range(3): a = TAU * i / 3 + .3; k.tube([(cos(a) * .15, y, sin(a) * .15), (cos(a) * .20, y + .10, sin(a) * .20), (cos(a) * .16, y + .20, sin(a) * .16), (cos(a) * .105, y + .235, sin(a) * .105)], .012, 'steel', 'c8d0d8', 8, r1=.006)
    with k.at(0, y + .38, 0):
        n = 6; R = .092; T = [(0, .26), (R * .72, .12), (R, .02), (R * .88, -.12), (0, -.24)]
        for i in range(n):
            a, b = TAU * i / n, TAU * (i + 1) / n
            for (r0, h0), (r1, h1) in zip(T[:-1], T[1:]):
                Q = [(cos(a) * r0, h0, sin(a) * r0), (cos(b) * r0, h0, sin(b) * r0), (cos(b) * r1, h1, sin(b) * r1), (cos(a) * r1, h1, sin(a) * r1)]; Q = [q for j, q in enumerate(Q) if j == 0 or q != Q[j - 1]]; Q = Q[:-1] if Q[0] == Q[-1] else Q; k.poly(Q, 'energy' if i % 2 else 'neon', ('7ae4ff', '4aa8f0', 'a8f0ff')[i % 3])
        for i in range(9): a = i * 2.4; h = -.16 + i * .038; r = .15 + .03 * sin(i * 2.); k.lathe(cos(a) * r, h, sin(a) * r, [(0, -.022), (.010, 0), (0, .022)], 'neon', 'a8f0ff', 5)
        k.ring(0, .02, 0, .165, .004, 'neon', '6ae0ff', 56, .35, 6); k.ring(0, .02, 0, .185, .003, 'steel', 'c8d0d8', 56, -.5, 6)
def core(k):
    y = base(k, cus=False); k.lathe(0, y - .04, 0, [(.22, 0), (.23, .02), (.18, .05), (.10, .08), (.06, .13), (.075, .145), (0, .145)], 'steel', '3a4048', 48); k.ring(0, y - .012, 0, .222, .006, 'neon', 'ffb050', 60, 0, 6)
    with k.at(0, y + .38, 0):
        k.dome(0, 0, 0, .115, 'neon', 'ffc870', 40, 1, True, 14); r = np.random.default_rng(3)
        for i in range(5): a, b = r.uniform(0, TAU), r.uniform(-1, 1); pts = [(cos(a + t * 1.2) * cos(b + t * .5) * .121, sin(b + t * .5) * .121, sin(a + t * 1.2) * cos(b + t * .5) * .121) for t in np.linspace(0, 1, 12)]; k.tube(pts, .008, 'energy', 'ff7a30', 6, r1=.003)
        for R, t, rx, rz in ((.19, .012, .5, .2), (.215, .010, -.7, .5), (.24, .009, 1.35, -.3)):
            with k.at(0, 0, 0, 0, 1, 0, rz): k.ring(0, 0, 0, R, t, 'gold' if R < .2 else 'steel', None if R < .2 else 'c8d0d8', 64, rx, 8)
            for i in range(6): a = TAU * i / 6; k.ball(cos(a) * R, 0, sin(a) * R, .001, 'gold') if 0 else None
        for i in range(3): a = TAU * i / 3; k.tube([(cos(a) * .06, -.27, sin(a) * .06), (cos(a) * .26, -.16, sin(a) * .26), (cos(a) * .285, .02, sin(a) * .285), (cos(a) * .25, .16, sin(a) * .25)], .013, 'steel', '8a929a', 8, r1=.006); k.ball(cos(a) * .25, .165, sin(a) * .25, .014, 'neon', 'ffb050', 12)
LIST = [('rel_lanza', spear, ()), ('rel_idolo', idol, ()), ('rel_vasija', vase, ()), ('rel_mascara', mask, ()), ('rel_tablilla', tablet, ()), ('rel_espada', sword, ()), ('rel_corona', crown, ()), ('rel_casco', helm, ()), ('rel_caliz', chalice, ()), ('rel_libro', book, ()), ('rel_estandarte', banner, ()), ('rel_astrolabio', astrolabe, ()), ('rel_cuadro', painting, ()), ('rel_reloj', clock, ()), ('rel_cristal', crystal, ()), ('rel_nucleo', core, ())]

def ruin(k, t):
    """Escombros de un edificio caido; t: 0 madera, 1 piedra, 2 hormigon"""
    r = k.r; W, C = (('timber', '2a201a'), ('rubble', '8d8478'), ('concrete', '8b8a86'))[t]
    for i in range(9): a = r.uniform(0, TAU); d = r.uniform(0, .55); h = r.uniform(.07, .20) * (1.25 - d); k.rock(cos(a) * d, 0, sin(a) * d, r.uniform(.22, .42), h, r.uniform(.22, .42), ('dirt_', 'rubble', 'concrete')[t], ('5a4a3a', C, C)[t], int(r.integers(999)), 2, .35)
    for i in range(16 if t else 22):
        a, b = r.uniform(0, TAU), r.uniform(0, TAU); d = r.uniform(0, .6); L = r.uniform(.2, .55); y = r.uniform(.03, .16); q = r.uniform(-.05, .30)
        x, z = cos(a) * d, sin(a) * d; k.beam((x, y, z), (x + cos(b) * L, y + max(0, q), z + sin(b) * L), r.uniform(.022, .042), None, 'timber' if t < 2 or i % 2 else 'steel', ('1c1612', '3a2a20', '241a14')[i % 3] if t < 2 or i % 2 else '6a4a38')
    for i in range((5, 14, 9)[t]):
        a = r.uniform(0, TAU); d = r.uniform(.2, .78)
        with k.at(cos(a) * d, .02, sin(a) * d, r.uniform(0, TAU), 1, r.uniform(-.3, .3)): w = r.uniform(.05, .13); k.box(0, 0, 0, w * 1.5, w * .8, w, (('planks', '3a2e24'), ('ashlar', None), ('concrete', None))[t][0], (('planks', '3a2e24'), ('ashlar', None), ('concrete', None))[t][1], bev=.008)
    if t:      # muro que sigue en pie
        m = ('brick' if t == 1 else 'concpanel')
        with k.at(-.62, 0, 0, pi / 2): k.prism([(-.5, 0), (.5, 0), (.5, .26), (.38, .30), (.30, .47), (.12, .42), (.05, .58), (-.14, .55), (-.2, .36), (-.36, .40), (-.5, .22)], -.045, .045, m, None)
        with k.at(.1, 0, -.66): k.prism([(-.6, 0), (.35, 0), (.33, .14), (.16, .20), (.05, .16), (-.12, .34), (-.3, .30), (-.42, .50), (-.6, .52)], -.045, .045, m, None)
    k.mark('smoke', .1, .2, .05); k.mark('smoke', -.3, .15, .3)
    if t != 1: k.mark('fire', .25, .12, -.2)
LIST += [(f'ruina{t}', ruin, (t,)) for t in range(3)]
