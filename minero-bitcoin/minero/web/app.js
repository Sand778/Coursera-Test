/* MineroBTC · lógica del panel. Sin dependencias externas. */
"use strict";

const TOKEN = document.querySelector('meta[name="minero-token"]').content;
const $ = (sel, root = document) => root.querySelector(sel);
const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));

const state = {
  status: null,
  config: null,
  presets: [],
  range: "fast",
  history: { rapido: [], lento: [] },
  activeTab: "panel",
  configLoaded: false,
  calcPrefilled: false,
  offline: false,
  busy: false,
};

// ============================================================================ API

async function api(path, { method = "GET", body } = {}) {
  const opts = { method, headers: { "X-Minero-Token": TOKEN } };
  if (body !== undefined) {
    opts.headers["Content-Type"] = "application/json";
    opts.body = JSON.stringify(body);
  }
  let res;
  try {
    res = await fetch(path, opts);
  } catch (err) {
    setOffline(true);
    throw new Error("Sin conexión con MineroBTC");
  }
  setOffline(false);
  let data = {};
  try { data = await res.json(); } catch (e) { /* respuesta vacía */ }
  if (!res.ok || data.ok === false) {
    throw new Error(data.error || `Error ${res.status}`);
  }
  return data;
}

function setOffline(value) {
  if (state.offline === value) return;
  state.offline = value;
  $("#offline-banner").classList.toggle("hidden", !value);
}

// ============================================================================ formatos

const LOCALE = "es";
const nf = (digits = 2) => new Intl.NumberFormat(LOCALE, { maximumFractionDigits: digits });

function fmtNumber(value, digits = 2) {
  if (value === null || value === undefined || !isFinite(value)) return "—";
  return nf(digits).format(value);
}

function fmtHashrate(value) {
  if (value === null || value === undefined || !isFinite(value)) return "—";
  const units = ["H/s", "kH/s", "MH/s", "GH/s", "TH/s", "PH/s", "EH/s", "ZH/s"];
  let i = 0;
  while (value >= 1000 && i < units.length - 1) { value /= 1000; i++; }
  return `${fmtNumber(value, value >= 100 ? 0 : 2)} ${units[i]}`;
}

function fmtCompact(value) {
  if (value === null || value === undefined || !isFinite(value)) return "—";
  if (value === 0) return "0";
  if (Math.abs(value) < 1) return new Intl.NumberFormat(LOCALE, { maximumSignificantDigits: 3 }).format(value);
  return new Intl.NumberFormat(LOCALE, { notation: "compact", maximumFractionDigits: 2 }).format(value);
}

function fmtBig(value) {
  if (value === null || value === undefined || !isFinite(value)) return "—";
  const steps = [[1e18, "trillones"], [1e12, "billones"], [1e9, "mil millones"], [1e6, "millones"]];
  for (const [size, word] of steps) {
    if (value >= size) return `${fmtNumber(value / size, 1)} ${word}`;
  }
  return fmtNumber(value, 0);
}

function fmtDuration(seconds) {
  if (seconds === null || seconds === undefined || !isFinite(seconds)) return "—";
  seconds = Math.max(0, Math.floor(seconds));
  const d = Math.floor(seconds / 86400), h = Math.floor((seconds % 86400) / 3600);
  const m = Math.floor((seconds % 3600) / 60), s = seconds % 60;
  if (d > 0) return `${d} d ${h} h`;
  if (h > 0) return `${h} h ${String(m).padStart(2, "0")} min`;
  if (m > 0) return `${m} min ${String(s).padStart(2, "0")} s`;
  return `${s} s`;
}

function fmtClock(ts, withSeconds = true) {
  const opts = { hour: "2-digit", minute: "2-digit" };
  if (withSeconds) opts.second = "2-digit";
  return new Date(ts * 1000).toLocaleTimeString(LOCALE, opts);
}

function fmtAgo(ts) {
  if (!ts) return "nunca";
  return `hace ${fmtDuration(Date.now() / 1000 - ts)}`;
}

function fmtMoney(value, currency) {
  if (value === null || value === undefined || !isFinite(value)) return "—";
  const abs = Math.abs(value);
  const opts = abs !== 0 && abs < 0.01
    ? { style: "currency", currency, maximumSignificantDigits: 3 }
    : { style: "currency", currency, maximumFractionDigits: 2 };
  return new Intl.NumberFormat(LOCALE, opts).format(value);
}

function fmtProbability(p) {
  if (p === null || p === undefined || !isFinite(p)) return "—";
  if (p <= 0) return "0";
  if (p >= 0.01) return `${fmtNumber(p * 100, 1)} %`;
  return `1 entre ${fmtBig(1 / p)}`;
}

