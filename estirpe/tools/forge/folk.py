"""Habitantes, soldados, sombreros y monturas articulados. UV2.y = hueso + 16*tinte + mezcla con el hueso padre.
Tintes: 0 fijo, 1 ropa principal, 2 ropa secundaria, 3 piel, 4 pelo."""
from parts import *
cos, sin = math.cos, math.sin; W_ = 'ffffff'; KH = .30 / 1.72
def LF(k, secs, mat, col=None, two=False): return k.loft(secs, mat, col, flip='auto', two=two)
class H:
    def __init__(s, k): s.k = k
    def sk(s, bone, slot=0, joint=None):
        """asigna hueso y tinte a las piezas nuevas; joint=(y0,y1): mezcla 1 en y0 -> 0 en y1 con el padre"""
        ps = s.k.parts[s.n:]
        for p in ps:
            y = p['P'][:, 1] / KH; w = np.zeros(len(y)) if joint is None else np.clip((y - joint[1]) / (joint[0] - joint[1]), 0, 1) * joint[2] if len(joint or ()) > 2 else np.clip((y - joint[1]) / (joint[0] - joint[1]), 0, 1); p['G'] = bone + 16. * slot + w * .96
        s.n = len(s.k.parts)
    def go(s): s.n = len(s.k.parts)
def limb(h, pts, mat, col, bone, slot, j, n=8, cap=False):
    """miembro vertical: pts [(y, x, z, r, rz)] de arriba abajo; j = zona de mezcla con el padre"""
    k = h.k; h.go(); n = (n, 6, 4)[k.q]; S = [[(x + r * cos(a), y, z + rz * sin(a)) for a in np.linspace(0, -TAU, n + 1)] for y, x, z, r, rz in (pts if k.q < 2 else pts[::max(1, len(pts) - 1)])]; LF(k, S, mat, col); h.sk(bone, slot, j)
def body(h, sex, kid=False):
    """cabeza, cuello y manos"""
    k = h.k; h.go(); k.lathe(0, 1.44, -.005, [(.05, 0), (.046, .09)], 'plain', W_, 8, cap=False); h.sk(2, 3, (1.44, 1.5))
    f = 0 if sex == 'm' else 1; k.lathe(0, 1.485, .012, [(.002, 0), (.036 - .006 * f, .004), (.056 - .006 * f, .03), (.068 - .003 * f, .07), (.074, .12), (.074, .16), (.062, .205), (.034, .235), (0, .245)], 'plain', W_, 12, ell=1.2, cap=False); 
    if k.q < 2: k.prism([(-.008, 0), (.008, 0), (0, .045)], .085, .116, 'plain', W_, y=1.565); [k.ball(q * .076, 1.60, 0, .017, 'plain', W_, 5) for q in (-1, 1)]
    h.sk(2, 3)
    if k.q == 0:
        for q in (-1, 1): k.box(q * .028, 1.612, .092, .02, .009, .008, 'plain', 'f4f0e8', bev=0); k.box(q * .028, 1.612, .0945, .009, .009, .008, 'plain', '2a1c14', bev=0)
        k.box(0, 1.542, .089, .034, .008, .01, 'plain', 'a05a4c', bev=0); h.sk(2, 0); [k.box(q * .028, 1.632, .094, .028, .007, .009, 'plain', W_, bev=0) for q in (-1, 1)]; h.sk(2, 4)
def arms(h, sleeve, mat, slot, col=W_, w=.0, bare='plain', hands=True, cuff=None):
    """sleeve 0 sin mangas .5 corta 1 larga"""
    k = h.k
    for q, u, f in ((1, 3, 4), (-1, 5, 6)):
        X = lambda y: q * (.185 + (1.42 - y) * .155); cu = lambda y: (y, X(y), 0)
        up = [(1.455, X(1.46) - q * .035, 0, .03, .035), (1.44, X(1.44), 0, .052, .054), (1.36, X(1.36), 0, .050, .052), (1.25, X(1.25), 0, .043, .044), (1.14, X(1.14), 0, .038, .039)]; lo = [(1.16, X(1.16), 0, .038, .039), (1.06, X(1.06), .004, .038, .037), (.98, X(.98), .008, .031, .029), (.90, X(.9), .012, .024, .021)]
        g = lambda L, d: [(y, x, z, r + d, rz + d) for y, x, z, r, rz in L]
        if sleeve < 1: limb(h, up if sleeve == 0 else up[2:], bare, W_, u, 3, (1.46, 1.38, .5)); limb(h, lo, bare, W_, f, 3, (1.18, 1.10, .55))
        if sleeve > 0: limb(h, g(up if sleeve == 1 else up[:4], .012 + w * .3), mat, col, u, slot, (1.46, 1.38, .5))
        if sleeve == 1: limb(h, g([(y, x, z, r + w * (1.18 - y) * 2.2, rz + w * (1.18 - y) * 2.2) for y, x, z, r, rz in lo], .010), mat, col, f, slot, (1.18, 1.10, .55))
        if sleeve == 1 and cuff and k.q < 2: h.go(); k.lathe(X(.93), .9, .012, [(.036, 0), (.038, .045)], 'linen', cuff, 7, cap=False); h.sk(f, 0)
        if hands and k.q < 2: h.go(); k.ball(X(.86), .855, .016, .03, 'plain', W_, 6, 1.35); h.sk(f, 3)
        elif hands: h.go(); k.box(X(.86), .81, .012, .05, .09, .05, 'plain', W_, bev=0); h.sk(f, 3)
def legs(h, mat='plain', slot=3, col=W_, fat=0., shoe='6a4a30', boot=0., low=None):
    """low=(mat,slot,col): media o polaina bajo la rodilla"""
    k = h.k
    for q, t, s_ in ((1, 7, 8), (-1, 9, 10)):
        X = q * .088; up = [(.96, X * .72, -.005, .085 + fat, .095 + fat), (.86, X, 0, .084 + fat, .088 + fat), (.70, X, 0, .070 + fat, .072 + fat), (.52, X, .004, .054 + fat, .056 + fat)]; lo = [(.55, X, .004, .054 + fat, .056 + fat), (.40, X, -.012, .052 + fat, .054 + fat), (.24, X, -.008, .040 + fat, .042 + fat), (.08, X, 0, .032 + fat * 1.2, .036 + fat * 1.2)]
        limb(h, up, mat, col, t, slot, (.98, .86, .6)); m2 = low or (mat, slot, col); limb(h, lo, m2[0], m2[2], s_, m2[1], (.56, .47, .55))
        h.go()
        if boot and k.q < 2: k.lathe(X, .06, 0, [(.045, 0), (.052, boot * .5), (.062, boot)], 'velvet', shoe, 8, cap=False, ell=1.05)
        k.box(X, 0, .038, .078, .065, .22, 'velvet', shoe, bev=.02); h.sk(s_, 0)
def torso(h, mat, slot, col=W_, sex='m', fat=0., bot=.90, top=None):
    k = h.k; h.go(); f = sex == 'f'; R = [(bot, .150 + .012 * f, .112), (1.0, .142 - .004 * f, .104), (1.10, .140 - .014 * f, .100), (1.22, .160 - .016 * f, .112 + .012 * f), (1.32, .176 - .018 * f, .114 + .018 * f), (1.41, .176 - .016 * f, .092), (1.455, .115, .070), (1.475, .055, .055)]
    n = (14, 9, 6)[k.q]; S = [[((r + fat) * cos(a), y, (rz + fat) * sin(a) * (1. if sin(a) > 0 else .92)) for a in np.linspace(0, -TAU, n + 1)] for y, r, rz in (R if k.q < 2 else R[::3] + R[-1:])]; LF(k, S, mat, col); h.sk(1, slot, (.92, 1.12))
    for p in k.parts[h.n - 1:]: y = p['P'][:, 1] / KH; p['G'] = 1 + 16. * slot + np.clip((1.12 - y) / .2, 0, 1) * .96
