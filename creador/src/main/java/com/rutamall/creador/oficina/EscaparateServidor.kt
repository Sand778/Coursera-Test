package com.rutamall.creador.oficina

import com.rutamall.nucleo.datos.Campana
import com.rutamall.nucleo.datos.CodigosMes
import com.rutamall.nucleo.datos.Espacio
import com.rutamall.nucleo.datos.Imagenes
import com.rutamall.nucleo.datos.Publicacion
import com.rutamall.nucleo.datos.SumaEvento
import com.rutamall.nucleo.servidor.Servidor
import java.time.LocalDate
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put

/** Con servidor: él impide vender dos veces el mismo espacio y publicar una campaña sin autorización. */
class EscaparateServidor(private val s: Servidor, private val imagenes: Imagenes) : Escaparate {
    private suspend fun llama(f: String, b: JsonObjectBuilder.() -> Unit = {}) = s.llamar(f, buildJsonObject(b))

    override suspend fun todo(): EnVenta = s.json.decodeFromJsonElement(llama("admin_comercial"))

    override suspend fun guarda(e: Espacio, foto: ByteArray?) {
        val ruta = Imagenes.deAnuncio(e.id)
        // primero la foto: nadie alcanza a ver el anuncio sin ella
        if (foto != null) s.subirFoto(ruta, foto, Servidor.LOCALES_FOTOS)
        llama("admin_espacio") { put("p_espacio", s.json.encodeToJsonElement(e)) }
        if (foto != null) imagenes.guardar(ruta, foto)
    }

    override suspend fun guarda(p: Publicacion) {
        llama("admin_publicacion") { put("p_publicacion", s.json.encodeToJsonElement(p)) }
    }

    override suspend fun guarda(c: Campana) {
        llama("admin_campana") { put("p_campana", s.json.encodeToJsonElement(c)) }
    }

    override suspend fun borra(e: Espacio) {
        borra("espacio", e.id)
        if (e.imagen) s.borrarFotos(listOf(Imagenes.deAnuncio(e.id)), Servidor.LOCALES_FOTOS)
    }

    override suspend fun borra(p: Publicacion) = borra("publicacion", p.id)

    override suspend fun borra(c: Campana) = borra("campana", c.id)

    private suspend fun borra(tipo: String, id: String) {
        llama("admin_borrador_borrar") {
            put("p_tipo", tipo)
            put("p_id", id)
        }
    }

    override suspend fun boletos(c: Campana): List<BoletoVisto> =
        s.json.decodeFromJsonElement(
            ListSerializer(BoletoVisto.serializer()),
            llama("admin_boletos") { put("p_campana", c.id) },
        )

    override suspend fun codigos(): List<CodigosMes> =
        s.json.decodeFromJsonElement(ListSerializer(CodigosMes.serializer()), llama("admin_codigos"))

    override suspend fun eventos(desde: LocalDate, hasta: LocalDate): List<SumaEvento> =
        s.json.decodeFromJsonElement(
            ListSerializer(SumaEvento.serializer()),
            llama("admin_eventos") {
                put("p_desde", desde.toString())
                put("p_hasta", hasta.toString())
            },
        )
}