// ============================================================================ utilidades DOM

function el(tag, attrs = {}, ...children) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(attrs)) {
    if (key === "class") node.className = value;
    else if (key === "text") node.textContent = value;
    else node.setAttribute(key, value);
  }
  for (const child of children) {
    if (child !== null && child !== undefined) node.append(child);
  }
  return node;
}

function setKV(dl, rows) {
  dl.replaceChildren(...rows.flatMap(([k, v]) => [el("dt", { text: k }), el("dd", { text: v })]));
}

let toastTimer = null;
function toast(message) {
  const box = $("#toast");
  box.textContent = message;
  box.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => box.classList.add("hidden"), 3500);
}

function setFeedback(node, message, kind) {
  node.textContent = message || "";
  node.classList.toggle("ok", kind === "ok");
  node.classList.toggle("bad", kind === "bad");
}

function debounce(fn, ms) {
  let timer;
  return (...args) => { clearTimeout(timer); timer = setTimeout(() => fn(...args), ms); };
}

// ============================================================================ pestañas

function showTab(name) {
  if (!$(`#tab-${name}`)) name = "panel";
  state.activeTab = name;
  $$(".tab").forEach((tab) => {
    const active = tab.dataset.tab === name;
    tab.classList.toggle("active", active);
    tab.setAttribute("aria-selected", String(active));
  });
  $$(".tab-page").forEach((page) => page.classList.toggle("hidden", page.id !== `tab-${name}`));
  if (location.hash !== `#${name}`) history.replaceState(null, "", `#${name}`);
  if (name === "config") loadConfig(false);
  if (name === "calc") prefillCalculator();
  if (name === "log") refreshLog();
  if (name === "panel") renderChart();
}

// ============================================================================ estado

const STATE_LABELS = {
  minando: ["pill-mining", "●"],
  pausa: ["pill-paused", "❚❚"],
  conectando: ["pill-connecting", "●"],
  error: ["pill-error", "!"],
  detenido: ["pill-stopped", "■"],
};

async function refreshStatus(withHistory = false) {
  try {
    const status = await api(`/api/estado${withHistory ? "?historial=1" : ""}`);
    state.status = status;
    if (status.historial) {
      state.history = status.historial;
      if (state.activeTab === "panel") renderChart();
    }
    renderStatus(status);
  } catch (err) {
    /* el aviso de "sin conexión" ya se muestra */
  }
}

