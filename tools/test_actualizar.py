#!/usr/bin/env python3
"""Prueba el actualizador con páginas de mentira: altas, cierres, mudanzas, días cerrados e identificadores fijos."""
import actualizar as A

def pagina(n, filas): return '<html><body>' + ''.join(f'<li class="x"><a href="/locales/{u}.html"><h3>{nom}</h3></a>' + ''.join(f'<p>{t}</p>' for t in ts) + '</li>' for u, nom, ts in filas) + '</body></html>'
def alta(u, nom, donde, nivel, extra=''): return f'<html><head><title>{nom} - Altaplaza</title><link rel="canonical" href="https://altaplazamall.com/tiendas/{u}/"></head><body class="categoria_tienda-calzado">{extra}<p>Ubicación en el mall</p><p>{donde}</p><p>{nivel}</p><p>Contácto</p><p>T: 200-2451</p></body></html>'
fallos = []
def ok(c, m): fallos.append(m) if not c else None

viejos = [dict(id='albrook-zeta', name='Zeta', level=1, unit='', cat='moda', url='https://www.albrookmall.com/locales/zeta.html', zone='Tigre', food=None, kiosk=False, sub=[], hours=['Domingos: Cerrado']),
          dict(id='albrook-nandu', name='Ñandú', level=1, unit='', cat='hogar', url='https://www.albrookmall.com/locales/%C3%B1and%C3%BA.html', zone='León', food=None, kiosk=False, sub=[], hours=None),
          dict(id='albrook-vieja', name='Vieja', level=1, unit='', cat='moda', url='https://www.albrookmall.com/locales/vieja.html', zone='León', food=None, kiosk=False, sub=[], hours=None)]
pag = pagina(1, [('alfa', 'Alfa', ['Calzados, T - Tigre, Planta Baja']), ('ñandú', 'Ñandú', ['Hogar, L - León, Planta Alta']), ('zeta', 'Zeta', ['Moda, T - Tigre, Planta Baja', 'Lunes a sábados: 10:00am a 8:00pm', 'Domingos: Cerrado'])])
sal, altas, bajas, cambios = A.fundir('albrook', viejos, A.leer('albrook', [pag]), {})
ok([x['name'] for x in sal] == ['Zeta', 'Ñandú', 'Alfa'], f"el orden debe conservarse y lo nuevo ir al final: {[x['name'] for x in sal]}")
ok(altas == ['Alfa'] and bajas == ['Vieja'], f'altas {altas} bajas {bajas}'); ok(sal[2]['cat'] == 'calzado', 'categoría del nuevo')
ok([x.get('id') for x in sal] == ['albrook-zeta', 'albrook-nandu', None], 'el identificador no puede cambiar')
ok(sal[1]['level'] == 2 and len(cambios) == 1, f'mudanza de piso: {cambios}'); ok(sal[1]['url'] == viejos[1]['url'], f"dirección con tilde: {sal[1]['url']}"); ok('Domingos: Cerrado' in sal[0]['hours'], 'se perdió el día cerrado')
for u, nivel, sale in (('LOCALES 0-217F', 1, '0-217F'), ('K 0--21', 1, 'K0-21'), ('K1 1-15', 2, 'K1-15'), ('206F', 1, '0-206F'), ('1407', 2, '1-407'), ('0-04', 1, '0-104'), ('Nivel 2', 3, ''), ('k-2-16', 3, 'K2-16'), ('2-311b', 3, '2-311B'), ('S-1', 1, 'S-1')):
    ok(A.unidad_altaplaza(u, nivel) == sale, f'{u} -> {A.unidad_altaplaza(u, nivel)}, se esperaba {sale}')
d = A.leer('altaplaza', [alta('crocs', 'CROCS', '0-04', 'PLANTA BAJA'), alta('dream', 'DREAM CITY', 'Nivel: 2', 'Nivel: 2', '<p>Ubicación: Al lado de Ashley Furniture, AltaPlaza Mall.</p>'), '<html><body>404</body></html>'])
ok(len(d) == 2 and d[0]['unit'] == '0-104' and d[0]['level'] == 1 and d[0]['phone'] == '200-2451', str(d[:1])); ok(d[1]['unit'] == '' and d[1]['level'] == 3 and d[1]['junto'] == 'Ashley Furniture', str(d[1:]))
ok(A.bonito("VICTORIA'S SECRET") == "Victoria's Secret" and A.bonito('LYNK & CO.') == 'Lynk & Co.' and A.bonito('BYD') == 'BYD', 'nombres en mayúsculas')
if fallos: raise SystemExit('FALLOS:\n - ' + '\n - '.join(fallos))
print('Actualizador correcto.')
