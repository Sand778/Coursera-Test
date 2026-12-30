"""Genera personas con morfos: rostro, cuerpo, pelo, barba y vestuario.  MH=<assets de ara3d-data> python human.py ../../art/human [ver.jpg]
Cada pieza es una funcion de los vertices del cuerpo, asi que se evalua otra vez por cada morfo y la ropa siempre encaja."""
import sys, os, json, zlib, numpy as np, mh
from mh import tgt, lr, macro, Proxy, tris, P0, FV, FU, UV
from scipy.sparse import coo_matrix, diags
from scipy.sparse.csgraph import connected_components
from scipy.spatial import cKDTree
B0 = P0 + macro()
# ---------------------------------------------------------------- morfos
def mid(a, b): return (tgt(b) - tgt(a)) / 2
def mlr(a, b): return (lr(b) - lr(a)) / 2
def dm(e, g, a, base=('caucasian', 'male', 'young')): return macro(e, g, a) - macro(*base)
U = 'expression/units/caucasian/'; F_ = ('caucasian', 'female', 'young'); S = {}
S['fem'] = dm(*F_)
for e in ('asian', 'african'): S[e[:4] + '_m'] = dm(e, 'male', 'young'); S[e[:4] + '_f'] = dm(e, 'female', 'young', F_)
for a in ('old', 'child'): S[a + '_m'] = dm('caucasian', 'male', a); S[a + '_f'] = dm('caucasian', 'female', a, F_)
for g in ('male', 'female'):
    for n, m, w in (('fat', 'averagemuscle', 'maxweight'), ('thin', 'averagemuscle', 'minweight'), ('mus', 'maxmuscle', 'averageweight')): S[n + '_' + g[0]] = tgt(f'macrodetails/universal-{g}-young-{m}-{w}')
S['face_w'] = mid('head/head-scale-horiz-decr', 'head/head-scale-horiz-incr')
S['face_l'] = mid('head/head-scale-vert-decr', 'head/head-scale-vert-incr') * .8
S['jaw'] = tgt('head/head-square', .5) - tgt('head/head-invertedtriangular', .4) + mid('chin/chin-width-decr', 'chin/chin-width-incr') * .6
S['chin'] = mid('chin/chin-height-decr', 'chin/chin-height-incr') * .7 + mid('chin/chin-prominent-decr', 'chin/chin-prominent-incr') * .7
S['cheek'] = mlr('cheek/*-cheek-bones-decr', 'cheek/*-cheek-bones-incr') + mlr('cheek/*-cheek-volume-decr', 'cheek/*-cheek-volume-incr') * .5
S['nose_l'] = mid('nose/nose-scale-vert-decr', 'nose/nose-scale-vert-incr') * .8 + mid('nose/nose-scale-depth-decr', 'nose/nose-scale-depth-incr') * .8
S['nose_w'] = mid('nose/nose-scale-horiz-decr', 'nose/nose-scale-horiz-incr') * .8 + mid('nose/nose-nostrils-width-decr', 'nose/nose-nostrils-width-incr') * .6
S['nose_b'] = mid('nose/nose-hump-decr', 'nose/nose-hump-incr') + mid('nose/nose-curve-concave', 'nose/nose-curve-convex') * .7
S['eye_s'] = mlr('eyes/*-eye-scale-decr', 'eyes/*-eye-scale-incr') * .8
S['eye_d'] = mlr('eyes/*-eye-trans-in', 'eyes/*-eye-trans-out') * .7
S['eye_t'] = mlr('eyes/*-eye-corner2-down', 'eyes/*-eye-corner2-up') * .8
S['brow_h'] = mid('eyebrows/eyebrows-trans-down', 'eyebrows/eyebrows-trans-up') * .8
S['brow_a'] = mid('eyebrows/eyebrows-angle-down', 'eyebrows/eyebrows-angle-up') * .9
S['brow_t'] = mid('eyebrows/eyebrows-trans-backward', 'eyebrows/eyebrows-trans-forward') * .8
S['lip'] = mid('mouth/mouth-upperlip-volume-decr', 'mouth/mouth-upperlip-volume-incr') * .7 + mid('mouth/mouth-lowerlip-volume-decr', 'mouth/mouth-lowerlip-volume-incr') * .7 + mid('mouth/mouth-scale-vert-decr', 'mouth/mouth-scale-vert-incr') * .5
S['mouth_w'] = mid('mouth/mouth-scale-horiz-decr', 'mouth/mouth-scale-horiz-incr') * .8
S['ear'] = mlr('ears/*-ear-scale-decr', 'ears/*-ear-scale-incr') * .7 + mlr('ears/*-ear-wing-decr', 'ears/*-ear-wing-incr') * .6
S['smile'] = tgt(U + 'mouth-corner-puller', .75) + (tgt(U + 'eye-left-slit') + tgt(U + 'eye-right-slit')) * .25
S['stern'] = (tgt(U + 'eyebrows-left-down') + tgt(U + 'eyebrows-right-down')) * .8 + tgt(U + 'mouth-compression', .35)
S['sad'] = (tgt(U + 'eyebrows-left-inner-up') + tgt(U + 'eyebrows-right-inner-up')) * .8 + tgt(U + 'mouth-depression', .45)
S['shut'] = tgt(U + 'eye-left-closure') + tgt(U + 'eye-right-closure')
SN = list(S); BODY = [n for n in SN if n[:3] in ('fem', 'asi', 'afr', 'old', 'chi', 'fat', 'thi', 'mus')]
# ---------------------------------------------------------------- pose: brazos abajo, codos algo doblados
BN = {b['name']: i for i, b in enumerate(mh.bm['bones'])}; J = {k: np.array(v) for k, v in mh.bm['joints'].items()}
def rot(ax, d): ax = np.array(ax, float); ax /= np.linalg.norm(ax); d = np.radians(d); K = np.array([[0, -ax[2], ax[1]], [ax[2], 0, -ax[0]], [-ax[1], ax[0], 0]]); return np.eye(3) + np.sin(d) * K + (1 - np.cos(d)) * K @ K
ROT = {}
for s, q in (('L', 1), ('R', -1)):
    ROT['clavicle.' + s] = rot([0, 0, 1], -4 * q); ROT['upperarm01.' + s] = rot([0, 0, 1], -24 * q) @ rot([1, 0, 0], 6); ROT['lowerarm01.' + s] = rot([1, 0, 0], 6) @ rot([0, 0, 1], -6 * q); ROT['upperleg01.' + s] = rot([0, 0, 1], -6 * q)
_o = mh.B['wOff'].astype(int); _vi = np.repeat(np.arange(len(P0)), np.diff(_o)); _wb = mh.B['wBone'].astype(int); _wv = mh.B['wVal'].astype(float); PAR = [BN.get(b['parent'], -1) for b in mh.bm['bones']]
def pose(V):
    G = {}
    def g(i):
        if i in G: return G[i]
        b = mh.bm['bones'][i]; R, t = (np.eye(3), np.zeros(3)) if PAR[i] < 0 else g(PAR[i]); r = ROT.get(b['name'])
        if r is not None: c = V[J[b['head']]].mean(0); t = R @ (c - r @ c) + t; R = R @ r
        G[i] = (R, t); return G[i]
    RR = np.stack([g(i)[0] for i in range(len(PAR))]); TT = np.stack([g(i)[1] for i in range(len(PAR))]); o = np.zeros_like(V); np.add.at(o, _vi, (np.einsum('nij,nj->ni', RR[_wb], V[_vi]) + TT[_wb]) * _wv[:, None])
    w = np.bincount(_vi, _wv, len(V)); m = w > .01; o[m] /= w[m, None]; o[~m] = V[~m]; o[:, 1] -= V[np.unique(FV), 1].min(); return o
UN = np.unique(FV); BV = pose(B0); VS = [BV] + [pose(B0 + S[n]) for n in SN]
print('altura', BV[UN].max(0), 'morfos', len(SN))
# ---------------------------------------------------------------- zonas del cuerpo (en la pose de origen)
dom = np.zeros(len(P0), int); _best = np.zeros(len(P0)); 
for i in range(len(_vi)):
    if _wv[i] > _best[_vi[i]]: _best[_vi[i]] = _wv[i]; dom[_vi[i]] = _wb[i]
