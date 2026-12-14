/* MineroXMR · lógica del panel. Sin dependencias externas. */
"use strict";

const TOKEN = document.querySelector('meta[name="minero-token"]').content;
const $ = (sel, root = document) => root.querySelector(sel);
const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));
const CUSTOM = "__custom__";

const state = {
  status: null, config: null, presets: [], range: "fast",
  history: { rapido: [], lento: [] }, activeTab: "panel",
  configLoaded: false, calcPrefilled: false, offline: false, busy: false,
  earn: null, earnAt: 0,
};

// ============================================================================ API
async function api(path, { method = "GET", body } = {}) {
  const opts = { method, headers: { "X-Minero-Token": TOKEN } };
  if (body !== undefined) { opts.headers["Content-Type"] = "application/json"; opts.body = JSON.stringify(body); }
  let res;
  try { res = await fetch(path, opts); }
  catch (err) { setOffline(true); throw new Error("Sin conexión con MineroXMR"); }
  setOffline(false);
  let data = {};
  try { data = await res.json(); } catch (e) { /* vacío */ }
  if (!res.ok || data.ok === false) throw new Error(data.error || `Error ${res.status}`);
  return data;
}
function setOffline(v) { if (state.offline === v) return; state.offline = v; $("#offline-banner").classList.toggle("hidden", !v); }

// ============================================================================ formatos
const LOCALE = "es";
const nf = (d = 2) => new Intl.NumberFormat(LOCALE, { maximumFractionDigits: d });
function fmtNumber(v, d = 2) { return (v === null || v === undefined || !isFinite(v)) ? "—" : nf(d).format(v); }
function fmtHashrate(v) {
  if (v === null || v === undefined || !isFinite(v)) return "—";
  const u = ["H/s", "kH/s", "MH/s", "GH/s", "TH/s"]; let i = 0;
  while (v >= 1000 && i < u.length - 1) { v /= 1000; i++; }
  return `${fmtNumber(v, v >= 100 ? 1 : 2)} ${u[i]}`;
}
function fmtMoney(v, cur) { return (v === null || !isFinite(v)) ? "—" : `${nf(2).format(v)} ${cur}`; }
function fmtDuration(s) {
  if (!s || s < 0) return "0 s";
  s = Math.round(s); const d = Math.floor(s / 86400), h = Math.floor(s % 86400 / 3600),
    m = Math.floor(s % 3600 / 60), sec = s % 60;
  if (d) return `${d} d ${h} h`; if (h) return `${h} h ${m} min`;
  if (m) return `${m} min ${sec} s`; return `${sec} s`;
}
function fmtAgo(ts) {
  if (!ts) return "nunca"; const diff = Date.now() / 1000 - ts;
  if (diff < 60) return "hace segundos"; if (diff < 3600) return `hace ${Math.floor(diff / 60)} min`;
  if (diff < 86400) return `hace ${Math.floor(diff / 3600)} h`; return `hace ${Math.floor(diff / 86400)} d`;
}
function fmtClock(ts, withSeconds = true) {
  if (!ts) return "—";
  return new Date(ts * 1000).toLocaleTimeString(LOCALE, withSeconds
    ? { hour: "2-digit", minute: "2-digit", second: "2-digit" } : { hour: "2-digit", minute: "2-digit" });
}
function el(tag, attrs = {}, ...kids) {
  const node = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs)) {
    if (k === "text") node.textContent = v; else if (k === "class") node.className = v; else node.setAttribute(k, v);
  }
  for (const kid of kids) if (kid) node.appendChild(kid);
  return node;
}
function setKV(dl, rows) {
  dl.replaceChildren(...rows.flatMap(([k, v]) => [el("dt", { text: k }), el("dd", { text: v })]));
}
let toastTimer = null;
function toast(msg) {
  const t = $("#toast"); t.textContent = msg; t.classList.remove("hidden");
  clearTimeout(toastTimer); toastTimer = setTimeout(() => t.classList.add("hidden"), 4000);
}

