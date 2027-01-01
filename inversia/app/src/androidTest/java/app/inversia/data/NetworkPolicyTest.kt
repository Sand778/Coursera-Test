package app.inversia.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLHandshakeException

/** Comprueba la segunda barrera, la de Android: vale también para librerías que no pasan por [Firewall]. Necesita internet. */
@RunWith(AndroidJUnit4::class)
class NetworkPolicyTest {
    private fun connects(host: String): Boolean {
        val connection = URL("https://$host/").openConnection() as HttpsURLConnection
        connection.connectTimeout = 20_000
        connection.readTimeout = 20_000
        return try {
            connection.responseCode > 0
        } catch (_: SSLHandshakeException) {
            false
        } finally {
            connection.disconnect()
        }
    }

    @Test
    fun androidSoloConfiaEnLasDireccionesDeLaLista() {
        assertTrue(connects("api.anthropic.com"))
        assertFalse(connects("pypi.org"))
    }
}
