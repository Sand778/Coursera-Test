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
        migracion(3, 4) { db ->
            db.execSQL("ALTER TABLE `Comentario` ADD COLUMN `oficial` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `Precio` ADD COLUMN `seccion` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `Precio` ADD COLUMN `orden` INTEGER NOT NULL DEFAULT 0")
            TABLAS_V4.forEach(db::execSQL)
        },
    )

/** Fichas, espacios, publicaciones, campañas, medición y reportes. */
private val TABLAS_V4 =
    listOf(
        "CREATE TABLE IF NOT EXISTS `FichaLocal` (`localId` TEXT NOT NULL, `mallId` TEXT NOT " +
            "NULL, `descripcion` TEXT NOT NULL, `whatsapp` TEXT NOT NULL, `instagram` TEXT NOT NULL, " +
            "`estado` TEXT NOT NULL, `fecha` INTEGER NOT NULL, `demo` INTEGER NOT NULL, PRIMARY " +
            "KEY(`localId`, `estado`))",
        "CREATE INDEX IF NOT EXISTS `index_FichaLocal_mallId` ON `FichaLocal` (`mallId`)",
        "CREATE TABLE IF NOT EXISTS `FotoLocal` (`id` TEXT NOT NULL, `localId` TEXT NOT NULL, " +
            "`mallId` TEXT NOT NULL, `logo` INTEGER NOT NULL, `orden` INTEGER NOT NULL, `estado` TEXT" +
            " NOT NULL, `fecha` INTEGER NOT NULL, `demo` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_FotoLocal_mallId` ON `FotoLocal` (`mallId`)",
        "CREATE INDEX IF NOT EXISTS `index_FotoLocal_localId` ON `FotoLocal` (`localId`)",
        "CREATE TABLE IF NOT EXISTS `Espacio` (`id` TEXT NOT NULL, `mallId` TEXT NOT NULL, `tipo`" +
            " TEXT NOT NULL, `clave` TEXT NOT NULL, `localId` TEXT, `titulo` TEXT NOT NULL, `texto` " +
            "TEXT NOT NULL, `destino` TEXT NOT NULL, `imagen` INTEGER NOT NULL, `desde` TEXT NOT " +
            "NULL, `hasta` TEXT NOT NULL, `estado` TEXT NOT NULL, `demo` INTEGER NOT NULL, PRIMARY " +
            "KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_Espacio_mallId` ON `Espacio` (`mallId`)",
        "CREATE TABLE IF NOT EXISTS `Publicacion` (`id` TEXT NOT NULL, `mallId` TEXT NOT NULL, " +
            "`tipo` TEXT NOT NULL, `localId` TEXT, `titulo` TEXT NOT NULL, `detalle` TEXT NOT NULL, " +
            "`contacto` TEXT NOT NULL, `desde` TEXT NOT NULL, `hasta` TEXT NOT NULL, `piso` INTEGER, " +
            "`x` REAL, `y` REAL, `metros` INTEGER, `locales` TEXT NOT NULL, `pagado` INTEGER NOT " +
            "NULL, `estado` TEXT NOT NULL, `demo` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_Publicacion_mallId` ON `Publicacion` (`mallId`)",
        "CREATE TABLE IF NOT EXISTS `Campana` (`id` TEXT NOT NULL, `mallId` TEXT NOT NULL, " +
            "`nombre` TEXT NOT NULL, `detalle` TEXT NOT NULL, `desde` TEXT NOT NULL, `hasta` TEXT NOT" +
            " NULL, `centavosBoleto` INTEGER NOT NULL, `locales` TEXT NOT NULL, `permiso` TEXT NOT " +
            "NULL, `autorizada` INTEGER NOT NULL, `estado` TEXT NOT NULL, `demo` INTEGER NOT NULL, " +
            "PRIMARY KEY(`id`))",
        "CREATE INDEX IF NOT EXISTS `index_Campana_mallId` ON `Campana` (`mallId`)",
        "CREATE TABLE IF NOT EXISTS `Boleto` (`campanaId` TEXT NOT NULL, `facturaId` TEXT NOT " +
            "NULL, `usuarioId` TEXT NOT NULL, `cuantos` INTEGER NOT NULL, `fecha` INTEGER NOT NULL, " +
            "PRIMARY KEY(`campanaId`, `facturaId`))",
        "CREATE INDEX IF NOT EXISTS `index_Boleto_usuarioId` ON `Boleto` (`usuarioId`)",
        "CREATE TABLE IF NOT EXISTS `EventoDia` (`dia` TEXT NOT NULL, `mallId` TEXT NOT NULL, " +
            "`tipo` TEXT NOT NULL, `localId` TEXT NOT NULL, `clave` TEXT NOT NULL, `cuantos` INTEGER " +
            "NOT NULL, PRIMARY KEY(`dia`, `mallId`, `tipo`, `localId`, `clave`))",
        "CREATE TABLE IF NOT EXISTS `AvisoVisto` (`publicacionId` TEXT NOT NULL, `localId` TEXT " +
            "NOT NULL, `fecha` INTEGER NOT NULL, PRIMARY KEY(`publicacionId`))",
        "CREATE TABLE IF NOT EXISTS `Reporte` (`tipo` TEXT NOT NULL, `ref` TEXT NOT NULL, " +
            "`localId` TEXT NOT NULL, `mallId` TEXT NOT NULL, `motivo` TEXT NOT NULL, `usuarioId` " +
            "TEXT NOT NULL, `creado` INTEGER NOT NULL, PRIMARY KEY(`tipo`, `ref`, `usuarioId`))",
    )

private fun migracion(de: Int, a: Int, pasos: (SupportSQLiteDatabase) -> Unit) =
    object : Migration(de, a) {
        override fun migrate(db: SupportSQLiteDatabase) = pasos(db)
    }
