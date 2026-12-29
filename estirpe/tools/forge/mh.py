"""Lectura del cuerpo base de MakeHuman (CC0) empaquetado en el paquete npm 'ara3d-data'. MH=<carpeta assets>"""
import gzip, json, struct, os, numpy as np
D = os.environ.get('MH', '')
_T = {'Uint32Array': 'u4', 'Uint16Array': 'u2', 'Uint8Array': 'u1', 'Float32Array': 'f4', 'Int32Array': 'i4'}
def pack(p):
    b = open(os.path.join(D, p), 'rb').read()
    if b[:2] == b'\x1f\x8b': b = gzip.decompress(b)
    n = struct.unpack('<I', b[4:8])[0]; j = json.loads(b[8:8 + n]); o = 8 + n; A = {}
    for a in j['arrays']: A[a['name']] = np.frombuffer(b, _T[a['type']], a['length'], o + a['offset'])
    return j['meta'], A
bm, B = pack('base.pack'); P0 = B['positions'].reshape(-1, 3).astype(float); FV = B['faceVerts'].reshape(-1, 4).astype(int); FU = B['faceUVs'].reshape(-1, 4).astype(int); UV = B['uvs'].reshape(-1, 2).astype(float); REG = B['regions']
tm, TA = pack('targets.pack')
def _i16(a): return (TA[a + 'lo'].astype(np.uint16) | (TA[a + 'hi'].astype(np.uint16) << 8)).view(np.int16).astype(float)
TX = np.stack([_i16(a) for a in 'xyz'], 1)
def tgt(name, k=1.0):
    s, c, q = tm['targets'][name]; d = np.zeros_like(P0); d[np.cumsum(TA['idx'][s:s + c].astype(np.int64))] = ((np.cumsum(TX[s:s + c].astype(np.int64), 0) + 32768 & 65535) - 32768) * q * k; return d
def lr(name, k=1.0): return tgt(name.replace('*', 'l'), k) + tgt(name.replace('*', 'r'), k)
class Proxy:
    def __init__(s, f):
        s.m, A = pack('proxies/' + f + '.pack'); n = s.m['vertexCount']; s.r = A['refs'].reshape(n, 3).astype(int); s.w = A['weights'].reshape(n, 3).astype(float); s.o = A['offsets'].reshape(n, 3).astype(float)
        s.uv = A['uvs'].reshape(-1, 2).astype(float); fs = A['faceSizes']; v = A['faceVerts'].astype(int); u = A['faceUVs'].astype(int); s.F = []; s.U = []
        if len(v) == 4 * len(fs): s.F = v.reshape(-1, 4); s.U = u.reshape(-1, 4)
        else:
            i = np.concatenate([[0], np.cumsum(fs.astype(int))]); q = [[*v[a:b], *([v[b - 1]] * (4 - (b - a)))] for a, b in zip(i, i[1:])]; w = [[*u[a:b], *([u[b - 1]] * (4 - (b - a)))] for a, b in zip(i, i[1:])]; s.F = np.array(q); s.U = np.array(w)
        s.dele = A['deleteVerts'].astype(int) if 'deleteVerts' in A else np.zeros(0, int)
    def fit(s, V):
        sc = np.array([abs(V[q[0], k] - V[q[1], k]) / q[2] if q else 1. for k, q in enumerate(s.m.get('scale') or [None] * 3)])
        return (V[s.r] * s.w[..., None]).sum(1) + s.o * sc
def tris(F): F = np.asarray(F); t = np.concatenate([F[:, [0, 1, 2]], F[:, [0, 2, 3]]]); return t
def macro(eth='caucasian', g='male', age='young', mus='averagemuscle', wt='averageweight'):
    return tgt(f'macrodetails/{eth}-{g}-{age}') + tgt(f'macrodetails/universal-{g}-{age}-{mus}-{wt}')
