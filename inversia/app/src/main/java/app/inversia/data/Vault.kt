package app.inversia.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class Secret { ALPACA_PAPER_ID, ALPACA_PAPER_SECRET, ALPACA_LIVE_ID, ALPACA_LIVE_SECRET, CLAUDE_KEY }

interface SecretStore {
    fun get(secret: Secret): String?
    fun put(secret: Secret, value: String)
    fun remove(secret: Secret)
    fun clear()
}

/**
 * Guarda las claves cifradas con AES-GCM. La llave de cifrado vive en el Android Keystore
 * y no se puede extraer del teléfono; los archivos de la app solo contienen texto cifrado.
 */
class KeystoreVault(context: Context) : SecretStore {
    private val prefs = context.getSharedPreferences("vault", Context.MODE_PRIVATE)

    override fun get(secret: Secret): String? {
        val stored = prefs.getString(secret.name, null) ?: return null
        return try {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            cipher.updateAAD(secret.name.toByteArray())
            String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES))
        } catch (_: GeneralSecurityException) {
            // La llave del teléfono ya no existe (por ejemplo, datos restaurados): hay que pegarla de nuevo.
            remove(secret)
            null
        }
    }

    override fun put(secret: Secret, value: String) {
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(secret.name.toByteArray())
        val sealed = cipher.iv + cipher.doFinal(value.toByteArray())
        prefs.edit { putString(secret.name, Base64.encodeToString(sealed, Base64.NO_WRAP)) }
    }

    override fun remove(secret: Secret) = prefs.edit { remove(secret.name) }

    override fun clear() = prefs.edit { clear() }

    @Synchronized
    private fun key(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "inversia.vault.v1"
        const val TRANSFORM = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
