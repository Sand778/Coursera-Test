"""Geometría de cada mall: pasillos, conexiones verticales, servicios y calibración.

Unidades: metros, x = este, y = norte, relativas al centro de la huella del
edificio en OpenStreetMap (fuentes/osm.json). Los pasillos se trazaron a mano:

* Albrook    -> digitalizados del plano oficial del mall y ajustados a la huella GPS.
* Metromall  -> calibrados con ~130 locales que OpenStreetMap ya tiene con GPS.
* Multiplaza, Altaplaza y Soho -> huella GPS real + orden de los números de local;
  el trazado interior es una aproximación pendiente de verificar en sitio.
"""
import math
import numpy as np
from scipy.interpolate import RBFInterpolator

# ───────────────────────── ALBROOK ─────────────────────────
# Coordenadas en píxeles de tres recortes del plano oficial.
def _lc(p): return (1240 + p[0] / 2.8, 900 + p[1] / 2.8)          # planta baja, mitad izquierda
def _rc(p): return (1800 + p[0] / 2.6526, 900 + p[1] / 2.6526)    # planta baja, mitad derecha
def _uc(p): return (1360 + p[0] / 1.68 - 134.9, 710 + p[1] / 1.68 + 200.1)  # planta alta

# Puntos de control: plano -> metros reales (huella y locales de OpenStreetMap)
_CTRL = [
    (_lc((115, 195)), (148, 548)), (_lc((515, 55)), (212, 418)), (_lc((540, 250)), (152, 405)),
    (_lc((430, 170)), (150, 442)), (_lc((215, 250)), (92, 497)), (_lc((150, 330)), (60, 508)),
    (_lc((185, 490)), (-40, 440)), (_lc((550, 265)), (110, 396)), (_lc((585, 380)), (56, 362)),
    (_lc((210, 600)), (-44, 372)), (_lc((560, 650)), (-60, 296)), (_lc((820, 730)), (-90, 240)),
    (_lc((1000, 770)), (-112, 199)), (_lc((1175, 475)), (18, 148)), (_lc((1175, 395)), (38, 148)),
    (_lc((1170, 795)), (-118, 158)), (_lc((1325, 755)), (-104, 104)), (_lc((1430, 380)), (33, 70)),
    (_lc((1610, 705)), (-105, 22)), (_lc((1840, 700)), (-113, -52)), (_lc((1900, 355)), (24, -58)),
    (_lc((870, 380)), (45, 262)), (_rc((400, 690)), (-128, -118)), (_rc((665, 645)), (-110, -184)),
    (_rc((525, 280)), (32, -160)), (_rc((790, 270)), (32, -270)), (_rc((830, 545)), (-84, -240)),
    (_rc((1060, 400)), (-14, -336)), (_rc((1090, 650)), (-138, -336)), (_rc((1265, 465)), (-76, -392)),
    (_rc((1310, 490)), (-92, -418)), (_rc((1645, 580)), (-150, -505)), (_rc((1530, 645)), (-206, -500)),
    (_rc((1395, 640)), (-214, -440)), (_rc((1210, 625)), (-205, -376)),
]
_P = np.array([c[0] for c in _CTRL], float)
_TX = RBFInterpolator(_P, np.array([c[1] for c in _CTRL], float), kernel='thin_plate_spline', smoothing=400)

def _g(f, pts): return [tuple(float(v) for v in q) for q in _TX(np.array([f(p) for p in pts], float))]
def L(*p): return _g(_lc, p)
def D(*p): return _g(_rc, p)
def U(*p): return _g(_uc, p)

def C(id, pts, w=5.0, sides='LR', depth=16, zone=None, name=None, solo=False):
    """Pasillo: línea central, medio ancho, lados con locales, fondo de los locales."""
    return dict(id=id, pts=pts, w=w, sides=sides, depth=depth, zone=zone, name=name)