DN = np.array([b['name'] for b in mh.bm['bones']])[dom]; bn = lambda *k: np.array([any(n.startswith(q) for q in k) for n in DN])
jt = lambda n, V=B0: V[J[n]].mean(0)
SIDE = np.sign(B0[:, 0]); SIDE[SIDE == 0] = 1; ab = B0 * np.array([1, 1, 1.]); ab[:, 0] = np.abs(ab[:, 0])
def along(pts, v):
    L = 0; best = np.full(len(v), 1e9); t = np.zeros(len(v))
    for a, b in zip(pts, pts[1:]):
        d = b - a; l = np.linalg.norm(d); k = np.clip(((v - a) @ d) / l ** 2, -1 if L == 0 else 0, 1); q = np.linalg.norm(v - a - k[:, None] * d, axis=1); m = q < best; best[m] = q[m]; t[m] = L + k[m] * l; L += l
    return t / L
ARM = bn('upperarm', 'lowerarm', 'wrist', 'metacarpal', 'finger'); LEG = bn('upperleg', 'lowerleg', 'foot', 'toe'); HAND = bn('wrist', 'metacarpal', 'finger'); FOOT = bn('foot', 'toe'); HEAD = bn('head', 'jaw', 'neck', 'levator', 'oculi', 'orbicularis', 'oris', 'risorius', 'special', 'temporalis', 'tongue', 'eye'); TORSO = ~(ARM | LEG | HEAD)
tA = np.where(ARM, along([jt('upperarm01.L____head'), jt('lowerarm01.L____head'), jt('wrist.L____head')], ab), 0); yb = B0[:, 1] - B0[UN, 1].min()
NC = jt('neck01____head') + np.array([0, .05, .25]); nd = np.linalg.norm((B0 - NC) * np.array([1, 1.0, .85]), axis=1)
E = np.concatenate([FV[:, [0, 1]], FV[:, [1, 2]], FV[:, [2, 3]], FV[:, [3, 0]]]); isl = connected_components(coo_matrix((np.ones(3 * len(FU)), (FU[:, :3].ravel(), FU[:, 1:].ravel())), (len(UV), len(UV))))[1][FU[:, 0]]
HI = isl[np.argmax(B0[FV][:, :, 1].max(1))]; print('isla cabeza', (isl == HI).sum())
# ---------------------------------------------------------------- piezas
class Item:
    """pts(V)->puntos; F: triangulos sobre puntos; uv por punto (o por esquina con Fu); uv2=(capa, tinte); col=color+oclusion"""
    def __init__(s, name, kind, pts, F, uv=None, Fu=None, uv2=(0, 0), col=(1, 1, 1, 1), tex='', shapes=None, nrm=None, two=False):
        s.name, s.kind, s.pts, s.F, s.tex, s.nrm, s.two = name, kind, pts, np.asarray(F, int), tex, nrm, two; s.shapes = SN if shapes is None else shapes; n = len(pts(BV)); s.uv = np.zeros((n, 2)) if uv is None else np.asarray(uv, float); s.Fu = s.F if Fu is None else np.asarray(Fu, int)
        s.uv2 = np.broadcast_to(np.asarray(uv2, float), (n, 2)); s.col = np.broadcast_to(np.asarray(col, float), (n, 4))
def normals(P, F):
    g = np.cross(P[F[:, 1]] - P[F[:, 0]], P[F[:, 2]] - P[F[:, 0]]); n = np.zeros_like(P)
    for c in range(3): np.add.at(n, F[:, c], g)
    return n / (np.linalg.norm(n, axis=1)[:, None] + 1e-12)
def join(name, kind, L, **k):
    ns = [len(i.uv2) for i in L]; o = np.cumsum([0] + ns); return Item(name, kind, lambda V: np.concatenate([i.pts(V) for i in L]), np.concatenate([i.F + q for i, q in zip(L, o)]), np.concatenate([i.uv for i in L]), None, np.concatenate([i.uv2 for i in L]), np.concatenate([i.col for i in L]), nrm=(lambda P, F: np.concatenate([(i.nrm or normals)(P[a:b], i.F) for i, a, b in zip(L, o, o[1:])])), **k)
def grid(n, m, wrap):   # n filas, m columnas
    q = []; 
    for i in range(n - 1):
        for j in range(m if wrap else m - 1): a = i * m + j; b = i * m + (j + 1) % m; q.append((a, b, b + m, a + m))
    return tris(np.array(q))
def skin(name, m, shapes=None, fm=True):
    f = m[FV].all(1) & fm; v = np.unique(FV[f]); ix = np.full(len(P0), -1); ix[v] = np.arange(len(v)); k = np.where(isl[f] == HI)[0]; F = tris(ix[FV[f]]); Fu = tris(FU[f]); c = np.zeros((len(v), 4)); c[:, 3] = CROWN[v]; c[:, 0] = SCALP[v]; c[:, 1] = BEARD[v]; c[:, 2] = TEXW[v]
    return Item(name, 0, lambda V: V[v], F, UV, Fu, (0, 0), c, shapes=shapes)
def proxy(name, kind, f, keep=None, **k):
    p = Proxy(f); F, u = p.F, p.U
    if keep is not None: q = keep(p.fit(B0))[F].all(1); F, u = F[q], u[q]
    return Item(name, kind, lambda V: p.fit(V), tris(F), p.uv, tris(u), **k)
def lapl(f):
    v = np.unique(f); ix = np.full(len(P0), -1); ix[v] = np.arange(len(v)); q = ix[f]; e = np.concatenate([q[:, [0, 1]], q[:, [1, 2]], q[:, [2, 3]], q[:, [3, 0]]]); e = np.unique(np.sort(e, 1), axis=0); A = coo_matrix((np.ones(2 * len(e)), (np.r_[e[:, 0], e[:, 1]], np.r_[e[:, 1], e[:, 0]])), (len(v), len(v))).tocsr(); return v, q, diags(1 / np.asarray(A.sum(1)).ravel()) @ A, e
def loops(q, n):
    c = {}
    for f in q:
        for a, b in zip(f, np.roll(f, -1)):
            if a != b: c[(a, b)] = 1
    nx = {a: b for a, b in c if (b, a) not in c}; L = []
    while nx:
        a = s = next(iter(nx)); l = []
        while a in nx: l.append(a); a = nx.pop(a)
        if len(l) > 5: L.append(l)
    return L
def shell(m, off, sm=14, edge=8, layer=0, slot=0, col=(1, 1, 1), trims=None, ao=1.0):
    """Tela a partir de la piel: caras cuyos vertices cumplen m, alisadas y separadas 'off' (numero o array por vertice)"""
    f = FV[m[FV].all(1) & (isl != HI) if not (m & HEAD).any() else m[FV].all(1)]; v, q, W, e = lapl(f); o = np.broadcast_to(np.asarray(off, float), (len(P0),))[v]; T = tris(q); L = loops(q, len(v)); bd = np.zeros(len(v), bool)
    for l in L: bd[l] = True
    def pts(V):
        a = V[v]; b = a.copy(); 
        for _ in range(sm): b = np.where(bd[:, None], b, .4 * b + .6 * (W @ b))
        for l in L:
            c = b[l]
            for _ in range(edge * 6): c = .5 * c + .25 * (np.roll(c, 1, 0) + np.roll(c, -1, 0))
            b[l] = c
        n = normals(b, T)
        for _ in range(3): n = n + W @ n; n /= np.linalg.norm(n, axis=1)[:, None] + 1e-9
        d = np.maximum(((a - b) * n).sum(1), 0)
        for _ in range(2): d = np.maximum(d, (W @ d) * 1.05)
        for _ in range(3): d = .5 * d + .5 * (W @ d)
        r = b + n * (o + d)[:, None]
        for l in L:
            c = r[l]
            for _ in range(edge * 5): c = .5 * c + .25 * (np.roll(c, 1, 0) + np.roll(c, -1, 0))
            k = c - r[l]; r[l] = c; e = np.zeros_like(r); e[l] = k; e = (W @ e) * 1.6; e[bd] = 0; r = r + e
        return r
    it = [Item('', 3, pts, T, None, None, (layer, slot), (*col, ao))]
    if trims:
        r, tl, ts, tc = trims
        for l in L: it.append(tube(lambda V, l=l: pts(V)[l], r, tl, ts, tc))
    return it
