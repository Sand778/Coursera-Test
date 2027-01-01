#!/usr/bin/env python3
"""Genera los mapas que usa la app a partir de los directorios y la geometría.

    python3 tools/construir_datos.py            # escribe data/v1/ (el APK incluye una copia)
    python3 tools/construir_datos.py --render   # además dibuja cada piso en PNG (tools/render/)

Nivel de confianza de cada posición (campo "conf"):
    4 = verificada en el mall por los dueños (tools/fuentes/correcciones.json)
    3 = posición GPS tomada de OpenStreetMap
    2 = ubicada por su número de local o por el plano oficial del mall
    1 = aproximada: se conoce el piso/zona, no el punto exacto
"""
import csv, datetime, hashlib, json, math, re, sys, unicodedata
from pathlib import Path
from shapely.geometry import LineString, Point, Polygon, MultiPolygon, box
from shapely.ops import unary_union, substring
from shapely import affinity
from shapely.prepared import prep
sys.path.insert(0, str(Path(__file__).parent))
import correcciones
import geometria as G
import plano_albrook as PA

RAIZ = Path(__file__).resolve().parent.parent
FUENTES = RAIZ / 'tools' / 'fuentes'
SALIDA = RAIZ / 'data' / 'v1'
VERSION_ESQUEMA = 1

INFO = {
    'albrook': dict(name='Albrook Mall', short='Albrook', color='#0EA5A4', address='Av. Marginal, Ancón, Ciudad de Panamá', phone='303-6255', web='https://www.albrookmall.com',
                    hours=[[600, 1200]] * 6 + [[660, 1140]], blurb='El mall más grande de América Latina: 13 pasillos con nombre de animal.', precision=2),
    'metromall': dict(name='Metromall', short='Metromall', color='#E5484D', address='Av. Domingo Díaz, Ciudad de Panamá', phone='833-9991', web='https://metromallonline.com/panama',
                      hours=[[600, 1200]] * 6 + [[660, 1140]], blurb='Tres niveles a 10 minutos del aeropuerto de Tocumen.', precision=2),
    'multiplaza': dict(name='Multiplaza Pacific', short='Multiplaza', color='#7C3AED', address='Vía Israel, Punta Pacífica, Ciudad de Panamá', phone='302-5380', web='https://multiplaza.com/panama',
                       hours=[[600, 1200]] * 7, blurb='Más de 300 locales y la Luxury Avenue.', precision=1),
    'altaplaza': dict(name='Altaplaza Mall', short='Altaplaza', color='#F07F1D', address='Vía Centenario, Ciudad de Panamá', phone='830-7080', web='https://altaplazamall.com',
                      hours=[[660, 1200]] * 4 + [[660, 1260]] * 2 + [[660, 1140]], blurb='Cine, food court y tiendas sobre la Vía Centenario.', precision=1),
    'soho': dict(name='Soho Mall', short='Soho', color='#DB2777', address='Calle 50, Ciudad de Panamá', phone='', web='https://www.citelis.com.mx/life-center/soho-city-center',
                 hours=[[600, 1200]] * 7, blurb='Marcas de lujo, cine VIP y restaurantes en Calle 50.', precision=1),
}

# Correcciones de categoría: el directorio oficial los agrupa como "servicios"
CAT_FIX = {
    'arhoma': 'belleza', 'chocolatisimo': 'cafe', 'clinica de ortodoncia de panama': 'salud', 'clinicas de ortodoncia de panama': 'salud',
    'clinica especializada de la vision': 'salud', 'farmacia super99': 'salud', 'metro plus': 'salud', 'el lector': 'regalos', 'melo pet & garden': 'mascotas',
    'smart fit': 'deportes', 'super 99': 'supermercado', 'photo arte': 'tecnologia', 'music planet': 'entretenimiento', 'the midi': 'moda', "tshirt's max": 'moda',
    'tabaco y ron': 'regalos', 'route 66': 'moda', 'stop signs': 'regalos', 'd-unas': 'belleza', 'ofiterapia': 'salud', 'hollywood soccer': 'deportes', 'ecosolution': 'tecnologia',
}
# Anclas que aparecen rotuladas en el plano oficial de Albrook pero no en su directorio web
EXTRA = {'albrook': [
    dict(name="Dorian's", level=1, zone='Cebra', cat='departamentos', anchor='Dorians'),
    dict(name='Titan Toys', level=2, zone='Tigre', cat='ninos', anchor='Titan Toys'), dict(name='El Campeón', level=1, zone='Delfín', cat='departamentos', anchor='El Campeón'),
    dict(name='Planet Air Sport', level=2, zone='Dino', cat='entretenimiento', anchor='Planet Air Sport')]}
ALIAS = {'albrook': {'La Oca Loca': 'Oca Loca', "Steven's": 'Stevens', 'Madison Store': 'Madison', 'Fantastic Casino': 'Casino', 'Titán': 'Titan'}}
# Anclas que el plano muestra también en el otro piso: nombre -> [(piso, x, y, ancho, fondo)]
def _alb2():
    U, L, D = G.U, G.L, G.D
    return {"Steven's": [(2, U((490, 350))[0], 34, 40)], 'Conway': [(2, U((610, 372))[0], 46, 40)], 'Titán': [(2, U((800, 372))[0], 40, 40)], 'El Costo': [(2, U((845, 245))[0], 40, 34)],
            'Madison Store': [(2, U((1175, 222))[0], 40, 30)], 'Arrocha': [(2, U((1470, 262))[0], 30, 24)], 'Félix B. Maduro': [(2, U((1700, 372))[0], 36, 36)], 'El Campeón': [(2, U((1330, 392))[0], 44, 30)]}
OTROS_PISOS = {'albrook': _alb2(), 'metromall': {'El Machetazo': [(2, (92, -92), 42, 48), (3, (92, -92), 42, 48)], 'Titan': [(2, (-60, -110), 44, 46), (3, (-60, -110), 44, 46)], 'El Costo': [(2, (-86, 104), 36, 30), (3, (-86, 104), 36, 30)], 'Stevens': [(2, (74, 112), 36, 34), (3, (74, 112), 36, 34)]}}


def norm(s):
    s = unicodedata.normalize('NFD', s or '').encode('ascii', 'ignore').decode().lower()
    return re.sub(r'\s+', ' ', s).strip()

def slug(s): return re.sub(r'[^a-z0-9]+', '-', norm(s)).strip('-')

