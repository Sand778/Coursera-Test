"""Texturas de personas: MH=<assets> python human_tex.py ../../art/human"""
import sys, os, json, numpy as np
from PIL import Image
from multiprocessing import Pool
from scipy.ndimage import gaussian_filter as gf, distance_transform_edt as edt
OUT = sys.argv[1]; D = os.environ['MH'] + '/textures/'; lin = lambda a: np.where(a <= .04045, a / 12.92, ((a + .055) / 1.055) ** 2.4); srg = lambda a: np.where(a <= .0031308, a * 12.92, 1.055 * np.clip(a, 0, None) ** (1 / 2.4) - .055)
rd = lambda f, m='RGB': np.asarray(Image.open(D + f).convert(m)) / 255.
BOX = (.641, .149, .994, .818)   # isla de la cabeza en la textura original (u0,v0,u1,v1)
def sv(a, n, q=93): Image.fromarray((np.clip(a, 0, 1) * 255 + .5).astype('u1')).save(f'{OUT}/{n}.webp', quality=q, method=4, exact=True)
cat = lambda i: next(o['material']['diffuse'] for o in json.load(open(os.environ['MH'] + '/catalog.json'))['outfits'] if o['id'] == i)
def fill(a):  # extiende el color bajo lo transparente para que los niveles pequenos no se ensucien
    i = edt(a[..., 3] < .5, return_distances=False, return_indices=True); b = a.copy(); b[..., :3] = a[..., :3][i[0], i[1]]; return b
def job(j):
    k = j[0]
    if k == 'skin':
        _, i, f, uv = j; a = lin(rd(f)); H, W = a.shape[:2]; mean = np.median(a[((1 - uv[:, 1]) * H).astype(int), (uv[:, 0] * W).astype(int)], 0); c = Image.fromarray((np.clip(srg(np.clip(a / mean * .42, 0, 1)), 0, 1) * 255).astype('u1')); b = c.crop((int(BOX[0] * W), int((1 - BOX[3]) * H), int(BOX[2] * W), int((1 - BOX[1]) * H))).resize((1024, 1024), Image.LANCZOS); b.save(f'{OUT}/skin{i}.webp', quality=92, method=4); return f, srg(mean).round(3).tolist()
    if k == 'hair':
        a = rd(j[2], 'RGBA').copy(); g = a[..., :3].mean(2); m = a[..., 3] > .6; g = g / max(.05, np.median(g[m])) * .55; hi = gf(g, 6); g = np.clip(.55 + (g - hi) * 1.25 + (hi - .55) * .55, .04, 1); a[..., :3] = g[..., None]; sv(fill(a), 'hair_' + j[1]); return
    if k == 'cloth': a = rd(j[2]); sv(a, 'cloth_' + j[1]); return
if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True); import mh; from human import isl, HI, SCALP, LIP, NOS, TEXW
    m = (isl == HI) & (SCALP[mh.FV].max(1) < .02) & ~LIP[mh.FV].any(1) & ~NOS[mh.FV].any(1) & (TEXW[mh.FV].min(1) > .95); uv = mh.UV[mh.FU[m]].mean(1); J = []; i = 0
    for e in ('caucasian', 'asian', 'african'):
        for a in ('young', 'middleage', 'old'):
            for g in ('male', 'female'): J.append(('skin', i, f'skin_{a}_{e}_{g}.jpg', uv)); i += 1
    for n in ('short01', 'short02', 'short03', 'short04', 'bob01', 'long01', 'culturalibre_hair_01', 'culturalibre_hair_02', 'afro01', 'ponytail01', 'braid01', 'rehmanpolanski_hair_bun_brown', 'toigo_blunt_bob', 'toigo_blunt_bob_with_bangs'): J.append(('hair', n, f'hair_{n}_dye.png'))
    for n, f in (('tunic', 'outfit_wdg_mycenaean_tunic_dye.jpg'), ('kimono', 'outfit_mindfront_kimono_dye.jpg'), ('bowtie', cat('toigo_suit_with_jacket_and_bowtie')), ('suit', 'outfit_male_elegantsuit01.jpg'), ('fsuit', cat('toigo_female_suit'))): J.append(('cloth', n, f))
    K = sys.argv[2:]; J = [j for j in J if not K or j[0] in K]
    with Pool(4) as p:
        for r in p.imap(job, J):
            if r: print(*r)
    if K and 'eye' not in K: sys.exit()
    # ojos (11 colores), cejas (12) y pestanas (2) en tiras
    E = ['blackbrown', 'darkbrown', 'brown', 'brownlight', 'green', 'grey', 'bluegreen', 'blue', 'deepblue', 'lightblue', 'ice']
    for i, e in enumerate(E): Image.open(D + f'eyes_{e}.png').convert('RGBA').resize((512, 512), Image.LANCZOS).save(f'{OUT}/eye{i}.webp', quality=92, method=4, exact=True)
    for i in range(12): sv(fill(rd(f'eyebrows_eyebrow{i + 1:03d}.png', 'RGBA')), f'browt{i}')
    for i in range(2): sv(fill(rd(f'eyelashes_eyelashes0{i + 1}.png', 'RGBA')), f'lasht{i}')
    # mechones: 4 variantes de 256x512
    rn = np.random.default_rng(5); A = np.zeros((512, 1024)); G = np.full((512, 1024), .5); y = np.arange(512); t = y / 511
    for c in range(4):
        for s in range(46 if c < 3 else 30):
            x0 = rn.uniform(24, 232); x1 = 128 + (x0 - 128) * rn.uniform(.25, .9) + rn.normal(0, 14); ln = rn.uniform(.62, 1.0); w = rn.uniform(3.0, 7.0); x = x0 + (x1 - x0) * t ** 1.4 + np.sin(t * rn.uniform(2, 7) + rn.uniform(0, 6)) * rn.uniform(1, 7) * t; g = rn.uniform(.35, .85)
            for k in range(-6, 7):
                xi = np.clip((x + k).astype(int), 4, 251) + c * 256; cov = np.clip(w / 2 * (1 - .65 * t / ln) + .5 - np.abs(xi - c * 256 - x), 0, 1) * (t < ln) * np.clip((ln - t) * 9, 0, 1); G[y, xi] = G[y, xi] * (1 - cov) + g * cov * (1 - abs(k) * .05); A[y, xi] = np.maximum(A[y, xi], cov)
    a = np.dstack([G, G, G, A]); sv(fill(a), 'hair_strand')
    print(sum(os.path.getsize(f'{OUT}/{f}') for f in os.listdir(OUT) if f.endswith('.webp')) // 1024, 'KB')