def tube(path, r, layer=34, slot=0, col=(1, 1, 1), closed=True, n=6, flat=1.0):
    P = path(BV); m = len(P); a = np.arange(n) / n * 2 * np.pi; rr = np.broadcast_to(np.asarray(r, float), (m,))
    def pts(V):
        c = path(V); t = np.roll(c, -1, 0) - np.roll(c, 1, 0)
        if not closed: t[0] = c[1] - c[0]; t[-1] = c[-1] - c[-2]
        t /= np.linalg.norm(t, axis=1)[:, None] + 1e-9; g = c - c.mean(0); u = g - (g * t).sum(1)[:, None] * t; u /= np.linalg.norm(u, axis=1)[:, None] + 1e-9; w = np.cross(t, u)
        return (c[:, None] + rr[:, None, None] * (np.cos(a)[None, :, None] * u[:, None] * flat + np.sin(a)[None, :, None] * w[:, None])).reshape(-1, 3)
    i, j = np.meshgrid(np.arange(m if closed else m - 1), np.arange(n), indexing='ij'); A = (i * n + j).ravel(); B = (((i + 1) % m) * n + j).ravel(); C = (((i + 1) % m) * n + (j + 1) % n).ravel(); D = (i * n + (j + 1) % n).ravel(); F = tris(np.stack([A, D, C, B], 1)); F = orient(pts(BV), F, np.repeat(P, n, 0)); return Item('', 3, pts, F, None, None, (layer, slot), (*col, 1))
def orient(P, F, C):
    g = np.cross(P[F[:, 1]] - P[F[:, 0]], P[F[:, 2]] - P[F[:, 0]]); s = (g * (P[F].mean(1) - C[F].mean(1))).sum(); return F if s > 0 else F[:, ::-1]
def hull(p, th, pw=1.0):
    """radio de la envolvente convexa de puntos 2D en los angulos th"""
    ph = np.linspace(-np.pi, np.pi, 96, endpoint=False); h = (p[:, 0:1] * np.cos(ph) + p[:, 1:2] * np.sin(ph)).max(0); d = th[:, None] - ph[None]; c = np.cos(d); r = np.where(c > .12, h[None] / np.maximum(c, .12), 1e9); return r.min(1)
def cen(V, m): p = V[m]; return np.array([0, 0, (p[:, 2].min() + p[:, 2].max()) / 2])
def drape(m, th0, th1, top, bot, off, folds=0., rows=22, cols=64, layer=0, slot=0, col=(1, 1, 1), flare=0., k=9, seed=1, wrap=False, base=None, mono=True, nx=0.):
    """tela que cuelga: por filas entre top(th) y bot(th), pegada a la envolvente del cuerpo m"""
    ms = np.where(m)[0]; th = np.linspace(th0, th1, cols, endpoint=not wrap); rn = np.random.default_rng(seed); fz = sum(np.sin(th * (k + i * 3 + rn.integers(0, 3)) + rn.uniform(0, 6)) * (.6 ** i) for i in range(3)); T = np.array([top(t) for t in th]); Bt = np.array([bot(t) for t in th]); s = np.linspace(0, 1, rows)
    def pts(V):
        z = V[base if base is not None else ms]; hsc = V[UN, 1].max() / BV[UN, 1].max(); v = V[ms]; c = cen(V, ms); ys = np.linspace(v[:, 1].min(), v[:, 1].max(), 44); R = np.zeros((44, cols)); 
        for i, y in enumerate(ys): w = np.abs(v[:, 1] - y) < .32 * hsc; R[i] = hull(v[w][:, [0, 2]] - c[[0, 2]], th) if w.sum() > 3 else (R[i - 1] if i else 1)
        if mono: R = np.maximum.accumulate(R[::-1], 0)[::-1] if flare >= 0 else R
        for _ in range(3): R[1:-1] = (R[:-2] + R[2:] + 2 * R[1:-1]) / 4
        o = np.zeros((rows, cols, 3))
        for i in range(rows):
            y = (T + (Bt - T) * s[i]) * hsc; q = np.clip((y - ys[0]) / (ys[1] - ys[0]), 0, 42.99); a = q.astype(int); fr = q - a; r = R[a, np.arange(cols)] * (1 - fr) + R[a + 1, np.arange(cols)] * fr; r = r + off * hsc + (flare * s[i] + folds * fz * min(1, s[i] * 1.6 + .12)) * hsc
            o[i] = np.stack([c[0] + nx + r * np.cos(th), y, c[2] + r * np.sin(th)], 1)
        return o.reshape(-1, 3)
    F = grid(rows, cols, wrap); F = orient(pts(BV), F, np.repeat(np.array([[0, 0, 0]]), rows * cols, 0) + pts(BV) * np.array([0, 1, 0])); return Item('', 3, pts, F, None, None, (layer, slot), (*col, 1), two=True)
def ring(m, c0, nm, off, n=64, sm=3, on=None):
    """bucle cerrado alrededor de la zona m, en el plano que pasa por c0(V) con normal nm; th=pi/2 es el frente"""
    ms = np.where(m)[0]; nm = np.array(nm, float); nm /= np.linalg.norm(nm); a = np.cross(nm, [0, 0, 1.]); a /= np.linalg.norm(a); a *= np.sign(a[0]); b = np.cross(a, nm); b *= np.sign(b[2]); th = np.arange(n) / n * 2 * np.pi
    def f(V):
        c = c0(V); d = (V[ms] if on is None else np.concatenate([V[ms]] + [i.pts(V) for i in on])) - c; d = d[np.linalg.norm(d, axis=1) < 3.2]; w = np.abs(d @ nm) < .16; r = hull(np.stack([d[w] @ a, d[w] @ b], 1), th)
        for _ in range(sm): r = (np.roll(r, 1) + np.roll(r, -1) + 2 * r) / 4
        return c + (r + off)[:, None] * (np.cos(th)[:, None] * a + np.sin(th)[:, None] * b)
    return f
def balls(path, idx, r, layer=34, slot=0, col=(1, 1, 1), out=.0, sq=(1, 1, 1)):
    n, m = 7, 10; ph = np.linspace(0, np.pi, n); a = np.arange(m) / m * 2 * np.pi; s = np.stack([np.outer(np.sin(ph), np.cos(a)), np.outer(np.cos(ph), np.ones(m)), np.outer(np.sin(ph), np.sin(a))], 2).reshape(-1, 3) * np.array(sq); idx = np.asarray(idx); rr = np.broadcast_to(np.asarray(r, float), (len(idx),)); F = grid(n, m, True); F = orient(s, F, s * 0)
    def pts(V): c = path(V); g = c - c.mean(0); g /= np.linalg.norm(g, axis=1)[:, None]; return (c[idx][:, None] + g[idx][:, None] * out + s[None] * rr[:, None, None]).reshape(-1, 3)
    return Item('', 3, pts, np.concatenate([F + i * n * m for i in range(len(idx))]), None, None, (layer, slot), (*col, 1))
# ---------------------------------------------------------------- pelo propio: mechones clavados en la piel
STR = None
def cards(m, N, length, width, dirf, seg=4, seed=3, slot=0, curl=.0, lift=.02, lay=None, src=None, droop=.0, pw=1.0, puff=.6):
    """N mechones en las caras de m. dirf(p,n)->direccion. src: Item de tela en vez de piel"""
    rn = np.random.default_rng(seed)
    if src is None: q = FV[(m[FV].all(1))]; T = tris(q); get = lambda V: V
    else: T = src.F if m is None else src.F[m(src.pts(BV))[src.F].all(1)]; get = src.pts
    P = get(BV); ar = np.linalg.norm(np.cross(P[T[:, 1]] - P[T[:, 0]], P[T[:, 2]] - P[T[:, 0]]), axis=1); t = T[rn.choice(len(T), N, p=ar / ar.sum())]; b = rn.random((N, 2)); b = np.where((b.sum(1) > 1)[:, None], 1 - b, b); b = np.c_[1 - b.sum(1), b]; nn = normals(P, T); p0 = (P[t] * b[..., None]).sum(1); n0 = (nn[t] * b[..., None]).sum(1); n0 /= np.linalg.norm(n0, axis=1)[:, None]
    L = length(p0, rn) if callable(length) else length * rn.uniform(.7, 1.2, N); d = dirf(p0, n0, rn); d /= np.linalg.norm(d, axis=1)[:, None]; side = np.cross(n0, d); side /= np.linalg.norm(side, axis=1)[:, None] + 1e-9; ro = rn.uniform(-.7, .7, N)[:, None]; side = side * np.cos(ro) + n0 * np.sin(ro); w = width * rn.uniform(.7, 1.25, N); s = np.linspace(0, 1, seg + 1); cu = rn.uniform(-1, 1, N) * curl; ph = rn.uniform(0, 6, N)
    O = np.zeros((N, seg + 1, 2, 3)); c = np.zeros((N, 3)); dd = d.copy()
    for i, k in enumerate(s):
        if i: dd = dd + np.array([0, -droop, 0]) / seg; dd /= np.linalg.norm(dd, axis=1)[:, None]; c = c + dd * (L / seg)[:, None] + side * (np.sin(ph + k * 5) * cu * L / seg)[:, None]
        ww = (w * (1 - .55 * k ** 2) / 2)[:, None]; O[:, i, 0] = c - side * ww + n0 * lift; O[:, i, 1] = c + side * ww + n0 * lift
    O = O.reshape(N, -1, 3); at = rn.integers(0, 4, N); uv = np.zeros((N, seg + 1, 2, 2)); uv[:, :, 0, 0] = at[:, None] / 4 + .01; uv[:, :, 1, 0] = at[:, None] / 4 + .24; uv[..., 1] = 1 - s[None, :, None]; M = 2 * (seg + 1); f = []
    for i in range(seg): f += [(2 * i, 2 * i + 1, 2 * i + 3), (2 * i, 2 * i + 3, 2 * i + 2)]
    F = (np.array(f)[None] + (np.arange(N) * M)[:, None, None]).reshape(-1, 3); sc0 = np.linalg.norm(BV[J['head____tail']].mean(0) - BV[J['head____head']].mean(0))
    def pts(V): Q = get(V); r = (Q[t] * b[..., None]).sum(1); k = np.linalg.norm(V[J['head____tail']].mean(0) - V[J['head____head']].mean(0)) / sc0; return (r[:, None] + O * k).reshape(-1, 3)
    def nrm(P, F_): g = normals(P, F_).reshape(N, M, 3); g = g * np.sign((g * n0[:, None]).sum(2, keepdims=True) + 1e-9); q = g * (1 - puff) + n0[:, None] * puff; return (q / (np.linalg.norm(q, axis=2)[..., None] + 1e-9)).reshape(-1, 3)
    cl = np.ones((N, M, 4)); sh = rn.uniform(.84, 1.10, N); cl[..., :3] = sh[:, None, None]; cl[..., 3] = np.repeat(.45 + .55 * s, 2)[None]; return Item('', 1, pts, F, uv.reshape(-1, 2), None, (0, slot), cl.reshape(-1, 4), nrm=nrm, two=True, tex='strand')
