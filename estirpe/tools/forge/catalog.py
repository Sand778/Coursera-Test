"""Lista de modelos: (nombre, funcion, argumentos, semilla, tamano)"""
import zlib, civic
from houses import house
def home(k, e, t, st):
    if e <= 6:
        T = {0: ((0, -.12, 1.42 if e > 1 else 1.3, 1.18, .58, t, 0.),), 1: ((-.44, -.3, .82, .92, .5, 0, 0.), (.5, .3, .8, .86, .52, 2, 0.)), 2: ((-.3, -.38, 1.12, .8, .55, 2, 0.), (.52, .5, .72, .66, .46, 1, 0.))}[t]
        if e == 1: T = ((-.38, -.4, .95, .95, .52, t, .2), (.5, .02, .8, .8, .44, t + 1, -.5), (-.42, .58, .6, .6, .36, 2, .6))
        for x, z, w, d, h, tt, r in T: house(k, e, x, z, w, d, h, tt, st, r)
        if e == 1: k.fire(.12, .62, .8); k.logpile(.78, .7, 2, .3, .04, .4); return
        if t == 0: k.logpile(.8, .55, 3, .34, .036, 0.) if e < 4 else k.topiary(.8, .7, .07, .24); k.fence([(-.9, .55), (-.9, .9), (-.25, .9)], .15) if e in (2, 3, 5) else None; k.barrel(-.8, .62) if e == 5 else None
        if t == 1: k.well(-.5, .62) if e in (3, 5) else k.pot(-.5, .6, .16, slim=True); k.crop(.52, -.6, .7, .42, 'cabbage', 3) if e < 6 else k.topiary(.6, -.6, .1, .3)
        if t == 2: k.crop(-.5, .52, .8, .5, 'green' if e < 4 else 'cabbage', 4) if e < 6 else [k.topiary(x, .5, .08, .26) for x in (-.7, -.35)]; k.fence([(-.92, .8), (-.08, .8)], .14) if e in (2, 3, 5) else None
    elif e == 7: house(k, 7, 0, -.35, 1.86, .8, .54, t); k.box(0, 0, .75, 1.86, .012, .36, 'cobble', None, bev=0); k.lamp(-.5, .72, .4); k.car(.2, .82, 1.5708, '23262a', .85, 7) if t == 1 else k.cart(.25, .8, 1.5, ('coal', None)) if t == 2 else k.tree(.5, .72, .34)
    else: house(k, e, 0, -.06, 1.9, 1.75, .54, t)
STY = (2, 4, 5, 6)
def jobs():
    J = []
    def add(n, f, *a): J.append((n, f, a, zlib.crc32(n.encode()) & 0xffff, 0))
    for e in range(1, 11):
        for t in range(3):
            add(f'home{e}_{t}', home, e, t, 0)
            for s in ((1, 2, 3) if e in (5, 6) else (1,) if e in (2, 3, 4) else (2, ) if 0 else ()): add(f'home{e}_{s}{t}', home, e, t, s)
    import importlib
    for m in ('civic', 'work', 'war', 'wonders'):
        try: M = importlib.import_module(m)
        except ModuleNotFoundError as x: 
            if x.name != m: raise
            continue
        for n in dir(M):
            import re
            g = re.fullmatch(r'(gov|know|faith|trade|hunt|farm|wood|mine|craft|port|power|space|mil|wall|wonder)(\d+)', n)
            if g:
                for t in range(getattr(M, 'VAR', {}).get(g[1], 1)): add(f'{n}_{t}', getattr(M, n), t)
    return J
_j = jobs
def jobs():
    import ships, units, veg, folk, relics
    J = _j()
    def add(n, f, *a): J.append((n, f, a, zlib.crc32(n.encode()) & 0xffff, 0))
    for n, f, a in units.LIST + veg.LIST + folk.LIST + relics.LIST: add(n, f, *a)
    return J