function renderStatus(s) {
  // Píldora de estado: icono + texto (nunca solo color).
  const [cls, icon] = STATE_LABELS[s.estado] || STATE_LABELS.detenido;
  const pill = $("#status-pill");
  pill.className = `pill ${cls}`;
  $(".pill-icon", pill).textContent = icon;
  const titles = { minando: "Minando", pausa: "En pausa", conectando: "Conectando", error: "Problema", detenido: "Detenido" };
  const text = s.motivo ? `${titles[s.estado]} · ${s.motivo}` : titles[s.estado];
  $(".pill-text", pill).textContent = text;
  pill.title = text;

  const toggle = $("#btn-toggle");
  toggle.textContent = s.minando ? "Detener" : "Iniciar minería";
  toggle.className = s.minando ? "btn btn-danger" : "btn btn-primary";
  toggle.disabled = state.busy;
  const pause = $("#btn-pause");
  pause.classList.toggle("hidden", !s.minando);
  pause.textContent = s.pausa_manual ? "Reanudar" : "Pausar";
  pause.disabled = state.busy;

  $("#onboarding").classList.toggle("hidden", s.configurado);

  // Tiles
  const sesion = s.sesion, totales = s.totales;
  $("#t-hashrate").textContent = fmtHashrate(s.hashrate);
  let hashrateSub = s.minando
    ? `${s.hilos_activos} de ${s.cpus} núcleos · intensidad ${s.intensidad} %`
    : `Máxima medida: ${fmtHashrate(s.hashrate_maximo)}`;
  if (s.minando && s.gpu && s.gpu.funcionando) hashrateSub += ` · GPU ${fmtHashrate(s.gpu.hashrate)}`;
  $("#t-hashrate-sub").textContent = hashrateSub;
  $("#t-shares").textContent = fmtNumber(sesion.aceptadas, 0);
  const extra = [];
  if (sesion.rechazadas) extra.push(`${sesion.rechazadas} rechazadas`);
  if (sesion.obsoletas) extra.push(`${sesion.obsoletas} caducadas`);
  extra.push(`última ${fmtAgo(sesion.ultima_aceptada)}`);
  $("#t-shares-sub").textContent = extra.join(" · ");
  $("#t-best").textContent = fmtCompact(sesion.mejor_dificultad);
  $("#t-best-sub").textContent = `Récord histórico: ${fmtCompact(totales.mejor_dificultad)}`;
  $("#t-time").textContent = fmtDuration(sesion.segundos_minando);
  $("#t-time-sub").textContent = `Total: ${fmtDuration(totales.segundos_minando)}`;

  // Pool
  const pool = s.pool;
  const poolStates = { conectado: "✓ Conectado", conectando: "Conectando…", reconectando: "Reconectando…",
    error: "✕ Error", desconectado: "Desconectado" };
  const rows = [
    ["Estado", poolStates[pool.estado] || pool.estado],
    ["Pool", pool.nombre || "—"],
  ];
  if (pool.detalle && pool.estado !== "conectado") rows.push(["Detalle", pool.detalle]);
  rows.push(["Servidor", pool.url || "—"]);
  rows.push(["Dificultad de acciones", pool.dificultad ? fmtCompact(pool.dificultad) : "—"]);
  rows.push(["Dificultad de la red", s.red.dificultad ? fmtBig(s.red.dificultad) : "—"]);
  if (s.red.altura) rows.push(["Bloque actual", fmtNumber(s.red.altura, 0)]);
  if (pool.latencia_ms) rows.push(["Latencia", `${fmtNumber(pool.latencia_ms, 0)} ms`]);
  if (pool.conectado_desde) rows.push(["Conectado desde", fmtAgo(pool.conectado_desde)]);
  if (s.direccion) rows.push(["Tu dirección", s.direccion]);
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
    ["Inactividad", p.inactividad_disponible ? `${fmtDuration(p.inactividad_segundos)} sin usar el equipo` : "No disponible en este sistema"],
    ["Suspensión", s.suspension_bloqueada ? "Bloqueada mientras mina ✓" : "Permitida"],
  ]);

  // GPU (tarjeta gráfica): se muestra solo si hay una disponible o está activada.
  const g = s.gpu || {};
  const gpuCard = $("#gpu-card");
  if (g.disponible || g.activada) {
    gpuCard.classList.remove("hidden");
    const estado = !g.disponible ? "No disponible"
      : !g.activada ? "Desactivada"
      : g.funcionando ? "Minando ✓"
      : s.minando ? "Activada (iniciando…)" : "Activada (empezará al minar)";
    const grows = [["Estado", estado]];
    if (g.nombre) grows.push(["Dispositivo", g.nombre]);
    if (g.activada && g.funcionando) grows.push(["Velocidad de la GPU", fmtHashrate(g.hashrate)]);
    if (g.error) grows.push(["Aviso", g.error]);
    setKV($("#gpu-info"), grows);
    $("#gpu-note").textContent = g.activada
      ? "La GPU calcula más rápido, pero consume más electricidad y no mejora de forma apreciable tus probabilidades."
      : "Puedes activarla en Configuración → Tarjeta gráfica (GPU).";
  } else {
    gpuCard.classList.add("hidden");
  }

  // Acciones recientes
  const tbody = $("#shares-table tbody");
  const shares = s.acciones_recientes || [];
  if (!shares.length) {
    tbody.replaceChildren(el("tr", {}, el("td", { colspan: "4", class: "muted", text: s.minando
      ? "Aún no hay acciones. Con una CPU pueden tardar desde segundos hasta varios minutos."
      : "Inicia la minería para ver acciones." })));
  } else {
    tbody.replaceChildren(...shares.map((sh) => el("tr", {},
      el("td", { text: fmtClock(sh.hora) }),
      el("td", {}, el("span", { class: `badge ${sh.aceptada ? "badge-ok" : "badge-bad"}`,
        text: sh.aceptada ? "✓ Aceptada" : `✕ ${sh.motivo || "Rechazada"}` })),
      el("td", { class: "num", text: fmtCompact(sh.dificultad) }),
      el("td", { class: "num", text: sh.latencia_ms != null ? `${fmtNumber(sh.latencia_ms, 0)} ms` : "—" }),
    )));
  }

  // Eventos
  const icons = { ok: "✓", warn: "!", error: "✕", info: "•" };
  const events = s.eventos || [];
  $("#events").replaceChildren(...(events.length ? events.map((ev) => el("li", { class: `ev-${ev.tipo}` },
    el("time", { text: fmtClock(ev.hora, false) }),
    el("span", { class: "ev-icon", "aria-hidden": "true", text: icons[ev.tipo] || "•" }),
    el("span", { text: ev.texto }),
  )) : [el("li", { class: "muted", text: "Sin actividad todavía." })]));

  // Totales
  const totalRows = [
    ["Hashes calculados", fmtBig(totales.hashes_totales)],
    ["Acciones aceptadas", fmtNumber(totales.acciones_aceptadas, 0)],
    ["Mejor dificultad", fmtCompact(totales.mejor_dificultad)],
    ["Tiempo minando", fmtDuration(totales.segundos_minando)],
    ["Bloques encontrados", fmtNumber(totales.bloques_encontrados, 0)],
  ];
  $("#totals").replaceChildren(...totalRows.map(([k, v]) => el("div", {}, el("strong", { text: v }), k)));
}