# ---------------------------------------------------------------- mascaras de cabeza
jo = lambda n: B0[J[n]].mean(0)
mou = jo('oris05____tail'); chin = jo('jaw____tail'); eyeL = jo('eye.L____head'); LIP = (np.abs(tgt('mouth/mouth-upperlip-volume-incr')) + np.abs(tgt('mouth/mouth-lowerlip-volume-incr'))).max(1) > .012; EAR = np.abs(lr('ears/*-ear-scale-incr')).max(1) > .004; NOS = np.abs(tgt('nose/nose-scale-horiz-incr')).max(1) > .012
top = B0[UN, 1].max(); earz = B0[EAR & HEAD][:, 2].mean(); eary = B0[EAR & HEAD][:, 1].mean(); print('boca', mou, 'menton', chin, 'ojo', eyeL, 'oreja', eary, earz, 'tope', top)
ssm = lambda a, b, x: (lambda t: t * t * (3 - 2 * t))(np.clip((x - a) / (b - a), 0, 1))
_h = Proxy('hair_short04'); hk = cKDTree(_h.fit(B0)[np.unique(_h.F)]); SCALP = np.zeros(len(P0)); hd = np.where(HEAD & ~EAR)[0]; hd = hd[np.isin(hd, UN)]; SCALP[hd] = 1 - ssm(.03, .12, hk.query(B0[hd])[0]); _W = coo_matrix((np.ones(len(E) * 2), (np.r_[E[:, 0], E[:, 1]], np.r_[E[:, 1], E[:, 0]])), (len(P0),) * 2).tocsr(); _W = diags(1 / np.maximum(1, np.asarray(_W.sum(1)).ravel())) @ _W
for _ in range(3): SCALP = np.where(HEAD & ~EAR, .4 * SCALP + .6 * (_W @ SCALP), SCALP)
x, y, z = B0.T; ax = np.abs(x); fr = ssm(earz + .1, mou[2] - .1, z)      # 0 junto a la oreja, 1 en la boca
hi = (eary - .02) * (1 - fr) + (mou[1] - .02) * fr; hi = np.where(fr > .82, mou[1] + .30, hi); lo = chin[1] - .22 + (1 - fr) * .42
BEARD = ssm(-.05, .06, hi - y) * ssm(-.05, .12, y - lo) * ssm(earz + .02, earz + .16, z) * HEAD * ~EAR * ~NOS; BEARD = np.where(LIP, 0, BEARD); BEARD[~np.isin(np.arange(len(P0)), UN)] = 0
MOUST = BEARD * (y > mou[1] - .02) * (ax < .36) * (z > mou[2] - .32); GOAT = BEARD * (ax < .33) * (z > mou[2] - .5) * (y < mou[1] + .02); SIDEB = BEARD * (ax > .52)
hv = np.unique(FV[isl == HI]); TEXW = np.zeros(len(P0)); TEXW[hv] = ssm(chin[1] - .62, chin[1] - .28, y[hv])
CROWN = ssm(top - .72, top - .40, y)
print('barba', (BEARD > .5).sum(), 'bigote', (MOUST > .5).sum(), 'perilla', (GOAT > .5).sum(), 'cuero', (SCALP > .5).sum())
# ---------------------------------------------------------------- vestuario
LIN, VEL, HIDE, GOLD, BRZ, HULL, NEON, STEEL, PLAIN = 49, 50, 18, 34, 35, 43, 47, 31, 0
_a = np.ones(len(P0), bool); isU = np.isin(np.arange(len(P0)), UN); yy = BV[:, 1]; WAIST, HIP, KNEE = 10.1, 9.0, 4.9
NA = BV[J['head____head']].mean(0) - BV[J['neck01____head']].mean(0); NL = np.linalg.norm(NA); NK = (BV - BV[J['neck01____head']].mean(0)) @ (NA / NL)
def body(sl, neck, low=9.2):
    n = (nd > neck) if neck > .9 else (~HEAD | ((NK < .62 - neck * .4) & (yy < 15.1)))
    return isU & ~LEG & ((ARM & (tA < sl)) | TORSO | (HEAD & (yy < 15.6))) & n & (yy > low) | (LEG & isU & (yy > low))
def legs(a, b): return isU & (LEG | (TORSO & (yy < 10.2))) & (yy > a) & (yy < b)
neckc = lambda V: V[J['clavicle.L____head']].mean(0) * np.array([0, 1, 1]) + np.array([0, .28, .05]) * (V[UN, 1].max() / 17.48)
def neckring(off, dy=0., tilt=.5, m=None, **k): return ring((TORSO | HEAD) & isU if m is None else m, lambda V: neckc(V) + np.array([0, dy, 0]) * (V[UN, 1].max() / 17.48), (0, 1, tilt), off, **k)
def waist(y, off, **k): return ring(isU & ~ARM, lambda V: np.array([0, y * V[UN, 1].max() / 17.48, 0]) + cen(V, isU & TORSO & (yy > 9.5) & (yy < 11)), (0, 1, .04), off, n=56, **k)
def skirt(y1, y0=10.3, off=.10, fl=.35, fo=.10, layer=LIN, slot=1, col=(1, 1, 1), k=9, seed=1, hem=None):
    L = [drape(isU & ~ARM & (yy < 11.4), -np.pi, np.pi, lambda t: y0, lambda t: y1, off, fo, 20, 88, layer, slot, col, fl, k, seed, True)]
    if hem: L.append(hemtube(L[0], 20, 88, *hem))
    return L
def hemtube(d, rows, cols, r, layer, slot=0, col=(1, 1, 1)): return tube(lambda V: d.pts(V)[(rows - 1) * cols:], r, layer, slot, col)
def belt(y, off, h=.13, layer=HIDE, slot=0, col=(.55, .45, .4), buckle=GOLD):
    p = waist(y, off); L = [tube(p, h, layer, slot, col, flat=.35)]
    if buckle: L.append(balls(p, [14], .19, buckle, sq=(1, .9, .3), out=.03))
    return L
def boots(top, off=.13, layer=HIDE, col=(.6, .5, .45), sm=70): f = isU & LEG & (yy < top); return shell(f, np.where(FOOT, off + .06, off), sm, 8, layer, 0, col, (.05, layer, 0, col))
def fur(src, m, N, L, col, w=.085, dn=1.0, slot=0, seed=5):
    c = cards(m, int(N * 1.7), L, w, lambda p, n, r: n * .55 + np.array([0, -dn, 0]) + r.normal(0, .35, p.shape), 3, seed, slot, .5, .0, src=src, droop=.3); c.col = c.col * np.array([*col, 1]); return c
