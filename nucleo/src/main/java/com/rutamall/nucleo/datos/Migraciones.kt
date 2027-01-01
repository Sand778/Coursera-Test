package com.rutamall.nucleo.datos

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Una migración por versión de la base. Nunca se borran datos de la persona: si falta una, la app no abre y la prueba
 * `MigracionesTest` lo detecta antes de publicar.
 */
val MIGRACIONES: Array<Migration> =
    arrayOf(
        migracion(1, 2) { db ->
            // antes cada centavo era un punto
            db.execSQL("ALTER TABLE `Factura` ADD COLUMN `puntos` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE `Factura` SET `puntos` = `centavos`")
            // los cupones viejos también quedan con tope: el valor de los puntos que los originaron
            db.execSQL("ALTER TABLE `Cupon` ADD COLUMN `topeCentavos` INTEGER")
            db.execSQL("UPDATE `Cupon` SET `topeCentavos` = `porcentaje` * 100")
            db.execSQL("ALTER TABLE `Canje` ADD COLUMN `topeCentavos` INTEGER")
            db.execSQL("UPDATE `Canje` SET `topeCentavos` = `valor` * 100 WHERE `tipo` = 'CUPON'")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `FondoMovimiento` (`id` TEXT NOT NULL, `localId` TEXT NOT NULL, " +
                    "`mallId` TEXT NOT NULL, `tipo` TEXT NOT NULL, `centavos` INTEGER NOT NULL, " +
                    "`fecha` INTEGER NOT NULL, `detalle` TEXT NOT NULL, `ref` TEXT NOT NULL, PRIMARY KEY(`id`))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_FondoMovimiento_localId` ON `FondoMovimiento` (`localId`)")
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_FondoMovimiento_ref_tipo` ON `FondoMovimiento` " +
                    "(`ref`, `tipo`)"
            )
        },
        migracion(2, 3) { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `Suscripcion` (`localId` TEXT NOT NULL, `mallId` TEXT NOT NULL, " +
                    "`plan` TEXT NOT NULL, `desde` TEXT NOT NULL, `hasta` TEXT NOT NULL, `nota` TEXT NOT NULL, " +
                    "PRIMARY KEY(`localId`))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_Suscripcion_mallId` ON `Suscripcion` (`mallId`)")
        },
    )

private fun migracion(de: Int, a: Int, pasos: (SupportSQLiteDatabase) -> Unit) =
    object : Migration(de, a) {
        override fun migrate(db: SupportSQLiteDatabase) = pasos(db)
    }
