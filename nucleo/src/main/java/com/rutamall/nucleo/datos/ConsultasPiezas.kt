package com.rutamall.nucleo.datos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Lo que publican los dueños y los locales: fichas, anuncios, campañas y la medición. */
@Dao
interface ConsultasPiezas {
    @Query(
        "SELECT * FROM Espacio WHERE mallId=:m AND estado='PUBLICADO' AND desde<=:hoy AND hasta>=:hoy ORDER BY " +
            "demo, desde, id"
    )
    fun espacios(m: String, hoy: String): Flow<List<Espacio>>

    @Query("SELECT * FROM Espacio ORDER BY desde") fun todosLosEspacios(): Flow<List<Espacio>>

    @Query(
        "SELECT * FROM Espacio WHERE mallId=:m AND tipo=:tipo AND clave=:clave AND id<>:id AND demo=0 AND " +
            "estado<>'TERMINADO' AND desde<=:hasta AND hasta>=:desde LIMIT 1"
    )
    suspend fun cruza(m: String, tipo: TipoEspacio, clave: String, desde: String, hasta: String, id: String): Espacio?

    @Upsert suspend fun guarda(e: Espacio)

    @Upsert suspend fun guardaEspacios(l: List<Espacio>)

    @Query("DELETE FROM Espacio WHERE id=:id AND estado='BORRADOR'") suspend fun borraEspacio(id: String)

    @Query(
        "SELECT * FROM Publicacion WHERE mallId=:m AND estado='PUBLICADO' AND desde<=:hoy AND hasta>=:hoy " +
            "ORDER BY desde DESC, id"
    )
    fun publicaciones(m: String, hoy: String): Flow<List<Publicacion>>

    @Query("SELECT * FROM Publicacion WHERE tipo='FAVORITOS' AND estado='PUBLICADO' AND desde<=:hoy AND hasta>=:hoy")
    suspend fun avisos(hoy: String): List<Publicacion>

    @Query(
        "SELECT COUNT(*) FROM Publicacion WHERE tipo='FAVORITOS' AND localId=:l AND id<>:id AND estado<>'BORRADOR' " +
            "AND substr(desde,1,7)=:mes"
    )
    suspend fun avisosDelMes(l: String, mes: String, id: String): Int

    @Query("SELECT * FROM Publicacion ORDER BY desde DESC") fun todasLasPublicaciones(): Flow<List<Publicacion>>

    @Upsert suspend fun guarda(p: Publicacion)

    @Upsert suspend fun guardaPublicaciones(l: List<Publicacion>)

    @Query("DELETE FROM Publicacion WHERE id=:id AND estado='BORRADOR'") suspend fun borraPublicacion(id: String)

    @Query("SELECT * FROM Campana WHERE mallId=:m AND estado<>'BORRADOR' AND desde<=:hoy AND hasta>=:hace")
    fun campanas(m: String, hoy: String, hace: String): Flow<List<Campana>>

    @Query("SELECT * FROM Campana WHERE mallId=:m AND estado='PUBLICADO' AND desde<=:dia AND hasta>=:dia")
    suspend fun campanasDel(m: String, dia: String): List<Campana>

    @Query("SELECT * FROM Campana ORDER BY desde DESC") fun todasLasCampanas(): Flow<List<Campana>>

    @Upsert suspend fun guarda(c: Campana)

    @Upsert suspend fun guardaCampanas(l: List<Campana>)

