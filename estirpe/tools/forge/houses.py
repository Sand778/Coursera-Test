"""Casas de cada era. st: 0 Europa, 1 Asia oriental, 2 Africa y zonas aridas, 3 America y Oceania."""
from kit import *
STUC = ['e8dcc2', 'dfc49a', 'd9a88a', 'cfd0b4', 'e3d3b0', 'c98f6a', 'e9e4d6']
def dark(h, k): return ''.join('%02x' % int(min(255, int(h[i:i+2], 16) * k)) for i in (0, 2, 4))

def h1(k, w, d, h, t, st):
    if t == 0 or t == 2:                     # tienda conica de pieles
        R = w * .5; H = h * 2.05; hd = ['a87b52', 'b48a5e', '95704c'][t]
        k.lathe(0, 0, 0, [(R * 1.02, 0), (R * .86, H * .16), (R * .55, H * .48), (R * .25, H * .78), (R * .10, H * .93)], 'hide', hd, 13, wob=.028, cap=False)
        for i in range(7): a = i * TAU / 7 + .2; k.beam((math.cos(a) * R * .16, H * .84, math.sin(a) * R * .16), (-math.cos(a) * R * .26, H * 1.14, -math.sin(a) * R * .26), .017, None, 'timber', '6b4f35', 0)
        k.poly([(-R * .30, 0, R * .985), (R * .30, 0, R * .985), (R * .07, H * .42, R * .64)], 'plain', '1f1712'); k.poly([(R * .30, 0, R * 1.0), (R * .62, 0, R * 1.02), (R * .09, H * .43, R * .66)], 'hide', dark(hd, .8), two=True)
        for i in range(15): a = i * TAU / 15; (abs(((a - PI/2 + PI) % TAU) - PI) > .4) and k.rock(math.cos(a) * R * 1.03, 0, math.sin(a) * R * 1.03, .085, .06, .075, 'rock', None, n=0)
        if k.q == 0:
            for i in range(5): a = 2.4 + i * .28; k.beam((math.cos(a) * R * .74, H * .30, math.sin(a) * R * .74), (math.cos(a) * R * .70, H * .36, math.sin(a) * R * .70), .03, .012, 'neon' if 0 else 'plain', 'b4402a', 0)
    else:                                    # cabana de ramas y huesos
        R = w * .52; k.lathe(0, 0, 0, [(R, 0), (R * .97, h * .5), (R * .8, h * .95), (R * .5, h * 1.28), (R * .15, h * 1.42), (0, h * 1.44)], 'thatch', '9a7f4c', 15, wob=.03, cap=False)
        for i in range(9): a = i * TAU / 9 + .35; p = [(math.cos(a) * R * r, y, math.sin(a) * R * r) for r, y in ((1.05, 0), (1.03, h * .5), (.86, h * .98), (.52, h * 1.34), (.1, h * 1.52))]; k.tube(p, .019, 'timber' if i % 3 else 'plain', '6b4f35' if i % 3 else 'd9cfb6', 5)
        k.at(0, 0, R * .86); k.box(0, 0, .06, .26, h * .82, .2, 'thatch', '8a7040', bev=.03); k.poly([(-.085, 0, .165), (.085, 0, .165), (.07, h * .66, .165), (-.07, h * .66, .165)], 'plain', '1f1712')
        for q in (-1, 1): k.tube([(q * .13, 0, .17), (q * .14, h * .5, .19), (q * .03, h * .92, .17)], .018, 'plain', 'dcd2ba', 6)
        k.M = k.st.pop()

def h2(k, w, d, h, t, st):
    c = ['c49a68', 'd2ad7a', 'b98d5c'][t]; W = 'daub' if t != 1 else 'stucco'
    if st == 1:
        k.box(0, 0, 0, w, .07, d, 'rubble'); k.box(0, .07, 0, w * .92, h * .85, d * .88, 'daub', 'b98f60'); k.gable(0, h * .85 + .07, 0, w * .95, h * .85, d * .9, 'thatch', None, ('wattle', None), .13, t == 1, .04, .03, 5); k.door(0, .07, d * .44, .17, h * .6)
        for q in (-1, 1): k.win(q * w * .3, .07 + h * .35, d * .44, .11, .1, 0, 'panewood', 'timber')
        return
    k.box(0, 0, 0, w, h, d, W, c, bev=.03, skip='t'); k.box(0, h - .03, 0, w * .9, .012, d * .9, 'daub', dark(c, 1.06), bev=0)
    for a, b, L in ((0, d/2 - .025, w), (0, -d/2 + .025, w)): k.box(a, h - .02, b, L - .01, .07, .05, W, c, bev=.018)
    for q in (-1, 1): k.box(q * (w/2 - .025), h - .02, 0, .05, .07, d - .09, W, c, bev=.018)
    n = max(3, int(w / .17))
    for i in range(n): x = -w/2 + w * (i + .5) / n; k.beam((x, h - .06, d/2 - .02), (x, h - .06 + k.ran(-.006, .006), d/2 + .075), .03, None, 'timber', '6b4a30', 0)
    if t != 2:
        uw, ud, uh = w * .5, d * .56, h * .74; ux, uz = -w * .22, -d * .19; k.box(ux, h - .02, uz, uw, uh, ud, W, dark(c, 1.05), bev=.028); k.box(ux, h + uh - .03, uz, uw * .86, .02, ud * .86, 'daub', dark(c, .9), bev=0); k.door(ux + .02, h - .02, uz + ud/2, .13, uh * .66)
        for i in range(3): k.beam((ux - uw * .35 + i * uw * .35, h + uh * .82, uz + ud/2 - .02), (ux - uw * .35 + i * uw * .35, h + uh * .82, uz + ud/2 + .06), .026, None, 'timber', '6b4a30', 0)
        k.win(ux + uw/2, h + uh * .4, uz, .09, .09, PI/2, 'panewood', 'timber')
        for q in (0, 1): k.beam((w * .28 + q * .1, h * .0, d/2 + .1), (w * .28 + q * .1, h + .13, d/2 - .06), .018, None, 'timber', None, 0)
        if k.q == 0: [k.beam((w * .28, h * i / 6, d/2 + .1 - .15 * i / 6), (w * .28 + .1, h * i / 6, d/2 + .1 - .15 * i / 6), .014, None, 'timber', None, 0) for i in range(1, 7)]
        for q in ((w * .12, d * .12), (w * .42, d * .12), (w * .12, d * .42), (w * .42, d * .42)): k.beam((q[0], h, q[1]), (q[0], h + .27, q[1]), .018, None, 'timber', None, 0)
        k.slope((w * .08, h + .26, d * .46), (w * .46, h + .26, d * .46), (w * .46, h + .29, d * .08), (w * .08, h + .29, d * .08), 'wattle', None, 1, 2, .012, sag=.015)
    k.door(-w * .18, 0, d/2, .16, h * .66, 0, 'boards', '6b4a30'); k.win(w * .12, h * .42, d/2, .1, .1, 0, 'panewood', 'timber'); k.win(-w/2, h * .45, 0, .1, .09, -PI/2, 'panewood', 'timber')
    for i in range(2 + t): k.pot(w * .3 - i * .1, d/2 + .07, .11 + .03 * (i % 2), 0 if t == 2 else 0, ['a8633f', 'b88a5a', '8a5a3c'][i % 3])
    if t == 2: k.pot(-w * .3, -d * .2, .12, h); k.cloth((-w * .4, h + .22, d * .3), (w * .4, h + .22, d * .3), (w * .4, h + .02, d * .3), (-w * .4, h + .02, d * .3), 'linen', '3f7f86', 6, 2, (0, 0, .03), .5); [k.beam((q * w * .42, h, d * .3), (q * w * .42, h + .25, d * .3), .014, None, 'timber', None, 0) for q in (-1, 1)]

