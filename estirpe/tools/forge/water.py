"""Normales de oleaje y ruido repetible para nubes, terreno y espuma: python water.py <salida>"""
import sys, numpy as np
from PIL import Image
N = 512; r = np.random.default_rng(3); f = np.fft.fftfreq(N) * N; X, Y = np.meshgrid(f, f); K = np.hypot(X, Y); K[0, 0] = 1
def field(p, lo, hi, ani=0.): s = np.fft.fft2(r.normal(size=(N, N))); a = K ** -p * ((K >= lo) & (K <= hi)) * (1 + ani * (np.abs(X) / K)); z = np.real(np.fft.ifft2(s * a)); z -= z.mean(); return z / z.std()
z = field(1.1, 3, 90, 1.5) * 1.0 + field(.6, 40, 200) * .16; g = lambda a: np.roll(z, -1, a) - np.roll(z, 1, a); n = np.stack([-g(1) * 2.2, g(0) * 2.2, np.ones((N, N))], -1); n /= np.linalg.norm(n, axis=-1, keepdims=True)
Image.fromarray(((n * .5 + .5) * 255).astype(np.uint8)).save(sys.argv[1] + '/water_n.webp', quality=95)
c = [np.clip(field(p, lo, hi) * .19 + .5, 0, 1) for p, lo, hi in ((1.9, 2, 200), (1.5, 6, 220), (1.7, 1, 40), (.7, 40, 256))]; Image.fromarray((np.stack(c, -1) * 255).astype(np.uint8), 'RGBA').save(sys.argv[1] + '/noise.webp', lossless=True, exact=True)
