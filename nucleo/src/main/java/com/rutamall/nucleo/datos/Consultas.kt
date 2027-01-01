package com.rutamall.nucleo.datos

import androidx.room.*
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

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

    @Query("SELECT * FROM Precio WHERE localId=:l ORDER BY oficial DESC, orden, producto")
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

    @Query("SELECT * FROM Promo WHERE activa=1 AND hasta>=:t ORDER BY hasta") fun promos(t: Long): Flow<List<Promo>>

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

    @Query("SELECT * FROM CierreAnual WHERE usuarioId=:u AND visto=0 AND sobrante>=:minimo ORDER BY anio DESC")
    fun cierresNuevos(u: String, minimo: Int): Flow<List<CierreAnual>>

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

    @Query(
        "INSERT OR IGNORE INTO Favorito (usuarioId, localId, mallId, fecha) " +
            "SELECT :u, localId, mallId, fecha FROM Favorito WHERE usuarioId='invitado'"
    )
    suspend fun heredaFavoritos(u: String)

    @Upsert suspend fun guarda(c: Comercio)

    @Query("SELECT * FROM Comercio WHERE usuarioId=:u ORDER BY creado") fun comercios(u: String): Flow<List<Comercio>>

    @Query("DELETE FROM Comercio WHERE id=:id") suspend fun borraComercio(id: String)

    @Query("SELECT * FROM Comercio ORDER BY creado") suspend fun todosLosComercios(): List<Comercio>

    @Query("SELECT * FROM Factura WHERE estado='REVISION' ORDER BY creado") suspend fun todasLasDudosas(): List<Factura>

    @Upsert suspend fun guarda(s: Suscripcion)

    @Query("SELECT * FROM Suscripcion") suspend fun suscripciones(): List<Suscripcion>

    @Query("SELECT COUNT(*) FROM Comercio WHERE localId=:l AND estado IN ('APROBADO', 'PRUEBA')")
    suspend fun aliados(l: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun anota(f: FondoMovimiento)

    @Query("SELECT * FROM FondoMovimiento WHERE localId=:l ORDER BY fecha DESC")
    fun fondo(l: String): Flow<List<FondoMovimiento>>

    @Upsert suspend fun guarda(c: Correccion)

    @Query("SELECT * FROM Correccion WHERE mallId=:m") fun correcciones(m: String): Flow<List<Correccion>>

    @Query("DELETE FROM Correccion WHERE localId=:l") suspend fun borraCorreccion(l: String)

    @Query("DELETE FROM Resena WHERE demo=1") suspend fun sinDemoR()

    @Query("DELETE FROM Comentario WHERE demo=1") suspend fun sinDemoC()

    @Query("DELETE FROM Precio WHERE demo=1") suspend fun sinDemoP()

    @Query("DELETE FROM Promo WHERE demo=1") suspend fun sinDemoO()

    @Transaction
    suspend fun sinEjemplos() {
        sinDemoR()
        sinDemoC()
        sinDemoP()
        sinDemoO()
    }

    // copia de lo que hay en el servidor: se reemplaza completa para que también se note lo borrado
    @Query("DELETE FROM Resena WHERE mallId=:m AND sinc=1") suspend fun sinCopiaR(m: String)

    @Query("DELETE FROM Comentario WHERE mallId=:m AND sinc=1") suspend fun sinCopiaC(m: String)

    @Query("DELETE FROM Precio WHERE mallId=:m AND sinc=1") suspend fun sinCopiaP(m: String)

    @Query("DELETE FROM Promo WHERE mallId=:m AND sinc=1") suspend fun sinCopiaO(m: String)

    @Query("DELETE FROM Comercio WHERE usuarioId=:u AND sinc=1") suspend fun sinCopiaComercios(u: String)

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

    @Query("SELECT * FROM Resena WHERE usuarioId=:u") suspend fun misResenas(u: String): List<Resena>

    @Query("SELECT * FROM Comentario WHERE usuarioId=:u") suspend fun misComentarios(u: String): List<Comentario>

    @Query("SELECT * FROM Precio WHERE usuarioId=:u") suspend fun misPrecios(u: String): List<Precio>

    @Query("SELECT * FROM Promo WHERE comercioId=:u") suspend fun misPromos(u: String): List<Promo>

    @Query("DELETE FROM Comercio WHERE usuarioId=:u") suspend fun vaciaComercios(u: String)

    @Query("DELETE FROM Resena WHERE usuarioId=:u") suspend fun vaciaResenas(u: String)

    @Query("DELETE FROM Comentario WHERE usuarioId=:u") suspend fun vaciaComentarios(u: String)

    @Query("DELETE FROM Precio WHERE usuarioId=:u") suspend fun vaciaPrecios(u: String)

    @Query("DELETE FROM CierreAnual WHERE usuarioId=:u") suspend fun vaciaCierres(u: String)

    @Query("DELETE FROM Promo WHERE comercioId=:u") suspend fun vaciaPromos(u: String)

    @Query("DELETE FROM Usuario WHERE id=:u") suspend fun borraUsuario(u: String)
}
