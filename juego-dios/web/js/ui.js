// Interfaz: marcadores, bandeja de poderes, fichas y pantallas.
import { ERAS, TECHS, TRAITS, TRAIT, WONDER, CATS, POWERS, POWER, CIV_COLORS, EMBLEMS, BIOMES, W, H, SPEEDS } from './data.js';
import { fmtPop, fmtYear, GOALS } from './sim.js';
import { generateWorld, WORLD_TYPES, idx, inb } from './worldgen.js';
import { icon, emblem, iconURL } from './icons.js';
import { makeLang, peopleName } from './names.js';
import { RNG, hashStr } from './rng.js';
import { Globe, paintStars } from './globe.js';
import { PRAY } from './render.js';
import * as P from './powers.js';
import * as S from './save.js';
import * as A from './audio.js';

const $ = id => document.getElementById(id);
const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
const col = c => CIV_COLORS[c.color];
const pct = v => Math.max(0, Math.min(100, Math.round(v)));
const LV = ['Campamento', 'Aldea', 'Pueblo', 'Villa', 'Ciudad', 'Gran ciudad', 'Metrópolis', 'Megaciudad', 'Ciudad mundo'];
const SEEDW = ['alba', 'bruma', 'coral', 'delta', 'ecos', 'faro', 'grano', 'humo', 'isla', 'jade', 'lago', 'mito', 'nube', 'oro', 'pino', 'raíz', 'sal', 'trueno', 'umbral', 'viento'];

export class UI {
  constructor(app) {
    this.app = app; this.queue = []; this.newsT = 0; this.cat = null; this.modal = false; this.live = null; this.rt = 0; this.sheetO = null;
    $('feIc').innerHTML = icon('fe'); $('menuB').innerHTML = icon('menu'); $('layerB').innerHTML = icon('capas'); $('peopleB').innerHTML = icon('gente'); $('histB').innerHTML = icon('pergamino');
    $('eraL').innerHTML = ERAS.map(() => '<i></i>').join('');
    $('dock').innerHTML = CATS.map(c => `<button data-a="cat" data-v="${c.id}">${icon(c.icon)}<span>${c.name}</span></button>`).join('');
    $('speed').innerHTML = ['pausa', 'play1', 'play2', 'play3'].map((n, i) => `<button data-a="speed" data-v="${i}" aria-label="${['Pausa', 'Velocidad normal', 'Rápido', 'Muy rápido'][i]}">${icon(n)}</button>`).join('');
    // Un toque solo cuenta si empezó y terminó en el mismo botón (evita clics fantasma al abrir fichas).
    let down = null; document.addEventListener('pointerdown', e => { down = e.target; }, { capture: true });
    document.addEventListener('click', e => { const b = e.target.closest('[data-a]'); if (!b || (e.detail && down && !b.contains(down) && document.contains(down))) return; const f = this['on_' + b.dataset.a]; if (f) { f.call(this, b.dataset, b); } });
  }
  get G() { return this.app.G; }

