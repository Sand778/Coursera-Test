"""Constructor de mallas del juego: piezas biseladas con UV en unidades del mundo, capa de material, color y LOD.
Cada pieza se genera para el nivel de detalle B.q (0 completo, 1 medio, 2 lejano)."""
import json, math, os, zlib
import numpy as np
TAU = 2 * math.pi
A = lambda *v: np.array(v, np.float64)
MATS = {}
def load_mats(path): MATS.update(json.load(open(path)))
def lin(h):
    c = A(*[int(h[i:i+2], 16) / 255 for i in (0, 2, 4)]); return np.where(c <= .04045, c / 12.92, ((c + .055) / 1.055) ** 2.4)
def unit(v): return v / np.maximum(np.linalg.norm(v, axis=-1, keepdims=True), 1e-12)

# topologia de la caja biselada: 8 esquinas x 3 ejes
_S = np.array([[x, y, z] for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)], float)
def _boxtopo():
    f = []; e = []; c = []
    ix = lambda s, a: int((s[0] > 0) * 4 + (s[1] > 0) * 2 + (s[2] > 0)) * 3 + a
    for a in range(3):
        b, d = (a + 1) % 3, (a + 2) % 3
        for s in (-1, 1):
            q = []
            for u, v in ((-1, -1), (1, -1), (1, 1), (-1, 1)):
                t = [0, 0, 0]; t[a] = s; t[b] = u; t[d] = v; q.append(ix(t, a))
            f.append((q if s > 0 else q[::-1], a, s))
        for u in (-1, 1):
            for v in (-1, 1):
                p = [0, 0, 0]; p[b] = u; p[d] = v; lo = list(p); hi = list(p); lo[a] = -1; hi[a] = 1; q = [ix(lo, b), ix(hi, b), ix(hi, d), ix(lo, d)]; e.append((q, a, u, v))
    for s in _S: c.append([ix(s, 0), ix(s, 1), ix(s, 2)])
    return f, e, c
_F, _E, _C = _boxtopo()
_BN = np.zeros((24, 3)); _BP = np.zeros((24, 3)); _BA = np.zeros((24, 3))
for i, s in enumerate(_S):
    for a in range(3): _BN[i*3+a, a] = s[a]; _BP[i*3+a] = s; m = np.ones(3); m[a] = 0; _BA[i*3+a] = m
def _fixwind(P, tris, N):
    T = np.array(tris); n = np.cross(P[T[:, 1]] - P[T[:, 0]], P[T[:, 2]] - P[T[:, 0]]); w = N[T].sum(1); fl = (n * w).sum(1) > 0
    T[fl] = T[fl][:, [0, 2, 1]]; return T     # Godot: caras frontales en sentido horario
_bt = []; _bk = []
for q, *_ in _F: _bt += [[q[0], q[1], q[2]], [q[0], q[2], q[3]]]
for q, *_ in _E: _bk += [[q[0], q[1], q[2]], [q[0], q[2], q[3]]]
for q in _C: _bk.append(q)
_P = _BP * (1 - _BA * .1)
_BT0 = _fixwind(_P, _bt, _BN); _BT1 = _fixwind(_P, _bt + _bk, _BN)