def skirt(h, L, mat, slot, col=W_, flare=.06, top=1.02, sex='m', n=14, pleat=0., rt=.150):
    """falda o faldon: mitad sigue a cada muslo"""
    k = h.k; h.go(); n = (n, 10, 6)[k.q]; vs = np.linspace(0, 1, (5, 3, 2)[k.q]); S = []
    for v in vs: y = top - (top - L) * v; r = rt + flare * v ** .8 + .012; S.append([((r + pleat * v * cos(a * 7)) * cos(a), y, (r * .82 + pleat * v * cos(a * 7)) * sin(a)) for a in np.linspace(0, -TAU, n + 1)])
    LF(k, S, mat, col, two=k.q == 0); 
    for p in k.parts[h.n:]: x = p['P'][:, 0] / KH; y = p['P'][:, 1] / KH; v = np.clip((top - y) / max(top - L, .01), 0, 1); p['G'] = np.where(x >= 0, 7, 9) + 16. * slot + np.clip(1 - v * np.clip(np.abs(x) / .10, .0, 1) * .85, 0, 1) * .96
    h.n = len(k.parts)
def belt(h, col='5a3a24', y=1.02, r=.158, buckle='c9a24b', mat='velvet', slot=0): k = h.k; h.go(); k.lathe(0, y - .02, 0, [(r, 0), (r + .006, .02), (r, .042)], mat, col, 14, cap=False, ell=.76); k.q == 0 and buckle and k.box(0, y - .015, r * .76 + .002, .035, .032, .01, 'gold', None, bev=0); [h.sk(0, slot)] if not slot else beltk(h, slot)
def beltk(h, slot):
    n = h.n; h.sk(0, 0); h.k.parts[n]['G'] = h.k.parts[n]['G'] + 16. * slot
def cloak(h, L=.45, col=W_, slot=2, mat='velvet', w=.24):
    k = h.k; h.go(); n = (9, 6, 4)[k.q]; S = [[((.17 + w * .55 * v) * cos(a), 1.46 - (1.46 - L) * v, -.02 + (.115 + .10 * v + .016 * cos(a * 9) * v) * sin(a)) for a in np.linspace(-.12, -PI + .12, n + 1)] for v in np.linspace(0, 1, (5, 3, 2)[k.q])]; LF(k, S, mat, col, two=True); h.sk(1, slot); 
    for p in k.parts[-2:]: y = p['P'][:, 1] / KH; p['G'] = 1 + 16. * slot + np.clip((1.05 - y) * 1.1, 0, .9)
def hair(h, st=0, sex='m'):
    k = h.k; h.go()
    if st == 9: return
    k.at(0, 1.612, 0, rx=-.32); k.lathe(0, -.01, 0, [(.084, 0), (.0845, .05), (.074, .095), (.044, .122), (0, .13)], 'hide' if k.q else 'velvet', W_, 11, ell=1.2, cap=False); k.M = k.st.pop()
    if st == 1: k.lathe(0, 1.40, -.055, [(.035, 0), (.075, .05), (.08, .2)], 'velvet', W_, 9, ell=.7, cap=False)                 # media melena
    if st == 2: k.lathe(0, 1.17, -.075, [(.02, 0), (.065, .06), (.082, .24), (.08, .43)], 'velvet', W_, 9, ell=.55, cap=False)    # larga
    if st == 3: k.ball(0, 1.68, -.085, .044, 'velvet', W_, 7)                                                                     # mono
    if st == 4: k.tube([(0, 1.62, -.10), (.02, 1.5, -.12), (.035, 1.34, -.115), (.035, 1.2, -.10)], .03, 'velvet', W_, 6, r1=.012)  # trenza
    h.sk(2, 4)