  // --- Marcador ---
  enterGame() { this.cat = null; this.queue = []; this.newsT = 0; this.close(true); $('front').innerHTML = ''; this.globe = null; $('tray').hidden = true; $('hint').hidden = true; $('info').hidden = true; $('layerB').classList.toggle('off', !this.app.V.showPol); this.lastEra = -1; this.G.newEvents.length = 0; this.G.eraJust = null; this.refresh(); this.speed(); this.dock(); this.goalChip(); if (!S.settings.tut) { S.settings.tut = true; S.saveSettings(); this.help(true); } else if (!this.G.alive().length) this.category('crear'); }
  speed() { [...$('speed').children].forEach((b, i) => b.classList.toggle('on', i === this.app.speed)); }
  dock() { [...$('dock').children].forEach(b => b.classList.toggle('on', b.dataset.v === this.cat)); }
  refresh() {
    const G = this.G; if (!G) return; const cre = G.opts.mode === 'creativo';
    const fe = cre ? '∞' : Math.floor(G.faith); if (this._fe !== fe) { this._fe = fe; $('feN').textContent = fe; $('feB').style.width = cre ? '100%' : pct(G.faith / G.faithMax * 100) + '%'; this.trayCost(); }
    const y = fmtYear(G.year); if (this._y !== y) { this._y = y; $('year').textContent = y; }
    if (this.lastEra !== G.era) { this.lastEra = G.era; document.body.dataset.era = G.era; $('eraN').textContent = ERAS[G.era].name; [...$('eraL').children].forEach((e, i) => { e.className = i < G.era ? 'on' : i === G.era ? 'now' : ''; }); A.setEra(G.era); }
  }
  tick(dt) {
    const G = this.G; this.refresh();
    // Noticias
    for (const e of G.newEvents.splice(0)) { if (e.big || this.queue.length < 2) this.queue.push(e); if (this.queue.length > 5) { const i = this.queue.findIndex(q => !q.big); this.queue.splice(i < 0 ? 0 : i, 1); } }
    this.newsT -= dt; if (this.newsT <= 0) { const e = this.queue.shift(); if (e) this.showNews(e); else if (this.newsOn) this.goalChip(); }
    if (G.goalJust) { for (const g of G.goalJust) { this.queue.unshift({ i: 'estrella', s: `Designio cumplido: ${g.name}. +${g.r} de fe.`, big: 1 }); } G.goalJust = null; this.newsT = Math.min(this.newsT, .2); A.sfx('chime'); }
    if (G.eraJust != null) { const e = G.eraJust; G.eraJust = null; this.eraCard(e); }
    if (G.justAscended) { const c = G.civ(G.justAscended); G.justAscended = null; const k = G.city(c.capital); if (k) this.app.V.flyTo(k.x, k.y, 2.4); setTimeout(() => { if (this.G === G) this.ending(c); }, 7600); }
    if (G.prayerJust) { G.prayerJust = false; A.sfx('pray'); }
    this.rt -= dt; if (this.rt <= 0) { this.rt = .5; this.prayers(); if (this.live && !this.hold) this.renderLive(); const set = new Set(); for (const w of G.wars) { set.add(w.a); set.add(w.b); } this.app.V.atWarSet = set; }
    if (this.infoT > 0) { this.infoT -= dt; if (this.infoT <= 0) $('info').hidden = true; }
  }
  showNews(e) { this.newsOn = true; this.cur = e; const fast = this.app.speed >= 3 ? .55 : 1; this.newsT = (e.big ? 4.6 : 3) * fast; $('news').className = 'panel news' + (e.big ? ' big' : ''); $('newsI').innerHTML = icon(e.i); $('newsT').textContent = e.s; }
  goalChip() {
    this.newsOn = false; this.cur = null; const G = this.G; $('news').className = 'panel news quiet';
    if (!G.alive().length) { $('newsI').innerHTML = icon('cuna'); $('newsT').innerHTML = 'Nadie te reza todavía. <em>Abre Crear y da vida a un pueblo.</em>'; return; }
    const g = GOALS.find(g => !G.goalsDone.includes(g.id)); $('news').hidden = !g; if (!g) { $('news').hidden = false; $('newsI').innerHTML = icon('estrella'); $('newsT').textContent = G.godTitle(); return; }
    $('newsI').innerHTML = icon('estrella'); $('newsT').innerHTML = `${esc(g.desc)} <em>+${g.r} fe</em>`;
  }
  on_news() { const e = this.cur; if (e && e.x != null) this.app.V.flyTo(e.x, e.t); else if (!e) { if (!this.G.alive().length) this.category('crear'); else this.goals(); } }
  prayers() {
    const G = this.G, h = G.prayers.map(p => { const c = G.civ(p.civ); return `<button class="pray" data-a="pray" data-v="${p.id}">${emblem(c.emblem, col(c))}${icon(PRAY[p.type])}<span>${esc(c.name)}</span></button>`; }).join('');
    if (h !== this._ph) { this._ph = h; $('prayers').innerHTML = h; }
  }
  on_pray(d) { this.prayer(+d.v); }
  toast(t) { if (this.app.screen !== 'game') { alertBar(t); return; } $('info').hidden = false; $('info').innerHTML = `<span>${esc(t)}</span>`; this.infoT = 2.8; }
  tileInfo(x, y) {
    const G = this.G, X = Math.round(x), Y = Math.round(y); if (!inb(X, Y)) return;
    const u = G.units.find(u => Math.hypot(u.x - x, u.y - y) < Math.max(1, 14 / this.app.V.cam.z / 12)); let h;
    if (u) { const c = G.civ(u.civ), t = G.city(u.target); h = `${emblem(c.emblem, col(c))}<span><b>${u.hero ? esc(u.hero) + ', héroe' : u.type === 'army' ? 'Ejército' : u.type === 'settler' ? 'Colonos' : u.type === 'prophet' ? esc(u.name) : 'Caravana'}</b> de los ${esc(c.name)}${t && u.type !== 'settler' && u.path ? ', camino de ' + esc(t.name) : ''}</span>`; this.infoCiv = c.id; }
    else { const i = idx(X, Y), w = G.world, o = G.city(w.own[i]), l = w.lands[w.landId[i]], c = o && G.civ(o.civ); h = (c ? emblem(c.emblem, col(c)) : '') + `<span>${BIOMES[w.biome[i]].name}${w.river[i] ? ' con río' : ''}${w.fert[i] > 1 ? ', muy fértil' : ''}${c ? `. Tierra de los <b>${esc(c.name)}</b>` : l && l.name ? `. ${esc(l.name)}, tierra libre` : ''}</span>`; this.infoCiv = c ? c.id : 0; }
    $('info').innerHTML = h + (this.infoCiv ? `<button class="btn alt sm" data-a="civ" data-v="${this.infoCiv}">Ver pueblo</button>` : ''); $('info').hidden = false; this.infoT = 5;
  }

  // --- Poderes ---
  on_cat(d) { A.sfx('tap'); if (this.app.tool) this.app.dropTool(); this.category(this.cat === d.v ? null : d.v); }
  category(id) { this.cat = id; this.dock(); $('info').hidden = true; const t = $('tray'); t.hidden = !id; if (!id) return; t.innerHTML = POWERS.filter(p => p.cat === id).map(p => `<button class="pw" data-a="power" data-v="${p.id}">${icon(p.icon)}<span class="n">${p.name}</span><span class="cost">${icon('fe')}${this.G.opts.mode === 'creativo' ? '0' : String(p.cost).replace('.', ',')}</span></button>`).join(''); t.scrollLeft = 0; this.trayCost(); }
  trayCost() { for (const b of $('tray').children) if (b.dataset.v) b.classList.toggle('poor', !P.canPay(this.G, b.dataset.v, POWER[b.dataset.v].target === 'brush' ? .34 : 1)); }
  on_power(d) { const p = POWER[d.v]; if (p.target === 'none') { if (!P.canPay(this.G, p.id)) { this.app.pick(p.id); return; } this.hint(p, p.desc, true); this.app.tool = null; return; } this.app.pick(d.v); }
  hint(p, text, use) { const h = $('hint'); if (!p) { h.hidden = true; $('tray').hidden = !this.cat; return; } $('tray').hidden = true; $('info').hidden = true; h.hidden = false; h.innerHTML = `${icon(p.icon, 'l')}<div><b>${p.name}</b>${esc(text)}</div>${use ? `<button class="btn sm" data-a="useNow" data-v="${p.id}">Usar</button>` : ''}<button class="x" data-a="cancel" aria-label="Cancelar">${icon('cerrar')}</button>`; }
  on_cancel() { this.app.dropTool(); this.app.V.sel = null; }
  on_useNow(d) { const r = P.castGlobal(this.G, d.v); this.app.done(r); this.hint(null); }
  on_speed(d) { this.app.setSpeed(+d.v); A.sfx('tap'); }
  on_layer() { const V = this.app.V; V.showPol = !V.showPol; $('layerB').classList.toggle('off', !V.showPol); A.sfx('tap'); }

