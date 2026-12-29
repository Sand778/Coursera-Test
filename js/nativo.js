// Puente con la app de Android. En el navegador `nativo` es null y se usan las funciones de la web.
const N = globalThis.Nativo ?? null;
const pon = (arriba, abajo) => { const s = document.documentElement.style; s.setProperty('--sat', `${arriba}px`); s.setProperty('--sab', `${abajo}px`); };
if (N) { document.documentElement.classList.add('apk'); globalThis.alMargen = pon; pon(...JSON.parse(N.margenes())); }

export const nativo = N && {
  sensores: () => JSON.parse(N.sensores()),
  cuenta: () => N.cuenta(),
  // Pide permisos y arranca el servicio. Devuelve ok, permiso, aproximada, apagada, pasos o error.
  empieza: (cfg) => new Promise((si) => { globalThis.alEmpezar = (r) => { globalThis.alEmpezar = null; si(r); }; N.empieza(JSON.stringify(cfg)); }),
  activa: () => { const c = N.activa(); try { return c ? JSON.parse(c) : null; } catch { return null; } },
  lee: (desde) => JSON.parse(N.lee(desde)),
  escucha: (f) => { globalThis.alDato = f; },
  pausa: (si) => N.pausa(si), termina: () => N.termina(), texto: (t) => N.texto(t), ajustes: (c) => N.ajustes(c),
  di: (t) => N.di(t), calla: () => N.calla(), pantalla: (si) => N.pantalla(si), guarda: (n, t, c) => N.guarda(n, t, c),
};
