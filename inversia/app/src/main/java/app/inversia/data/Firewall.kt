package app.inversia.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Cortafuegos de la app: solo puede hablar con estas direcciones, siempre cifrado, y no sigue
 * redirecciones a otros sitios. `res/xml/network_security_config.xml` repite la misma lista
 * para que Android la haga cumplir también en las librerías de terceros.
 */
object Firewall : Interceptor {
    val hosts: Map<String, String> = linkedMapOf(
        "api.alpaca.markets" to "Alpaca: tu cuenta real de bolsa",
        "paper-api.alpaca.markets" to "Alpaca: tu cuenta de práctica",
        "data.alpaca.markets" to "Alpaca: precios de la bolsa",
        "api.kraken.com" to "Kraken: criptomonedas",
        "api.anthropic.com" to "Claude: la IA",
    )

    class Blocked(host: String) : IOException("El cortafuegos bloqueó una conexión a $host")

    override fun intercept(chain: Interceptor.Chain): Response {
        val url = chain.request().url
        if (!url.isHttps || url.port != 443 || url.host !in hosts) throw Blocked(url.host)
        return chain.proceed(chain.request())
    }
}

/** Conexiones de la app: un solo cliente, con el cortafuegos puesto. */
object Web {
    /** Pausas antes de repetir una consulta que falló por algo pasajero. */
    val RETRY_PAUSES: List<Long> = listOf(500, 1_500)
    private const val GIVE_UP_NANOS = 20_000_000_000L

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(Firewall)
            .build()
    }

    /**
     * Envía y devuelve código y cuerpo. Solo repite si [repeatable]: una consulta se puede
     * repetir sin riesgo; una orden de compra, nunca.
     */
    suspend fun send(client: OkHttpClient, request: Request, repeatable: Boolean, pauses: List<Long> = RETRY_PAUSES): Pair<Int, String> {
        val started = System.nanoTime()
        var attempt = 0
        while (true) {
            val mayRepeat = repeatable && attempt < pauses.size && System.nanoTime() - started < GIVE_UP_NANOS
            try {
                val answer = client.newCall(request).await()
                if (!mayRepeat || (answer.first !in 500..599 && answer.first != 429)) return answer
            } catch (e: IOException) {
                if (!mayRepeat || e is Firewall.Blocked) throw e
            }
            delay(pauses[attempt++])
        }
    }

    private suspend fun Call.await(): Pair<Int, String> = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = cont.resumeWithException(e)
            override fun onResponse(call: Call, response: Response) {
                val result = try {
                    response.use { it.code to it.body!!.string() }
                } catch (e: IOException) {
                    cont.resumeWithException(e)
                    return
                }
                cont.resume(result)
            }
        })
    }
}
