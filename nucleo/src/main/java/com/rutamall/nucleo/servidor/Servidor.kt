package com.rutamall.nucleo.servidor

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.compose.ui.semantics.getOrNull
import androidx.core.content.edit
import com.rutamall.nucleo.BuildConfig
import com.rutamall.nucleo.R
import com.rutamall.nucleo.textos.txt
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class ErrorServidor(mensaje: String, val codigo: Int = 0) : IOException(mensaje)

/** Un dato que la respuesta siempre debe traer. Si falta, el aviso es el de un servidor que falla, no un cierre. */
internal fun JsonObject.exige(dato: String): JsonElement =
    get(dato)?.takeIf { it !is JsonNull }
        ?: run {
            Log.w("Servidor", "La respuesta no trae «$dato»")
            throw ErrorServidor(txt(R.string.servidor_el_servidor_no_responde_intenta), 502)
        }

data class SesionRemota(val id: String, val correo: String, val usuario: String, val metodo: String)

/**
 * Cliente mínimo de Supabase (nivel gratuito) sin SDK. Si el APK se compila sin `servidor.properties`, `activo` es
 * falso y la app guarda todo en el teléfono.
 */
class Servidor(
    c: Context,
    private val url: String = BuildConfig.SERVIDOR_URL.trimEnd('/'),
    private val clave: String = BuildConfig.SERVIDOR_CLAVE,
) {
    val activo = url.isNotBlank() && clave.isNotBlank()
    private val p = c.getSharedPreferences("sesion_servidor", Context.MODE_PRIVATE)
    @OptIn(ExperimentalSerializationApi::class)
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        namingStrategy = JsonNamingStrategy.SnakeCase
    }

    @OptIn(ExperimentalSerializationApi::class)
    private val jsonFilas = Json(json) { explicitNulls = true } // PostgREST pide las mismas columnas en todas las filas

    // ── sesión ──
    suspend fun registrar(correo: String, contrasena: String, usuario: String): SesionRemota {
        val r =
            post(
                "/auth/v1/signup",
                buildJsonObject {
                    put("email", correo)
                    put("password", contrasena)
                    putJsonObject("data") { put("usuario", usuario) }
                },
                sesion = false,
            )
        return guardaSesion(r.jsonObject) ?: throw ErrorServidor(txt(R.string.servidor_te_enviamos_un_correo_de))
    }

    suspend fun entrar(correo: String, contrasena: String): SesionRemota =
        guardaSesion(
            post(
                    "/auth/v1/token?grant_type=password",
                    buildJsonObject {
                        put("email", correo)
                        put("password", contrasena)
                    },
                    sesion = false,
                )
                .jsonObject
        ) ?: throw ErrorServidor(txt(R.string.servidor_no_se_pudo_abrir_la))

    suspend fun recuperar(correo: String) {
        post("/auth/v1/recover", buildJsonObject { put("email", correo) }, sesion = false)
    }

    /**
     * Página de Google o Facebook; se abre en el navegador y vuelve por rutamall://entrar con un código de un solo uso
     * (PKCE).
     */
    fun paginaSocial(proveedor: String): Uri {
        val v =
            Base64.encodeToString(
                ByteArray(48).also { SecureRandom().nextBytes(it) },
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
            )
        p.edit { putString("verificador", v) }
        val reto =
            Base64.encodeToString(
                MessageDigest.getInstance("SHA-256").digest(v.toByteArray()),
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
            )
        return Uri.parse(
            "$url/auth/v1/authorize?provider=$proveedor&redirect_to=${URLEncoder.encode(RETORNO, "UTF-8")}" +
                "&code_challenge=$reto&code_challenge_method=s256"
        )
    }

    suspend fun completarSocial(u: Uri): SesionRemota {
        u.getQueryParameter("error_description")?.let { throw ErrorServidor(it) }
        val codigo = u.getQueryParameter("code") ?: throw ErrorServidor(txt(R.string.servidor_el_inicio_de_sesion_se))
        val v =
            p.getString("verificador", null) ?: throw ErrorServidor(txt(R.string.servidor_vuelve_a_intentar_el_inicio))
        p.edit { remove("verificador") }
        return guardaSesion(
            post(
                    "/auth/v1/token?grant_type=pkce",
                    buildJsonObject {
                        put("auth_code", codigo)
                        put("code_verifier", v)
                    },
                    sesion = false,
                )
                .jsonObject
        ) ?: throw ErrorServidor(txt(R.string.servidor_no_se_pudo_abrir_la))
    }

    fun salir() = p.edit { clear() }

    val conSesion
        get() = activo && p.getString("refresco", null) != null

    private fun guardaSesion(o: JsonObject): SesionRemota? {
        val t = o["access_token"]?.jsonPrimitive?.contentOrNull ?: return null
        val u = o.exige("user").jsonObject
        val meta = u["user_metadata"] as? JsonObject
        p.edit {
            putString("acceso", t)
            putString("refresco", o["refresh_token"]?.jsonPrimitive?.contentOrNull)
            putLong("vence", System.currentTimeMillis() + (o["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600) * 1000)
        }
        val correo = u["email"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val nombre =
            listOf("usuario", "name", "full_name").firstNotNullOfOrNull {
                meta?.get(it)?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank)
            } ?: correo.substringBefore('@')
        return SesionRemota(
            u.exige("id").jsonPrimitive.content,
            correo,
            nombre,
            (u["app_metadata"] as? JsonObject)?.get("provider")?.jsonPrimitive?.contentOrNull?.let {
                if (it == "email") "correo" else it
            } ?: "correo",
        )
    }

    private suspend fun acceso(): String {
        val r =
            p.getString("refresco", null) ?: throw ErrorServidor(txt(R.string.servidor_tu_sesion_termino_vuelve_a), 401)
        if (System.currentTimeMillis() > p.getLong("vence", 0) - 60_000)
            guardaSesion(
                post(
                        "/auth/v1/token?grant_type=refresh_token",
                        buildJsonObject { put("refresh_token", r) },
                        sesion = false,
                    )
                    .jsonObject
            )
        return p.getString("acceso", null)
            ?: throw ErrorServidor(txt(R.string.servidor_tu_sesion_termino_vuelve_a), 401)
    }

    // ── datos ──
    suspend fun <T> subir(tabla: String, s: KSerializer<T>, filas: List<T>) {
        if (filas.isEmpty()) return
        val cuerpo =
            JsonArray(
                filas.map { f ->
                    JsonObject(jsonFilas.encodeToJsonElement(s, f).jsonObject.filterKeys { it !in LOCALES })
                }
            )
        pedir(
            "POST",
            "/rest/v1/$tabla",
            cuerpo.toString().toByteArray(),
            true,
            mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
        )
    }

    suspend fun <T> bajar(tabla: String, s: KSerializer<T>, filtro: String): List<T> =
        json.decodeFromString(
            ListSerializer(s),
            pedir("GET", "/rest/v1/$tabla?$filtro", null, conSesion).ifEmpty { "[]" },
        )

    suspend fun borrar(tabla: String, id: String) = borrarDonde(tabla, "id=eq.$id")

    suspend fun borrarDonde(tabla: String, filtro: String) {
        pedir("DELETE", "/rest/v1/$tabla?$filtro", null, true)
    }

    suspend fun llamar(funcion: String, datos: JsonObject): JsonElement =
        post("/rest/v1/rpc/$funcion", datos, sesion = true)

    /** Función que no necesita cuenta. */
    suspend fun publica(funcion: String, datos: JsonObject): JsonElement =
        post("/rest/v1/rpc/$funcion", datos, sesion = false)

    suspend fun subirFoto(ruta: String, jpg: ByteArray, caja: String = FACTURAS) {
        pedir("POST", "/storage/v1/object/$caja/$ruta", jpg, true, mapOf("x-upsert" to "true"), "image/jpeg")
    }

    /** Las fotos de los locales aprobadas se ven sin cuenta; las demás, no. */
    suspend fun bajarFoto(ruta: String, caja: String = FACTURAS): ByteArray =
        pedirBytes("GET", "/storage/v1/object/authenticated/$caja/$ruta", null, caja == FACTURAS || conSesion)

    suspend fun borrarFotos(rutas: List<String>, caja: String = FACTURAS) {
        rutas.chunked(100).forEach { l ->
            pedir(
                "DELETE",
                "/storage/v1/object/$caja",
                buildJsonObject { putJsonArray("prefixes") { l.forEach { add(it) } } }.toString().toByteArray(),
                true,
            )
        }
    }

    private suspend fun post(ruta: String, d: JsonObject, sesion: Boolean): JsonElement {
        val r = pedir("POST", ruta, d.toString().toByteArray(), sesion)
        return if (r.isBlank()) JsonNull else json.parseToJsonElement(r)
    }

    private suspend fun pedir(
        metodo: String,
        ruta: String,
        cuerpo: ByteArray?,
        sesion: Boolean,
        extra: Map<String, String> = emptyMap(),
        tipo: String = "application/json",
    ): String = pedirBytes(metodo, ruta, cuerpo, sesion, extra, tipo).decodeToString()

    private suspend fun pedirBytes(
        metodo: String,
        ruta: String,
        cuerpo: ByteArray?,
        sesion: Boolean,
        extra: Map<String, String> = emptyMap(),
        tipo: String = "application/json",
    ): ByteArray {
        if (!activo) throw ErrorServidor(txt(R.string.servidor_esta_version_no_tiene_servidor))
        val token = if (sesion) acceso() else clave
        return withContext(Dispatchers.IO) {
            val c =
                try {
                    URL(url + ruta).openConnection() as HttpURLConnection
                } catch (e: IOException) {
                    throw ErrorServidor(txt(R.string.servidor_no_hay_conexion_a_internet))
                }
            try {
                c.requestMethod = metodo
                c.connectTimeout = 12_000
                c.readTimeout = 25_000
                c.setRequestProperty("apikey", clave)
                c.setRequestProperty("Authorization", "Bearer $token")
                c.setRequestProperty("Content-Type", tipo)
                extra.forEach { (k, v) -> c.setRequestProperty(k, v) }
                if (cuerpo != null) {
                    c.doOutput = true
                    c.outputStream.use { it.write(cuerpo) }
                }
                val cod = c.responseCode
                val b = (if (cod < 400) c.inputStream else c.errorStream)?.use { it.readBytes() } ?: ByteArray(0)
                if (cod >= 400) throw ErrorServidor(mensaje(cod, b.decodeToString()), cod)
                b
            } catch (e: ErrorServidor) {
                throw e
            } catch (e: IOException) {
                throw ErrorServidor(txt(R.string.servidor_no_hay_conexion_a_internet))
            } finally {
                c.disconnect()
            }
        }
    }

    private fun mensaje(cod: Int, t: String): String {
        val o = runCatching { json.parseToJsonElement(t).jsonObject }.getOrNull()
        val m =
            listOf("msg", "message", "error_description", "error")
                .firstNotNullOfOrNull { (o?.get(it) as? JsonPrimitive)?.contentOrNull }
                .orEmpty()
        return when {
            m.contains("already registered", true) -> txt(R.string.servidor_ese_correo_ya_tiene_cuenta)
            m.contains("Invalid login", true) -> txt(R.string.servidor_correo_o_contrasena_incorrectos)
            m.contains("not confirmed", true) -> txt(R.string.servidor_confirma_tu_correo_antes_de)
            m.contains("not enabled", true) -> txt(R.string.servidor_ese_inicio_de_sesion_todavia)
            cod == 429 -> txt(R.string.servidor_demasiados_intentos_espera_un_minu)
            cod == 401 -> txt(R.string.servidor_tu_sesion_termino_vuelve_a)
            o?.get("code")?.jsonPrimitive?.contentOrNull == "P0001" -> m
            cod >= 500 -> txt(R.string.servidor_el_servidor_no_responde_intenta)
            else -> txt(R.string.servidor_el_servidor_rechazo_la_operacion)
        }
    }

    companion object {
        const val RETORNO = "rutamall://entrar"
        const val FACTURAS = "facturas"
        const val LOCALES_FOTOS = "locales"
        private val LOCALES = setOf("demo", "sinc", "foto", "puntos_locales")
    }
}