def beard(h, L=.05): k = h.k; h.go(); k.at(0, 1.55, .055, rx=.15); k.lathe(0, -L - .02, 0, [(.008, 0), (.036, L * .5), (.052, L + .02), (.05, L + .045)], 'velvet', W_, 8, ell=.75, cap=False); k.M = k.st.pop(); h.sk(2, 4)
# ---------------------------------------------------------------- vecinos
def cit(k, e, v):
    """v: 0 1 hombre, 2 3 mujer, 4 crio, 5 anciano"""
    sex = 'f' if v in (2, 3) or (v == 4 and e % 2) else 'm'; kid = v == 4; old = v == 5; sc = .66 if kid else .97 if sex == 'f' else 1.
    k.at(0, 0, 0, 0, KH); h = H(k); h.n = 0; body(h, sex)
    if kid: h.go(); k.lathe(0, 1.47, .012, [(.03, 0), (.075, .05), (.092, .13), (.084, .2), (.05, .26), (0, .275)], 'plain', W_, 10, ell=1.12, cap=False); h.sk(2, 3)
    if e == 1:
        legs(h, shoe='7a5638', boot=.2); arms(h, 0, 'hide', 1); torso(h, 'hide', 1, fat=.012); skirt(h, .62 if sex == 'm' else .45, 'hide', 1, flare=.07, pleat=.012); belt(h, '4a3422', buckle=None); (v in (0, 5)) and cloak(h, .75, 'a08868', 0, 'velvet', .2); hair(h, 1 if sex == 'm' else 2)
        sex == 'm' and not kid and beard(h, .07); h.go(); k.q == 0 and [k.ball(cos(a) * .075, 1.425 - .02 * sin(a), .075 + .035 * sin(a), .012, 'plain', 'ece2c8', 5) for a in np.linspace(0, PI, 7)]; h.sk(1, 0)
    elif e == 2:
        legs(h, shoe='b08a58'); 
        if sex == 'm': arms(h, .5 if v == 1 or old else 0, 'linen', 1); torso(h, 'linen', 1, 'f4ecd8' if v else W_, fat=.008); skirt(h, .52, 'linen', 1, flare=.05, pleat=.01); belt(h, 'c9a24b' if v else '3f7f86'); hair(h, 0); old and beard(h, .1)
        else: arms(h, 0, 'linen', 1); torso(h, 'linen', 1, sex='f', fat=.008); skirt(h, .14, 'linen', 1, flare=.03, sex='f', pleat=.006); belt(h, '3f7f86', 1.08, .148); hair(h, 1 if v == 2 else 2)
        h.go(); k.q < 2 and k.lathe(0, 1.40, 0, [(.158, 0), (.10, .055), (.062, .07)], 'azulejo' if v in (0, 2) else 'velvet', None if v in (0, 2) else 'c0532e', 14, cap=False, ell=.8); h.sk(1, 0)
    elif e == 3:
        if sex == 'm': legs(h, 'velvet', 2, fat=.008, shoe='5a3c28', low=('linen', 0, 'b8a888')); arms(h, .5 if v == 1 else 1, 'velvet', 1); torso(h, 'velvet', 1, fat=.012); skirt(h, .58, 'velvet', 1, flare=.06); belt(h); v in (0, 5) and cloak(h, .55, slot=2); hair(h, 1); not kid and beard(h, .07 if not old else .13)
        else: legs(h, shoe='5a3c28'); arms(h, 1, 'velvet', 1); torso(h, 'velvet', 1, sex='f', fat=.01); skirt(h, .08, 'velvet', 1, flare=.12, pleat=.01, sex='f'); belt(h, '7a5a34', 1.06, .15); v == 2 and cloak(h, .8, slot=2, w=.16); hair(h, 4 if v == 3 else 2)
    elif e == 4:
        legs(h, shoe='8a5a34'); arms(h, .5, 'linen', 1 if sex == 'f' or v == 1 else 0, 'efe8da' if sex == 'm' and v != 1 else W_); 
        if sex == 'm': c = W_ if v == 1 else 'f1ebdf'; sl = 1 if v == 1 else 0; torso(h, 'linen', sl, c, fat=.012); skirt(h, .50 if v == 1 or kid else .12, 'linen', sl, c, flare=.06, pleat=.012); v == 1 and belt(h)
        else: torso(h, 'linen', 1, sex='f', fat=.01); skirt(h, .08, 'linen', 1, flare=.10, pleat=.016, sex='f'); belt(h, 'd8b25a', 1.14, .15, None)
        if v in (0, 5, 2): h.go(); LF(k, [[(.14 * cos(a) * (1 + .1 * u) + (.12 - .26 * u), 1.47 - .5 * u + .05 * sin(a), .125 * (1 if s_ > 0 else -1) * (1 - .35 * abs(u - .5) * 0) + .02 * cos(a * 3)) for a in np.linspace(-.8, .8, 5)] for u in np.linspace(0, 1, 5) for s_ in (1,)], 'linen', W_ if v == 2 else 'e9e1d0', two=True); h.sk(1, 2 if v == 2 else 0); cloak(h, .35, W_ if v == 2 else 'efe8da', 2 if v == 2 else 0, 'linen', .2)
        hair(h, 0 if sex == 'm' else 3); old and beard(h, .06)
    elif e == 5:
        if sex == 'm': legs(h, 'velvet', 2, fat=.004, shoe='4a3020', boot=.22); arms(h, 1, 'velvet', 1); torso(h, 'velvet', 1, fat=.014); skirt(h, .58, 'velvet', 1, flare=.07, pleat=.006); belt(h, '4a3020'); hair(h, 1); v != 1 and not kid and beard(h, .05 + .06 * old); v == 1 and hood(h)
        else: legs(h, shoe='4a3020'); arms(h, 1, 'velvet', 1, w=.10); torso(h, 'velvet', 1, sex='f', fat=.008); skirt(h, .05, 'velvet', 1, flare=.17, pleat=.014, sex='f'); belt(h, 'd8b25a', 1.0, .155); hair(h, 4); v == 2 and veil(h)
        v == 3 and apron(h)
    elif e == 6:
        if sex == 'm': legs(h, 'velvet', 2, fat=.035, shoe='2f221a', low=('linen', 0, 'ece4d4')); arms(h, 1, 'velvet', 1, cuff='f4efe4'); torso(h, 'velvet', 1, fat=.018); skirt(h, .74, 'velvet', 1, flare=.06); belt(h, '2f221a'); ruff(h); hair(h, 1); not kid and v != 1 and beard(h, .04 + .05 * old); not kid and hat(k, h, 2, 6)
        else: legs(h, shoe='2f221a'); arms(h, 1, 'velvet', 1, w=.04, cuff='f4efe4'); torso(h, 'velvet', 1, sex='f', fat=.004); skirt(h, .04, 'velvet', 1, flare=.27, pleat=.016, sex='f'); skirt(h, .55, 'velvet', 2, flare=.20, rt=.158, sex='f'); ruff(h); hair(h, 3); v == 3 and apron(h)
    elif e == 7:
        if sex == 'm':
            legs(h, 'linen', 2, fat=.016, shoe='1f1a18'); arms(h, 1, 'velvet', 1, cuff='f2eee6'); torso(h, 'velvet', 1, fat=.018); v in (0, 5) and skirt(h, .50, 'velvet', 1, flare=.05); shirt(h, 'c9a24b' if v else '7a2f36'); hair(h, 0); v != 1 and not kid and beard(h, .02 + .06 * old); (tophat(h) if v == 0 else cap_(h, 2)) if not kid or v else None
        else: legs(h, shoe='1f1a18'); arms(h, 1, 'velvet', 1, cuff='f2eee6'); torso(h, 'velvet', 1, sex='f', fat=.0); skirt(h, .04, 'velvet', 1, flare=.24, pleat=.012, sex='f'); h.go(); k.ball(0, .93, -.15, .12, 'velvet', W_, 9, .8); h.sk(0, 1); hair(h, 3); bonnet(h) if v == 2 else apron(h)
    elif e == 8:
        if sex == 'm': legs(h, 'linen', 2, fat=.014, shoe='2a2624' if v == 0 else 'e8e4dc'); arms(h, 1 if v in (0, 5) else .5, 'velvet' if v == 0 else 'linen', 1, cuff='f2f2f0' if v == 0 else None); torso(h, 'velvet' if v == 0 else 'linen', 1, fat=.016, bot=.86); v == 0 and shirt(h, '8a2f36', True); hair(h, 0)
        elif v == 2: legs(h, shoe='2a2624'); arms(h, .5, 'linen', 1); torso(h, 'linen', 1, sex='f', fat=.008); skirt(h, .52, 'linen', 2, flare=.07, sex='f'); hair(h, 2)
        else: legs(h, 'linen', 2, fat=.006, shoe='e8e4dc'); arms(h, 1, 'velvet', 1); torso(h, 'velvet', 1, sex='f', fat=.012, bot=.86); hair(h, 1)
        v in (1, 4) and pack(h, '2f5f8a')
    elif e == 9:
        legs(h, 'linen', 2, fat=.010, shoe='dfe5e8', boot=.12); arms(h, 1, 'linen', 1); torso(h, 'linen', 1, sex=sex, fat=.02, bot=.84); v in (0, 3) and skirt(h, .50, 'linen', 1, flare=.05); hair(h, [0, 9, 1, 3, 0, 0][v]); h.go(); k.lathe(0, 1.43, 0, [(.10, 0), (.082, .055)], 'tech', None, 10, cap=False, ell=.9); h.sk(1, 0); h.go(); k.q < 2 and [k.box(q * .09, 1.02, .108, .008, .36, .008, 'neon', '43d0e8', bev=0) for q in (-1, 1)]; h.sk(1, 0); v in (1, 2) and (h.go(), k.box(0, 1.605, .088, .13, .03, .03, 'curtain', '1a4a5a', bev=.008), h.sk(2, 0))
    else:
        if v in (0, 2, 5): legs(h, 'plain', 2, shoe='dfe3f5'); arms(h, 1, 'velvet', 1, w=.08); torso(h, 'velvet', 1, sex=sex, fat=.014); skirt(h, .05, 'velvet', 1, flare=.12, pleat=.008); h.go(); k.lathe(0, 1.40, 0, [(.20, 0), (.12, .06), (.085, .15), (.10, .17)], 'velvet', W_, 12, cap=False, ell=.85); h.sk(1, 2)
        else: legs(h, 'linen', 1, fat=.006, shoe='c9ccda', boot=.2); arms(h, 1, 'linen', 1); torso(h, 'linen', 1, sex=sex, fat=.01)
        h.go(); k.q < 2 and (k.ring(0, 1.03, 0, .165, .008, 'neon', 'a98bff', 18, 0, 4), k.box(0, 1.24, .125, .03, .07, .02, 'neon', '7fe6ff', bev=0)); h.sk(1, 0); hair(h, [0, 9, 2, 3, 1, 9][v]); v == 1 and (h.go(), k.ring(0, 1.78, 0, .09, .006, 'neon', '7fe6ff', 18, 0, 4), h.sk(2, 0))
    if old: h.go(); X = -(.185 + .56 * .155); k.beam((X, 0, .06), (X, .92, .03), .022, None, 'timber', None, 0); h.sk(11, 0)
    k.M = k.st.pop()
def hood(h, slot=2): k = h.k; h.go(); k.lathe(0, 1.38, -.01, [(.185, 0), (.12, .07), (.10, .12)], 'velvet', W_, 11, ell=.85, cap=False); h.sk(1, slot); k.at(0, 1.60, -.014, rx=-.42); k.lathe(0, -.07, 0, [(.10, 0), (.103, .08), (.088, .15), (.05, .19), (0, .22)], 'velvet', W_, 11, ell=1.18, cap=False); k.M = k.st.pop(); h.sk(2, slot)
def veil(h): k = h.k; h.go(); k.at(0, 1.62, -.012, rx=-.3); k.lathe(0, -.02, 0, [(.092, 0), (.092, .06), (.07, .115), (0, .135)], 'linen', 'f4efe4', 11, ell=1.2, cap=False); k.M = k.st.pop(); LF(k, [[(cos(a) * (.09 + .05 * v), 1.62 - .3 * v, -.03 + sin(a) * (.09 + .04 * v)) for a in np.linspace(.35, -PI - .35, 9)] for v in (0, .5, 1)], 'linen', 'f4efe4', two=True); h.sk(2, 0)
def apron(h): k = h.k; h.go(); LF(k, [[(x, y, .125 + (1.0 - y) * z + .012) for x in np.linspace(-w, w, 4)] for y, w, z in ((1.0, .10, 0), (.6, .16, .17), (.24, .19, .20))], 'linen', 'f0eadc', two=True); 
def apron(h):
    k = h.k; h.go(); LF(k, [[(x, y, .13 + .012 + d - abs(x) * .25) for x in np.linspace(-w, w, 4)] for y, w, d in ((1.0, .10, 0), (.6, .16, .085), (.24, .19, .15))], 'linen', 'f0eadc', two=True)
    for p in k.parts[h.n:]: x = p['P'][:, 0] / KH; y = p['P'][:, 1] / KH; p['G'] = np.where(x >= 0, 7, 9) + np.clip(1 - np.clip((1 - y) / .9, 0, 1) * np.clip(np.abs(x) / .1, 0, 1) * .85, 0, 1) * .96
    h.n = len(k.parts)
