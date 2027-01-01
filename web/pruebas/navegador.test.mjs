// La web usada como la usaría una persona, en un navegador de verdad.
//   npm install && npx playwright install chromium && npm run prueba:navegador
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { createServer } from "node:http";
import { createRequire } from "node:module";
import { extname, normalize } from "node:path";
import { after, before, test } from "node:test";
import { fileURLToPath } from "node:url";

const require = createRequire(import.meta.url);
const { chromium } = require("playwright");
const jsQR = require("jsqr");
const raiz = fileURLToPath(new URL("../../", import.meta.url));
const TIPOS = {
  ".html": "text/html", ".js": "text/javascript", ".mjs": "text/javascript", ".css": "text/css",
  ".json": "application/json", ".svg": "image/svg+xml", ".woff2": "font/woff2",
};

let servidor, navegador, base;
const datos = async (id) => JSON.parse(await readFile(`${raiz}data/v1/${id}.json`, "utf8"));

before(async () => {
  servidor = createServer(async (q, r) => {
    const camino = normalize(decodeURIComponent(new URL(q.url, "http://x").pathname));
    try {
      const b = await readFile(raiz + (camino.endsWith("/") ? `${camino}index.html` : camino));
      r.writeHead(200, { "content-type": TIPOS[extname(camino) || ".html"] ?? "text/plain" }).end(b);
    } catch {
      r.writeHead(404).end();
    }
  });
  await new Promise((ok) => servidor.listen(0, "127.0.0.1", ok));
  base = `http://127.0.0.1:${servidor.address().port}/web/`;
  navegador = await chromium.launch();
});

after(async () => {
  await navegador?.close();
  servidor?.close();
});

async function pagina(t, opciones = {}) {
  const c = await navegador.newContext({ viewport: { width: 390, height: 844 }, reducedMotion: "reduce", ...opciones });
  const p = await c.newPage();
  const fallas = [];
  p.on("pageerror", (e) => fallas.push(e.stack));
  t.after(async () => {
    await c.close();
    assert.deepEqual(fallas, []);
  });
  return p;
}

const pasos = (p) => p.locator(".pasos .textos").allInnerTexts();

async function unaRuta(mall) {
  const d = await datos(mall);
  const arriba = Math.max(...d.floors.map((f) => f.id));
  return { m: mall, p: d.pois.find((x) => x.kind === "exit").id, a: d.stores.find((l) => l.floor === arriba).id };
}

test("de escoger el mall hasta la ruta, y «atrás» deshace paso a paso", async (t) => {
  const p = await pagina(t);
  await p.goto(base);
  await p.getByRole("button", { name: /^Metromall/ }).click();
  await p.getByRole("button", { name: "Busca una tienda o un producto" }).click();
  await p.getByRole("searchbox").fill("cinepolis");
  await p.getByRole("button", { name: /Cinépolis/ }).click();
  await p.getByRole("button", { name: "Cómo llegar" }).click();
  await p.getByRole("button", { name: /Entrada norte/ }).click();
  const todos = await pasos(p);
  assert.match(todos[0], /^Entra/);
  assert.match(todos.at(-1), /^Llegaste a Cinépolis/);
  await p.getByRole("button", { name: "Siguiente" }).click();
  assert.equal(await p.locator(".paso[aria-current]").innerText(), todos[1]);
  await p.goBack();
  await p.getByRole("button", { name: "Cómo llegar" }).waitFor();
  await p.goBack();
  assert.equal(await p.getByRole("searchbox").inputValue(), "cinepolis");
  await p.goBack();
  await p.getByRole("heading", { name: "¿A dónde quieres ir?" }).waitFor();
});

test("el enlace con m, p y a abre la ruta ya armada en los cinco malls", async (t) => {
  const p = await pagina(t);
  for (const mall of ["albrook", "metromall", "multiplaza", "altaplaza", "soho"]) {
    await p.goto(`${base}?${new URLSearchParams(await unaRuta(mall))}`);
    await p.locator(".pasos").waitFor();
    assert.match((await pasos(p)).at(-1), /^Llegaste a/, mall);
    await p.getByText("OpenStreetMap").first().waitFor();
  }
});

