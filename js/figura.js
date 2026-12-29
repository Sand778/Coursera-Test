// Maniquí 3D ligero: esqueleto con cinemática inversa dibujado en un <canvas>.
// Ejes: x = hacia donde mira la persona, y = arriba, z = su derecha. Unidades: metros
// para una persona de 1.75 m.

const M = {
  tibia: 0.43, muslo: 0.43, cadera: 0.09, columna: 0.25,
  hombro: 0.18, brazo: 0.29, antebrazo: 0.26, mano: 0.09,
};

const TONO = {
  colchoneta: '#4a74ee', borde: '#6d90f7', sombra: '#1539a3', pared: 'rgba(255,255,255,.13)',
  contorno: '#17399b', cuerpo: '#c3d0f7', luz: '#ffffff', pelo: '#10204f', peloLuz: '#22377a',
  musculo: '#d8370f', musculoLuz: '#ff6b3f', rueda: '#10204f', marco: '#ff6b3f',
};

// ---- vectores ----
const sum = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
const res = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
const esc = (a, k) => [a[0] * k, a[1] * k, a[2] * k];
const pto = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const mod = (a) => Math.hypot(a[0], a[1], a[2]);
const uni = (a) => { const m = mod(a) || 1; return [a[0] / m, a[1] / m, a[2] / m]; };
const mez = (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t];
const mas = (a, ...kv) => { let r = a; for (let i = 0; i < kv.length; i += 2) r = sum(r, esc(kv[i], kv[i + 1])); return r; };
const RAD = Math.PI / 180;
const giraX = ([x, y, z], g) => { const c = Math.cos(g * RAD), s = Math.sin(g * RAD); return [x, y * c - z * s, y * s + z * c]; };
const giraY = ([x, y, z], g) => { const c = Math.cos(g * RAD), s = Math.sin(g * RAD); return [x * c + z * s, y, z * c - x * s]; };
const giraZ = ([x, y, z], g) => { const c = Math.cos(g * RAD), s = Math.sin(g * RAD); return [x * c + y * s, y * c - x * s, z]; };

function mezDir(a, b, t) {
  const la = mod(a), lb = mod(b), ua = uni(a), ub = uni(b);
  const ang = Math.acos(Math.max(-1, Math.min(1, pto(ua, ub))));
  if (ang < 0.01) return mez(a, b, t);
  const s = Math.sin(ang) || 1e-6;
  const d = sum(esc(ua, Math.sin((1 - t) * ang) / s), esc(ub, Math.sin(t * ang) / s));
  return esc(uni(d), la + (lb - la) * t);
}

// ---- poses ----
// p: pelvis · a: inclinación de la pelvis (0 de pie, 90 boca abajo, -90 boca arriba)
// b: inclinación del pecho · l: inclinación lateral · lb: lateral del pecho · tw: giro del pecho
// y: giro de todo el cuerpo · n: cabeza hacia el pecho (+) o atrás (-)
// h/hL/hR: muñecas en el mundo · hs/hsL/hsR: muñecas respecto al hombro
// f/fL/fR: tobillos · e/k: hacia dónde apuntan codos/rodillas · t: punta del pie
// Las claves sin L/R valen para ambos lados; la z se refleja sola en la izquierda.
const refl = (v) => [v[0], v[1], -v[2]];
const lado = (p, k, s) => p[k + s] ?? (p[k] ? (s === 'R' ? p[k] : refl(p[k])) : undefined);

export function espejo(p) {
  const q = { ...p };
  for (const k of ['h', 'hs', 'f', 'e', 'k', 't', 'm']) {
    delete q[k + 'L']; delete q[k + 'R'];
    if (p[k + 'L']) q[k + 'R'] = refl(p[k + 'L']);
    if (p[k + 'R']) q[k + 'L'] = refl(p[k + 'R']);
  }
  for (const k of ['l', 'lb', 'tw', 'y']) if (p[k] !== undefined) q[k] = -p[k];
  if (p.p) q.p = refl(p.p);
  return q;
}

