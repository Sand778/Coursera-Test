"""Atlas de hojas (4x4 celdas de 512 px) con transparencia y mapa de normales: python leaves.py <salida>"""
import sys, math, numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import gaussian_filter as gf
S = 1024; C = 512; r = np.random.default_rng(7); TAU = 2 * math.pi
def h(c): return np.array([int(c[i:i+2], 16) for i in (0, 2, 4)], float)
def mixc(a, b, t): return tuple(int(x) for x in np.clip(h(a) * (1 - t) + h(b) * t, 0, 255))
class Cell:
    def __init__(s, bg): s.a = Image.new('RGBA', (S, S), (*mixc(bg, bg, 0), 0)); s.d = ImageDraw.Draw(s.a); s.z = Image.new('L', (S, S), 0); s.dz = ImageDraw.Draw(s.z)
    def leaf(s, x, y, a, L, W, c1, c2, t, z, shape=1.0, vein=True):
        n = 9; u = np.linspace(0, 1, n); w = np.sin(np.pi * u ** (.8 / shape)) * W / 2; dx, dy = math.cos(a), math.sin(a); bend = (r.random() - .5) * .25 * L
        cx = x + dx * u * L - dy * bend * u * u; cy = y + dy * u * L + dx * bend * u * u; p1 = [(cx[i] - dy * w[i], cy[i] + dx * w[i]) for i in range(n)]; p2 = [(cx[i] + dy * w[i], cy[i] - dx * w[i]) for i in range(n)]; m = list(zip(cx, cy))
        s.d.polygon(p1 + m[::-1], fill=(*mixc(c1, c2, min(1, t * 1.12 + .06)), 255)); s.d.polygon(p2 + m[::-1], fill=(*mixc(c1, c2, max(0, t * .88 - .04)), 255)); s.dz.polygon(p1 + p2[::-1], fill=int(z))
        if vein and W > 8: s.d.line(m, fill=(*mixc(c1, c2, min(1, t + .25)), 255), width=max(1, int(W * .06)))
    def stem(s, pts, w, c): s.d.line(pts, fill=(*mixc(c, c, 0), 255), width=int(w), joint='curve'); s.dz.line(pts, fill=60, width=int(w))
def cluster(c1, c2, n, L, W, twig='4a3a26', rad=.44, shape=1.0, flat=1.0, spread=1.0, blossom=None):
    c = Cell(c1); mid = S / 2
    for i in range(9): a = i * TAU / 9 + r.random(); R = S * rad * r.uniform(.5, .85); c.stem([(mid, mid), (mid + math.cos(a) * R * .5 + r.normal() * 20, mid + math.sin(a) * R * .5 * flat + r.normal() * 20), (mid + math.cos(a) * R, mid + math.sin(a) * R * flat)], 7, twig)
    P = []
    for i in range(n): a = r.random() * TAU; R = S * rad * math.sqrt(r.random()) * (1 + .12 * math.sin(a * 5 + 1)); P.append((R, a))
    P.sort(key=lambda p: r.random() * .55 - p[0] / S * -.0 + r.random() * .2)
    for k, (R, a) in enumerate(P):
        f = k / n; x = mid + math.cos(a) * R; y = mid + math.sin(a) * R * flat; ang = a + r.normal() * .9 * spread; l = L * r.uniform(.7, 1.2)
        x = min(max(x, L * .8), S - L * .8); y = min(max(y, L * .8), S - L * .8)
        lit = np.clip(.10 + .62 * f + .22 * (1 - y / S) + r.normal() * .10, 0, 1); c.leaf(x - math.cos(ang) * l / 2, y - math.sin(ang) * l / 2, ang, l, W * r.uniform(.8, 1.2), c1, c2, lit, 70 + 170 * f, shape)
        if blossom and r.random() < .5: q = L * .42; c.d.ellipse((x - q, y - q, x + q, y + q), fill=(*mixc(blossom[0], blossom[1], lit), 255)); c.dz.ellipse((x - q, y - q, x + q, y + q), fill=int(90 + 160 * f))
    return c
def pine():
    c = Cell('1f3a20')
    for b in range(15):
        t = b / 14; x0 = S * .5; y0 = S * (.05 + .1 * t)
        for sg in (-1, 1):
            L = S * (.47 - .06 * abs(t - .3)); a0 = math.pi / 2 - sg * (1.35 - t * 1.15) + r.normal() * .05; p = [(x0, y0)]
            for k in range(1, 15): a0 += (math.pi / 2 - a0) * .035; p.append((p[-1][0] + math.cos(a0) * L / 14, p[-1][1] + math.sin(a0) * L / 14))
            c.stem(p, 7, '4b3a28')
            for k in range(2, 60):
                u = k / 60 * 14; i = min(int(u), 13); f = u - i; x = p[i][0] * (1 - f) + p[i + 1][0] * f; y = p[i][1] * (1 - f) + p[i + 1][1] * f; d = math.atan2(p[i + 1][1] - p[i][1], p[i + 1][0] - p[i][0])
                for q in (-1, 1): l = S * .056 * r.uniform(.7, 1.15) * (1.1 - .5 * k / 60); c.leaf(x, y, d + q * r.uniform(.45, .95), l, 8.5, '1c3a22', '6f9a58', np.clip(.1 + .5 * r.random() + .32 * k / 60, 0, 1), 60 + 180 * r.random(), 1, False)
    return c
