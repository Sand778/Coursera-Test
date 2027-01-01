package com.rutamall.creador

import androidx.compose.foundation.layout.size
import com.rutamall.creador.acceso.Acceso
import com.rutamall.creador.oficina.ReporteMall
import com.rutamall.creador.oficina.Rol
import com.rutamall.creador.pantallas.comercial.titulo
import com.rutamall.nucleo.config.Configuracion
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.TipoEspacio
import com.rutamall.nucleo.servidor.ErrorServidor
import com.rutamall.nucleo.servidor.Servidor
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** El Creador con servidor. Que el servidor niegue lo que debe negar se prueba en servidor/prueba.sql. */
class ConServidorTest : Maqueta() {
    private val falso = ServidorFalso()
    private val s =
        Taller(c, bd, dbPruebas, Servidor(c, falso.url, "publica"), reloj) { throw IOException("sin internet") }
    private val uid = "00000000-0000-0000-0000-0000000000aa"
    private val id = "00000000-0000-0000-0000-000000000001"

    @After
    fun apaga() {
        s.trabajo.cancel()
        s.lab.piezas.trabajo.cancel()
        espera { s.trabajo.isCompleted && s.lab.piezas.trabajo.isCompleted }
        falso.cierra()
    }

    private suspend fun entra(rol: String?) {
        falso.responde(
            "/auth/v1/token",
            """{"access_token":"tok","refresh_token":"ref","expires_in":3600,"user":{"id":"$uid",""" +
                """"email":"equipo@example.com","app_metadata":{"provider":"email"},"user_metadata":{}}}""",
        )
        falso.responde("mi_rol", if (rol == null) "null" else "\"$rol\"")
        s.sesion.entra(" Equipo@example.com ", "clave1234")
    }

    @Test
    fun una_cuenta_sin_permiso_no_pasa_de_la_puerta() = runBlocking {
        assertEquals(Acceso.Comprobando, s.sesion.valor.value)
        s.sesion.comprueba()
        assertEquals(Acceso.SinCuenta, s.sesion.valor.value)
        entra(null)
        assertEquals(Acceso.Negado, s.sesion.valor.value)
        assertNull(s.sesion.rol)
        assertEquals(
            "solo se preguntó el permiso",
            setOf("/auth/v1/token", "mi_rol"),
            falso.pedidos.map { it.ruta }.toSet(),
        )
        // y si alguien llama a una función de todos modos, manda la respuesta del servidor
        falso.niega("admin_hoy", "Esta cuenta no tiene acceso.")
        val e = assertThrows(ErrorServidor::class.java) { runBlocking { s.oficina.pendientes() } }
        assertEquals("Esta cuenta no tiene acceso.", e.message)
    }

    @Test
    fun sin_internet_sigue_el_ultimo_permiso_pero_no_uno_quitado() = runBlocking {
        entra("REVISOR")
        assertEquals(Acceso.Permitido(Rol.REVISOR), s.sesion.valor.value)
        falso.respuestas["mi_rol"] = 503 to ""
        s.sesion.comprueba()
        assertEquals(Acceso.Permitido(Rol.REVISOR), s.sesion.valor.value)
        falso.responde("mi_rol", "null")
        s.sesion.comprueba()
        assertEquals(Acceso.Negado, s.sesion.valor.value)
        falso.respuestas["mi_rol"] = 503 to ""
        s.sesion.comprueba()
        assertFalse("ya se lo quitaron", s.sesion.valor.value is Acceso.Permitido)
    }

    private val hoy =
        """{"comercios":[{"id":"$id","usuario_id":"$uid","local_id":"soho-a","mall_id":"soho","nombre":"Tienda",""" +
            """"contacto":"Contacto","estado":"PENDIENTE","creado":1}],"facturas":[{"id":"f1","usuario_id":"$uid",""" +
            """"quien":"ana","local_id":"soho-a","mall_id":"soho","comercio":"Tienda","centavos":1250,""" +
            """"fecha":"2026-10-14","numero":null,"motivo":"No se leyó el total"}],""" +
            """"posiciones":[{"local_id":"soho-b","mall_id":"soho","piso":1,"x":10.5,"y":-3.25,"personas":4}]}"""
    private val cobros =
        """[{"id":"$id","mall_id":"soho","local_id":null,"cliente":"Café","concepto":"Plan","centavos":2500,""" +
            """"vence":"2026-10-01","cobrado":null,"nota":""}]"""

    @Test
    fun hoy_junta_todo_y_cada_toque_llama_su_funcion() = runBlocking {
        entra("DUENO")
        falso.responde("admin_hoy", hoy)
        falso.responde("admin_cobros", cobros)
        val l = s.oficina.pendientes()
        assertEquals(4, l.size)
        l.forEach { s.oficina.decide(it, true) }
        assertEquals(listOf("""{"p_id":"$id","p_aprobar":true}"""), falso.pidieron("admin_comercio"))
        assertEquals(listOf("""{"p_id":"f1","p_aprobar":true}"""), falso.pidieron("revisar_factura"))
        assertTrue("\"p_x\":10.5" in falso.pidieron("admin_posicion").single())
        assertTrue("\"cobrado\":\"2026-10-15\"" in falso.pidieron("admin_cobro").single())
        assertEquals("también queda para exportar", 10.5, bd.q().cambio("soho-b")!!.x!!, .0)
        assertTrue(falso.pedidos.filter { it.ruta.startsWith("admin") }.all { it.token == "Bearer tok" })
    }

    @Test
    fun un_revisor_no_pide_los_cobros() = runBlocking {
        entra("REVISOR")
        falso.responde("admin_hoy", hoy)
        assertEquals(3, s.oficina.pendientes().size)
        assertEquals(0, falso.pidieron("admin_cobros").size)
    }