def h3(k, w, d, h, t, st):
    if t == 1 or st == 1:                    # casa larga con paja
        k.box(0, 0, 0, w * 1.02, .06, d * .92, 'rubble', '8f8a7e'); k.box(0, .05, 0, w, h * .72, d * .86, 'daub', 'cdbb98' if st != 2 else 'c08a58'); n = max(3, int(w / .24))
        for i in range(n + 1): x = -w/2 + w * i / n; [k.beam((x, 0, q * d * .435), (x, h * .8, q * d * .435), .034, None, 'timber', '5d4330') for q in (-1, 1)]
        k.gable(0, h * .72 + .05, 0, w, h * 1.02, d * .86, 'thatch', None, ('wattle', None), .12, False, .05, .035, 5); k.door(0, .02, d * .435, .18, h * .62, step=('rubble', None)); k.win(w * .3, h * .36, d * .435, .1, .1, 0, 'panewood', 'timber'); k.win(-w * .3, h * .36, d * .435, .1, .1, 0, 'panewood', 'timber')
        for q in (-1, 1): k.beam((q * (w/2 + .11), h * 1.62, .06), (q * (w/2 + .11), h * 1.98, -.07), .022, None, 'timber', None, 0); k.beam((q * (w/2 + .11), h * 1.62, -.06), (q * (w/2 + .11), h * 1.98, .07), .022, None, 'timber', None, 0)
    else:                                    # casa redonda
        R = min(w, d) * .5; k.lathe(0, 0, 0, [(R * 1.05, 0), (R * 1.04, .06), (R * .98, .07)], 'rubble', None, 20); k.lathe(0, .06, 0, [(R * .97, 0), (R * .95, h * .72)], 'wattle' if t else 'daub', None if t else 'd3c09a', 20, cap=False)
        for i in range(12): a = (i + .5) * TAU / 12; k.beam((math.cos(a) * R * .98, 0, math.sin(a) * R * .98), (math.cos(a) * R * .97, h * .78, math.sin(a) * R * .97), .034, None, 'timber', '5d4330')
        k.lathe(0, h * .70, 0, [(R * 1.30, -.05), (R * 1.33, .0), (R * 1.0, h * .42), (R * .66, h * .82), (R * .64, h * .86), (R * .34, h * 1.24), (R * .32, h * 1.28), (R * .10, h * 1.52), (0, h * 1.58)], 'thatch', None, 22, wob=.012, cap=False); k.lathe(0, h * .66, 0, [(R * 1.28, 0), (R * .9, .06)], 'thatch', '5a4626', 16, cap=False)
        k.lathe(0, h * 2.18, 0, [(R * .14, 0), (R * .16, .04), (R * .06, .1), (0, .14)], 'thatch', 'b08c50', 9); k.box(0, 0, R * .98, .27, h * .74, .16, 'daub', 'd3c09a'); k.gable(0, h * .72, R * 1.0, .34, .16, .26, 'thatch', None, ('wattle', None), .05, True, 0, .03, 2, raft=False); k.door(0, 0, R * .98 + .08, .16, h * .62, 0, 'boards', '5b4030')
        for i in range(3): a = .5 + i * 2.1; k.win(math.cos(a) * R * .97, h * .34, math.sin(a) * R * .97, .085, .085, PI/2 - a, 'panewood', 'timber') if abs(a - PI/2) > .5 else None
    k.barrel(-w * .42, d * .55, .05, .11) if t != 2 else k.logpile(-w * .45, d * .42, 3, .3, .034, PI/2)

