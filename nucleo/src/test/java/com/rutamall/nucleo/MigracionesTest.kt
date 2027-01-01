package com.rutamall.nucleo

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.rutamall.nucleo.datos.*
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * E9: quien ya tenía la app conserva todo al actualizar. Crea cada base vieja con su esquema guardado y la abre hoy.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class MigracionesTest {
    private val c = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val esquemas = File("schemas/com.rutamall.nucleo.datos.BaseDatos").listFiles()!!.sortedBy { version(it) }

    private fun version(f: File) = f.nameWithoutExtension.toInt()

    /** Crea la base de una versión con una fila en cada tabla. */
    private fun vieja(esquema: File): File {
        val archivo = c.getDatabasePath("vieja-${version(esquema)}.db").apply { parentFile!!.mkdirs() }
        val b = Json.parseToJsonElement(esquema.readText()).jsonObject["database"]!!.jsonObject
        SQLiteDatabase.openOrCreateDatabase(archivo, null).use { db ->
            for (t in b["entities"]!!.jsonArray.map { it.jsonObject }) {
                val n = t["tableName"]!!.jsonPrimitive.content
                fun sql(o: JsonObject) = o["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", n)
                db.execSQL(sql(t))
                t["indices"]?.jsonArray?.forEach { db.execSQL(sql(it.jsonObject)) }
                val campos =
                    t["fields"]!!
                        .jsonArray
                        .map { it.jsonObject }
                        .filter { it["notNull"]?.jsonPrimitive?.boolean == true }
                val valores = campos.map { f ->
                    val col = f["columnName"]!!.jsonPrimitive.content
                    when {
                        col == "tipo" && n == "Canje" -> "CUPON"
                        f["affinity"]!!.jsonPrimitive.content == "TEXT" -> col
                        else -> 7
                    }
                }
                val cols = campos.joinToString { "`${it["columnName"]!!.jsonPrimitive.content}`" }
                db.execSQL("INSERT INTO `$n` ($cols) VALUES (${campos.joinToString { "?" }})", valores.toTypedArray())
            }
            b["setupQueries"]!!.jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.version = version(esquema)
        }
        return archivo
    }

    @Test
    fun `cada version vieja se abre hoy sin perder filas`() {
        assertTrue(esquemas.size >= 2)
        for (e in esquemas) {
            val archivo = vieja(e)
            val db = Room.databaseBuilder(c, BaseDatos::class.java, archivo.name).addMigrations(*MIGRACIONES).build()
            val tablas =
                Json.parseToJsonElement(e.readText()).jsonObject["database"]!!.jsonObject["entities"]!!.jsonArray
            for (t in tablas.map { it.jsonObject["tableName"]!!.jsonPrimitive.content }) db.openHelper.readableDatabase
                .query("SELECT COUNT(*) FROM `$t`")
                .use {
                    it.moveToFirst()
                    assertEquals("$t desde la versión ${version(e)}", 1, it.getInt(0))
                }
            db.close()
        }
    }

    @Test
    fun `de la 1 a la 2 las facturas conservan sus puntos y los cupones quedan con tope`() = runBlocking {
        val archivo = vieja(esquemas.first { version(it) == 1 })
        val db = Room.databaseBuilder(c, BaseDatos::class.java, archivo.name).addMigrations(*MIGRACIONES).build()
        assertEquals(7L, db.q().facturas("usuarioId").first().single().puntos)
        assertEquals(700L, db.q().cupones("usuarioId").first().single().topeCentavos)
        assertEquals(700L, db.q().canjes("usuarioId").first().single().topeCentavos)
        db.close()
    }
}
