#!/usr/bin/env python3
"""Comprueba que los mapas generados son utilizables:  python3 tools/test_datos.py"""
import heapq, json, math, sys
from pathlib import Path
from shapely.geometry import Point, Polygon
from shapely.strtree import STRtree
BASE = Path(__file__).resolve().parent.parent / 'data' / 'v1'
P = lambda l: Polygon(list(zip(l[::2], l[1::2]))).buffer(0)
fallos = []
def ok(c, m):
    if not c: fallos.append(m)

def alcance(d, ini, tipos):
    ady = {}
    for a, b, t in d['edges']:
        if t in tipos: ady.setdefault(a, []).append(b); ady.setdefault(b, []).append(a)
    v, pila = {ini}, [ini]
    while pila:
        for n in ady.get(pila.pop(), []):
            if n not in v: v.add(n); pila.append(n)
    return v

man = json.loads((BASE / 'manifest.json').read_text())
ok(len(man['malls']) == 5, 'deben ser 5 malls')
for m in man['malls']:
    d = json.loads((BASE / m['file']).read_text()); cont = {f['id']: P(f['outline']) for f in d['floors']}
    ent = [p['node'] for p in d['pois'] if p['kind'] == 'exit']; ok(ent, d['id'] + ' sin entradas')
    todo, acc = alcance(d, ent[0], {0, 1, 2, 3}), alcance(d, ent[0], {0, 2})
    ok(len(todo) == len(d['nodes']), f"{d['id']}: {len(d['nodes']) - len(todo)} nodos aislados")
    ok(len(set(s['id'] for s in d['stores'])) == len(d['stores']), d['id'] + ' ids repetidos')
    qr = [p['id'] for p in d['pois']]; ok(all(qr) and len(set(qr)) == len(qr), d['id'] + ': servicios sin id o con ids repetidos')
    sin_acc = [s['name'] for s in d['stores'] if s['node'] not in acc]; ok(not sin_acc, f"{d['id']}: sin ruta accesible {sin_acc[:5]}")
    solapes = fuera = lejos = 0
    for f in d['floors']:
        ss = [(s['name'], P(s['poly'])) for s in d['stores'] if s['floor'] == f['id'] and not s.get('kiosk')]
        tr = STRtree([p for _, p in ss])
        for i, (n, p) in enumerate(ss):
            for j in tr.query(p):
                if j > i and p.intersection(ss[j][1]).area > .35 * min(p.area, ss[j][1].area): solapes += 1; print('   solape', d['id'], f['id'], n, '|', ss[j][0])
    for s in d['stores']:
        f, x, y = d['nodes'][s['node']]; ok(f == s['floor'], f"{s['id']} nodo en otro piso")
        fuera += not cont[s['floor']].buffer(6).contains(Point(s['x'], s['y'])); lejos += math.dist((x, y), (s['x'], s['y'])) > 55
    ok(solapes <= 2 + len(d['stores']) * .01, f"{d['id']}: {solapes} locales encimados"); ok(fuera == 0, f"{d['id']}: {fuera} locales fuera del edificio"); ok(lejos == 0, f"{d['id']}: {lejos} locales lejos de su nodo")
    print(f"{d['name']:20s} {len(d['stores'])} locales · solapes {solapes} · fuera {fuera} · lejos {lejos} · accesibles {len(d['stores']) - len(sin_acc)}")
met = json.loads((BASE / 'metromall.json').read_text()); alt = json.loads((BASE / 'altaplaza.json').read_text())
t = [s for s in met['stores'] if s['name'] == 'Tacontento']; ok(t and t[0]['floor'] == 2, 'Tacontento debe estar en el 2.º nivel de Metromall')
c = [s for s in alt['stores'] if 'Cin' in s['name']]; ok(any(s['name'].startswith('Cinépolis') for s in c), 'Cinépolis debe existir en Altaplaza')
if fallos: print('\nFALLOS:\n - ' + '\n - '.join(fallos)); sys.exit(1)
print('\nDatos correctos.')