def cloak(slot=2, layer=VEL, y1=1.2, seed=2, col=(1, 1, 1), off=.30, a=1.22, trim=None):
    m = isU & (yy < 14.9); L = [drape(m, -np.pi / 2 - a, -np.pi / 2 + a, lambda t: 14.75 - .5 * abs(np.cos(t)) ** 2, lambda t: y1, off, .16, 34, 72, layer, slot, col, .55, 11, seed)]
    if trim: d = L[0]; L += [tube(lambda V, i=i: d.pts(V).reshape(34, 72, 3)[:, i], .07, *trim, closed=False) for i in (0, 71)]
    return L
BONE = (1.5, 1.42, 1.2); WHITE = (1.6, 1.7, 1.9)
def necklace(off, dy, step, r, layer, slot=0, col=(1, 1, 1), n=96, sq=(1, 1, 1), tilt=.55, on=None): p = neckring(off, dy, tilt, n=n, on=on); return balls(p, np.arange(0, n, step), r, layer, slot, col, sq=sq)
def medal(off, dy, r, layer=GOLD, slot=0, col=(1, 1, 1), tilt=.55, sq=(1, 1, .35), on=None): return balls(neckring(off, dy, tilt, on=on), [16], r, layer, slot, col, sq=sq)
OUT = {}
def outfit(n, own=(), prox=(), furs=(), arm='arm', leg='leg'): OUT[n] = dict(own=own, prox=prox, furs=furs, arm=arm, leg=leg)
def pelt(fem):
    b = shell(body(.34, 1.30), .12, 16, 8, HIDE, 0, (.95, .85, .75), (.07, HIDE, 0, (.7, .6, .5))); m = shell(body(.26, 1.18, 13.1), .26, 18, 8, HIDE, 0, (.7, .58, .5)); sk = skirt(5.6 if not fem else 3.9, 10.4, .14, .25, .09, HIDE, 0, (.95, .85, .75))
    return b + m[:1] + sk + belt(10.2, .17, .10) + [necklace(.12, -.25, 4, .085, PLAIN, 0, BONE, sq=(.7, 1.5, .7), on=[m[0]]), medal(.16, -.42, .13, PLAIN, 0, BONE, sq=(.6, 1.8, .5), on=[m[0]])] + boots(3.2, .2, HIDE, (.75, .62, .52)), [fur(m[0], None, 1500, .42, (.62, .47, .36)), fur(sk[0], lambda P: P[:, 1] < (6.1 if not fem else 4.4), 420, .4, (.62, .47, .36)), fur(None, isU & LEG & (yy > 2.7) & (yy < 3.4), 200, .35, (.62, .47, .36))]
def robe(sl, neck, y1, layer=LIN, slot=1, tr=(.075, GOLD, 0, (1, 1, 1)), bl=10.1, col=(1, 1, 1), off=.12, fl=.45, fo=.12, wide=0., seed=1, hem=True, k=9):
    o = np.full(len(P0), off) + np.where(ARM, wide * np.clip(tA - .35, 0, 1) ** 1.3, 0); b = shell(body(sl, neck, 9.6), o, 16, 8, layer, slot, col, tr); return b + skirt(y1, 10.5, off + .03, fl, fo, layer, slot, col, k, seed, tr if hem else None) + (belt(bl, off + .06) if bl else [])
SAND = shell(isU & FOOT & (yy < .62), .07, 30, 6, HIDE, 0, (.6, .5, .4))
TUN = proxy('', 2, 'outfit_wdg_mycenaean_tunic')
for g in 'mf':
    f = g == 'f'; b, fu = pelt(f); outfit('w1' + g, b, furs=fu, leg='knee')
    outfit('w2' + g, belt(10.3, .32, .11, layer=GOLD, buckle=None) + [necklace(.05, -.05 - i * .17, 2, .075, (GOLD, NEON - 47, GOLD, 0)[i], (0, 1, 0, 2)[i], tilt=.6, on=[TUN]) for i in range(4)] + SAND, [('outfit_wdg_mycenaean_tunic', 'tunic', 1)])
    r3 = robe(.93, 1.22, 1.2 if f else 4.6, slot=1); R3 = r3[0]
    outfit('w3' + g, r3 + cloak(2, LIN, 2.0, trim=(GOLD,)) + [tube(neckring(.10, .34, .42), .085, GOLD), balls(neckring(.12, .34, .42), [14, 18], .14, GOLD), balls(neckring(.10, -.50, .5, on=[R3]), [5, 27], .20, BRZ, sq=(1, 1, .5), out=.05)] + (SAND if f else boots(3.4)))
    toga = drape(isU & ~(ARM & (SIDE < 0)) & (yy < 14.7), -2.6, 2.75, lambda t: 11.3 + 3.45 * ssm(-.75, .80, np.cos(t)), lambda t: 2.6 - .6 * np.sin(t), .36, .17, 34, 110, LIN, 2, (1, 1, 1), .3, 13, 4)
    outfit('w4' + g, [toga, tube(lambda V: toga.pts(V)[:110], .10, LIN, 2, closed=False), tube(lambda V: toga.pts(V)[-110:], .07, GOLD, closed=False), balls(neckring(.12, -.30, .5, on=[toga]), [5], .22, GOLD, sq=(1, 1, .5), out=.06)] + SAND, [('outfit_wdg_mycenaean_tunic', 'tunic', 0)])
    r5 = robe(.97, 1.12, .9 if f else 2.6, VEL, 1, (.085, GOLD, 0, (1, 1, 1)), off=.13, wide=.55, k=12); R5 = [r5[0]]
    outfit('w5' + g, r5 + [necklace(.06, -.42, 2, .075, GOLD, n=72, on=R5), medal(.08, -.64, .26, on=R5), medal(.16, -.64, .11, PLAIN, 0, (1.4, .1, .12), on=R5)] + (boots(1.4, .12, HIDE, (.4, .3, .28)) if f else boots(3.4)), arm='hand', leg='none')
    def mkruff(w, dy=0.42):
        n = 384; p = neckring(.10, dy, .28, n=n); a = np.arange(n) / n * 2 * np.pi
        def pts(V): c = p(V); q = c - c.mean(0); u = q / np.linalg.norm(q, axis=1)[:, None]; r = [c + u * (w * k) + np.array([0, 1, 0]) * (np.sin(a * 26) * (.02 + .11 * k ** .7) + h - .10 * k)[:, None] + np.cross([0, 1, 0], u) * (np.sin(a * 52) * .035 * k)[:, None] for k, h in ((0, 0), (.2, .02), (.45, .04), (.7, .04), (.9, .02), (1, .0))]; return np.concatenate(r)
        F = grid(6, n, True); F = F if normals(pts(BV), F)[:, 1].mean() > 0 else F[:, ::-1]; return Item('', 3, pts, F, None, None, (LIN, 0), (*WHITE, 1), two=True)
    dbl = shell(body(.97, .80, 9.3), np.where(ARM, .13 + .28 * np.exp(-((tA - .18) / .16) ** 2), .15), 16, 8, VEL, 1, (.62, .62, .62), (.06, GOLD, 0, (1, 1, 1)))
    outfit('w6' + g, dbl + [mkruff(.80 if f else .66)] + belt(10.0, .24, .09) + [necklace(.06, -.65, 2, .075, GOLD, n=80, on=[dbl[0]]), medal(.08, -.95, .24, on=[dbl[0]])] + (skirt(.5, 10.2, .2, 1.5, .22, VEL, 1, (.62, .62, .62), 14, hem=(.07, GOLD)) if f else shell(legs(5.2, 10.4), np.where(yy > 5.8, .42, .16), 16, 8, VEL, 2, (.8, .8, .8), (.08, GOLD, 0, (1, 1, 1))) + shell(isU & LEG & (yy > 1.2) & (yy < 5.8), .05, 10, 4, LIN, 0, WHITE) + boots(1.5, .12, HIDE, (.3, .28, .27))), arm='hand', leg='none')
    if f: outfit('w7f', robe(.97, .84, .5, VEL, 1, (.05, LIN, 0, WHITE), 10.4, (.8, .8, .8), .10, 1.3, .16, k=16) + [mkruff(.24, .52), balls(neckring(.20, .10, .28), [16], .17, GOLD, sq=(1, 1.2, .5)), balls(neckring(.27, .10, .28), [16], .09, 0, 2)], arm='hand', leg='none')
    else: outfit('w7m', boots(1.3, .10, HIDE, (.22, .2, .2)), [('outfit_toigo_suit_with_jacket_and_bowtie', 'bowtie', 0)], arm='hand', leg='none')
    outfit('w8' + g, boots(1.3, .10, HIDE, (.22, .2, .2)), [('outfit_toigo_female_suit', 'fsuit', 0) if f else ('outfit_male_elegantsuit01', 'suit', 0)], arm='hand', leg='leg' if f else 'none')
    j9 = shell(body(.96, .74, 8.6), .10, 14, 8, VEL, 0, (.34, .37, .44), (.05, STEEL, 0, (.6, .6, .7))); nr = neckring(.13, .55, .22)
    outfit('w9' + g, j9 + shell(body(.55, 1.45, 9.4), .24, 16, 8, VEL, 1, (.75, .75, .75), (.045, NEON, 1, (1, 1, 1))) + shell(legs(.9, 10.2), .13, 12, 6, VEL, 0, (.22, .23, .27)) + boots(1.6, .15, HIDE, (.25, .25, .27)), arm='hand', leg='none')
    s10 = shell(body(.97, .72, 8.8), .08, 12, 8, HULL, 0, (1.1, 1.12, 1.15), (.05, STEEL, 0, (.7, .7, .75))); pad = shell(isU & ((ARM & (tA < .30)) | (TORSO & bn('clavicle', 'shoulder', 'upperarm'))) & (nd > 1.75) & (yy > 12.6), .27, 16, 8, HULL, 1, (1, 1, 1), (.05, NEON, 1, (1, 1, 1)))
    outfit('w10' + g, s10 + pad + shell(body(.0, 1.5, 11.6) & (B0[:, 2] > .4), .2, 16, 8, HULL, 0, (.45, .48, .55), (.04, NEON, 2, (1, 1, 1))) + shell(legs(.9, 10.2), .10, 12, 6, HULL, 0, (.9, .92, .96)) + belt(9.7, .2, .12, STEEL, 0, (.7, .7, .75), NEON) + boots(3.6, .17, HULL, (.5, .53, .6)) + [tube(neckring(.24, .28, .3), .13, STEEL, 0, (.9, .9, 1)), tube(neckring(.33, .28, .3), .05, NEON, 1)], arm='hand', leg='none')
    outfit('wk' + g, belt(10.6, .42, .22, VEL, 2, (1, 1, 1), None) + SAND, [('outfit_mindfront_kimono', 'kimono', 1)])
