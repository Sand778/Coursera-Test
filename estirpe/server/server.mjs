// Servidor de microcompras de Estirpe para Steam. Sin dependencias: Node 20 o superior.
//   1. el juego pide /init      -> InitTxn: Steam muestra su ventana de pago
//   2. la persona acepta        -> el juego avisa con /finalize -> FinalizeTxn cobra
//   3. el juego llama a /claim  -> el pedido se entrega UNA sola vez
// La clave de editor (STEAM_KEY) vive solo aqui: nunca debe ir dentro del juego.
import http from 'node:http'; import fs from 'node:fs'; import path from 'node:path'; import crypto from 'node:crypto'; import {fileURLToPath} from 'node:url';

/** Precios en la unidad minima de cada divisa. Steam exige cobrar en la divisa del monedero de cada persona. */
export const PRICES = JSON.parse(fs.readFileSync(new URL('./prices.json', import.meta.url)));
export const ITEMS = {arca: {id: 1001, es: 'Arca de monedas', en: 'Coin coffer'}, cofre: {id: 1002, es: 'Cofre grande de monedas', en: 'Large coin chest'}, tesoro: {id: 1003, es: 'Tesoro real', en: 'Royal treasure'}, camara: {id: 1004, es: 'Cámara del tesoro', en: 'Treasure vault'}};

export class Store {            // libro de pedidos: un archivo JSON escrito de forma atomica
  constructor(file) { this.file = file; this.o = file && fs.existsSync(file) ? JSON.parse(fs.readFileSync(file, 'utf8')) : {}; }
  save() { if (!this.file) return; const t = this.file + '.tmp'; fs.writeFileSync(t, JSON.stringify(this.o)); fs.renameSync(t, this.file); }
  get(id) { return this.o[id]; } put(id, v) { this.o[id] = {...this.o[id], ...v}; this.save(); }
  of(steamid) { return Object.entries(this.o).filter(([, v]) => v.steamid === steamid).map(([k, v]) => ({order: k, ...v})); }
}
export function makeSteam({key, appid, sandbox, fetchFn = fetch, host = 'https://partner.steam-api.com'}) {
  const mt = sandbox ? 'ISteamMicroTxnSandbox' : 'ISteamMicroTxn';
  const call = async (method, url, params) => { const q = new URLSearchParams({key, appid: String(appid), ...params}); const r = await fetchFn(method === 'GET' ? `${host}/${url}?${q}` : `${host}/${url}`, method === 'GET' ? {signal: AbortSignal.timeout(15000)} : {method, body: q, headers: {'content-type': 'application/x-www-form-urlencoded'}, signal: AbortSignal.timeout(15000)}); if (!r.ok) throw new Error(`steam ${r.status}`); return (await r.json()).response; };
  return {
    auth: async ticket => { const r = await call('GET', 'ISteamUserAuth/AuthenticateUserTicket/v1/', {ticket, identity: 'estirpe'}); return r?.params?.result === 'OK' && !r.params.publisherbanned ? r.params.steamid : null; },
    user: async steamid => { const r = await call('GET', `${mt}/GetUserInfo/v2/`, {steamid}); return r.result === 'OK' ? r.params : null; },
    init: o => call('POST', `${mt}/InitTxn/v3/`, {orderid: o.order, steamid: o.steamid, itemcount: '1', language: o.lang, currency: o.currency, usersession: 'client', 'itemid[0]': String(o.item), 'qty[0]': '1', 'amount[0]': String(o.amount), 'description[0]': o.desc, 'category[0]': 'monedas'}),
    finalize: order => call('POST', `${mt}/FinalizeTxn/v2/`, {orderid: order}),
    query: order => call('GET', `${mt}/QueryTxn/v3/`, {orderid: order}),
  };
}
const fmt = (n, c, lang = 'en') => { const d = PRICES._decimals[c] ?? 2; return new Intl.NumberFormat(lang, {style: 'currency', currency: c, minimumFractionDigits: d, maximumFractionDigits: d}).format(n / 100); };
const newOrder = () => (crypto.randomBytes(8).readBigUInt64BE() >> 1n).toString();   // 63 bits, siempre positivo