ALBROOK = dict(
    floors={1: 'Planta Baja', 2: 'Planta Alta', 3: 'Tercer Nivel'},
    corridors={
        1: [
            C('dino', L((292, 122), (322, 200), (350, 265), (384, 330)), zone='Dino', name='Pasillo Dino'),
            C('cebra', L((172, 428), (230, 408), (300, 385), (384, 345)), w=4.5, zone='Cebra', name='Pasillo Cebra'),
            C('leon', L((552, 272), (490, 300), (420, 325), (384, 335)), w=4, zone='León', name='Pasillo León'),
            C('junta', L((384, 330), (398, 395), (415, 450), (432, 505)), w=5.5, zone='León', name='Pasillo León'),
            C('plaza', L((432, 505), (380, 530), (300, 550)), w=7, zone='Hipopótamo', name='Plaza Hipopótamo'),
            C('hipoS', L((420, 530), (418, 590), (412, 652)), w=4, zone='Hipopótamo', name='Salida Hipopótamo'),
            C('rino', L((432, 505), (640, 510), (850, 512), (925, 543)), w=6, zone='Rinoceronte', name='Pasillo Rinoceronte'),
            C('rinoS', L((908, 520), (945, 455), (992, 385)), w=4, zone='Rinoceronte', name='Salida Rinoceronte'),
            C('carr', L((925, 543), (1040, 549), (1175, 550), (1240, 550)), w=6, zone='Elefante', name='Pasillo Elefante'),
            C('elef', L((1175, 550), (1175, 680), (1172, 792)), w=5, zone='Elefante', name='Salida Elefante'),
            C('food', L((1175, 550), (1175, 505)), w=9, sides='', name='Carrusel Food Court'),
            C('tigre', L((1240, 550), (1400, 549), (1542, 548)), w=6, zone='Tigre', name='Pasillo Tigre'),
            C('tigreN', L((1541, 372), (1541, 475), (1542, 548), (1544, 620)), w=4.5, zone='Tigre', name='Salida Tigre'),
            C('panda', L((1541, 475), (1655, 477), (1795, 479)), w=4.5, zone='Oso Panda', name='Pasillo Oso Panda'),
            C('pandaV', L((1655, 477), (1655, 620)), w=3.5, zone='Oso Panda', name='Pasillo Oso Panda'),
            C('cang', L((1544, 620), (1660, 620), (1815, 612)), w=4.5, zone='Canguro', name='Pasillo Canguro'),
            C('cangS', L((1662, 620), (1668, 712)), w=4, zone='Canguro', name='Salida Canguro'),
            C('pingV', L((1795, 479), (1808, 550), (1815, 612)), w=4.5, zone='Pingüino', name='Pasillo Pingüino'),
            C('pingN', L((1795, 479),) + D((300, 462), (425, 462)), w=4.5, zone='Pingüino', name='Pasillo Pingüino'),
            C('pingM', D((368, 462), (368, 572)), w=3.5, zone='Pingüino', name='Pasillo Pingüino'),
            C('pingB', L((1815, 612),) + D((385, 574), (500, 562)), w=4.5, zone='Pingüino', name='Pasillo Pingüino'),
            C('pingS', D((388, 574), (402, 688)), w=4, zone='Pingüino', name='Salida Pingüino'),
            C('delfW', D((425, 462), (480, 420), (488, 385), (560, 343), (622, 372), (688, 392)), w=4.5, zone='Delfín', name='Pasillo Delfín'),
            C('delfC', D((480, 420), (545, 470), (570, 525), (648, 562), (682, 606)), w=4.5, zone='Delfín', name='Pasillo Delfín'),
            C('delfE', D((570, 525), (640, 545), (705, 510), (708, 440), (688, 392)), w=4.5, zone='Delfín', name='Pasillo Delfín'),
            C('delfB', D((500, 562), (570, 525)), w=4.5, zone='Delfín', name='Pasillo Delfín'),
            C('koalaN', D((688, 392), (720, 356), (782, 325), (870, 340), (940, 385), (1030, 455), (1100, 512)), w=4.5, zone='Koala', name='Pasillo Koala'),
            C('koalaS', D((800, 332), (850, 400), (940, 470), (1035, 548), (1100, 512)), w=4.5, zone='Koala', name='Pasillo Koala'),
            C('koalaX', D((1035, 548), (1002, 588)), w=4, zone='Koala', name='Salida Koala'),
            C('orca', D((1100, 512), (1170, 540), (1270, 540), (1350, 575), (1400, 590), (1442, 628)), w=4.5, zone='Orca', name='Pasillo Orca'),
        ],
        2: [
            C('dino2', U((192, 80), (212, 150), (226, 215), (238, 290)), w=5, zone='Dino', name='Pasillo Dino'),
            C('rino2', U((238, 290), (400, 291), (560, 306)), w=5, zone='Rinoceronte', name='Pasillo Rinoceronte'),
            C('elef2', U((560, 306), (640, 316), (745, 316)), w=5, zone='Elefante', name='Pasillo Elefante'),
            C('tigre2', U((745, 316), (850, 314), (950, 312)), w=5, zone='Tigre', name='Pasillo Tigre'),
            C('carr2', U((745, 316), (735, 250), (732, 210)), w=6, zone='Tigre', name='Carrusel'),
            C('tigreV2', U((950, 266), (950, 312), (944, 362)), w=4.5, zone='Tigre', name='Pasillo Tigre'),
            C('panda2', U((950, 266), (1022, 266), (1122, 265)), w=4.5, zone='Oso Panda', name='Pasillo Oso Panda'),
            C('pandaV2', U((1022, 266), (1024, 361)), w=3.5, zone='Oso Panda', name='Pasillo Oso Panda'),
            C('cang2', U((944, 362), (1024, 361), (1125, 357)), w=4.5, zone='Canguro', name='Pasillo Canguro'),
            C('pingV2', U((1122, 265), (1125, 357)), w=4.5, zone='Pingüino', name='Pasillo Pingüino'),
            C('ping2', U((1122, 265), (1212, 278), (1252, 268)), w=4.5, zone='Pingüino', name='Pasillo Pingüino'),
            C('pingB2', U((1125, 357), (1212, 355), (1322, 338)), w=4.5, zone='Pingüino', name='Pasillo Pingüino'),
            C('magic', U((1252, 268), (1318, 218), (1400, 205)), w=7, zone='Delfín', name='Magic Zone'),
            C('delfB2', U((1322, 338), (1395, 285), (1418, 226)), w=4.5, zone='Delfín', name='Pasillo Delfín'),
            C('koala2', U((1400, 205), (1445, 196), (1500, 186), (1560, 216), (1660, 290), (1735, 332)), w=4.5, zone='Koala', name='Pasillo Koala'),
            C('koalaB2', U((1500, 186), (1548, 262), (1640, 325), (1735, 332)), w=4.5, zone='Koala', name='Pasillo Koala'),
            C('orca2', U((1735, 332), (1822, 365)), w=4.5, zone='Orca', name='Pasillo Orca'),
        ],
        3: [C('niv3', U((985, 268), (1090, 268)), w=5, zone='Canguro', name='Tercer Nivel')],
    },
    # Locales ancla que se leen en el plano oficial: nombre -> (piso, x/y, ancho, fondo)
    anchors={
        'Súper 99': (1, L((440, 175))[0], 62, 55), 'Farmacia Súper99': (1, L((345, 128))[0], 9, 14),
        'Dorians': (1, L((215, 250))[0], 60, 44), 'Oca Loca': (1, L((545, 425))[0], 48, 34),
        'Stevens': (1, L((800, 600))[0], 40, 52), 'Conway': (1, L((955, 620))[0], 58, 50),
        'El Costo': (1, L((1432, 440))[0], 46, 44), 'Titan': (1, L((1330, 625))[0], 52, 50),
        'Madison': (1, D((310, 390))[0], 56, 34), 'El Campeón': (1, D((560, 635))[0], 58, 34),
        'Arrocha': (1, D((800, 490))[0], 44, 36), 'Félix B. Maduro': (1, D((1100, 585))[0], 40, 40),
        'Hotel Marriott Panamá': (1, D((1140, 465))[0], 50, 26), 'Super Xtra': (1, D((1560, 590))[0], 62, 44),
        'Cinemark': (2, U((285, 90))[0], 60, 52), 'Do It Center': (2, U((180, 300))[0], 46, 50),
        "Poppy's": (2, U((250, 335))[0], 14, 30), 'Smart Fit': (2, U((1870, 340))[0], 40, 40),
        'Titan Toys': (2, U((885, 370))[0], 16, 40), 'Casino': (2, U((115, 140))[0], 60, 44),
        'Planet Air Sport': (2, U((150, 240))[0], 40, 40), 'Albrook Bowling': (3, U((1010, 225))[0], 38, 30),
        'Space Playworld': (3, U((1080, 225))[0], 34, 30), 'Panafoto': None,
    },
    foodcourts={
        'Carrusel Food Court': (1, L((1175, 468))[0], 26, 17),
        'Magic Zone Food & Music': (2, U((1335, 192))[0], 22, 14),
        'Terraza Express Food': (2, U((152, 105))[0], 16, 12),
    },
    vertical=[  # (tipo, piso a, punto, piso b, punto, confianza)
        ('escalator', 1, L((384, 335))[0], 2, U((230, 235))[0], 1), ('escalator', 1, L((640, 510))[0], 2, U((400, 291))[0], 1),
        ('escalator', 1, L((1175, 545))[0], 2, U((742, 300))[0], 2), ('escalator', 1, L((1655, 540))[0], 2, U((1023, 320))[0], 1),
        ('escalator', 1, D((570, 515))[0], 2, U((1395, 285))[0], 1), ('escalator', 1, D((870, 345))[0], 2, U((1548, 210))[0], 1),
        ('escalator', 1, D((1100, 515))[0], 2, U((1730, 330))[0], 1),
        ('elevator', 1, L((330, 222))[0], 2, U((205, 125))[0], 2), ('elevator', 1, L((752, 508))[0], 2, U((482, 292))[0], 2),
        ('elevator', 1, L((1812, 575))[0], 2, U((1120, 312))[0], 2), ('elevator', 1, D((612, 428))[0], 2, U((1402, 235))[0], 2),
        ('escalator', 2, U((1022, 266))[0], 3, U((1035, 268))[0], 1), ('elevator', 2, U((1110, 266))[0], 3, U((1080, 268))[0], 1),
    ],
    pois=[  # iconos del plano oficial
        ('exit', 1, 'Entrada Dino', L((290, 118))[0], 2), ('exit', 1, 'Entrada Cebra', L((165, 430))[0], 2),
        ('exit', 1, 'Entrada León', L((553, 270))[0], 2), ('exit', 1, 'Entrada Hipopótamo', L((412, 655))[0], 2),
        ('exit', 1, 'Entrada Rinoceronte', L((992, 382))[0], 2), ('exit', 1, 'Entrada Elefante', L((1172, 795))[0], 2),
        ('exit', 1, 'Entrada Tigre', L((1541, 368))[0], 2), ('exit', 1, 'Entrada Canguro', L((1668, 715))[0], 2),
        ('exit', 1, 'Entrada Pingüino', D((402, 690))[0], 2), ('exit', 1, 'Entrada Delfín', D((683, 608))[0], 2),
        ('exit', 1, 'Entrada Koala', D((1000, 590))[0], 2), ('exit', 1, 'Entrada Orca', D((1444, 630))[0], 2),
        ('exit', 2, 'Salida Carrusel (planta alta)', U((732, 205))[0], 2),
        ('wc', 1, 'Baños Cebra', L((320, 400))[0], 2), ('wc', 1, 'Baños Carrusel (norte)', L((1100, 520))[0], 2),
        ('wc', 1, 'Baños Carrusel (sur)', L((1262, 520))[0], 2), ('wc', 1, 'Baños Delfín', D((640, 372))[0], 2),
        ('wc', 1, 'Baños Pingüino', D((440, 520))[0], 2), ('wc', 1, 'Baños Koala', D((1130, 520))[0], 2),
        ('wc', 2, 'Baños Dino (planta alta)', U((195, 78))[0], 2), ('wc', 2, 'Baños Carrusel (planta alta)', U((700, 310))[0], 2),
        ('wc', 2, 'Baños Pingüino (planta alta)', U((1212, 310))[0], 2), ('wc', 2, 'Baños Delfín (planta alta)', U((1405, 205))[0], 2),
        ('wc', 2, 'Baños Koala (planta alta)', U((1595, 290))[0], 2),
        ('info', 1, 'Información Hipopótamo', L((405, 515))[0], 2), ('info', 1, 'Información Delfín', D((570, 523))[0], 2),
        ('atm', 1, 'Cajero automático Hipopótamo', L((380, 535))[0], 2), ('atm', 1, 'Cajero automático Rinoceronte', L((540, 508))[0], 2),
        ('atm', 1, 'Cajero automático Tigre', L((1438, 548))[0], 2), ('atm', 1, 'Cajero automático Koala', D((935, 382))[0], 2),
        ('chapel', 1, 'Capilla San Juan Pablo II', (-168, -136), 3),
    ],
    zones={'Dino': '#2E9E5B', 'Cebra': '#E5484D', 'León': '#C9973B', 'Hipopótamo': '#E85C9A', 'Rinoceronte': '#8E4EC6',
           'Elefante': '#2F6FDE', 'Tigre': '#F07F1D', 'Oso Panda': '#5DB535', 'Canguro': '#4B3FA7', 'Pingüino': '#E8B500',
           'Delfín': '#1E88A8', 'Koala': '#C62A3B', 'Orca': '#12A594'},
)