def h4(k, w, d, h, t, st):
    wa = ['ece2cc', 'e6cfa6', 'e2b99a'][t]
    if st == 1:
        k.box(0, 0, 0, w * 1.04, .08, d * 1.02, 'flag'); k.box(0, .08, -d * .06, w * .86, h * .92, d * .72, 'stucco', 'efe8d8'); [k.beam((-w * .43 + w * .86 * i / 4, .08, d * .37), (-w * .43 + w * .86 * i / 4, h + .06, d * .37), .045, None, 'timber', '8a3a2a') for i in range(5)]; [k.beam((-w * .43 + w * .86 * i / 4, .08, d * .305), (-w * .43 + w * .86 * i / 4, h, d * .305), .03, None, 'timber', '8a3a2a', 0) for i in range(5)]
        k.hip(0, h + .06, 0, w * .92, h * .8, d * .84, 'tileround', '5c6066', .14, curl=.09, ridge=w * .45, tip=('tileround', '5c6066')); k.door(0, .08, d * .30, .2, h * .66, 0, 'boards', '7a3526', double=True); [k.win(q * w * .27, h * .38, d * .30, .16, .2, 0, 'panewood', 'timber', '8a3a2a') for q in (-1, 1)]; return
    H = h * (1.0 if t == 0 else 2.0 if t == 1 else 1.12)
    k.box(0, 0, 0, w, H, d, 'stucco' if t != 1 else 'brickpale', wa if t != 1 else 'cfa27c'); k.box(0, 0, 0, w + .012, h * .32, d + .012, 'stucco', '9a4636', bev=.004); k.box(0, H - .035, 0, w + .03, .03, d + .03, 'ashlar', 'e3d7bd', bev=.004)
    if t == 0:                               # domus con patio
        k.hip(0, H, 0, w, h * .55, d, 'tileround', None, .07, ridge=w * .34); k.box(0, H * .98, 0, w * .36, h * .42, d * .34, 'stucco', wa); k.box(0, H * .98 + h * .42, 0, w * .4, .02, d * .38, 'tileflat', None); k.poly([(-w * .13, H + h * .445, d * .11), (w * .13, H + h * .445, d * .11), (w * .13, H + h * .445, -d * .11), (-w * .13, H + h * .445, -d * .11)], 'plain', '4a7f8a')
        [k.column(q * w * .16, 0, d/2 + .1, h * .86, .032, 'marble', order='doric') for q in (-1, 1)]; k.box(0, h * .86, d/2 + .06, w * .46, .05, .18, 'marble'); k.gable(0, h * .9, d/2 + .06, w * .46, .13, .2, 'tileround', None, ('stucco', wa), .03, True, rows=2, barge=None, raft=False); k.door(0, 0, d/2, .18, h * .68, 0, 'boards', '7a3526', double=True, step=('ashlar', None))
    elif t == 1:                             # insula de tres plantas
        k.gable(0, H, 0, w, h * .5, d, 'tileround', None, ('brickpale', 'cfa27c'), .07); n = 4
        for i in range(n): x = -w/2 + w * (i + .5) / n; (k.niche(x, 0, d/2, .2, h * .6, 0, '2a211b', ('brickpale', None)) if i != 1 else k.door(x, 0, d/2, .16, h * .58))
        for j in range(2): [k.win(-w/2 + w * (i + .5) / n, h * (.92 + j * .55), d/2, .12, .19, 0, 'panewood', 'timber', None, ('ashlar', None), shut='6f4a30' if (i + j) % 2 else None) for i in range(n)]; [k.win(q * w/2, h * (.92 + j * .55), z, .12, .18, q * PI/2, 'panewood', 'timber', None, ('ashlar', None)) for q in (-1, 1) for z in (-d * .22, d * .22)]
        k.box(0, h * .80, d/2 + .07, w * .94, .025, .15, 'boards'); [k.beam((-w * .45 + w * .9 * i / 8, h * .82, d/2 + .135), (-w * .45 + w * .9 * i / 8, h * .98, d/2 + .135), .014, None, 'timber', None, 0) for i in range(9)]; k.beam((-w * .46, h * .985, d/2 + .135), (w * .46, h * .985, d/2 + .135), .02, None, 'timber', None, 0); k.slope((-w * .3, h * .6, d/2 + .22), (w * .1, h * .6, d/2 + .22), (w * .1, h * .72, d/2), (-w * .3, h * .72, d/2), 'linen', 'b5483a', 1, 3, .006, sag=.01)
        return
    else:                                    # villa con portico
        k.gable(0, H, -d * .1, w, h * .5, d * .8, 'tileround', None, ('stucco', wa), .06); k.colonnade((-w * .44, d * .46), (w * .44, d * .46), 5, 0, h * .84, .033, order='doric'); k.box(0, h * .84, d * .46, w * .98, .055, .1, 'marble'); k.slope((-w/2 - .03, h * .9, d * .53), (w/2 + .03, h * .9, d * .53), (w/2 + .03, h * 1.1, d * .28), (-w/2 - .03, h * 1.1, d * .28), 'tileround', None, 3)
        k.door(0, 0, d/2, .17, h * .66, 0, 'boards', '7a3526', double=True)
    for q in (-1, 1): k.win(q * w * .33, h * .4, d/2, .11, .17, 0, 'panewood', 'timber', None, ('ashlar', None)); [k.win(q * w/2, h * .42, z, .11, .16, q * PI/2, 'panewood', 'timber', None, ('ashlar', None), shut='6f4a30') for z in (-d * .24, d * .22)]
    k.pot(w * .42, d/2 + .08, .15, 0, 'b0683f', slim=True); k.pot(w * .33, d/2 + .07, .12, 0, 'a8633f', slim=True)