def palm():
    c = Cell('3c5a24'); p = [(S * .5 + 6 * math.sin(t * 3), S * (.02 + .95 * t)) for t in np.linspace(0, 1, 30)]; c.stem(p, 14, '8a8a4a')
    for k in range(4, 118):
        t = k / 120; x = S * .5; y = S * (.02 + .95 * t); w = S * .44 * math.sin(math.pi * min(1, .14 + t * .84)) ** .7
        for q in (-1, 1): c.leaf(x, y, math.pi / 2 - q * (1.12 - .55 * t + r.normal() * .05), w * r.uniform(.88, 1.05), 17, '35561f', '9db752', np.clip(.35 + .4 * r.random() + .1 * q, 0, 1), 90 + 120 * r.random(), 1.0)
    return c
def blades(n, c1, c2, hmin, hmax, w, spread=.42, tip=None, lean=.35):
    c = Cell(c1)
    for k in range(n):
        x = S * (.5 + r.normal() * spread * .42); x = min(max(x, S * .06), S * .94); H = S * r.uniform(hmin, hmax); a = r.normal() * lean + (x / S - .5) * .7; m = 10; u = np.linspace(0, 1, m); px = x + np.sin(a) * H * u ** 1.7 * .9; py = S * .998 - np.cos(a * .75) * H * u; px = np.clip(px, 6, S - 6); ww = w * r.uniform(.7, 1.3) * (1 - u ** 1.6) + 1
        t = np.clip(k / n * .55 + r.normal() * .12 + .2, 0, 1)
        for i in range(m - 1): g = .45 + .55 * u[i]; col = mixc(c1, c2, t); c.d.polygon([(px[i] - ww[i] / 2, py[i]), (px[i] + ww[i] / 2, py[i]), (px[i+1] + ww[i+1] / 2, py[i+1]), (px[i+1] - ww[i+1] / 2, py[i+1])], fill=(*[int(q * g) for q in col], 255)); c.dz.polygon([(px[i] - ww[i] / 2, py[i]), (px[i] + ww[i] / 2, py[i]), (px[i+1] + ww[i+1] / 2, py[i+1]), (px[i+1] - ww[i+1] / 2, py[i+1])], fill=int(80 + 160 * k / n))
        if tip: tip(c, px[-1], py[-1], a, k)
    return c