# ───────────────────────── METROMALL ─────────────────────────
_MW = [(-76, -66), (-79, -20), (-84, 20), (-89, 55), (-80, 78)]
_MN = [(-80, 78), (-40, 83), (0, 90), (56, 89)]
_ME = [(56, 89), (62, 50), (64, 10), (67, -20), (68, -50)]
_MS = [(-76, -66), (-36, -63), (0, -60), (36, -57), (68, -50)]
_MX = [(68, -50), (84, -45), (106, -43)]
METROMALL = dict(
    floors={1: 'Primer Nivel', 2: 'Segundo Nivel', 3: 'Tercer Nivel'},
    corridors={
        1: [C('w', _MW, depth=14, name='Ala oeste'), C('n', _MN, depth=16, name='Ala norte'), C('e', _ME, depth=14, name='Ala este'),
            C('s', _MS, depth=14, name='Ala sur'), C('x', _MX, name='Entrada Machetazo'),
            C('cw', [(-42, -62), (-40, -38), (-40, 0), (-42, 55), (-46, 82)], depth=12, name='Pasillo central'),
            C('cx', [(-40, -38), (0, -36), (36, -30), (48, -10), (63, 2)], depth=11, name='Plaza central'),
            C('oe', [(-76, -66), (-92, -68)], w=4, name='Entrada oeste'), C('oN', [(0, 90), (2, 112)], w=4, name='Entrada norte'),
            C('oS', [(14, -59), (16, -92)], w=4, name='Entrada sur')],
        2: [C('w', _MW, depth=14, name='Ala oeste'), C('n', _MN, depth=16, name='Ala norte'), C('e', [(56, 89), (66, 50), (69, 10), (71, -20), (70, -50)], depth=13, name='Ala este'),
            C('s', _MS[:-1] + [(70, -50)], depth=14, name='Ala sur'), C('x', [(70, -50), (84, -45), (106, -43)], name='Ala Machetazo'),
            C('cw', [(-56, -65), (-56, 0), (-60, 40), (-62, 80)], depth=9, name='Pasillo central')],
        3: [C('w', _MW, depth=14, name='Ala oeste'), C('n', _MN, w=8, depth=14, name='Food court'), C('e', _ME, depth=14, name='Ala este'),
            C('s', _MS, depth=14, name='Ala sur'), C('x', _MX, name='Ala Machetazo')],
    },
    anchors={'El Machetazo': (1, (92, -92), 42, 48), 'Titan': (1, (-60, -110), 44, 46), 'El Costo': (1, (-86, 104), 36, 30),
             "Steven's": (1, (74, 112), 36, 34), 'Stevens': (1, (74, 112), 36, 34), 'Panafoto': (1, (20, 104), 26, 22),
             'Cinépolis': (3, (-20, 112), 50, 32), 'Decathlon': (1, (-34, 102), 28, 26), 'Olive Garden': (1, (-20, -86), 22, 20)},
    # Calibración: número de local -> metros. Tomada de locales con GPS en OpenStreetMap.
    calib={'A': [(100, 108, -56), (101, 92, -92), (103, 27, -69), (108, 0, -74), (111, -32, -76), (114, -57, -78), (118, -88, -74), (122, -92, -44), (126, -90, -20), (129, -93, 2), (131, -96, 12), (134, -98, 32), (140, -103, 56), (144, -86, 100), (147, -52, 97), (150, -30, 100), (154, 2, 103), (156, 50, 103), (157, 70, 100), (159, 76, 60), (162, 78, 22), (165, 78, -2), (166, 52, -18), (168, 40, -20), (172, 24, -26), (175, 6, -46), (180, -18, -48), (183, -27, -9), (185, -29, 9), (188, -30, 26), (190, -31, 56), (194, -32, 74), (197, -54, 62), (198, -72, 36), (202, -71, 20), (206, -66, -20), (209, -66, -40), (215, -50, -52)],
           'B': [(103, 92, -80), (104, 82, -19), (108, 84, 12), (112, 82, 40), (116, 72, 100), (119, -60, -100), (122, -92, -50), (126, -92, -20), (129, -67, 1), (134, -69, 23), (140, -72, 45), (145, -72, 29), (146, -86, 100), (149, -70, 94), (153, -20, 100), (158, 42, 103), (161, 70, 100), (166, 82, 60), (172, 84, 20), (177, 84, -10), (182, 93, -34), (185, 80, -60), (189, -46, 16), (193, -46, -20), (197, -92, -30), (199, 46, 76), (206, 52, 30), (214, 56, -40), (219, -48, 54), (222, -46, 30), (224, 58, -5), (231, 40, -44), (236, -46, 37), (239, -92, -53), (247, -46, -8), (249, -20, -48), (255, 20, -46)],
           'C': [(103, 90, -80), (114, -60, -100), (117, -86, 100), (118, 78, -62), (126, 80, -10), (130, 72, 102), (138, 38, 106), (139, 22, 104), (143, -4, 104), (150, -40, 98), (156, -70, 94), (160, -96, 60), (165, -98, 30), (167, -96, 16), (172, 46, 76), (177, 50, 40), (180, 82, -30), (187, -68, 0), (190, -66, -30)],
           'K0': [(1, -78, -40), (10, -84, 30), (17, -20, 86), (25, 78, -46), (30, 20, -58)],
           'K1': [(1, 76, -46), (11, 66, 40), (19, -58, 50), (29, -57, -20)],
           'K2': [(5, 62, 30), (17, 10, 90)], 'K7': [(30, -56, -40)], 'KA': [(26, 40, -32)], 'KC': [(5, 45, 90), (12, -30, 85)], 'AE': [(2, 100, -44)]},
    vertical=[('escalator', 1, (-56, -65), 2, (-56, -58), 1), ('escalator', 2, (-56, -40), 3, (-77, -40), 1), ('escalator', 1, (-20, 86), 2, (-20, 86), 1), ('escalator', 2, (-10, 88), 3, (-10, 88), 1),
              ('escalator', 1, (67, -30), 2, (71, -28), 1), ('escalator', 2, (71, -38), 3, (68, -38), 1),
              ('elevator', 1, (0, -60), 2, (0, -60), 1), ('elevator', 2, (0, -60), 3, (0, -60), 1), ('elevator', 1, (30, 90), 2, (30, 90), 1), ('elevator', 2, (30, 90), 3, (30, 90), 1)],
    pois=[('exit', 1, 'Entrada sur (Av. Domingo Díaz)', (16, -94), 1), ('exit', 1, 'Entrada norte', (2, 114), 1), ('exit', 1, 'Entrada Machetazo', (107, -43), 1), ('exit', 1, 'Entrada oeste', (-93, -68), 1),
          ('wc', 1, 'Baños ala sur', (-10, -61), 1), ('wc', 2, 'Baños ala norte', (24, 90), 1), ('wc', 3, 'Baños food court', (40, 89), 1), ('info', 1, 'Información', (48, -10), 1), ('atm', 1, 'Cajeros automáticos', (75, -48), 1)],
    zones={},
)