function normaliza(p) {
  const r = {
    p: p.p ?? [0, 0.94, 0], a: p.a ?? 0, l: p.l ?? 0, y: p.y ?? 0, tw: p.tw ?? 0, n: p.n ?? 0,
  };
  r.b = p.b ?? r.a; r.lb = p.lb ?? r.l;
  for (const s of ['L', 'R']) {
    // Manda lo más específico: hR > hsR > hs > h > brazo colgando.
    if (p['h' + s]) r['h' + s] = p['h' + s];
    else if (p['hs' + s] || p.hs) r['hs' + s] = lado(p, 'hs', s);
    else if (p.h) r['h' + s] = lado(p, 'h', s);
    else r['hs' + s] = [0.03, -0.53, s === 'R' ? 0.05 : -0.05];
    r['f' + s] = lado(p, 'f', s) ?? [0, 0.08, s === 'R' ? 0.1 : -0.1];
    for (const k of ['e', 'k', 't', 'm']) r[k + s] = lado(p, k, s);
  }
  return r;
}

function marco(a, l, y, tw) {
  const g = (v) => giraY(giraZ(giraX(giraY(v, tw), l), a), y);
  return { u: g([0, 1, 0]), f: g([1, 0, 0]), r: g([0, 0, 1]) };
}

function dosHuesos(S, T, l1, l2, polo) {
  const v = res(T, S), d = Math.max(Math.abs(l1 - l2) + 0.01, Math.min(mod(v), l1 + l2 - 0.002));
  const dir = uni(v), a = (l1 * l1 - l2 * l2 + d * d) / (2 * d), h = Math.sqrt(Math.max(0, l1 * l1 - a * a));
  let q = res(polo, esc(dir, pto(polo, dir)));
  if (mod(q) < 0.02) q = res([0.3, 1, 0.1], esc(dir, pto([0.3, 1, 0.1], dir)));
  q = uni(q);
  return { j: mas(S, dir, a, q, h), fin: mas(S, dir, d), q };
}

export function esqueleto(n) {
  const P = n.p, bp = marco(n.a, n.l, n.y, 0), bc = marco(n.b, n.lb, n.y, n.tw);
  const mid = mas(P, bp.u, M.columna), C = mas(mid, bc.u, M.columna);
  const cu = uni(mas(esc(bc.u, Math.cos(n.n * RAD)), bc.f, Math.sin(n.n * RAD)));
  const cf = uni(mas(esc(bc.f, Math.cos(n.n * RAD)), bc.u, -Math.sin(n.n * RAD)));
  const J = { P, mid, C, bp, bc, cu, cf, cabeza: mas(C, cu, 0.225), lados: {} };
  for (const s of ['L', 'R']) {
    const g = s === 'R' ? 1 : -1;
    const cad = mas(P, bp.r, M.cadera * g), hom = mas(C, bc.r, M.hombro * g);
    const T = n['h' + s] ?? sum(hom, n['hs' + s]);
    const br = dosHuesos(hom, T, M.brazo, M.antebrazo, n['e' + s] ?? mas(esc(bc.f, -1), bc.r, 0.35 * g, bc.u, -0.3));
    const pi = dosHuesos(cad, n['f' + s], M.muslo, M.tibia, n['k' + s] ?? mas(giraY([1, 0, 0], n.y), bp.r, 0.12 * g));
    const da = uni(res(br.fin, br.j));
    const plano = giraY([1, 0, 0], n.y);
    const md = n['m' + s] ? uni(n['m' + s]) : T[1] < 0.13 ? plano : da;
    const t = uni(n['t' + s] ?? plano);
    const dp = uni(res(pi.fin, pi.j));
    let suela = res(dp, esc(t, pto(dp, t)));
    suela = mod(suela) < 0.25 ? esc(bp.f, -0.4) : uni(suela);
    J.lados[s] = {
      cad, hom, codo: br.j, mun: br.fin, mano: mas(br.fin, md, M.mano), qb: br.q,
      rod: pi.j, tob: pi.fin, qp: pi.q,
      talon: mas(pi.fin, suela, 0.045, t, -0.035), punta: mas(pi.fin, suela, 0.05, t, 0.15),
    };
  }
  return J;
}