  // --- Fichas ---
  open(o) { // {head, body, foot, live, half, modal, mid, tabs}
    this.close(true); this.sheetO = o; this.modal = !!o.modal; const s = $('sheet'); s.className = 'panel sheet' + (o.half ? ' half' : '') + (o.mid ? ' mid' : '') + (o.tabs ? ' tabbed' : ''); s.hidden = false; $('shade').hidden = false; $('shade').classList.toggle('clear', !!o.half);
    s.innerHTML = `<header>${o.icon || ''}<div><h2>${o.title}</h2>${o.sub != null ? `<p id="shSub">${o.sub}</p>` : ''}</div>${o.noX ? '' : `<button class="x" data-a="closeSheet" aria-label="Cerrar">${icon('cerrar')}</button>`}</header>${o.tabs ? `<div class="tabs">${o.tabs.map(([k, n]) => `<button data-a="tab" data-v="${k}" class="${k === o.tab ? 'on' : ''}">${n}</button>`).join('')}</div>` : ''}<div class="scroll" id="shBody">${o.body || ''}</div>${o.foot ? `<div class="foot">${o.foot}</div>` : ''}`;
    this.live = o.live || null; this.liveH = null; if (this.live) this.renderLive(); const b = $('shBody'); b.addEventListener('pointerdown', () => { this.hold = true; }); const rel = () => { setTimeout(() => { this.hold = false; }, 120); }; b.addEventListener('pointerup', rel); b.addEventListener('pointercancel', rel);
  }
  renderLive() { const h = this.live(); if (h == null) { this.close(); return; } if (h !== this.liveH) { this.liveH = h; const b = $('shBody'), t = b.scrollTop; b.innerHTML = h; b.scrollTop = t; } }
  close(silent) { if (!this.sheetO) return false; const o = this.sheetO; this.sheetO = null; this.live = null; this.modal = false; this.hold = false; $('sheet').hidden = true; $('shade').hidden = true; if (!silent) { A.sfx('tap'); this.app.V.sel = null; if (o.onClose) o.onClose(); } return true; }
  on_closeSheet() { if (this.sheetO && this.sheetO.noX) return; this.close(); }
  back() { if (this.sheetO) { this.on_closeSheet(); return true; } if (this.app.screen === 'new') { this.title(); return true; } return false; }
  on_tab(d) { const o = this.sheetO; o.tab = d.v; for (const b of document.querySelectorAll('.tabs button')) b.classList.toggle('on', b.dataset.v === d.v); $('shBody').scrollTop = 0; this.liveH = null; this.renderLive(); A.sfx('tap'); }
  act(id, kind, v, mul = 1) { const p = POWER[id]; return `<button class="act ${P.canPay(this.G, id, mul) ? '' : 'poor'}" data-a="${kind}" data-p="${id}" data-v="${v}">${icon(p.icon)}<span>${p.name}</span><span class="cost" style="flex:none">${icon('fe')}${P.costOf(this.G, id)}</span></button>`; }