def flower_tip(c, x, y, a, k):
    if k % 3: return
    p = [('d9d2ee', '8a6fc0'), ('f4e6a0', 'e8b83a'), ('f3c9c0', 'd0483a'), ('ffffff', 'dfe6ee')][(k // 3) % 4]; R = S * .032
    for j in range(7): b = j * TAU / 7; q = R * .62; X = x + math.cos(b) * R; Y = max(y, R * 2) + math.sin(b) * R; c.d.ellipse((X - q, Y - q, X + q, Y + q), fill=(*mixc(*p, .25 + .5 * r.random()), 255)); c.dz.ellipse((X - q, Y - q, X + q, Y + q), fill=220)
    q = R * .5; Y = max(y, R * 2); c.d.ellipse((x - q, Y - q, x + q, Y + q), fill=(*mixc('e8b83a', 'b0702a', .3), 255))
def reed_tip(c, x, y, a, k):
    if k % 2: return
    c.d.rounded_rectangle((x - 9, max(y, 0) - 4, x + 9, y + 110), 9, fill=(*mixc('6a4526', '8a5c34', r.random()), 255)); c.dz.rounded_rectangle((x - 9, max(y, 0) - 4, x + 9, y + 110), 9, fill=230)
def bigleaf(n, L, W, c1, c2):
    c = Cell(c1)
    for k in range(n): a = -math.pi / 2 + (k / (n - 1) - .5) * 2.6 + r.normal() * .08; l = min(L * S * r.uniform(.8, 1.0), S * .46 / max(abs(math.cos(a)), .3), S * .95); c.stem([(S / 2, S * .98), (S / 2 + math.cos(a) * l * .3, S * .98 + math.sin(a) * l * .3)], 9, '6a8a3a'); c.leaf(S / 2 + math.cos(a) * l * .2, S * .98 + math.sin(a) * l * .2, a, l * .8, W * S, c1, c2, .25 + .5 * r.random(), 90 + 140 * r.random(), 1.1)
    return c
def twigs():
    c = Cell('5a4a38')
    def rec(x, y, a, L, w, d):
        X = x + math.cos(a) * L; Y = y + math.sin(a) * L; c.stem([(x, y), (X, Y)], w, '6a5844')
        if d: [rec(X, Y, a + q * r.uniform(.25, .6), L * r.uniform(.62, .8), max(2, w * .62), d - 1) for q in (-1, 1)] + ([rec(X, Y, a + r.normal() * .1, L * .7, max(2, w * .6), d - 1)] if r.random() < .5 else [])
    rec(S / 2, S * .99, -math.pi / 2, S * .22, 20, 6); return c
def ground_():
    c = Cell('4a6a2c')
    for k in range(420): x = S * r.uniform(.08, .92); y = S * r.uniform(.08, .92); a = r.random() * TAU; [c.leaf(x, y, a + j * TAU / 3, 34, 28, '3f5f26', '86a648', np.clip(.2 + .6 * r.random(), 0, 1), 60 + 180 * k / 420, 1.2) for j in range(3)] if math.hypot(x / S - .5, y / S - .5) < .46 else 0
    return c
CE = [lambda: cluster('24401a', '8fae4c', 620, 74, 40), lambda: cluster('3a5a22', 'b4c95e', 760, 54, 34, '9a9488'), pine, palm, lambda: blades(150, '3f6322', 'a6bd5a', .35, .97, 20), lambda: blades(120, '7a6a38', 'dcc684', .35, .97, 15), lambda: blades(110, '40641f', '9ab652', .35, .85, 14, tip=flower_tip), lambda: bigleaf(17, .92, .15, '1f4a1e', '6fa03f'),
      lambda: cluster('4a5a26', 'a9b45e', 900, 34, 15, '6a5238', flat=.52), lambda: blades(60, '4a6a30', 'a9b468', .6, .97, 17, tip=reed_tip, lean=.12), lambda: cluster('2a441c', '86a24a', 900, 46, 25), lambda: cluster('1c3420', '5f8048', 1500, 44, 11, spread=.6), lambda: bigleaf(9, .97, .24, '2a5a22', '94bf4f'), lambda: cluster('4a3a2a', 'f3d7de', 320, 40, 22, '4a3a2e', blossom=('d998ab', 'fff0f3')), twigs, ground_]
if __name__ == '__main__':
    A = np.zeros((C * 4, C * 4, 4), np.uint8); Nn = np.zeros((C * 4, C * 4, 3), np.uint8)
    for i, f in enumerate(CE):
        c = f(); a = np.asarray(c.a, np.float32); al = a[..., 3:] / 255; col = a[..., :3] * al; m = al[..., 0].copy(); cc = col.copy()
        for s_ in (3, 9, 27, 80):       # sangrado de color para que los bordes no salgan oscuros
            bl = gf(col, (s_, s_, 0)); bw = gf(m, s_)[..., None]; w = al if s_ == 3 else ww; cc = cc if s_ == 3 else cc; fill = bl / np.maximum(bw, 1e-4); k = (1 - w) * np.clip(bw * 30, 0, 1); cc = cc + fill * k; ww = np.clip(w + k, 0, 1)
        out = np.concatenate([np.clip(cc / np.maximum(ww, 1e-3), 0, 255), al * 255], -1).astype(np.uint8); y, x = i // 4 * C, i % 4 * C; A[y:y+C, x:x+C] = np.asarray(Image.fromarray(out, 'RGBA').resize((C, C), Image.BOX))
        z = np.asarray(c.z.filter(ImageFilter.GaussianBlur(2.2)), np.float32) / 255 * 26; gx = np.gradient(z, axis=1); gy = np.gradient(z, axis=0); n = np.stack([-gx, gy, np.ones_like(gx)], -1); n /= np.linalg.norm(n, axis=-1, keepdims=True); Nn[y:y+C, x:x+C] = np.asarray(Image.fromarray(((n * .5 + .5) * 255).astype(np.uint8)).resize((C, C), Image.BOX))
    o = sys.argv[1]; Image.fromarray(A, 'RGBA').save(o + '/leaf_a.webp', quality=92, alpha_quality=95, exact=True, method=5); Image.fromarray(Nn).save(o + '/leaf_n.webp', quality=90, method=5)
    if len(sys.argv) > 2: b = Image.new('RGB', (2048, 2048), (150, 150, 140)); im = Image.fromarray(A, 'RGBA'); b.paste(im, (0, 0), im); b.resize((1200, 1200)).save(sys.argv[2])
