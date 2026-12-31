const IDX = 'demi_idx', KEY = id => 'demi_w_' + id, MAX = 4;
const get = k => { try { return localStorage.getItem(k); } catch (e) { return null; } };
const set = (k, v) => { try { localStorage.setItem(k, v); return true; } catch (e) { return false; } };
export const list = () => { try { return JSON.parse(get(IDX) || '[]').sort((a, b) => b.saved - a.saved); } catch (e) { return []; } };
export function save(G) {
  const l = list().filter(w => w.id !== G.id);
  while (l.length >= MAX) { const o = l.pop(); try { localStorage.removeItem(KEY(o.id)); } catch (e) { /* sin almacenamiento */ } }
  const ok = set(KEY(G.id), G.serialize()); if (!ok) return false;
  l.unshift({ id: G.id, name: G.name, year: Math.round(G.year), era: G.era, civs: G.alive().length, seed: G.world.seedText, type: G.opts.type, saved: Date.now() }); return set(IDX, JSON.stringify(l));
}
export const load = id => get(KEY(id));
export function remove(id) { try { localStorage.removeItem(KEY(id)); } catch (e) { /* nada */ } set(IDX, JSON.stringify(list().filter(w => w.id !== id))); }
export const MAX_WORLDS = MAX;
export const settings = Object.assign({ sound: true, music: true, tut: false }, (() => { try { return JSON.parse(get('demi_set') || '{}'); } catch (e) { return {}; } })());
export const saveSettings = () => set('demi_set', JSON.stringify(settings));