def r1(v): return round(float(v), 1)

def partes(g):
    if g.is_empty: return []
    if g.geom_type == 'Polygon': return [g]
    return [p for p in getattr(g, 'geoms', []) if p.geom_type == 'Polygon']

def mayor(g):
    p = partes(g)
    return max(p, key=lambda q: q.area) if p else None

def anillo(p, tol=0.25):
    q = p.simplify(tol)
    if q.geom_type != 'Polygon' or q.is_empty: q = p
    c = list(q.exterior.coords)[:-1]
    return [r1(v) for xy in c for v in xy]


# ───────────── número de local → (serie, número) ─────────────
def clave_unidad(mall, u):
    u = (u or '').upper().replace('LUXURY AVENUE', '').replace('PLAZA DE LA LUNA. BATH & BODY', '').replace('PLAZA DE LA LUNA', '').replace('QUIOSCO', '').replace('PRIMER Y', '').replace('TERCEL NIVEL', '').strip(' .()')
    if mall == 'altaplaza':
        m = re.match(r'^K-?([012])-?(\d+)', u)
        if m: return 'K' + str(int(m[1]) + 1), int(m[2]), True
        m = re.match(r'^L?([012])-(\d+)', u)
        return (str(int(m[1]) + 1), int(m[2]), False) if m else None
    if mall == 'metromall':
        m = re.match(r'^(K\d|K[A-Z])-?(\d+)', u)
        if m: return m[1], int(m[2]), True
        m = re.search(r'AE-?0*(\d+)', u)
        if m: return 'AE', int(m[1]), False
        m = re.match(r'^([ABC])\d?-?\s*(\d+)', u)
        if m: return m[1], int(m[2]), False
        m = re.match(r'^(\d{3})$', u)
        return (None, int(m[1]), False) if m else None
    if mall == 'multiplaza':
        for pat, serie, kiosk in [(r'^C-?FC[- ]?(\d+)', 'CFC', False), (r'^C-?SC-?0*(\d+)', 'CSC', False), (r'^CBC-?0*(\d+)', 'CBC', False), (r'^AE-?0*(\d+)', 'AE', False)]:
            m = re.match(pat, u)
            if m: return serie, int(m[1]), kiosk
        m = re.match(r'^K-?([ABCD])A?-?(\d+)', u)
        if m: return 'K' + m[1], int(m[2]), True
        m = re.match(r'^K-?0*(\d+)', u)
        if m: return 'K', int(m[1]), True
        m = re.match(r'^([ABCE])[- ]*(\d+)', u)
        if m: return m[1], int(m[2]), False
        m = re.match(r'^(\d{2,3})$', u)
        return (None, int(m[1]), False) if m else None
    return None

def interpola(tabla, n):
    t = sorted(tabla)
    if n <= t[0][0]: return t[0][1:]
    for (a, xa, ya), (b, xb, yb) in zip(t, t[1:]):
        if a <= n <= b:
            f = (n - a) / (b - a)
            return xa + (xb - xa) * f, ya + (yb - ya) * f
    return t[-1][1:]


# ───────────── horarios ─────────────
def _hora(h, m, ap):
    h = int(h) % 12; m = int(m or 0)
    return (h + (12 if ap.startswith('p') else 0)) * 60 + m

def horario(lineas):
    """Texto del directorio -> 7 rangos [abre, cierra] en minutos, lunes primero (None = cerrado)."""
    if not lineas: return None
    dias = {'lunes': 0, 'l': 0, 'martes': 1, 'm': 1, 'miercoles': 2, 'jueves': 3, 'j': 3, 'viernes': 4, 'v': 4, 'sabado': 5, 'sabados': 5, 's': 5, 'domingo': 6, 'domingos': 6, 'd': 6}
    out, ok = [None] * 7, False
    for tr in re.split(r'\|', ' | '.join(lineas)):
        t = re.sub(r'\b([ap])\.? ?m\b\.?', r'\1m', norm(tr)).replace('m.d.', 'pm').replace(' md', 'pm').replace('12am', '11:59pm')
        horas = re.findall(r'(\d{1,2})(?::(\d{2}))?\s*(am|pm)', t)
        cab = re.match(r'^([a-z]+)(?:\s*(?:-|a|y)\s*([a-z]+))?', t)
        if not cab or cab[1] not in dias: continue
        d0 = dias[cab[1]]; d1 = dias.get(cab[2] or '', d0)
        if 'festivos' in t: d1 = d0
        if 'cerrado' in t: rango = None
        elif len(horas) >= 2:
            rango = [_hora(*horas[0]), _hora(*horas[1])]
            if rango[0] >= rango[1]: rango[0] -= 720   # erratas del tipo "11pm - 12am"
            if rango[0] < 0 or rango[0] >= rango[1]: continue
        else: continue
        for d in (range(d0, d1 + 1) if d1 >= d0 else [*range(d0, 7), *range(0, d1 + 1)]): out[d] = rango
        ok = True
    return out if ok else None


# ───────────── construcción de un piso ─────────────
class Piso:
    def __init__(self, fid, nombre, corredores, contorno):
        self.id, self.nombre, self.contorno = fid, nombre, contorno
        self.corr = [dict(c, line=LineString(c['pts'])) for c in corredores]
        self.suelo = unary_union([c['line'].buffer(c['w'], cap_style=2, join_style=2) for c in self.corr] + [Point(p).buffer(c['w'] * .98) for c in self.corr for p in c['pts'][1:-1]])
        self.ocupado, self.bloques, self.nodos_extra = [], [], []
        self.lazos = []          # recorridos adicionales (food courts)
        self.occ_union = None

    def cerca(self, x, y, corr=None):
        p = Point(x, y)
        return min(corr or self.corr, key=lambda c: c['line'].distance(p))

    def direccion(self, c, t):
        a, b = c['line'].interpolate(max(0, t - 1)), c['line'].interpolate(min(c['line'].length, t + 1))
        d = math.hypot(b.x - a.x, b.y - a.y) or 1
        return (b.x - a.x) / d, (b.y - a.y) / d

    def ocupa(self, poly):
        self.ocupado.append(poly); self.occ_union = None

    def libre(self):
        if self.occ_union is None: self.occ_union = unary_union([self.suelo.buffer(0.35)] + [p.buffer(0.2) for p in self.ocupado])
        return self.occ_union

    def ancla(self, x, y, w, d, dentro=True):
        """Rectángulo grande orientado con su pasillo más cercano."""
        c = self.cerca(x, y); t = c['line'].project(Point(x, y)); ux, uy = self.direccion(c, t)
        ang = math.degrees(math.atan2(uy, ux))
        r = affinity.translate(affinity.rotate(box(-w / 2, -d / 2, w / 2, d / 2), ang), x, y)
        r = r.difference(self.libre())
        if dentro: r = r.intersection(self.contorno.buffer(1.5))
        p = mayor(r)
        if p is None or p.area < 20: return None
        # que toque el pasillo: extiende un acceso si quedó separada
        c2 = self.cerca(*p.centroid.coords[0]); gap = p.distance(self.suelo)
        if gap > 1.5:
            fx = c2['line'].interpolate(c2['line'].project(p.centroid))
            mano = LineString([fx, p.centroid]).buffer(min(w, d) * .3, cap_style=2).difference(self.libre())
            p = mayor(unary_union([p.buffer(.1), mano]).buffer(0)) or p
        self.ocupa(p)
        return p