def ruff(h): k = h.k; h.go(); k.ring(0, 1.475, .004, .072, .024, 'linen', 'f7f3ea', 20, 0, 5); h.sk(1, 0)
def shirt(h, tie, suit=False): k = h.k; h.go(); k.poly([(-.045, 1.45, .092), (.045, 1.45, .092), (.012, 1.2, .137), (-.012, 1.2, .137)][::-1] if 0 else [(-.045, 1.455, .088), (-.014, 1.2, .1375), (.014, 1.2, .1375), (.045, 1.455, .088)], 'linen', 'f6f4ee', two=True); k.box(0, 1.24, .126, .022, .19, .02, 'velvet', tie, bev=0); h.sk(1, 0)
def pack(h, c): k = h.k; h.go(); k.box(0, 1.08, -.17, .24, .32, .12, 'linen', c, bev=.03); h.sk(1, 0)
def tophat(h): k = h.k; h.go(); k.lathe(0, 1.685, 0, [(.135, 0), (.135, .012), (.085, .016), (.083, .16), (.088, .165), (0, .166)], 'velvet', '1f1c1e', 14, ell=1.1); k.lathe(0, 1.70, 0, [(.087, 0), (.087, .025)], 'velvet', '7a2f36', 14, ell=1.1, cap=False); h.sk(2, 0)
def cap_(h, slot): k = h.k; h.go(); k.lathe(0, 1.672, -.005, [(.09, 0), (.108, .03), (.09, .055), (0, .066)], 'velvet', W_, 12, ell=1.12); k.box(0, 1.672, .115, .12, .01, .07, 'velvet', W_, bev=.003); h.sk(2, slot)
def bonnet(h): k = h.k; h.go(); k.lathe(0, 1.68, -.01, [(.15, 0), (.15, .012), (.085, .02), (.075, .075), (0, .085)], 'linen', 'e9d9b0', 14, ell=1.05); k.ball(.06, 1.72, .04, .032, 'velvet', 'b0405a', 6); k.lathe(0, 1.70, -.01, [(.088, 0), (.085, .02)], 'velvet', W_, 14, cap=False, ell=1.05); h.sk(2, 2)
# ---------------------------------------------------------------- tropa
def hat(k, h, n, e=5):
    """cascos y tocados; n=0 el de la era"""
    h.go(); st = ('steel', None); br = ('bronze', None)
    def helm(m, r=.094, y=1.60, n_=14): k.at(0, y, 0, rx=-.12); k.lathe(0, 0, 0, [(r, 0), (r * 1.0, .04), (r * .86, .095), (r * .5, .13), (0, .142)], *m, n_, ell=1.18, cap=False); k.lathe(0, -.008, 0, [(r * 1.05, 0), (r * 1.05, .018)], *m, n_, ell=1.18, cap=False); k.M = k.st.pop()
    if n == 1: helm(br if e < 5 else st); [k.box(q * .083, 1.50, .035, .012, .11, .055, *(br if e < 5 else st), bev=.004) for q in (-1, 1)]; h.sk(2, 0); k.at(0, 1.72, -.02); k.lathe(0, 0, 0, [(.012, 0), (.012, .04)], *br, 6); LF(k, [[(q * .016, .03 + .085 * r * cos(a), .115 * r * -sin(a) - .01) for q in (-1, 1)] for a in np.linspace(-1.35, 1.75, 9) for r in (1,)], 'velvet', W_, two=True); LF(k, [[(0, .02 + (.02 + .1 * r) * cos(a), (.04 + .1 * r) * -sin(a) - .01) for r in (0, 1)] for a in np.linspace(-1.35, 1.75, 9)], 'velvet', W_, two=True); k.M = k.st.pop(); h.sk(2, 2)
    elif n == 2: k.lathe(0, 1.675, 0, [(.20, .015), (.19, 0), (.092, .012), (.086, .085), (.05, .105), (0, .108)], 'velvet', W_, 16, ell=1.08, cap=False); k.lathe(0, 1.677, 0, [(0, 0), (.2, .012)], 'velvet', W_, 16, ell=1.08, cap=False); h.sk(2, 1); k.lathe(0, 1.688, 0, [(.093, 0), (.09, .025)], 'velvet', W_, 14, cap=False, ell=1.08); k.tube([(-.09, 1.70, .02), (-.13, 1.80, -.05), (-.10, 1.82, -.16), (-.06, 1.76, -.24)], .02, 'velvet', W_, 5, r1=.008); h.sk(2, 2)
    elif n == 3: k.lathe(0, 1.665, 0, [(.092, 0), (.10, .20), (.10, .205), (0, .206)], 'velvet', W_, 14, ell=1.1); h.sk(2, 1); k.box(0, 1.662, .115, .13, .012, .06, 'velvet', '16140f', bev=.003); k.box(0, 1.75, .108, .05, .06, .015, 'gold', None, bev=.004); h.sk(2, 0); k.ball(0, 1.89, .06, .028, 'velvet', W_, 6, 1.6); k.lathe(0, 1.665, 0, [(.095, 0), (.095, .02)], 'velvet', W_, 14, cap=False, ell=1.1); h.sk(2, 2)
    elif n == 4: h.n = len(k.parts); hood(h, 1)
    elif n == 5: [k.at(cos(a) * .088, 1.665 + .012 * cos(a * 2), sin(a) * .103, -a + PI/2 + .5 * q, rx=-.5) or k.poly([(-.012, 0, 0), (.012, 0, 0), (.008, .045, .006), (0, .06, .004), (-.008, .045, .006)], 'gold', None, two=True) or setattr(k, 'M', k.st.pop()) for a in np.linspace(-1.1, PI + 1.1, 15) for q in (-1, 1)] if k.q < 2 else k.lathe(0, 1.66, 0, [(.095, 0), (.095, .04)], 'gold', None, 8, cap=False, ell=1.15); h.sk(2, 0)
    elif n == 0:
        if e == 1: k.lathe(0, 1.655, 0, [(.088, 0), (.088, .025)], 'hide', '8a5f3f', 11, cap=False, ell=1.18); [k.beam((q * .05, 1.66, -.08), (q * .09, 1.80, -.12), .022, .004, 'velvet', c, 0) for q, c in ((-1, 'e8e2d4'), (0, 'b4402a'), (1, 'e8e2d4'))]; h.sk(2, 0)
        elif e == 2: k.lathe(0, 1.60, -.012, [(.096, 0), (.098, .06), (.075, .115), (0, .135)], 'linen', W_, 12, ell=1.15, cap=False); LF(k, [[(x, y, -.03 - .03 * v) for x in np.linspace(-.10 - .03 * v, .10 + .03 * v, 4)] for y, v in ((1.66, 0), (1.5, .6), (1.40, 1))], 'linen', W_, two=True); h.sk(2, 1); k.lathe(0, 1.625, 0, [(.10, 0), (.098, .02)], 'gold', None, 12, cap=False, ell=1.15); h.sk(2, 0)
        elif e == 3: helm(br); k.lathe(0, 1.735, -.015, [(.02, 0), (.008, .06), (0, .1)], *br, 6); [k.box(q * .084, 1.50, .03, .012, .11, .06, *br, bev=.004) for q in (-1, 1)]; h.sk(2, 0)
        elif e == 4: h.n = len(k.parts); hat(k, h, 1, 4)
        elif e == 5: helm(st, .098, 1.575); k.box(0, 1.52, .118, .018, .13, .012, 'steel', None, bev=.003); h.sk(2, 0); k.lathe(0, 1.40, 0, [(.13, 0), (.10, .06), (.096, .17)], 'corrug' if 0 else 'steel', '8a8f94', 12, ell=1.05, cap=False); h.sk(2, 0)
        elif e == 6: helm(st, .092, 1.64); k.lathe(0, 1.63, 0, [(.165, .02), (.09, 0), (.09, .012)], *st, 14, ell=1.35, cap=False); k.lathe(0, 1.628, 0, [(.09, 0), (.165, .02)], *st, 14, ell=1.35, cap=False); k.prism([(-.006, 0), (.006, 0), (0, .06)], -.09, .09, *st, y=1.755); h.sk(2, 0)
        elif e == 7: k.lathe(0, 1.665, -.004, [(.09, 0), (.088, .07), (.093, .095), (0, .10)], 'velvet', W_, 13, ell=1.1); h.sk(2, 1); k.box(0, 1.66, .118, .12, .01, .06, 'velvet', '16140f', bev=.003); k.box(0, 1.695, .10, .03, .035, .012, 'gold', None, bev=0); h.sk(2, 0)
        elif e == 8: k.at(0, 1.61, -.004, rx=-.06); k.lathe(0, 0, 0, [(.112, 0), (.108, .03), (.092, .10), (.05, .135), (0, .142)], 'velvet', W_, 13, ell=1.18, cap=False); k.M = k.st.pop(); h.sk(2, 1); k.box(0, 1.655, .115, .10, .035, .035, 'rubber' if 0 else 'curtain', '26323a', bev=.01); h.sk(2, 0)
        elif e == 9: k.lathe(0, 1.485, .004, [(.085, 0), (.108, .06), (.112, .14), (.09, .22), (0, .265)], 'hull', '5a646a', 13, ell=1.12); k.box(0, 1.575, .098, .15, .06, .05, 'curtain', '1a4a5a', bev=.016); k.box(0, 1.64, .118, .10, .008, .012, 'neon', '43d0e8', bev=0); h.sk(2, 0)
        else: k.lathe(0, 1.485, .004, [(.07, 0), (.095, .08), (.095, .17), (.06, .25), (0, .275)], 'hull', None, 14, ell=1.15); k.box(0, 1.60, .10, .13, .022, .025, 'neon', 'ff7a5a', bev=0); h.sk(2, 0)
