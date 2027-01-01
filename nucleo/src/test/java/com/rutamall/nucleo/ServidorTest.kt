package com.rutamall.nucleo

import androidx.test.core.app.ApplicationProvider
import com.rutamall.nucleo.cuenta.*
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.puntos.*
import com.rutamall.nucleo.servidor.*
import java.io.File
import java.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import okhttp3.mockwebserver.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * La app contra un servidor falso. Las llamadas se comparan con las funciones de servidor/esquema.sql para que no se
 * desalineen.
 */
@Config(application = android.app.Application::class)
class ServidorTest : ConTextos() {
    private class Pedido(val metodo: String, val ruta: String, val cuerpo: String, val token: String)

    private val pedidos = java.util.Collections.synchronizedList(ArrayList<Pedido>())
    private val resp = HashMap<String, Pair<Int, String>>()
    private val http =
        MockWebServer().apply {
            dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse {
                        val r = request.path!!
                        pedidos +=
                            Pedido(
                                request.method!!,
                                r,
                                request.body.readUtf8(),
                                request.getHeader("Authorization").orEmpty(),
                            )
                        val (c, b) =
                            resp.entries.filter { r.startsWith(it.key) }.maxByOrNull { it.key.length }?.value
                                ?: (200 to "[]")
                        return MockResponse().setResponseCode(c).setBody(b)
                    }
                }
            start()
        }
    private val c = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val db = BaseDatos.memoria(c)
    private val s = Servidor(c, "http://127.0.0.1:${http.port}", "publica")
    private val aj = Ajustes(c)
    private val cu = Cuentas(db, aj, s, Clock.systemUTC())
    private val p = Programa(db, s) { Programa.Vigente(REGLA_ACTUAL, 25, true, true) }
    private val sin = Sincronizador(db, s, cu, aj, Clock.systemUTC())
    private val uid = "00000000-0000-0000-0000-0000000000aa"
    private val tienda = mall("metromall").locales.first()

    @After
    fun cierra() {
        http.shutdown()
        db.close()
    }

    private fun sesion(vence: Int = 3600) =
        """{"access_token":"tok$vence","refresh_token":"ref","expires_in":$vence,""" +
            """"user":{"id":"$uid","email":"ana@correo.com","app_metadata":{"provider":"google"},""" +
            """"user_metadata":{"name":"Ana Pérez"}}}"""

    private fun entra() = runBlocking {
        resp["/auth/v1/token"] = 200 to sesion()
        resp["/rest/v1/rpc/mi_usuario"] = 200 to "\"Ana_Perez\""
        cu.entrar("ana@correo.com", "clave1234")
    }

    private val funciones: Map<String, List<Pair<String, Boolean>>> =
        Regex("create or replace function public\\.(\\w+)\\((.*?)\\) returns", RegexOption.DOT_MATCHES_ALL)
            .findAll(File("../servidor/esquema.sql").readText())
            .associate { m ->
                m.groupValues[1] to
                    m.groupValues[2]
                        .split(",")
                        .filter { it.isNotBlank() }
                        .map { a -> a.trim().substringBefore(' ') to a.contains(" default ") }
            }

    @Test
    fun `entrar con google y renovar la sesion`() {
        runBlocking {
            resp["/auth/v1/token"] = 200 to sesion(1)
            resp["/rest/v1/rpc/mi_usuario"] = 200 to "\"Ana_Perez\""
            val pag = cu.paginaSocial("google").toString()
            assertTrue(
                pag,
                pag.contains("provider=google") &&
                    pag.contains("code_challenge_method=s256") &&
                    pag.contains("rutamall%3A%2F%2Fentrar"),
            )
            cu.completarSocial(android.net.Uri.parse("rutamall://entrar?code=abc"))
            val u = cu.actual.first()!!
            assertEquals("Ana_Perez", u.usuario)
            assertEquals("google", u.metodo)
            assertTrue(pedidos.any { it.ruta.contains("grant_type=pkce") && it.cuerpo.contains("code_verifier") })
            assertTrue("renueva al vencer", pedidos.any { it.ruta.contains("grant_type=refresh_token") })
        }
    }

    @Test
    fun `errores legibles`() {
        fun msg(cod: Int, t: String): String {
            resp["/auth/v1/token"] = cod to t
            return try {
                runBlocking { cu.entrar("a@b.com", "x") }
                ""
            } catch (e: ErrorServidor) {
                e.message!!
            }
        }
        assertEquals(
            "Correo o contraseña incorrectos.",
            msg(400, """{"error_code":"invalid_credentials","msg":"Invalid login credentials"}"""),
        )
        assertTrue(msg(503, "caido").contains("más tarde"))
        assertTrue(msg(400, "<html>").isNotEmpty())
        http.shutdown()
        assertTrue(msg(0, "").contains("conexión"))
    }

    @Test
    fun `las llamadas calzan con el esquema sql`() {
        entra()
        runBlocking {
            resp["/rest/v1/rpc/registrar_factura"] = 200 to """{"estado":"APROBADA","motivo":""}"""
            val hoy = p.hoy()
            resp["/rest/v1/rpc/mi_estado"] =
                200 to
                    """{"movimientos":[{"id":"m1","puntos":25500,"fecha":"${hoy}T10:00:00","tipo":"COMPRA",""" +
                        """"detalle":"Tacos","ref":null}],""" +
                        """"cupones":[{"id":"c1","porcentaje":35,"anio":${hoy.year - 1},""" +
                        """"vence":"${hoy.plusDays(3)}","usado":null,"donde":""}],""" +
                        """"canjes":[{"id":"k1","codigo":"RM-ABCD-EFGH","tipo":"PUNTOS",""" +
                        """"valor":1000,"puntos":10000,""" +
                        """"ref":null,"titulo":"${'$'}10.00 de descuento","local_id":null,""" +
                        """"creado":1,"vence":9999999999999,"estado":"ACTIVO","usado_en":""}],""" +
                        """"cierres":[{"anio":${hoy.year - 1},"sobrante":35000}],"facturas":[]}"""
            p.registrarFactura(
                uid,
                tienda,
                "metromall",
                25500,
                hoy,
                null,
                LectorFactura.Datos(25500, listOf(25500), hoy, null, null, null),
                null,
                byteArrayOf(1, 2),
            )
            assertEquals(25500, db.q().saldo(uid, "${hoy.year}"))
            assertEquals(35, db.q().cupones(uid).first().single().porcentaje)
            assertTrue(pedidos.any { it.ruta.startsWith("/storage/v1/object/facturas/$uid/") })
            resp["/rest/v1/rpc/crear_canje"] = 200 to "\"RM-ABCD-EFGH\""
            assertEquals("k1", p.canjearPuntos(uid, 10_000).id)
            resp["/rest/v1/rpc/validar_codigo"] = 200 to """{"tipo":"PUNTOS","valor":1000,"titulo":"x"}"""
            assertTrue(p.validar("rm abcd efgh", tienda, "metromall", 4000).mensaje.contains("Cobra $30.00"))
            p.revisar(
                Factura("f", "otro", tienda.id, "metromall", "x", 1, "$hoy", null, "h", null, "REVISION", "", 1),
                true,
            )
            cu.cambiarNombre("Anita")
            db.q().guarda(Correccion(tienda.id, "metromall", 1, 2.0, 3.0, 1))
            assertTrue(sin.enviar())
            resp["/rest/v1/rpc/posiciones_confirmadas"] = 200 to """[{"local_id":"otro","piso":1,"x":5.5,"y":6}]"""
            assertTrue(sin.traer("metromall"))
            assertEquals(setOf(tienda.id, "otro"), db.q().correcciones("metromall").first().map { it.localId }.toSet())
            resp["/rest/v1/rpc/borrar_mi_cuenta"] = 200 to ""
            cu.borrar()
            assertNull(cu.actual.first())
            val rpc = pedidos.filter { it.ruta.startsWith("/rest/v1/rpc/") }
            assertTrue(
                rpc.map { it.ruta.substringAfterLast('/') }
                    .toSet()
                    .containsAll(
                        setOf(
                            "registrar_factura",
                            "crear_canje",
                            "validar_codigo",
                            "revisar_factura",
                            "mi_estado",
                            "cambiar_usuario",
                            "proponer_posicion",
                            "posiciones_confirmadas",
                            "borrar_mi_cuenta",
                            "mi_usuario",
                        )
                    )
            )
            rpc.forEach { q ->
                val f = q.ruta.substringAfterLast('/')
                val def = funciones[f] ?: error("falta $f en esquema.sql")
                val ks = Json.parseToJsonElement(q.cuerpo).jsonObject.keys
                assertTrue("$f no conoce ${ks - def.map { it.first }.toSet()}", def.map { it.first }.containsAll(ks))
                assertTrue("$f necesita más datos", ks.containsAll(def.filter { !it.second }.map { it.first }))
            }
        }
    }

    @Test
    fun `escribir sin conexion y enviar despues con columnas parejas`() {
        entra()
        runBlocking {
            val q = db.q()
            q.guarda(Comentario("11111111-1111-1111-1111-111111111111", "l", "metromall", null, uid, "Ana", "hola", 1))
            q.guarda(
                Comentario(
                    "22222222-2222-2222-2222-222222222222",
                    "l",
                    "metromall",
                    "11111111-1111-1111-1111-111111111111",
                    uid,
                    "Ana",
                    "sí",
                    2,
                )
            )
            q.guarda(Resena("33333333-3333-3333-3333-333333333333", "l", "metromall", uid, "Ana", 5, "", 1))
            q.guarda(
                Promo(
                    "44444444-4444-4444-4444-444444444444",
                    "l",
                    "metromall",
                    "x",
                    "",
                    "DOS_POR_UNO",
                    desde = 1,
                    hasta = 2,
                    comercioId = uid,
                )
            )
            q.guarda(Precio("55555555-5555-5555-5555-555555555555", "l", "metromall", "Taco", 1, uid, "Ana", 1))
            q.guarda(
                Comercio("66666666-6666-6666-6666-666666666666", uid, "l", "metromall", "x", "12345", "PENDIENTE", 1)
            )
            q.guarda(Resena("demo", "l", "metromall", uid, "Ana", 5, "", 1, demo = true))
            assertTrue(sin.enviar())
            val sql = File("../servidor/esquema.sql").readText()
            for (t in listOf("comentario", "resena", "promo", "precio", "comercio")) {
                val filas =
                    Json.parseToJsonElement(pedidos.first { it.metodo == "POST" && it.ruta == "/rest/v1/$t" }.cuerpo)
                        .jsonArray
                assertEquals(1, filas.map { it.jsonObject.keys }.toSet().size)
                val tabla =
                    Regex("create table if not exists public\\.$t \\((.*?)\\);\n", RegexOption.DOT_MATCHES_ALL)
                        .find(sql)!!
                        .groupValues[1] +
                        Regex("alter table public\\.$t add column if not exists ([^;]+);").findAll(sql).joinToString {
                            " " + it.groupValues[1]
                        }
                filas[0].jsonObject.keys.forEach { k ->
                    assertTrue(
                        "$t.$k no existe en el esquema",
                        Regex("(^|[\\s,(])$k (uuid|text|int|bigint|boolean)").containsMatchIn(tabla),
                    )
                }
            }
            assertTrue(pedidos.none { it.cuerpo.contains("\"demo\"") })
            val n = pedidos.size
            sin.enviar()
            assertEquals("no repite envíos", 0, pedidos.drop(n).count { it.metodo == "POST" })
            resp["/rest/v1/resena"] = 200 to "[]"
            sin.traer("metromall")
            assertNull("lo borrado en el servidor desaparece", q.miResena("l", uid)?.takeIf { !it.demo })
        }
    }
}