def _asia(k, w, d, h, t, two, roof, wood, wall):
    k.box(0, 0, 0, w * 1.06, .09, d * 1.06, 'ashlar', 'b9b0a0'); H = h * .9; n = 5
    def floor(y, W, D, H):
        k.box(0, y, 0, W * .9, H, D * .86, 'stucco', wall); [k.beam((-W * .45 + W * .9 * i / (n - 1), y, q * D * .435), (-W * .45 + W * .9 * i / (n - 1), y + H, q * D * .435), .036, None, 'timber', wood) for i in range(n) for q in (-1, 1)]; [k.beam((-W * .46, y + H * v, q * D * .44), (W * .46, y + H * v, q * D * .44), .026, None, 'timber', wood, 0) for v in (.08, .72, .96) for q in (-1, 1)]
        for i in range(n - 1): x = -W * .45 + W * .9 * (i + .5) / (n - 1); (k.door(x, y, D * .435, .15, H * .68, 0, 'panewood', None, 'timber', wood) if i in (1, 2) and y < .2 else k.win(x, y + H * .3, D * .435, .13, H * .36, 0, 'panewood', 'timber', wood)); k.win(x, y + H * .3, -D * .435, .13, H * .36, PI, 'panewood', 'timber', wood)
        for q in (-1, 1): k.win(q * W * .45, y + H * .3, 0, .16, H * .36, q * PI/2, 'panewood', 'timber', wood)
    floor(.09, w, d, H)
    if two: k.hip(0, .09 + H, 0, w * .96, h * .42, d * .94, 'tileround', roof, .13, rows=4, curl=.08, ridge=w * .5); floor(.09 + H + h * .22, w * .74, d * .72, H * .74); k.hip(0, .09 + H * 1.74 + h * .22, 0, w * .76, h * .72, d * .74, 'tileround', roof, .13, curl=.1, ridge=w * .36, tip=('tileround', roof))
    else: k.hip(0, .09 + H, 0, w * .96, h * .86, d * .92, 'tileround', roof, .14, curl=.10, ridge=w * .46, tip=('tileround', roof))
    [k.lathe(q * w * .34, .09 + H * .74, d * .52, [(.012, 0), (.03, .012), (.034, .035), (.03, .06), (.012, .072)], 'neon', 'ff6a3a', 8) for q in (-1, 1)]
def _arid(k, w, d, h, t, col, tall):
    H = h * (1.7 if tall else 1.15); W = 'daub' if t % 2 else 'stucco'; k.box(0, 0, 0, w, H, d, W, col, bev=.02, skip='t'); k.box(0, H - .05, 0, w * .92, .01, d * .92, 'daub', dark(col, .94), bev=0); k.battlement(0, H - .02, 0, w, d, W, col, .06, .07, .045)
    k.door(0, 0, d/2, .2, h * .72, 0, 'boards', '3f6f7a' if t else '6b4a30', 'stucco', 'efe6d2', True); 
    for j in range(2 if tall else 1): [k.win(-w/2 + w * (i + .5) / 4, h * (.95 if tall else .45) + j * h * .0 + (h * .02), d/2, .085, .17, 0, 'panewood', 'stucco', 'efe6d2', arch=True) for i in range(4) if tall or i in (0, 3)]
    [k.win(q * w/2, h * (.5 + .55 * j), z, .085, .16, q * PI/2, 'panewood', 'stucco', 'efe6d2', arch=True) for q in (-1, 1) for z in (-d * .22, d * .2) for j in range(2 if tall else 1)]
    n = int(w / .2); [k.beam((-w/2 + w * (i + .5) / n, H - .12, d/2 - .02), (-w/2 + w * (i + .5) / n, H - .12, d/2 + .06), .024, None, 'timber', '5b4030', 0) for i in range(n)]
    if tall: k.box(w * .1, h * .92, d/2 + .06, .3, .28, .13, 'wattle', '7a5a3a', bev=.004); k.box(w * .1, h * .92 + .28, d/2 + .06, .34, .02, .17, 'timber'); k.box(-w * .24, H - .05, -d * .2, .24, h * .75, .24, W, dark(col, 1.03)); [k.niche(-w * .24 + q * .055, H + h * .28, -d * .2 + .12, .06, .17, 0, '241d18', ('stucco', col)) for q in (-1, 1)]; k.battlement(-w * .24, H - .05 + h * .75, -d * .2, .27, .27, W, col, .05, .04, .03)
    else: k.dome(w * .16, H - .04, -d * .08, min(w, d) * .27, W, dark(col, 1.06), 16, .95); k.ball(w * .16, H - .02 + min(w, d) * .27, -d * .08, .02, 'gold', None, 6)
def _meso(k, w, d, h, t, two):
    k.box(0, 0, 0, w * 1.1, .1, d * 1.08, 'rubble', 'a59a86'); k.box(0, .1, 0, w * .96, h * .3, d * .9, 'ashlar', 'b8ab90'); k.box(0, .1 + h * .3, 0, w * .92, h * .5, d * .86, 'stucco', ['b5563a', 'e0c79a', 'd8a24a'][t]); k.box(0, .1 + h * .74, 0, w * .95, .05, d * .89, 'relief', None)
    k.gable(0, .1 + h * .8, 0, w * .94, h * 1.02, d * .88, 'thatch', None, ('wattle', None), .12, False, .03, .03, 5) if t != 2 else (k.battlement(0, .1 + h * .8, 0, w * .92, d * .86, 'ashlar', 'c9bb9a', .08, .08, .05), k.pot(.2, -.1, .12, .1 + h * .8))
    k.steps(0, 0, d * .52, .3, .1, .14, 3, 'ashlar', None); k.door(0, .1, d * .45, .17, h * .6, 0, 'velvet', '3f7f86', 'ashlar', 'd8cbae'); [k.win(q * w * .3, .1 + h * .34, d * .45, .1, .12, 0, 'panewood', 'ashlar', 'd8cbae') for q in (-1, 1)]