HX = -(.185 + .56 * .155)          # mano derecha
def weapon(k, h, w):
    h.go(); X = HX; Y = .86; Z = .03
    if w == 'spear': k.beam((X, .12, Z), (X, 2.05, Z), .024, None, 'timber', None, 0); k.lathe(X, 2.03, Z, [(.012, 0), (.03, .04), (0, .17)], 'steel', None, 4, smooth=False)
    elif w == 'stonespear': k.beam((X, .12, Z), (X, 1.9, Z), .028, None, 'timber', None, 0); k.lathe(X, 1.88, Z, [(.012, 0), (.035, .05), (0, .16)], 'rock', '8f9a9c', 4, smooth=False)
    elif w == 'pike': k.beam((X, .05, Z), (X, 3.1, Z), .024, None, 'timber', None, 0); k.lathe(X, 3.08, Z, [(.012, 0), (.03, .04), (0, .17)], 'steel', None, 4, smooth=False)
    elif w == 'sword': k.box(X, Y - .012, Z + .08, .035, .024, .10, 'velvet', '3a2820', bev=.004); k.box(X, Y - .05, Z + .13, .022, .10, .02, 'gold', None, bev=.003); k.beam((X, Y, Z + .13), (X, Y, Z + .85), .012, .042, 'steel', None, 0)
    elif w == 'gladius': k.box(X, Y - .012, Z + .06, .035, .024, .10, 'velvet', '3a2820', bev=.004); k.beam((X, Y, Z + .11), (X, Y, Z + .62), .012, .05, 'steel', None, 0)
    elif w == 'club': k.beam((X, Y, Z - .1), (X, Y + .02, Z + .5), .05, None, 'timber'); k.rock(X, Y - .05, Z + .5, .13, .13, .16, 'rock', None, n=1)
    elif w == 'bow': k.tube([(X, Y - .55, Z + .02), (X, Y - .3, Z + .13), (X, Y, Z + .17), (X, Y + .3, Z + .13), (X, Y + .55, Z + .02)], .014, 'timber', None, 5); k.beam((X, Y - .55, Z + .02), (X, Y + .55, Z + .02), .004, None, 'linen', None, 0)
    elif w == 'xbow': k.box(X, Y - .02, Z + .2, .035, .045, .6, 'timber', None, bev=.006); k.tube([(X - .24, Y + .01, Z + .36), (X, Y + .01, Z + .47), (X + .24, Y + .01, Z + .36)], .014, 'steel', None, 5)
    elif w in ('musket', 'rifle'): L = 1.25 if w == 'musket' else 1.05; k.box(X, Y - .04, Z + .02, .035, .09, .34, 'timber', '5a3a24', bev=.008); k.beam((X, Y + .015, Z + .1), (X, Y + .02, Z + L), .024, None, 'rivet', '4a4e52', 0); k.box(X, Y - .02, Z + .45, .03, .03, .5, 'timber', '5a3a24', bev=.004); w == 'rifle' and k.beam((X, Y + .005, Z + L), (X, Y + .005, Z + L + .28), .008, .02, 'steel', None, 0)
    elif w == 'gun': k.box(X, Y - .03, Z + .12, .04, .08, .42, 'rivet', '2f3234', bev=.008); k.beam((X, Y + .01, Z + .3), (X, Y + .01, Z + .68), .022, None, 'rivet', '1f2224', 0); k.box(X, Y - .14, Z + .16, .03, .13, .05, 'rivet', '2f3234', bev=.004); k.box(X, Y + .05, Z + .12, .02, .035, .14, 'rivet', '2f3234', bev=0)
    elif w == 'tube': k.at(X + .02, 1.45, 0, rx=PI/2); k.lathe(0, -.45, 0, [(.05, 0), (.045, .05), (.045, 1.05), (.06, 1.1)], 'rivet', '5f6a3c', 9); k.M = k.st.pop()
    elif w == 'laser': k.box(X, Y - .03, Z + .16, .05, .08, .5, 'hull', 'c9ccda', bev=.016); k.box(X, Y + .012, Z + .18, .054, .014, .4, 'neon', 'ff7a5a', bev=0); k.beam((X, Y, Z + .4), (X, Y, Z + .74), .026, None, 'tech', None, 0)
    h.sk(11, 0)
def shield_(k, h, kind):
    X = .185 + .47 * .155 + .055; Y = .98; h.go()
    if kind == 'round': k.at(X, Y + .1, .05, PI/2, rx=PI/2); k.lathe(0, 0, 0, [(.27, 0), (.24, .03), (.06, .05)], 'planks', W_, 16, cap=False); k.lathe(0, 0, 0, [(0, 0), (.27, .001)], 'planks', '7a5a3a', 16, cap=False); h.n = h.n; k.M = k.st.pop(); h.sk(12, 1); k.at(X, Y + .1, .05, PI/2, rx=PI/2); k.lathe(0, .045, 0, [(.065, 0), (.05, .03), (0, .045)], 'bronze', None, 10); k.ring(0, 0, 0, .27, .014, 'bronze', None, 18, 0, 5); k.M = k.st.pop(); h.sk(12, 0)
    elif kind == 'tower': LF(k, [[(X + .05 - .07 * abs(u) ** 2, Y - .38 + .95 * v, .06 + .24 * u) for u in np.linspace(-1, 1, 6)] for v in (0, 1)], 'planks', W_, two=True); h.sk(12, 1); k.ball(X + .055, Y + .1, .06, .05, 'bronze', None, 8); [k.beam((X + .056, Y + .1 + d * .02, .06), (X + .02, Y + .1 + d * .36, .06), .012, .03, 'gold', None, 0) for d in (-1, 1)]; h.sk(12, 0)
    elif kind == 'kite': LF(k, [[(X + .045 - .05 * abs(u) ** 2, Y + .38 - .85 * v + .05 * (1 - u * u) * (1 - v), .06 + u * .22 * (1 - v ** 2.4) + 0) for u in np.linspace(-1, 1, 6)] for v in np.linspace(0, 1, 6)], 'planks', W_, two=True); h.sk(12, 1); k.box(X + .05, Y - .15, .06, .01, .5, .05, 'velvet', W_, bev=0); k.box(X + .05, Y + .08, .06, .01, .05, .3, 'velvet', W_, bev=0); h.sk(12, 2)
    elif kind == 'energy': k.at(X, Y + .1, .05, PI/2, rx=PI/2); k.lathe(0, 0, 0, [(.30, 0), (0, .04)], 'energy', '7fe6ff', 6, cap=False); k.M = k.st.pop(); h.sk(12, 0)
