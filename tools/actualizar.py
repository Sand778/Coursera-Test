#!/usr/bin/env python3
"""Actualiza los directorios de los malls desde sus páginas públicas y OpenStreetMap (todo gratis).

    python3 tools/actualizar.py                 # lee las páginas y actualiza tools/fuentes/
    python3 tools/actualizar.py --probar        # solo muestra qué cambiaría
    python3 tools/actualizar.py --desde carpeta # usa páginas guardadas: carpeta/<mall>*.html

Es prudente a propósito: si una página no responde, cambia de formato o trae menos del 70 % de los
locales, ese mall se queda como estaba. Lo corregido a mano (categoría, nombre) se conserva.
Soho no publica un directorio completo, así que su lista se mantiene a mano en tools/fuentes/directorio_soho.json.
"""
import gzip, html, json, re, sys, time, unicodedata, urllib.parse, urllib.request
from html.parser import HTMLParser
from pathlib import Path

FUENTES = Path(__file__).resolve().parent / 'fuentes'
AGENTE = 'Mozilla/5.0 (compatible; RutaMall-datos/1.0)'
MINIMO = 0.7
MAPA_ALTAPLAZA = 'https://altaplazamall.com/tiendas-sitemap.xml'     # índice público con la ficha de cada local
SITIOS = {   # mall -> (ruta que identifica la ficha de un local, páginas; cada página puede tener alternativas)
    'albrook': ('/locales/', [['https://www.albrookmall.com/locales.html', 'https://www.albrookmall.com/locales']]),
    'metromall': (r'/panama/(?:tiendas|restaurantes)/', [['https://metromallonline.com/panama/tiendas'], ['https://metromallonline.com/panama/restaurantes']]),
    'multiplaza': (r'/panama/(?:tiendas|restaurantes)/', [['https://multiplaza.com/panama/tiendas'], ['https://multiplaza.com/panama/restaurantes']]),
    'altaplaza': ('/tiendas/', None),                                 # se lee ficha por ficha
}
# Cómo llama cada sitio a sus secciones -> categoría de la app
SECCIONES = [('cafe', 'cafe|helad|postre|smoothie'), ('comida', 'restaurante|food|comida|bar-'), ('tecnologia', 'tecnolog'), ('calzado', 'calzado'), ('joyeria', 'joyer|reloj'), ('accesorios', 'accesorio|lente'),
             ('belleza', 'belleza|cosmet|barber|perfum'), ('deportes', 'deport'), ('departamentos', 'departamento'), ('bancos', 'banco'), ('hogar', 'hogar|decorac'), ('ninos', 'nino|bebe|juguet|infantil'), ('salud', 'salud|farmacia|optica'),
             ('entretenimiento', 'diversion|entretenimiento|cine'), ('automotriz', 'automotr'), ('regalos', 'regalo|manualidad|libro'), ('supermercado', 'supermercado'), ('moda', 'moda|lencer|ropa'), ('servicios', 'servicio|imprenta|turismo')]
NOMBRES = [('comida', r'pizza|grill|chicken|pollo|sushi|burger|restaur|parrilla|ramen|taco|wok|bistro'), ('cafe', r'\bcaf|helad|yogurt|gelat|bakery|panader|dulce|coffee'), ('salud', r'optic|farmaci|dental|clinic|vision'),
           ('belleza', r'perfum|beauty|salon|nails|barber|spa\b'), ('tecnologia', r'phone|movil|cell|tech|celular'), ('joyeria', r'joyer|jewel|silver|watch|reloj'), ('calzado', r'shoe|zapat|calzad'), ('bancos', r'banc|bank|atm'), ('deportes', r'sport|gym|fit')]
PASILLOS = 'Canguro|Cebra|Delfín|Dino|Elefante|Gorila|Hipopótamo|Jirafa|Koala|León|Orca|Oso Panda|Pingüino|Rinoceronte|Tigre|Tortuga|Tucán'

def llano(s): return re.sub(r'\s+', ' ', ''.join(c for c in unicodedata.normalize('NFD', s.lower()) if unicodedata.category(c) != 'Mn')).strip()
def clave(s): return re.sub(r'[^a-z0-9]+', '', llano(s))
def ficha(u): return urllib.parse.unquote(re.sub(r'(\.html)?/*([?#].*)?$', '', u).rsplit('/', 1)[-1]).lower()
def enlace(u): return urllib.parse.quote(urllib.parse.unquote(u), safe=":/?&=#'(),!*")