# prendas de rango que se superponen
def royal():
    m = shell(body(.42, 1.0, 12.3) & ~bn('head', 'jaw', 'levator', 'orbicularis', 'oris', 'risorius', 'special', 'temporalis', 'tongue'), .40, 22, 10, VEL, 0, WHITE); return cloak(2, VEL, .6, trim=(GOLD,), off=.42) + m[:1] + [necklace(.18, -.55, 2, .10, GOLD, n=64, on=[m[0]]), medal(.22, -.85, .3, on=[m[0]])], [fur(m[0], None, 2600, .30, (1.75, 1.75, 1.7), .075, .7)]
def headring(off, dy, tilt=-.12, m=None, **k): return ring(HEAD & isU & ~EAR, lambda V: V[J['eye.L____head']].mean(0) * np.array([0, 1, 0]) + np.array([0, dy, .35]) * (V[UN, 1].max() / 17.48), (0, 1, tilt), off, **k)
def crown():
    n = 96; p = headring(.17, .72, n=n); a = np.arange(n)
    def pts(V):
        c = p(V); q = c - c.mean(0); u = q / np.linalg.norm(q, axis=1)[:, None]; k = np.linalg.norm(q, axis=1).mean() / .95; h = (.30 + .42 * np.maximum(0, np.cos(a / n * 2 * np.pi * 8)) ** 3) * k; up = np.array([0, 1, .1]); o = u * .05
        return np.concatenate([c + o, c + o + up * .30 * k, c + u * .10 + up * h[:, None], c + u * .04 + up * h[:, None], c - u * .02 + up * .3 * k, c - u * .02])
    F = grid(6, n, True); F = orient(pts(BV), F, np.repeat(p(BV)[None], 6, 0).reshape(-1, 3) + np.array([0, .2, 0])); it = Item('', 3, pts, F, None, None, (GOLD, 0), (1, 1, 1, 1)); up = lambda V, h, o: p(V) + np.array([0, h, h * .1])
    return [it, tube(lambda V: up(V, .03, 0), .05, GOLD), tube(lambda V: up(V, .28, 0), .04, GOLD), balls(lambda V: up(V, .76, 0), np.arange(0, n, 12), .06, GOLD, out=.08), balls(lambda V: up(V, .15, 0), np.arange(0, n, 12), .075, PLAIN, 0, (1.5, .08, .1), out=.07, sq=(1, 1, .8)), balls(lambda V: up(V, .15, 0), np.arange(6, n, 12), .06, PLAIN, 0, (.1, .35, 1.5), out=.07)]
def laurel():
    n = 60; p = headring(.16, .70, -.2, n=n); rn = np.random.default_rng(2); T = []; k = 0; sh = np.array([[0, 0], [.3, .10], [.65, .12], [1, 0], [.65, -.12], [.3, -.10]]) * np.array([.52, 1.0]); th = np.arange(n) / n * 2 * np.pi; sd = np.where(np.cos(th) > 0, 1, -1); jit = rn.uniform(-1, 1, (n, 2, 2))
    def pts(V):
        c = p(V); t = np.roll(c, -1, 0) - np.roll(c, 1, 0); t = t / np.linalg.norm(t, axis=1)[:, None] * sd[:, None]; q = c - c.mean(0); u = q / np.linalg.norm(q, axis=1)[:, None]; o = []
        for s in (0, 1): d = t + np.array([0, .55 - 1.1 * s, 0]) + u * (.25 + .2 * jit[:, s, :1]) + jit[:, s, 1:] * .15; d /= np.linalg.norm(d, axis=1)[:, None]; w = np.cross(u, d); o.append(c[:, None] + d[:, None] * sh[None, :, :1] + w[:, None] * sh[None, :, 1:] + u[:, None] * (.03 + .05 * np.sin(sh[None, :, :1] * 6)))
        return np.stack(o, 1).reshape(-1, 3)
    f = np.array([[0, 1, 5], [1, 2, 4], [1, 4, 5], [2, 3, 4]]); F = (f[None] + (np.arange(2 * n) * 6)[:, None, None]).reshape(-1, 3); return [Item('', 3, pts, F, None, None, (GOLD, 0), (1, 1, 1, 1), two=True), tube(p, .035, GOLD)]
def tribal():
    p = headring(.14, .66, -.05, n=72); L = [tube(p, .10, HIDE, 0, (.8, .6, .5), flat=.4), balls(p, np.arange(0, 72, 4), .05, PLAIN, 0, BONE, out=.06)]; idx = np.arange(38, 72 + 0, 2) - 0; idx = np.r_[np.arange(2, 32, 2)]; m = 9; s = np.linspace(0, 1, m); w = .17 * np.sin(np.pi * np.clip(s * .92 + .08, 0, 1)) ** .7 * (1 - .35 * s); w[0] = .02
    ln = np.array([1.0 + .75 * np.sin(np.pi * (i - 2) / 28) for i in idx])
    def pts(V):
        c = p(V); g = c.mean(0); q = c[idx] - g; u = q / np.linalg.norm(q, axis=1)[:, None]; k = np.linalg.norm(q, axis=1).mean() / .95; b = g + u * np.array([1, 1, .25]) * .95 * k; d = u * np.array([.55, 0, 0]) + np.array([0, 1, -.18]); d /= np.linalg.norm(d, axis=1)[:, None]; sd = np.cross(d, [0, 0, 1.]); sd /= np.linalg.norm(sd, axis=1)[:, None]; o = np.zeros((len(idx), m, 3, 3))
        for j, t in enumerate(s): x = b + d * (ln * t * k)[:, None] + np.array([0, 0, -.35]) * t ** 2 * k; o[:, j, 0] = x - sd * w[j] * k; o[:, j, 1] = x + np.array([0, 0, .035]); o[:, j, 2] = x + sd * w[j] * k
        return o.reshape(-1, 3)
    f = []
    for j in range(m - 1):
        for e in (0, 1): a = j * 3 + e; f += [(a, a + 1, a + 4), (a, a + 4, a + 3)]
    N = len(idx); F = (np.array(f)[None] + (np.arange(N) * m * 3)[:, None, None]).reshape(-1, 3); c = np.zeros((N, m, 3, 4)); c[..., 3] = 1; c[..., :3] = np.array([1.5, 1.42, 1.25]); c[:, 6:, :, :3] = np.array([.16, .12, .1]); c[::3, :6, :, :3] = np.array([1.2, .35, .15]); L.append(Item('', 3, pts, F, None, None, (PLAIN, 0), c.reshape(-1, 4), two=True)); return L
