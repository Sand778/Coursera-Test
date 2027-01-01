#!/usr/bin/env python3
"""Lo que verifican los dueños llega al mapa y ninguna actualización lo borra:  python3 tools/test_correcciones.py"""
import copy
import json
import math
import sys
from pathlib import Path

import correcciones

RAIZ = Path(__file__).resolve().parent.parent
mall = json.loads((RAIZ / 'data/v1/metromall.json').read_text())
CASO = json.loads((RAIZ / 'tools/casos/correcciones.json').read_text())


def alcanza(d, desde, hasta, tipos=(0, 1, 2, 3)):
    ady = {}
    for a, b, t in d['edges']:
        if t in tipos:
            ady.setdefault(a, []).append(b)
            ady.setdefault(b, []).append(a)
    vistos, pila = {desde}, [desde]
    while pila:
        for n in ady.get(pila.pop(), []):
            if n not in vistos:
                vistos.add(n)
                pila.append(n)
    return hasta in vistos


d = copy.deepcopy(mall)
n = correcciones.corrige(d, CASO)
loc = {s['id']: s for s in d['stores']}
poi = {p['id']: p for p in d['pois']}
ent = next(p['node'] for p in d['pois'] if p['kind'] == 'exit')
pedidos = CASO['locales']['metromall']

movido = next(c for c in pedidos if c['id'] in loc and not c.get('nuevo') and 'nombre' in c)
s = loc[movido['id']]
assert (s['floor'], s['x'], s['y'], s['conf'], s['name']) == (movido['piso'], movido['x'], movido['y'], 4, movido['nombre'])
f, x, y = d['nodes'][s['node']]
assert f == movido['piso'] and math.hypot(x - s['x'], y - s['y']) < 40, 'queda unido al pasillo de su piso'
assert alcanza(d, ent, s['node']) and alcanza(d, ent, s['node'], (0, 2)), 'se llega, también sin escaleras'

bien = next(c for c in pedidos if c['id'] in loc and not c.get('nuevo') and 'nombre' not in c)
antes = next(s for s in mall['stores'] if s['id'] == bien['id'])
assert loc[bien['id']]['conf'] == 4 and loc[bien['id']]['poly'] == antes['poly'] and loc[bien['id']]['node'] == antes['node']

cerrado = next(c for c in pedidos if c.get('cerrado'))
assert cerrado['id'] not in loc
nuevo = next(c for c in pedidos if c.get('nuevo'))
assert loc[nuevo['id']]['conf'] == 4 and alcanza(d, ent, loc[nuevo['id']]['node'])

ascensor = [c for c in CASO['servicios']['metromall'] if c.get('grupo')]
assert len(ascensor) == 2 and all(c['id'] in poi for c in ascensor)
assert [poi[ascensor[0]['id']]['node'], poi[ascensor[1]['id']]['node'], 2] in d['edges'], 'el elevador nuevo une los dos pisos'
quitado = next(c for c in CASO['servicios']['metromall'] if c.get('quitado'))
assert quitado['id'] not in poi

# aplicar dos veces lo mismo no cambia nada más que la primera vez
otra = copy.deepcopy(mall)
correcciones.corrige(otra, CASO)
assert otra == d
# sin correcciones el mapa queda idéntico
igual = copy.deepcopy(mall)
assert correcciones.corrige(igual, {'locales': {}, 'servicios': {}}) == 0 and igual == mall
# si el directorio del mall ya trae el local nuevo, no sale dos veces
repe = copy.deepcopy(mall)
repe['stores'].append(dict(copy.deepcopy(mall['stores'][0]), id='otro-id', name=nuevo['nombre'].upper(), floor=nuevo['piso']))
correcciones.corrige(repe, CASO)
assert sum(correcciones.norm(s['name']) == correcciones.norm(nuevo['nombre']) for s in repe['stores']) == 1
# la app del Creador usa estos mismos tres archivos: debe dar lo mismo (creador/…/CambiosTest.kt)
mini = json.loads((RAIZ / 'tools/casos/mini.json').read_text())
correcciones.corrige(mini, json.loads((RAIZ / 'tools/casos/mini-correcciones.json').read_text()))
esperado = RAIZ / 'tools/casos/mini-esperado.json'
if '--guardar' in sys.argv:
    esperado.write_text(json.dumps(mini, ensure_ascii=False, separators=(',', ':')) + '\n')
assert json.loads(esperado.read_text()) == mini, 'cambió el cálculo: revisa también Injerto.kt'
# la actualización semanal solo escribe los directorios
assert 'correcciones' not in (RAIZ / 'tools/actualizar.py').read_text()
print(f'Correcciones correctas ({n} cambios de ejemplo).')