test("sin escaleras usa solo elevadores", async (t) => {
  const p = await pagina(t);
  await p.goto(`${base}?${new URLSearchParams(await unaRuta("metromall"))}`);
  await p.getByRole("button", { name: "Sin escaleras", pressed: false }).click();
  await p.getByRole("button", { name: "Sin escaleras", pressed: true }).waitFor();
  const texto = (await pasos(p)).join(" ");
  assert.match(texto, /Toma el elevador/);
  assert.doesNotMatch(texto, /escaleras/);
});

test("un mall, un punto o un local desconocido se explica y deja seguir", async (t) => {
  const p = await pagina(t);
  await p.goto(`${base}?m=nolohay`);
  await p.getByText("No conocemos ese mall").waitFor();
  await p.getByRole("button", { name: /^Soho Mall/ }).waitFor();
  await p.goto(`${base}?m=soho&p=exit-99-99`);
  await p.getByText("No conocemos ese punto").waitFor();
  await p.getByRole("heading", { name: "¿A dónde quieres ir?" }).waitFor();
  await p.goto(`${base}?m=soho&a=ya-no-existe`);
  await p.getByText("Ese lugar ya no está en el mapa").waitFor();
});

test("sin internet lo dice y se puede intentar otra vez", async (t) => {
  const p = await pagina(t);
  await p.route("**/data/v1/*", (r) => r.abort());
  await p.goto(base);
  await p.getByRole("heading", { name: "No pudimos abrir los mapas" }).waitFor();
  await p.unroute("**/data/v1/*");
  await p.getByRole("button", { name: "Intentar otra vez" }).click();
  await p.getByRole("button", { name: /^Albrook Mall/ }).waitFor();
});

test("un nombre con código en los datos se muestra como texto", async (t) => {
  const p = await pagina(t);
  const d = await datos("soho");
  const malo = '<img src=x onerror="window.entro=1">';
  Object.assign(d.stores[0], { name: malo, url: "javascript:window.entro=1", phone: "507 <b>1</b>" });
  await p.route("**/data/v1/soho.json", (r) => r.fulfill({ json: d }));
  await p.goto(`${base}?m=soho&a=${d.stores[0].id}`);
  await p.getByRole("heading", { name: malo }).waitFor();
  assert.equal(await p.getByText("Página web").count(), 0);
  assert.equal(await p.evaluate(() => window.entro), undefined);
});

test("el piso y el plano se manejan con el teclado", async (t) => {
  const p = await pagina(t);
  await p.goto(`${base}?m=albrook&v=mapa`);
  await p.getByRole("radio", { name: "Planta Alta" }).press("Enter");
  assert.equal(await p.getByRole("radio", { name: "Planta Alta" }).getAttribute("aria-checked"), "true");
  await p.locator("#plano").focus();
  for (const k of ["+", "ArrowRight", "ArrowUp", "-"]) await p.keyboard.press(k);
});

test("tocar un local en el plano abre su ficha", async (t) => {
  const p = await pagina(t);
  const d = await datos("soho");
  await p.goto(`${base}?m=soho&a=${d.stores[0].id}`);
  await p.locator("#pisos button").first().waitFor();
  // el plano queda centrado en el local: a su lado derecho están los botones de piso
  const ancho = await p.locator("#pisos").evaluate((e) => e.offsetWidth);
  const caja = await p.locator("#plano").boundingBox();
  await p.goto(`${base}?m=soho&a=${d.pois[0].id}`);
  await p.goBack();
  await p.locator("#plano").click({ position: { x: (caja.width - ancho) / 2, y: caja.height / 2 } });
  await p.getByRole("heading", { name: d.stores[0].name }).waitFor();
});