// ============================================================================ gráfico

function niceStep(max, count) {
  const raw = max / count;
  const power = Math.pow(10, Math.floor(Math.log10(raw)));
  const base = raw / power;
  const nice = base <= 1 ? 1 : base <= 2 ? 2 : base <= 2.5 ? 2.5 : base <= 5 ? 5 : 10;
  return nice * power;
}

function renderChart() {
  const box = $("#chart");
  const points = state.history[state.range === "fast" ? "rapido" : "lento"] || [];
  const W = Math.max(280, box.clientWidth), H = box.clientHeight || 240;
  const m = { l: 72, r: 16, t: 12, b: 28 };
  const svgNS = "http://www.w3.org/2000/svg";
  const svg = document.createElementNS(svgNS, "svg");
  svg.setAttribute("viewBox", `0 0 ${W} ${H}`);
  svg.setAttribute("role", "img");

  if (points.length < 2 || points.every((p) => p[1] === 0)) {
    const t = document.createElementNS(svgNS, "text");
    t.setAttribute("x", W / 2); t.setAttribute("y", H / 2); t.setAttribute("text-anchor", "middle");
    t.setAttribute("class", "empty");
    t.textContent = "Todavía no hay datos. La velocidad aparecerá aquí a los pocos segundos de empezar.";
    svg.append(t);
    box.replaceChildren(svg);
    renderChartTable([]);
    return;
  }

  const t0 = points[0][0], t1 = points[points.length - 1][0];
  const maxV = Math.max(...points.map((p) => p[1]), 1);
  const step = niceStep(maxV, 4);
  const yMax = Math.ceil(maxV / step) * step;
  const x = (t) => m.l + ((t - t0) / Math.max(1, t1 - t0)) * (W - m.l - m.r);
  const y = (v) => H - m.b - (v / yMax) * (H - m.t - m.b);

  let html = '<g class="grid">';
  for (let v = 0; v <= yMax + step / 2; v += step) {
    html += `<line x1="${m.l}" x2="${W - m.r}" y1="${y(v)}" y2="${y(v)}"></line>`;
  }
  html += "</g>";
  for (let v = 0; v <= yMax + step / 2; v += step) {
    html += `<text class="tick" x="${m.l - 8}" y="${y(v) + 4}" text-anchor="end">${fmtHashrate(v)}</text>`;
  }
  // Etiquetas de hora sin repetir: con segundos si el periodo es corto.
  const withSeconds = t1 - t0 < 600;
  const xTicks = Math.max(1, Math.min(6, Math.floor((W - m.l - m.r) / (withSeconds ? 110 : 90))));
  let lastLabel = "";
  for (let i = 0; i <= xTicks; i++) {
    const t = t0 + ((t1 - t0) * i) / xTicks;
    const label = fmtClock(t, withSeconds);
    if (label === lastLabel) continue;
    lastLabel = label;
    const anchor = i === 0 ? "start" : i === xTicks ? "end" : "middle";
    html += `<text class="tick" x="${x(t)}" y="${H - 8}" text-anchor="${anchor}">${label}</text>`;
  }
  html += `<line class="axis-base" x1="${m.l}" x2="${W - m.r}" y1="${y(0)}" y2="${y(0)}"></line>`;
  const line = points.map((p, i) => `${i ? "L" : "M"}${x(p[0]).toFixed(1)},${y(p[1]).toFixed(1)}`).join("");
  html += `<path class="area" d="${line}L${x(t1).toFixed(1)},${y(0)}L${x(t0).toFixed(1)},${y(0)}Z"></path>`;
  html += `<path class="line" d="${line}"></path>`;
  const last = points[points.length - 1];
  html += `<circle class="end-dot" cx="${x(last[0])}" cy="${y(last[1])}" r="4"></circle>`;
  html += `<line class="crosshair hidden" y1="${m.t}" y2="${y(0)}"></line>`;
  html += '<circle class="hover-dot hidden" r="5"></circle>';
  html += `<rect class="hit" x="${m.l}" y="${m.t}" width="${W - m.l - m.r}" height="${H - m.t - m.b}" fill="transparent"></rect>`;
  svg.innerHTML = html;
  box.replaceChildren(svg);

  // Capa de interacción: línea vertical + tooltip con el valor más cercano.
  const hit = svg.querySelector(".hit"), cross = svg.querySelector(".crosshair"), dot = svg.querySelector(".hover-dot");
  const tip = $("#tooltip");
  const move = (event) => {
    const rect = svg.getBoundingClientRect();
    const px = ((event.clientX - rect.left) / rect.width) * W;
    const t = t0 + ((px - m.l) / (W - m.l - m.r)) * (t1 - t0);
    let lo = 0, hi = points.length - 1;
    while (hi - lo > 1) { const mid = (lo + hi) >> 1; if (points[mid][0] < t) lo = mid; else hi = mid; }
    const p = Math.abs(points[lo][0] - t) < Math.abs(points[hi][0] - t) ? points[lo] : points[hi];
    cross.setAttribute("x1", x(p[0])); cross.setAttribute("x2", x(p[0]));
    dot.setAttribute("cx", x(p[0])); dot.setAttribute("cy", y(p[1]));
    cross.classList.remove("hidden"); dot.classList.remove("hidden");
    tip.replaceChildren(el("strong", { text: fmtHashrate(p[1]) }), fmtClock(p[0], state.range === "fast"));
    tip.classList.remove("hidden");
    const tipX = Math.min(window.innerWidth - tip.offsetWidth - 8, event.clientX + 14);
    tip.style.left = `${tipX}px`;
    tip.style.top = `${event.clientY - tip.offsetHeight - 12}px`;
  };
  const leave = () => { cross.classList.add("hidden"); dot.classList.add("hidden"); tip.classList.add("hidden"); };
  hit.addEventListener("pointermove", move);
  hit.addEventListener("pointerleave", leave);
  renderChartTable(points);
}