def mail(h, c='8a8f94', m='steel', L=.6): torso(h, m, 0, c, fat=.02); skirt(h, L, m, 0, c, flare=.05)
def plates(h, m, c=None, tab=True):
    k = h.k; h.go(); k.lathe(0, 1.05, 0, [(.158, 0), (.166, .12), (.186, .26), (.17, .37), (.09, .42)], m, c, 14, ell=.72, cap=False); h.sk(1, 0); [k.ball(q * .205, 1.43, 0, .07, m, c, 8, .8) for q in (-1, 1)]; h.sk(1, 0)
def soldier(k, e, u):
    """u: inf, rng, cav (jinete)"""
    k.at(0, 0, 0, 0, KH); h = H(k); h.n = 0; body(h, 'm') if e < 9 else None; cav = u == 'cav'
    if e == 1: legs(h, shoe='7a5638', boot=.25); arms(h, 0, 'hide', 1); torso(h, 'hide', 1, fat=.012); skirt(h, .6, 'hide', 1, flare=.07, pleat=.012); belt(h, W_, slot=6, buckle=None); hair(h, 1); beard(h); weapon(k, h, 'stonespear' if u == 'inf' else 'club'); u == 'inf' and shield_(k, h, 'round')
    elif e == 2: legs(h, shoe='b08a58'); arms(h, .5, 'linen', 1); torso(h, 'linen', 1, fat=.01); skirt(h, .54, 'linen', 1, flare=.05, pleat=.01); belt(h, W_, slot=6, r=.17); plates(h, 'hide', '9a6a42') if u != 'rng' else None; hair(h, 0); weapon(k, h, 'spear' if u != 'rng' else 'bow'); u == 'inf' and shield_(k, h, 'tower')
    elif e == 3: legs(h, 'velvet', 5, fat=.008, shoe='5a3c28', low=('bronze', 0, None)); arms(h, .5, 'velvet', 1); torso(h, 'velvet', 1, fat=.012); skirt(h, .56, 'velvet', 1, flare=.06); plates(h, 'bronze') if u != 'rng' else None; belt(h, W_, slot=6, r=.17); hair(h, 0); beard(h); cloak(h, .5) if cav else None; weapon(k, h, dict(inf='sword', rng='bow', cav='spear')[u]); u != 'rng' and shield_(k, h, 'round')
    elif e == 4: legs(h, shoe='7a4a2c', boot=.16); arms(h, .5, 'velvet', 1); torso(h, 'velvet', 1, fat=.012); skirt(h, .54, 'velvet', 1, flare=.06, pleat=.012); plates(h, 'steel', 'b9bec2') if u != 'rng' else mail(h, L=.8); belt(h, W_, slot=6, r=.172); cloak(h, .5) if u != 'rng' else None; weapon(k, h, dict(inf='gladius', rng='xbow', cav='spear')[u]); u == 'inf' and shield_(k, h, 'tower')
    elif e == 5: legs(h, 'steel', 0, '9a9fa4', fat=.008, shoe='6a6f74') if u != 'rng' else legs(h, 'velvet', 5, fat=.006, shoe='4a3020', boot=.25); arms(h, 1, 'steel' if u != 'rng' else 'velvet', 0 if u != 'rng' else 1, '9a9fa4' if u != 'rng' else W_); mail(h, L=.66) if u != 'rng' else torso(h, 'velvet', 1, fat=.014); torso(h, 'velvet', 1, fat=.03) if u != 'rng' else None; skirt(h, .52, 'velvet', 1, flare=.07, rt=.17); belt(h, W_, slot=6, r=.182); weapon(k, h, dict(inf='sword', rng='bow', cav='pike')[u]); u != 'rng' and shield_(k, h, 'kite'); cloak(h, .5) if cav else None
    elif e == 6: legs(h, 'velvet', 5, fat=.03, shoe='2f221a', boot=.3, low=('linen', 0, 'ddd3c0')); arms(h, 1, 'velvet', 1, w=.02, cuff='f4efe4'); torso(h, 'velvet', 1, fat=.014); skirt(h, .76, 'velvet', 1, flare=.06); plates(h, 'steel') if u != 'rng' else None; belt(h, W_, slot=6, r=.172); ruff(h); hair(h, 1); beard(h, .03); weapon(k, h, dict(inf='pike', rng='musket', cav='sword')[u])
    elif e == 7: legs(h, 'linen', 5, fat=.012, shoe='1a1614', boot=.3); arms(h, 1, 'velvet', 1, cuff=None); torso(h, 'velvet', 1, fat=.016); skirt(h, .72, 'velvet', 1, flare=.05); belt(h, W_, slot=6, r=.17); h.go(); [k.beam((q * .13, 1.44, .06), (-q * .12, 1.03, .13), .03, .008, 'velvet', 'e9e4d8', 0) for q in (-1, 1)]; k.q == 0 and [k.ball(x, y, .134, .008, 'gold', None, 5) for x in (-.03, .03) for y in (1.12, 1.18, 1.24, 1.3)]; [k.box(q * .19, 1.455, 0, .09, .015, .09, 'gold', None, bev=.004) for q in (-1, 1)]; h.sk(1, 0); hair(h, 0); weapon(k, h, 'rifle' if u != 'cav' else 'sword'); u == 'inf' and pack(h, '4a4238')
    elif e == 8: legs(h, 'velvet', 5, fat=.018, shoe='2a2620', boot=.24); arms(h, 1, 'velvet', 1); torso(h, 'velvet', 1, fat=.016, bot=.86); h.go(); k.lathe(0, 1.04, 0, [(.172, 0), (.186, .12), (.19, .28), (.15, .38)], 'linen', W_, 12, ell=.78, cap=False); h.sk(1, 2); [k.box(x, 1.05, .15, .07, .10, .05, 'linen', W_, bev=.008) for x in (-.09, 0, .09)]; h.sk(1, 2); belt(h, W_, slot=6, r=.17, buckle=None); weapon(k, h, 'gun' if u != 'rng' else 'tube'); pack(h, '5a5f42')
    elif e == 9:
        h.go(); k.lathe(0, 1.44, 0, [(.05, 0), (.05, .08)], 'tech', None, 8); h.sk(2, 0); legs(h, 'tech', 0, None, fat=.012, shoe='3a4248', boot=.3); arms(h, 1, 'tech', 0, None, hands=False); torso(h, 'tech', 0, None, fat=.014); plates(h, 'hull', '6a747a'); h.go(); k.lathe(0, 1.10, 0, [(.175, 0), (.196, .16), (.18, .27)], 'velvet', W_, 12, ell=.74, cap=False); h.sk(1, 1); [k.beam((q * .15, .9, -.02), (q * .16, .5, -.02), .035, None, 'hull', '8a949a') for q in (1,)]; h.sk(7, 0); k.beam((-.15, .9, -.02), (-.16, .5, -.02), .035, None, 'hull', '8a949a'); h.sk(9, 0); k.box(0, 1.1, -.19, .2, .32, .1, 'hull', '5a646a', bev=.02); k.box(0, 1.2, -.243, .04, .12, .008, 'neon', '43d0e8', bev=0); h.sk(1, 0); weapon(k, h, 'gun' if u == 'inf' else 'tube')
    else: h.go(); k.lathe(0, 1.44, 0, [(.035, 0), (.035, .08)], 'tech', None, 8); h.sk(2, 0); legs(h, 'hull', 5, W_, fat=.004, shoe='c9ccda'); arms(h, 1, 'hull', 1, W_, hands=False); torso(h, 'hull', 1, W_, fat=.0); plates(h, 'hull', 'c9ccda'); h.go(); k.box(0, 1.2, .135, .10, .10, .02, 'velvet', W_, bev=.02); [k.ball(q * .207, 1.45, 0, .075, 'hull', W_, 8, .8) for q in (-1, 1)]; h.sk(1, 1); k.ball(0, 1.12, .125, .022, 'neon', 'ff7a5a', 6); h.sk(1, 0); weapon(k, h, 'laser'); u == 'inf' and shield_(k, h, 'energy')
    k.M = k.st.pop()