def _tramos(piso, c, sg, desde=0.0, hasta=None, minimo=4):
    libre, cont = prep(piso.libre()), prep(piso.contorno); L = c['line'].length; hasta = L if hasta is None else hasta
    def ok(t):
        p = c['line'].interpolate(t); ux, uy = piso.direccion(c, t); nx, ny = -uy * sg, ux * sg
        for k in (2.2, 4.5):
            q = Point(p.x + nx * (c['w'] + k), p.y + ny * (c['w'] + k))
            if libre.contains(q) or not cont.contains(q): return False
        return True
    res, ini, i = [], None, int(math.ceil(desde))
    while i <= hasta:
        good = i + .5 <= hasta and ok(i + .5)
        if good and ini is None: ini = i
        if not good and ini is not None:
            if i - ini >= minimo: res.append((float(ini), float(i)))
            ini = None
        i += 1
    if ini is not None and i - 1 - ini >= minimo: res.append((float(ini), float(i - 1)))
    return res

def fondo(piso, c, sg, t):
    """Fondo útil del local: la mitad del espacio si hay otro pasillo detrás."""
    p = c['line'].interpolate(t); ux, uy = piso.direccion(c, t); nx, ny = -uy * sg, ux * sg
    a = c['w'] + 1.0; ray = LineString([(p.x + nx * a, p.y + ny * a), (p.x + nx * (a + 2 * c['depth']), p.y + ny * (a + 2 * c['depth']))])
    g = ray.intersection(piso.suelo)
    if g.is_empty: return c['depth']
    return min(c['depth'], max(4.0, (Point(ray.coords[0]).distance(g) + 1) / 2 - .2))

def intervalos(piso, corr):
    """Tramos de fachada disponibles a cada lado de los pasillos."""
    return [dict(c=c, sg=1 if l == 'L' else -1, a=a, b=b, st=[]) for c in corr for l in c['sides'] for a, b in _tramos(piso, c, 1 if l == 'L' else -1)]

def frente(piso, iv, t):
    p = iv['c']['line'].interpolate(t); ux, uy = piso.direccion(iv['c'], t)
    w = iv['c']['w']; return p.x - uy * iv['sg'] * w, p.y + ux * iv['sg'] * w

def local_poly(piso, iv, a, b, prof):
    ln = iv['c']['line']; w, sg = iv['c']['w'], iv['sg']; a, b = max(a, 0.0), min(b, ln.length)
    ts = [a] + [t for t in (ln.project(Point(p)) for p in iv['c']['pts']) if a + .5 < t < b - .5] + [b]
    dent, fuera = [], []
    for i, t in enumerate(sorted(ts)):
        p = ln.interpolate(t); ux, uy = piso.direccion(iv['c'], min(max(t, a + .6), b - .6))
        nx, ny = -uy * sg, ux * sg
        dent.append((p.x + nx * w, p.y + ny * w)); fuera.append((p.x + nx * (w + prof), p.y + ny * (w + prof)))
    pol = Polygon(dent + fuera[::-1]).buffer(0)
    pol = pol.difference(piso.libre()).intersection(piso.contorno.buffer(1.0))
    ps = partes(pol)
    if not ps: return None
    f = Point(frente(piso, iv, (a + b) / 2)); ps = [q for q in ps if q.area > 6]
    if not ps: return None
    return min(ps, key=lambda q: (q.distance(f) > 2, -q.area))

def reparte(iv, ancho_max=13.0, ancho_min=4.0):
    """Ubica en fila los locales de un tramo, lo más cerca posible de su punto deseado."""
    st = iv['st']
    if not st: return []
    st.sort(key=lambda s: (s['t'], s['s']['name'])); L = iv['b'] - iv['a']
    w = min(ancho_max, max(ancho_min, L / len(st)))
    if w * len(st) > L: w = L / len(st)
    pos = [min(max(s['t'] - w / 2, iv['a']), iv['b'] - w) for s in st]
    for i in range(1, len(pos)): pos[i] = max(pos[i], pos[i - 1] + w)
    if pos[-1] + w > iv['b']:
        pos[-1] = iv['b'] - w
        for i in range(len(pos) - 2, -1, -1): pos[i] = min(pos[i], pos[i + 1] - w)
    return [(s['s'], p, p + w) for s, p in zip(st, pos)]