export function makeApp({steam, store, log = () => {}}) {
  const sess = new Map(), hits = new Map();
  async function who(ticket) {
    if (typeof ticket !== 'string' || !/^[0-9a-f]{16,5120}$/i.test(ticket)) return null;
    const h = crypto.createHash('sha256').update(ticket).digest('hex'), c = sess.get(h); if (c && c.t > Date.now()) return c.id;
    const id = await steam.auth(ticket); if (id) { if (sess.size > 20000) sess.clear(); sess.set(h, {id, t: Date.now() + 36e5}); } return id;
  }
  const limited = id => { const now = Date.now(), l = (hits.get(id) ?? []).filter(t => now - t < 6e4); l.push(now); if (hits.size > 20000) hits.clear(); hits.set(id, l); return l.length > 40; };
  const PAID = new Set(['Succeeded']);
  const routes = {
    async '/catalog'(b, id) { const u = await steam.user(id); const c = u && PRICES.arca[u.currency] ? u.currency : 'USD'; return {ok: true, currency: c, prices: Object.fromEntries(Object.keys(ITEMS).map(s => [s, fmt(PRICES[s][c], c)]))}; },
    async '/init'(b, id) {
      const it = Object.hasOwn(ITEMS, b.sku) ? ITEMS[b.sku] : null; if (!it) return {ok: false, error: 'sku'}; const u = await steam.user(id); if (!u || /Locked/i.test(u.status ?? '')) return {ok: false, error: 'user'};
      const currency = PRICES[b.sku][u.currency] ? u.currency : 'USD', amount = PRICES[b.sku][currency], order = newOrder(), lang = b.lang === 'es' ? 'es' : 'en';
      store.put(order, {steamid: id, sku: b.sku, amount, currency, state: 'init', t: Date.now()}); const r = await steam.init({order, steamid: id, lang, currency, item: it.id, amount, desc: it[lang]});
      if (r.result !== 'OK') { store.put(order, {state: 'failed'}); log('init', r.error?.errorcode, r.error?.errordesc); return {ok: false, error: 'steam'}; } return {ok: true, order};
    },
    async '/finalize'(b, id) {
      const o = store.get(String(b.order)); if (!o || o.steamid !== id) return {ok: false, error: 'order'}; if (o.state === 'paid' || o.state === 'claimed') return {ok: true, sku: o.sku};
      let ok = false; try { ok = (await steam.finalize(String(b.order))).result === 'OK'; } catch (e) { log('finalize', e.message); }
      if (!ok) ok = await paid(String(b.order)); if (!ok) return {ok: false, error: 'unpaid'}; store.put(String(b.order), {state: 'paid'}); return {ok: true, sku: o.sku};
    },
    async '/claim'(b, id) { const o = store.get(String(b.order)); if (!o || o.steamid !== id || o.state !== 'paid') return {ok: false, error: 'order'}; store.put(String(b.order), {state: 'claimed', claimed: Date.now()}); return {ok: true, sku: o.sku}; },
    async '/pending'(b, id) { const out = []; for (const o of store.of(id)) { if (o.state === 'init' && Date.now() - o.t < 7 * 864e5 && await paid(o.order)) { store.put(o.order, {state: 'paid'}); o.state = 'paid'; } if (o.state === 'paid') out.push({order: o.order, sku: o.sku}); } return {ok: true, orders: out}; },
  };
  async function paid(order) { try { const r = await steam.query(order); return r.result === 'OK' && PAID.has(r.params.status); } catch (e) { log('query', e.message); return false; } }
  return async function handle(req, res) {
    const send = (c, o) => { res.writeHead(c, {'content-type': 'application/json', 'cache-control': 'no-store', 'x-content-type-options': 'nosniff'}); res.end(JSON.stringify(o)); };
    try {
      const p = new URL(req.url, 'http://x').pathname; if (req.method === 'GET' && p === '/health') return send(200, {ok: true});
      if (req.method !== 'POST' || !Object.hasOwn(routes, p)) return send(404, {ok: false});
      let raw = ''; for await (const c of req) { raw += c; if (raw.length > 16384) return send(413, {ok: false}); } let b; try { b = JSON.parse(raw); } catch { return send(400, {ok: false}); } if (!b || typeof b !== 'object') return send(400, {ok: false});
      const id = await who(b.ticket); if (!id) return send(401, {ok: false, error: 'auth'}); if (limited(id)) return send(429, {ok: false, error: 'rate'}); send(200, await routes[p](b, id));
    } catch (e) { log('error', e.message); send(502, {ok: false, error: 'upstream'}); }
  };
}
if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const {STEAM_KEY, STEAM_APPID, PORT = '8787', DATA = './data', SANDBOX = '1'} = process.env; if (!STEAM_KEY || !STEAM_APPID) { console.error('Faltan STEAM_KEY y STEAM_APPID (ver .env.example)'); process.exit(1); } fs.mkdirSync(DATA, {recursive: true});
  const app = makeApp({steam: makeSteam({key: STEAM_KEY, appid: STEAM_APPID, sandbox: SANDBOX !== '0'}), store: new Store(path.join(DATA, 'pedidos.json')), log: (...a) => console.log(new Date().toISOString(), ...a)});
  http.createServer(app).listen(+PORT, () => console.log(`Estirpe: compras en el puerto ${PORT} (${SANDBOX !== '0' ? 'PRUEBAS' : 'REAL'})`));
}