def h5(k, w, d, h, t, st):
    if st == 1: return _asia(k, w, d, h, t, t == 1, ['4e555c', '5a4a44', '55625a'][t], ['5b3a28', '7a2f24', '4a3426'][t], 'eee6d4')
    if st == 2: return _arid(k, w, d, h, t, ['d2ac7c', 'e6d4b2', 'c08a5c'][t], t == 1)
    if st == 3: return _meso(k, w, d, h, t, False)
    wa = ['e9dcc0', 'e0c08e', 'd9b49a'][t]; tb = ['4a3222', '3a2a20', '5b3a26'][t]; ro = [('tilescale', None), ('tileflat', '7d4a3a'), ('shingle', None)][t]; b = h * .62; j = .055; W, D = w + j * 2, d + j * 2; u = h * .72
    k.box(0, 0, 0, w, b, d, 'rubble', 'a59c8c'); [k.box(q * w/2, 0, r * d/2, .075, b, .075, 'ashlar', 'b8ad98', bev=.006) for q in (-1, 1) for r in (-1, 1)]
    k.box(0, b, 0, W, u, D, 'stucco', wa, bev=0); [k.beam((-W/2 + W * (i + .5) / 7, b - .012, r * (d/2 - .02)), (-W/2 + W * (i + .5) / 7, b - .012, r * (D/2 + .02)), .034, .036, 'timber', tb, 0) for i in range(7) for r in (-1, 1)]
    if k.q < 2:                              # entramado
        for r in (-1, 1):
            z = r * (D/2 + .004)
            for y in (b + .018, b + u * .5, b + u - .02): k.beam((-W/2, y, z), (W/2, y, z), .03 if y != b + u * .5 else .022, .026, 'timber', tb, 0)
            n = 5; [k.beam((-W/2 + W * i / n, b, z), (-W/2 + W * i / n, b + u, z), .032, .026, 'timber', tb, 0) for i in range(n + 1)]
            for i in (0, n - 1): s_ = 1 if i == 0 else -1; k.beam((-W/2 + W * (i + (0 if s_ > 0 else 1)) / n, b + .02, z), (-W/2 + W * (i + (1 if s_ > 0 else 0)) / n, b + u - .02, z), .026, .022, 'timber', tb, 0)
            x = r * (W/2 + .004)
            for y in (b + .018, b + u * .5, b + u - .02): k.beam((x, y, -D/2), (x, y, D/2), .03, .026, 'timber', tb, 0)
            m = 4; [k.beam((x, b, -D/2 + D * i / m), (x, b + u, -D/2 + D * i / m), .032, .026, 'timber', tb, 0) for i in range(m + 1)]; k.beam((x, b + .02, -D/2 + D / m), (x, b + u, -D/2), .024, .02, 'timber', tb, 0); k.beam((x, b + .02, D/2 - D / m), (x, b + u, D/2), .024, .02, 'timber', tb, 0)
    turn = t == 1; rh = h * (1.12 if not turn else 1.35); k.gable(0, b + u, 0, W, rh, D, ro[0], ro[1], ('stucco', wa), .08, turn, .03); G = (0, b + u, D/2 + .002) if turn else None
    if k.q < 2:
        for r in (-1, 1):
            L, X = (W, 0) if turn else (D, 0)
            with k.at(0, b + u, 0, 0 if turn else PI/2): z = r * ((D if turn else W)/2 + .004); k.beam((0, 0, z), (0, rh * .92, z), .028, .022, 'timber', tb, 0); k.beam((-L * .27, rh * .42, z), (L * .27, rh * .42, z), .024, .022, 'timber', tb, 0); [k.beam((q * L * .3, 0, z), (q * L * .12, rh * .42, z), .022, .02, 'timber', tb, 0) for q in (-1, 1)]; r > 0 and turn and k.win(0, rh * .16, z - .002, .12, .15, 0, 'panelead', 'timber', tb)
    k.door(-w * .2, 0, d/2, .17, b * .84, 0, 'boards', '5b3a26', 'ashlar', 'b8ad98', True, ('ashlar', None)); k.win(w * .2, b * .38, d/2, .16, .15, 0, 'panelead', 'timber', tb, ('ashlar', None), shut='5f7a4a' if t == 0 else None)
    for i in (1, 2, 3): k.win(-W/2 + W * (i + .5) / 5, b + u * .3, D/2 + .004, .13, u * .5, 0, 'panelead', 'timber', tb, box=(i == 2)); k.win(-W/2 + W * (i + .5) / 5, b + u * .3, -D/2 - .004, .13, u * .5, PI, 'panelead', 'timber', tb)
    for q in (-1, 1): k.win(q * (W/2 + .004), b + u * .3, D * .125, .12, u * .5, q * PI/2, 'panelead', 'timber', tb); k.win(q * w/2, b * .4, -d * .1, .12, .13, q * PI/2, 'panelead', 'timber', tb, ('ashlar', None))
    (k.dormer(w * .18, b + u + rh * .22, D * .36, .2, .17, .3, *ro, ('stucco', wa), 0, 'panelead', tb) if not turn else [k.dormer(q * W * .34, b + u + rh * .22, -.02, .18, .16, .3, *ro, ('stucco', wa), q * PI/2, 'panelead', tb) for q in (-1, 1)]); k.chimney(w * .3 if not turn else -w * .22, b + u, -d * .16, rh * 1.12, 'rubble' if t != 1 else 'brick', None, .13)

