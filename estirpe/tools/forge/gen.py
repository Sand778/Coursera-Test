"""Genera los modelos: python gen.py <mats.json> <salida> [patron...]"""
import sys, re, os, zlib, time, json
from mesh import *
import mesh, parts
def one(j):
    name, fn, args, seed, mx = j; lods = []; occ = None; mk = []
    for q in range(3):
        k = parts.P(q, seed); fn(k, *args); assert not k.st, name + ': transformacion sin cerrar'
        mk = mk or k.marks
        if not k.parts: lods.append(lods[-1]); continue
        d = k.build()
        if name[:3] in ('tr_', 'gr_') : import veg; lods.append(veg.ao(k, d)); continue
        if q == 0: occ = d
        bake_ao(d, occ if q < 2 else d, 48 if q == 0 else 24, *((.03, False) if name[:2] in ('ci', 'so', 'q_', 'ha', 'to') else ())); lods.append(d)
    b = pack(lods); open(OUT + '/' + name + '.bin', 'wb').write(zlib.compress(b, 6)); return name, [len(d['F']) for d in lods], mk
if __name__ == '__main__':
    load_mats(sys.argv[1]); OUT = sys.argv[2]; os.makedirs(OUT, exist_ok=True); t = time.time()
    import catalog, veg; veg._mats()
    J = [j for j in catalog.jobs() if len(sys.argv) < 4 or any(re.search(p, j[0]) for p in sys.argv[3:])]
    from multiprocessing import get_context
    with get_context('fork').Pool(4) as p: R = p.map(one, J, 2)
    for n, l, _ in R: print(n, *l) if len(R) < 40 or l[0] > 45000 else None
    a = np.array([l for _, l, _ in R]); print(len(R), 'modelos', 'media', a.mean(0).astype(int), 'max', a.max(0), round(time.time() - t, 1), 's')
    f = OUT + '/marks.json'; mk = json.load(open(f)) if os.path.exists(f) else {}
    for n, _, m in R:
        mk.pop(n, None)
        if m: mk[n] = m
    json.dump(mk, open(f, 'w'), separators=(',', ':'), sort_keys=True)