def hatm(k, n, e): k.at(0, 0, 0, 0, KH); h = H(k); h.n = 0; hat(k, h, n, e); k.M = k.st.pop()
def tool(k, w):
    """lo que lleva un vecino en la mano: 0 martillo 1 azada 2 cesto 3 saco 4 tableta"""
    k.at(0, 0, 0, 0, KH); h = H(k); h.n = 0; X = HX; Y = .86; Z = .03
    if w == 0: k.beam((X, Y, Z - .06), (X, Y, Z + .3), .024, None, 'timber', None, 0); k.box(X, Y - .06, Z + .3, .045, .12, .06, 'rivet', '5a6064', bev=.006); h.sk(11, 0)
    elif w == 1: k.beam((X, .5, Z + .25), (X, 1.45, Z - .2), .026, None, 'timber', None, 0); k.box(X, .47, Z + .31, .12, .02, .16, 'rivet', '6a6f72', bev=.003); h.sk(11, 0)
    elif w == 2: k.lathe(0, .98, .27, [(.12, 0), (.17, .16), (.155, .16), (.12, .05), (0, .05)], 'wattle', None, 11); [k.ball(cos(a) * .07, 1.13, .27 + sin(a) * .07, .05, 'plain', c, 6) for a, c in ((0, 'b8402a'), (2, 'd8a040'), (4, '7a9a3a'))]; h.sk(1, 0)
    elif w == 3: k.ball(-.13, 1.55, -.12, .15, 'linen', 'c9b48a', 9, 1.2); h.sk(1, 0)
    else: k.box(X + .05, Y, Z + .06, .16, .11, .012, 'tech', None, bev=.004); k.box(X + .05, Y + .008, Z + .067, .14, .094, .004, 'neon', '6ac0e8', bev=0); h.sk(11, 0)
    k.M = k.st.pop()