    @Test
    fun lo_verificado_sin_senal_se_envia_despues_y_una_sola_vez() = runBlocking {
        entra("REVISOR")
        val l = s.mapas.mall("soho").locales.first()
        falso.respuestas["admin_posicion"] = 503 to ""
        s.repaso.estaBien(l, "soho")
        s.envio.envia()
        assertEquals(1, bd.q().porEnviar().size)
        falso.responde("admin_posicion", "null")
        falso.pedidos.clear()
        s.envio.envia()
        s.envio.envia()
        assertEquals(1, falso.pidieron("admin_posicion").size)
        assertEquals(0, bd.q().porEnviar().size)
    }

    @Test
    fun la_configuracion_se_publica_en_el_servidor() = runBlocking {
        entra("DUENO")
        val k = s.ediciones.copias.first()
        fun fila(id: Int, canal: String, v: Int, nota: String): String {
            val datos = Configuracion.json.encodeToString(k.publico.copy(version = v))
            return """{"id":$id,"canal":"$canal","datos":$datos,"nota":"$nota","autor":"ana","creado":1}"""
        }
        val iniciales = listOf(fila(1, "publico", 1, "Valores iniciales"), fila(2, "pruebas", 1, "Valores iniciales"))
        falso.responde("config_historial", "[${iniciales.reversed().joinToString(",")}]")
        assertTrue(s.ediciones.traer())
        assertFalse("la fila inicial del servidor no es una prueba", s.ediciones.copias.first().probada)
        falso.responde("config_publicar", "2")
        falso.responde(
            "config_historial",
            "[${(iniciales + fila(3, "pruebas", 2, "Probar")).reversed().joinToString(",")}]",
        )
        assertEquals(2, s.ediciones.publica("pruebas", k.publico, "Probar"))
        assertTrue("\"p_canal\":\"pruebas\"" in falso.pidieron("config_publicar").single())
        assertTrue(s.ediciones.copias.first().probada)
        falso.niega("config_publicar", "Esta cuenta no tiene acceso.")
        assertThrows(ErrorServidor::class.java) { runBlocking { s.ediciones.publica("publico", k.publico, "Probar") } }
        assertEquals(1, s.ediciones.copias.first().publico.version)
    }

    @Test
    fun un_anuncio_sube_su_imagen_antes_de_publicarse() = runBlocking {
        entra("DUENO")
        val e =
            Espacio(
                id,
                "soho",
                TipoEspacio.INICIO,
                titulo = "Feria",
                imagen = true,
                desde = "2026-10-12",
                hasta = "2026-10-18",
            )
        s.escaparate.guarda(e, byteArrayOf(1, 2))
        val rutas = falso.pedidos.map { it.ruta }
        val foto = rutas.indexOfFirst { it.endsWith("/anuncios/$id.jpg") }
        assertTrue("$rutas", foto >= 0 && foto < rutas.indexOf("admin_espacio"))
        assertTrue("\"mall_id\":\"soho\"" in falso.pidieron("admin_espacio").single())

        // si el servidor dice que está ocupado, el mensaje llega tal cual y no queda copia en el teléfono
        val otro = e.copy(id = uid)
        falso.niega("admin_espacio", "Ese espacio ya está ocupado en esas fechas.")
        val no = assertThrows(ErrorServidor::class.java) { runBlocking { s.escaparate.guarda(otro, byteArrayOf(1)) } }
        assertEquals("Ese espacio ya está ocupado en esas fechas.", no.message)
        assertFalse(s.imagenes.archivo("anuncios/$uid.jpg").exists())
        s.escaparate.borra(e)
        assertEquals("""{"p_tipo":"espacio","p_id":"$id"}""", falso.pidieron("admin_borrador_borrar").single())
    }

    @Test
    fun los_totales_del_servidor_llegan_al_reporte() = runBlocking {
        entra("DUENO")
        val l = s.mapas.mall("soho").locales.first()
        falso.responde(
            "admin_eventos",
            """[{"mes":"2026-10","mall_id":"soho","tipo":"BUSCO","local_id":"${l.id}","clave":"","cuantos":31}]""",
        )
        val r = s.escaparate.eventos(LocalDate.parse("2026-10-01"), LocalDate.parse("2026-10-31"))
        assertEquals("""{"p_desde":"2026-10-01","p_hasta":"2026-10-31"}""", falso.pidieron("admin_eventos").single())
        assertEquals(listOf(l.name to 31L), ReporteMall(r, s.mapas.mall("soho"), 10).buscados.filas)
    }

    @Test
    fun lo_que_pide_la_app_existe_en_el_esquema() {
        val sql = File("../servidor/esquema.sql").readText()
        val kt = File("src/main/java").walk().filter { it.extension == "kt" }.joinToString("") { it.readText() }
        val usadas =
            (Regex("llama\\(\"(\\w+)\"").findAll(kt) + Regex("llamar\\(\\s*\"(\\w+)\"").findAll(kt))
                .map { it.groupValues[1] }
                .toSet()
        assertTrue("$usadas", usadas.size >= 14)
        for (f in usadas) {
            val firma =
                Regex("create or replace function public\\.$f\\((.*?)\\) returns").find(sql)?.groupValues?.get(1)
            assertNotNull("falta $f", firma)
            val cuerpo = kt.substringAfter("\"$f\"").substringBefore("\n    }\n")
            Regex("put\\(\"(p_\\w+)\"").findAll(cuerpo.substringBefore("llama(\"")).forEach {
                assertTrue("$f no recibe ${it.groupValues[1]}", it.groupValues[1] in firma!!)
            }
        }
    }
}