function mezcla(A, B, t) {
  const r = {};
  for (const k of ['a', 'b', 'l', 'lb', 'y', 'tw', 'n']) r[k] = A[k] + (B[k] - A[k]) * t;
  r.p = mez(A.p, B.p, t);
  for (const s of ['L', 'R']) {
    r['f' + s] = mez(A['f' + s], B['f' + s], t);
    const ha = A['h' + s], hb = B['h' + s];
    if (!ha && !hb) r['hs' + s] = mezDir(A['hs' + s], B['hs' + s], t);
    else r['h' + s] = mez(ha ?? esqueleto(A).lados[s].mun, hb ?? esqueleto(B).lados[s].mun, t);
    for (const k of ['e', 'k', 't', 'm']) {
      const u = A[k + s], v = B[k + s];
      if (u && v) r[k + s] = mezDir(u, v, t);
      else if (k === 't' && (u || v)) r[k + s] = mezDir(u ?? giraY([1, 0, 0], A.y), v ?? giraY([1, 0, 0], B.y), t);
      else r[k + s] = t < 0.5 ? u : v;
    }
  }
  return r;
}

const suave = (t) => t * t * (3 - 2 * t);

// anim = { c: [[pose, segundos hasta la siguiente, pausa en la pose], …], espejo, cam, pared, clave }
export function prepara(anim) {
  let c = anim.c;
  if (anim.espejo) c = [...c, ...c.map(([p, t, h]) => [espejo(p), t, h])];
  const claves = c.map(([p, t = 1, h = 0]) => ({ n: normaliza(p), t, h }));
  const dur = claves.reduce((s, k) => s + k.t + k.h, 0);
  return { claves, dur, cam: anim.cam ?? [35, 12], pared: anim.pared, bici: anim.bici, clave: anim.clave ?? 1 };
}

export function poseEn(pr, seg) {
  if (pr.claves.length === 1) return esqueleto(pr.claves[0].n);
  let t = ((seg % pr.dur) + pr.dur) % pr.dur;
  for (let i = 0; i < pr.claves.length; i++) {
    const k = pr.claves[i];
    if (t < k.h) return esqueleto(k.n);
    t -= k.h;
    if (t < k.t) return esqueleto(mezcla(k.n, pr.claves[(i + 1) % pr.claves.length].n, suave(t / k.t)));
    t -= k.t;
  }
  return esqueleto(pr.claves[0].n);
}

export function tiempoClave(pr) {
  let t = 0;
  for (let i = 0; i < Math.min(pr.clave, pr.claves.length - 1); i++) t += pr.claves[i].h + pr.claves[i].t;
  return t + pr.claves[Math.min(pr.clave, pr.claves.length - 1)].h * 0.5;
}