def foodcourt(piso, nombre, centro, hw, hd, locales, acceso=None):
    """Patio de comidas: puestos en U alrededor de un área de mesas."""
    cx, cy = centro; c = piso.cerca(cx, cy, acceso); q = c['line'].interpolate(c['line'].project(Point(cx, cy)))
    d = math.hypot(cx - q.x, cy - q.y)
    ux, uy = ((cx - q.x) / d, (cy - q.y) / d) if d > 3 else (0, 1)
    vx, vy = -uy, ux
    P = lambda a, b: (cx + vx * a + ux * b, cy + vy * a + uy * b)      # a: a lo ancho, b: hacia el fondo
    sala = Polygon([P(-hw, -hd), P(hw, -hd), P(hw, hd), P(-hw, hd)])
    prof = 5.5; exterior = Polygon([P(-hw - prof, -hd), P(hw + prof, -hd), P(hw + prof, hd + prof), P(-hw - prof, hd + prof)])
    piso.suelo = unary_union([piso.suelo, sala]); piso.occ_union = None
    u = LineString([P(-hw, -hd + 1), P(-hw, hd), P(hw, hd), P(hw, -hd + 1)])
    n = len(locales); paso = u.length / max(n, 1); out = []
    for i, s in enumerate(sorted(locales, key=lambda s: s['name'])):
        t = (i + .5) * paso; a, b = u.interpolate(max(0, t - paso / 2)), u.interpolate(min(u.length, t + paso / 2))
        m = u.interpolate(t); dx, dy = b.x - a.x, b.y - a.y; k = math.hypot(dx, dy) or 1; nx, ny = -dy / k, dx / k
        if (m.x + nx - cx) ** 2 + (m.y + ny - cy) ** 2 < (m.x - cx) ** 2 + (m.y - cy) ** 2: nx, ny = -nx, -ny
        pol = Polygon([(a.x, a.y), (b.x, b.y), (b.x + nx * prof, b.y + ny * prof), (a.x + nx * prof, a.y + ny * prof)]).buffer(0)
        pol = pol.difference(piso.libre().buffer(-.4)); pol = mayor(pol)
        if pol is None or pol.area < 3: pol = Point(m.x + nx * 2, m.y + ny * 2).buffer(1.6, cap_style=3)
        out.append((s, pol, (m.x - nx * 2.5, m.y - ny * 2.5)))
    for _, p, _ in out: piso.ocupado.append(p)
    piso.ocupa(exterior.difference(sala).buffer(-.3))
    ins = 2.5
    piso.lazos.append(dict(pts=[P(-hw + ins, -hd + 1), P(-hw + ins, hd - ins), P(hw - ins, hd - ins), P(hw - ins, -hd + 1), P(-hw + ins, -hd + 1)], sala=sala, centro=P(0, -hd + 1)))
    return out, dict(name=nombre, x=r1(cx), y=r1(cy), poly=anillo(sala))


# ───────────── grafo peatonal ─────────────
class Grafo:
    def __init__(self): self.nodos, self.aristas, self.lineas = [], {}, []

    def nodo(self, f, x, y): self.nodos.append((f, x, y)); return len(self.nodos) - 1

    def linea(self, f, line): self.lineas.append(dict(f=f, line=line, ts={})); return self.lineas[-1]

    def en(self, ln, t, junta=1.2):
        t = min(max(t, 0), ln['line'].length)
        for k, n in ln['ts'].items():
            if abs(k - t) < junta: return n
        p = ln['line'].interpolate(t); n = self.nodo(ln['f'], p.x, p.y); ln['ts'][t] = n; return n

    def une(self, a, b, tipo=0):
        if a != b: self.aristas[(min(a, b), max(a, b))] = tipo

    def acceso(self, f, x, y, solo=None):
        ls = [l for l in (solo or self.lineas) if l['f'] == f]; p = Point(x, y)
        l = min(ls, key=lambda l: l['line'].distance(p)); return self.en(l, l['line'].project(p))

    def cruces(self):
        for i, a in enumerate(self.lineas):
            self.en(a, 0, .5); self.en(a, a['line'].length, .5)
            for p in a['line'].coords[1:-1]: self.en(a, a['line'].project(Point(p)), .5)
            for b in self.lineas[i + 1:]:
                if a['f'] != b['f']: continue
                g = a['line'].intersection(b['line'])
                pts = [] if g.is_empty else ([g] if g.geom_type == 'Point' else [q for q in getattr(g, 'geoms', []) if q.geom_type == 'Point'])
                if g.geom_type in ('LineString', 'MultiLineString') and not g.is_empty: pts = [Point(c) for q in ([g] if g.geom_type == 'LineString' else g.geoms) for c in (q.coords[0], q.coords[-1])]
                for p in pts: self.une(self.en(a, a['line'].project(p)), self.en(b, b['line'].project(p)))
                if not pts:
                    for u, v in ((a, b), (b, a)):
                        for e in (0, u['line'].length):
                            q = u['line'].interpolate(e)
                            if v['line'].distance(q) < 9: self.une(self.en(u, e), self.en(v, v['line'].project(q)))

    def cierra(self):
        for l in self.lineas:
            ks = sorted(l['ts'])
            for a, b in zip(ks, ks[1:]): self.une(l['ts'][a], l['ts'][b])
        # funde nodos que coinciden
        rep, idx = {}, {}
        for i, (f, x, y) in enumerate(self.nodos): rep[i] = idx.setdefault((f, round(x * 2), round(y * 2)), i)
        usados = sorted(set(rep.values())); nuevo = {o: i for i, o in enumerate(usados)}
        self.mapa = {i: nuevo[rep[i]] for i in rep}
        nodos = [self.nodos[i] for i in usados]; ar = {}
        for (a, b), t in self.aristas.items():
            a, b = self.mapa[a], self.mapa[b]
            if a != b: ar[(min(a, b), max(a, b))] = t
        return nodos, ar


