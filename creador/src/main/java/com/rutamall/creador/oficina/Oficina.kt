package com.rutamall.creador.oficina

import com.rutamall.creador.datos.Anotacion
import com.rutamall.creador.datos.Cobro
import com.rutamall.nucleo.datos.Comercio
import com.rutamall.nucleo.datos.FichaLocal
import com.rutamall.nucleo.datos.FotoLocal
import com.rutamall.nucleo.datos.Suscripcion
import kotlinx.serialization.Serializable

enum class Rol(val nombre: String) {
    DUENO("Dueño"),
    REVISOR("Revisor"),
}

/** Algo que alguien del equipo tiene que atender. */
sealed interface Pendiente {
    val id: String

    /** Lo que mandó un local para su ficha. */
    data class Ficha(val ficha: FichaLocal) : Pendiente {
        override val id
            get() = ficha.localId
    }

    data class Foto(val foto: FotoLocal) : Pendiente {
        override val id
            get() = foto.id
    }

    /** Algo que una o varias personas pidieron revisar. */
    @Serializable
    data class Reportado(
        val tipo: String,
        val ref: String,
        val localId: String,
        val mallId: String,
        val personas: Int = 1,
        val motivo: String = "",
        val texto: String = "",
        val autor: String = "",
    ) : Pendiente {
        override val id
            get() = "$tipo $ref"
    }

    data class Solicitud(val comercio: Comercio) : Pendiente {
        override val id
            get() = comercio.id
    }

    @Serializable
    data class Dudosa(
        override val id: String,
        val usuarioId: String,
        val quien: String = "",
        val localId: String,
        val mallId: String,
        val comercio: String,
        val centavos: Long,
        val fecha: String,
        val numero: String? = null,
        val motivo: String = "",
        /** Dónde está la foto en este teléfono. Con servidor se descarga. */
        val foto: String? = null,
    ) : Pendiente

    @Serializable
    data class Posicion(
        val localId: String,
        val mallId: String,
        val piso: Int,
        val x: Double,
        val y: Double,
        /** Cuántas personas marcaron ese mismo lugar. */
        val personas: Int = 1,
    ) : Pendiente {
        override val id
            get() = localId
    }

    data class Vencido(val cobro: Cobro) : Pendiente {
        override val id
            get() = cobro.id
    }
}

data class Aliado(val comercio: Comercio, val plan: Suscripcion?)

@Serializable data class Miembro(val id: String, val usuario: String, val correo: String, val rol: Rol)

/** Lo que atiende el equipo. Sin servidor trabaja con lo que se hizo en el laboratorio de este teléfono. */
interface Oficina {
    suspend fun pendientes(): List<Pendiente>

    suspend fun decide(p: Pendiente, aprueba: Boolean)

    suspend fun foto(p: Pendiente.Dudosa): ByteArray?

    suspend fun aliados(): List<Aliado>

    suspend fun guarda(s: Suscripcion)

    suspend fun cobros(): List<Cobro>

    suspend fun guarda(c: Cobro)

    suspend fun borraCobro(id: String)

    /** Null cuando no hay servidor: en un solo teléfono no hay equipo. */
    suspend fun equipo(): List<Miembro>?

    suspend fun pon(correo: String, rol: Rol)

    suspend fun quita(m: Miembro)

    suspend fun bitacora(): List<Anotacion>
}