function renderChartTable(points) {
  const rows = points.slice(-60).reverse();
  $("#chart-table tbody").replaceChildren(...rows.map((p) => el("tr", {},
    el("td", { text: fmtClock(p[0]) }), el("td", { class: "num", text: fmtHashrate(p[1]) }))));
}

// ============================================================================ acciones

async function withBusy(fn) {
  if (state.busy) return;
  state.busy = true;
  $("#btn-toggle").disabled = true;
  $("#btn-pause").disabled = true;
  try {
    await fn();
  } catch (err) {
    toast(err.message);
  } finally {
    state.busy = false;
    await refreshStatus(true);
  }
}

function toggleMining() {
  withBusy(async () => {
    if (state.status && state.status.minando) {
      await api("/api/detener", { method: "POST", body: {} });
      toast("Minería detenida");
    } else {
      await api("/api/iniciar", { method: "POST", body: {} });
      toast("Minería iniciada. Conectando con el pool…");
    }
  });
}

function togglePause() {
  withBusy(async () => {
    const paused = state.status && state.status.pausa_manual;
    await api(paused ? "/api/reanudar" : "/api/pausar", { method: "POST", body: {} });
  });
}

async function validateAddress(value, feedback) {
  if (!value.trim()) { setFeedback(feedback, "", null); return false; }
  try {
    const result = await api("/api/validar-direccion", { method: "POST", body: { direccion: value } });
    setFeedback(feedback, (result.valida ? "✓ " : "✕ ") + result.mensaje, result.valida ? "ok" : "bad");
    return result.valida;
  } catch (err) {
    setFeedback(feedback, err.message, "bad");
    return false;
  }
}

// ============================================================================ configuración

const CUSTOM = "__custom__";

function fillPoolSelect(select, urlInput, current, allowNone) {
  const options = state.presets.map((p) => el("option", { value: p.url, text: `${p.nombre} — ${p.url}` }));
  if (allowNone) options.unshift(el("option", { value: "", text: "Sin respaldo" }));
  options.push(el("option", { value: CUSTOM, text: "Otro pool (escribir la dirección)…" }));
  select.replaceChildren(...options);
  if (!current) {
    select.value = allowNone ? "" : state.presets[0].url;
  } else if (state.presets.some((p) => p.url === current.url)) {
    select.value = current.url;
  } else {
    select.value = CUSTOM;
    urlInput.value = current.url;
  }
  urlInput.classList.toggle("hidden", select.value !== CUSTOM);
}