def construir(mall):
    geo, info = G.MALLS[mall], INFO[mall]
    osm = json.loads((FUENTES / 'osm.json').read_text())[mall]
    lats, lons = [p[0] for p in osm['outline']], [p[1] for p in osm['outline']]
    lat0, lon0 = (min(lats) + max(lats)) / 2, (min(lons) + max(lons)) / 2
    kx, ky = 111320 * math.cos(math.radians(lat0)), 110574
    XY = lambda la, lo: ((lo - lon0) * kx, (la - lat0) * ky)
    contorno = Polygon([XY(*p) for p in osm['outline']]).buffer(0)
    dirs = json.loads((FUENTES / f'directorio_{mall}.json').read_text()); propios = dirs[:]
    for e in EXTRA.get(mall, []): dirs.append(dict(e, unit='', url=info['web'], fuente='plano'))
    if mall == 'albrook':      # número y posición de cada local según el plano oficial
        con, solo = PA.cruza(dirs, G); nu = lambda l: 'Kiosco ' + l['unit'][1:] if l['kiosk'] else l['unit'] + (' (edificio exterior)' if l['unit'] in PA.AFUERA else '')
        geo = dict(geo, pois=[p for p in geo['pois'] if p[0] not in PA.SERVICIOS] + PA.servicios(G))
        cerca = lambda l: min((c for c in geo['corridors'][l['floor']] if c['zone']), key=lambda c: LineString(c['pts']).distance(Point(l['xy'])))['zone']
        for i, (l, xy, seguro) in con.items(): dirs[i].update(unit=nu(l), level=l['floor'], kiosk=l['kiosk'], zone=l['zone'] or dirs[i].get('zone') or cerca(l), pos=xy, seguro=seguro)
        for l in solo: dirs.append(dict(name=l['name'], level=l['floor'], zone=l['zone'] or cerca(l), kiosk=l['kiosk'], unit=nu(l), cat=PA.CATS[PA.limpio(l['name'])], url='', pos=l['xy'], seguro=l['seguro'], plano=True))
    gps = {}
    for n, la, lo, lv in osm.get('puntos', []): gps.setdefault(norm(n), []).append((XY(la, lo), int(lv) if lv and str(lv).isdigit() else None))

    pisos = {}
    for fid, nom in geo['floors'].items():
        cs = geo['corridors'][fid]
        suelo = unary_union([LineString(c['pts']).buffer(c['w'] + c['depth'] * .8) for c in cs])
        cont = unary_union([contorno, suelo.intersection(contorno.buffer(4))]).buffer(0)
        pisos[fid] = Piso(fid, nom, cs, mayor(cont))

    # 1. fichas de locales
    tiendas, vistos = [], {}
    alias = ALIAS.get(mall, {})
    for s in dirs:
        base = slug(s['name']); piso = s['level'] if s['level'] in pisos else 1
        sid = s.get('id')        # una vez asignado no cambia: de él dependen favoritos, reseñas y facturas
        if not sid:
            sid = f"{mall}-{base}" + (f"-{slug(s['unit'])[:14]}" if s.get('unit') and (s.get('plano') or base in vistos) else (f"-{slug(s.get('zone') or s.get('food') or str(piso))}" if base in vistos else ''))
            while any(t['id'] == sid for t in tiendas) or any(o.get('id') == sid for o in dirs): sid += 'b'
            s['id'] = sid
        vistos[base] = 1
        cat = CAT_FIX.get(norm(s['name']), s['cat'])
        t = dict(id=sid, name=s['name'].strip(), floor=piso, unit=(s.get('unit') or '').strip(' .()'), cat=cat, zone=s.get('zone') or s.get('food') or '', kiosk=bool(s.get('kiosk')), conf=1, url=s.get('url') or '')
        if s.get('phone'): t['phone'] = s['phone']
        h = horario(s.get('hours'))
        if h and h != [list(x) if x else None for x in info['hours']]: t['hours'] = h
        anc = s.get('anchor') or alias.get(s['name'], s['name'])
        t['_anc'] = geo['anchors'].get(anc); t['_food'] = s.get('food')
        if s.get('pos'): t['_xy'] = s['pos']; t['conf'] = 2 if s['seguro'] else 1
        if s.get('plano'): t['plano'] = True
        k = clave_unidad(mall, t['unit']) if mall != 'albrook' else None
        if not k and s.get('junto'):      # la ficha solo dice «al lado de…»: se toma el número del vecino, en el piso del local
            ve = next((o for o in dirs if norm(o['name']).startswith(norm(s['junto'])) or norm(s['junto']).startswith(norm(o['name']))), None); k = ve and clave_unidad(mall, ve['unit'])
            if k: k = (k[0] if k[2] else str(piso), k[1] + .5, False)
        if k:
            serie, num, kio = k
            if serie is None: serie = {1: 'A', 2: 'B', 3: 'C'}[piso]
            tabla = geo['calib'].get(serie)
            if tabla: t['_xy'] = interpola(tabla, num); t['conf'] = info['precision']
            if kio or serie.startswith('K'): t['kiosk'] = True
        cand = [p for p, lv in gps.get(norm(t['name']), []) if lv in (None, piso)] or [p for p, lv in gps.get(norm(t['name']), [])][:1]
        if cand:
            ref = t.get('_xy'); t['_xy'] = min(cand, key=lambda p: math.dist(p, ref)) if ref else cand[0]; t['conf'] = 3
        tiendas.append(t)

    grafo_acc = []   # (tienda, piso, punto de acceso)
    foods = {f: [] for f in pisos}

    leidos = json.loads((FUENTES / f'directorio_{mall}.json').read_text())
    if any('id' not in o for o in leidos):      # guarda el identificador de los locales nuevos
        for o, s in zip(leidos, propios): o['id'] = s['id']
        (FUENTES / f'directorio_{mall}.json').write_text(json.dumps(leidos, ensure_ascii=False, indent=1))

    # 2. patios de comida
    for nom, (f, centro, hw, hd) in geo.get('foodcourts', {}).items():
        ls = [t for t in tiendas if t['_food'] == nom and '_poly' not in t]
        puestos, area = foodcourt(pisos[f], nom, centro, hw, hd, ls)
        foods[f].append(area)
        for t, p, q in puestos: t['floor'] = f; t['_poly'] = p; t['conf'] = 2; grafo_acc.append((t, f, p, q))

    # 3. anclas
    for t in tiendas:
        if not t['_anc']: continue
        f, (x, y), w, d = t['_anc']; p = pisos[f].ancla(x, y, w, d)
        if p is None: print('  ancla sin espacio', mall, t['name'], flush=True); continue
        t['floor'] = f; t['_poly'] = p; t['conf'] = max(t['conf'], info['precision']); t['kiosk'] = False; grafo_acc.append((t, f, p, None))
    por_nombre = {t['name']: t for t in tiendas}
    for nom, lst in OTROS_PISOS.get(mall, {}).items():
        t = por_nombre.get(nom)
        if not t or '_poly' not in t: continue
        for f, (x, y), w, d in lst:
            p = pisos[f].ancla(x, y, w, d)
            if p is not None: t.setdefault('_alt', []).append((f, p))

    # 4. kioscos sobre el eje del pasillo
    for f, P in pisos.items():
        ks = [t for t in tiendas if t['floor'] == f and t['kiosk'] and '_poly' not in t]; usados = []
        for i, t in enumerate(sorted(ks, key=lambda t: t['name'])):
            cs = [c for c in P.corr if c['zone'] and c['zone'] == t['zone']] or P.corr
            if '_xy' in t: cand = [t['_xy']]
            else:
                tot = sum(c['line'].length for c in cs); cand = []
                d0 = (i * 0.618034 % 1) * tot
                for c in cs:
                    if d0 <= c['line'].length: q = c['line'].interpolate(d0); cand = [(q.x, q.y)]; break
                    d0 -= c['line'].length
            c = P.cerca(*cand[0], cs if not '_xy' in t else None); tt = c['line'].project(Point(cand[0])); mejor = None
            for paso in range(0, 60):
                for sg in (1, -1):
                    u = tt + sg * paso * 2
                    if 3 < u < c['line'].length - 3:
                        q = c['line'].interpolate(u)
                        if all(math.dist((q.x, q.y), v) > 5 for v in usados): mejor = (u, q); break
                if mejor: break
            if not mejor: mejor = (tt, c['line'].interpolate(tt))
            u, q = mejor; usados.append((q.x, q.y)); ux, uy = P.direccion(c, u)
            pol = affinity.translate(affinity.rotate(box(-1.6, -1.3, 1.6, 1.3), math.degrees(math.atan2(uy, ux))), q.x, q.y)
            t['_poly'] = pol; grafo_acc.append((t, f, pol, (q.x, q.y)))

    # 5. locales con fachada
    for f, P in pisos.items():
        pend = [t for t in tiendas if t['floor'] == f and '_poly' not in t]
        ivs = intervalos(P, P.corr)
        cap = lambda iv, m=4.6: max(1, int((iv['b'] - iv['a']) / m))
        con = [t for t in pend if '_xy' in t]; sin = [t for t in pend if '_xy' not in t]
        def mejor_tramo(xy, lista, tope):
            best = None
            for iv in lista:
                if len(iv['st']) >= cap(iv, tope): continue
                ln = iv['c']['line']; tt = min(max(ln.project(Point(xy)), iv['a']), iv['b']); d = math.dist(frente(P, iv, tt), xy)
                if best is None or d < best[0]: best = (d, iv, tt)
            return best
        orden = []
        for t in con:
            b = mejor_tramo(t['_xy'], ivs, .5); orden.append((b[0] if b else 0, t))
        for _, t in sorted(orden, key=lambda o: (-o[1]['conf'], o[0], o[1]['name'])):
            b = mejor_tramo(t['_xy'], ivs, 4.6) or mejor_tramo(t['_xy'], ivs, .5)
            b[1]['st'].append(dict(s=t, t=b[2]))
        # por zona: se reparten a lo largo de los pasillos de su zona
        grupos = {}
        for t in sin: grupos.setdefault(t['zone'], []).append(t)
        for z, ls in grupos.items():
            propios = [iv for iv in ivs if iv['c']['zone'] == z] if z else []
            lista = propios or ivs
            if z and not propios:   # la zona no tiene pasillo propio en este piso: el más cercano
                ref = [c for q in pisos.values() for c in q.corr if c['zone'] == z]
                if ref:
                    cc = ref[0]['line'].centroid; ivs2 = sorted(ivs, key=lambda iv: iv['c']['line'].distance(cc)); lista = ivs2[:4]
            ls.sort(key=lambda t: norm(t['name'])); lista = list(lista); libres = lambda iv: (iv['b'] - iv['a']) - 6 * len(iv['st'])
            centro_z = unary_union([iv['c']['line'] for iv in lista]).centroid
            otros = sorted((iv for iv in ivs if iv not in lista and libres(iv) > 12), key=lambda iv: iv['c']['line'].interpolate((iv['a'] + iv['b']) / 2).distance(centro_z))
            while sum(max(0, libres(iv)) for iv in lista) < 6.0 * len(ls) and otros: lista.append(otros.pop(0))
            # cada uno al hueco más grande que quede, para no correr a los que sí tienen posición conocida
            for t in ls:
                mejor = None
                for iv in lista:
                    if len(iv['st']) >= cap(iv) and any(len(o['st']) < cap(o) for o in lista): continue
                    ps = sorted([iv['a']] * 1 + [q['t'] for q in iv['st']] + [iv['b']])
                    for k, (u, v) in enumerate(zip(ps, ps[1:])):
                        borde = (k == 0) + (k == len(ps) - 2); hueco = (v - u) * (1 + .5 * borde)      # en las puntas no hay que compartir ancho
                        if mejor is None or hueco > mejor[0]: mejor = (hueco, iv, (u + v) / 2)
                mejor[1]['st'].append(dict(s=t, t=mejor[2]))
        ivs.sort(key=lambda iv: -len(iv['st']) / (iv['b'] - iv['a']))
        for iv in ivs:
            if not iv['st']: continue
            util = _tramos(P, iv['c'], iv['sg'], iv['a'], iv['b'], 3)
            if util:   # recorta las esquinas que ya ocupó otro tramo
                iv['a'], iv['b'] = max(util, key=lambda u: u[1] - u[0])
            fila = reparte(iv); planos = []
            for t, a, b in fila:
                pf = fondo(P, iv['c'], iv['sg'], (a + b) / 2); planos.append(next((q for q in (local_poly(P, iv, a, b, prof) for prof in (pf, min(pf, 7))) if q is not None), None))
            for i in range(1, len(planos)):      # en las curvas los vecinos se pisan: se parte el terreno común por la mitad
                for j in range(max(0, i - 4), i):
                    u, v = planos[j], planos[i]
                    if u is None or v is None or u.intersection(v).area < .5: continue
                    fu, fv = (Point(frente(P, iv, (fila[k][1] + fila[k][2]) / 2)) for k in (j, i)); d = math.dist(fu.coords[0], fv.coords[0])
                    if d < .5: continue
                    nx, ny = (fv.x - fu.x) / d, (fv.y - fu.y) / d; mx, my = (fu.x + fv.x) / 2, (fu.y + fv.y) / 2; R = 90
                    lado = lambda sg: Polygon([(mx - ny * R, my + nx * R), (mx + ny * R, my - nx * R), (mx + ny * R + sg * nx * R, my - nx * R + sg * ny * R), (mx - ny * R + sg * nx * R, my + nx * R + sg * ny * R)])
                    comun = u.intersection(v); u2, v2 = u.difference(comun.intersection(lado(1))), v.difference(comun.intersection(lado(-1)))
                    if partes(u2) and partes(v2): planos[j], planos[i] = mayor(u2), mayor(v2)
            for (t, a, b), pol in zip(fila, planos):
                if pol is None:
                    x, y = frente(P, iv, (a + b) / 2); ux, uy = P.direccion(iv['c'], (a + b) / 2)
                    pol = affinity.translate(affinity.rotate(box(-1.6, -1.6, 1.6, 1.6), math.degrees(math.atan2(uy, ux))), x - uy * iv['sg'] * 2, y + ux * iv['sg'] * 2)
                t['_poly'] = pol; P.ocupado.append(pol); fx, fy = iv['c']['line'].interpolate((a + b) / 2).coords[0]
                grafo_acc.append((t, f, pol, (fx, fy)))
            P.occ_union = None
        # huecos: bloques sin identificar
        for iv in intervalos(P, P.corr):
            cur = iv['a']
            while iv['b'] - cur > 3.5:
                fin = min(cur + 14, iv['b']); fin = iv['b'] if iv['b'] - fin < 4 else fin
                q = local_poly(P, iv, cur, fin, fondo(P, iv['c'], iv['sg'], (cur + fin) / 2))
                if q is not None and q.area > 12: P.bloques.append(q); P.ocupado.append(q)
                cur = fin
            P.occ_union = None

    # 6. grafo
    gr = Grafo(); lazos = {}
    for f, P in pisos.items():
        for c in P.corr: gr.linea(f, c['line'])
        for lz in P.lazos: lazos[id(lz)] = gr.linea(f, LineString(lz['pts']))
    base = [l for l in gr.lineas if l not in lazos.values()]
    gr.cruces()
    for f, P in pisos.items():
        for lz in P.lazos:
            ln = lazos[id(lz)]; a = gr.acceso(f, *lz['centro'], solo=base)
            for q in (0, ln['line'].length * .5, ln['line'].project(Point(lz['centro']))): 
                n = gr.en(ln, q)
                if q != ln['line'].length * .5: gr.une(a, n)
    for t, f, pol, acc in grafo_acc:
        x, y = acc if acc else pol.centroid.coords[0]
        t['_nodo'] = gr.acceso(f, x, y)
        for i, (fa, pa) in enumerate(t.get('_alt', [])): t.setdefault('_altn', []).append(gr.acceso(fa, *pa.centroid.coords[0]))
    pois = []
    nomb = {'escalator': 'Escaleras eléctricas', 'elevator': 'Elevador', 'stairs': 'Escaleras'}
    for tipo, fa, pa, fb, pb, conf in geo['vertical']:
        a, b = gr.acceso(fa, *pa), gr.acceso(fb, *pb); gr.une(a, b, {'escalator': 1, 'elevator': 2, 'stairs': 3}[tipo])
        for f, n in ((fa, a), (fb, b)):
            _, x, y = gr.nodos[n]
            if not any(p['kind'] == tipo and p['floor'] == f and p['_n'] == n for p in pois): pois.append(dict(kind=tipo, floor=f, name=nomb[tipo], x=x, y=y, _n=n, conf=conf))
    for tipo, f, nom, (x, y), conf in geo['pois']: pois.append(dict(kind=tipo, floor=f, name=nom, x=x, y=y, _n=gr.acceso(f, x, y), conf=conf))
    nodos, ar = gr.cierra()

    LL = lambda x, y: (round(lat0 + y / ky, 7), round(lon0 + x / kx, 7))
    tl = []
    for t in tiendas:
        pol = t.pop('_poly'); c = pol.representative_point() if not pol.contains(pol.centroid) else pol.centroid
        o = {k: v for k, v in t.items() if not k.startswith('_')}
        o['x'], o['y'] = r1(c.x), r1(c.y); o['lat'], o['lon'] = LL(c.x, c.y); o['node'] = gr.mapa[t['_nodo']]; o['poly'] = anillo(pol)
        if t.get('_alt'): o['alt'] = [dict(floor=f, x=r1(p.centroid.x), y=r1(p.centroid.y), node=gr.mapa[n], poly=anillo(p)) for (f, p), n in zip(t['_alt'], t['_altn'])]
        for k in ('unit', 'zone', 'url'):
            if not o[k]: o.pop(k)
        if not o['kiosk']: o.pop('kiosk')
        tl.append(o)
    fl = []
    for f, P in pisos.items():
        cont = P.contorno
        if f != min(p for p in pisos if p >= 1) or f == 0:
            todo = unary_union([P.suelo] + P.ocupado + P.bloques); cont = mayor(todo.buffer(9, join_style=2).buffer(-7, join_style=2).intersection(P.contorno.buffer(1))) or cont
        suelo = P.suelo.buffer(0)
        fl.append(dict(id=f, name=P.nombre, outline=anillo(cont, .4), walk=[dict(ext=anillo(q), holes=[anillo(Polygon(h)) for h in q.interiors if Polygon(h).area > 4]) for q in partes(suelo)],
                       blocks=[anillo(b) for b in P.bloques], areas=foods[f],
                       labels=[dict(name=n, x=r1(LineString(max((c for c in P.corr if c['name'] == n), key=lambda c: c['line'].length)['pts']).interpolate(.5, normalized=True).x),
                                    y=r1(LineString(max((c for c in P.corr if c['name'] == n), key=lambda c: c['line'].length)['pts']).interpolate(.5, normalized=True).y),
                                    color=geo['zones'].get(next(c for c in P.corr if c['name'] == n)['zone'] or '', '')) for n in dict.fromkeys(c['name'] for c in P.corr)],
                       lines=[dict(name=c['name'], zone=c['zone'] or '', pts=[r1(v) for p in c['pts'] for v in p]) for c in P.corr]))
    ps = [dict(kind=p['kind'], floor=p['floor'], name=p['name'], x=r1(p['x']), y=r1(p['y']), node=gr.mapa[p['_n']], conf=p['conf'], lat=LL(p['x'], p['y'])[0], lon=LL(p['x'], p['y'])[1]) for p in pois]
    return dict(schema=VERSION_ESQUEMA, id=mall, name=info['name'], short=info['short'], color=info['color'], address=info['address'], phone=info['phone'], web=info['web'], blurb=info['blurb'], hours=info['hours'],
                precision=info['precision'], lat0=lat0, lon0=lon0, kx=round(kx, 3), ky=ky, floors=fl,
                nodes=[[f, r1(x), r1(y)] for f, x, y in nodos], edges=[[a, b, t] for (a, b), t in sorted(ar.items())], stores=sorted(tl, key=lambda s: norm(s['name'])), pois=ps, zones=geo['zones'])


