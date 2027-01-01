package com.rutamall.nucleo.puntos

import androidx.room.withTransaction
import com.rutamall.nucleo.datos.*
import com.rutamall.nucleo.servidor.Servidor
import java.security.SecureRandom
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

class ErrorPuntos(mensaje: String) : Exception(mensaje)

/**
 * Facturas, puntos, cupones y códigos de descuento. Sin servidor funciona en el teléfono; con servidor, manda el
 * servidor.
 */
class Programa(
    private val db: BaseDatos,
    private val servidor: Servidor,
    private val reloj: Clock = Clock.system(ZONA_PANAMA),
    private val reglaVigente: () -> ReglaPuntos,
) {
    val regla
        get() = reglaVigente()

    private val q
        get() = db.q()

    fun hoy(): LocalDate = LocalDate.now(reloj)

    private fun ahora() = LocalDateTime.now(reloj)

    private fun ms() = reloj.millis()

    /** Vence códigos sin usar (devuelve sus puntos) y cierra los años que ya terminaron. Se puede llamar siempre. */
    suspend fun ponerAlDia(u: String) {
        if (servidor.conSesion) {
            refrescar(u)
            return
        }
        db.withTransaction {
            for (c in q.canjesVencidos(u, ms())) {
                q.guarda(c.copy(estado = "VENCIDO"))
                if (c.tipo == "PUNTOS" && c.puntos > 0)
                    q.guarda(
                        Movimiento(
                            nuevoId(),
                            u,
                            c.puntos,
                            fecha(c.creado).toString(),
                            "DEVOLUCION",
                            "Código ${c.codigo} sin usar",
                            c.id,
                        )
                    )
            }
            val mov = q.movimientosYa(u).map { Puntos.Movimiento(it.puntos, LocalDateTime.parse(it.fecha)) }
            for (k in Puntos.cierresPendientes(mov, q.cierresYa(u).map { it.anio }.toSet(), hoy(), regla)) {
                k.cupones.forEach {
                    q.guarda(
                        Cupon(nuevoId(), u, it.porcentaje, k.anio, k.vence.toString(), topeCentavos = it.topeCentavos)
                    )
                }
                if (k.sobrante != 0L)
                    q.guarda(
                        Movimiento(
                            nuevoId(),
                            u,
                            -k.sobrante,
                            LocalDateTime.of(k.anio, 12, 31, 23, 59, 59).toString(),
                            "CIERRE",
                            "Cierre ${k.anio}: puntos convertidos en cupones",
                        )
                    )
                q.guarda(CierreAnual(u, k.anio, k.sobrante))
            }
        }
    }

    private fun fecha(ms: Long) = LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), ZONA_PANAMA)

    suspend fun registrarFactura(
        u: String,
        local: Local,
        mallId: String,
        centavos: Long,
        fecha: LocalDate,
        numero: String?,
        leido: LectorFactura.Datos?,
        foto: String?,
        jpg: ByteArray? = null,
    ): Factura {
        val r = regla
        if (!servidor.conSesion && r.soloAliados && q.aliados(local.id) == 0)
            throw ErrorPuntos("${local.name} todavía no participa en el programa de puntos. Busca una tienda aliada.")
        val h = LectorFactura.huella(local.id, centavos, fecha, numero)
        if (q.existeHuella(h) > 0) throw ErrorPuntos("Esta factura ya fue registrada.")
        val desde = hoy().atStartOfDay(ZONA_PANAMA).toInstant().toEpochMilli()
        val rev =
            LectorFactura.revisar(centavos, fecha, leido, hoy(), q.facturasDesde(u, desde), r).let {
                if (
                    it is LectorFactura.Revision.Aprobada &&
                        (numero?.length ?: 0) < 20 &&
                        q.parecidas(local.id, centavos, fecha.toString()) > 0
                )
                    LectorFactura.Revision.EnRevision("Ya hay otra factura del mismo local, día y monto.")
                else it
            }
        if (rev is LectorFactura.Revision.Rechazada) throw ErrorPuntos(rev.motivo)
        val f =
            Factura(
                nuevoId(),
                u,
                local.id,
                mallId,
                local.name,
                centavos,
                fecha.toString(),
                numero,
                h,
                foto,
                if (rev is LectorFactura.Revision.EnRevision) "REVISION" else "APROBADA",
                (rev as? LectorFactura.Revision.EnRevision)?.motivo.orEmpty(),
                ms(),
                puntos = Puntos.porCompra(centavos, r),
            )
        if (servidor.conSesion) {
            jpg?.let { servidor.subirFoto("$u/${f.id}.jpg", it) }
            val dijo =
                servidor
                    .llamar(
                        "registrar_factura",
                        buildJsonObject {
                            put("p_id", f.id)
                            put("p_local", f.localId)
                            put("p_mall", mallId)
                            put("p_comercio", f.comercio)
                            put("p_centavos", centavos)
                            put("p_fecha", f.fecha)
                            put("p_numero", numero)
                            put("p_huella", h)
                            put("p_leido", rev is LectorFactura.Revision.Aprobada)
                            put("p_motivo", f.motivo)
                        },
                    )
                    .jsonObject
            val g =
                f.copy(
                    estado = dijo["estado"]!!.jsonPrimitive.content,
                    motivo = dijo["motivo"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    puntos = dijo["puntos"]?.jsonPrimitive?.longOrNull ?: f.puntos,
                    sinc = true,
                )
            q.guarda(g)
            refrescar(u)
            return g
        }
        db.withTransaction {
            q.inserta(f)
            if (f.estado == "APROBADA") sumar(f)
        }
        return f
    }

    private suspend fun sumar(f: Factura) {
        q.guarda(Movimiento(nuevoId(), f.usuarioId, f.puntos, ahora().toString(), "COMPRA", f.comercio, f.id))
        val compra = "Compra de ${dolares(f.centavos)}"
        anotar(f.localId, f.mallId, "APORTE", regla.aporte(f.centavos), compra, f.id)
        anotar(f.localId, f.mallId, "COMISION", regla.comision(f.centavos), compra, f.id)
    }

    /** El fondo es un registro de quién le debe a quién; no cobra ni paga. */
    private suspend fun anotar(l: String, m: String, tipo: String, centavos: Long, detalle: String, ref: String) {
        if (centavos != 0L) q.anota(FondoMovimiento(nuevoId(), l, m, tipo, centavos, ms(), detalle, ref))
    }

    /** El comercio revisa una factura dudosa. */
    suspend fun revisar(f: Factura, aprobar: Boolean) {
        if (servidor.conSesion) {
            servidor.llamar(
                "revisar_factura",
                buildJsonObject {
                    put("p_id", f.id)
                    put("p_aprobar", aprobar)
                },
            )
            q.guarda(f.copy(estado = if (aprobar) "APROBADA" else "RECHAZADA"))
            return
        }
        db.withTransaction {
            val x = q.factura(f.id) ?: return@withTransaction
            if (x.estado != "REVISION") return@withTransaction
            q.guarda(
                x.copy(
                    estado = if (aprobar) "APROBADA" else "RECHAZADA",
                    motivo = if (aprobar) "" else "El comercio no la reconoció.",
                )
            )
            if (aprobar) sumar(x)
        }
    }

    suspend fun canjearPuntos(u: String, puntos: Long): Canje {
        val r = regla
        val bloque = r.puntosPorDolarDescuento
        if (puntos < bloque || puntos % bloque != 0L)
            throw ErrorPuntos("Los puntos se canjean de ${miles(bloque.toLong())} en ${miles(bloque.toLong())}.")
        ponerAlDia(u)
        if (servidor.conSesion) return remoto(u, "PUNTOS", puntos, null, null, "")
        return db.withTransaction {
            if (q.saldo(u, hoy().year.toString()) < puntos) throw ErrorPuntos("No tienes suficientes puntos.")
            val finAnio = LocalDateTime.of(hoy().year, 12, 31, 23, 59, 0).atZone(ZONA_PANAMA).toInstant().toEpochMilli()
            val c =
                nuevo(
                        u,
                        "PUNTOS",
                        Puntos.descuentoCentavos(puntos, r),
                        "${dolares(Puntos.descuentoCentavos(puntos, r))} de descuento",
                        minOf(ms() + Puntos.CODIGO_HORAS * 3_600_000, finAnio).coerceAtLeast(ms() + 60_000),
                    )
                    .copy(puntos = puntos)
            q.guarda(c)
            q.guarda(Movimiento(nuevoId(), u, -puntos, ahora().toString(), "CANJE", "Código ${c.codigo}", c.id))
            c
        }
    }

    suspend fun usarCupon(u: String, id: String): Canje {
        q.canjeActivo(u, id)
            ?.takeIf { it.vence > ms() }
            ?.let {
                return it
            }
        if (servidor.conSesion) return remoto(u, "CUPON", 0, id, null, "")
        val c = q.cupon(id) ?: throw ErrorPuntos("Ese cupón ya no existe.")
        if (c.usado != null) throw ErrorPuntos("Ese cupón ya se usó.")
        if (LocalDate.parse(c.vence) < hoy()) throw ErrorPuntos("Ese cupón venció el 30 de abril.")
        return nuevo(
                u,
                "CUPON",
                c.porcentaje.toLong(),
                tituloCupon(c.porcentaje, c.topeCentavos),
                ms() + Puntos.CODIGO_HORAS * 3_600_000,
                ref = id,
            )
            .copy(topeCentavos = c.topeCentavos)
            .also { q.guarda(it) }
    }

    suspend fun usarPromo(u: String, p: Promo): Canje {
        if (p.demo) throw ErrorPuntos("Es una promoción de ejemplo: no se puede usar en una tienda.")
        q.canjeActivo(u, p.id)
            ?.takeIf { it.vence > ms() }
            ?.let {
                return it
            }
        if (servidor.conSesion) return remoto(u, "PROMO", 0, p.id, p.localId, p.titulo)
        if (!p.activa || p.desde > ms() || p.hasta < ms()) throw ErrorPuntos("Esta promoción ya terminó.")
        return nuevo(u, "PROMO", p.valor, p.titulo, minOf(ms() + 2 * 3_600_000, p.hasta), ref = p.id, local = p.localId)
            .also { q.guarda(it) }
    }

    private fun nuevo(
        u: String,
        tipo: String,
        valor: Long,
        titulo: String,
        vence: Long,
        ref: String? = null,
        local: String? = null,
    ) = Canje(nuevoId(), codigo(), u, tipo, valor, 0, ref, titulo, local, ms(), vence)

    private suspend fun remoto(
        u: String,
        tipo: String,
        puntos: Long,
        ref: String?,
        local: String?,
        titulo: String,
    ): Canje {
        val r =
            servidor.llamar(
                "crear_canje",
                buildJsonObject {
                    put("p_tipo", tipo)
                    put("p_puntos", puntos)
                    put("p_ref", ref)
                },
            )
        refrescar(u)
        return q.canjePor(r.jsonPrimitive.content) ?: throw ErrorPuntos("No se pudo crear el código.")
    }

    data class Validado(val canje: Canje, val mensaje: String)

    /** Lo usa el comercio en caja: marca el código como usado y dice qué descuento aplicar. */
    suspend fun validar(codigo: String, local: Local, mallId: String, compraCentavos: Long): Validado {
        val limpio = codigo.uppercase().filter { it.isLetterOrDigit() }.removePrefix("RM")
        if (limpio.length != 8) throw ErrorPuntos("El código tiene 8 letras y números.")
        val cod = "RM-${limpio.take(4)}-${limpio.drop(4)}"
        if (servidor.conSesion) {
            val r =
                servidor
                    .llamar(
                        "validar_codigo",
                        buildJsonObject {
                            put("p_codigo", cod)
                            put("p_local", local.id)
                            put("p_compra", compraCentavos)
                        },
                    )
                    .jsonObject
            val c =
                Canje(
                    "",
                    cod,
                    "",
                    r["tipo"]!!.jsonPrimitive.content,
                    r["valor"]!!.jsonPrimitive.long,
                    titulo = r["titulo"]!!.jsonPrimitive.content,
                    creado = 0,
                    vence = 0,
                    estado = "USADO",
                    topeCentavos = r["tope_centavos"]?.jsonPrimitive?.longOrNull,
                )
            return Validado(c, explica(c, compraCentavos))
        }
        return db.withTransaction {
            val c = q.canjePor(cod) ?: throw ErrorPuntos("Ese código no existe.")
            when {
                c.estado == "USADO" -> throw ErrorPuntos("Ese código ya se usó.")
                c.estado == "VENCIDO" || c.vence < ms() -> throw ErrorPuntos("Ese código venció.")
                c.localId != null && c.localId != local.id -> throw ErrorPuntos("Ese código es de otra tienda.")
            }
            if (c.tipo == "CUPON" && compraCentavos <= 0)
                throw ErrorPuntos("Escribe el total de la compra para calcular el descuento del cupón.")
            if (c.tipo == "PROMO")
                c.ref
                    ?.let { q.promo(it) }
                    ?.let { p ->
                        if (compraCentavos < p.minimo)
                            throw ErrorPuntos("Esta promoción pide una compra mínima de ${dolares(p.minimo)}.")
                    }
            val usado = c.copy(estado = "USADO", usadoEn = local.name)
            q.guarda(usado)
            if (c.tipo != "PROMO")
                anotar(local.id, mallId, "RECONOCIDO", -descuento(c, compraCentavos), "Código ${c.codigo}", c.id)
            if (c.tipo == "CUPON")
                c.ref?.let { q.cupon(it) }?.let { q.guarda(it.copy(usado = ms(), donde = local.name)) }
            Validado(usado, explica(c, compraCentavos))
        }
    }

    private fun descuento(c: Canje, compra: Long) =
        when (c.tipo) {
            "PUNTOS" -> if (compra > 0) minOf(c.valor, compra) else c.valor
            "CUPON" -> Puntos.aplicarCupon(compra, c.valor.toInt(), c.topeCentavos)
            else -> 0
        }

    private fun explica(c: Canje, compra: Long): String {
        val d = descuento(c, compra)
        val cobra = if (compra > 0) " Cobra ${dolares(compra - d)}." else ""
        return when (c.tipo) {
            "PUNTOS" -> "Descuenta ${dolares(d)}.$cobra"
            "CUPON" ->
                if (d == c.topeCentavos) "Descuenta ${dolares(d)}, el máximo de este cupón de ${c.valor} %.$cobra"
                else "Descuenta ${c.valor} % (${dolares(d)}).$cobra"
            else -> "Aplica la promoción: ${c.titulo}."
        }
    }

    @Serializable
    private data class Estado(
        val movimientos: List<MovR> = emptyList(),
        val cupones: List<CupR> = emptyList(),
        val canjes: List<CanR> = emptyList(),
        val cierres: List<CieR> = emptyList(),
        val facturas: List<FacR> = emptyList(),
    )

    @Serializable
    private data class MovR(
        val id: String,
        val puntos: Long,
        val fecha: String,
        val tipo: String,
        val detalle: String = "",
        val ref: String? = null,
    )

    @Serializable
    private data class CupR(
        val id: String,
        val porcentaje: Int,
        val anio: Int,
        val vence: String,
        val usado: Long? = null,
        val donde: String = "",
        val topeCentavos: Long? = null,
    )

    @Serializable
    private data class CanR(
        val id: String,
        val codigo: String,
        val tipo: String,
        val valor: Long,
        val puntos: Long = 0,
        val ref: String? = null,
        val titulo: String,
        val localId: String? = null,
        val creado: Long,
        val vence: Long,
        val estado: String,
        val usadoEn: String = "",
        val topeCentavos: Long? = null,
    )

    @Serializable private data class CieR(val anio: Int, val sobrante: Long)

    @Serializable
    private data class FacR(
        val id: String,
        val localId: String,
        val mallId: String,
        val comercio: String,
        val centavos: Long,
        val fecha: String,
        val numero: String? = null,
        val huella: String,
        val estado: String,
        val motivo: String = "",
        val creado: Long,
        val puntos: Long = 0,
    )

    /** Trae del servidor el estado de cuenta y reemplaza la copia del teléfono. */
    private suspend fun refrescar(u: String) {
        val e =
            servidor.json.decodeFromJsonElement(
                Estado.serializer(),
                servidor.llamar("mi_estado", JsonObject(emptyMap())),
            )
        db.withTransaction {
            val vistos = q.cierresYa(u).filter { it.visto }.map { it.anio }.toSet()
            q.vaciaMovimientos(u)
            q.vaciaCupones(u)
            q.vaciaCanjes(u)
            q.vaciaCierres(u)
            e.movimientos.forEach {
                q.guarda(Movimiento(it.id, u, it.puntos, it.fecha.take(19), it.tipo, it.detalle, it.ref))
            }
            e.cupones.forEach {
                q.guarda(Cupon(it.id, u, it.porcentaje, it.anio, it.vence, it.usado, it.donde, it.topeCentavos))
            }
            e.canjes.forEach {
                q.guarda(
                    Canje(
                        it.id,
                        it.codigo,
                        u,
                        it.tipo,
                        it.valor,
                        it.puntos,
                        it.ref,
                        it.titulo,
                        it.localId,
                        it.creado,
                        it.vence,
                        it.estado,
                        it.usadoEn,
                        it.topeCentavos,
                    )
                )
            }
            e.cierres.forEach { q.guarda(CierreAnual(u, it.anio, it.sobrante, it.anio in vistos)) }
            e.facturas.forEach { f ->
                val foto = q.factura(f.id)?.foto
                q.guarda(
                    Factura(
                        f.id,
                        u,
                        f.localId,
                        f.mallId,
                        f.comercio,
                        f.centavos,
                        f.fecha,
                        f.numero,
                        f.huella,
                        foto,
                        f.estado,
                        f.motivo,
                        f.creado,
                        true,
                        f.puntos,
                    )
                )
            }
        }
    }

    companion object {
        /** El tope va en el título para que lo vean el cliente y el cajero. */
        fun tituloCupon(porcentaje: Int, tope: Long?) =
            "$porcentaje % de descuento" + if (tope == null) "" else ", hasta ${dolaresCortos(tope)}"

        private const val LETRAS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789" // sin 0/O, 1/I/L

        fun codigo(): String {
            val r = SecureRandom()
            val t = String(CharArray(8) { LETRAS[r.nextInt(LETRAS.length)] })
            return "RM-${t.take(4)}-${t.drop(4)}"
        }
    }
}
