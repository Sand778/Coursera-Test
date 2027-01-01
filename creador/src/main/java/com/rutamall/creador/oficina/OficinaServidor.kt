package com.rutamall.creador.oficina

import com.rutamall.creador.datos.Anotacion
import com.rutamall.creador.datos.Cobro
import com.rutamall.creador.datos.Repaso
import com.rutamall.creador.pantallas.ajustes.accion
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.FichaLocal
import com.rutamall.nucleo.datos.FotoLocal
import com.rutamall.nucleo.datos.Punto
import com.rutamall.nucleo.datos.Suscripcion
import com.rutamall.nucleo.servidor.ErrorServidor
import com.rutamall.nucleo.servidor.Servidor
import java.time.Clock
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put

/** Con servidor: cada acción es una función que comprueba quién la pide. La app no decide permisos. */
class OficinaServidor(
    private val s: Servidor,
    private val repaso: Repaso,
    private val reloj: Clock,
    private val rol: () -> Rol?,
) : Oficina {
    @Serializable
    private data class Hoy(
        val comercios: List<Comercio>,
        val facturas: List<Pendiente.Dudosa>,
        val posiciones: List<Pendiente.Posicion>,
        val fichas: List<FichaLocal> = emptyList(),
        val fotos: List<FotoLocal> = emptyList(),
        val reportes: List<Pendiente.Reportado> = emptyList(),
    )

    @Serializable private data class Aliados(val comercios: List<Comercio>, val planes: List<Suscripcion>)

    private suspend fun llama(f: String, b: JsonObjectBuilder.() -> Unit = {}) = s.llamar(f, buildJsonObject(b))

    override suspend fun pendientes(): List<Pendiente> {
        val h = s.json.decodeFromJsonElement(Hoy.serializer(), llama("admin_hoy"))
        val deudas = if (rol() == Rol.DUENO) vencidos(cobros(), LocalDate.now(reloj)) else emptyList()
        return h.comercios.map { Pendiente.Solicitud(it) } +
            h.facturas +
            h.fichas.map { Pendiente.Ficha(it) } +
            h.fotos.map { Pendiente.Foto(it) } +
            h.reportes +
            h.posiciones +
            deudas
    }

    override suspend fun decide(p: Pendiente, aprueba: Boolean) {
        when (p) {
            is Pendiente.Solicitud ->
                llama("admin_comercio") {
                    put("p_id", p.id)
                    put("p_aprobar", aprueba)
                }
            is Pendiente.Ficha ->
                llama("admin_ficha") {
                    put("p_local", p.id)
                    put("p_aprobar", aprueba)
                }
            is Pendiente.Foto ->
                llama("admin_foto") {
                    put("p_id", p.id)
                    put("p_aprobar", aprueba)
                }
            is Pendiente.Reportado ->
                llama("admin_reporte") {
                    put("p_tipo", p.tipo)
                    put("p_ref", p.ref)
                    put("p_quitar", !aprueba)
                }
            is Pendiente.Dudosa ->
                llama("revisar_factura") {
                    put("p_id", p.id)
                    put("p_aprobar", aprueba)
                }
            is Pendiente.Posicion -> {
                llama("admin_posicion") {
                    put("p_local", p.localId)
                    put("p_mall", p.mallId)
                    put("p_piso", p.piso)
                    put("p_x", p.x)
                    put("p_y", p.y)
                    put("p_aceptar", aprueba)
                }
                if (aprueba) repaso.mueve(p.localId, p.mallId, p.piso, Punto(p.x, p.y))
            }
            is Pendiente.Vencido -> if (aprueba) guarda(p.cobro.copy(cobrado = LocalDate.now(reloj).toString()))
        }
    }

    override suspend fun foto(p: Pendiente.Dudosa): ByteArray? =
        try {
            s.bajarFoto("${p.usuarioId}/${p.id}.jpg")
        } catch (e: ErrorServidor) {
            if (e.codigo in 400..499) null else throw e
        }

    override suspend fun aliados(): List<Aliado> {
        val r = s.json.decodeFromJsonElement(Aliados.serializer(), llama("admin_aliados"))
        val planes = r.planes.associateBy { it.localId }
        return r.comercios.map { Aliado(it, planes[it.localId]) }
    }

    override suspend fun guarda(s: Suscripcion) {
        llama("admin_suscripcion") {
            put("p_local", s.localId)
            put("p_mall", s.mallId)
            put("p_plan", s.plan)
            put("p_desde", s.desde)
            put("p_hasta", s.hasta)
            put("p_nota", s.nota)
        }
    }

    override suspend fun cobros(): List<Cobro> =
        s.json.decodeFromJsonElement(ListSerializer(Cobro.serializer()), llama("admin_cobros"))

    override suspend fun guarda(c: Cobro) {
        llama("admin_cobro") { put("p_cobro", s.json.encodeToJsonElement(Cobro.serializer(), c)) }
    }

    override suspend fun borraCobro(id: String) {
        llama("admin_cobro_borrar") { put("p_id", id) }
    }

    override suspend fun equipo(): List<Miembro> =
        s.json.decodeFromJsonElement(ListSerializer(Miembro.serializer()), llama("admin_equipo"))

    override suspend fun pon(correo: String, rol: Rol) {
        llama("admin_equipo_poner") {
            put("p_correo", correo.trim())
            put("p_rol", rol.name)
        }
    }

    override suspend fun quita(m: Miembro) {
        llama("admin_equipo_quitar") { put("p_usuario", m.id) }
    }

    @Serializable
    private data class Fila(
        val id: Long,
        val creado: Long,
        val quien: String,
        val accion: String,
        val detalle: JsonObject,
    )

    override suspend fun bitacora(): List<Anotacion> =
        s.json.decodeFromJsonElement(ListSerializer(Fila.serializer()), llama("admin_bitacora")).map { f ->
            val detalle = f.detalle.values.joinToString(" · ") { it.toString().trim('"') }
            Anotacion(f.id, f.creado, f.quien, f.accion, detalle)
        }
}
