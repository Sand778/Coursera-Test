// Planta de demostración: beneficio, trilla y empaque de café con una distribución
// desordenada (tal como suele encontrarse), para mostrar las mejoras de cada belt.

import { makeObject } from './catalog.js';

export function demoSite() {
  return { width: 42, depth: 24, height: 7, dockIn: { x: 0, z: 12 }, dockOut: { x: 42, z: 12 } };
}

export function demoObjects() {
  const o = (type, x, z, rotY = 0, extra = {}) => makeObject(type, { x, z, rotY, source: 'demo', ...extra });
  return [
    o('oficina', 2.5, 2),
    o('bano', 40.5, 1.5),
    o('laboratorio', 33, 21.75),
    o('cuarto_frio', 39.5, 21.5),
    o('almacen_mp', 19, 21.5),
    o('tolva', 6, 12),
    o('bascula', 30, 6),
    o('despulpadora', 24, 3, 0, { name: 'Despulpadora 1' }),
    o('despulpadora', 11, 18, 90, { name: 'Despulpadora 2' }),
    o('tanque', 14, 7, 0, { name: 'Tanque de fermentación 1' }),
    o('tanque', 17, 7.5, 25, { name: 'Tanque de fermentación 2' }),
    o('tanque', 8, 20.5, 0, { name: 'Tanque de fermentación 3' }),
    o('lavadora', 27, 15, 90),
    o('secadora', 36, 11, 0, { name: 'Secadora 1' }),
    o('secadora', 12, 12.5, 0, { name: 'Secadora 2' }),
    o('marquesina', 22, 10),
    o('hornilla', 38.5, 14),
    o('trilladora', 6.5, 6),
    o('zaranda', 33, 3),
    o('densimetrica', 28, 20.5, 15),
    o('seleccion', 31, 13),
    o('empacadora', 15, 15),
    o('mesa', 36, 6.5),
    o('estanteria', 40.5, 8, 90, { name: 'Estantería 1' }),
    o('estanteria', 2, 17, 90, { name: 'Estantería 2' }),
    o('pallet_sacos', 17, 3, 0, { name: 'Estiba con sacos 1' }),
    o('pallet_sacos', 23.5, 13.5, 0, { name: 'Estiba con sacos 2' }),
    o('pallet_sacos', 9.5, 9, 0, { name: 'Estiba con sacos 3' }),
    o('pallet_cajas', 29.5, 10, 0, { name: 'Estiba con cajas 1' }),
    o('pallet_cajas', 25, 21.5, 0, { name: 'Estiba con cajas 2' }),
    o('pallet_vacio', 20, 15.5, 10, { name: 'Estiba vacía 1' }),
    o('pallet_vacio', 34, 17, 0, { name: 'Estiba vacía 2' }),
    o('desuso', 4, 22.5),
    o('banda', 13, 22.5),
    o('almacen_epp', 11, 0.9),
    o('almacen_herramientas', 37, 0.9),
    o('almacen_reactivos', 24, 23.3),
    o('extintor', 20, 12.6, 0, { name: 'Extintor 1' }),
    o('extintor', 41.5, 12, 0, { name: 'Extintor 2' }),
    o('compresor', 38.5, 17),
    o('estibador', 14, 10.5)
  ];
}