def mitre():
    n = 72; p = headring(.15, .62, -.1, n=n); th = np.arange(n) / n * 2 * np.pi; pk = 1.55 * np.maximum(0, np.abs(np.sin(th))) ** .9 + .35; rows = 8
    def pts(V):
        c = p(V); g = c.mean(0); k = np.linalg.norm(c - g, axis=1).mean() / .95; o = []
        for i in range(rows): t = i / (rows - 1); q = (c - g) * np.array([1 + .12 * np.sin(t * 3) - .30 * t, 1, 1 + .1 * np.sin(t * 3) - .72 * t ** 1.5]); o.append(g + q + np.array([0, 1, -.08]) * (pk * t * k)[:, None])
        return np.concatenate(o)
    F = grid(rows, n, True); F = orient(pts(BV), F, np.repeat(BV[J['eye.L____head']].mean(0)[None] * np.array([0, 1, 0]), rows * n, 0)); it = Item('', 3, pts, F, None, None, (LIN, 0), (*WHITE, 1), two=True); return [it, tube(p, .10, GOLD, flat=.4), tube(lambda V: pts(V)[-n:], .045, GOLD), tube(lambda V: pts(V).reshape(rows, n, 3)[:, 18], .06, GOLD, closed=False), balls(lambda V: pts(V).reshape(rows, n, 3)[4], [18], .11, PLAIN, 0, (1.5, .1, .12), out=.05)]
def diadem(): p = headring(.12, .60, -.12, n=72); return [tube(p, .045, GOLD), tube(lambda V: p(V) + np.array([0, .10, 0]), .03, GOLD), balls(p, [18], .11, PLAIN, 0, (.12, .5, 1.5), out=.05, sq=(1, 1.3, .7)), balls(p, [12, 15, 21, 24], .055, PLAIN, 0, (1.5, 1.45, 1.35), out=.05)]
ro, rf = royal(); HATS = {'crown': crown(), 'laurel': laurel(), 'tribal': tribal(), 'mitre': mitre(), 'diadem': diadem()}

# ---------------------------------------------------------------- peinados y barbas
HAIR = {1: 'short02', 2: 'short01', 3: 'toigo_blunt_bob', 4: 'culturalibre_hair_01', 5: 'rehmanpolanski_hair_bun_brown', 6: 'elvs_double_mh_braid', 8: 'afro01', 9: 'ponytail01', 10: 'toigo_blunt_bob_with_bangs', 12: 'short03', 13: 'short04', 14: 'culturalibre_hair_02', 15: 'long01', 16: 'elvs_french_braid_variation', 17: 'elvs_reverse_french_braid_bun', 18: 'toigo_curled_under_bob', 19: 'toigo_inverted_bob', 20: 'culturalibre_hair_05'}
HTEX = {'culturalibre_hair_05': 'strand', 'elvs_french_braid_variation': 'braid01', 'elvs_reverse_french_braid_bun': 'braid01', 'elvs_double_mh_braid': 'braid01', 'toigo_inverted_bob': 'toigo_blunt_bob', 'toigo_curled_under_bob': 'toigo_blunt_bob', 'toigo_blunt_bob_with_bangs': 'toigo_blunt_bob_with_bangs'}
fw = np.array([0, 0, 1.])
def beard(m, N, L, w, dy=-1., out=.35, seg=4, seed=11, curl=.15, droop=.5, ctr=.25, lift=.012, puff=.6): return cards(m > .35, N, L, w, lambda p, n, r: n * out + np.array([0, dy, 0]) + np.c_[-np.sign(p[:, 0]) * np.minimum(np.abs(p[:, 0]), .4) * ctr * 2, np.zeros((len(p), 2))] + r.normal(0, .16, p.shape), seg, seed, 0, curl, lift, droop=droop, puff=puff)
def mous(N, L, w, up=0., seed=21): return cards(MOUST > .3, N, L, w, lambda p, n, r: n * .30 + np.c_[np.sign(p[:, 0] + r.normal(0, .02, len(p))) * (.35 + np.abs(p[:, 0]) * 2.6), np.full(len(p), -.62 + up), np.zeros(len(p))] + r.normal(0, .10, p.shape), 4, seed, 0, .1, .014, droop=.25 - up * .5)
def tips(N, L, w, seed=23):
    """puntas del mostacho: salen de las comisuras y se rizan hacia arriba"""
    mx = np.abs(B0[MOUST > .3][:, 0]).max(); return cards((MOUST > .3) & (np.abs(B0[:, 0]) > mx * .42), N, L, w, lambda p, n, r: n * .16 + np.c_[np.sign(p[:, 0]) * 1.0, np.full(len(p), -.42), np.zeros(len(p))] + r.normal(0, .045, p.shape), 7, seed, 0, .03, .016, droop=-1.55)
def braid(x0, L, r0, seed=1):
    n = 46; t = np.linspace(0, 1, n); I = []
    def path(ph):
        def f(V):
            c = V[J['jaw____tail']].mean(0) + np.array([x0, -.12, .12]); k = np.linalg.norm(V[J['head____tail']].mean(0) - V[J['head____head']].mean(0)) / 1.54; a = t * 17 * L + ph; w = r0 * (1 - .45 * t) * k
            return c + np.stack([np.sin(a) * w, -t * L * k, .05 * np.sin(t * 3) + np.sin(2 * a) * w * .5 + .22 * t * L], 1)
        return f
    I = [tube(path(q), r0 * (.75 - .3 * t), 0, 0, (1, 1, 1), closed=False, n=6) for q in (0, 2.094, 4.189)]
    for i in I: i.uv = np.stack([np.tile(np.arange(6) / 6 * .24, n), 1 - np.repeat(t, 6) * .75 - .02], 1); i.uv2 = np.zeros_like(i.uv2); i.col = np.ones_like(i.col)
    return I