// ---- volumen del cuerpo ----
function piezas(J, musculos, bici) {
  const v = [], m = new Set(musculos), { bp, bc, P, mid, C } = J;
  const cap = (a, ra, b, rb, tono = 'cuerpo', z = 0) => v.push({ c: [[a, ra], [b, rb]], tono, z });
  // torso
  v.push({ c: [[J.lados.L.hom, 0.062], [J.lados.R.hom, 0.062], [mas(C, bc.u, -0.13, bc.r, 0.07, bc.f, 0.02), 0.1], [mas(C, bc.u, -0.13, bc.r, -0.07, bc.f, 0.02), 0.1], [mid, 0.105]], tono: 'cuerpo', z: 0 });
  v.push({ c: [[mid, 0.105], [mas(P, bp.r, 0.06), 0.1], [mas(P, bp.r, -0.06), 0.1]], tono: 'cuerpo', z: -0.002 });
  cap(mas(C, bc.u, 0.02), 0.05, mas(C, J.cu, 0.14), 0.045);
  // cabeza y pelo (para distinguir la cara de la nuca)
  cap(mas(J.cabeza, J.cf, 0.012, J.cu, 0.02), 0.092, mas(J.cabeza, J.cf, 0.018, J.cu, -0.045), 0.074);
  cap(mas(J.cabeza, J.cf, -0.028, J.cu, 0.036), 0.093, mas(J.cabeza, J.cf, -0.05, J.cu, -0.02), 0.07, 'pelo', -0.004);
  for (const s of ['L', 'R']) {
    const o = J.lados[s], g = s === 'R' ? 1 : -1;
    cap(o.hom, 0.056, o.codo, 0.04); cap(o.codo, 0.041, o.mun, 0.028); cap(o.mun, 0.03, o.mano, 0.022);
    cap(o.cad, 0.088, o.rod, 0.055); cap(o.rod, 0.055, o.tob, 0.036); cap(o.talon, 0.036, o.punta, 0.026, 'cuerpo', 0.004);
    const M2 = (a, ra, b, rb) => cap(a, ra, b, rb, 'musculo', 0.03);
    if (m.has('pecho')) M2(mas(C, bc.u, -0.09, bc.f, 0.075, bc.r, 0.05 * g), 0.058, mas(C, bc.u, -0.07, bc.f, 0.055, bc.r, 0.12 * g), 0.045);
    if (m.has('espalda')) M2(mas(C, bc.u, -0.05, bc.f, -0.05, bc.r, 0.1 * g), 0.05, mas(mid, bc.u, 0.03, bc.f, -0.055, bc.r, 0.05 * g), 0.045);
    if (m.has('hombros')) M2(mas(o.hom, uni(res(o.codo, o.hom)), 0.0), 0.06, mas(o.hom, uni(res(o.codo, o.hom)), 0.08), 0.045);
    const vb = uni(res(o.codo, o.hom)), vm = uni(res(o.rod, o.cad)), vt = uni(res(o.tob, o.rod));
    if (m.has('triceps')) M2(mas(o.hom, vb, 0.1, o.qb, 0.018), 0.034, mas(o.hom, vb, 0.23, o.qb, 0.01), 0.03);
    if (m.has('biceps')) M2(mas(o.hom, vb, 0.1, o.qb, -0.018), 0.034, mas(o.hom, vb, 0.23, o.qb, -0.01), 0.03);
    if (m.has('oblicuos')) M2(mas(mid, bc.u, 0.05, bc.r, 0.085 * g, bc.f, 0.03), 0.034, mas(P, bp.u, 0.09, bp.r, 0.085 * g, bp.f, 0.03), 0.036);
    if (m.has('gluteos')) M2(mas(P, bp.f, -0.055, bp.r, 0.065 * g, bp.u, 0.03), 0.066, mas(o.cad, vm, 0.06, bp.f, -0.045), 0.066);
    if (m.has('cuadriceps')) M2(mas(o.cad, vm, 0.12, o.qp, 0.026), 0.056, mas(o.cad, vm, 0.36, o.qp, 0.014), 0.043);
    if (m.has('isquios')) M2(mas(o.cad, vm, 0.12, o.qp, -0.028), 0.052, mas(o.cad, vm, 0.36, o.qp, -0.014), 0.04);
    if (m.has('aductores')) M2(mas(o.cad, vm, 0.08, bp.r, -0.045 * g), 0.045, mas(o.cad, vm, 0.32, bp.r, -0.025 * g), 0.036);
    if (m.has('pantorrillas')) M2(mas(o.rod, vt, 0.07, o.qp, -0.016), 0.042, mas(o.rod, vt, 0.23, o.qp, -0.01), 0.034);
    if (m.has('flexcadera')) M2(mas(o.cad, bp.f, 0.06, bp.u, 0.03), 0.042, mas(o.cad, vm, 0.11, o.qp, 0.045), 0.042);
  }
  if (bici) {
    const tubo = (x1, y1, x2, y2, z1 = 0, z2 = 0, t = 'marco', ra = 0.016) => cap([x1, y1, z1], ra, [x2, y2, z2], ra, t);
    for (const cx of [-0.5, 0.6]) for (let i = 0; i < 20; i++) { const a = i * Math.PI / 10, b = a + Math.PI / 10; tubo(cx + 0.33 * Math.cos(a), 0.34 + 0.33 * Math.sin(a), cx + 0.33 * Math.cos(b), 0.34 + 0.33 * Math.sin(b), 0, 0, 'rueda'); }
    tubo(-0.5, 0.34, 0.02, 0.3); tubo(0.02, 0.3, -0.16, 0.86); tubo(-0.12, 0.74, 0.42, 0.84); tubo(0.02, 0.3, 0.44, 0.76); tubo(-0.5, 0.34, -0.12, 0.74);
    tubo(0.6, 0.34, 0.4, 0.98); tubo(0.42, 0.98, 0.5, 1, -0.24, -0.24, 'rueda'); tubo(0.42, 0.98, 0.42, 0.98, -0.24, 0.24, 'rueda'); tubo(0.42, 0.98, 0.5, 1, 0.24, 0.24, 'rueda'); tubo(-0.28, 0.89, -0.06, 0.88, 0, 0, 'rueda', 0.028);
    tubo(0.02, 0.3, J.lados.R.tob[0] + 0.05, J.lados.R.tob[1] - 0.07, 0.08, 0.08, 'rueda', 0.012); tubo(0.02, 0.3, J.lados.L.tob[0] + 0.05, J.lados.L.tob[1] - 0.07, -0.08, -0.08, 'rueda', 0.012);
  }
  if (m.has('abdomen')) cap(mas(mid, bc.u, 0.04, bc.f, 0.062), 0.052, mas(P, bp.u, 0.06, bp.f, 0.06), 0.05, 'musculo', 0.03);
  if (m.has('lumbar')) cap(mas(mid, bc.u, 0.0, bc.f, -0.055), 0.05, mas(P, bp.u, 0.09, bp.f, -0.055), 0.052, 'musculo', 0.03);
  return v;
}

