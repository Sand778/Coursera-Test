// Compara la web con la app: mismas rutas, mismas frases y mismos resultados de búsqueda.
// Primero genera los casos: ./gradlew :nucleo:testDebugUnitTest --tests '*CasosWebTest'
// Luego: node --test web/pruebas/
import assert from "node:assert/strict";
import { existsSync, readFileSync } from "node:fs";
import { test } from "node:test";
import { Buscador } from "../js/buscador.js";
import { Frases } from "../js/frases.js";
import { Mall, lugarDeLocal, lugarDePunto } from "../js/mall.js";
import { Rutas } from "../js/rutas.js";

const raiz = new URL("../../", import.meta.url);
const casos = new URL("nucleo/build/casos-web.json", raiz);
const lee = (u) => JSON.parse(readFileSync(u, "utf8"));

test("la app dejó casos para comparar", () => {
  assert.ok(existsSync(casos), "Falta nucleo/build/casos-web.json: corre CasosWebTest primero.");
  const total = lee(casos).reduce((n, m) => n + m.rutas.length, 0);
  assert.ok(total >= 200, `solo hay ${total} rutas`);
});

for (const { id, rutas, busquedas } of existsSync(casos) ? lee(casos) : []) {
  const mall = new Mall(lee(new URL(`data/v1/${id}.json`, raiz)));

  test(`${id}: ${rutas.length} rutas iguales a las de la app`, () => {
    const motor = new Rutas(mall);
    for (const c of rutas) {
      const origen = c.punto ? lugarDePunto(mall.puntoPorId.get(c.punto)) : lugarDeLocal(mall.porId.get(c.local));
      const r = motor.calcular(origen, lugarDeLocal(mall.porId.get(c.destino)), c.accesible);
      const dice = `${origen.nombre} → ${c.destino}${c.accesible ? " sin escaleras" : ""}`;
      if (!c.ruta) {
        assert.equal(r, null, dice);
        continue;
      }
      assert.ok(r, dice);
      const frases = new Frases(mall, r);
      const mia = {
        nodos: r.puntos.map((p) => p.nodo), metros: r.metros, segundos: r.segundos, minutos: r.minutos,
        pasos: r.pasos.map((p) => ({ texto: frases.completa(p), detalle: frases.detalle(p), piso: p.piso })),
      };
      assert.deepEqual(mia, c.ruta, dice);
    }
  });

  test(`${id}: ${Object.keys(busquedas).length} búsquedas iguales a las de la app`, () => {
    const b = new Buscador(mall.stores);
    for (const [texto, ids] of Object.entries(busquedas))
      assert.deepEqual(b.buscar(texto, { limite: 20 }).map((l) => l.id), ids, `«${texto}»`);
  });
}