test("con la letra al 200 % nada se sale de la pantalla", async (t) => {
  const p = await pagina(t, { viewport: { width: 360, height: 740 } });
  const r = await unaRuta("metromall");
  for (const q of [{}, { m: r.m }, { m: r.m, v: "lista", c: "departamentos" }, { m: r.m, a: r.a },
    { m: r.m, a: r.a, v: "origen" }, r]) {
    await p.goto(`${base}?${new URLSearchParams(q)}`);
    await p.evaluate(() => (document.documentElement.style.fontSize = "200%"));
    await p.locator("#panel button").first().waitFor();
    const sobra = await p.evaluate(() => {
      const panel = document.getElementById("panel");
      return Math.max(document.documentElement.scrollWidth - innerWidth, panel.scrollWidth - panel.clientWidth);
    });
    assert.ok(sobra <= 0, `${JSON.stringify(q)} se sale ${sobra} puntos`);
  }
});

test("pantalla del mall: el QR se lleva la misma ruta al teléfono", async (t) => {
  const p = await pagina(t, { viewport: { width: 1080, height: 1920 } });
  const r = await unaRuta("metromall");
  await p.goto(`${base}?${new URLSearchParams({ ...r, pantalla: 1 })}`);
  const foto = await p.locator(".llevar svg").screenshot({ scale: "css" });
  const lienzo = await pagina(t);
  const { ancho, alto, puntos } = await lienzo.evaluate(async (b64) => {
    const i = await createImageBitmap(await (await fetch(`data:image/png;base64,${b64}`)).blob());
    const c = new OffscreenCanvas(i.width, i.height).getContext("2d");
    c.drawImage(i, 0, 0);
    return { ancho: i.width, alto: i.height, puntos: [...c.getImageData(0, 0, i.width, i.height).data] };
  }, foto.toString("base64"));
  const leido = jsQR(new Uint8ClampedArray(puntos), ancho, alto)?.data;
  assert.equal(leido, `${base}?${new URLSearchParams(r)}`);
  const mios = await pasos(p);
  const tel = await pagina(t);
  await tel.goto(leido);
  await tel.locator(".pasos").waitFor();
  assert.deepEqual(await pasos(tel), mios);
});

test("pantalla del mall: vuelve sola al inicio tras 60 segundos sin tocarla", async (t) => {
  const p = await pagina(t, { viewport: { width: 1920, height: 1080 } });
  await p.clock.install();
  const r = await unaRuta("albrook");
  await p.goto(`${base}?${new URLSearchParams({ m: r.m, p: r.p, pantalla: 1 })}`);
  await p.getByRole("button", { name: "Busca una tienda o un producto" }).click();
  await p.getByRole("searchbox").fill("zara");
  await p.locator(".filas .fila").first().click();
  await p.locator(".pasos").waitFor();
  await p.clock.runFor(55_000);
  await p.getByText(/Vuelve al inicio en \d/).waitFor();
  await p.locator(".resumen p").click();
  await p.clock.runFor(55_000);
  await p.locator(".pasos").waitFor();
  await p.clock.runFor(6_000);
  await p.getByRole("heading", { name: "¿A dónde quieres ir?" }).waitFor();
  const q = Object.fromEntries(new URL(p.url()).searchParams);
  assert.deepEqual(q, { pantalla: "1", m: r.m, p: r.p });
});

test("pantalla del mall: no hay enlaces que saquen a la persona de la página", async (t) => {
  const p = await pagina(t, { viewport: { width: 1080, height: 1920 } });
  const r = await unaRuta("metromall");
  for (const q of [{ m: r.m, p: r.p }, { m: r.m, p: r.p, a: r.a, v: "origen" }, r, { m: r.m, a: r.a }]) {
    await p.goto(`${base}?${new URLSearchParams({ ...q, pantalla: 1 })}`);
    await p.locator("#panel h1").first().waitFor({ state: "attached" });
    const libres = await p.locator("a").evaluateAll((l) => l.filter((a) => a.href).length);
    assert.equal(libres, 0);
  }
});