  citySheet(id) {
    const G = this.G, c = G.city(id); if (!c) return; const v = G.civ(c.civ);
    this.open({ half: true, icon: emblem(v.emblem, col(v), 'l'), title: esc(c.name), sub: '', live: () => {
      const c = G.city(id); if (!c) return null; const v = G.civ(c.civ); const st = [];
      if (c.id === v.capital) st.push(['corona', 'Capital']); if (c.plague) st.push(['calavera', 'Plaga']); if (c.drought) st.push(['solseco', 'Sequía']); if (c.shield) st.push(['escudo', 'Protegida']); if (c.rain) st.push(['lluvia', 'Campos benditos']); if (c.baby) st.push(['bebe', 'Muchos nacimientos']); if (c.siegeT > G.tickN - 12) st.push(['espada', 'Bajo asedio']);
      $('shSub').innerHTML = `${LV[c.lv]} de los ${esc(v.name)}. Fundada en ${fmtYear(c.born)}`;
      return `<div class="facts" style="margin-top:0"><div><b>${fmtPop(c.pop)}</b>habitantes</div><div><b>${pct(c.pop / c.cap * 100)}%</b>de lo que da la tierra</div><div><b>${Math.max(0, Math.round(c.hp))}</b>defensa</div></div>${st.length || c.wonders.length ? `<div class="chips" style="margin-top:9px">${st.map(s => `<span class="chip t">${icon(s[0], 's')}${s[1]}</span>`).join('')}${c.wonders.map(w => `<span class="chip t">${icon('columna', 's')}${WONDER[w].name}</span>`).join('')}</div>` : ''}
      <h3>Bendecir</h3><div class="acts">${['lluvia', 'natal', 'sanar', 'escudo', 'profeta', 'heroe', 'maravilla'].map(p => this.act(p, 'castCity', id)).join('')}</div>
      <h3>Castigar</h3><div class="acts">${['sequia', 'plaga'].map(p => this.act(p, 'castCity', id)).join('')}</div>
      <button class="btn alt wide" style="margin-top:13px" data-a="civ" data-v="${v.id}">Ver a los ${esc(v.name)}</button>`; } });
    const V = this.app.V, z = Math.max(V.cam.z, 1.9); V.flyTo(c.x, c.y + (V.vh * .24) / z / 12, z);
  }
  on_castCity(d) { const r = P.castCity(this.G, d.p, this.G.city(+d.v)); this.app.done(r); this.liveH = null; if (this.live) this.renderLive(); }
  on_castCiv(d) { const G = this.G, v = G.civ(+d.v); if (d.p === 'valores') { if (!P.canPay(G, 'valores')) { this.app.done({ ok: false, msg: 'Te falta fe.' }); return; } this.traits(v); return; } const r = P.castCiv(G, d.p, v); if (!r.ok && r.msg) alertBar(r.msg); this.app.done(r); this.liveH = null; if (this.live) this.renderLive(); }
  on_civ(d) { A.sfx('open'); this.civSheet(+d.v, d.tab); }
  civSheet(id, tab = 'alma') {
    const G = this.G, v = G.civ(id); if (!v) return; const o = {
      icon: emblem(v.emblem, col(v), 'l'), title: 'Los ' + esc(v.name), sub: '', tab, tabs: [['alma', 'Pueblo'], ['saber', 'Saber'], ['cultura', 'Cultura'], ['vecinos', 'Vecinos']],
      live: () => {
        if (!v.alive) { $('shSub').textContent = `Desaparecidos en ${fmtYear(v.died || 0)}`; return `<p class="quote">Ya no queda nadie que recuerde su lengua.</p>${this.works(v)}`; }
        $('shSub').innerHTML = `${ERAS[v.era].name}. ${v.ruler.title} ${esc(v.ruler.name)}`; const t = o.tab;
        if (t === 'alma') {
          const cs = v.cities.map(i => G.city(i)).sort((a, b) => b.pop - a.pop), st = []; if (v.golden) st.push(['corona', 'Edad de oro']); if (v.dark) st.push(['eclipse', 'Edad oscura']); if (v.bless) st.push(['espada', 'Ejércitos benditos']);
          return `<div class="meters">${meter('Devoción', v.devotion, 'g')}${meter('Temor', v.fear, 'r')}${meter('Unidad', v.stability)}</div><div class="facts"><div><b>${fmtPop(v.pop || 0)}</b>personas</div><div><b>${cs.length}</b>${cs.length === 1 ? 'ciudad' : 'ciudades'}</div><div><b>${v.tn}/54</b>saberes</div></div>${st.length ? `<div class="chips" style="margin-top:9px">${st.map(s => `<span class="chip t">${icon(s[0], 's')}${s[1]}</span>`).join('')}</div>` : ''}
          <h3>Actuar sobre ellos</h3><div class="acts">${['dorada', 'bendecir'].map(p => this.act(p, 'castCiv', id)).join('')}</div>
          <h3>Ciudades</h3>${cs.map(c => `<button class="row" data-a="fly" data-x="${c.x}" data-y="${c.y}" data-c="${c.id}">${icon(c.id === v.capital ? 'corona' : 'templo')}<span class="g"><b>${esc(c.name)}</b><small>${LV[c.lv]}</small></span><span class="num">${fmtPop(c.pop)}</span></button>`).join('')}`;
        }
        if (t === 'saber') { const n = G.nextTech(v); const e0 = v.era; let h = n ? `<p>Ahora investigan <b>${n.name}</b>. ${n.desc}</p><span class="bar"><i style="width:${pct(v.prog * 100)}%"></i></span>` : '<p>Ya no les queda nada por descubrir en este mundo.</p>'; h += `<h3>Actuar sobre su saber</h3><div class="acts">${['inspirar', 'revelar', 'olvido', 'oscura'].map(p => this.act(p, 'castCiv', id)).join('')}</div>`; for (let e = Math.min(8, e0 + 1); e >= 0; e--) h += `<h3>${ERAS[e].name}</h3><div class="tech">${v.order.slice(e * 6, e * 6 + 6).map((k, i) => `<div class="${e * 6 + i < v.tn ? '' : e * 6 + i === v.tn ? 'cur' : 'no'}">${TECHS[k].name}</div>`).join('')}</div>`; return h; }
        if (t === 'cultura') return `<p>Su cultura es ${v.traits.map(x => `<b>${TRAIT[x].name.toLowerCase()}</b>`).join(', ')}.</p>${v.traits.map(x => `<div class="row">${icon(TRAIT[x].icon)}<span class="g"><b>${TRAIT[x].name}</b><small>${TRAIT[x].desc}</small></span></div>`).join('')}<div class="facts"><div><b>${Math.round(v.culture)}</b>cultura</div><div><b>${v.cities.reduce((s, i) => s + G.city(i).wonders.length, 0)}</b>maravillas</div><div><b>${v.works.length}</b>obras recordadas</div></div><h3>Actuar sobre su cultura</h3><div class="acts">${['musa', 'valores'].map(p => this.act(p, 'castCiv', id)).join('')}</div>${this.works(v)}`;
        const os = G.alive().filter(x => x !== v && G.relOf(x.id, id).met); if (!os.length) return '<p class="quote">Todavía creen que están solos en el mundo.</p>';
        return os.map(x => { const r = G.relOf(x.id, id), w = r.st; const word = w === 'guerra' ? 'En guerra' : w === 'alianza' ? 'Aliados' : r.v > 35 ? 'Amistad' : r.v > -15 ? 'Paz' : r.v > -45 ? 'Recelo' : 'Odio'; const as = w === 'guerra' ? ['paz', 'alianza'] : w === 'alianza' ? ['discordia'] : ['alianza', 'discordia']; return `<div style="padding:9px 0 4px;border-top:2px solid var(--bg2)"><div class="row" style="border:0;padding:0 0 7px">${emblem(x.emblem, col(x))}<span class="g"><b>${esc(x.name)}</b><small>${ERAS[x.era].name}, ${x.cities.length} ${x.cities.length === 1 ? 'ciudad' : 'ciudades'}</small></span><span class="st ${w}">${word}</span></div><div class="acts">${as.map(p => this.act(p, 'castPair', id + '_' + x.id)).join('')}</div></div>`; }).join('');
      } };
    this.open(o); this.app.V.sel = null;
  }
  works(v) { return v.works.length ? `<h3>Obras</h3>${v.works.slice().reverse().map(w => `<div class="row"><span class="yr">${fmtYear(w.y)}</span><span class="g">${esc(w.n.charAt(0).toUpperCase() + w.n.slice(1))}</span></div>`).join('')}` : ''; }
  on_castPair(d) { const [a, b] = d.v.split('_').map(Number), r = P.castPair(this.G, d.p, this.G.civ(a), this.G.civ(b)); if (!r.ok) alertBar(r.msg); this.app.done(r); this.liveH = null; if (this.live) this.renderLive(); }
  on_fly(d) { this.close(); this.app.V.flyTo(+d.x, +d.y); if (d.c) this.app.V.sel = { city: +d.c }; }

