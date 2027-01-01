package app.inversia.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Necesita un Android de verdad: el Keystore no existe en las pruebas locales. */
@RunWith(AndroidJUnit4::class)
class KeystoreVaultTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs = context.getSharedPreferences("vault", Context.MODE_PRIVATE)
    private val vault = KeystoreVault(context)

    @After
    fun clean() = vault.clear()

    @Test
    fun guardaCifradoYRecuperaDespuesDeReabrir() {
        vault.put(Secret.ALPACA_LIVE_SECRET, "secreto-ñ-123")
        val stored = prefs.getString(Secret.ALPACA_LIVE_SECRET.name, null)!!
        assertFalse(stored.contains("secreto"))
        assertEquals("secreto-ñ-123", KeystoreVault(context).get(Secret.ALPACA_LIVE_SECRET))

        vault.put(Secret.ALPACA_LIVE_SECRET, "secreto-ñ-123")
        assertNotEquals("Cada cifrado usa un vector nuevo", stored, prefs.getString(Secret.ALPACA_LIVE_SECRET.name, null))
        vault.remove(Secret.ALPACA_LIVE_SECRET)
        assertNull(vault.get(Secret.ALPACA_LIVE_SECRET))
    }

    @Test
    fun unaClaveMovidaAOtroLugarNoSirve() {
        vault.put(Secret.ALPACA_PAPER_SECRET, "de-practica")
        val stored = prefs.getString(Secret.ALPACA_PAPER_SECRET.name, null)
        prefs.edit().putString(Secret.ALPACA_LIVE_SECRET.name, stored).commit()
        assertNull(vault.get(Secret.ALPACA_LIVE_SECRET))
    }

    @Test
    fun losArchivosSeAbrenTrasReiniciarYBorrarLasClaves() {
        val sealed = VaultSealer(vault).seal("a.json", "hola".toByteArray())
        vault.clear()
        assertEquals("hola", String(VaultSealer(KeystoreVault(context)).open("a.json", sealed)))
    }
}