# ───────────────────────── MULTIPLAZA ─────────────────────────
def M(*ab): return [(0.35 * a + 0.937 * b, -0.937 * a + 0.35 * b) for a, b in ab]   # a: norte->sur, b: oeste->este
def _mc(unit, a, b): x, y = M((a, b))[0]; return (unit, x, y)
_mE = M((-186, 42), (-100, 42), (0, 42), (100, 42), (188, 42)); _mW = M((-186, -30), (-100, -30), (0, -30), (100, -36), (188, -40))
def _mx(id, a, b0=-30, b1=42, **k): return C(id, M((a, b0), (a, b1)), depth=14, **k)
MULTIPLAZA = dict(
    floors={1: 'Primer Nivel', 2: 'Segundo Nivel', 3: 'Tercer Nivel'},
    corridors={
        1: [C('e', _mE, w=5.5, depth=20, name='Pasillo este'), C('w', _mW, w=5.5, depth=20, name='Pasillo oeste'),
            _mx('c1', -186, name='Ala norte'), _mx('c2', -100, name='Plaza norte'), _mx('c3', 0, name='Plaza central'), _mx('c4', 100, b0=-36, name='Plaza de la Luna'), _mx('c5', 188, b0=-40, name='Ala sur'),
            C('ex', M((0, 42), (8, 84)), w=4.5, name='Pasillo Do It Center'), C('ho', M((78, -34), (80, -88)), w=4, name='Pasillo Courtyard')],
        2: [C('e', _mE, w=5.5, depth=20, name='Pasillo este'), C('w', _mW, w=5.5, depth=20, name='Pasillo oeste'),
            _mx('c1', -186, name='Ala norte'), _mx('c2', -100, name='Plaza norte'), _mx('c3', 0, name='Plaza central'), _mx('c4', 100, b0=-36, name='Plaza de la Luna'), _mx('c5', 188, b0=-40, name='Ala sur'),
            C('ex', M((0, 42), (8, 84)), w=4.5, name='Pasillo Riba Smith')],
        3: [C('fc', M((-30, 12), (30, 12), (95, 12)), w=9, depth=16, name='Food court'), C('te', M((95, 12), (150, 6), (195, 0)), w=5.5, depth=20, name='Terrazas'), C('bk', M((-30, 12), (-90, 12)), w=5, depth=14, name='Centro bancario')],
    },
    anchors={'Do It Center': (1, M((26, 105))[0], 40, 36), 'Riba Smith': (2, M((8, 106))[0], 44, 44), 'Félix B. Maduro': (1, M((131, 64))[0], 46, 26), 'Felix B. Maduro': (1, M((131, 64))[0], 46, 26),
             "Steven's": (1, M((-200, -10))[0], 40, 24), 'Panafoto': (1, M((-55, 66))[0], 26, 24), 'Zara': (1, M((40, -52))[0], 34, 24), 'H&M': (1, M((-146, 12))[0], 30, 26),
             'Cinépolis': (3, M((61, -30))[0], 56, 40), 'Decathlon': (2, M((157, -62))[0], 40, 26)},
    calib={'A': [_mc(82, -198, 20), _mc(101, -170, 64), _mc(108, -125, 64), _mc(115, -55, 64), _mc(116, 26, 100), _mc(117, 34, 64), _mc(122, 75, 64), _mc(127, 108, 64), _mc(129, 131, 64), _mc(132, 170, 64), _mc(137, 202, 30), _mc(143, 202, -20), _mc(148, 178, -64), _mc(156, 135, -62), _mc(162, 92, -58), _mc(171, 60, -56), _mc(181, 18, -54), _mc(189, -8, -52), _mc(204, -40, -52), _mc(211, -80, -52), _mc(230, -118, -52), _mc(242, -160, -52), _mc(248, -202, -22), _mc(258, -204, 20), _mc(262, -172, 20), _mc(268, -140, 20), _mc(274, -114, 16), _mc(280, -116, -8), _mc(285, -200, -10), _mc(288, -150, -8), _mc(298, -86, -8), _mc(306, -50, -8), _mc(314, -14, -6), _mc(320, -14, 20), _mc(325, -60, 20), _mc(332, 16, 20), _mc(340, 60, 20), _mc(348, 86, 12), _mc(354, 116, 12), _mc(360, 150, 20)],
           'E': [_mc(348, 150, -12), _mc(357, 172, 6)],
           'B': [_mc(53, -60, 20), _mc(102, -165, 64), _mc(107, -95, 64), _mc(112, -38, 64), _mc(114, 8, 104), _mc(115, 34, 64), _mc(126, 85, 64), _mc(135, 140, 64), _mc(142, 180, 64), _mc(150, 202, 0), _mc(154, 178, -64), _mc(162, 120, -60), _mc(169, 60, -54), _mc(181, 15, -52), _mc(195, -40, -52), _mc(227, -80, -52), _mc(237, -130, -52), _mc(250, -175, -52), _mc(262, -202, 5), _mc(270, -170, 20), _mc(280, -120, 20), _mc(291, -60, 20), _mc(300, -14, 20), _mc(309, 40, 20), _mc(318, 86, 20), _mc(324, 116, 20), _mc(332, 160, 20), _mc(341, 160, -14)],
           'C': [_mc(1, -62, 28), _mc(3, -74, 28), _mc(5, -85, 28), _mc(331, 190, 24), _mc(338, 165, 28), _mc(356, 140, 30), _mc(362, 120, 30), _mc(367, 140, -16)],
           'CFC': [_mc(1, -22, 28), _mc(5, 6, 30), _mc(8, 40, 30), _mc(9, 60, 30), _mc(10, 3, -6), _mc(13, 84, 30), _mc(17, -20, -6), _mc(22, 86, -6), _mc(24, 95, -6)],
           'K': [_mc(4, -150, 42), _mc(14, 60, 42), _mc(39, 50, -33), _mc(52, 30, 42), _mc(63, 20, 12)],
           'KA': [_mc(2, -120, 42), _mc(8, 0, 10), _mc(18, 100, 0), _mc(27, 188, 38), _mc(42, 30, -31)], 'KB': [_mc(50, -20, 42), _mc(55, -60, -30)], 'KC': [_mc(64, 60, 12), _mc(83, -60, 12)],
           'KD': [_mc(2, -80, 42), _mc(14, -40, -30), _mc(18, 100, 20), _mc(29, -80, 12)], 'CBC': [_mc(1, -40, 28), _mc(5, -88, 28)], 'CSC': [_mc(1, -45, -6), _mc(6, -84, -6)], 'AE': [_mc(4, 80, -80)]},
    vertical=[('escalator', 1, M((-100, 6))[0], 2, M((-100, 6))[0], 1), ('escalator', 1, M((0, 6))[0], 2, M((0, 6))[0], 1), ('escalator', 1, M((100, 6))[0], 2, M((100, 6))[0], 1), ('escalator', 2, M((0, 16))[0], 3, M((2, 12))[0], 1), ('escalator', 2, M((100, 16))[0], 3, M((93, 12))[0], 1),
              ('elevator', 1, M((0, -14))[0], 2, M((0, -14))[0], 1), ('elevator', 2, M((0, -4))[0], 3, M((20, 12))[0], 1), ('elevator', 1, M((100, -20))[0], 2, M((100, -20))[0], 1), ('elevator', 1, M((-100, -20))[0], 2, M((-100, -20))[0], 1)],
    pois=[('exit', 1, 'Entrada norte', M((-186, 5))[0], 1), ('exit', 1, 'Entrada Do It Center', M((8, 85))[0], 1), ('exit', 1, 'Entrada Courtyard', M((80, -89))[0], 1), ('exit', 1, 'Entrada sur', M((188, 0))[0], 1),
          ('wc', 1, 'Baños plaza central', M((0, 28))[0], 1), ('wc', 2, 'Baños plaza central (nivel 2)', M((0, 28))[0], 1), ('wc', 3, 'Baños food court', M((50, 12))[0], 1), ('info', 1, 'Información', M((0, 0))[0], 1), ('atm', 3, 'Centro bancario', M((-62, 12))[0], 2)],
    zones={},
)

