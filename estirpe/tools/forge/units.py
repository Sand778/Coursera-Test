"""Modelos sueltos: barcos del mapa, carros, maquinas de guerra, animales y vehiculos que circulan."""
from parts import *
import ships
from war import drone
def boat(k, e):
    f = {1: ships.canoe, 2: ships.reedboat, 3: ships.galley, 4: ships.galley, 5: ships.cog, 6: ships.galleon, 7: ships.steamer, 8: ships.containership, 9: ships.autoship, 10: ships.skyship}[e]
    if e == 3: f(k, 0, 0, 0, 1.45, 3, y=0)
    elif e == 4: f(k, 0, 0, 0, 1.75, 4, y=0)
    elif e == 10: f(k, 0, .25, 0)
    else: f(k, 0, 0, y=0)
def warship(k, e):
    if e == 8:
        k.hull(2.1, .34, .32, 'rivet', '8a9298', ('rivet', '6a7278'), sheer=.14, bow=.7, stern=.1, full=.9, red='5a2f2a'); k.box(0, .15, -.1, .22, .2, .6, 'paint', '9aa2a8'); k.box(0, .35, .05, .18, .12, .22, 'paint', '9aa2a8'); k.win(0, .37, .162, .15, .05, 0, 'panemod', None); k.truss((0, .47, -.02), (0, .85, -.02), .05, 5, .007, 'steel'); [k.lathe(0, .13 + (.0), z, [(.09, 0), (.08, .07), (.03, .09)], 'rivet', '7a8288', 12) or k.beam((q * .025, .17, z + .05 * s_), (q * .025, .19, z + .3 * s_), .016, None, 'rivet', '5a6268', 0) for z, s_ in ((.55, 1), (.35, 1), (-.65, -1)) for q in (-1, 1)]; k.lathe(0, .35, -.25, [(.06, 0), (.05, .2)], 'paint', '7a8288', 10)
    elif e == 7:
        k.hull(1.7, .4, .34, 'rivet', '3a3f44', ('planks', None), sheer=.1, bow=.4, stern=.3, full=.92, red='8a2f26', gun=('paint', 'c9a24b')); k.box(0, .18, -.05, .26, .13, .5, 'paint', 'c9b48a'); [k.lathe(0, .3, z, [(.06, 0), (.055, .3)], 'paint', 'c9a24b', 12) for z in (0, -.2)]; [k.lathe(0, .15, z, [(.1, 0), (.09, .08), (.04, .1)], 'rivet', '5a6064', 12) or [k.beam((q * .03, .2, z), (q * .03, .22, z + .26 * s_), .02, None, 'rivet', '3a3e42', 0) for q in (-1, 1)] for z, s_ in ((.42, 1), (-.52, -1))]; [k.beam((0, .15, z), (0, .85, z), .02, None, 'timber', None, 0) for z in (.2, -.35)]
    else: boat(k, e)
def wagon(k, e):
    if e <= 6:
        an = {1: None, 2: 'cow', 3: 'horse', 4: 'horse', 5: 'horse', 6: 'horse'}[e]; L = {1: ('hide', '8a5f3f'), 2: ('linen', 'c9b48a'), 3: ('velvet', '8f2f3a'), 4: ('linen', 'e6d3a8'), 5: ('velvet', '2f5f8a'), 6: ('linen', 'efe6d2')}[e]
        if e == 1: [k.beam((q * .06, .16, .1), (q * .1, .0, -.3), .018, None, 'timber', None, 0) for q in (-1, 1)]; k.box(0, .05, -.18, .2, .06, .2, *L, bev=.02); return
        k.at(0, 0, -.12); k.box(0, .1, 0, .22, .022, .46, 'boards', None, bev=0); [k.box(q * .11, .11, 0, .014, .07, .46, 'planks', None, bev=0) or k.wheel(q * .135, .08 if e < 5 else .09, -.13, .08 if e < 5 else .09, PI/2) or k.wheel(q * .135, .075, .14, .075, PI/2) for q in (-1, 1)]
        if e >= 4: k.loft([[(cos(a) * .115, .17 + sin(a) * .16, z) for a in np.linspace(0, PI, 9)] for z in (-.22, 0, .22)], *L, two=True)
        else: [k.sack(x, z, .05, .12, L[1]) for x, z in ((-.05, -.12), (.05, -.05), (-.04, .08), (.05, .13))]
        k.M = k.st.pop(); [k.animal(q * .075, .34, c, 0, .95, an) for q, c in ((-1, '6b4630'), (1, '8a5a3a'))]; [k.beam((q * .02, .12, .1), (q * .02, .15, .42), .014, None, 'timber', None, 0) for q in (-1, 1)]
    elif e == 7: k.car(0, 0, 0, '23262a', 1.2, 7)
    elif e == 8: k.box(0, .05, -.12, .15, .16, .42, 'corrug', 'b0442f'); k.box(0, .04, .16, .14, .15, .12, 'paint', 'e8e4da', bev=.012); k.box(0, .11, .222, .12, .05, .004, 'curtain', '26323a', bev=0); [k.at(q * .065, .035, z, rz=PI/2).cyl(0, -.012, 0, .035, .035, .024, 'plain', '1d1d1f', 9) or setattr(k, 'M', k.st.pop()) for q in (-1, 1) for z in (-.26, -.17, .15)]
    elif e == 9: k.box(0, .06, 0, .15, .14, .46, 'hull', None, bev=.045); k.box(0, .1, .0, .154, .035, .4, 'curtain', '26404a', bev=0); k.box(0, .052, 0, .13, .01, .42, 'neon', '43d0e8', bev=0)
    else: ships.skyship(k, 0, .18, 0, 0, .55)
