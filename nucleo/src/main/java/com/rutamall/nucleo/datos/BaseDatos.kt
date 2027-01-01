package com.rutamall.nucleo.datos

import android.content.Context
import androidx.room.*
import java.util.UUID
import kotlinx.coroutines.flow.Flow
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
)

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

@Entity(indices = [Index("usuarioId")])
data class Cupon(
    @PrimaryKey val id: String,
    val usuarioId: String,
    val porcentaje: Int,
    val anio: Int,
    val vence: String,
    val usado: Long? = null,
    val donde: String = "",
)

@Entity(primaryKeys = ["usuarioId", "anio"])
data class CierreAnual(val usuarioId: String, val anio: Int, val sobrante: Long, val visto: Boolean = false)

/**
 * Código que se muestra en caja. tipo: PUNTOS (valor = centavos), CUPON (valor = %), PROMO. estado: ACTIVO, USADO,
 * VENCIDO
 */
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
)

@Entity(primaryKeys = ["usuarioId", "localId"])
data class Favorito(val usuarioId: String, val localId: String, val mallId: String, val fecha: Long)

/** estado: PRUEBA (sin servidor), PENDIENTE, APROBADO, RECHAZADO */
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

@Dao
interface Consultas {
    @Upsert suspend fun guarda(u: Usuario)

    @Query("SELECT * FROM Usuario WHERE lower(correo)=lower(:c) OR lower(usuario)=lower(:c) LIMIT 1")
    suspend fun usuarioPor(c: String): Usuario?

    @Query("SELECT * FROM Usuario WHERE id=:id") fun usuario(id: String): Flow<Usuario?>

    @Query("SELECT * FROM Usuario WHERE id=:id") suspend fun usuarioYa(id: String): Usuario?

    @Upsert suspend fun guarda(r: Resena)

    @Upsert suspend fun guardaResenas(r: List<Resena>)

    @Query("SELECT * FROM Resena WHERE localId=:l ORDER BY fecha DESC") fun resenas(l: String): Flow<List<Resena>>

    @Query("SELECT * FROM Resena WHERE localId=:l AND usuarioId=:u LIMIT 1")
    suspend fun miResena(l: String, u: String): Resena?

    @Query("SELECT localId, AVG(estrellas) promedio, COUNT(*) cuantas FROM Resena WHERE mallId=:m GROUP BY localId")
    fun resumenes(m: String): Flow<List<Resumen>>

    @Query("DELETE FROM Resena WHERE id=:id") suspend fun borraResena(id: String)

    @Upsert suspend fun guarda(c: Comentario)

    @Upsert suspend fun guardaComentarios(c: List<Comentario>)

    @Query("SELECT * FROM Comentario WHERE localId=:l ORDER BY fecha DESC")
    fun comentarios(l: String): Flow<List<Comentario>>

    @Query("DELETE FROM Comentario WHERE id=:id OR respuestaA=:id") suspend fun borraComentario(id: String)

    @Upsert suspend fun guarda(p: Precio)

    @Upsert suspend fun guardaPrecios(p: List<Precio>)

    @Query("SELECT * FROM Precio WHERE localId=:l ORDER BY oficial DESC, producto")
    fun precios(l: String): Flow<List<Precio>>

    @Query("SELECT localId, AVG(centavos) promedio, COUNT(*) cuantos FROM Precio WHERE mallId=:m GROUP BY localId")
    fun resumenPrecios(m: String): Flow<List<ResumenPrecio>>

    @Query("DELETE FROM Precio WHERE id=:id") suspend fun borraPrecio(id: String)

    @Query(
        "SELECT localId, AVG(centavos) promedio, COUNT(*) cuantos FROM Factura " +
            "WHERE localId=:l AND estado='APROBADA' GROUP BY localId"
    )
    fun gasto(l: String): Flow<ResumenPrecio?>

    @Upsert suspend fun guarda(p: Promo)

    @Upsert suspend fun guardaPromos(p: List<Promo>)

    @Query("SELECT * FROM Promo WHERE activa=1 AND desde<=:t AND hasta>=:t ORDER BY hasta")
    fun promos(t: Long): Flow<List<Promo>>

    @Query("SELECT * FROM Promo WHERE localId=:l ORDER BY hasta DESC") fun promosDe(l: String): Flow<List<Promo>>

    @Query("SELECT * FROM Promo WHERE id=:id") suspend fun promo(id: String): Promo?

    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun inserta(f: Factura)

