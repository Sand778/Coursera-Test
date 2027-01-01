"""Aplica lo que los dueños verificaron en el mall, exportado desde la app del Creador.

Va al final, sobre el mapa ya calculado, para que nada mueva después un local corregido. El mismo cálculo está en
`nucleo/.../datos/Injerto.kt`: la app debe mostrar lo mismo antes y después de publicar.
"""
import json
import math
import re
import unicodedata
from pathlib import Path

ARCHIVO = Path(__file__).resolve().parent / 'fuentes' / 'correcciones.json'
JUNTA = 1.2     # a menos de esto de un cruce no se crea otro
TIPOS = {'elevator': {2}, 'escalator': {1, 3}}


def norm(s):
    s = unicodedata.normalize('NFD', s).encode('ascii', 'ignore').decode().lower()
    return re.sub(r'[^a-z0-9]+', ' ', s).strip()


def leer(archivo=ARCHIVO):
    return json.loads(archivo.read_text()) if archivo.exists() else {'locales': {}, 'servicios': {}}


class Injerto:
    """Une puntos nuevos al pasillo más cercano, partiendo el tramo donde toca."""

    def __init__(self, nodos, tramos):
        self.nodos, self.tramos = nodos, tramos

    def une(self, x, y, piso):
        mejor = None
        for i, (a, b, t) in enumerate(self.tramos):
            na, nb = self.nodos[a], self.nodos[b]
            if t != 0 or na[0] != piso or nb[0] != piso:
                continue
            dx, dy = nb[1] - na[1], nb[2] - na[2]
            largo2 = dx * dx + dy * dy
            k = 0.0 if largo2 == 0 else min(max(((x - na[1]) * dx + (y - na[2]) * dy) / largo2, 0.0), 1.0)
            px, py = na[1] + k * dx, na[2] + k * dy
            d = math.hypot(px - x, py - y)
            if mejor is None or d < mejor[0]:
                mejor = (d, i, px, py)
        if mejor is None:
            return None
        _, i, px, py = mejor
        a, b, _ = self.tramos[i]
        for n in (a, b):
            if math.hypot(self.nodos[n][1] - px, self.nodos[n][2] - py) < JUNTA:
                return n
        n = len(self.nodos)
        self.nodos.append([piso, round(px, 1), round(py, 1)])
        self.tramos[i] = [a, n, 0]
        self.tramos.append([n, b, 0])
        return n

    def muda(self, viejo, nuevo, tipos):
        """Una escalera o un elevador se lleva su conexión con el otro piso."""
        self.tramos[:] = [
            [nuevo if a == viejo else a, nuevo if b == viejo else b, t] if t in tipos else [a, b, t]
            for a, b, t in self.tramos
        ]


def cuadro(x, y, r=3.0):
    return [round(v, 1) for v in (x - r, y - r, x + r, y - r, x + r, y + r, x - r, y + r)]


def corrige(d, cambios):
    """Cambia el mapa `d` en su sitio. Devuelve cuántos cambios aplicó."""
    locales = cambios.get('locales', {}).get(d['id'], [])
    servicios = cambios.get('servicios', {}).get(d['id'], [])
    pisos = {f['id'] for f in d['floors']}
    inj = Injerto(d['nodes'], d['edges'])
    gps = lambda x, y: (round(d['lat0'] + y / d['ky'], 7), round(d['lon0'] + x / d['kx'], 7))
    por_id = {s['id']: s for s in d['stores']}
    hechos = 0
    for c in locales:
        s = por_id.get(c['id'])
        if c.get('cerrado'):
            if s:
                d['stores'].remove(s)
                hechos += 1
            continue
        if s is None:
            repetido = any(norm(o['name']) == norm(c.get('nombre', '')) and o['floor'] == c['piso'] for o in d['stores'])
            if not c.get('nuevo') or repetido:      # cerró, o el directorio del mall ya lo trae
                continue
            s = dict(id=c['id'], name=c['nombre'], cat=c['cat'], floor=None, x=0, y=0, poly=[])
            d['stores'].append(s)
        for de, a in (('nombre', 'name'), ('cat', 'cat'), ('unidad', 'unit'), ('telefono', 'phone'), ('web', 'url'), ('horario', 'hours')):
            if de in c:
                s[a] = c[de]
        if c.get('piso') in pisos:
            lejos = s['floor'] != c['piso'] or math.hypot(c['x'] - s['x'], c['y'] - s['y']) >= 3
            s['floor'], s['x'], s['y'] = c['piso'], round(c['x'], 1), round(c['y'], 1)
            s['lat'], s['lon'] = gps(c['x'], c['y'])
            if lejos:
                s['poly'] = cuadro(c['x'], c['y'])
                s['node'] = inj.une(c['x'], c['y'], c['piso'])
                s.pop('alt', None)
            s['conf'] = 4
        hechos += 1
    if hechos:
        d['stores'].sort(key=lambda s: norm(s['name']))

    for c in servicios:
        p = next((p for p in d['pois'] if p['id'] == c['id']), None)
        tipos = TIPOS.get(c['tipo'], set())
        if c.get('quitado'):
            if p:
                d['pois'].remove(p)
                d['edges'][:] = [t for t in d['edges'] if not (t[2] in tipos and p['node'] in t[:2])]
                hechos += 1
            continue
        if p is None:
            if not c.get('nuevo'):
                continue
            p = dict(kind=c['tipo'], floor=c['piso'], id=c['id'], node=None)
            d['pois'].append(p)
        n = inj.une(c['x'], c['y'], c['piso'])
        if p['node'] is not None:
            inj.muda(p['node'], n, tipos)
        p.update(name=c['nombre'], floor=c['piso'], x=round(c['x'], 1), y=round(c['y'], 1), node=n, conf=4)
        p['lat'], p['lon'] = gps(c['x'], c['y'])
        hechos += 1
    # un elevador o una escalera nuevos se agregan una vez por piso, con el mismo grupo
    grupos = {}
    for c in servicios:
        if c.get('nuevo') and c.get('grupo') and not c.get('quitado'):
            grupos.setdefault((c['tipo'], c['grupo']), []).append(c)
    for (tipo, _), g in grupos.items():
        g.sort(key=lambda c: c['piso'])
        nodo = {p['id']: p['node'] for p in d['pois']}
        for a, b in zip(g, g[1:]):
            d['edges'].append([nodo[a['id']], nodo[b['id']], 2 if tipo == 'elevator' else 1])
    return hechos