  on_peoples() {
    A.sfx('open'); const G = this.G; this.open({ icon: icon('gente', 'l'), title: 'Los pueblos', sub: '', live: () => { const a = G.alive().sort((x, y) => (y.pop || 0) - (x.pop || 0)), d = G.civs.filter(c => !c.alive); $('shSub').textContent = `${fmtPop(G.worldPop)} personas en ${G.name}`; const mx = Math.max(1, ...a.map(c => c.pop || 0));
      return (a.length ? a.map(c => `<button class="row" data-a="civ" data-v="${c.id}">${emblem(c.emblem, col(c))}<span class="g"><b>${esc(c.name)}</b><small>${ERAS[c.era].name}, ${c.cities.length} ${c.cities.length === 1 ? 'ciudad' : 'ciudades'}</small><span class="bar"><i style="width:${Math.max(2, pct((c.pop || 0) / mx * 100))}%;background:${col(c)}"></i></span></span><span style="text-align:right"><span class="num">${fmtPop(c.pop || 0)}</span><small>${G.enemiesOf(c).length ? 'En guerra' : ''}</small></span></button>`).join('') : '<p class="quote">El mundo está en silencio.</p>') + (d.length ? `<h3>Desaparecidos</h3>${d.slice(-14).reverse().map(c => `<button class="row" data-a="civ" data-v="${c.id}">${emblem(c.emblem, col(c))}<span class="g">${esc(c.name)}</span><small>${fmtYear(c.born)} a ${fmtYear(c.died || 0)}</small></button>`).join('')}` : ''); } });
  }
  on_history() { A.sfx('open'); const G = this.G; this.open({ icon: icon('pergamino', 'l'), title: 'Crónica', sub: `${esc(G.name)}, ${fmtYear(G.year)}`, tab: 'big', tabs: [['big', 'Grandes hechos'], ['all', 'Todo']], live: () => { const big = this.sheetO.tab === 'big', l = G.log.filter(e => !big || e.big).slice(-90).reverse(); return l.map(e => `<button class="row" ${e.x != null ? `data-a="fly" data-x="${e.x}" data-y="${e.t}"` : ''}><span class="yr">${fmtYear(e.y)}</span>${icon(e.i)}<span class="g">${esc(e.s)}</span></button>`).join(''); } }); }
  on_faith() { A.sfx('open'); const G = this.G; this.open({ icon: icon('fe', 'l'), title: G.godTitle(), sub: 'Así te llaman los pueblos', live: () => `<div class="facts" style="margin-top:0"><div><b>${G.opts.mode === 'creativo' ? '∞' : Math.floor(G.faith) + '/' + G.faithMax}</b>fe</div><div><b>+${(G.faithIncome * TPS * 60).toFixed(0)}</b>por minuto</div><div><b>${G.count.prayer}</b>plegarias atendidas</div></div><p>La fe nace de quienes creen en ti, por amor o por miedo. Cuantas más ciudades te recen, más poder tendrás.</p><h3>Quién cree en ti</h3>${G.alive().sort((a, b) => b.devotion - a.devotion).map(c => `<button class="row" data-a="civ" data-v="${c.id}">${emblem(c.emblem, col(c))}<span class="g"><b>${esc(c.name)}</b></span><span style="width:46%"><small>Devoción ${pct(c.devotion)}</small><span class="bar g"><i style="width:${pct(c.devotion)}%"></i></span><small>Temor ${pct(c.fear)}</small><span class="bar r"><i style="width:${pct(c.fear)}%"></i></span></span></button>`).join('')}` }); }
  goals() { A.sfx('open'); const G = this.G; this.open({ icon: icon('estrella', 'l'), title: 'Designios', sub: `${G.goalsDone.length} de ${GOALS.length} cumplidos`, body: GOALS.map(g => { const d = G.goalsDone.includes(g.id); return `<div class="row" ${d ? '' : ''}>${icon(d ? 'listo' : 'estrella')}<span class="g"><b>${g.name}</b><small>${g.desc}</small></span><span class="cost">${icon('fe')}${g.r}</span></div>`; }).join('') }); }
  on_goals() { this.goals(); }

  prayer(id) {
    const G = this.G, p = G.prayers.find(q => q.id === id); if (!p) return; const v = G.civ(p.civ), pw = POWER[p.type], cost = G.opts.mode === 'creativo' ? 0 : Math.ceil(pw.cost * .6), c = G.city(p.city); A.sfx('pray');
    if (c) this.app.V.flyTo(c.x, c.y + 7, Math.max(this.app.V.cam.z, 1.6));
    this.open({ modal: true, half: true, icon: emblem(v.emblem, col(v), 'l'), title: 'Los ' + esc(v.name) + ' te rezan', sub: esc(p.from), body: `<p class="quote">«${esc(p.text)}»</p><p>${pw.name}: ${pw.desc}</p>`, foot: `<button class="btn" data-a="answer" data-v="${id}">${icon(pw.icon)}Conceder (${cost})</button><button class="btn alt" data-a="reject" data-v="${id}">${icon('rayo')}Atemorizar</button>` });
  }
  on_answer(d) { const r = P.answerPrayer(this.G, +d.v); if (!r.ok) { alertBar(r.msg); A.sfx('no'); return; } this.close(true); this.app.done(r); this.prayers(); }
  on_reject(d) { P.rejectPrayer(this.G, +d.v); this.close(true); this.prayers(); }