    @Upsert suspend fun guarda(f: Factura)

    @Query("SELECT * FROM Factura WHERE usuarioId=:u ORDER BY creado DESC") fun facturas(u: String): Flow<List<Factura>>

    @Query("SELECT * FROM Factura WHERE localId=:l AND estado='REVISION' ORDER BY creado")
    fun porRevisar(l: String): Flow<List<Factura>>

    @Query("SELECT id FROM Factura WHERE usuarioId=:u") suspend fun idsFacturas(u: String): List<String>

    @Query("DELETE FROM Factura WHERE localId=:l AND usuarioId<>:u") suspend fun vaciaAjenas(l: String, u: String)

    @Query("SELECT * FROM Factura WHERE id=:id") suspend fun factura(id: String): Factura?

    @Query("SELECT COUNT(*) FROM Factura WHERE huella=:h") suspend fun existeHuella(h: String): Int

    @Query("SELECT COUNT(*) FROM Factura WHERE localId=:l AND centavos=:c AND fecha=:f AND estado<>'RECHAZADA'")
    suspend fun parecidas(l: String, c: Long, f: String): Int

    @Query("SELECT COUNT(*) FROM Factura WHERE usuarioId=:u AND creado>=:desde")
    suspend fun facturasDesde(u: String, desde: Long): Int

    @Upsert suspend fun guarda(m: Movimiento)

    @Query("SELECT * FROM Movimiento WHERE usuarioId=:u ORDER BY fecha DESC")
    fun movimientos(u: String): Flow<List<Movimiento>>

    @Query("SELECT * FROM Movimiento WHERE usuarioId=:u") suspend fun movimientosYa(u: String): List<Movimiento>

    @Query("SELECT COALESCE(SUM(puntos),0) FROM Movimiento WHERE usuarioId=:u AND substr(fecha,1,4)=:anio")
    suspend fun saldo(u: String, anio: String): Long

    @Upsert suspend fun guarda(c: Cupon)

    @Query("SELECT * FROM Cupon WHERE usuarioId=:u ORDER BY usado IS NOT NULL, vence, porcentaje DESC")
    fun cupones(u: String): Flow<List<Cupon>>

    @Query("SELECT * FROM Cupon WHERE id=:id") suspend fun cupon(id: String): Cupon?

    @Upsert suspend fun guarda(c: CierreAnual)

    @Query("SELECT * FROM CierreAnual WHERE usuarioId=:u") suspend fun cierresYa(u: String): List<CierreAnual>

    @Query("SELECT * FROM CierreAnual WHERE usuarioId=:u AND visto=0 AND sobrante>=1000 ORDER BY anio DESC")
    fun cierresNuevos(u: String): Flow<List<CierreAnual>>

    @Upsert suspend fun guarda(c: Canje)

    @Query("SELECT * FROM Canje WHERE usuarioId=:u ORDER BY creado DESC") fun canjes(u: String): Flow<List<Canje>>

    @Query("SELECT * FROM Canje WHERE codigo=:c") suspend fun canjePor(c: String): Canje?

    @Query("SELECT * FROM Canje WHERE id=:id") fun canje(id: String): Flow<Canje?>

    @Query("SELECT * FROM Canje WHERE usuarioId=:u AND estado='ACTIVO' AND vence<:t")
    suspend fun canjesVencidos(u: String, t: Long): List<Canje>

    @Query("SELECT * FROM Canje WHERE usuarioId=:u AND ref=:r AND estado='ACTIVO' LIMIT 1")
    suspend fun canjeActivo(u: String, r: String): Canje?

    @Upsert suspend fun guarda(f: Favorito)

    @Delete suspend fun borra(f: Favorito)

    @Query("SELECT * FROM Favorito WHERE usuarioId=:u ORDER BY fecha DESC")
    fun favoritos(u: String): Flow<List<Favorito>>

    @Upsert suspend fun guarda(c: Comercio)

    @Query("SELECT * FROM Comercio WHERE usuarioId=:u ORDER BY creado") fun comercios(u: String): Flow<List<Comercio>>

    @Query("DELETE FROM Comercio WHERE id=:id") suspend fun borraComercio(id: String)

    @Upsert suspend fun guarda(c: Correccion)

    @Query("SELECT * FROM Correccion WHERE mallId=:m") fun correcciones(m: String): Flow<List<Correccion>>

    @Query("DELETE FROM Correccion WHERE localId=:l") suspend fun borraCorreccion(l: String)