// ============================================================================ pestañas
function showTab(name) {
  state.activeTab = name;
  $$(".tab").forEach(b => { const on = b.dataset.tab === name; b.classList.toggle("active", on); b.setAttribute("aria-selected", on); });
  $$(".tab-page").forEach(p => p.classList.toggle("hidden", p.id !== `tab-${name}`));
  if (name === "config") loadConfig(false);
  if (name === "log") refreshLog();
  if (name === "panel") renderChart();
  if (name === "calc" && !state.calcPrefilled) prefillCalc();
}

// ============================================================================ estado
const STATE_LABELS = {
  minando: ["pill-mining", "●"], pausa: ["pill-paused", "❚❚"], preparando: ["pill-connecting", "●"],
  conectando: ["pill-connecting", "●"], error: ["pill-error", "!"], detenido: ["pill-stopped", "■"],
};

async function refreshStatus(withHistory = false) {
  try {
    const s = await api(`/api/estado${withHistory ? "?historial=1" : ""}`);
    state.status = s;
    if (s.historial) { state.history = s.historial; if (state.activeTab === "panel") renderChart(); }
    renderStatus(s);
  } catch (err) { /* el aviso ya se muestra */ }
}

function renderStatus(s) {
  const [cls, icon] = STATE_LABELS[s.estado] || STATE_LABELS.detenido;
  const pill = $("#status-pill"); pill.className = `pill ${cls}`;
  $(".pill-icon", pill).textContent = icon;
  const titles = { minando: "Minando", pausa: "En pausa", preparando: "Preparando",
    conectando: "Conectando", error: "Problema", detenido: "Detenido" };
  const text = s.motivo ? `${titles[s.estado]} · ${s.motivo}` : titles[s.estado];
  $(".pill-text", pill).textContent = text; pill.title = text;

  const toggle = $("#btn-toggle");
  toggle.textContent = (s.minando || s.preparando) ? "Detener" : "Iniciar minería";
  toggle.className = (s.minando || s.preparando) ? "btn btn-danger" : "btn btn-primary";
  toggle.disabled = state.busy;
  const pause = $("#btn-pause");
  pause.classList.toggle("hidden", !s.minando);
  pause.textContent = s.pausa_manual ? "Reanudar" : "Pausar";
  pause.disabled = state.busy;

  $("#onboarding").classList.toggle("hidden", s.configurado);

  const ses = s.sesion, tot = s.totales;
  $("#t-hashrate").textContent = fmtHashrate(s.hashrate);
  const gpu = s.gpu || {};
  let hrSub = s.minando ? `intensidad ${s.intensidad} % · ${s.cpu_nombre || "CPU"}`
    : `Máxima medida: ${fmtHashrate(s.hashrate_maximo)}`;
  if (s.minando && gpu.funcionando) hrSub += ` · GPU ${fmtHashrate(gpu.hashrate)}`;
  $("#t-hashrate-sub").textContent = hrSub;
  $("#t-shares").textContent = fmtNumber(ses.aceptadas, 0);
  const extra = [];
  if (ses.rechazadas) extra.push(`${ses.rechazadas} rechazadas`);
  extra.push(`última ${fmtAgo(ses.ultima_aceptada)}`);
  $("#t-shares-sub").textContent = extra.join(" · ");
  $("#t-time").textContent = fmtDuration(ses.segundos_minando);
  $("#t-time-sub").textContent = `Total: ${fmtDuration(tot.segundos_minando)}`;
  renderEarnings(s);

  // Conexión / XMRig
  const pool = s.pool;
  const rows = [
    ["Estado", pool.conectado ? "✓ Conectado" : (s.minando ? "Conectando…" : "Desconectado")],
    ["Pool", pool.nombre || "—"],
  ];
  if (pool.ping_ms) rows.push(["Latencia", `${fmtNumber(pool.ping_ms, 0)} ms`]);
  if (pool.dificultad) rows.push(["Dificultad de acciones", fmtNumber(pool.dificultad, 0)]);
  if (pool.fallos) rows.push(["Fallos de conexión", fmtNumber(pool.fallos, 0)]);
  rows.push(["Motor", s.xmrig_version ? `XMRig ${s.xmrig_version}` : "XMRig"]);
  if (gpu.activada) {
    rows.push(["GPU (OpenCL)", gpu.funcionando
      ? `Minando ✓ ${gpu.nombre ? "· " + gpu.nombre : ""} (${fmtHashrate(gpu.hashrate)})`
      : "Activada (iniciando…)"]);
  }
  if (s.direccion) rows.push(["Tu dirección", s.direccion.slice(0, 12) + "…" + s.direccion.slice(-6)]);
  setKV($("#pool-info"), rows);

  // Protección
  const p = s.proteccion;
  const battery = p.bateria.disponible
    ? `${p.bateria.en_bateria ? "Usando batería" : "Conectado a la corriente"}${p.bateria.porcentaje != null ? ` · ${p.bateria.porcentaje} %` : ""}`
    : "Sin batería (equipo de escritorio)";
  const temp = p.temperatura != null
    ? `${fmtNumber(p.temperatura, 0)} °C${p.temperatura_maxima ? ` (pausa a ${p.temperatura_maxima} °C)` : ""}`
    : "No disponible en este sistema";
  setKV($("#protect-info"), [
    ["Energía", battery],
    ["Temperatura CPU", temp],
    ["Suspensión", s.suspension_bloqueada ? "Bloqueada mientras mina ✓" : "Permitida"],
  ]);

  // Eventos
  const icons = { ok: "✓", warn: "!", error: "✕", info: "•" };
  const events = s.eventos || [];
  $("#events").replaceChildren(...(events.length ? events.map(ev => el("li", { class: `ev-${ev.tipo}` },
    el("time", { text: fmtClock(ev.hora, false) }),
    el("span", { class: "ev-icon", "aria-hidden": "true", text: icons[ev.tipo] || "•" }),
    el("span", { text: ev.texto }))) : [el("li", { class: "muted", text: "Sin actividad todavía." })]));

  // Totales
  $("#totals").replaceChildren(
    totalBox(fmtNumber(tot.aceptadas, 0), "Acciones aceptadas"),
    totalBox(fmtDuration(tot.segundos_minando), "Tiempo minando"),
    totalBox(fmtCompactHashes(tot.hashes), "Hashes calculados"),
  );
}

