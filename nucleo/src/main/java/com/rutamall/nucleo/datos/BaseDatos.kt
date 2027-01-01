package com.rutamall.nucleo.datos

import android.content.Context
import androidx.room.*
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
            FichaLocal::class,
            FotoLocal::class,
            Espacio::class,
            Publicacion::class,
            Campana::class,
            Boleto::class,
            EventoDia::class,
            AvisoVisto::class,
            Reporte::class,
        ],
    version = 4,
)
abstract class BaseDatos : RoomDatabase() {
    abstract fun q(): Consultas

    abstract fun p(): ConsultasPiezas

    companion object {
        fun abrir(c: Context, archivo: String = "rutamall.db") =
            Room.databaseBuilder(c, BaseDatos::class.java, archivo).addMigrations(*MIGRACIONES).build()

        fun memoria(c: Context) =
            Room.inMemoryDatabaseBuilder(c, BaseDatos::class.java).allowMainThreadQueries().build()
    }
}