async function loadConfig(force) {
  if (state.configLoaded && !force) return;
  try {
    const data = await api("/api/config");
    state.config = data.config;
    state.presets = data.pools_predefinidos;
    const cfg = data.config;
    const form = $("#config-form");
    for (const input of $$("input[name], select[name]", form)) {
      const value = cfg[input.name];
      if (value === undefined) continue;
      if (input.type === "checkbox") input.checked = Boolean(value);
      else input.value = value;
    }
    const cpus = (state.status && state.status.cpus) || navigator.hardwareConcurrency || 4;
    $("#cfg-hilos").max = cpus;
    $("#cpu-count").textContent = cpus;
    $("#out-hilos").textContent = cfg.hilos;
    $("#out-intensidad").textContent = cfg.intensidad;
    fillPoolSelect($("#cfg-pool1"), $("#cfg-pool1-url"), cfg.pools[0], false);
    fillPoolSelect($("#cfg-pool2"), $("#cfg-pool2-url"), cfg.pools[1], true);
    $("#cfg-autoinicio").checked = data.autoinicio.activo;
    $("#autostart-note").textContent = data.autoinicio.activo
      ? `Activo en ${data.autoinicio.sistema}: ${data.autoinicio.archivos.join(", ")}`
      : `Sistema detectado: ${data.autoinicio.sistema}. No requiere permisos de administrador.`;
    $("#data-dir").textContent = data.carpeta_datos;
    // Estado de la GPU en la página de configuración.
    const gpu = data.gpu || {};
    const gpuEstado = $("#cfg-gpu-estado");
    const gpuCheck = $("#cfg-gpu");
    if (gpu.disponible) {
      const dev = (gpu.dispositivos && gpu.dispositivos[0]) || null;
      gpuEstado.textContent = dev
        ? `Tarjeta detectada: ${dev.nombre} (${dev.memoria_mb} MB).`
        : "Se detectó una tarjeta compatible con OpenCL.";
      gpuCheck.disabled = false;
    } else {
      gpuEstado.textContent = "No se detectó una tarjeta compatible. " + (gpu.motivo || "");
      gpuCheck.disabled = true;
      gpuCheck.checked = false;
    }
    const tempAvailable = state.status && state.status.proteccion.temperatura != null;
    $("#temp-note").textContent = tempAvailable ? ""
      : "Tu sistema no informa la temperatura del procesador; esta protección no podrá actuar. Usa una intensidad moderada.";
    if (cfg.direccion) validateAddress(cfg.direccion, $("#cfg-direccion-feedback"));
    state.configLoaded = true;
  } catch (err) {
    toast(err.message);
  }
}

function collectPools() {
  const pools = [];
  for (const [selectId, urlId] of [["#cfg-pool1", "#cfg-pool1-url"], ["#cfg-pool2", "#cfg-pool2-url"]]) {
    const value = $(selectId).value;
    if (!value) continue;
    if (value === CUSTOM) {
      const url = $(urlId).value.trim();
      if (url) pools.push({ nombre: "Pool personalizado", url, contrasena: "x" });
    } else {
      const preset = state.presets.find((p) => p.url === value);
      if (preset && !pools.some((p) => p.url === preset.url)) pools.push({ ...preset });
    }
  }
  return pools;
}

async function saveConfig(event) {
  event.preventDefault();
  const form = $("#config-form");
  const changes = {};
  for (const input of $$("input[name], select[name]", form)) {
    if (input.type === "checkbox") changes[input.name] = input.checked;
    else if (input.type === "number" || input.type === "range") changes[input.name] = Number(input.value);
    else changes[input.name] = input.value;
  }
  changes.pools = collectPools();
  const feedback = $("#config-feedback");
  try {
    const result = await api("/api/config", { method: "POST", body: { config: changes } });
    state.config = result.config;
    setFeedback(feedback, "✓ Cambios guardados", "ok");
    toast(state.status && state.status.minando ? "Guardado. Se aplica sin detener el programa." : "Configuración guardada");
    setTimeout(() => setFeedback(feedback, "", null), 4000);
    refreshStatus(true);
  } catch (err) {
    setFeedback(feedback, `✕ ${err.message}`, "bad");
  }
}

async function toggleAutostart(event) {
  const enable = event.target.checked;
  try {
    const result = await api("/api/autoinicio", { method: "POST", body: { activar: enable } });
    toast(enable ? "MineroBTC se iniciará solo al encender el equipo" : "Inicio automático desactivado");
    $("#autostart-note").textContent = result.autoinicio.activo
      ? `Activo en ${result.autoinicio.sistema}: ${result.autoinicio.archivos.join(", ")}` : "Desactivado.";
  } catch (err) {
    event.target.checked = !enable;
    toast(err.message);
  }
}

async function saveOnboarding() {
  const value = $("#onb-address").value.trim();
  const button = $("#onb-save");
  button.disabled = true;
  try {
    await api("/api/config", { method: "POST", body: { config: { direccion: value } } });
    state.configLoaded = false;
    await api("/api/iniciar", { method: "POST", body: {} });
    toast("¡Listo! Conectando con el pool…");
  } catch (err) {
    setFeedback($("#onb-feedback"), `✕ ${err.message}`, "bad");
  } finally {
    button.disabled = false;
    refreshStatus(true);
  }
}