# ───────────────────────── ALTAPLAZA ─────────────────────────
_AR = [(-52, 34), (-20, 52), (22, 40), (46, 8), (36, -34), (4, -52), (-34, -26), (-56, 2), (-52, 34)]
_aw = [C('nw', [(-52, 34), (-74, 56), (-86, 66)], name='Ala noroeste'), C('ne', [(46, 8), (72, 18), (96, 26)], name='Ala este'),
       C('se', [(36, -34), (46, -62), (40, -92)], name='Ala sur')]
ALTAPLAZA = dict(
    floors={0: 'Sótano', 1: 'Planta Baja', 2: 'Nivel 1', 3: 'Nivel 2'},
    corridors={0: [C('s', [(-50, 10), (-10, 10), (40, 8)], w=6, name='Sótano')],
               1: [C('r', _AR, w=5.5, depth=18, name='Anillo central')] + _aw, 2: [C('r', _AR, w=5.5, depth=18, name='Anillo central')] + _aw, 3: [C('r', _AR, w=5.5, depth=18, name='Anillo central')] + _aw},
    anchors={'Riba Smith': (0, (0, -20), 70, 50), 'Cinépolis': (3, (-66, 84), 52, 40), 'Crazy Park': (3, (80, -14), 40, 40), 'Ashley Furniture Homestore': (3, (72, -36), 30, 26), 'Stevens': (1, (82, -20), 36, 30), 'Forever 21': (1, (30, -96), 34, 26), 'Super Karts': (1, (64, -72), 36, 26), 'Felix': (1, (-6, 78), 34, 24)},
    calib={'1': [(101, -92, 44), (104, -76, 26), (108, -62, -30), (201, -84, 78), (205, -46, 66), (212, -20, 74), (220, 24, 64), (301, 58, 36), (304, 84, 38), (309, 84, 4), (401, 28, -88), (402, 52, -86), (404, 62, -60)],
           '2': [(104, -76, 26), (107, -80, 6), (111, -62, -30), (202, -84, 78), (205, -46, 66), (214, -10, 74), (221, 30, 62), (301, 58, 36), (305, 90, 36), (309, 84, 4), (402, 58, -56), (405, 56, -86), (408, 26, -88)],
           '3': [(104, -76, 26), (107, -76, 2), (113, -44, -44), (204, -70, 86), (207, -40, 68), (212, -10, 74), (301, 40, 58), (306, 66, 38), (309, 84, 4), (311, 72, -30), (401, 58, -50), (404, 56, -78), (408, 28, -90), (412, 14, -68), (417, -14, -58)],
           'K1': [(1, -54, 20), (12, -30, 47), (25, 44, 12), (30, 38, -28)], 'K2': [(12, -34, 45), (22, 40, -18)], 'K3': [(1, -54, 18), (9, -20, 52), (19, 34, 24), (25, 20, -44)]},
    vertical=[('escalator', 1, (-20, 52), 2, (-22, 51), 1), ('escalator', 2, (-10, 49), 3, (-12, 50), 1), ('escalator', 1, (4, -52), 2, (2, -51), 1), ('escalator', 2, (12, -48), 3, (12, -48), 1), ('escalator', 0, (-10, 10), 1, (-55, 10), 1),
              ('elevator', 1, (46, 8), 2, (46, 8), 1), ('elevator', 2, (46, 8), 3, (46, 8), 1), ('elevator', 0, (40, 8), 1, (45, 4), 1)],
    pois=[('exit', 1, 'Entrada principal (Vía Centenario)', (97, 26), 1), ('exit', 1, 'Entrada noroeste', (-87, 67), 1), ('exit', 1, 'Entrada sur', (40, -93), 1), ('exit', 0, 'Estacionamiento sótano', (-51, 10), 1),
          ('wc', 1, 'Baños planta baja', (22, 40), 1), ('wc', 2, 'Baños nivel 1', (22, 40), 1), ('wc', 3, 'Baños food court', (-46, -14), 1), ('info', 1, 'Información', (34, 24), 1)],
    zones={},
)