  newCiv(x, y) {
    const G = this.G, r = new RNG(Date.now() >>> 0), L = makeLang(r), free = CIV_COLORS.map((_, i) => i).filter(i => !G.alive().some(c => c.color === i)); const f = this.form = { x, y, L, r, name: peopleName(r, L), color: free.length ? r.pick(free) : 0, em: r.pick(EMBLEMS), tr: r.pick(TRAITS).id };
    this.open({ modal: true, icon: icon('cuna', 'l'), title: 'Un pueblo nuevo', sub: BIOMES[G.world.biome[idx(x, y)]].name, body: '', foot: `<button class="btn" data-a="birth">Dar vida</button>` }); this.drawForm(); return f;
  }
  drawForm() { const f = this.form, b = $('shBody'), t = b.scrollTop; b.innerHTML = `<h3 style="margin-top:2px">Nombre</h3><div class="with"><input class="field" id="cName" maxlength="14" value="${esc(f.name)}" autocomplete="off" spellcheck="false" aria-label="Nombre del pueblo"><button class="sqb" data-a="cDice" aria-label="Otro nombre">${icon('dado')}</button></div><h3>Estandarte</h3><div class="chips">${CIV_COLORS.map((c, i) => `<button class="sw ${i === f.color ? 'on' : ''}" style="background:${c}" data-a="cCol" data-v="${i}" aria-label="Color ${i + 1}"></button>`).join('')}</div><div class="chips" style="margin-top:9px">${EMBLEMS.map(e => `<button class="emo ${e === f.em ? 'on' : ''}" data-a="cEm" data-v="${e}" aria-label="${e}">${emblem(e, CIV_COLORS[f.color])}</button>`).join('')}</div><h3>¿Cómo son?</h3><div class="chips">${TRAITS.map(q => `<button class="chip ${q.id === f.tr ? 'on' : ''}" data-a="cTr" data-v="${q.id}">${icon(q.icon, 's')}${q.name}</button>`).join('')}</div><p style="min-height:2.7em">${TRAIT[f.tr].desc}</p>`; b.scrollTop = t; $('cName').addEventListener('input', e => { f.name = e.target.value; }); }
  on_cDice() { const f = this.form; f.L = makeLang(f.r); f.name = peopleName(f.r, f.L); this.drawForm(); A.sfx('tap'); }
  on_cCol(d) { this.form.color = +d.v; this.drawForm(); A.sfx('tap'); }
  on_cEm(d) { this.form.em = d.v; this.drawForm(); A.sfx('tap'); }
  on_cTr(d) { this.form.tr = d.v; this.drawForm(); A.sfx('tap'); }
  on_birth() {
    const f = this.form, G = this.G; const e = P.validSite(G, f.x, f.y); if (e) { alertBar(e); return; } if (!P.canPay(G, 'civ')) { alertBar('Te falta fe.'); return; }
    if (G.opts.mode !== 'creativo') G.faith -= POWER.civ.cost; G.count.civ++; G.good += 1;
    const best = G.alive().length ? Math.max(...G.alive().map(c => c.tn)) : 0;
    const c = G.createCiv(f.x, f.y, { name: f.name.trim().replace(/^los\s+/i, '') || peopleName(f.r, f.L), lang: f.L, color: f.color, emblem: f.em, traits: [f.tr], devotion: 85, tn: Math.floor(best * .55) }); G.effect('beam', f.x, f.y); this.close(true); this.app.done({ ok: true }); this.app.V.flyTo(f.x, f.y, 2.6); return c;
  }
  traits(v) { this.form = { v, sel: v.traits.slice() }; this.open({ modal: true, icon: emblem(v.emblem, col(v), 'l'), title: 'Moldear valores', sub: 'Elige hasta tres para los ' + esc(v.name), foot: `<button class="btn" data-a="saveTraits">${icon('fe')}Moldear (${P.costOf(this.G, 'valores')})</button>` }); this.drawTraits(); }
  drawTraits() { const f = this.form; $('shBody').innerHTML = TRAITS.map(t => `<button class="row" data-a="tgTrait" data-v="${t.id}">${icon(t.icon)}<span class="g"><b>${t.name}</b><small>${t.desc}</small></span>${f.sel.includes(t.id) ? icon('listo') : ''}</button>`).join(''); }
  on_tgTrait(d) { const s = this.form.sel, i = s.indexOf(d.v); if (i >= 0) { if (s.length > 1) s.splice(i, 1); } else { if (s.length >= 3) s.shift(); s.push(d.v); } const t = $('shBody').scrollTop; this.drawTraits(); $('shBody').scrollTop = t; A.sfx('tap'); }
  on_saveTraits() { const f = this.form; if (!f.v.alive) { this.close(); return; } const r = P.setTraits(this.G, f.v, f.sel); if (!r.ok) { alertBar(r.msg); return; } this.close(true); this.app.done(r); }

