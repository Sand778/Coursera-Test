package com.rutamall.nucleo.datos

import androidx.room.*
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID
import kotlinx.serialization.Serializable

fun nuevoId(): String = UUID.randomUUID().toString()

@Entity(indices = [Index("correo", unique = true), Index("usuario", unique = true)])
data class Usuario(
    @PrimaryKey val id: String,
    val usuario: String,
    val correo: String,
    val metodo: String = "correo",
    val hash: String = "",
    val sal: String = "",
    val color: Int = 0,
    val creado: Long,
)

@Serializable
@Entity(indices = [Index("localId")])
data class Resena(
    @PrimaryKey val id: String,
    val localId: String,
    val mallId: String,
    val usuarioId: String,
    val nombre: String,
    val estrellas: Int,
    val texto: String,
    val fecha: Long,
    val demo: Boolean = false,
    val sinc: Boolean = false,
)

@Serializable
@Entity(indices = [Index("localId")])
data class Comentario(
    @PrimaryKey val id: String,
    val localId: String,
    val mallId: String,
    val respuestaA: String? = null,
    val usuarioId: String,
    val nombre: String,
    val texto: String,
    val fecha: Long,
    val demo: Boolean = false,
    val sinc: Boolean = false,
    /** La escribió el propio local. */
    val oficial: Boolean = false,
)

@Serializable
@Entity(indices = [Index("localId")])
data class Precio(
    @PrimaryKey val id: String,
    val localId: String,
    val mallId: String,
    val producto: String,
    val centavos: Long,
    val usuarioId: String,
    val nombre: String,
    val fecha: Long,
    val oficial: Boolean = false,
    val demo: Boolean = false,
    val sinc: Boolean = false,
    /** Como en un menú: «Bebidas», «Postres». Solo en la lista de la tienda. */
    val seccion: String = "",
    val orden: Int = 0,
)

/** tipo: PORCENTAJE (valor = %), MONTO (valor = centavos), DOS_POR_UNO, REGALO */
@Serializable
@Entity(indices = [Index("localId"), Index("mallId")])
data class Promo(
    @PrimaryKey val id: String,
    val localId: String,
    val mallId: String,
    val titulo: String,
    val detalle: String,
    val tipo: String,
    val valor: Long = 0,
    val minimo: Long = 0,
    val desde: Long,
    val hasta: Long,
    val soloApp: Boolean = true,
    val comercioId: String,
    val activa: Boolean = true,
    val demo: Boolean = false,
    val sinc: Boolean = false,
)

/** estado: APROBADA, REVISION, RECHAZADA */
@Serializable
@Entity(indices = [Index("usuarioId"), Index("huella", unique = true)])
data class Factura(
    @PrimaryKey val id: String,
    val usuarioId: String,
    val localId: String,
    val mallId: String,
    val comercio: String,
    val centavos: Long,
    val fecha: String,
    val numero: String?,
    val huella: String,
    val foto: String?,
    val estado: String,
    val motivo: String = "",
    val creado: Long,
    val sinc: Boolean = false,
    /** Los que dará esta compra. Se fijan al registrarla: un cambio de regla no los toca. */
    val puntos: Long = 0,
)

@Serializable
@Entity(indices = [Index("usuarioId")])
data class Movimiento(
    @PrimaryKey val id: String,
    val usuarioId: String,
    val puntos: Long,
    val fecha: String,
    val tipo: String,
    val detalle: String,
    val ref: String? = null,
)

@Serializable
@Entity(indices = [Index("usuarioId")])
data class Cupon(
    @PrimaryKey val id: String,
    val usuarioId: String,
    val porcentaje: Int,
    val anio: Int,
    val vence: String,
    val usado: Long? = null,
    val donde: String = "",
    /** Lo máximo que descuenta, en centavos. */
    val topeCentavos: Long? = null,
)

@Entity(primaryKeys = ["usuarioId", "anio"])
data class CierreAnual(val usuarioId: String, val anio: Int, val sobrante: Long, val visto: Boolean = false)

/**
 * Código que se muestra en caja. tipo: PUNTOS (valor = centavos), CUPON (valor = %), PROMO. estado: ACTIVO, USADO,
 * VENCIDO
 */
@Serializable
@Entity(indices = [Index("codigo", unique = true), Index("usuarioId")])
data class Canje(
    @PrimaryKey val id: String,
    val codigo: String,
    val usuarioId: String,
    val tipo: String,
    val valor: Long,
    val puntos: Long = 0,
    val ref: String? = null,
    val titulo: String,
    val localId: String? = null,
    val creado: Long,
    val vence: Long,
    val estado: String = "ACTIVO",
    val usadoEn: String = "",
    val topeCentavos: Long? = null,
)

/**
 * Libro del fondo de puntos. Positivo: lo que debe la tienda (APORTE, COMISION, CODIGO). Negativo: lo que se le
 * reconoce por el descuento que dio (RECONOCIDO). Es solo un registro; la app no mueve dinero.
 */
@Serializable
@Entity(indices = [Index("localId"), Index(value = ["ref", "tipo"], unique = true)])
data class FondoMovimiento(
    @PrimaryKey val id: String,
    val localId: String,
    val mallId: String,
    val tipo: String,
    val centavos: Long,
    val fecha: Long,
    val detalle: String,
    val ref: String,
)

@Serializable
@Entity(primaryKeys = ["usuarioId", "localId"])
data class Favorito(val usuarioId: String, val localId: String, val mallId: String, val fecha: Long)

/** estado: PENDIENTE, APROBADO, RECHAZADO. Las versiones 1.0 y 1.1 guardaban PRUEBA cuando no había servidor. */
@Serializable
@Entity(indices = [Index("usuarioId")])
data class Comercio(
    @PrimaryKey val id: String,
    val usuarioId: String,
    val localId: String,
    val mallId: String,
    val nombre: String,
    val contacto: String,
    val estado: String,
    val creado: Long,
    val sinc: Boolean = false,
)

/** Plan que contrató un local aliado. `plan` es uno de los de la configuración. */
@Serializable
@Entity(indices = [Index("mallId")])
data class Suscripcion(
    @PrimaryKey val localId: String,
    val mallId: String,
    val plan: String,
    val desde: String,
    val hasta: String,
    val nota: String = "",
)

@Entity
data class Correccion(
    @PrimaryKey val localId: String,
    val mallId: String,
    val piso: Int,
    val x: Double,
    val y: Double,
    val fecha: Long,
    val sinc: Boolean = false,
)

data class Resumen(val localId: String, val promedio: Double, val cuantas: Int)

data class ResumenPrecio(val localId: String, val promedio: Double, val cuantos: Int)