class B:
    def __init__(s, q=0, seed=0):
        s.q = q; s.parts = []; s.M = np.eye(4); s.st = []; s.r = np.random.default_rng(seed); s.dim = 1.0; s.marks = []
    # --- transformaciones
    def at(s, x=0, y=0, z=0, r=0, k=1.0, rx=0, rz=0, sc=None):
        s.st.append(s.M); c, n = math.cos(r), math.sin(r); m = np.array([[c, 0, n, x], [0, 1, 0, y], [-n, 0, c, z], [0, 0, 0, 1]], float)
        if rx: a, b = math.cos(rx), math.sin(rx); m = m @ np.array([[1, 0, 0, 0], [0, a, -b, 0], [0, b, a, 0], [0, 0, 0, 1]], float)
        if rz: a, b = math.cos(rz), math.sin(rz); m = m @ np.array([[a, -b, 0, 0], [b, a, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]], float)
        if k != 1 or sc is not None: m = m @ np.diag([*(np.ones(3) * k if sc is None else sc), 1])
        s.M = s.M @ m; return s
    def mark(s, kind, x, y, z):
        """punto con nombre (humo, fuego, luz) que el juego usa para efectos"""
        if s.q == 0: p = s.M @ np.array([x, y, z, 1.]); s.marks.append([kind, *(round(float(v), 3) for v in p[:3])])
    def __enter__(s): return s
    def __bool__(s): return False   # permite encadenar piezas con 'or'
    def __exit__(s, *a): s.M = s.st.pop()
    def ran(s, a=0., b=1.): return float(s.r.uniform(a, b))
    def pick(s, l): return l[int(s.r.integers(len(l)))]
    # --- emision de piezas
    def emit(s, P, N, F, mat, col=None, uv=None, U=None, flag=0., sz=None, scl=1., tint=None):
        P = np.asarray(P, float); N = unit(np.asarray(N, float)); F = np.asarray(F, int).reshape(-1, 3)
        if not len(F): return s
        m = MATS[mat]; R = s.M[:3, :3]; k = abs(np.linalg.det(R)) ** (1 / 3)
        if U is None:
            U = np.stack([N[:, 2], np.zeros(len(N)), -N[:, 0]], -1); fl = np.abs(N[:, 1]) > .93; U[fl] = [1, 0, 0]; U = unit(U)
        else: U = np.broadcast_to(np.asarray(U, float), N.shape)
        U = unit(U - N * (U * N).sum(-1, keepdims=True)); V = np.cross(N, U)
        if uv is None: t = max(m['tile'], .01) / k * scl; uv = np.stack([(P * U).sum(-1), -(P * V).sum(-1)], -1) / t
        t = np.ones(3) if col is None else np.clip(lin(col) / np.maximum(A(*m['mean']), .004), 0, 4) if mat != 'neon' else lin(col)
        if tint is not None: t = np.clip(t * tint, 0, 4)
        W = (P @ R.T) + s.M[:3, 3]; Nn = unit(N @ np.linalg.inv(R)); Tn = unit(U @ R.T)
        if np.linalg.det(R) < 0: F = F[:, [0, 2, 1]]
        if sz is None: sz = float(np.ptp(W, axis=0).max())
        s.parts.append(dict(P=W, N=Nn, T=Tn, UV=np.asarray(uv, float), F=F, C=np.broadcast_to(np.sqrt(t / 4), N.shape), L=np.full(len(N), m['i']), G=np.broadcast_to(np.asarray(flag, float), len(N)), sz=sz)); return s
    def small(s, w): return w < (0, .075, .2)[s.q]
    # --- primitivas
    def box(s, x, y, z, w, h, d, mat='plain', col=None, r=0., bev=None, U=None, flag=0., tess=True, tint=None, skip=''):
        """caja con base en y; skip: caras que no se ven ('b' abajo, 't' arriba)"""
        if s.small(max(w, h, d)): return s
        D = A(w, h, d); mn = D.min(); b = (min(.014, mn * .22) if mn > .035 else 0) if bev is None else bev
        if s.q: b = 0
        H = D / 2; P = _BP * (H - _BA * b); N = _BN; F = _BT1 if b else _BT0
        F = F.copy()
        cut = [i for i, (q, a, sg) in enumerate(_F) if a == 1 and ((sg < 0 and ('b' in skip or y <= .002)) or (sg > 0 and 't' in skip))]
        if cut: F = np.delete(F, [j for i in cut for j in (2*i, 2*i+1)], 0)
        P = P + A(0, h / 2, 0)
        if tess and s.q == 0 and max(w, h, d) > .55:      # caras grandes en rejilla para que la oclusion tenga detalle
            keep = []; ex = []
            for i, (q, a, sg) in enumerate(_F):
                if i in cut: continue
                bx, dx = (a + 1) % 3, (a + 2) % 3; nu = min(6, max(1, round(D[bx] / .34))); nv = min(6, max(1, round(D[dx] / .34)))
                if nu * nv > 1: ex.append((q, nu, nv, a, sg)); 
                else: keep.append(q)
            T = [t for q in keep for t in ([q[0], q[1], q[2]], [q[0], q[2], q[3]])]; T = np.array(T, int).reshape(-1, 3)
            F = np.concatenate([_fixwind(P, T, N) if len(T) else T, _BT1[12:] if b else np.zeros((0, 3), int)]); PP = [P]; NN = [N]; FF = [F]; o = len(P)
            for q, nu, nv, a, sg in ex:
                u = np.linspace(0, 1, nu + 1)[None, :, None]; v = np.linspace(0, 1, nv + 1)[:, None, None]; g = (P[q[0]] * (1 - u) + P[q[1]] * u) * (1 - v) + (P[q[3]] * (1 - u) + P[q[2]] * u) * v
                G = g.reshape(-1, 3); n = np.zeros_like(G); n[:, a] = sg; i0 = np.arange((nu + 1) * nv).reshape(nv, nu + 1)[:, :-1].ravel(); t = np.concatenate([np.stack([i0, i0 + 1, i0 + nu + 2], -1), np.stack([i0, i0 + nu + 2, i0 + nu + 1], -1)]); FF.append(_fixwind(G, t, n) + o); PP.append(G); NN.append(n); o += len(G)
            P = np.concatenate(PP); N = np.concatenate(NN); F = np.concatenate(FF)
        if U is None and mat in ('timber', 'bark', 'steel') and max(w, d) > h: U = np.where(np.abs(N[:, [0 if w >= d else 2]]) > .9, A(0, 0, 1) if w >= d else A(1, 0, 0), np.cross(np.eye(3)[0 if w >= d else 2], N)); 
        s.st.append(s.M); c, n_ = math.cos(r), math.sin(r); s.M = s.M @ np.array([[c, 0, n_, x], [0, 1, 0, y], [-n_, 0, c, z], [0, 0, 0, 1]], float)
        # las UV siguen la altura absoluta para que las hiladas casen entre piezas
        uv = None; s.emit(P + (A(x, y, z) if r == 0 else A(0, y, 0)), N, F, mat, col, uv, U, flag, max(w, h, d) * abs(np.linalg.det(s.M[:3, :3])) ** (1/3), tint=tint); p = s.parts[-1]; p['P'] = p['P'] - (s.M[:3, :3] @ (A(x, y, z) if r == 0 else A(0, y, 0))); s.M = s.st.pop(); return s
    def beam(s, a, b, w=.04, h=None, mat='timber', col=None, bev=None, up=(0, 1, 0)):
        a, b = A(*a), A(*b); L = np.linalg.norm(b - a); h = h or w
        if L < 1e-5 or s.small(L): return s
        y = (b - a) / L; u = A(*up); x = np.cross(y, u) if abs(y @ u) < .98 else np.cross(y, A(1, 0, 0)); x = x / np.linalg.norm(x); z = np.cross(x, y); m = np.eye(4); m[:3, 0] = x; m[:3, 1] = y; m[:3, 2] = z; m[:3, 3] = a
        s.st.append(s.M); s.M = s.M @ m; s.box(0, 0, 0, w, L, h, mat, col, 0, bev, tess=False); s.M = s.st.pop(); return s
    def lathe(s, x, y, z, prof, mat='plain', col=None, n=14, smooth=True, cap=True, flag=0., arc=TAU, a0=0., ell=1., U=None, uvr=None, wob=0.):
        """perfil [(radio, altura)...] girado; las aristas marcadas repitiendo punto quedan vivas"""
        pr = np.array(prof, float); R = pr[:, 0].max()
        if s.small(max(2 * R, np.ptp(pr[:, 1]))): return s
        n = max(3 if n < 5 else 4, int(n * (1, .6, .4)[s.q] + .5)); th = a0 + np.linspace(0, arc, n + 1); cs, sn = np.cos(th), np.sin(th); PP = []; NN = []; FF = []; UV = []; o = 0; m = MATS[mat]; k = abs(np.linalg.det(s.M[:3, :3])) ** (1/3); tl = max(m['tile'], .01) / k
        seg = [(i, i + 1) for i in range(len(pr) - 1) if np.linalg.norm(pr[i + 1] - pr[i]) > 1e-6]; ln = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(pr, axis=0), axis=1))])
        sn_ = {i: unit(A(pr[j, 1] - pr[i, 1], -(pr[j, 0] - pr[i, 0]))) for i, j in seg}; per = max(1, round(TAU * R / tl)) / n * (n * arc / TAU) if tl else 1
        wb = 1 + wob * s.r.standard_normal(n + 1); wb[-1] = wb[0] if arc >= TAU - 1e-6 else wb[-1]
        for i, j in seg:
            na = sn_[i]; n0 = na; n1 = na
            if smooth:
                pv = [q for q in seg if q[1] == i]; nx = [q for q in seg if q[0] == j]
                if pv and sn_[pv[0][0]] @ na > .55: n0 = unit(sn_[pv[0][0]] + na)
                if nx and sn_[nx[0][0]] @ na > .55: n1 = unit(sn_[nx[0][0]] + na)
            for e, nn in ((i, n0), (j, n1)):
                rr = pr[e, 0] * wb; PP.append(np.stack([cs * rr, np.full(n + 1, pr[e, 1]), sn * rr * ell], -1)); NN.append(np.stack([cs * nn[0], np.full(n + 1, nn[1]), sn * nn[0]], -1)); UV.append(np.stack([-np.linspace(0, per, n + 1), np.full(n + 1, -(ln[e] + y) / tl)], -1))
            q = np.arange(n) + o; FF += [np.stack([q, q + n + 1, q + n + 2], -1), np.stack([q, q + n + 2, q + 1], -1)]; o += 2 * (n + 1)
        P = np.concatenate(PP); N = np.concatenate(NN); F = np.concatenate(FF); uv = np.concatenate(UV); ar = np.linalg.norm(np.cross(P[F[:, 1]] - P[F[:, 0]], P[F[:, 2]] - P[F[:, 0]]), axis=1); F = F[ar > 1e-10]; F = _fixwind(P, F, N)
        UU = np.concatenate([np.stack([sn, np.zeros(n + 1), -cs], -1)] * (2 * len(seg)))
        with s.at(x, y, z): 
            s.emit(P, N, F, mat, col, uv, UU, flag)
            if cap and pr[-1, 0] > 1e-4: s._disc(pr[-1, 1], pr[-1, 0], cs, sn, ell, 1, mat, col, flag)
        return s
    def _disc(s, y, r, cs, sn, ell, sg, mat, col, flag=0.):
        P = np.concatenate([[[0, y, 0]], np.stack([cs * r, np.full(len(cs), y), sn * r * ell], -1)]); N = np.tile(A(0, sg, 0), (len(P), 1)); q = np.arange(1, len(cs)); s.emit(P, N, _fixwind(P, np.stack([np.zeros_like(q), q, q + 1], -1), N), mat, col, flag=flag)
    def cyl(s, x, y, z, r0, r1, h, mat='plain', col=None, n=12, cap=True, **k): return s.lathe(x, y, z, [(r0, 0), (r1, h)], mat, col, n, cap=cap, **k)
    def dome(s, x, y, z, r, mat='plain', col=None, n=18, sy=1., full=False, rings=7, **k):
        a = np.linspace(-math.pi / 2 if full else 0, math.pi / 2, (rings * (2 if full else 1)) + 1 if s.q == 0 else (6 if full else 4)); return s.lathe(x, y, z, [(max(math.cos(t) * r, 0), math.sin(t) * r * sy) for t in a], mat, col, n, cap=False, **k)
    def ball(s, x, y, z, r, mat='plain', col=None, n=10, sy=1., **k): return s.dome(x, y, z, r, mat, col, n, sy, True, 4, **k)
    def tube(s, pts, r, mat='plain', col=None, n=8, closed=False, flag=0., r1=None):
        p = np.array(pts, float); 
        if s.small(np.ptp(p, axis=0).max()): return s
        if s.q and len(p) > 8: p = p[::2] if not closed else p[::2]
        n = max(3, int(n * (1, .6, .5)[s.q])); m = len(p); t = np.roll(p, -1, 0) - np.roll(p, 1, 0)
        if not closed: t[0] = p[1] - p[0]; t[-1] = p[-1] - p[-2]
        t = unit(t); up = np.where(np.abs(t[:, [1]]) > .95, A(1, 0, 0), A(0, 1, 0)); a = unit(np.cross(t, up)); b = np.cross(a, t); th = np.linspace(0, TAU, n + 1); rr = np.linspace(r, r if r1 is None else r1, m)[:, None, None]
        nn = np.cos(th)[None, :, None] * a[:, None] + np.sin(th)[None, :, None] * b[:, None]; P = p[:, None] + nn * rr; tl = max(MATS[mat]['tile'], .01); L = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(p, axis=0), axis=1))]); uv = np.stack(np.broadcast_arrays((np.linspace(0, max(1, round(TAU * r / tl)), n + 1))[None], -L[:, None] / tl), -1)
        T = np.broadcast_to((-np.sin(th)[None, :, None] * a[:, None] + np.cos(th)[None, :, None] * b[:, None]), P.shape); P = P.reshape(-1, 3); N = nn.reshape(-1, 3); w = n + 1; F = []
        for i in range(m if closed else m - 1): q = np.arange(n) + i * w; j = np.arange(n) + ((i + 1) % m) * w; F += [np.stack([q, j, j + 1], -1), np.stack([q, j + 1, q + 1], -1)]
        return s.emit(P, N, _fixwind(P, np.concatenate(F), N), mat, col, uv.reshape(-1, 2), T.reshape(-1, 3), flag)
    def ring(s, x, y, z, R, t, mat='plain', col=None, n=32, rx=0., m=8, **k):
        if s.q: n = n // 2
        a = np.arange(n) * TAU / n
        with s.at(x, y, z, rx=rx): return s.tube(np.stack([np.cos(a) * R, 0 * a, np.sin(a) * R], -1), t, mat, col, m, True, **k)
    def poly(s, pts, mat='plain', col=None, uv=None, two=False, flag=0., U=None):
        P = np.array(pts, float); n = unit(np.cross(P[1] - P[0], P[2] - P[0])); N = np.tile(n, (len(P), 1)); T = [[0, i, i + 1] for i in range(1, len(P) - 1)]; s.emit(P, N, _fixwind(P, T, N), mat, col, uv, U, flag)
        if two: s.emit(P, -N, _fixwind(P, T, -N), mat, col, uv, U, flag)
        return s
    def prism(s, pts2, z0, z1, mat='plain', col=None, x=0, y=0, tint=None):
        """poligono convexo (x, y) antihorario extruido en z"""
        q = np.array(pts2, float) + A(x, y); n = len(q); e = np.roll(q, -1, 0) - q; en = unit(np.stack([e[:, 1], -e[:, 0]], -1))
        if s.small(np.ptp(q, axis=0).max()): return s
        for zz, sg in ((z1, 1), (z0, -1)):
            P = np.concatenate([q, np.full((n, 1), zz)], 1); N = np.tile(A(0, 0, sg), (n, 1)); s.emit(P, N, _fixwind(P, [[0, i, i + 1] for i in range(1, n - 1)], N), mat, col, tint=tint)
        PP = []; NN = []; FF = []
        for i in range(n):
            a, b = q[i], q[(i + 1) % n]; o = len(PP); sn = [en[i], en[i]]
            pv, nx = en[i - 1], en[(i + 1) % n]
            if pv @ en[i] > .8: sn[0] = unit(pv + en[i])
            if nx @ en[i] > .8: sn[1] = unit(nx + en[i])
            PP += [[*a, z0], [*b, z0], [*b, z1], [*a, z1]]; NN += [[*sn[0], 0], [*sn[1], 0], [*sn[1], 0], [*sn[0], 0]]; FF += [[o, o+1, o+2], [o, o+2, o+3]]
        P = np.array(PP); N = np.array(NN); return s.emit(P, N, _fixwind(P, FF, N), mat, col, tint=tint)
    def slope(s, ll, lr, ur, ul, mat, col=None, rows=None, segs=1, t=.012, sag=0., jit=0., curl=0., under=None, tint=None):
        """faldon de tejado con hiladas reales; ll-lr alero, ul-ur cumbrera"""
        ll, lr, ur, ul = (A(*p) for p in (ll, lr, ur, ul)); L = np.linalg.norm((ul + ur) / 2 - (ll + lr) / 2); W = max(np.linalg.norm(lr - ll), 1e-6)
        if rows is None: rows = max(2, round(L / .085))
        if s.q == 1: rows = max(1, rows // 3); segs = max(1, segs // 2)
        if s.q == 2: rows = 1; segs = 1 if not curl else 2
        u = np.linspace(0, 1, segs + 1); nr = unit(np.cross(lr - ll, (ul + ur) / 2 - (ll + lr) / 2)); nr = nr if nr[1] > 0 else -nr; U = unit(lr - ll); fl = np.cross(nr, U) @ (ul - ll) < 0; U = -U if fl else U
        def pt(v): 
            a = ll * (1 - v) + ul * v; b = lr * (1 - v) + ur * v; p = a[None] * (1 - u[:, None]) + b[None] * u[:, None]
            if sag: p[:, 1] -= sag * (1 - (2 * u - 1) ** 2) * v
            if curl: p[:, 1] += curl * ((1 - v) ** 2.2 * (.35 + .65 * np.abs(2 * u - 1) ** 3) - .55 * v * (1 - v))
            return p
        PP = []; NN = []; FF = []; o = 0; J = s.r.standard_normal((rows, segs + 1)) * jit if jit else np.zeros((rows, segs + 1))
        for i in range(rows):
            a = pt(i / rows) + nr * (t + J[i][:, None] * t); b = pt((i + 1) / rows) + nr * t * .12; a2 = pt(i / rows) + nr * t * (.10 if i else -.9)
            n = np.cross(b[-1] - a[0], b[0] - a[-1]); n = unit(n if n @ nr > 0 else -n); g = unit(ll + lr - ul - ur)
            q = np.arange(segs); w = segs + 1
            PP += [a, b, a2, a]; NN += [np.tile(n, (w, 1)), np.tile(n, (w, 1)), np.tile(unit(g + nr * .3), (w, 1)), np.tile(unit(g + nr * .3), (w, 1))]
            FF += [np.stack([q + o, q + o + 1, q + o + w + 1], -1), np.stack([q + o, q + o + w + 1, q + o + w], -1), np.stack([q + o + 2*w, q + o + 2*w + 1, q + o + 3*w + 1], -1), np.stack([q + o + 2*w, q + o + 3*w + 1, q + o + 3*w], -1)]; o += 4 * w
        P = np.concatenate(PP); N = np.concatenate(NN); F = np.concatenate(FF); ar = np.linalg.norm(np.cross(P[F[:, 1]] - P[F[:, 0]], P[F[:, 2]] - P[F[:, 0]]), axis=1); F = F[ar > 1e-10]
        tl = max(MATS[mat]['tile'], .01); V = unit(np.cross(nr, U)); uv = np.stack([P @ U, -(P @ V)], -1) / tl
        s.emit(P, N, _fixwind(P, F, N), mat, col, uv, U, tint=tint)
        if under and s.q < 2: d = nr * -.02; P = np.stack([ll + d, lr + d, ur + d, ul + d]); N = np.tile(-nr, (4, 1)); s.emit(P, N, _fixwind(P, [[0, 1, 2], [0, 2, 3]], N), *under)
        return s
    def rock(s, x, y, z, w, h, d, mat='rock', col=None, seed=None, n=2, rough=.22, flat=True, tint=None):
        if s.small(max(w, h, d)): return s
        V, F = ico(max(0, n - s.q)); r = np.random.default_rng(int(s.r.integers(1 << 30)) if seed is None else seed); K = r.standard_normal((7, 3)) * 1.6; ph = r.uniform(0, TAU, 7); D = 1 + rough * sum(np.sin(V @ K[i] + ph[i]) for i in range(7)) / 2.6; pl = unit(r.standard_normal((9, 3)))
        P = V * D[:, None]; 
        for p in pl: k = P @ p; c = .78; P = P - np.outer(np.maximum(k - c, 0) * .85, p)
        P = P * A(w, h, d) / 2; P[:, 1] = np.maximum(P[:, 1] + h * .32, -.03); fn = np.cross(P[F[:, 1]] - P[F[:, 0]], P[F[:, 2]] - P[F[:, 0]]); N = np.zeros_like(P); np.add.at(N, F.ravel(), np.repeat(fn, 3, 0)); N = unit(N); N = np.where((N * V).sum(-1, keepdims=True) < 0, -N, N)
        PP = P[F].reshape(-1, 3); fn = unit(fn); fn = np.where((fn * N[F].mean(1)).sum(-1, keepdims=True) < 0, -fn, fn); NN = unit(N[F].reshape(-1, 3) * (.8 if flat else 1.6) + np.repeat(fn, 3, 0)); ax = np.abs(fn).argmax(1); 
        UX = np.repeat(np.where(ax[:, None] == 0, A(0, 0, 1), A(1, 0, 0)), 3, 0); FF = np.arange(len(PP)).reshape(-1, 3)
        # uv plana por cara dominante
        t = MATS[mat]['tile']; a2 = np.repeat(ax, 3); uv = np.where((a2 == 0)[:, None], PP[:, [2, 1]], np.where((a2 == 1)[:, None], PP[:, [0, 2]], PP[:, [0, 1]])) / t * A(1, -1) + r.uniform(0, 1, 2)
        with s.at(x, y, z): return s.emit(PP, NN, _fixwind(PP, FF, NN), mat, col, uv, UX, tint=tint)
    def cloth(s, p00, p10, p11, p01, mat='linen', col=None, nu=6, nv=4, belly=(0, 0, 0), flag=0., uv=None):
        """tela con caida; flag = cuanto la mueve el viento en el borde lejano"""
        if s.q: nu, nv = max(1, nu // 2), max(1, nv // 2)
        u = np.linspace(0, 1, nu + 1)[None, :, None]; v = np.linspace(0, 1, nv + 1)[:, None, None]; P = (A(*p00) * (1 - u) + A(*p10) * u) * (1 - v) + (A(*p01) * (1 - u) + A(*p11) * u) * v; P = P + A(*belly) * (np.sin(np.pi * u) * np.sin(np.pi * (.15 + .85 * v) * .9))
        du = np.gradient(P, axis=1); dv = np.gradient(P, axis=0); N = unit(np.cross(du, dv)).reshape(-1, 3); P = P.reshape(-1, 3); i = (np.arange(nv)[:, None] * (nu + 1) + np.arange(nu)[None]).ravel(); F = np.concatenate([np.stack([i, i + 1, i + nu + 2], -1), np.stack([i, i + nu + 2, i + nu + 1], -1)]); g = (np.broadcast_to(u, (nv + 1, nu + 1, 1)).reshape(-1)) * flag
        q = None if uv is None else np.stack([np.broadcast_to(u, (nv + 1, nu + 1, 1)).reshape(-1), np.broadcast_to(v, (nv + 1, nu + 1, 1)).reshape(-1)], -1)
        for sg in (1, -1): s.emit(P + N * .002 * sg, N * sg, _fixwind(P, F, N * sg), mat, col, q, flag=g)
        return s
    # --- salida
    def build(s, ao=None):
        ps = s.parts; o = 0; F = []
        for p in ps: F.append(p['F'] + o); o += len(p['P'])
        g = lambda k: np.concatenate([p[k] for p in ps]); d = dict(P=g('P'), N=g('N'), T=g('T'), UV=g('UV'), C=g('C'), L=g('L'), G=g('G'), F=np.concatenate(F)); d['part'] = np.concatenate([np.full(len(p['P']), i) for i, p in enumerate(ps)])
        d['AO'] = np.ones(len(d['P'])); return d

_ic = {}
def ico(n):
    if n in _ic: return _ic[n]
    if n == 0:
        t = (1 + 5 ** .5) / 2; V = unit(np.array([[-1, t, 0], [1, t, 0], [-1, -t, 0], [1, -t, 0], [0, -1, t], [0, 1, t], [0, -1, -t], [0, 1, -t], [t, 0, -1], [t, 0, 1], [-t, 0, -1], [-t, 0, 1]], float)); F = np.array([[0,11,5],[0,5,1],[0,1,7],[0,7,10],[0,10,11],[1,5,9],[5,11,4],[11,10,2],[10,7,6],[7,1,8],[3,9,4],[3,4,2],[3,2,6],[3,6,8],[3,8,9],[4,9,5],[2,4,11],[6,2,10],[8,6,7],[9,8,1]])
    else:
        V, F = ico(n - 1); E = np.sort(np.concatenate([F[:, [0, 1]], F[:, [1, 2]], F[:, [2, 0]]]), 1); u, inv = np.unique(E, axis=0, return_inverse=True); inv = inv.ravel(); M = unit(V[u].mean(1)); k = len(F); a, b, c = inv[:k] + len(V), inv[k:2*k] + len(V), inv[2*k:] + len(V); F = np.concatenate([np.stack([F[:, 0], a, c], -1), np.stack([F[:, 1], b, a], -1), np.stack([F[:, 2], c, b], -1), np.stack([a, b, c], -1)]); V = np.concatenate([V, M])
    _ic[n] = (V, F); return _ic[n]

_H = None
def bake_ao(d, occ=None, rays=48, dist=.75, ground=True):
    """oclusion por vertice con embree; occ = malla oclusora (la de detalle completo)"""
    global _H
    from embreex import rtcore_scene as rs
    from embreex.mesh_construction import TriangleMesh
    occ = occ or d; P = occ['P'].astype(np.float32); F = occ['F'].astype(np.int32)
    if ground: g = 12.; n = len(P); P = np.concatenate([P, np.array([[-g, -.002, -g], [g, -.002, -g], [g, -.002, g], [-g, -.002, g]], np.float32)]); F = np.concatenate([F, np.array([[n, n+1, n+2], [n, n+2, n+3]], np.int32)])
    sc = rs.EmbreeScene(); TriangleMesh(sc, P[F])
    fn = np.cross(P[F[:, 1]] - P[F[:, 0]], P[F[:, 2]] - P[F[:, 0]])
    if _H is None:
        i = np.arange(rays) + .5; r = np.sqrt(i / rays); a = i * 2.399963; _H = np.stack([r * np.cos(a), r * np.sin(a), np.sqrt(1 - i / rays)], -1)
    N = d['N']; T = d['T']; V = np.cross(N, T); key = np.round(np.concatenate([d['P'], N * .25], 1), 3); _, ix, inv = np.unique(key, axis=0, return_index=True, return_inverse=True); inv = inv.ravel(); n = N[ix]; k = len(ix)
    D = _H[None, :, 0, None] * T[ix][:, None] + _H[None, :, 1, None] * V[ix][:, None] + _H[None, :, 2, None] * n[:, None]; O = np.repeat(d['P'][ix] + n * .004, len(_H), 0).astype(np.float32); D = D.reshape(-1, 3).astype(np.float32)
    h = sc.run(O, D, query='INTERSECT', output=1); t = h['tfar']; pid = h['primID']; hit = (pid >= 0) & (t < dist); back = np.zeros(len(t), bool); m = pid >= 0; back[m] = (fn[pid[m]] * D[m]).sum(-1) < 0       # sentido horario: normal invertida
    w = np.where(hit, 1 - (np.minimum(t, dist) / dist) ** 1.2, 0); w = w.reshape(k, -1).mean(1); bk = (back & hit).reshape(k, -1).mean(1) > .35
    ao = np.clip(1 - w * 1.12, .08, 1); ao = ao[inv]; bad = bk[inv] | (d['P'][:, 1] < -.004)
    pt = d['part']; cnt = np.bincount(pt, ~bad, pt.max() + 1); av = np.bincount(pt, ao * ~bad, pt.max() + 1) / np.maximum(cnt, 1); av[cnt == 0] = .55; ao = np.where(bad, av[pt], ao); d['AO'] = ao; return d

def pack(lods):
    """binario compacto: por LOD cabecera (n, m) y arreglos"""
    out = [np.array([len(lods)], np.uint32).tobytes()]
    for d in lods:
        n = len(d['P']); m = len(d['F']); idx = d['F'].astype(np.uint32); c = np.concatenate([d['C'], d['AO'][:, None]], 1)
        T = np.concatenate([d['T'], np.ones((n, 1))], 1); uv2 = np.stack([d['L'], d['G']], -1)
        out += [np.array([n, m], np.uint32).tobytes(), d['P'].astype('<f4').tobytes(), d['N'].astype('<f4').tobytes(), T.astype('<f4').tobytes(), d['UV'].astype('<f4').tobytes(), uv2.astype('<f4').tobytes(), (np.clip(c, 0, 1) * 255 + .5).astype(np.uint8).tobytes(), idx.tobytes()]
    return b''.join(out)