class Lector(HTMLParser):
    """Agrupa los textos de una página por la ficha de local a la que pertenecen, sin depender de clases CSS."""
    def __init__(s, patron): super().__init__(); s.pat = re.compile(patron + r'[^/?#]+'); s.orden, s.t, s.act, s.mudo, s.clase = [], {}, None, 0, ''
    def handle_starttag(s, tag, at):
        at = dict(at)
        if tag in ('script', 'style', 'noscript'): s.mudo += 1
        if tag in ('li', 'article') and at.get('class'): s.clase = at['class']
        if tag in ('footer', 'nav', 'header'): s.act = None
        if tag == 'a' and at.get('href'):
            h = at['href']
            if s.pat.search(h) and not h.startswith('#'):
                s.act = ficha(h)
                if s.act not in s.t: s.orden.append(s.act); s.t[s.act] = dict(url=h, textos=[], clase=s.clase)
            elif not h.startswith(('tel:', 'mailto:', '#')): s.act = None
    def handle_endtag(s, tag):
        if tag in ('script', 'style', 'noscript') and s.mudo: s.mudo -= 1
    def handle_data(s, d):
        d = re.sub(r'\s+', ' ', html.unescape(d)).strip()
        if d and s.act and not s.mudo and d not in s.t[s.act]['textos']: s.t[s.act]['textos'].append(d)

def leer(mall, paginas):
    if mall == 'altaplaza': return [d for d in map(leer_ficha, paginas) if d]
    r = {}
    for pag in paginas:
        l = Lector(SITIOS[mall][0]); l.feed(pag); base = 'https://' + {'albrook': 'www.albrookmall.com', 'metromall': 'metromallonline.com', 'multiplaza': 'multiplaza.com'}[mall]
        for k in l.orden:
            x = l.t[k]
            if x['textos'] and k not in r: r[k] = dict(x, url=re.sub('^(https?://[^/]+)?', base, enlace(x['url']), count=1).rstrip('/'), comida='/restaurantes/' in x['url'])
    return [interpretar(mall, x) for x in r.values()]

def textos(pag):
    pag = re.sub(r'(?s)<(script|style|noscript).*?</\1>', ' ', pag)
    return [t for t in (re.sub(r'\s+', ' ', x).strip() for x in re.sub(r'<[^>]+>', '\n', html.unescape(pag)).split('\n')) if t]

def unidad_altaplaza(u, nivel):
    """«LOCALES 0-217F», «K 0--21», «K1 1-15», «206F» -> 0-217F, K0-21, K1-15, 0-206F"""
    u = re.sub(r'LOCAL(ES)?|KIOSCO|:', ' ', u.upper()).strip()
    if re.match('NIVEL|PLANTA', u): return ''
    u = re.sub(r'^K\d\s+(\d-)', r'K\1', u); u = re.sub(r'-+', '-', re.sub(r'\s+', '', u)).replace(',', ', ')
    for pat, sale in ((r'^K-?([012])-(\d\d[A-Z]?)$', r'K\1-\2'), (r'^(\d\d\d[A-Z]?)$', f'{(nivel or 1) - 1}-\\1'), (r'^([012])(\d\d\d[A-Z]?)$', r'\1-\2'), (r'^([012])-0(\d)$', r'\1-10\2')):
        if re.match(pat, u): return re.sub(pat, sale, u)
    return u

def leer_ficha(pag):
    """Ficha de un local en el sitio de Altaplaza."""
    t = textos(pag); url = re.search(r'<link rel="canonical" href="([^"]+)"', pag)
    if not t or not url or 'Ubicación en el mall' not in t or 'Contácto' not in t: return None
    i, j = t.index('Ubicación en el mall'), t.index('Contácto'); donde = t[i + 1:j]; n = llano(donde[-1]) if donde else ''
    nivel = int(re.search(r'\d', n).group(0)) + 1 if re.search(r'nivel.*\d', n) else 1 if 'baja' in n else None
    d = dict(name=re.sub(r'\s+[-–] Altaplaza$', '', t[0]), url=url.group(1).rstrip('/'), secciones=' '.join(sorted(set(re.findall(r'categoria_tienda-([a-z0-9-]+)', pag)))), unit=unidad_altaplaza(donde[0], nivel) if donde else '')
    m = re.match(r'^K?([012])-?\d', d['unit']); d['level'] = 0 if re.match('S-?1', d['unit']) else int(m.group(1)) + 1 if m else nivel; d['comida'] = 'restaurante' in d['secciones'] or 'food' in d['secciones']
    tel = re.sub(r'\D', '', t[j + 1]) if j + 1 < len(t) and t[j + 1].startswith('T:') else ''
    if len(tel) > 8 and tel.startswith('507'): tel = tel[3:]
    if len(tel) in (7, 8): d['phone'] = f'{tel[:-4]}-{tel[-4:]}'
    k = t.index('Compartir esta tienda:') if 'Compartir esta tienda:' in t else i
    ho = [x for x in t[k + 1:i] if re.search(r'\d\s*(:\d\d)?\s*([ap]\.?\s*m|md)|cerrado', x, re.I) and ':' in x]
    if ho: d['hours'] = ho
    ref = next((m.group(1) for m in (re.search(r'(?i)(?:al lado de|a un costado de|frente al?|entre) ([^,.]+)', x) for x in t[:j] if re.search(r'(?i)^ubicación:|costado de', x)) if m), None)
    if ref and not d['unit']: d['junto'] = re.split(' y ', ref)[0].strip()
    return d