function totalBox(value, label) {
  return el("div", { class: "total" }, el("div", { class: "tile-value", text: value }),
    el("div", { class: "tile-label", text: label }));
}
function fmtCompactHashes(v) {
  if (!v) return "0";
  return new Intl.NumberFormat(LOCALE, { notation: "compact", maximumFractionDigits: 1 }).format(v);
}

// Ganancia estimada: se recalcula cada 30 s llamando a la calculadora con la velocidad actual.
async function renderEarnings(s) {
  const now = Date.now();
  if (s.hashrate > 0 && now - state.earnAt > 30000) {
    state.earnAt = now;
    try {
      const r = await api(`/api/calculadora?hashrate=${encodeURIComponent(s.hashrate)}`);
      state.earn = r;
    } catch (e) { /* sin datos de red */ }
  }
  const e = state.earn;
  if (e && s.hashrate > 0) {
    $("#t-earn").textContent = fmtMoney(e.ingreso_mes, e.moneda) + "/mes";
    $("#t-earn-sub").textContent = `${nf(6).format(e.xmr_por_dia)} XMR/día · luz ${fmtMoney(e.costo_electricidad_mes, e.moneda)}/mes`;
  } else {
    $("#t-earn").textContent = "—";
    $("#t-earn-sub").textContent = s.minando ? "Calculando…" : "Inicia la minería para estimar";
  }
}