# ---------------------------------------------------------------- animales articulados (huesos: 0 tronco 1 cuello/cabeza 7-10 patas 13 cola)
def quad(k, kind, col, c2=None):
    D = dict(horse=(1.55, 1.05, .25, .95), cow=(1.5, .85, .30, .35), sheep=(.85, .45, .24, .2), goat=(.8, .5, .17, .3), deer=(1.15, .85, .17, .65), dog=(.62, .36, .11, .2), wolf=(.8, .5, .13, .2), pig=(.95, .4, .24, .08), camel=(1.6, 1.25, .27, .9), elephant=(2.4, 1.35, .62, .2), boar=(.95, .45, .22, .08))[kind]; L, G_, R, NK = D; c2 = c2 or col; m = 'velvet' if kind != 'sheep' else 'linen'
    k.at(0, 0, 0, 0, KH); h = H(k); h.n = 0; Z = L / 2; n = (14, 9, 6)[k.q]; B = G_ + R * .85; slim = kind in ('horse', 'deer', 'dog', 'wolf', 'goat', 'camel'); big = kind == 'elephant'; dk = '2a221c' if kind in ('horse', 'cow', 'deer', 'goat', 'sheep', 'boar', 'pig') else col
    pr = [(-1.0, .20, .30), (-.95, .52, .20), (-.80, .84, .08), (-.55, .95, .02), (-.2, .92 if slim else 1.0, .02 if slim else -.05), (.15, .93 if slim else 1.04, .0 if slim else -.07), (.5, 1.0, -.02), (.78, .92, .06), (.95, .62, .20), (1.03, .30, .28)]; pr = pr if k.q < 2 else pr[::2] + pr[-1:]
    if kind == 'camel': pr = [(u, r, dy + .62 * max(0., 1 - ((u + .12) / .36) ** 2)) if 0 else (u, r * (1 + .42 * max(0., 1 - ((u + .12) / .42) ** 2)), dy + .40 * max(0., 1 - ((u + .12) / .42) ** 2)) for u, r, dy in (pr if k.q == 2 else sorted(pr + [(-.35, .93, .02), (0., .92, .02)]))]
    ring = lambda cx, cy, cz, rx, ry, tl=0.: [(cx + rx * cos(a), cy + ry * sin(a) * cos(tl), cz - ry * sin(a) * sin(tl)) for a in np.linspace(0, TAU, n + 1)]
    LF(k, [ring(0, B + R * dy, Z * u, R * r * (.80 if slim else .92), R * r * 1.02) for u, r, dy in pr], m, col); h.sk(0, 0)
    hy = B + R * .5 + NK * .85; hz = Z * .92 + NK * (.45 if not big else .6); hl = L * (.30 if not big else .24); hr = R * (.42 if kind in ('horse', 'deer', 'camel') else .55)
    def nk(p):
        z = p['P'][:, 2] / KH; y = p['P'][:, 1] / KH; p['G'] = 1 + np.clip((Z * 1.02 - z) / (Z * .42) - np.clip((y - B - R * .9) / (NK + .01), 0, 1), 0, 1) * .94
    if NK > .15:
        ne = [(B + R * .12, Z * .60, R * .90, R * .98, .15), (B + R * .42 + NK * .10, Z * .84, R * .66, R * .86, .45), (B + R * .62 + NK * .38, Z * .97 + NK * .17, R * .44, R * .60, .75), (hy - hr * .1, hz - hr * .05, hr * .78, hr * 1.12, .95)]
        LF(k, [ring(0, y, z, w, w2, t) for y, z, w, w2, t in (ne if k.q < 2 else ne[::3])], m, col); h.sk(1, 0); nk(k.parts[-1])
    k.at(0, hy, hz - hr * .3, rx=.62 if slim else .35); hc = col if kind != 'sheep' else '3a3230'
    hd = [(-.18, .45, .5, .02), (-.05, .82, .92, 0), (.15, .98, 1.08, 0), (.42, .82, .92, -.06), (.72, .60, .62, -.14), (.96, .56, .56, -.16), (1.06, .40, .40, -.16), (1.09, .12, .12, -.16)] if not big else [(-.25, .5, .5, 0), (0, 1.0, 1.05, 0), (.35, 1.05, 1.1, 0), (.75, .75, .85, -.1), (1.0, .5, .55, -.2)]
    LF(k, [ring(0, hr * d, hl * u, hr * w * .92, hr * w2) for u, w, w2, d in (hd if k.q == 0 else hd[::2] + hd[-1:])], m, hc); k.parts[-1]['C'] = k.parts[-1]['C'] * 1.
    if kind in ('pig', 'boar') and k.q < 2: k.lathe(0, 0, 0, [(0, 0)], m, col) if 0 else k.tube([(0, -hr * .16, hl * .98), (0, -hr * .16, hl * 1.14)], hr * .42, 'plain', 'c08878' if kind == 'pig' else '2a221c', 8)
    if k.q < 2:
        es = 2.4 if big else (.95 if kind in ('dog', 'wolf', 'horse', 'deer') else 1.1); ew = .28 if not big else 1.5
        for q in (-1, 1):
            if big: LF(k, [[(q * hr * (.95 + .55 * u), hr * (.9 - 1.9 * v * (1 - .25 * u)), hl * .12 - hr * u * .5) for u in (0, .5, 1., 1.25)] for v in (0, .35, .7, 1.)], m, col, two=True)
            else: LF(k, [[(q * hr * (.52 + .16 * u + (.5 * v if kind in ('cow', 'sheep', 'goat', 'pig') else .10 * v)), hr * (.78 + (es * v if kind not in ('cow', 'sheep', 'goat', 'pig') else .42 * es * v)), hr * ew * u * (1 - v * .85)) for u in (-1, 0, 1)] for v in (0, .5, 1.)], m, hc, two=True)
            k.ball(q * hr * (.80 if not big else .98), hr * .42, hl * .34, hr * (.15 if not big else .10), 'plain', '14100c', 6)
        if not big: [k.ball(q * hr * .26, -hr * .02 - hr * .1, hl * 1.04, hr * .09, 'plain', '1a1210', 4) for q in (-1, 1)]
    if kind in ('cow', 'goat', 'deer') and k.q < 2:
        for q in (-1, 1): k.tube([(q * hr * .4, hr, 0), (q * hr * 1.3, hr * 1.5, .02), (q * hr * (1.5 if kind == 'cow' else 1.1), hr * (2.2 if kind == 'cow' else 3.0), -.03 if kind != 'goat' else -.15)], hr * .17, 'plain', 'e0d2b4', 6, r1=.004); kind == 'deer' and [k.tube([(q * hr * a, hr * b_, 0), (q * hr * (a + .6), hr * (b_ + 1.0), .07)], hr * .1, 'plain', 'e0d2b4', 4, r1=.004) for a, b_ in ((1.25, 1.7), (1.2, 2.3))]
    if big: k.tube([(0, -hr * .15, hl * .85), (0, -hr * .9, hl * 1.18), (0, -hr * 1.9, hl * 1.12), (0, -hr * 2.7, hl * 1.05), (0, -hr * 3.1, hl * 1.28)], hr * .40, m, col, 8, r1=hr * .13); [k.tube([(q * hr * .5, -hr * .5, hl * .8), (q * hr * .72, -hr * 1.05, hl * 1.25), (q * hr * .66, -hr * .95, hl * 1.7), (q * hr * .55, -hr * .5, hl * 1.95)], hr * .13, 'plain', 'f0e8d4', 6, r1=.012) for q in (-1, 1)]
    k.M = k.st.pop(); h.sk(1, 0)
    if kind == 'horse' and k.q < 2:
        LF(k, [[(q * R * .10 * w, y + d * R, z - e_ * R) for q, d, e_ in ((-1, -.10, .02), (-.5, .22, .18), (.5, .22, .18), (1, -.10, .02))] for y, z, w in ((B + R * .98, Z * .56, .6), (B + R * .98 + NK * .16, Z * .64, 1), (B + R * 1.02 + NK * .42, Z * .76 + NK * .06, 1), (hy + hr * .55, hz - hr * 1.1, 1), (hy + hr * 1.25, hz - hr * .35, .7))], 'velvet', c2, two=True); h.sk(1, 0); [nk(p) for p in k.parts[-2:]]
    if kind == 'camel': pass
    lw = R * (.20 if not big else .30); hv = .10 if kind in ('horse', 'cow', 'deer', 'camel') else .06
    for b, q, z in ((7, 1, Z * .62), (9, -1, Z * .62), (8, 1, -Z * .70), (10, -1, -Z * .70)):
        x = q * R * (.46 if slim else .52); bk = z < 0; nn = (9, 6, 4)[k.q]; F_ = [(B + R * .42, lw * 1.3, lw * 2.0 if bk else lw * 1.6, .02 if bk else -.01, .10), (B, lw * 1.75, lw * (2.7 if bk else 2.2), .02 if bk else 0, .02), (B - R * .62, lw * 1.5, lw * (2.1 if bk else 1.6), .03 if bk else 0, 0), (G_ * .56, lw * 1.02, lw * 1.15, -.02 * L if bk else .01, 0), (G_ * .50, lw * .92, lw * 1.0, -.03 * L if bk else .015, 0), (G_ * .30, lw * .66, lw * .74, -.025 * L if bk else .005, 0), (hv * 1.4, lw * .62, lw * .70, 0, 0), (hv, lw * .80, lw * .92, .01, 0)]
        if big: F_ = [(B + R * .3, lw * 1.2, lw * 1.5, 0, .05), (B - R * .2, lw * 1.35, lw * 1.6, 0, .02), (G_ * .8, lw * 1.2, lw * 1.35, 0, 0), (G_ * .45, lw * 1.0, lw * 1.1, 0, 0), (.12, lw * .98, lw * 1.05, 0, 0), (0, lw * 1.1, lw * 1.18, .01, 0)]
        LF(k, [[(x * (1 - inw) + w * cos(a), y, z + dz + wz * sin(a)) for a in np.linspace(0, -TAU, nn + 1)] for y, w, wz, dz, inw in (F_ if k.q < 2 else F_[1::2])], m, col if kind != 'sheep' else '4a4038'); h.sk(b, 0); y = k.parts[-1]['P'][:, 1] / KH; k.parts[-1]['G'] = b + np.clip((y - G_ * .9) / (R * .9), 0, 1) * .92
        if not big: k.lathe(x, 0, z + .012, [(lw * 1.0, 0), (lw * .84, hv)], 'velvet', dk, nn, ell=1.15); h.sk(b, 0)
    k.tube([(0, B + R * .52, -Z * .95), (0, B + R * .34, -Z * 1.10), (0, B - R * .2, -Z * 1.16), (0, G_ * .55 if kind in ('horse', 'cow') else B - R * .3, -Z * 1.14)], R * (.20 if kind == 'horse' else (.14 if kind in ('dog', 'wolf', 'sheep') else .09)), 'velvet' if kind == 'horse' else m, c2 if kind == 'horse' else col, 6, r1=R * (.10 if kind == 'horse' else .05)); h.sk(13, 0)
    if c2 == 'saddle': pass
    k.M = k.st.pop()
def saddle(k): k.at(0, 0, 0, 0, KH); h = H(k); h.n = 0; LF(k, [[(.225 * cos(a), 1.29 + .27 * sin(a), z) for a in np.linspace(-.5, PI + .5, 9)] for z in (-.42, 0, .28)], 'velvet', W_, two=True); h.sk(0, 1); k.box(0, 1.53, -.05, .24, .07, .38, 'hide', '5a3422', bev=.03); [k.beam((q * .24, 1.4, .02), (q * .27, .95, .04), .02, None, 'hide', '3a2418', 0) for q in (-1, 1)]; h.sk(0, 0); k.M = k.st.pop()
LIST = [(f'ci{e}_{v}', cit, (e, v)) for e in range(1, 11) for v in range(6)] + [(f'so{e}_{u}', soldier, (e, u)) for e in range(1, 11) for u in ('inf', 'rng', 'cav') if not (u == 'cav' and (e < 2 or e > 7))] + [(f'hat{n}', hatm, (n, 5)) for n in range(1, 6)] + [(f'hat0_{e}', hatm, (0, e)) for e in range(1, 11)] + [(f'tool{i}', tool, (i,)) for i in range(5)] + [(f'q_{n}', quad, a) for n, a in (('horse', ('horse', '6b4630', '2a1c14')), ('horse2', ('horse', 'd8d0c2', 'b8ae9c')), ('horse3', ('horse', '2f2622', '16100c')), ('cow', ('cow', '8a5f42', 'e8dcc8')), ('cow2', ('cow', 'e8e2d6', '3a3030')), ('sheep', ('sheep', 'e6e0d0')), ('goat', ('goat', '8a6a48')), ('deer', ('deer', '9a6a42')), ('dog', ('dog', '7a5638')), ('pig', ('pig', 'd8a08a')), ('camel', ('camel', 'c49a62')), ('elephant', ('elephant', '7a7672')), ('wolf', ('wolf', '6f6a64')), ('boar', ('boar', '4a3a2e')))] + [('q_saddle', saddle, ())]