// ============================================================================ calculadora

function prefillCalculator() {
  if (state.calcPrefilled) return;
  const form = $("#calc-form");
  const s = state.status;
  const cfg = state.config;
  const rate = s ? (s.hashrate_maximo || s.hashrate) : 0;
  form.hashrate.value = rate ? Math.round(rate) : "";
  form.watts.value = cfg ? cfg.consumo_watts : 45;
  form.kwh.value = cfg ? cfg.precio_kwh : 0.15;
  form.moneda.value = cfg ? cfg.moneda : "USD";
  state.calcPrefilled = true;
  if (rate) runCalculator();
  else setFeedback($("#calc-feedback"), "Pulsa «Medir mi equipo» para conocer su velocidad (o inicia la minería).", null);
}

async function runCalculator(event) {
  if (event) event.preventDefault();
  const form = $("#calc-form");
  const params = new URLSearchParams({
    hashrate: form.hashrate.value || 0, watts: form.watts.value || 1,
    kwh: form.kwh.value || 0, moneda: form.moneda.value,
  });
  const feedback = $("#calc-feedback");
  setFeedback(feedback, "Consultando datos actuales de la red de Bitcoin…", null);
  // Recordar consumo, precio de la luz y moneda para la próxima vez.
  api("/api/config", { method: "POST", body: { config: {
    consumo_watts: Number(form.watts.value) || 1, precio_kwh: Number(form.kwh.value) || 0, moneda: form.moneda.value,
  } } }).then((r) => { state.config = r.config; }).catch(() => {});
  try {
    const r = await api(`/api/calculadora?${params}`);
    setFeedback(feedback, "", null);
    renderCalculator(r);
  } catch (err) {
    setFeedback(feedback, `✕ ${err.message}`, "bad");
  }
}

function renderCalculator(r) {
  $("#calc-result").classList.remove("hidden");
  const cur = r.moneda;
  $("#calc-summary").textContent = r.resumen;
  $("#c-time").textContent = r.tiempo_promedio_texto;
  $("#c-prob").textContent = fmtProbability(r.probabilidad_bloque_anio);
  $("#c-income").textContent = fmtMoney(r.ingreso_esperado_mes, cur);
  $("#c-income-sub").textContent = `${fmtNumber(r.satoshis_esperados_dia * 30, 4)} satoshis al mes en promedio`;
  $("#c-cost").textContent = fmtMoney(r.costo_electricidad_mes, cur);
  $("#c-cost-sub").textContent = `${fmtNumber(r.kwh_dia * 30, 1)} kWh al mes`;
  setKV($("#calc-details"), [
    ["Tu velocidad", fmtHashrate(r.hashrate)],
    ["Velocidad de toda la red", fmtHashrate(r.hashrate_red)],
    ["Tu parte de la red", fmtProbability(r.fraccion_de_la_red).replace("1 entre", "1 parte de")],
    ["Un minero ASIC moderno", r.veces_mas_rapido_un_asic ? `${fmtBig(r.veces_mas_rapido_un_asic)} de veces más rápido` : "—"],
    ["Premio si encuentras un bloque", `${fmtNumber(r.recompensa_bloque_btc, 4)} BTC ≈ ${fmtMoney(r.premio_si_encuentras_bloque, cur)}`],
    ["Probabilidad de bloque hoy", fmtProbability(r.probabilidad_bloque_dia)],
    ["Balance mensual promedio", fmtMoney(r.balance_mes, cur)],
    ["Precio de 1 BTC", fmtMoney(r.precio_btc, cur)],
  ]);
  const when = r.red.obtenido ? ` · actualizado ${fmtAgo(r.red.obtenido)}` : "";
  $("#calc-source").textContent = r.red.aproximado
    ? "⚠ Sin conexión a internet: se usan valores aproximados de la red. Los resultados son solo orientativos."
    : `Datos de la red: ${r.red.fuente}${when}. El ingreso promedio es una media matemática: en la práctica es «todo o nada».`;
}

async function measure() {
  const button = $("#btn-measure");
  if (state.status && state.status.minando) {
    $("#calc-form").hashrate.value = Math.round(state.status.hashrate_maximo || state.status.hashrate);
    toast("Usando la velocidad medida durante la minería");
    return runCalculator();
  }
  button.disabled = true;
  button.textContent = "Midiendo… (4 s)";
  try {
    const r = await api("/api/medir", { method: "POST", body: {} });
    $("#calc-form").hashrate.value = Math.round(r.hashrate);
    toast(`Tu equipo calcula ${fmtHashrate(r.hashrate)} con ${r.hilos} núcleo(s)`);
    await runCalculator();
  } catch (err) {
    toast(err.message);
  } finally {
    button.disabled = false;
    button.textContent = "Medir mi equipo";
  }
}