// ============================================================================ gráfico
function renderChart() {
  const host = $("#chart"); if (!host) return;
  const data = state.range === "fast" ? state.history.rapido : state.history.lento;
  const tbody = $("#chart-table tbody");
  if (!data || data.length < 2) {
    host.innerHTML = `<div class="empty">Todavía no hay datos. La velocidad aparecerá aquí a los pocos segundos de empezar.</div>`;
    tbody.replaceChildren(el("tr", {}, el("td", { colspan: "2", class: "muted", text: "Sin datos" })));
    return;
  }
  const W = host.clientWidth || 800, H = 220, pad = 28;
  const xs = data.map(d => d[0]), ys = data.map(d => d[1]);
  const x0 = Math.min(...xs), x1 = Math.max(...xs), ymax = Math.max(...ys, 1);
  const px = t => pad + (x1 === x0 ? 0 : (t - x0) / (x1 - x0)) * (W - 2 * pad);
  const py = v => H - pad - (v / ymax) * (H - 2 * pad);
  const pts = data.map(d => `${px(d[0]).toFixed(1)},${py(d[1]).toFixed(1)}`).join(" ");
  const area = `${pad},${H - pad} ${pts} ${(W - pad)},${H - pad}`;
  host.innerHTML = `<svg viewBox="0 0 ${W} ${H}" width="100%" height="${H}" preserveAspectRatio="none" role="img">
    <polygon class="area" points="${area}"></polygon>
    <polyline class="line" points="${pts}" fill="none"></polyline>
    <line class="axis-base" x1="${pad}" y1="${H - pad}" x2="${W - pad}" y2="${H - pad}"></line>
    <text class="tick" x="4" y="${py(ymax) + 4}">${fmtHashrate(ymax)}</text>
  </svg>`;
  tbody.replaceChildren(...data.slice(-40).reverse().map(d => el("tr", {},
    el("td", { text: fmtClock(d[0]) }), el("td", { class: "num", text: fmtHashrate(d[1]) }))));
}

// ============================================================================ configuración
async function loadConfig(force) {
  if (state.configLoaded && !force) return;
  try {
    const data = await api("/api/config");
    state.config = data.config; state.presets = data.pools_predefinidos;
    const cfg = data.config, form = $("#config-form");
    for (const input of $$("input[name], select[name]", form)) {
      const v = cfg[input.name];
      if (v === undefined) continue;
      if (input.type === "checkbox") input.checked = Boolean(v); else input.value = v;
    }
    $("#cpu-count").textContent = (state.status && state.status.cpus) || navigator.hardwareConcurrency || "?";
    $("#out-intensidad").textContent = cfg.intensidad;
    fillPoolSelect($("#cfg-pool1"), $("#cfg-pool1-url"), cfg.pools[0], false);
    $("#cfg-pool1-tls").checked = Boolean(cfg.pools[0] && cfg.pools[0].tls);
    fillPoolSelect($("#cfg-pool2"), $("#cfg-pool2-url"), cfg.pools[1], true);
    $("#cfg-autoinicio").checked = data.autoinicio.activo;
    $("#autostart-note").textContent = data.autoinicio.activo
      ? `Activo en ${data.autoinicio.sistema}: ${data.autoinicio.archivos.join(", ")}`
      : `Sistema detectado: ${data.autoinicio.sistema}. No requiere permisos de administrador.`;
    $("#data-dir").textContent = data.carpeta_datos;
    const x = data.xmrig || {};
    $("#xmrig-estado").textContent = x.instalado
      ? `XMRig instalado: ${x.ruta}`
      : "XMRig aún no está instalado. Se descargará (verificado) la primera vez que empieces a minar.";
    const tempAvailable = state.status && state.status.proteccion.temperatura != null;
    $("#temp-note").textContent = tempAvailable ? ""
      : "Tu sistema no informa la temperatura del procesador; esta protección no podrá actuar. Usa una intensidad moderada.";
    if (cfg.direccion) validateAddress(cfg.direccion, $("#cfg-direccion-feedback"));
    state.configLoaded = true;
  } catch (err) { toast(err.message); }
}

function fillPoolSelect(select, urlInput, current, allowNone) {
  const opts = [];
  if (allowNone) opts.push(el("option", { value: "", text: "(sin pool de respaldo)" }));
  for (const p of state.presets) opts.push(el("option", { value: p.url, text: p.nombre }));
  opts.push(el("option", { value: CUSTOM, text: "Otro (escribir servidor:puerto)" }));
  select.replaceChildren(...opts);
  if (!current) { select.value = allowNone ? "" : state.presets[0].url; }
  else if (state.presets.some(p => p.url === current.url)) { select.value = current.url; }
  else { select.value = CUSTOM; urlInput.value = current.url; }
  urlInput.classList.toggle("hidden", select.value !== CUSTOM);
}