// ---- dibujo ----
function camino(ctx, x1, y1, r1, x2, y2, r2) {
  const d = Math.hypot(x2 - x1, y2 - y1);
  if (d <= Math.abs(r1 - r2) + 0.01) { const g = r1 > r2; ctx.moveTo((g ? x1 : x2) + Math.max(r1, r2), g ? y1 : y2); ctx.arc(g ? x1 : x2, g ? y1 : y2, Math.max(r1, r2), 0, 7); return; }
  const a = Math.atan2(y2 - y1, x2 - x1), b = Math.acos((r1 - r2) / d);
  ctx.moveTo(x1 + r1 * Math.cos(a + b), y1 + r1 * Math.sin(a + b));
  ctx.arc(x1, y1, r1, a + b, a - b + 2 * Math.PI); ctx.arc(x2, y2, r2, a - b, a + b); ctx.closePath();
}

function envolvente(cs) {
  const p = [];
  for (const [x, y, r] of cs) for (let i = 0; i < 16; i++) p.push([x + r * Math.cos(i * Math.PI / 8), y + r * Math.sin(i * Math.PI / 8)]);
  p.sort((a, b) => a[0] - b[0] || a[1] - b[1]);
  const cr = (o, a, b) => (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
  const mitad = (l) => { const h = []; for (const q of l) { while (h.length > 1 && cr(h[h.length - 2], h[h.length - 1], q) <= 0) h.pop(); h.push(q); } h.pop(); return h; };
  return [...mitad(p), ...mitad(p.reverse())];
}

function forma(ctx, cs) {
  ctx.beginPath();
  if (cs.length === 2) camino(ctx, ...cs[0], ...cs[1]);
  else { const h = envolvente(cs); h.forEach((q, i) => (i ? ctx.lineTo(q[0], q[1]) : ctx.moveTo(q[0], q[1]))); ctx.closePath(); }
}

export function encuadre(pr, yaw, pitch) {
  // Caja que contiene todo el movimiento, para que la figura no salte de tamaño.
  const pts = [], N = Math.min(28, pr.claves.length * 5);
  for (let i = 0; i < N; i++) {
    const J = poseEn(pr, (i / N) * pr.dur);
    pts.push(mas(J.cabeza, J.cu, 0.12), J.C, J.P);
    for (const s of ['L', 'R']) { const o = J.lados[s]; pts.push(o.codo, o.mano, o.rod, o.punta, o.talon); }
  }
  const lim = [0, 1, 2].map((i) => [Math.min(...pts.map((p) => p[i])), Math.max(...pts.map((p) => p[i]))]);
  const centro = lim.map(([a, b]) => (a + b) / 2);
  const cam = camara(centro, yaw, pitch);
  let x = 0.35, y0 = 9, y1 = -9;
  for (const p of pts) { const q = cam(p); x = Math.max(x, Math.abs(q[0])); y0 = Math.min(y0, q[1]); y1 = Math.max(y1, q[1]); }
  const suelo = cam([centro[0], 0, centro[2]]);
  y0 = Math.min(y0, suelo[1]); x += 0.13;
  const mat = colchoneta(pr, centro, lim);
  for (const p of [[mat.x0, 0, -mat.z], [mat.x0, 0, mat.z], [mat.x1, 0, mat.z], [mat.x1, 0, -mat.z]]) { const q = cam(p); x = Math.max(x, Math.abs(q[0])); y0 = Math.min(y0, q[1] + 0.06); }
  return { centro, lim, mat, ancho: 2 * x + 0.08, alto: y1 - y0 + 0.34, medio: (y0 + y1) / 2 };
}

function colchoneta(pr, centro, lim) {
  return {
    x0: pr.pared < 0 ? pr.pared : Math.min(lim[0][0] - 0.07, centro[0] - 0.45),
    x1: pr.pared > 0 ? pr.pared : Math.max(lim[0][1] + 0.07, centro[0] + 0.45),
    z: Math.max(0.36, lim[2][1] + 0.06, -lim[2][0] + 0.06),
  };
}

const LEJOS = 5;
function camara(centro, yaw, pitch) {
  const cy = Math.cos(yaw * RAD), sy = Math.sin(yaw * RAD), cp = Math.cos(pitch * RAD), sp = Math.sin(pitch * RAD);
  return (p) => {
    const [x, y, z] = res(p, centro);
    const X = x * cy - z * sy, Z0 = x * sy + z * cy, Y = y * cp - Z0 * sp, Z = y * sp + Z0 * cp;
    const k = LEJOS / (LEJOS - Z);
    return [X * k, Y * k, Z, k];
  };
}

export function dibuja(ctx, w, h, pr, seg, yaw, pitch, musculos, enc = encuadre(pr, yaw, pitch)) {
  const J = poseEn(pr, seg), cam = camara(enc.centro, yaw, pitch);
  const E = Math.min(w / enc.ancho, h / enc.alto);
  const pant = (p) => { const q = cam(p); return [w / 2 + q[0] * E, h / 2 - (q[1] - enc.medio) * E, q[2], q[3] * E]; };
  ctx.clearRect(0, 0, w, h);
  const cuadro = (ps, relleno) => { ctx.beginPath(); ps.forEach((p, i) => { const q = pant(p); i ? ctx.lineTo(q[0], q[1]) : ctx.moveTo(q[0], q[1]); }); ctx.closePath(); ctx.fillStyle = relleno; ctx.fill(); };
  // pared
  if (pr.pared !== undefined) {
    const x = pr.pared, z = Math.max(0.6, enc.lim[2][1] + 0.12);
    cuadro([[x, 0, -z], [x, 0, z], [x, 1.95, z], [x, 1.95, -z]], TONO.pared);
  }
  // colchoneta
  const { x0: xa, x1, z: zz } = enc.mat;
  cuadro([[xa, -0.03, -zz], [xa, -0.03, zz], [x1, -0.03, zz], [x1, -0.03, -zz]], TONO.sombra);
  cuadro([[xa, 0, -zz], [xa, 0, zz], [x1, 0, zz], [x1, 0, -zz]], TONO.borde);
  const i = 0.035; cuadro([[xa + i, 0, -zz + i], [xa + i, 0, zz - i], [x1 - i, 0, zz - i], [x1 - i, 0, -zz + i]], TONO.colchoneta);
  const v = piezas(J, musculos, pr.bici);
  // sombra proyectada
  ctx.fillStyle = TONO.sombra; ctx.beginPath();
  for (const q of v) if (q.tono === 'cuerpo' && q.c.length === 2) {
    const [a, b] = q.c.map(([p, r]) => { const s = pant([p[0] + p[1] * 0.1, 0, p[2] - p[1] * 0.12]); return [s[0], s[1], r * s[3] * 0.72]; });
    camino(ctx, ...a, ...b);
  }
  ctx.fill();
  const T = pant([mas(J.mid, [0, 0, 0], 0)[0] + J.mid[1] * 0.1, 0, J.mid[2] - J.mid[1] * 0.12]);
  ctx.beginPath(); ctx.arc(T[0], T[1], 0.1 * T[3], 0, 7); ctx.fill();
  // cuerpo, de lejos a cerca
  const lista = v.map((q) => {
    const cs = q.c.map(([p, r]) => { const s = pant(p); return [s[0], s[1], r * s[3], s[2]]; });
    return { cs, tono: q.tono, z: cs.reduce((s, c) => s + c[3], 0) / cs.length + q.z };
  }).sort((a, b) => a.z - b.z);
  const g = Math.max(1, E * 0.008);
  for (const q of lista) {
    const c3 = q.cs.map((c) => [c[0], c[1], c[2]]);
    const [base, luz] = q.tono === 'musculo' ? [TONO.musculo, TONO.musculoLuz] : q.tono === 'pelo' ? [TONO.pelo, TONO.peloLuz] : q.tono === 'rueda' || q.tono === 'marco' ? [TONO[q.tono], TONO[q.tono]] : [TONO.cuerpo, TONO.luz];
    forma(ctx, c3);
    if (q.tono === 'cuerpo' || q.tono === 'pelo') { ctx.lineWidth = g * 2; ctx.strokeStyle = TONO.contorno; ctx.lineJoin = 'round'; ctx.stroke(); }
    ctx.fillStyle = base; ctx.fill();
    forma(ctx, c3.map(([x, y, r]) => [x - r * 0.16, y - r * 0.2, r * 0.7])); ctx.fillStyle = luz; ctx.fill();
  }
}

const quieto = () => typeof matchMedia !== 'undefined' && matchMedia('(prefers-reduced-motion: reduce)').matches;

export class Figura {
  constructor(canvas, anim, { musculos = [], fijo = false, vel = 1 } = {}) {
    this.cv = canvas; this.ctx = canvas.getContext('2d'); this.vel = vel; this.t = 0; this.vivo = true;
    this.fijo = fijo; this.activo = !fijo && !quieto(); this.visto = true;
    this.pon(anim, musculos);
    this.ro = new ResizeObserver(() => this.mide()); this.ro.observe(canvas);
    if (!fijo) {
      this.io = new IntersectionObserver((e) => { this.visto = e[e.length - 1].isIntersecting; }); this.io.observe(canvas);
      let x0 = null;
      canvas.addEventListener('pointerdown', (e) => { x0 = e.clientX; canvas.setPointerCapture(e.pointerId); });
      canvas.addEventListener('pointermove', (e) => { if (x0 === null) return; this.gira((x0 - e.clientX) * 0.6); x0 = e.clientX; });
      const fin = () => { x0 = null; }; canvas.addEventListener('pointerup', fin); canvas.addEventListener('pointercancel', fin);
      let antes = performance.now();
      const paso = (ahora) => {
        if (!this.vivo) return;
        if (!canvas.isConnected && ahora - antes > 400) return this.fin();
        if (this.activo && this.visto) { this.t += Math.min(0.1, (ahora - antes) / 1000) * this.vel; this.pinta(); }
        if (canvas.isConnected) antes = ahora;
        requestAnimationFrame(paso);
      };
      requestAnimationFrame(paso);
    }
  }
  pon(anim, musculos) {
    this.pr = prepara(anim); this.musculos = musculos; [this.yaw, this.pitch] = this.pr.cam;
    this.t = this.activo ? 0 : tiempoClave(this.pr); this.enc = encuadre(this.pr, this.yaw, this.pitch); this.mide();
  }
  gira(g) { this.yaw = (this.yaw + g) % 360; this.enc = encuadre(this.pr, this.yaw, this.pitch); this.pinta(); }
  mide() {
    const r = this.cv.getBoundingClientRect(); if (!r.width) return;
    const d = Math.min(2.5, window.devicePixelRatio || 1);
    this.cv.width = Math.round(r.width * d); this.cv.height = Math.round(r.height * d); this.pinta();
  }
  pinta() { if (this.cv.width) dibuja(this.ctx, this.cv.width, this.cv.height, this.pr, this.t, this.yaw, this.pitch, this.musculos, this.enc); }
  alterna() { this.activo = !this.activo; return this.activo; }
  fin() { this.vivo = false; this.ro.disconnect(); this.io?.disconnect(); }
}
