package app.inversia

import app.inversia.data.JsonStore
import app.inversia.data.Sealer
import app.inversia.data.Secret
import app.inversia.data.SecretStore
import app.inversia.data.VaultSealer
import kotlinx.serialization.KSerializer
import java.io.File

/** El llavero del teléfono, en memoria. */
class MemoryVault : SecretStore {
    val map = mutableMapOf<Secret, String>()

    /** Lo que guardó la persona, sin la llave interna de los archivos. */
    val keys: Set<Secret> get() = map.keys - Secret.FILES_KEY
    override fun get(secret: Secret) = map[secret]
    override fun put(secret: Secret, value: String) { map[secret] = value }
    override fun remove(secret: Secret) { map.remove(secret) }
    override fun clear() { map.keys.retainAll(setOf(Secret.FILES_KEY)) }
}

private val sharedSealer = VaultSealer(MemoryVault())

fun <T> testStore(file: File, serializer: KSerializer<T>, default: T, sealer: Sealer = sharedSealer) = JsonStore(file, serializer, default, sealer)