function collectPools() {
  const pools = [];
  const rows = [["#cfg-pool1", "#cfg-pool1-url", "#cfg-pool1-tls"], ["#cfg-pool2", "#cfg-pool2-url", null]];
  for (const [selId, urlId, tlsId] of rows) {
    const sel = $(selId).value;
    if (sel === "") continue;
    const url = sel === CUSTOM ? $(urlId).value.trim() : sel;
    if (!url) continue;
    const preset = state.presets.find(p => p.url === url);
    pools.push({
      nombre: preset ? preset.nombre : "Pool personalizado", url,
      tls: tlsId ? $(tlsId).checked : false, contrasena: "x",
    });
  }
  return pools;
}

async function saveConfig(event) {
  event.preventDefault();
  const form = $("#config-form");
  const changes = { pools: collectPools() };
  for (const input of $$("input[name], select[name]", form)) {
    if (input.type === "checkbox") changes[input.name] = input.checked;
    else if (input.type === "number" || input.type === "range") changes[input.name] = Number(input.value);
    else changes[input.name] = input.value;
  }
  const feedback = $("#config-feedback");
  feedback.textContent = "Guardando…"; feedback.className = "feedback";
  try {
    const r = await api("/api/config", { method: "POST", body: { config: changes } });
    state.config = r.config; state.configLoaded = false;
    feedback.textContent = "✓ Cambios guardados"; feedback.className = "feedback ok";
    toast("Configuración guardada");
  } catch (err) {
    feedback.textContent = "✕ " + err.message; feedback.className = "feedback bad";
  }
}

let addrTimer = null;
async function validateAddress(value, target) {
  if (!value) { target.textContent = ""; return false; }
  try {
    const r = await api("/api/validar-direccion", { method: "POST", body: { direccion: value } });
    target.textContent = (r.valida ? "✓ " : "✕ ") + r.mensaje;
    target.className = "feedback " + (r.valida ? "ok" : "bad");
    return r.valida;
  } catch (e) { return false; }
}

// ============================================================================ onboarding
async function saveOnboarding() {
  const value = $("#onb-address").value.trim();
  const btn = $("#onb-save");
  btn.disabled = true;
  try {
    await api("/api/config", { method: "POST", body: { config: { direccion: value } } });
    await api("/api/iniciar", { method: "POST" });
    toast("¡Listo! Preparando XMRig y empezando a minar…");
    state.configLoaded = false;
  } catch (err) { $("#onb-feedback").textContent = "✕ " + err.message; $("#onb-feedback").className = "feedback bad"; }
  btn.disabled = false;
}

// ============================================================================ calculadora
function prefillCalc() {
  const cfg = state.config, s = state.status;
  if (!cfg) return;
  if (s && (s.hashrate_maximo || s.hashrate)) $("#calc-hashrate").value = Math.round(s.hashrate_maximo || s.hashrate);
  $("#calc-watts").value = cfg.consumo_watts; $("#calc-kwh").value = cfg.precio_kwh; $("#calc-moneda").value = cfg.moneda;
  state.calcPrefilled = true;
}
async function runCalc() {
  const q = new URLSearchParams({
    hashrate: $("#calc-hashrate").value || "0", watts: $("#calc-watts").value || "0",
    kwh: $("#calc-kwh").value || "0", moneda: $("#calc-moneda").value,
  });
  try {
    const r = await api(`/api/calculadora?${q.toString()}`);
    const cur = r.moneda, box = $("#calc-results");
    $("#calc-source").textContent = `Fuente: ${r.fuente}${r.aproximado ? " (aproximado)" : ""}`;
    box.classList.remove("hidden");
    box.innerHTML = `
      <div class="grid">
        <div><span class="muted small">Tu velocidad</span><div>${fmtHashrate(r.hashrate)}</div></div>
        <div><span class="muted small">Red de Monero</span><div>${fmtHashrate(r.hashrate_red)}</div></div>
        <div><span class="muted small">Precio XMR</span><div>${fmtMoney(r.precio_xmr, cur)}</div></div>
        <div><span class="muted small">Producción</span><div>${nf(6).format(r.xmr_por_dia)} XMR/día</div></div>
        <div><span class="muted small">Ingreso estimado</span><div>${fmtMoney(r.ingreso_mes, cur)}/mes</div></div>
        <div><span class="muted small">Electricidad</span><div>${fmtMoney(r.costo_electricidad_mes, cur)}/mes</div></div>
        <div><span class="muted small">Balance</span><div><strong>${fmtMoney(r.balance_mes, cur)}/mes</strong></div></div>
      </div>
      <p class="muted small" style="margin-top:12px">${r.resumen}</p>`;
  } catch (err) { toast(err.message); }
}