def h6(k, w, d, h, t, st):
    if st == 1: return _asia(k, w, d, h, t, t != 2, ['3f5a56', '4a4f58', '6a5a3a'][t], ['8a2f24', '3a2a20', '7a3526'][t], 'f0e8d8')
    if st == 2: return _arid(k, w, d, h, t, ['efe4cc', 'd9a878', 'e8d2a4'][t], t != 2)
    wa = [['e9d3a2', 'd9947a', 'c9d2c4'], ['f0e6cc', 'e2a24e', '9fb8c0'], ['e6c9a0', 'd77f5a', 'e9e2cc']][w > .9 and 1 or 0][t]; H = h * 1.62; tr = 'efe6d2'
    k.box(0, 0, 0, w, H, d, 'stucco', wa); k.box(0, 0, 0, w + .02, .09, d + .02, 'ashlar', 'b5a992', bev=.004); [k.box(q * w/2, H * i / 8, r * d/2, .085 if i % 2 else .062, H / 8 - .004, .062 if i % 2 else .085, 'ashlar', tr, bev=.004) for i in range(8) for q in (-1, 1) for r in (-1, 1)] if k.q == 0 else None
    k.box(0, H * .5, 0, w + .03, .025, d + .03, 'ashlar', tr, bev=.004); k.cornice(0, H, 0, w, d, 'ashlar', tr, .05, .055)
    if t == 1:                               # hastial ondulado holandes
        k.gable(0, H + .05, 0, w, h * .85, d, 'tileflat', None, None, .02, True, raft=False, barge=None); g = h * 1.12
        for r in (-1, 1): pr = [(-w/2, 0), (w/2, 0), (w/2, g * .16), (w * .36, g * .22), (w * .34, g * .45), (w * .2, g * .56), (w * .17, g * .85), (0, g), (-w * .17, g * .85), (-w * .2, g * .56), (-w * .34, g * .45), (-w * .36, g * .22), (-w/2, g * .16)]; _fan(k, pr, H + .05, r * d/2, .05, ('stucco', wa), tr); k.win(0, H + .05 + g * .2, r * (d/2 + .025), .13, .2, 0 if r > 0 else PI, 'panewhite', 'ashlar', tr)
    else:
        k.hip(0, H + .05, 0, w, h * .72, d, 'tileround' if t == 0 else 'slate', None, .06, ridge=max(w - d * .7, w * .3)); [k.dormer(q * w * .2, H + .05 + h * .14, d * .4, .16, .17, .26, 'tileround' if t == 0 else 'slate', None, ('stucco', wa), 0, 'panewhite', tr) for q in (-1, 1)]
    n = 3 if w < 1.05 else 4
    for j in range(2):
        for i in range(n):
            x = -w/2 + w * (i + .5) / n; y = .17 + j * H * .5
            if j == 0 and i == n // 2: k.door(x, 0, d/2, .18, H * .36, 0, 'boards', '2f4a3f' if t else '5b3324', 'ashlar', tr, True, ('ashlar', None)); continue
            k.win(x, y, d/2, .13, H * .27, 0, 'panewhite', 'ashlar', tr, ('ashlar', tr), shut=['4f6f5a', None, '3f5f7a'][t], lintel=('ashlar', tr) if j == 0 else None); 
        [k.win(-w/2 + w * (i + .5) / n, .17 + j * H * .5, -d/2, .13, H * .27, PI, 'panewhite', 'ashlar', tr, ('ashlar', tr)) for i in range(n)]; [k.win(q * w/2, .17 + j * H * .5, z, .13, H * .27, q * PI/2, 'panewhite', 'ashlar', tr, ('ashlar', tr)) for q in (-1, 1) for z in (-d * .25, d * .25)]
    x = -w/2 + w * (n // 2 + .5) / n; k.box(x, H * .5 + .02, d/2 + .06, .28, .02, .13, 'ashlar', tr, bev=.003); [k.beam((x - .13 + .26 * i / 6, H * .5 + .04, d/2 + .115), (x - .13 + .26 * i / 6, H * .5 + .14, d/2 + .115), .008, None, 'rivet', '2a2c2e', 0) for i in range(7)]; k.beam((x - .135, H * .5 + .145, d/2 + .115), (x + .135, H * .5 + .145, d/2 + .115), .012, None, 'rivet', '2a2c2e', 0); k.chimney(w * .32, H, -d * .2, h * .72, 'brick', None, .12, None, 2)
def _fan(k, pr, y, z, th, wall, trim):
    """hastial de contorno libre (concavo): tiras horizontales"""
    R = [p for p in pr if p[0] >= 0]; R = sorted(R, key=lambda p: p[1])
    for sg in (1, -1):
        for a, b in zip(R[:-1], R[1:]):
            if b[1] - a[1] < 1e-4: continue
            q = [(-a[0], y + a[1], z + sg * th/2), (a[0], y + a[1], z + sg * th/2), (b[0], y + b[1], z + sg * th/2), (-b[0], y + b[1], z + sg * th/2)]; k.poly(q if sg > 0 else q[::-1], *wall)
    if k.q < 2:
        pts = [(p[0], y + p[1], z) for p in pr[2:]]; [k.beam(a, b, th * 1.35, .03, 'ashlar', trim, 0, up=(0, 0, 1)) for a, b in zip(pts[:-1], pts[1:])]
    k.ball(0, y + max(p[1] for p in pr) + .03, z, .03, 'ashlar', trim, 7)

def h7(k, w, d, h, t, st):
    n = max(1, round(w / .56)); W = w / n; H = h * 1.55
    for i in range(n):
        x = -w/2 + W * (i + .5); c = ['9a5a45', 'a86a4e', '8a4f42', 'b07a58'][(i + t) % 4]; tr = 'ddd2bc'; dc = ['3f5a4a', '7a2f2a', '2f4560', '3a3330'][(i * 3 + t) % 4]
        with k.at(x, 0, 0):
            k.box(0, 0, 0, W - .006, H, d, 'brick', c); k.box(0, 0, 0, W + .004, .07, d + .02, 'ashlar', 'a89c88', bev=.003); k.box(0, H * .48, d/2, W, .022, .02, 'ashlar', tr, bev=0); k.cornice(0, H, 0, W - .03, d, 'ashlar', tr, .035, .045)
            k.gable(0, H + .04, 0, W, h * .55, d, 'slate', None, ('brick', c), .035 if n == 1 else .0, False, barge=None, raft=False); k.dormer(0, H + .04 + h * .1, d * .36, .18, .18, .26, 'slate', None, ('paint', tr), 0, 'panewhite', tr)
            k.door(-W * .26, 0, d/2, .125, H * .33, 0, 'boards', dc, 'ashlar', tr, False, ('ashlar', None)); k.win(-W * .26, H * .36, d/2, .115, .06, 0, 'panewhite', 'ashlar', tr)
            if (i + t) % 2 == 0:             # mirador
                k.prism([(-.14, 0), (.14, 0), (.09, .1), (-.09, .1)][::1], 0, 0.001, 'plain') if False else None; k.box(W * .19, 0, d/2 + .05, .2, H * .43, .1, 'ashlar', tr, bev=.02); k.win(W * .19, .12, d/2 + .1, .15, H * .25, 0, 'panewhite', 'paint', 'f2ede0'); k.box(W * .19, H * .43, d/2 + .05, .23, .02, .13, 'zinc', None)
            else: k.win(W * .19, .12, d/2, .15, H * .25, 0, 'panewhite', 'ashlar', tr, ('ashlar', tr), lintel=('ashlar', tr))
            [k.win(q * W * .24, H * .56, d/2, .12, H * .28, 0, 'panewhite', 'ashlar', tr, ('ashlar', tr), lintel=('ashlar', tr)) for q in (-1, 1)]; [k.win(q * W * .24, H * (.16 + .42 * j), -d/2, .12, H * .24, PI, 'panewhite', 'ashlar', tr, ('ashlar', tr)) for q in (-1, 1) for j in (0, 1)]
            k.chimney(W/2 - .05, H, -d * .14, h * .86, 'brick', c, .1, .16, 3)
            if k.q == 0: [k.beam((q, .0, d/2 + .16), (q, .13, d/2 + .16), .008, None, 'rivet', '2a2c2e', 0) for q in np.arange(-W/2 + .02, W/2, .045) if abs(q + W * .26) > .08]; k.beam((-W * .26 + .08, .12, d/2 + .16), (W/2, .12, d/2 + .16), .01, None, 'rivet', '2a2c2e', 0)
    [k.win(q * w/2, H * (.16 + .42 * j), z, .12, H * .24, q * PI/2, 'panewhite', 'ashlar', 'ddd2bc', ('ashlar', 'ddd2bc')) for q in (-1, 1) for z in (-d * .2, d * .2) for j in (0, 1)]; k.lamp(w * .5 - .04, d/2 + .24, .42)

def h8(k, w, d, h, t, st):
    H = h * (3.3 + t * .9); W, D = w * .8, d * .62; f = .285; n = int(H / f); c = ['c9c4b8', 'cbb79c', 'b4bfc2'][t]; ac = ['c2643c', '4a7a86', 'd9a441'][t]; H = n * f + .16
    k.box(0, 0, 0, w * .96, .025, d * .94, 'paving'); k.box(0, .02, 0, W * .94, .16, D * .92, 'concrete', '8f8f8b'); k.box(0, .18, 0, W, H - .18, D, 'concpanel' if t != 1 else 'stucco', c)
    m = max(4, int(W / .24))
    for j in range(n):
        y = .18 + j * f
        if y + f > H + .001: break
        for i in range(m):
            x = -W/2 + W * (i + .5) / m
            for r in (1, -1):
                if r > 0 and (i + (0 if t else j)) % 2 == 0 and i not in (0, m - 1) or (r > 0 and t == 1 and i % 2):
                    k.win(x, y + .03, D/2, W / m * .78, f * .74, 0, 'panemod', 'paint', '4a4f52'); k.box(x, y - .008, D/2 + .06, W / m * .96, .02, .13, 'concrete', 'dcd8cc', bev=.003)
                    k.box(x, y + .012, D/2 + .118, W / m * .94, .085, .01, 'curtain' if t == 2 else 'paint', ac, bev=0); k.q == 0 and (i + j) % 3 == 0 and k.topiary(x + .05, D/2 + .08, .025, .09, pot=False) if y < .3 else None
                else: k.win(x, y + .08, r * D/2, W / m * .62, f * .5, 0 if r > 0 else PI, 'panemod', 'paint', 'e2e2dc' if t else '5a5f62', prot=.012)
        [k.win(q * W/2, y + .08, z, .13, f * .5, q * PI/2, 'panemod', 'paint', '5a5f62', prot=.012) for q in (-1, 1) for z in (-D * .28, D * .28)]
    k.box(0, H, 0, W + .03, .05, D + .03, 'concrete', 'd8d6ce', bev=.004); k.box(0, H + .045, 0, W - .04, .01, D - .04, 'gravel', bev=0); k.box(-W * .2, H + .05, 0, .3, .2, .24, 'concrete', c); k.ac(W * .22, H + .05, -D * .2); k.ac(W * .36, H + .05, D * .12, .1); k.lathe(W * .06, H + .05, D * .2, [(.06, 0), (.06, .13), (0, .15)], 'corrug', None, 10); k.truss((-W * .2, H + .25, 0), (-W * .2, H + .62, 0), .04, 5, .006, 'paint', 'c2392e')
    k.box(0, .19, D/2 + .1, .36, .02, .22, 'concrete', 'dcd8cc'); k.box(0, .02, D/2 + .002, .28, .17, .01, 'curtain', '4a6272', bev=0); [k.tree(q * w * .36, d * .4, .42, '6a8a3f') for q in (-1, 1)]; k.car(-w * .2, d * .44, PI/2, ['b83a30', '2f5f8a', 'd8d5cc'][t]); k.lampmod(w * .18, d * .45, .5, PI/2)

def h9(k, w, d, h, t, st):
    H = h * (5.2 + t * 1.9); W, D = w * .7, d * .7; k.box(0, 0, 0, w * .96, .03, d * .96, 'paving', 'c2c6ca'); k.box(0, .03, 0, W * 1.16, .2, D * 1.16, 'curtain', '4a6a7a'); k.box(0, .23, 0, W * 1.22, .03, D * 1.22, 'hull')
    if t == 0:                               # losas desplazadas con jardines
        n = 5; fh = (H - .26) / n
        for i in range(n):
            ox = [.05, -.04, .03, -.05, .0][i]; ww = W * [1, .94, .98, .86, .7][i]; k.box(ox, .26 + i * fh, -ox * .6, ww, fh - .05, D * [1, .96, .9, .84, .7][i], 'curtain', None); k.box(ox, .26 + (i + 1) * fh - .05, -ox * .6, ww + .07, .05, D * [1, .96, .9, .84, .7][i] + .07, 'hull', None, bev=.012)
            [k.topiary(ox + q * ww * .46, -ox * .6 + D * .44, .05, .15, '6a9a3f', False) for q in (-1, 1)] if 0 else [k.rock(ox + q * ww * .42, .26 + (i + 1) * fh, -ox * .6 + r * D * .38, .14, .11, .14, 'hedge', '6f9a45', n=1, rough=.3, flat=False) for q, r in ((-1, 1), (1, 1), (1, -1))]
        top = .26 + n * fh
    elif t == 1:                             # torre girada
        n = 14 if k.q == 0 else 8; fh = (H - .26) / n
        for i in range(n): r = i / n * 1.15; q = 1 - .32 * i / n; k.box(0, .26 + i * fh, 0, W * q, fh, D * q, 'curtain', None, r, bev=.0, tess=False); k.box(0, .26 + i * fh, 0, W * q + .035, .028, D * q + .035, 'hull', None, r, bev=0)
        top = H; k.box(0, H, 0, W * .7, .04, D * .7, 'hull', None, 1.15); k.lathe(0, H, 0, [(.02, 0), (.008, .6), (0, .62)], 'steel', None, 6)
    else:                                    # vela curva
        n = 10 if k.q == 0 else 6; fh = (H - .26) / n
        for i in range(n): q = math.sin((.30 + .62 * i / n) * PI) ; k.lathe(0, .26 + i * fh, 0, [(W * .56 * q, 0), (W * .56 * math.sin((.30 + .62 * (i + 1) / n) * PI), fh)], 'curtain', None, 22, cap=i == n - 1, ell=.62); k.lathe(0, .26 + i * fh - .012, 0, [(W * .575 * q, 0), (W * .59 * q, .012), (W * .575 * q, .024)], 'hull', None, 22, cap=False, ell=.62)
        top = H; [k.tube([(q * W * .585 * math.sin((.30 + .62 * v) * PI), .26 + v * (H - .26), 0) for v in np.linspace(0, 1, 9)], .018, 'hull', None, 6) for q in (-1, 1)]; k.lathe(0, H - .02, 0, [(.02, 0), (.006, .7), (0, .72)], 'steel', None, 6)
    k.box(0, .235, D * .585 + .002, W * 1.1, .012, .012, 'neon', '43d0e8', bev=0); [k.box(q * W * .585, .03, D * .585, .014, .2, .014, 'neon', '43d0e8', bev=0) for q in (-1, 1)]; k.box(0, .03, D * .58 + .006, .24, .16, .01, 'neon', 'bfefff', bev=0) if 0 else k.box(0, .03, D * .58 + .006, .2, .15, .01, 'curtain', '9fd0e0', bev=0)
    [k.tree(q * w * .4, r * d * .4, .36, '7fae4a') for q, r in ((-1, 1), (1, 1), (1, -1))]; k.car(w * .02, d * .44, PI/2, ['e8ecf0', '2f8a9a', '3a4048'][t], .9, 9); k.box(0, top, 0, .1, .02, .1, 'solar') if t == 0 else None; [k.box(q * W * .2, top + .02, 0, W * .3, .012, D * .4, 'solar', bev=0) for q in (-1, 1)] if t == 0 else None

def h10(k, w, d, h, t, st):
    k.lathe(0, 0, 0, [(w * .48, 0), (w * .46, .04)], 'hexa', None, 24); H = h * (2.6 + t * .9)
    if t == 0:                               # capsulas apiladas
        k.lathe(0, .04, 0, [(w * .1, 0), (w * .06, .1), (w * .05, H)], 'tech', None, 14)
        for i in range(4): a = i * 1.9; y = .28 + i * (H - .3) / 4; R = w * (.31 - .02 * i); x, z = math.cos(a) * w * .10, math.sin(a) * w * .10; k.lathe(x, y, z, [(0, -.02), (R * .6, .0), (R * .95, .07), (R, .13), (R * .95, .19), (R * .6, .27), (0, .30)], 'hull', None, 22, cap=False); k.lathe(x, y, z, [(R * 1.0, .095), (R * 1.03, .13), (R * 1.0, .165)], 'curtain', '6a7ac0', 22, cap=False); k.ring(x, y + .055, z, R * .93, .009, 'neon', 'a98bff', 26, 0, 4)
        k.dome(0, H + .02, 0, w * .13, 'energy', '9fd8ff', 14)
    elif t == 1:                             # aguja con anillos
        k.lathe(0, .04, 0, [(w * .34, 0), (w * .2, H * .10), (w * .13, H * .35), (w * .16, H * .6), (w * .25, H * .78), (w * .22, H * .9), (w * .06, H * 1.04), (0, H * 1.2)], 'hull', None, 24, cap=False); k.lathe(0, .04 + H * .62, 0, [(w * .185, 0), (w * .255, H * .16), (w * .23, H * .25)], 'curtain', '7a86d0', 24, cap=False)
        [k.ring(0, H * v, 0, w * r, .014, 'neon', c, 32, tl, 5) for v, r, c, tl in ((.3, .27, 'a98bff', .12), (.45, .32, '7fe6ff', -.15), (.96, .24, 'ffd76b', .1))]
    else:                                    # arco habitado
        pts = [(math.cos(a) * w * .36, .04 + math.sin(a) * H * .82, 0) for a in np.linspace(0, PI, 15)]; k.tube(pts, w * .125, 'hull', None, 14); k.tube([(p[0], p[1], w * .118) for p in pts], .022, 'curtain', '8a9aee', 6); k.tube([(p[0] * 1.32, .04 + (p[1] - .04) * 1.13, 0) for p in pts], .011, 'neon', '7fe6ff', 5); k.lathe(0, .04, 0, [(w * .16, 0), (w * .12, .08), (.02, .1)], 'tech', None, 16); k.ball(0, .3, 0, .07, 'energy', 'ffd9a0', 14); k.ring(0, .3, 0, .13, .008, 'neon', 'ffd76b', 24, .4, 4)
    [k.lathe(math.cos(a) * w * .42, .04, math.sin(a) * w * .42, [(.035, 0), (.05, .03), (.03, .07), (0, .09)], 'hedge', c, 8, cap=False) for a, c in ((.6, '6a7ad0'), (2.2, '9a5ac0'), (3.9, '4a9a8a'), (5.3, 'c06ab0'))]; k.box(0, .04, w * .44, .1, .006, .1, 'neon', 'a98bff', bev=0)

HS = [None, h1, h2, h3, h4, h5, h6, h7, h8, h9, h10]
def house(k, e, x, z, w, d, h, t=0, st=0, r=0.):
    with k.at(x, 0, z, r): HS[e](k, w, d, h, t % 3, st)