def interpretar(mall, x):
    t = x['textos']; resto = t[1:]; loc = next((s for s in resto if re.search(r'nivel|planta|piso|local\b|sotano', llano(s))), ''); d = dict(name=t[0], url=x['url'], secciones=llano(' '.join(resto) + ' ' + x['clase']), comida=x['comida'])
    ho = [s for s in resto if re.search(r'\d\s*(:\d\d)?\s*[ap]\.?\s*m|\bL-|: *cerrado', s, re.I)]
    if ho: d['hours'] = ho
    n = llano(loc)
    if mall == 'albrook':
        # «Sección, T - Tigre, Planta Baja, Kioskos…»
        d['level'] = 2 if re.search('planta alta|segundo', n) or re.search('magic zone|terraza express', d['secciones']) else 3 if 'tercer' in n else 1
        z = re.search(r'\b[A-Z] - (' + PASILLOS + ')', ' '.join(resto)); d['zone'] = z.group(1) if z else None
        d['food'] = next((f for f in ('Carrusel Food Court', 'Magic Zone Food & Music', 'Terraza Express Food') if llano(f) in d['secciones']), None); d['kiosk'] = bool(re.search('kiosko|pasillos', d['secciones']))
    else:
        d['level'] = -1 if 'sotano' in n else 1 if re.search('primer|baja', n) else 2 if 'segundo' in n else 3 if 'tercer' in n else None
        u = re.sub(r'(?i)(primer|segundo|tercer)\s*(nivel|piso):?|planta baja|s[oó]tano|locales|local|kiosc?k?o|no\.|frente \w+', ' ', loc); u = re.sub(r'[\s,:]+', ' ', u).strip(' -,').upper()
        if re.search(r'\d', u): d['unit'] = u
        if d['level'] is None: d['level'] = {'A': 1, 'B': 2, 'C': 3}.get(u[:1])
    return d

def categoria(d, conocidas):
    k = clave(d['name'])
    if k in conocidas: return conocidas[k]
    s = d['secciones']
    por_nombre = next((c for c, p in NOMBRES if re.search(p, llano(d['name']))), None)
    if d['comida'] or re.search('restaurante|food', s): return por_nombre if por_nombre in ('cafe', 'comida') else 'cafe' if re.search('cafe|helad', s) else 'comida'
    return next((c for c, p in SECCIONES if re.search(p, s)), None) or por_nombre or 'servicios'

def bonito(n):
    n = n.replace('´', "'").replace('’', "'").strip()
    return ' '.join(w.capitalize() if re.fullmatch(r"[^\W\d_]{2,}('?[^\W\d_]*)\.?", w) else w for w in n.split()) if n.isupper() and len(n) > 5 else n

def fundir(mall, viejos, nuevos, conocidas):
    """Une lo leído con lo que ya había. Devuelve (lista, altas, bajas, cambios)."""
    por_url = {ficha(v['url']): v for v in viejos if ficha(v['url']) not in ('tiendas', '')}; por_nombre = {}
    for v in viejos: por_nombre.setdefault(clave(v['name']), []).append(v)
    usados, sal, altas, cambios = set(), [], [], []
    for d in nuevos:
        v = por_url.get(ficha(d['url']))
        if v is None: v = next((c for c in por_nombre.get(clave(d['name']), []) if id(c) not in usados), None)
        if v is not None and id(v) in usados: continue
        if v is None:
            n = dict(name=bonito(d['name']), level=d.get('level') or 1, unit=d.get('unit', ''), cat=categoria(d, conocidas), url=d['url'])
            if mall == 'albrook': n.update(zone=d.get('zone'), food=d.get('food'), kiosk=d['kiosk'], sub=[], hours=d.get('hours'))
            if mall == 'altaplaza': n.update(phone=d.get('phone'), hours=d.get('hours'), kiosk=False); n.update({k: d[k] for k in ('junto',) if d.get(k)})
            altas.append(n['name']); sal.append((len(viejos) + len(altas), n)); continue
        usados.add(id(v)); n = dict(v)
        if ficha(v['url']) != ficha(d['url']): n['url'] = d['url']
        if mall == 'altaplaza':
            if v.get('unit') and not d['unit'] and d.get('level') not in (None, v['level']): n['unit'] = ''; cambios.append(f"{v['name']}: se mudó de {v['unit']}")
            n.pop('junto', None); n.update({k: d[k] for k in ('junto',) if d.get(k) and not n['unit']})
        for c in ('level', 'unit', 'zone', 'food', 'hours', 'phone'):
            if d.get(c) and c in v and d[c] != v[c]:
                n[c] = d[c]
                if c in ('level', 'unit', 'zone'): cambios.append(f"{v['name']}: {c} {v[c]} pasa a {d[c]}")
        sal.append((next(i for i, o in enumerate(viejos) if o is v), n))
    sal.sort(key=lambda x: x[0]); sal = [x for _, x in sal]      # mismo orden de siempre; lo nuevo, al final
    bajas = [v['name'] for v in viejos if id(v) not in usados and ficha(v['url']) not in ('tiendas', '')]
    sal += [v for v in viejos if id(v) not in usados and ficha(v['url']) in ('tiendas', '')]   # agregados a mano, sin ficha propia
    return sal, altas, bajas, cambios