// ============================================================================ registro

async function refreshLog() {
  if (state.activeTab !== "log") return;
  try {
    const data = await api("/api/registro");
    const box = $("#log");
    box.replaceChildren(...data.lineas.map((line) => el("div", { class: `lv-${line.nivel}` },
      el("time", { text: fmtClock(line.hora) }), line.texto)));
    if ($("#log-follow").checked) box.scrollTop = box.scrollHeight;
  } catch (err) { /* sin conexión */ }
}

// ============================================================================ inicio

function bindEvents() {
  $$(".tab").forEach((tab) => tab.addEventListener("click", () => showTab(tab.dataset.tab)));
  document.addEventListener("click", (event) => {
    const link = event.target.closest("[data-goto]");
    if (link) { event.preventDefault(); showTab(link.dataset.goto); }
    const dismiss = event.target.closest("[data-dismiss]");
    if (dismiss) {
      $(`#${dismiss.dataset.dismiss}`).classList.add("hidden");
      try { localStorage.setItem(`oculto-${dismiss.dataset.dismiss}`, "1"); } catch (e) { /* sin almacenamiento */ }
    }
  });
  try {
    if (localStorage.getItem("oculto-reality-note")) $("#reality-note").classList.add("hidden");
  } catch (e) { /* sin almacenamiento */ }

  $("#btn-toggle").addEventListener("click", toggleMining);
  $("#btn-pause").addEventListener("click", togglePause);
  $$(".seg").forEach((btn) => btn.addEventListener("click", () => {
    state.range = btn.dataset.range;
    $$(".seg").forEach((b) => b.classList.toggle("active", b === btn));
    renderChart();
  }));

  const onbInput = $("#onb-address");
  const checkOnboarding = debounce(async () => {
    $("#onb-save").disabled = !(await validateAddress(onbInput.value, $("#onb-feedback")));
  }, 250);
  onbInput.addEventListener("input", checkOnboarding);
  onbInput.addEventListener("keydown", (e) => { if (e.key === "Enter" && !$("#onb-save").disabled) saveOnboarding(); });
  $("#onb-save").addEventListener("click", saveOnboarding);

  const cfgAddress = $("#cfg-direccion");
  cfgAddress.addEventListener("input", debounce(() => validateAddress(cfgAddress.value, $("#cfg-direccion-feedback")), 250));
  $("#cfg-hilos").addEventListener("input", (e) => { $("#out-hilos").textContent = e.target.value; });
  $("#cfg-intensidad").addEventListener("input", (e) => { $("#out-intensidad").textContent = e.target.value; });
  for (const [selectId, urlId] of [["#cfg-pool1", "#cfg-pool1-url"], ["#cfg-pool2", "#cfg-pool2-url"]]) {
    $(selectId).addEventListener("change", () => $(urlId).classList.toggle("hidden", $(selectId).value !== CUSTOM));
  }
  $("#config-form").addEventListener("submit", saveConfig);
  $("#cfg-autoinicio").addEventListener("change", toggleAutostart);

  $("#calc-form").addEventListener("submit", runCalculator);
  $("#btn-measure").addEventListener("click", measure);

  $("#btn-quit").addEventListener("click", async () => {
    if (!confirm("¿Cerrar MineroBTC? La minería se detendrá hasta que vuelvas a abrir el programa.")) return;
    try {
      await api("/api/salir", { method: "POST", body: {} });
    } catch (e) { /* ya cerrado */ }
    document.body.replaceChildren(el("div", { class: "viz-root app" },
      el("main", {}, el("div", { class: "card" }, el("h2", { text: "MineroBTC se ha cerrado." }),
        el("p", { class: "muted", text: "Puedes cerrar esta pestaña. Para volver a minar, abre el programa de nuevo." })))));
    clearInterval(state.timer);
  });

  if ("ResizeObserver" in window) {
    new ResizeObserver(debounce(() => { if (state.activeTab === "panel") renderChart(); }, 100)).observe($("#chart"));
  }
}

async function main() {
  bindEvents();
  await refreshStatus(true);
  await loadConfig(true);
  showTab((location.hash || "#panel").slice(1));
  let tick = 0;
  state.timer = setInterval(() => {
    tick++;
    if (document.hidden && tick % 5) return;  // pestaña oculta: actualizar menos
    refreshStatus(tick % 5 === 0);
    if (tick % 2 === 0) refreshLog();
  }, 1000);
}

main();