# ───────────────────────── SOHO ─────────────────────────
def S(*ab): return [(0.852 * a + 0.525 * b, 0.525 * a - 0.852 * b) for a, b in ab]
_SR = S((-34, -22), (14, -22), (40, -22), (46, 24), (20, 52), (-20, 48), (-34, 10), (-34, -22))
_sf = [C('r', _SR, w=5, depth=16, name='Anillo central')]
SOHO = dict(
    floors={1: 'Nivel 1', 2: 'Nivel 2', 3: 'Nivel 3'},
    corridors={1: _sf + [C('f', S((0, 50), (-6, 84)), w=4.5, name='Entrada Calle 50')], 2: _sf, 3: _sf},
    anchors={'Louis Vuitton': (1, S((34, 74))[0], 24, 18), 'Chanel': (1, S((14, 82))[0], 18, 16), 'Cinépolis VIP': (3, S((66, 0))[0], 40, 26), 'Playtown': (3, S((-54, -10))[0], 26, 20), 'Artemisa Teatro': (3, S((10, -46))[0], 34, 24),
             "Foster's": (2, S((52, 46))[0], 20, 16), 'Nación Sushi': (2, S((38, 62))[0], 18, 16), 'Leños & Carbón': (2, S((18, 26))[0], 16, 14), 'Banistmo': (1, S((-34, 62))[0], 16, 16)},
    calib={},
    vertical=[('escalator', 1, S((6, -22))[0], 2, S((4, -22))[0], 1), ('escalator', 2, S((14, -22))[0], 3, S((14, -22))[0], 1), ('elevator', 1, S((43, 0))[0], 2, S((43, 0))[0], 1), ('elevator', 2, S((43, 0))[0], 3, S((43, 0))[0], 1)],
    pois=[('exit', 1, 'Entrada principal (Calle 50)', S((-6, 85))[0], 1), ('wc', 2, 'Baños nivel 2', S((-34, -6))[0], 1), ('wc', 3, 'Baños nivel 3', S((-34, -6))[0], 1), ('info', 1, 'Información', S((0, 50))[0], 1)],
    zones={},
)
MALLS = dict(albrook=ALBROOK, metromall=METROMALL, multiplaza=MULTIPLAZA, altaplaza=ALTAPLAZA, soho=SOHO)