def bajar(url):
    for i in range(3):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': AGENTE, 'Accept-Language': 'es'}), timeout=25) as r:
                b = r.read(); return (gzip.decompress(b) if b[:2] == b'\x1f\x8b' else b).decode('utf-8', 'replace')   # el espejo de Altaplaza siempre responde comprimido
        except Exception as e:
            error = e
            if getattr(e, 'code', 0) in (403, 404): break
            time.sleep(2 * (i + 1))
    raise error

def bajar_altaplaza():
    urls = sorted(set(re.findall(r'<loc>\s*(https://altaplazamall\.com/tiendas/[^<\s]+)', bajar(MAPA_ALTAPLAZA)))); paginas = []
    for u in urls:
        try: paginas.append(bajar(u))
        except Exception as e: print(f'  altaplaza: {u} no respondió ({e})', file=sys.stderr)
        time.sleep(.3)          # sin prisa: es el sitio de otra persona
    if len(paginas) < len(urls) * .95: raise RuntimeError(f'solo respondieron {len(paginas)} de {len(urls)} fichas')
    return paginas

def main():
    probar = '--probar' in sys.argv; desde = Path(sys.argv[sys.argv.index('--desde') + 1]) if '--desde' in sys.argv else None
    dirs = {p.stem.split('_', 1)[1]: json.loads(p.read_text()) for p in FUENTES.glob('directorio_*.json')}; conocidas = {}
    for l in dirs.values():
        for v in l: conocidas.setdefault(clave(v['name']), v['cat'])
    resumen, fallas = [], 0
    for mall, (_, grupos) in SITIOS.items():
        viejos = dirs[mall]
        try:
            if desde:
                paginas = [p.read_text(errors='replace') for p in sorted(desde.glob(mall + '*.html'))]
                if not paginas: continue
            elif mall == 'altaplaza': paginas = bajar_altaplaza()
            else:
                paginas = []
                for alternativas in grupos:
                    for i, u in enumerate(alternativas):
                        try: paginas.append(bajar(u)); break
                        except Exception:
                            if i == len(alternativas) - 1: raise
            nuevos = leer(mall, paginas)
        except Exception as e: fallas += 1; resumen.append(f'{mall}: no respondió ({e}); se conserva lo anterior'); continue
        if len(nuevos) < len(viejos) * MINIMO: fallas += 1; resumen.append(f'{mall}: la página trajo {len(nuevos)} de {len(viejos)} locales; se conserva lo anterior'); continue
        sal, altas, bajas, cambios = fundir(mall, viejos, nuevos, conocidas)
        if len(sal) < len(viejos) * MINIMO: fallas += 1; resumen.append(f'{mall}: demasiadas bajas ({len(bajas)}); se conserva lo anterior'); continue
        resumen.append(f'{mall}: {len(sal)} locales · {len(altas)} nuevos · {len(bajas)} cerrados · {len(cambios)} cambios' + ''.join(f'\n  + {a}' for a in altas) + ''.join(f'\n  - {b}' for b in bajas) + ''.join(f'\n  · {c}' for c in cambios))
        if not probar and (altas or bajas or sal != viejos): (FUENTES / f'directorio_{mall}.json').write_text(json.dumps(sal, ensure_ascii=False, indent=1))
    print('\n'.join(resumen))
    if fallas == len(SITIOS): sys.exit('Ninguna página respondió.')

if __name__ == '__main__': main()