cos, sin = math.cos, math.sin
def car(k, i):
    c = ['b83a30', '2f5f8a', 'd8d5cc', '2a2d31', 'c9a24b', '3f7a5a'][i % 6]
    if i < 6: k.car(0, 0, 0, c, 1, 8, i == 2)
    elif i < 9: k.car(0, 0, 0, ['e8ecf0', '2f8a9a', '3a4048'][i - 6], 1, 9)
    elif i == 9: k.car(0, 0, 0, '23262a', 1, 7)
    else: k.lathe(0, .06, -.0, [(0, 0), (.07, .01), (.09, .04), (.06, .08), (0, .1)], 'hull', ['c9c4ff', 'ffd9a0', 'a0f0ff'][i - 10], 14, ell=1.9); k.lathe(0, .1, .03, [(.05, 0), (.03, .04), (0, .05)], 'curtain', '4a5ac0', 10, ell=1.4); k.ring(0, .055, 0, .07, .008, 'neon', '7fe6ff', 16, 0, 4)
def siege(k, e):
    if e <= 2: k.at(0, 0, 0); [k.beam((q * .16, 0, r * .2), (0, .42, 0), .03, None, 'timber') for q in (-1, 1) for r in (-1, 1)]; k.beam((0, .22, -.35), (0, .22, .42), .07, None, 'timber'); k.lathe(0, .2, .42, [(.05, 0), (.06, .05), (0, .1)], 'rock', None, 8); k.M = k.st.pop()
    elif e <= 4: k.box(0, .1, 0, .3, .04, .5, 'timber'); [k.wheel(q * .18, .1, z, .1, PI/2) for q in (-1, 1) for z in (-.17, .17)]; [k.beam((q * .11, .14, .06), (q * .11, .42, .06), .035, None, 'timber', None, 0) for q in (-1, 1)]; k.beam((-.13, .4, .06), (.13, .4, .06), .04, None, 'timber'); k.beam((0, .16, .0), (0, .52, -.3), .035, None, 'timber'); k.lathe(0, .5, -.32, [(.02, 0), (.055, .04), (.05, .045), (0, .02)], 'timber', None, 9); k.rock(0, .52, -.32, .08, .07, .08, 'rock', None, n=1)
    elif e == 5: k.box(0, 0, 0, .4, .05, .6, 'timber'); [k.beam((q * .16, .05, z), (q * .05, .72, 0), .035, None, 'timber', None, 0) for q in (-1, 1) for z in (-.2, .2)]; k.beam((-.1, .72, 0), (.1, .72, 0), .05, None, 'timber'); k.beam((0, .56, .26), (0, 1.12, -.62), .045, None, 'timber'); k.box(0, .3, .28, .16, .2, .14, 'planks'); k.beam((0, 1.1, -.62), (0, .5, -.8), .008, None, 'linen', None, 0); k.rock(0, .44, -.8, .09, .09, .09, 'rock', None, n=1)
    elif e == 6: k.cannon(0, 0, 0, 1.6)
    elif e == 7: k.at(0, 0, 0, 0, 1.7); k.cannon(0, 0, 0, 1, 'rivet', '4a5a50'); k.poly([(-.12, .04, .05), (.12, .04, .05), (.12, .19, .02), (-.12, .19, .02)], 'rivet', '4a5a50', two=True); k.M = k.st.pop()
    elif e == 8: k.tankv(0, 0, 0, '5f6a3c', 1.25)
    elif e == 9: k.at(0, 0, 0, 0, 1.25); k.box(0, .06, 0, .22, .09, .42, 'hull', '5a666c', bev=.03); [k.box(q * .13, 0, 0, .06, .1, .46, 'corrug', '2a2e30', bev=.02) for q in (-1, 1)]; k.box(0, .15, -.03, .15, .07, .2, 'tech', None, bev=.02); k.beam((0, .19, .05), (0, .2, .42), .025, None, 'hull', '8a949a', 0); k.box(0, .1, .212, .12, .015, .006, 'neon', 'ff5a3a', bev=0); k.M = k.st.pop()
    else: [k.tube([(q * .1, .42, r * .08), (q * .26, .3, r * .2), (q * .3, .0, r * .26)], .028, 'hull', '9a9ec8', 7) for q in (-1, 1) for r in (-1, 1)]; k.lathe(0, .34, 0, [(0, 0), (.13, .03), (.17, .1), (.1, .2), (0, .24)], 'hull', '9a9ec8', 16); k.box(0, .43, .15, .16, .03, .04, 'neon', 'ff7a5a', bev=0); k.beam((0, .5, 0), (0, .52, .38), .035, None, 'tech', None, 0)
