package app.inversia.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.GeneralSecurityException
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Cierra y abre el contenido de un archivo. [name] queda atado al texto: un archivo no sirve en lugar de otro. */
interface Sealer {
    fun seal(name: String, plain: ByteArray): ByteArray

    /** @throws GeneralSecurityException si el archivo fue alterado o la llave ya no existe. */
    fun open(name: String, sealed: ByteArray): ByteArray
}

/** Cifra con AES-256-GCM. La llave se guarda en el llavero del teléfono y se lee una sola vez por arranque. */
class VaultSealer(private val vault: SecretStore) : Sealer {
    private val key: SecretKey by lazy {
        val saved = vault.get(Secret.FILES_KEY)
        if (saved != null) {
            SecretKeySpec(Base64.getDecoder().decode(saved), "AES")
        } else {
            KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
                .also { vault.put(Secret.FILES_KEY, Base64.getEncoder().encodeToString(it.encoded)) }
        }
    }

    override fun seal(name: String, plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(name.toByteArray())
        return cipher.iv + cipher.doFinal(plain)
    }

    override fun open(name: String, sealed: ByteArray): ByteArray {
        if (sealed.size <= IV_BYTES) throw GeneralSecurityException("Archivo incompleto")
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed, 0, IV_BYTES))
        cipher.updateAAD(name.toByteArray())
        return cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
    }

    private companion object {
        const val TRANSFORM = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
    }
}

/**
 * Un valor pequeño en un archivo cifrado, observable y con escritura atómica. Siempre queda una
 * copia anterior: si el archivo se daña (por ejemplo, se apagó el teléfono al guardar), se usa esa.
 */
class JsonStore<T>(private val file: File, private val serializer: KSerializer<T>, default: T, private val sealer: Sealer) {
    private val backup = File(file.path + ".bak")
    private val state = MutableStateFlow(load() ?: default)
    val flow: StateFlow<T> = state.asStateFlow()
    val value: T get() = state.value

    @Synchronized
    fun update(transform: (T) -> T): T {
        val next = transform(state.value)
        if (next != state.value) {
            write(next)
            state.value = next
        }
        return next
    }

    private fun load(): T? {
        val plain = file.exists() && file.inputStream().use { it.read() } == '{'.code
        val value = read(file) ?: read(backup) ?: return null
        // La versión 1.0.0 guardaba sin cifrar: se cifra en el primer arranque y no queda copia legible.
        if (plain) write(value, keepBackup = false)
        return value
    }

    private fun read(from: File): T? = try {
        if (from.exists()) {
            val bytes = from.readBytes()
            val text = if (bytes.firstOrNull() == '{'.code.toByte()) bytes else unseal(bytes)
            json.decodeFromString(serializer, String(text))
        } else {
            null
        }
    } catch (_: IOException) {
        null
    } catch (_: GeneralSecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        // Archivo de una versión incompatible: se empieza de cero en vez de no abrir.
        null
    }

    private fun unseal(bytes: ByteArray): ByteArray {
        if (bytes.firstOrNull() != SEALED) throw GeneralSecurityException("Formato desconocido")
        return sealer.open(file.name, bytes.copyOfRange(1, bytes.size))
    }

    private fun write(value: T, keepBackup: Boolean = true) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        FileOutputStream(tmp).use {
            it.write(byteArrayOf(SEALED) + sealer.seal(file.name, json.encodeToString(serializer, value).toByteArray()))
            it.fd.sync()
        }
        if (keepBackup && file.exists()) move(file, backup)
        move(tmp, file)
    }

    private fun move(from: File, to: File) {
        Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    private companion object {
        /** Primer byte de un archivo cifrado; un JSON siempre empieza por «{». */
        const val SEALED: Byte = 1
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }
}
