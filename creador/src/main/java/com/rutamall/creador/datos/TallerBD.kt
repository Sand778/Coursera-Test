package com.rutamall.creador.datos

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Una configuración guardada. canal: borrador (una sola), pruebas o publico; manda la última de cada canal. */
@Entity(indices = [Index("canal")])
data class VersionConfig(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val canal: String,
    val version: Int,
    val texto: String,
    val nota: String,
    val autor: String,
    val fecha: Long,
)

/** Quién hizo qué y cuándo. */
@Entity
data class Anotacion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fecha: Long,
    val quien: String,
    val accion: String,
    val detalle: String,
)

/** Registro manual de lo que se cobra: la app no mueve dinero. `cobrado` es la fecha en que pagaron. */
@Serializable
@Entity(indices = [Index("mallId")])
data class Cobro(
    @PrimaryKey val id: String,
    val mallId: String,
    val localId: String?,
    val cliente: String,
    val concepto: String,
    val centavos: Long,
    val vence: String,
    val cobrado: String? = null,
    val nota: String = "",
)

class Conversor {
    @TypeConverter fun aTexto(h: List<List<Int>?>?): String? = h?.let { Json.encodeToString(it) }

    @TypeConverter fun aHorario(t: String?): List<List<Int>?>? = t?.let { Json.decodeFromString(it) }
}

@Dao
interface ConsultasTaller {
    @Query("SELECT * FROM CambioLocal WHERE mallId=:m") fun cambios(m: String): Flow<List<CambioLocal>>

    @Query("SELECT * FROM CambioLocal") suspend fun cambiosYa(): List<CambioLocal>

    @Query("SELECT MAX(f) FROM (SELECT MAX(fecha) f FROM CambioLocal UNION ALL SELECT MAX(fecha) FROM CambioServicio)")
    fun ultimoCambio(): Flow<Long?>

    @Query("SELECT * FROM CambioLocal WHERE sinc=0 AND piso IS NOT NULL AND nuevo=0 AND cerrado=0")
    suspend fun porEnviar(): List<CambioLocal>

    /** Solo si no se volvió a cambiar mientras se enviaba. */
    @Query("UPDATE CambioLocal SET sinc=1 WHERE id=:id AND fecha=:fecha") suspend fun yaEnviado(id: String, fecha: Long)

    @Query("SELECT * FROM CambioLocal WHERE id=:id") suspend fun cambio(id: String): CambioLocal?

    @Upsert suspend fun guarda(c: CambioLocal)

    @Query("DELETE FROM CambioLocal WHERE id=:id") suspend fun borraCambio(id: String)

    @Query("SELECT * FROM CambioServicio WHERE mallId=:m") fun cambiosServicio(m: String): Flow<List<CambioServicio>>

    @Query("SELECT * FROM CambioServicio") suspend fun todosLosServicios(): List<CambioServicio>

    @Query("SELECT * FROM CambioServicio WHERE id=:id") suspend fun cambioServicio(id: String): CambioServicio?

    @Upsert suspend fun guarda(c: CambioServicio)

    @Query("DELETE FROM CambioServicio WHERE id=:id") suspend fun borraServicio(id: String)

    @Query("SELECT * FROM VersionConfig WHERE canal<>'borrador' ORDER BY id DESC")
    fun versiones(): Flow<List<VersionConfig>>

    @Query("SELECT * FROM VersionConfig WHERE canal=:c ORDER BY id DESC LIMIT 1")
    fun version(c: String): Flow<VersionConfig?>

    @Query("DELETE FROM VersionConfig WHERE canal='borrador'") suspend fun sinBorrador()

    @Query("DELETE FROM VersionConfig WHERE canal<>'borrador'") suspend fun sinVersiones()

    @Insert suspend fun guarda(v: VersionConfig)

    @Insert suspend fun anota(a: Anotacion)

    @Query("SELECT * FROM Anotacion ORDER BY id DESC LIMIT 300") fun bitacora(): Flow<List<Anotacion>>

    @Upsert suspend fun guarda(c: Cobro)

    @Query("SELECT * FROM Cobro ORDER BY vence") fun cobros(): Flow<List<Cobro>>

    @Query("DELETE FROM Cobro WHERE id=:id") suspend fun borraCobro(id: String)
}

/** Lo que solo existe en el Creador. Lo que también ve el público está en la base de `:nucleo`. */
@Database(
    entities = [CambioLocal::class, CambioServicio::class, VersionConfig::class, Anotacion::class, Cobro::class],
    version = 1,
)
@TypeConverters(Conversor::class)
abstract class TallerBD : RoomDatabase() {
    abstract fun q(): ConsultasTaller

    companion object {
        fun abrir(c: Context) = Room.databaseBuilder(c, TallerBD::class.java, "creador.db").build()

        fun memoria(c: Context) = Room.inMemoryDatabaseBuilder(c, TallerBD::class.java).allowMainThreadQueries().build()
    }
}