  on_menu() { this.menu(); }
  menu() { A.sfx('open'); const s = S.settings; this.open({ modal: true, title: esc(this.G.name), sub: `Semilla: ${esc(this.G.world.seedText)}`, body: `<div class="chips" style="margin-bottom:12px"><button class="chip ${s.sound ? 'on' : ''}" data-a="snd">${icon(s.sound ? 'sonido' : 'mudo', 's')}Sonido</button><button class="chip ${s.music ? 'on' : ''}" data-a="mus">${icon(s.music ? 'sonido' : 'mudo', 's')}Música</button></div><div style="display:grid;gap:8px"><button class="btn wide" data-a="closeSheet">Seguir</button><button class="btn alt wide" data-a="goals">Designios</button><button class="btn alt wide" data-a="help">Cómo se juega</button><button class="btn alt wide" data-a="leave">Guardar y salir</button></div>` }); }
  on_snd() { S.settings.sound = !S.settings.sound; S.saveSettings(); A.setOn(S.settings.sound); this.app.G ? this.menu() : 0; }
  on_mus() { S.settings.music = !S.settings.music; S.saveSettings(); A.setMusic(S.settings.music); this.app.G ? this.menu() : 0; }
  on_leave() { this.close(true); this.app.leave(); }
  on_help() { this.help(); }
  help(first) { const R = (i, t, d) => `<div class="row">${icon(i, 'l')}<span class="g"><b>${t}</b><small style="font-size:16px">${d}</small></span></div>`; this.open({ modal: true, title: first ? 'Eres su dios' : 'Cómo se juega', body: R('mano', 'Mira', 'Arrastra para moverte y pellizca para acercarte. Toca una ciudad o su tierra para conocerla.') + R('cuna', 'Actúa', 'Abre un grupo de poderes abajo, elige uno y toca el mapa. Con los de Tierra, arrastra el dedo.') + R('fe', 'La fe es tu poder', 'Cada milagro cuesta fe. La recuperas cuando los pueblos te aman o te temen.') + R('corazon', 'Escucha', 'Cuando un pueblo te reza aparece un globo. Tócalo para concederlo por menos fe, o para atemorizarlos.') + R('play3', 'Deja pasar el tiempo', 'De la Edad de Piedra a las estrellas hay una media hora a velocidad normal.'), foot: `<button class="btn" data-a="closeSheet">${first ? 'Empezar' : 'Entendido'}</button>`, onClose: () => { if (this.G && !this.G.alive().length) this.category('crear'); } }); }

  eraCard(e) { const el = $('era'); A.sfx('era'); el.hidden = true; void el.offsetWidth; el.innerHTML = `<div><span class="num">${fmtYear(this.G.year)}</span><h1>${ERAS[e].name}</h1><p>${['', 'El metal cambia de forma y de dueño.', 'Los pueblos escriben leyes y levantan columnas.', 'Castillos, campanas y caminos embarrados.', 'El mundo se mira al espejo y se pregunta quién es.', 'El humo sube más alto que las oraciones.', 'La noche ya no es oscura.', 'Todos hablan con todos, todo el tiempo.', 'Han aprendido casi todo lo que tú sabías.'][e]}</p></div>`; el.hidden = false; clearTimeout(this.eraTm); this.eraTm = setTimeout(() => { el.hidden = true; }, 4400); }
  ending(v) {
    const G = this.G; this.open({ modal: true, mid: true, title: `Los ${esc(v.name)} parten`, sub: `${fmtYear(G.year)} Te recuerdan como «${G.godTitle()}»`, body: `<div style="display:grid;place-items:center"><canvas id="endG" style="width:min(58vw,240px)"></canvas></div><p class="quote" style="text-align:center">Empezaron junto a una hoguera. Hoy buscan otras estrellas, y tal vez otro dios.</p><div class="facts"><div><b>${G.civs.length}</b>pueblos nacidos</div><div><b>${G.civs.filter(c => !c.alive).length}</b>desaparecidos</div><div><b>${G.count.wars}</b>guerras</div><div><b>${G.count.prayer}</b>plegarias atendidas</div><div><b>${Object.keys(G.wonders).length}</b>maravillas</div><div><b>${fmtPop(G.worldPop)}</b>almas</div></div>`, foot: `<button class="btn" data-a="closeSheet">Seguir mirando</button><button class="btn alt" data-a="leaveNew">Otro mundo</button>`, onClose: () => { this.endGlobe = null; } });
    const g = this.endGlobe = new Globe($('endG'), 70); const li = new Uint8Array(W * H); for (const c of G.cities) for (const [a, b] of [[0, 0], [1, 0], [0, 1], [-1, 0], [0, -1]]) li[idx(c.x + a, c.y + b)] = 1; g.lights = li; g.setWorld(G.world); const t = () => { if (!this.endGlobe || !$('endG')) return; g.draw(1 / 30); setTimeout(t, 33); }; t();
  }
  on_leaveNew() { this.endGlobe = null; this.close(true); this.app.leave(); this.newScreen(); }

  // --- Pantallas previas ---
  loading(name, k) { let el = document.querySelector('.load'); if (name == null) { if (el) el.remove(); return; } if (!el) { el = document.createElement('div'); el.className = 'load'; document.body.append(el); } const m = ['Separando las aguas de la tierra', 'Levantando montañas', 'Sembrando los bosques', 'Encendiendo el primer fuego']; el.innerHTML = `<div>${m[Math.min(3, Math.floor(k * 4))]}</div><span class="bar"><i style="width:${pct(k * 100)}%"></i></span>`; }
  resize() { if (this.app.screen !== 'game') paintStars($('stars')); }
  title() {
    this.app.screen = 'title'; document.body.dataset.screen = 'title'; document.body.dataset.era = 'cielo'; paintStars($('stars')); const l = S.list();
    $('front').innerHTML = `<div class="title"><canvas id="globe"></canvas><div><h1>Demiurgo</h1><p>Moldea un mundo y acompaña a sus pueblos de la primera hoguera a las estrellas.</p><div class="menu">${l.length ? `<button class="btn" data-a="cont" data-v="${l[0].id}">Continuar en ${esc(l[0].name)}</button>` : ''}<button class="btn ${l.length ? 'alt' : ''}" data-a="new">Crear un mundo</button>${l.length ? `<button class="btn alt" data-a="worlds">Mis mundos</button>` : ''}</div></div></div>`;
    this.globe = new Globe($('globe'), 88); this.globe.setWorld(generateWorld({ seed: l.length ? l[0].seed : 'demiurgo-' + (Date.now() % 997), type: l.length ? l[0].type : 'continentes' }));
  }
  on_cont(d) { this.app.loadWorld(d.v); } on_new() { A.sfx('open'); this.newScreen(); } on_home() { A.sfx('tap'); this.title(); }
  on_worlds() { A.sfx('open'); this.worlds(); }
  worlds(full) { const l = S.list(); if (!l.length) { this.close(true); this.title(); return; } this.open({ title: full ? 'Tu cielo está lleno' : 'Mis mundos', sub: full ? `Caben ${S.MAX_WORLDS} mundos. Borra uno para crear otro.` : '', body: l.map(w => `<div class="row"><button class="g" style="text-align:left" data-a="${full ? '' : 'cont'}" data-v="${w.id}"><b>${esc(w.name)}</b><small>${ERAS[w.era].name}, ${fmtYear(w.year)}, ${w.civs} ${w.civs === 1 ? 'pueblo' : 'pueblos'}</small></button><button class="btn alt sm" data-a="delW" data-v="${w.id}" data-f="${full ? 1 : ''}" aria-label="Borrar ${esc(w.name)}">${icon('basura')}</button></div>`).join('') }); }
  on_delW(d, b) { if (!b.dataset.sure) { b.dataset.sure = 1; b.textContent = 'Borrar'; b.style.background = '#c23c38'; b.style.color = '#fff'; A.sfx('no'); return; } S.remove(d.v); const full = !!d.f; if (full) { this.close(true); this.toast('Ya hay sitio para un mundo nuevo.'); } else { this.worlds(); this.title2(); } }
  title2() { const has = S.list().length; if (!has) return; const o = this.sheetO; this.sheetO = null; this.title(); this.sheetO = o; }

