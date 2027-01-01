package com.rutamall.nucleo.cuenta

import android.net.Uri
import android.util.Log
import androidx.compose.ui.semantics.getOrNull
import androidx.room.withTransaction
import com.rutamall.nucleo.R
import com.rutamall.nucleo.datos.Ajustes
import com.rutamall.nucleo.datos.BaseDatos
import com.rutamall.nucleo.datos.Boleto
import com.rutamall.nucleo.datos.Canje
import com.rutamall.nucleo.datos.Comentario
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.Cupon
import com.rutamall.nucleo.datos.Factura
import com.rutamall.nucleo.datos.Favorito
import com.rutamall.nucleo.datos.Movimiento
import com.rutamall.nucleo.datos.Precio
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.Resena
import com.rutamall.nucleo.datos.Usuario
import com.rutamall.nucleo.datos.nuevoId
import com.rutamall.nucleo.servidor.Servidor
import com.rutamall.nucleo.servidor.SesionRemota
import com.rutamall.nucleo.textos.txt
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

class ErrorCuenta(mensaje: String) : Exception(mensaje)

object Clave {
    private const val VUELTAS = 120_000

    fun sal(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.hex()

    fun hash(clave: String, sal: String): String =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(
                PBEKeySpec(
                    clave.toCharArray(),
                    sal.chunked(2).map { it.toInt(16).toByte() }.toByteArray(),
                    VUELTAS,
                    256,
                )
            )
            .encoded
            .hex()

    fun coincide(clave: String, sal: String, hash: String) =
        MessageDigest.isEqual(hash(clave, sal).toByteArray(), hash.toByteArray())

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

    fun problemaUsuario(u: String) =
        when {
            u.length < 3 -> txt(R.string.cuenta_usa_al_menos_3_letras)
            u.length > 20 -> txt(R.string.cuenta_usa_20_letras_como_maximo)
            !u.matches(Regex("[\\p{L}\\p{N}_.]+")) -> txt(R.string.cuenta_solo_letras_numeros_punto_y)
            else -> null
        }

    fun problemaCorreo(c: String) =
        if (c.matches(Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}"))) null
        else txt(R.string.cuenta_escribe_un_correo_valido_por)

    fun problemaClave(c: String) =
        when {
            c.length < 8 -> txt(R.string.cuenta_usa_al_menos_8_caracteres)
            c.none { it.isDigit() } -> txt(R.string.cuenta_agrega_al_menos_un_numero)
            c.none { it.isLetter() } -> txt(R.string.cuenta_agrega_al_menos_una_letra)
            else -> null
        }
}

class Cuentas(
    private val db: BaseDatos,
    private val ajustes: Ajustes,
    private val servidor: Servidor,
    private val reloj: Clock,
) {
    /** La cuenta abierta, o null si entró como invitado. */
    val sesion: Flow<String?> = ajustes.valor.map { it.sesion }.distinctUntilChanged()

    /** Quien usa el teléfono: su cuenta o [INVITADO]. */
    val persona: Flow<String> = sesion.map { it ?: INVITADO }

    @OptIn(ExperimentalCoroutinesApi::class)
    val actual: Flow<Usuario?> = sesion.flatMapLatest { id -> if (id == null) flowOf(null) else db.q().usuario(id) }
    val id: String?
        get() = ajustes.valor.value.sesion

    val personaYa
        get() = id ?: INVITADO

    suspend fun yo(): Usuario =
        id?.let { db.q().usuarioYa(it) } ?: throw ErrorCuenta(txt(R.string.cuenta_entra_a_tu_cuenta_para))

    /** Abre la sesión y le pasa los favoritos que guardó como invitado. */
    private suspend fun empezar(id: String) {
        db.withTransaction {
            db.q().heredaFavoritos(id)
            db.q().vaciaFavoritos(INVITADO)
        }
        ajustes.cambia { it.copy(sesion = id) }
    }

    val socialDisponible
        get() = servidor.activo

    suspend fun registrar(usuario: String, correo: String, clave: String) {
        val u = usuario.trim()
        val c = correo.trim().lowercase()
        (Clave.problemaUsuario(u) ?: Clave.problemaCorreo(c) ?: Clave.problemaClave(clave))?.let {
            throw ErrorCuenta(it)
        }
        if (servidor.activo) {
            abrir(servidor.registrar(c, clave, u))
            return
        }
        if (db.q().usuarioPor(c) != null) throw ErrorCuenta(txt(R.string.cuenta_correo_ya_en_este_telefono))
        if (db.q().usuarioPor(u) != null) throw ErrorCuenta(txt(R.string.cuenta_ese_nombre_de_usuario_ya))
        val nuevo =
            withContext(Dispatchers.Default) {
                val s = Clave.sal()
                Usuario(
                    nuevoId(),
                    u,
                    c,
                    "correo",
                    Clave.hash(clave, s),
                    s,
                    u.sumOf { it.code } % 6,
                    reloj.millis(),
                )
            }
        db.q().guarda(nuevo)
        empezar(nuevo.id)
    }

    suspend fun entrar(quien: String, clave: String) {
        val q = quien.trim()
        val local = db.q().usuarioPor(q)
        if (servidor.activo) {
            abrir(servidor.entrar(local?.correo ?: q.lowercase(), clave))
            return
        }
        if (local == null || !withContext(Dispatchers.Default) { Clave.coincide(clave, local.sal, local.hash) })
            throw ErrorCuenta(txt(R.string.cuenta_usuario_o_contrasena_incorrectos))
        empezar(local.id)
    }

    fun paginaSocial(proveedor: String): Uri = servidor.paginaSocial(proveedor)

    suspend fun completarSocial(u: Uri) = abrir(servidor.completarSocial(u))

    suspend fun recuperar(correo: String) {
        Clave.problemaCorreo(correo.trim())?.let { throw ErrorCuenta(it) }
        servidor.recuperar(correo.trim().lowercase())
    }

    private suspend fun abrir(r: SesionRemota) {
        val s =
            r.copy(
                usuario =
                    runCatching { servidor.llamar("mi_usuario", JsonObject(emptyMap())).jsonPrimitive.contentOrNull }
                        .onFailure { Log.i("Cuentas", "Se usa el nombre de la sesión", it) }
                        .getOrNull() ?: r.usuario
            ) // el nombre definitivo lo asigna el servidor
        val otro = db.q().usuarioPor(s.usuario)?.takeIf { it.id != s.id }
        db.q().usuarioPor(s.correo)?.takeIf { it.id != s.id }?.let { db.q().borraUsuario(it.id) }
        db.q()
            .guarda(
                Usuario(
                    s.id,
                    if (otro != null && otro.correo != s.correo) "${s.usuario}_${s.id.take(4)}" else s.usuario,
                    s.correo,
                    s.metodo,
                    color = s.usuario.sumOf { it.code } % 6,
                    creado = reloj.millis(),
                )
            )
        empezar(s.id)
    }

    suspend fun cambiarNombre(nuevo: String) {
        val u = db.q().usuarioYa(id ?: return) ?: return
        val n = nuevo.trim()
        Clave.problemaUsuario(n)?.let { throw ErrorCuenta(it) }
        if (db.q().usuarioPor(n)?.let { it.id != u.id } == true)
            throw ErrorCuenta(txt(R.string.cuenta_ese_nombre_de_usuario_ya))
        if (servidor.conSesion) servidor.llamar("cambiar_usuario", buildJsonObject { put("p_usuario", n) })
        db.q().guarda(u.copy(usuario = n))
    }

    fun salir() {
        servidor.salir()
        ajustes.cambia { it.copy(sesion = null) }
    }

    /** Todo lo que se guarda de la persona, en JSON. Con servidor lo arma él; sin servidor sale de este teléfono. */
    suspend fun misDatos(): String {
        val u = yo()
        val bonito = Json(servidor.json) { prettyPrint = true }
        if (servidor.conSesion)
            return bonito.encodeToString(
                JsonElement.serializer(),
                servidor.llamar("mis_datos", JsonObject(emptyMap())),
            )
        val q = db.q()
        fun <T> JsonObjectBuilder.lista(n: String, s: KSerializer<T>, l: List<T>) =
            put(n, bonito.encodeToJsonElement(ListSerializer(s), l))
        val datos = buildJsonObject {
            put("usuario", u.usuario)
            put("correo", u.correo)
            lista("resena", Resena.serializer(), q.misResenas(u.id))
            lista("comentario", Comentario.serializer(), q.misComentarios(u.id))
            lista("precio", Precio.serializer(), q.misPrecios(u.id))
            lista("factura", Factura.serializer(), q.facturas(u.id).first())
            lista("movimiento", Movimiento.serializer(), q.movimientosYa(u.id))
            lista("cupon", Cupon.serializer(), q.cupones(u.id).first())
            lista("canje", Canje.serializer(), q.canjes(u.id).first())
            lista("boleto", Boleto.serializer(), db.p().boletos(u.id).first())
            lista("favorito", Favorito.serializer(), q.favoritos(u.id).first())
            lista("comercio", Comercio.serializer(), q.comercios(u.id).first())
            lista("promo", Promo.serializer(), q.misPromos(u.id))
        }
        return bonito.encodeToString(JsonObject.serializer(), datos)
    }

    /** Borra la cuenta y todo lo que guardó, también en el servidor si está conectado. */
    suspend fun borrar() {
        val u = id ?: return
        if (servidor.conSesion) {
            db.q().idsFacturas(u).takeIf { it.isNotEmpty() }?.let { l -> servidor.borrarFotos(l.map { "$u/$it.jpg" }) }
            servidor.llamar("borrar_mi_cuenta", JsonObject(emptyMap()))
        }
        with(db.q()) {
            vaciaMovimientos(u)
            vaciaCupones(u)
            vaciaCanjes(u)
            vaciaFacturas(u)
            vaciaFavoritos(u)
            vaciaComercios(u)
            vaciaResenas(u)
            vaciaComentarios(u)
            vaciaPrecios(u)
            vaciaCierres(u)
            db.p().vaciaBoletos(u)
            vaciaPromos(u)
            borraUsuario(u)
        }
        salir()
    }

    companion object {
        /** Dueño de los favoritos de quien usa la app sin cuenta. */
        const val INVITADO = "invitado"
    }
}