def identifica(datos):
    """Da a cada servicio un id que no cambia aunque el punto se mueva un poco o cambie el orden: va impreso en los QR."""
    f = FUENTES / 'puntos.json'; todos = json.loads(f.read_text()) if f.exists() else {}
    for d in datos:
        previos = todos.setdefault(d['id'], {}); libres = dict(previos)
        for p in d['pois']:
            cerca = [(math.dist((p['x'], p['y']), (v['x'], v['y'])), k) for k, v in libres.items() if (v['kind'], v['floor']) == (p['kind'], p['floor'])]
            m, k = min(cerca, default=(99, None))
            if m > 12: k = next(c for n in range(1, 999) if (c := f"{p['kind']}-{p['floor']}-{n}") not in previos)
            libres.pop(k, None); previos[k] = dict(kind=p['kind'], floor=p['floor'], name=p['name'], x=p['x'], y=p['y']); p['id'] = k
    f.write_text(json.dumps(todos, ensure_ascii=False, indent=0) + '\n')


def escribe(datos):
    hoy = datetime.date.today().isoformat(); SALIDA.mkdir(parents=True, exist_ok=True)
    man = dict(schema=VERSION_ESQUEMA, generated=hoy, malls=[]); previo = SALIDA / 'manifest.json'
    viejo = {m['id']: m for m in json.loads(previo.read_text())['malls']} if previo.exists() else {}
    for d in datos:
        txt = json.dumps(d, ensure_ascii=False, separators=(',', ':')); h = hashlib.sha256(txt.encode()).hexdigest()
        v = viejo.get(d['id']); fecha = v['updated'] if v and v['sha256'] == h else hoy
        (SALIDA / f"{d['id']}.json").write_text(txt)
        man['malls'].append(dict(id=d['id'], name=d['name'], short=d['short'], color=d['color'], file=f"{d['id']}.json", sha256=h, updated=fecha, stores=len(d['stores']), floors=len(d['floors']), lat=round(d['lat0'], 6), lon=round(d['lon0'], 6), address=d['address'], blurb=d['blurb'], hours=d['hours'], precision=d['precision']))
    if viejo and all(viejo.get(m['id'], {}).get('sha256') == m['sha256'] for m in man['malls']): man['generated'] = json.loads(previo.read_text())['generated']
    (SALIDA / 'manifest.json').write_text(json.dumps(man, ensure_ascii=False, indent=1))
    with open(SALIDA / 'locales_gps.csv', 'w', newline='') as fh:
        w = csv.writer(fh); w.writerow(['mall', 'local', 'categoria', 'piso', 'numero', 'zona', 'latitud', 'longitud', 'precision', 'web'])
        et = {4: 'verificada en sitio', 3: 'GPS (OpenStreetMap)', 2: 'por numero de local o plano', 1: 'aproximada'}
        for d in datos:
            fn = {f['id']: f['name'] for f in d['floors']}
            for s in d['stores']: w.writerow([d['name'], s['name'], s['cat'], fn[s['floor']], s.get('unit', ''), s.get('zone', ''), s['lat'], s['lon'], et[s['conf']], s.get('url', '')])


