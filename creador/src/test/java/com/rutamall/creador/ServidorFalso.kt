package com.rutamall.creador

import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest

/** Un Supabase de mentira: responde lo que se le dice y recuerda lo que le pidieron. */
class ServidorFalso {
    class Pedido(val ruta: String, val cuerpo: String, val token: String)

    val pedidos: MutableList<Pedido> = Collections.synchronizedList(ArrayList())
    val respuestas = ConcurrentHashMap<String, Pair<Int, String>>()
    private val http =
        MockWebServer().apply {
            dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse {
                        val r = request.path!!.substringBefore('?').removePrefix("/rest/v1/rpc/")
                        pedidos += Pedido(r, request.body.readUtf8(), request.getHeader("Authorization").orEmpty())
                        val (codigo, cuerpo) = respuestas[r] ?: (200 to "null")
                        return MockResponse().setResponseCode(codigo).setBody(cuerpo)
                    }
                }
            start()
        }
    val url = "http://127.0.0.1:${http.port}"

    fun responde(f: String, cuerpo: String) = respuestas.put(f, 200 to cuerpo)

    /** Como responde Supabase cuando una función dice que no. */
    fun niega(f: String, mensaje: String) = respuestas.put(f, 400 to """{"code":"P0001","message":"$mensaje"}""")

    fun pidieron(f: String) = pedidos.filter { it.ruta == f }.map { it.cuerpo }

    fun cierra() = http.shutdown()
}
