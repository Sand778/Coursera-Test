// Camino libre más corto sobre el piso de la planta (A* en una cuadrícula) para que las personas y
// el recorrido «Ir a…» rodeen muros y equipos en vez de atravesarlos.

export class FloorGrid {
  /** blocked(x, z) dice si un punto está ocupado; cell = tamaño de cuadrícula en metros. */
  constructor(width, depth, blocked, cell = 0.25) {
    this.cell = cell;
    this.nx = Math.max(1, Math.ceil(width / cell));
    this.nz = Math.max(1, Math.ceil(depth / cell));
    this.busy = new Uint8Array(this.nx * this.nz);
    this.blockedAt = blocked;
    for (let j = 0; j < this.nz; j++) for (let i = 0; i < this.nx; i++) this.busy[j * this.nx + i] = blocked((i + 0.5) * cell, (j + 0.5) * cell) ? 1 : 0;
    // junto a un obstáculo se camina, pero se prefiere el centro del pasillo
    this.near = new Uint8Array(this.busy.length);
    for (let j = 0; j < this.nz; j++)
      for (let i = 0; i < this.nx; i++) {
        let n = 0;
        for (let dj = -1; dj <= 1; dj++) for (let di = -1; di <= 1; di++) n += this._busy(i + di, j + dj);
        this.near[j * this.nx + i] = n ? 1 : 0;
      }
  }

  _busy(i, j) {
    return i < 0 || j < 0 || i >= this.nx || j >= this.nz ? 1 : this.busy[j * this.nx + i];
  }

  _cellOf(p) {
    return [Math.max(0, Math.min(this.nx - 1, Math.floor(p.x / this.cell))), Math.max(0, Math.min(this.nz - 1, Math.floor(p.z / this.cell)))];
  }

  /** Celda libre más cercana a un punto. */
  nearestFree(p, maxR = 14, ok = null) {
    const [ci, cj] = this._cellOf(p);
    let best = null;
    let bd = Infinity;
    for (let r = 0; r <= maxR; r++) {
      for (let j = cj - r; j <= cj + r; j++)
        for (let i = ci - r; i <= ci + r; i++) {
          if (Math.max(Math.abs(i - ci), Math.abs(j - cj)) !== r || this._busy(i, j)) continue;
          const q = { x: (i + 0.5) * this.cell, z: (j + 0.5) * this.cell };
          const d = Math.hypot(q.x - p.x, q.z - p.z);
          if (d < bd && (!ok || ok(q))) {
            bd = d;
            best = q;
          }
        }
      if (best && bd <= r * this.cell) break;
    }
    return best;
  }

  /** Todo lo que se alcanza a pie desde un punto: devuelve una función que dice si q es alcanzable. */
  reach(a) {
    const s = this.nearestFree(a);
    if (!s) return () => false;
    const [i0, j0] = this._cellOf(s);
    const seen = new Uint8Array(this.nx * this.nz);
    const stack = [j0 * this.nx + i0];
    seen[stack[0]] = 1;
    while (stack.length) {
      const n = stack.pop();
      const i = n % this.nx;
      const j = (n - i) / this.nx;
      for (const [di, dj] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
        const m = n + di + dj * this.nx;
        if (this._busy(i + di, j + dj) || seen[m]) continue;
        seen[m] = 1;
        stack.push(m);
      }
    }
    return (q) => {
      if (q.x < 0 || q.z < 0 || q.x >= this.nx * this.cell || q.z >= this.nz * this.cell) return false;
      const [i, j] = this._cellOf(q);
      return !!seen[j * this.nx + i];
    };
  }

  /** ¿Se puede ir en línea recta de a hasta b? */
  clear(a, b) {
    const n = Math.max(1, Math.ceil(Math.hypot(b.x - a.x, b.z - a.z) / (this.cell * 0.4)));
    for (let k = 0; k <= n; k++) {
      const [i, j] = this._cellOf({ x: a.x + ((b.x - a.x) * k) / n, z: a.z + ((b.z - a.z) * k) / n });
      if (this._busy(i, j)) return false;
    }
    return true;
  }

  /** Lista de puntos {x, z} desde a hasta b, o null si no hay paso. */
  find(a, b) {
    const s = this.nearestFree(a);
    const e = this.nearestFree(b);
    if (!s || !e) return null;
    if (this.clear(s, e)) return [{ ...a }, e];
    const { nx, nz } = this;
    const [si, sj] = this._cellOf(s);
    const [ei, ej] = this._cellOf(e);
    const start = sj * nx + si;
    const goal = ej * nx + ei;
    const g = new Float32Array(nx * nz).fill(Infinity);
    const from = new Int32Array(nx * nz).fill(-1);
    const closed = new Uint8Array(nx * nz);
    const heap = [];
    const push = (f, n) => {
      let i = heap.push([f, n]) - 1;
      while (i > 0) {
        const p = (i - 1) >> 1;
        if (heap[p][0] <= heap[i][0]) break;
        [heap[p], heap[i]] = [heap[i], heap[p]];
        i = p;
      }
    };
    const pop = () => {
      const top = heap[0];
      const last = heap.pop();
      if (heap.length) {
        heap[0] = last;
        let i = 0;
        for (;;) {
          let m = i;
          for (const c of [2 * i + 1, 2 * i + 2]) if (c < heap.length && heap[c][0] < heap[m][0]) m = c;
          if (m === i) break;
          [heap[m], heap[i]] = [heap[i], heap[m]];
          i = m;
        }
      }
      return top[1];
    };
    const H = (n) => Math.hypot((n % nx) - ei, Math.floor(n / nx) - ej);
    g[start] = 0;
    push(H(start), start);
    while (heap.length) {
      const n = pop();
      if (n === goal) break;
      if (closed[n]) continue;
      closed[n] = 1;
      const i = n % nx;
      const j = Math.floor(n / nx);
      for (let dj = -1; dj <= 1; dj++)
        for (let di = -1; di <= 1; di++) {
          if ((!di && !dj) || this._busy(i + di, j + dj)) continue;
          if (di && dj && (this._busy(i + di, j) || this._busy(i, j + dj))) continue; // sin cortar esquinas
          const m = n + di + dj * nx;
          const c = g[n] + (di && dj ? 1.414 : 1) * (this.near[m] ? 1.7 : 1);
          if (c < g[m]) {
            g[m] = c;
            from[m] = n;
            push(c + H(m), m);
          }
        }
    }
    if (from[goal] < 0) return null;
    const pts = [e];
    for (let n = from[goal]; n >= 0 && n !== start; n = from[n]) pts.push({ x: ((n % nx) + 0.5) * this.cell, z: (Math.floor(n / nx) + 0.5) * this.cell });
    pts.push(s);
    pts.reverse();
    // quitar puntos intermedios que no hacen falta
    const out = [{ ...a }];
    let i = 0;
    while (i < pts.length - 1) {
      let k = pts.length - 1;
      while (k > i + 1 && !this.clear(pts[i], pts[k])) k--;
      out.push(pts[k]);
      i = k;
    }
    return out;
  }
}