  newScreen() {
    this.app.screen = 'new'; document.body.dataset.screen = 'new'; document.body.dataset.era = 'cielo'; paintStars($('stars')); this.o = { seed: this.rndSeed(), type: 'azar', sea: 'medio', climate: 'templado', tribes: 4, mode: 'fe' };
    const f = $('front'); f.scrollTop = 0; f.innerHTML = `<div class="new"><div class="head"><button class="x back" data-a="home" aria-label="Volver">${icon('atras')}</button><h2>Un mundo nuevo</h2></div><div class="pre"><canvas id="globe"></canvas><div><h3 id="nwN"></h3><p id="nwD"></p><button class="btn sm" data-a="reroll">${icon('dado')}Otro</button></div></div><div id="nwO"></div><div class="grow"></div><div class="go"><button class="btn wide" data-a="create">Crear este mundo</button></div></div>`; this.globe = new Globe($('globe'), 72); this.drawNew();
  }
  rndSeed() { return SEEDW[(Math.random() * SEEDW.length) | 0] + '-' + (100 + Math.random() * 900 | 0); }
  drawNew(keep) {
    const o = this.o, w = generateWorld(o); this.globe.setWorld(w); $('nwN').textContent = w.name; const big = w.lands.filter(l => l && l.big).length, isl = w.lands.filter(l => l && l.name && !l.big).length; $('nwD').textContent = [big ? `${big} ${big === 1 ? 'continente' : 'continentes'}` : '', isl ? `${isl} ${isl === 1 ? 'isla' : 'islas'}` : ''].filter(Boolean).join(' y ') + '.';
    if (keep) return; const g = (k, L, ops) => `<div><label>${L}</label><div class="chips">${ops.map(([v, n]) => `<button class="chip ${String(o[k]) === String(v) ? 'on' : ''}" data-a="opt" data-k="${k}" data-v="${v}">${n}</button>`).join('')}</div></div>`;
    $('nwO').innerHTML = g('type', 'Forma de la tierra', WORLD_TYPES.map(t => [t.id, t.name])) + g('sea', 'Nivel del mar', [['bajo', 'Bajo'], ['medio', 'Medio'], ['alto', 'Alto']]) + g('climate', 'Clima', [['frio', 'Frío'], ['templado', 'Templado'], ['calido', 'Cálido']]) + g('tribes', 'Tribus al empezar', [[0, 'Ninguna'], [2, '2'], [4, '4'], [7, '7']]) + g('mode', 'Tu poder', [['fe', 'Nace de la fe'], ['creativo', 'Sin límites']]) + `<div><label>Semilla</label><input class="field" id="seedI" maxlength="24" value="${esc(o.seed)}" autocomplete="off" autocapitalize="off" spellcheck="false" aria-label="Semilla del mundo"></div>`;
    $('seedI').addEventListener('input', e => { o.seed = e.target.value.trim() || 'vacio'; clearTimeout(this.sT); this.sT = setTimeout(() => this.drawNew(true), 250); });
  }
  on_opt(d) { this.o[d.k] = d.k === 'tribes' ? +d.v : d.v; this.drawNew(); A.sfx('tap'); }
  on_reroll() { this.o.seed = this.rndSeed(); this.drawNew(); A.sfx('found'); }
  on_create() { if (S.list().length >= S.MAX_WORLDS) { this.worlds(true); return; } A.sfx('choir'); this.app.newWorld(Object.assign({}, this.o)); }
  frontTick(dt) { this.gt = (this.gt || 0) + dt; if (this.globe && this.gt > .03) { this.globe.draw(this.gt); this.gt = 0; } }
}
const TPS = 5;
const meter = (n, v, k = '') => `<div class="meter"><span>${n}<b>${pct(v)}</b></span><span class="bar ${k}"><i style="width:${pct(v)}%"></i></span></div>`;
let barT; function alertBar(t) { let e = document.getElementById('alertB'); if (!e) { e = document.createElement('div'); e.id = 'alertB'; e.className = 'panel'; e.setAttribute('role', 'status'); e.style.cssText = 'position:fixed;left:50%;top:calc(76px + var(--st));transform:translateX(-50%);padding:9px 14px;z-index:20;max-width:88vw;width:max-content;font-size:16.5px'; document.body.append(e); } e.textContent = t; e.hidden = false; clearTimeout(barT); barT = setTimeout(() => { e.hidden = true; }, 2600); }
export { iconURL, hashStr, SPEEDS, H };