def render(datos):
    import matplotlib; matplotlib.use('Agg'); import matplotlib.pyplot as plt; from matplotlib.patches import Polygon as MP
    cats = dict(moda='#F472B6', calzado='#FB923C', deportes='#4ADE80', belleza='#E879F9', joyeria='#FACC15', accesorios='#FBBF24', tecnologia='#60A5FA', hogar='#A3E635', departamentos='#818CF8', supermercado='#34D399', ninos='#F87171', comida='#FB7185', cafe='#D6A46C', entretenimiento='#A78BFA', bancos='#94A3B8', servicios='#CBD5E1', salud='#2DD4BF', regalos='#FDA4AF', automotriz='#9CA3AF', mascotas='#86EFAC')
    out = RAIZ / 'tools' / 'render'; out.mkdir(exist_ok=True); par = lambda l: list(zip(l[::2], l[1::2]))
    for d in datos:
        for f in d['floors']:
            o = par(f['outline']); xs, ys = zip(*o); w, h = max(xs) - min(xs), max(ys) - min(ys); esc = 16 / max(w, h)
            fig, ax = plt.subplots(figsize=(max(w * esc, 5), max(h * esc, 5)))
            ax.add_patch(MP(o, fc='#EEF1F6', ec='#94A3B8', lw=1.5))
            for q in f['walk']:
                ax.add_patch(MP(par(q['ext']), fc='white', ec='#CBD5E1', lw=.5))
                for k in q['holes']: ax.add_patch(MP(par(k), fc='#EEF1F6', ec='#CBD5E1', lw=.5))
            for b in f['blocks']: ax.add_patch(MP(par(b), fc='#DDE3EC', ec='white', lw=.4))
            for s in d['stores']:
                for q in [s] + s.get('alt', []):
                    if q['floor'] == f['id']:
                        ax.add_patch(MP(par(q['poly']), fc=cats.get(s['cat'], '#ccc'), ec='white', lw=.5)); ax.text(q['x'], q['y'], s['name'][:16], fontsize=3.2, ha='center', va='center')
            for a, b, t in d['edges']:
                A, B = d['nodes'][a], d['nodes'][b]
                if A[0] == B[0] == f['id']: ax.plot([A[1], B[1]], [A[2], B[2]], '-', c='#2563EB', lw=.4)
            for p in d['pois']:
                if p['floor'] == f['id']: ax.plot(p['x'], p['y'], {'exit': 's', 'wc': 'o', 'escalator': '^', 'elevator': 'D'}.get(p['kind'], '*'), c={'exit': 'green', 'wc': 'blue', 'escalator': 'red', 'elevator': 'purple'}.get(p['kind'], 'black'), ms=5)
            ax.set_aspect('equal'); ax.autoscale(); ax.set_title(f"{d['name']} · {f['name']} · {sum(s['floor'] == f['id'] for s in d['stores'])} locales"); ax.axis('off')
            fig.savefig(out / f"{d['id']}_{f['id']}.png", dpi=130, bbox_inches='tight'); plt.close(fig)


if __name__ == '__main__':
    from concurrent.futures import ProcessPoolExecutor
    with ProcessPoolExecutor() as ex: datos = list(ex.map(construir, INFO))
    for d in datos:
        print(f"{d['name']:20s} {len(d['stores']):4d} locales  {len(d['nodes']):4d} nodos  {len(d['edges']):4d} tramos  {len(d['pois']):3d} servicios  conf {[sum(s['conf'] == c for s in d['stores']) for c in (3, 2, 1)]}")
    identifica(datos); cambios = correcciones.leer()
    for d in datos:
        if n := correcciones.corrige(d, cambios): print(f"{d['name']}: {n} cambios verificados por los dueños")
    escribe(datos)
    if '--render' in sys.argv:
        with ProcessPoolExecutor() as ex: list(ex.map(render, [[d] for d in datos]))