ANY = [n for n in SN if n not in ('smile', 'stern', 'sad', 'shut', 'brow_h', 'brow_a', 'brow_t', 'eye_s', 'eye_d', 'eye_t', 'nose_b')]
BRD = [n for n in ANY] + ['smile', 'sad']
def build(only=None):
    L = []; add = lambda name, kind, it, **k: L.append((name, kind, it, k))
    nk = isU & (TORSO | HEAD) & (nd < 2.35) & (B0[:, 1] > 4.6); sf = (isl == HI) | (((nk | (HEAD & isU))[FV].all(1)) & ~np.isin(isl, [i for i in np.unique(isl) if (isl == i).sum() < 420]))
    add('head', 'skin', lambda: skin('', isU, SN, sf)); so = lambda a, b: isU & LEG & (yy > a) & (yy < b)
    add('arm', 'skin', lambda: skin('', isU & (ARM | HAND) & (tA > .02), BODY)); add('hand', 'skin', lambda: skin('', isU & (HAND | (ARM & (tA > .80))), BODY)); add('leg', 'skin', lambda: skin('', so(-1, 8.2), BODY)); add('knee', 'skin', lambda: skin('', so(2.6, 8.2), BODY)); add('foot', 'skin', lambda: skin('', so(-1, 3.4), BODY))
    add('eyes', 'eyes', lambda: proxy('', 0, 'eyes_high-poly', shapes=[n for n in ANY if n not in ('jaw', 'chin', 'mouth_w', 'lip', 'ear', 'nose_w', 'nose_l')] + ['eye_s', 'eye_d', 'eye_t']))
    for i in range(1, 13): add(f'brow{i}', 'brow', lambda i=i: proxy('', 0, f'eyebrows_eyebrow{i:03d}', shapes=[n for n in SN if n not in ('jaw', 'chin', 'mouth_w', 'lip', 'ear', 'nose_w', 'smile')]))
    for i in (1, 2): add(f'lash{i}', 'lash', lambda i=i: proxy('', 0, f'eyelashes_eyelashes0{i}', shapes=[n for n in SN if n not in ('jaw', 'chin', 'mouth_w', 'lip', 'ear', 'nose_w')]))
    HC = B0[J['head____tail']].mean(0) * .35 + B0[J['head____head']].mean(0) * .65; SP = BV[UN, 1].max() - B0[UN, 1].max()
    def rnd(k):
        def nf(P, F): q = P - HC - np.array([0, SP, 0]); q /= np.linalg.norm(q, axis=1)[:, None]; n = normals(P, F); n = n * np.sign((n * q).sum(1) + 1e-9)[:, None] * (1 - k) + q * k; return n / np.linalg.norm(n, axis=1)[:, None]
        return nf
    for i, f in HAIR.items(): add(f'hair{i}', 'hair', lambda f=f: proxy('', 1, 'hair_' + f, shapes=ANY, tex=HTEX.get(f, f), nrm=rnd({'afro01': .8, 'short01': .6, 'short02': .6, 'culturalibre_hair_02': .6, 'culturalibre_hair_01': .3}.get(f, .1))))
    cz = B0[UN, 1].max()
    mk = HEAD & isU & (np.abs(B0[:, 0]) < .20) & (SCALP > .5); add('hair7', 'hair', lambda: join('', 1, [cards(mk, 520, .78, .14, lambda p, n, r: n * 1.0 + np.array([0, .15, -.35]) + r.normal(0, .10, p.shape), 4, 7, 0, .1, .0, droop=.35, puff=.3), cards((SCALP > .6) & isU, 900, .07, .06, lambda p, n, r: n * .5 + np.array([0, -.4, -.6]) + r.normal(0, .3, p.shape), 1, 8)], tex='strand', shapes=ANY))
    sd = (SCALP > .5) & isU & (B0[:, 1] < cz - .62); add('hair11', 'hair', lambda: cards(sd, 1500, .30, .10, lambda p, n, r: n * .32 + np.array([0, -.9, -.55]) + r.normal(0, .14, p.shape), 3, 9, 0, .1, .01, droop=.3))
    full = BEARD; ch = np.maximum(GOAT, 0)
    BD = {2: [mous(561, .20, 0.041)], 3: [mous(442, .15, 0.039), beard(ch, 714, .26, 0.047, ctr=.35)], 4: [mous(442, .13, 0.039), beard(full, 2890, .15, 0.044, -.8, .30, 3)], 5: [mous(544, .19, 0.044), beard(full, 3230, .36, 0.055, -1., .42)],
          6: [mous(612, .28, 0.050), beard(full, 2210, .42, 0.061, -1, .40), beard(np.maximum(GOAT, BEARD * (np.abs(B0[:, 0]) < .55) * (B0[:, 1] < mou[1] - .1)), 1530, 1.30, 0.083, -1.3, .28, 6, 13, .12, .7, .5)],
          7: [mous(544, .24, 0.044), beard(full, 2890, .34, 0.055, -1., .38), beard(ch, 714, .55, 0.066, -1.2, .25, 4, 14, .1, .6, .9)] + braid(-.17, 1.25, .10) + braid(.17, 1.25, .10), 8: [mous(578, .27, 0.047), beard(SIDEB, 1700, .27, 0.055, -.75, .55)], 9: [mous(560, .17, 0.040), tips(260, .40, 0.036)]}
    for i, b in BD.items(): add(f'beard{i}', 'hair', lambda b=b: join('', 1, b, tex='strand', shapes=BRD))
    rg = lambda i: balls(lambda V: V[J['jaw____tail']].mean(0) + np.array([[-.17, -1.05, .32], [.17, -1.05, .32], [0, -1, .3]]), [0, 1], .10, GOLD, sq=(1, .8, 1)); add('beard7_ring', 'wear', lambda: join('', 3, [rg(0)], shapes=BODY))
    for n, o in OUT.items():
        if o['own']: add(n, 'wear', lambda o=o: join('', 3, o['own'], shapes=BODY))
        if o['furs']: add(n + '_fur', 'hair', lambda o=o: join('', 1, o['furs'], shapes=BODY, tex='strand'))
        for f, t, dye in o['prox']: add(n + '_p', 'cloth', lambda f=f, t=t, dye=dye: proxy('', 2, f, shapes=BODY, tex=t, uv2=(dye, 1)))
    add('royal', 'wear', lambda: join('', 3, ro, shapes=BODY)); add('royal_fur', 'hair', lambda: join('', 1, rf, shapes=BODY, tex='strand'))
    for n, h in HATS.items(): add('hat_' + n, 'wear', lambda h=h: join('', 3, h, shapes=ANY))
    return [q for q in L if only is None or any(q[0].startswith(o) for o in only)]
def bake(q):
    name, kind, mk, k = q; it = mk(); P = it.pts(BV); F = it.F; key = np.unique(np.stack([F.ravel(), it.Fu.ravel()], 1), axis=0, return_inverse=True); pi, ui = key[0].T; ix = np.asarray(key[1]).reshape(-1, 3); g = np.linalg.norm(np.cross(P[F[:, 1]] - P[F[:, 0]], P[F[:, 2]] - P[F[:, 0]]), axis=1) > 1e-9; ix = ix[g]
    uv = it.uv[ui].copy(); uv = np.stack([(uv[:, 0] - .641) / .353, (.818 - uv[:, 1]) / .669], 1) if kind == 'skin' else np.stack([uv[:, 0], 1 - uv[:, 1]], 1)
    nf = it.nrm or normals; N0 = nf(P, F); q12 = lambda a, b=4096.: np.round(a * b) / b; u2 = it.uv2[pi]
    if kind in ('hair', 'brow', 'lash'):
        T = ix; a, b = P[pi][T[:, 1]] - P[pi][T[:, 0]], P[pi][T[:, 2]] - P[pi][T[:, 0]]; ua, ub = uv[T[:, 1]] - uv[T[:, 0]], uv[T[:, 2]] - uv[T[:, 0]]; dt = ua[:, 0] * ub[:, 1] - ub[:, 0] * ua[:, 1]; td = (b * ua[:, :1] - a * ub[:, :1]) * np.sign(dt)[:, None]; tg = np.zeros((len(pi), 3))
        for c in range(3): np.add.at(tg, T[:, c], td)
        if it.tex in ('afro01', 'short01', 'short02', 'short03', 'short04', 'culturalibre_hair_02'): fl = np.array([0, -.55, -.83]); tg = fl - N0[pi] * (N0[pi] @ fl)[:, None]
        tg /= np.linalg.norm(tg, axis=1)[:, None] + 1e-12; tg /= np.abs(tg).sum(1)[:, None] + 1e-9; u2 = tg[:, :2].copy(); m = tg[:, 2] < 0; u2[m] = ((1 - np.abs(tg[:, [1, 0]])) * np.where(tg[:, :2] >= 0, 1, -1))[m]
    O = dict(v=q12(P[pi] / 10, 16384), n=q12(N0[pi], 512), uv=q12(np.clip(uv, -4, 4)), uv2=u2, col=np.clip(it.col[pi], 0, 2) / 2 if kind in ('wear', 'hair') else it.col[pi], i=ix[:, ::-1]); sh = []
    for n, V in zip(SN, VS[1:]):
        if n not in it.shapes: continue
        Q = it.pts(V); d = Q - P
        if np.abs(d).max() < .004: continue
        a, b = (16384, 128) if kind in ('skin', 'eyes', 'brow', 'lash') else (2048, 32); sh.append((n, q12(d[pi] / 10, a), np.zeros((len(pi), 3)) if it.tex == 'strand' else q12((nf(Q, F) - N0)[pi], b)))
    return name, kind, it.tex, O, sh
def write(out, r):
    name, kind, tex, O, sh = r; n = len(O['v']); h = json.dumps(dict(kind=kind, tex=tex, n=n, i=int(O['i'].size), sh=[s[0] for s in sh])).encode(); h += b' ' * (-len(h) % 4)
    b = len(h).to_bytes(4, 'little') + h + O['v'].astype('<f4').tobytes() + O['n'].astype('<f4').tobytes() + O['uv'].astype('<f4').tobytes() + O['uv2'].astype('<f4').tobytes() + (np.clip(O['col'], 0, 1) * 255).astype('u1').tobytes() + O['i'].astype('<i4').tobytes()
    for _, d, m in sh: b += d.astype('<f4').tobytes() + m.astype('<f4').tobytes()
    z = zlib.compress(b, 9); open(os.path.join(out, name + '.bin'), 'wb').write(z); return len(z), n, O['i'].size // 3
_Q = None
def _job(i): r = bake(_Q[i]); return (r[0], *write(_OUT, r))
if __name__ == '__main__':
    from multiprocessing import Pool
    import time; t0 = time.time(); _OUT = sys.argv[1]; os.makedirs(_OUT, exist_ok=True); _Q = build(sys.argv[2:] or None)
    with Pool(4) as p: R = p.map(_job, range(len(_Q)), 1)
    an = {n: [(V[J[q]].mean(0) / 10).round(5).tolist() for q in ('eye.L____head', 'jaw____tail', 'neck01____head', 'head____tail')] for n, V in zip(['base'] + SN, VS)}
    json.dump(dict(anchor=an, body=BODY, outfit={k: dict(arm=v['arm'], leg=v['leg']) for k, v in OUT.items()}), open(_OUT + '/human.json', 'w')); print(len(R), 'piezas', sum(r[1] for r in R) // 1024, 'KB', round(time.time() - t0, 1), 's'); print(' '.join(f'{r[0]}:{r[2]}/{r[3]}' for r in R))