def anim(k, kind, col): k.animal(0, 0, col, 0, 1.25, kind)
def _drone(k): drone(k, 0, 0, 0)
def bird(k): [k.poly([(0, 0, .03), (q * .05, .012, .015), (q * .1, 0, -.02), (q * .045, .008, -.012), (0, 0, -.03)], 'plain', '3a3a3e', two=True) for q in (-1, 1)]
def mapcity(k, e, big):
    """ciudad en miniatura para el mapa: casas alrededor de un edificio singular"""
    n = 9 if big else 5; R = .95 if big else .62
    if big:
        k.at(0, 0, 0, .4, .52); import civic; getattr(civic, f'gov{e}')(k, 0); k.M = k.st.pop()
    for i in range(n): a = i * TAU / n + .3; r = R + (.14 if i % 2 else 0) if big else (0 if i == 0 else R * .72); s_ = .42 if big else .5; house(k, e, math.cos(a) * r * 1.02, math.sin(a) * r, 1.05 * s_, .9 * s_, .5 * s_, i, 0, -a + PI/2 + (.2 if i % 3 else -.3))
    if big and 2 <= e <= 6: m = ('adobe', None) if e == 2 else ('rubble', None) if e == 3 else ('ashlar', 'cfc3a8'); k.lathe(0, 0, 0, [(1.4, 0), (1.38, .2), (1.3, .2), (1.3, 0)], *m, n=20, cap=False); [k.lathe(math.cos(a) * 1.36, 0, math.sin(a) * 1.36, [(.11, 0), (.1, .3), (.12, .32), (.12, .37), (.0, .37 if e != 5 else .58)], *m, n=8) for a in np.arange(8) * TAU / 8 + .2]
LIST = [(f'boat{e}', boat, (e,)) for e in range(1, 11)] + [(f'warship{e}', warship, (e,)) for e in (7, 8)] + [(f'wagon{e}', wagon, (e,)) for e in range(1, 11)] + [(f'car{i}', car, (i,)) for i in range(13)] + [(f'siege{e}', siege, (e,)) for e in range(1, 11)] + [('drone', _drone, ()), ('bird', bird, ())] + [(f'an_{n}', anim, (a, c)) for n, a, c in (('horse', 'horse', '6b4630'), ('cow', 'cow', '8a5f42'), ('sheep', 'sheep', 'e6e0d0'), ('goat', 'goat', '8a6a48'), ('hen', 'hen', 'c98a4a'), ('dog', 'goat', '6b4a30'))] + [(f'map{e}_{c}', mapcity, (e, c)) for e in range(1, 11) for c in (0, 1)]
