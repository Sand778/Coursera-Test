package com.rutamall.nucleo.datos

import android.content.Context
import androidx.room.*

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
            FondoMovimiento::class,
            Suscripcion::class,
        ],
    version = 3,
)
abstract class BaseDatos : RoomDatabase() {
    abstract fun q(): Consultas

    companion object {
        fun abrir(c: Context, archivo: String = "rutamall.db") =
            Room.databaseBuilder(c, BaseDatos::class.java, archivo).addMigrations(*MIGRACIONES).build()

        fun memoria(c: Context) =
            Room.inMemoryDatabaseBuilder(c, BaseDatos::class.java).allowMainThreadQueries().build()
    }
}