    @Query("DELETE FROM Campana WHERE id=:id AND estado='BORRADOR'") suspend fun borraCampana(id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun anota(b: Boleto)

    @Upsert suspend fun guardaBoletos(l: List<Boleto>)

    @Query("SELECT * FROM Boleto WHERE usuarioId=:u") fun boletos(u: String): Flow<List<Boleto>>

    @Query("SELECT * FROM Boleto WHERE campanaId=:c ORDER BY fecha") suspend fun boletosDe(c: String): List<Boleto>

    @Query("SELECT COALESCE(SUM(cuantos), 0) FROM Boleto WHERE facturaId=:f") suspend fun boletosPor(f: String): Int

    @Query("DELETE FROM Boleto WHERE usuarioId=:u") suspend fun vaciaBoletos(u: String)

    // ── ficha del local ──
    @Query("SELECT * FROM FichaLocal WHERE localId=:l") fun fichas(l: String): Flow<List<FichaLocal>>

    @Query("SELECT * FROM FichaLocal WHERE estado='REVISION' ORDER BY fecha")
    suspend fun fichasPorRevisar(): List<FichaLocal>

    @Query("SELECT * FROM FichaLocal WHERE localId=:l AND estado=:e")
    suspend fun ficha(l: String, e: Revision): FichaLocal?

    @Upsert suspend fun guarda(f: FichaLocal)

    @Upsert suspend fun guardaFichas(l: List<FichaLocal>)

    @Query("DELETE FROM FichaLocal WHERE localId=:l AND estado=:e") suspend fun borraFicha(l: String, e: Revision)

    @Query("SELECT * FROM FotoLocal WHERE localId=:l ORDER BY logo DESC, orden, fecha")
    fun fotos(l: String): Flow<List<FotoLocal>>

    @Query("SELECT * FROM FotoLocal WHERE estado='REVISION' ORDER BY fecha")
    suspend fun fotosPorRevisar(): List<FotoLocal>

    @Query("SELECT * FROM FotoLocal WHERE id=:id") suspend fun foto(id: String): FotoLocal?

    @Upsert suspend fun guarda(f: FotoLocal)

    @Upsert suspend fun guardaFotos(l: List<FotoLocal>)

    @Query("DELETE FROM FotoLocal WHERE id=:id") suspend fun borraFoto(id: String)

    @Query("DELETE FROM FichaLocal WHERE localId=:l") suspend fun sinFicha(l: String)

    @Query("DELETE FROM FotoLocal WHERE localId=:l") suspend fun sinFotosDe(l: String)

    @Transaction
    suspend fun cambiaFicha(l: String, f: List<FichaLocal>, fotos: List<FotoLocal>) {
        sinFicha(l)
        sinFotosDe(l)
        guardaFichas(f)
        guardaFotos(fotos)
    }

    // ── reportes de contenido ──
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun anota(r: Reporte)

    @Query("SELECT * FROM Reporte ORDER BY creado") suspend fun reportes(): List<Reporte>

    @Query("DELETE FROM Reporte WHERE tipo=:t AND ref=:r") suspend fun cierraReporte(t: String, r: String)

    @Query("SELECT * FROM Resena WHERE id=:id") suspend fun resena(id: String): Resena?

    @Query("SELECT * FROM Comentario WHERE id=:id") suspend fun comentario(id: String): Comentario?

    @Query("SELECT * FROM Precio WHERE id=:id") suspend fun precio(id: String): Precio?

    @Query("SELECT COALESCE(MAX(orden) + 1, 0) FROM Precio WHERE localId=:l AND oficial=1")
    suspend fun siguienteOrden(l: String): Int

    // ── medición ──
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun crea(e: EventoDia): Long

    @Query(
        "UPDATE EventoDia SET cuantos=cuantos+:n WHERE dia=:dia AND mallId=:m AND tipo=:t AND localId=:l AND clave=:k"
    )
    suspend fun aumenta(dia: String, m: String, t: String, l: String, k: String, n: Int)

    @Transaction
    suspend fun suma(e: EventoDia) {
        if (crea(e) == -1L) aumenta(e.dia, e.mallId, e.tipo, e.localId, e.clave, e.cuantos)
    }

    @Query("SELECT * FROM EventoDia WHERE dia<:hoy ORDER BY dia LIMIT 500")
    suspend fun eventosHasta(hoy: String): List<EventoDia>

    @Query("SELECT * FROM EventoDia WHERE localId=:l AND dia>=:desde")
    suspend fun eventosDe(l: String, desde: String): List<EventoDia>

    @Query("SELECT * FROM EventoDia") suspend fun eventos(): List<EventoDia>

    @Query(
        "SELECT substr(dia,1,7) mes, mallId, tipo, localId, clave, SUM(cuantos) cuantos FROM EventoDia " +
            "WHERE dia>=:desde AND dia<=:hasta GROUP BY 1, 2, 3, 4, 5"
    )
    suspend fun sumaEventos(desde: String, hasta: String): List<SumaEvento>

    @Delete suspend fun borra(l: List<EventoDia>)

    @Upsert suspend fun guardaEventos(l: List<EventoDia>)

    @Query("DELETE FROM EventoDia") suspend fun vaciaEventos()

    // ── avisos de favoritos ──
    @Upsert suspend fun guarda(a: AvisoVisto)

    @Query("SELECT * FROM AvisoVisto") suspend fun avisosVistos(): List<AvisoVisto>

    // ── libro del local ──
    @Query(
        "SELECT localId, mallId, strftime('%Y-%m', (fecha / 1000) - 18000, 'unixepoch') mes, COUNT(*) cuantos, " +
            "SUM(centavos) centavos FROM FondoMovimiento WHERE tipo='CODIGO' GROUP BY 1, 2, 3 ORDER BY 3 DESC, 1"
    )
    suspend fun codigosPorMes(): List<CodigosMes>

    @Query("DELETE FROM FondoMovimiento WHERE localId=:l") suspend fun vaciaFondo(l: String)

    @Query("DELETE FROM FondoMovimiento") suspend fun vaciaTodoElFondo()

    @Query("SELECT COUNT(*) FROM Promo WHERE localId=:l AND demo=0 AND desde>=:inicio AND id<>:id")
    suspend fun promosDesde(l: String, inicio: Long, id: String): Int

    @Query("SELECT * FROM Suscripcion WHERE localId=:l") fun suscripcion(l: String): Flow<Suscripcion?>

    @Query("DELETE FROM Suscripcion WHERE localId=:l") suspend fun borraSuscripcion(l: String)

    // copia de lo que hay en el servidor: se reemplaza completa para que también se note lo que se quitó
    @Query("DELETE FROM Espacio WHERE mallId=:m") suspend fun sinEspacios(m: String)

    @Query("DELETE FROM Publicacion WHERE mallId=:m OR tipo='FAVORITOS' OR hasta<:hoy")
    suspend fun sinPublicaciones(m: String, hoy: String)

    @Query("DELETE FROM Campana WHERE mallId=:m") suspend fun sinCampanas(m: String)

    @Query("SELECT * FROM FotoLocal WHERE demo=1") suspend fun fotosDeEjemplo(): List<FotoLocal>

    @Query("DELETE FROM Espacio WHERE demo=1") suspend fun sinDemoE()

    @Query("DELETE FROM Publicacion WHERE demo=1") suspend fun sinDemoU()

    @Query("DELETE FROM Campana WHERE demo=1") suspend fun sinDemoK()

    @Query("DELETE FROM FichaLocal WHERE demo=1") suspend fun sinDemoF()

    @Query("DELETE FROM FotoLocal WHERE demo=1") suspend fun sinDemoT()

    @Transaction
    suspend fun sinEjemplos() {
        sinDemoE()
        sinDemoU()
        sinDemoK()
        sinDemoF()
        sinDemoT()
    }

    @Transaction
    suspend fun vaciaTodo() {
        vaciaEspacios()
        vaciaPublicaciones()
        vaciaCampanas()
        vaciaFichas()
        vaciaFotosTodas()
        vaciaReportes()
        vaciaAvisosVistos()
        vaciaEventos()
        vaciaTodosLosBoletos()
    }

    @Query("DELETE FROM Espacio") suspend fun vaciaEspacios()

    @Query("DELETE FROM Publicacion") suspend fun vaciaPublicaciones()

    @Query("DELETE FROM Campana") suspend fun vaciaCampanas()

    @Query("DELETE FROM FichaLocal") suspend fun vaciaFichas()

    @Query("DELETE FROM FotoLocal") suspend fun vaciaFotosTodas()

    @Query("DELETE FROM Reporte") suspend fun vaciaReportes()

    @Query("DELETE FROM AvisoVisto") suspend fun vaciaAvisosVistos()

    @Query("DELETE FROM Boleto") suspend fun vaciaTodosLosBoletos()
}