    @Query("DELETE FROM Resena WHERE demo=1") suspend fun sinDemoR()

    @Query("DELETE FROM Comentario WHERE demo=1") suspend fun sinDemoC()

    @Query("DELETE FROM Precio WHERE demo=1") suspend fun sinDemoP()

    @Query("DELETE FROM Promo WHERE demo=1") suspend fun sinDemoO()

    // copia de lo que hay en el servidor: se reemplaza completa para que también se note lo borrado
    @Query("DELETE FROM Resena WHERE mallId=:m AND sinc=1") suspend fun sinCopiaR(m: String)

    @Query("DELETE FROM Comentario WHERE mallId=:m AND sinc=1") suspend fun sinCopiaC(m: String)

    @Query("DELETE FROM Precio WHERE mallId=:m AND sinc=1") suspend fun sinCopiaP(m: String)

    @Query("DELETE FROM Promo WHERE mallId=:m AND sinc=1") suspend fun sinCopiaO(m: String)

    @Query("SELECT localId FROM Correccion WHERE mallId=:m AND sinc=0")
    suspend fun misCorrecciones(m: String): List<String>

    // pendientes de enviar al servidor
    @Query("SELECT * FROM Resena WHERE sinc=0 AND demo=0 AND usuarioId=:u")
    suspend fun envioResenas(u: String): List<Resena>

    @Query("SELECT * FROM Comentario WHERE sinc=0 AND demo=0 AND usuarioId=:u")
    suspend fun envioComentarios(u: String): List<Comentario>

    @Query("SELECT * FROM Precio WHERE sinc=0 AND demo=0 AND usuarioId=:u")
    suspend fun envioPrecios(u: String): List<Precio>

    @Query("SELECT * FROM Promo WHERE sinc=0 AND demo=0 AND comercioId=:u")
    suspend fun envioPromos(u: String): List<Promo>

    @Query("SELECT * FROM Comercio WHERE sinc=0 AND usuarioId=:u") suspend fun envioComercios(u: String): List<Comercio>

    @Query("SELECT * FROM Correccion WHERE sinc=0") suspend fun envioCorrecciones(): List<Correccion>

    @Query("SELECT * FROM Factura WHERE sinc=0 AND usuarioId=:u") suspend fun envioFacturas(u: String): List<Factura>

    @Query("DELETE FROM Movimiento WHERE usuarioId=:u") suspend fun vaciaMovimientos(u: String)

    @Query("DELETE FROM Cupon WHERE usuarioId=:u") suspend fun vaciaCupones(u: String)

    @Query("DELETE FROM Canje WHERE usuarioId=:u") suspend fun vaciaCanjes(u: String)

    @Query("DELETE FROM Factura WHERE usuarioId=:u") suspend fun vaciaFacturas(u: String)

    @Query("DELETE FROM Favorito WHERE usuarioId=:u") suspend fun vaciaFavoritos(u: String)

    @Query("DELETE FROM Comercio WHERE usuarioId=:u") suspend fun vaciaComercios(u: String)

    @Query("DELETE FROM Resena WHERE usuarioId=:u") suspend fun vaciaResenas(u: String)

    @Query("DELETE FROM Comentario WHERE usuarioId=:u") suspend fun vaciaComentarios(u: String)

    @Query("DELETE FROM Precio WHERE usuarioId=:u") suspend fun vaciaPrecios(u: String)

    @Query("DELETE FROM CierreAnual WHERE usuarioId=:u") suspend fun vaciaCierres(u: String)

    @Query("DELETE FROM Promo WHERE comercioId=:u") suspend fun vaciaPromos(u: String)

    @Query("DELETE FROM Usuario WHERE id=:u") suspend fun borraUsuario(u: String)
}

@Database(
    entities =
        [
            Usuario::class,
            Resena::class,
            Comentario::class,
            Precio::class,
            Promo::class,
            Factura::class,
            Movimiento::class,
            Cupon::class,
            CierreAnual::class,
            Canje::class,
            Favorito::class,
            Comercio::class,
            Correccion::class,
        ],
    version = 1,
)
abstract class BaseDatos : RoomDatabase() {
    abstract fun q(): Consultas

    companion object {
        fun abrir(c: Context) = Room.databaseBuilder(c, BaseDatos::class.java, "rutamall.db").build()

        fun memoria(c: Context) =
            Room.inMemoryDatabaseBuilder(c, BaseDatos::class.java).allowMainThreadQueries().build()
    }
}