// ============================================================================ registro
async function refreshLog() {
  try {
    const data = await api("/api/registro");
    const box = $("#log");
    box.replaceChildren(...data.lineas.map(l => el("div", { class: `lv-${l.nivel}` },
      el("span", { class: "muted", text: fmtClock(l.hora) + " " }), document.createTextNode(l.texto))));
    if ($("#log-follow").checked) box.scrollTop = box.scrollHeight;
  } catch (e) { /* ignora */ }
}

// ============================================================================ acciones
async function toggleMining() {
  state.busy = true; renderStatus(state.status || { estado: "detenido", sesion: {}, totales: {}, pool: {}, proteccion: { bateria: {} } });
  try {
    if (state.status && (state.status.minando || state.status.preparando)) await api("/api/detener", { method: "POST" });
    else await api("/api/iniciar", { method: "POST" });
  } catch (err) { toast(err.message); }
  state.busy = false; refreshStatus();
}
async function togglePause() {
  try {
    if (state.status && state.status.pausa_manual) await api("/api/reanudar", { method: "POST" });
    else await api("/api/pausar", { method: "POST" });
  } catch (err) { toast(err.message); }
  refreshStatus();
}

// ============================================================================ init
function init() {
  $$(".tab").forEach(b => b.addEventListener("click", () => showTab(b.dataset.tab)));
  $$("[data-goto]").forEach(a => a.addEventListener("click", e => { e.preventDefault(); showTab(a.dataset.goto); }));
  $$("[data-dismiss]").forEach(b => b.addEventListener("click", () => $("#" + b.dataset.dismiss).classList.add("hidden")));
  $$(".seg").forEach(b => b.addEventListener("click", () => {
    state.range = b.dataset.range; $$(".seg").forEach(x => x.classList.toggle("active", x === b)); renderChart();
  }));
  $("#btn-toggle").addEventListener("click", toggleMining);
  $("#btn-pause").addEventListener("click", togglePause);
  $("#btn-quit").addEventListener("click", async () => {
    if (confirm("¿Cerrar MineroXMR? Dejará de minar.")) { try { await api("/api/salir", { method: "POST" }); } catch (e) {} }
  });
  $("#config-form").addEventListener("submit", saveConfig);
  $("#cfg-intensidad").addEventListener("input", e => $("#out-intensidad").textContent = e.target.value);
  for (const [sel, url] of [["#cfg-pool1", "#cfg-pool1-url"], ["#cfg-pool2", "#cfg-pool2-url"]]) {
    $(sel).addEventListener("change", () => $(url).classList.toggle("hidden", $(sel).value !== CUSTOM));
  }
  let t1 = null;
  $("#cfg-direccion").addEventListener("input", e => {
    clearTimeout(t1); t1 = setTimeout(() => validateAddress(e.target.value.trim(), $("#cfg-direccion-feedback")), 350);
  });
  $("#onb-address").addEventListener("input", async e => {
    const ok = await validateAddress(e.target.value.trim(), $("#onb-feedback"));
    $("#onb-save").disabled = !ok;
  });
  $("#onb-save").addEventListener("click", saveOnboarding);
  $("#calc-run").addEventListener("click", runCalc);

  refreshStatus(true);
  setInterval(() => refreshStatus(state.activeTab === "panel"), 2000);
  setInterval(() => { if (state.activeTab === "log") refreshLog(); }, 2000);
}
document.addEventListener("DOMContentLoaded", init);
