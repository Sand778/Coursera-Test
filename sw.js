// Guarda la app para usarla sin conexión. Sirve la copia guardada y la actualiza por detrás.
const NOMBRE = 'calistenia-v2';
const ARCHIVOS = ['./', 'index.html', 'manifest.webmanifest', 'css/app.css', 'fuentes/archivo.woff2', 'iconos/icono.svg', 'iconos/icono-192.png', 'iconos/icono-512.png',
  ...['app', 'comida', 'cuerpo', 'ejercicios', 'energia', 'entrenar', 'figura', 'graficas', 'nativo', 'poses', 'recorrido', 'rutina', 'store', 'ui', 'vistas/comida', 'vistas/ejercicios', 'vistas/hoy', 'vistas/perfil', 'vistas/progreso', 'vistas/salir'].map((n) => `js/${n}.js`)];

self.addEventListener('install', (e) => { e.waitUntil(caches.open(NOMBRE).then((c) => c.addAll(ARCHIVOS.map((u) => new Request(u, { cache: 'reload' })))).then(() => self.skipWaiting())); });
self.addEventListener('activate', (e) => { e.waitUntil(caches.keys().then((l) => Promise.all(l.filter((n) => n.startsWith('calistenia-') && n !== NOMBRE).map((n) => caches.delete(n)))).then(() => self.clients.claim())); });
self.addEventListener('fetch', (e) => {
  const u = new URL(e.request.url); if (e.request.method !== 'GET' || u.origin !== location.origin) return;
  e.respondWith((async () => {
    const c = await caches.open(NOMBRE), inicio = e.request.mode === 'navigate' && /\/(index\.html)?$/.test(u.pathname), clave = inicio ? 'index.html' : e.request, copia = await c.match(clave, { ignoreSearch: true });
    const red = fetch(e.request, { cache: 'no-cache' }).then((r) => { if (r.ok) c.put(clave, r.clone()); return r; });
    if (copia) { e.waitUntil(red.catch(() => {})); return copia; }
    return red;
  })());
});
