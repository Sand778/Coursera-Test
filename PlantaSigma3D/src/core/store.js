// Memoria interna de la aplicación (IndexedDB). Guarda proyectos, versiones (historial),
// inventarios, registros de producción y ajustes. Funciona igual en Electron (Windows),
// en el WebView de Android (Capacitor) y en el navegador.

const DB_NAME = 'plantasigma3d';
const DB_VERSION = 2;
// v2: «photos» guarda las fotos que el usuario agrega a una planta (reducidas) para actualizarla.
const STORES = ['projects', 'versions', 'inventory', 'production', 'settings', 'checklists', 'photos'];
const INDEXED = new Set(['versions', 'photos']);

let dbPromise = null;
let memoryFallback = null; // si IndexedDB no está disponible (modo privado), se usa memoria

function openDB() {
  if (dbPromise) return dbPromise;
  dbPromise = new Promise((resolve) => {
    if (!('indexedDB' in globalThis)) {
      memoryFallback = Object.fromEntries(STORES.map((s) => [s, new Map()]));
      resolve(null);
      return;
    }
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      for (const s of STORES) {
        if (!db.objectStoreNames.contains(s)) {
          const os = db.createObjectStore(s, { keyPath: 'id' });
          if (INDEXED.has(s)) os.createIndex('projectId', 'projectId');
        }
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => {
      memoryFallback = Object.fromEntries(STORES.map((s) => [s, new Map()]));
      resolve(null);
    };
  });
  return dbPromise;
}

async function tx(store, mode, fn) {
  const db = await openDB();
  if (!db) return fn(null);
  return new Promise((resolve, reject) => {
    const t = db.transaction(store, mode);
    const os = t.objectStore(store);
    let result;
    Promise.resolve(fn(os)).then((r) => (result = r));
    t.oncomplete = () => resolve(result);
    t.onerror = () => reject(t.error);
    t.onabort = () => reject(t.error);
  });
}

function reqP(req) {
  return new Promise((resolve, reject) => {
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

const clone = (v) => (v == null ? v : JSON.parse(JSON.stringify(v)));

export const store = {
  async put(storeName, value) {
    await openDB();
    if (memoryFallback) {
      memoryFallback[storeName].set(value.id, clone(value));
      return value;
    }
    await tx(storeName, 'readwrite', (os) => reqP(os.put(clone(value))));
    return value;
  },
  async get(storeName, id) {
    await openDB();
    if (memoryFallback) return clone(memoryFallback[storeName].get(id)) ?? null;
    return (await tx(storeName, 'readonly', (os) => reqP(os.get(id)))) ?? null;
  },
  async all(storeName) {
    await openDB();
    if (memoryFallback) return [...memoryFallback[storeName].values()].map(clone);
    return (await tx(storeName, 'readonly', (os) => reqP(os.getAll()))) || [];
  },
  async del(storeName, id) {
    await openDB();
    if (memoryFallback) return memoryFallback[storeName].delete(id);
    return tx(storeName, 'readwrite', (os) => reqP(os.delete(id)));
  },
  async byProject(storeName, projectId) {
    await openDB();
    let list;
    if (memoryFallback) list = [...memoryFallback[storeName].values()].filter((v) => v.projectId === projectId).map(clone);
    else list = await tx(storeName, 'readonly', (os) => reqP(os.index('projectId').getAll(projectId)));
    return (list || []).sort((a, b) => a.ts - b.ts);
  },
  async versionsOf(projectId) {
    return this.byProject('versions', projectId);
  },
  async photosOf(projectId) {
    return this.byProject('photos', projectId);
  },
  async getSetting(key, def = null) {
    const r = await this.get('settings', key);
    return r ? r.value : def;
  },
  async setSetting(key, value) {
    return this.put('settings', { id: key, value });
  },
  async wipeProject(projectId) {
    const versions = await this.versionsOf(projectId);
    for (const v of versions) await this.del('versions', v.id);
    await this.del('projects', projectId);
    await this.del('inventory', projectId);
    await this.del('production', projectId);
    await this.del('checklists', projectId);
    for (const ph of await this.photosOf(projectId)) await this.del('photos', ph.id);
  },
  isPersistent() {
    return !memoryFallback;
  }
};

/** Pide al navegador almacenamiento persistente (evita que el SO borre la memoria). */
export async function requestPersistence() {
  try {
    if (navigator.storage?.persist) await navigator.storage.persist();
  } catch {
    /* no crítico */
  }
}
