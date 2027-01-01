package app.inversia.ai

import app.inversia.core.Catalog
import app.inversia.core.PlanContext
import app.inversia.core.RiskProfile
import app.inversia.core.Side
import app.inversia.core.ThemeId
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal

class ClaudeAdvisorTest {
    private val server = MockWebServer()
    private lateinit var advisor: ClaudeAdvisor

    @Before fun setUp() {
        server.start()
        advisor = ClaudeAdvisor(
            AnthropicOkHttpClient.builder().apiKey("clave-de-prueba").baseUrl(server.url("/").toString().trimEnd('/')).maxRetries(0).build(),
        )
    }

    @After fun tearDown() = server.shutdown()

    private val ctx = PlanContext(
        emptyList(), BigDecimal("100"), BigDecimal("100"), RiskProfile.EQUILIBRADO,
        setOf(ThemeId.MAGNETS), Catalog.symbols.toSet(),
    )

    private fun sse(stop: String, vararg texts: String): MockResponse {
        fun ev(name: String, data: String) = "event: $name\ndata: $data\n\n"
        val body = buildString {
            append(ev("message_start", """{"type":"message_start","message":{"id":"msg_1","type":"message","role":"assistant","model":"claude-opus-5-6","content":[],"stop_reason":null,"stop_sequence":null,"usage":{"input_tokens":10,"output_tokens":1}}}"""))
            texts.forEachIndexed { i, t ->
                append(ev("content_block_start", """{"type":"content_block_start","index":$i,"content_block":{"type":"text","text":""}}"""))
                append(ev("content_block_delta", """{"type":"content_block_delta","index":$i,"delta":{"type":"text_delta","text":${JsonPrimitive(t)}}}"""))
                append(ev("content_block_stop", """{"type":"content_block_stop","index":$i}"""))
            }
            append(ev("message_delta", """{"type":"message_delta","delta":{"stop_reason":"$stop","stop_sequence":null},"usage":{"output_tokens":20}}"""))
            append(ev("message_stop", """{"type":"message_stop"}"""))
        }
        return MockResponse().setHeader("content-type", "text/event-stream").setBody(body)
    }

    private val plan = """{"resumen":"Empieza por la base.","propuestas":[{"simbolo":"VOO","accion":"comprar","monto_usd":70.5,"motivo":"Base amplia.","riesgos":["Puede caer."]}]}"""

    @Test fun `lee el ultimo bloque de texto y arma el borrador`() = runTest {
        server.enqueue(sse("end_turn", "Voy a buscar noticias.", plan))
        val result = advisor.plan(ctx, emptyMap())
        assertEquals("Empieza por la base.", result.summary)
        val d = result.drafts.single()
        assertEquals("VOO", d.symbol)
        assertEquals(Side.COMPRAR, d.side)
        assertEquals(0, d.amount.compareTo(BigDecimal("70.5")))

        val request = server.takeRequest()
        assertEquals("Bearer clave-de-prueba", request.getHeader("Authorization"))
        assertTrue(request.getHeader("anthropic-beta")!!.contains("server-side-fallback-2026-07-01"))
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("claude-opus-5-6", body["model"]!!.jsonPrimitive.content)
        assertEquals("default", body["fallbacks"]!!.jsonPrimitive.content)
        assertEquals("web_search_20260318", body["tools"]!!.jsonArray[0].jsonObject["type"]!!.jsonPrimitive.content)
        val config = body["output_config"]!!.jsonObject
        assertEquals("medium", config["effort"]!!.jsonPrimitive.content)
        val schema = config["format"]!!.jsonObject["schema"]!!.jsonObject
        assertEquals("false", schema["additionalProperties"]!!.jsonPrimitive.content)
        assertFalse("no manda rangos ni ganancias", body.toString().contains("temperature"))
    }

    @Test fun `continua cuando la busqueda pausa el turno`() = runTest {
        server.enqueue(sse("pause_turn", "Buscando"))
        server.enqueue(sse("end_turn", plan))
        assertEquals(1, advisor.plan(ctx, emptyMap()).drafts.size)
        server.takeRequest()
        val second = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject["messages"]!!.jsonArray
        assertEquals(listOf("user", "assistant"), second.map { it.jsonObject["role"]!!.jsonPrimitive.content })
    }

    @Test fun `no usa respuestas cortadas, rechazadas o fuera del formato`() = runTest {
        for (stop in listOf("max_tokens", "refusal", "schema_enforcement_failed")) {
            server.enqueue(sse(stop, plan))
            try {
                advisor.plan(ctx, emptyMap())
                fail("Debía fallar con $stop")
            } catch (e: AiException) {
                assertTrue(e.userMessage.startsWith("La IA"))
            }
        }
    }

    @Test fun `un texto que no es el formato pedido no cierra la app`() = runTest {
        server.enqueue(sse("end_turn", "No pude hacerlo"))
        try {
            advisor.explore("agua")
            fail("Debió avisar")
        } catch (e: AiException) {
            assertTrue(e.userMessage.contains("no entiende"))
        }
    }

    @Test fun `explica las claves invalidas y la falta de saldo`() = runTest {
        suspend fun messageFor(code: Int, body: String): String {
            server.enqueue(MockResponse().setResponseCode(code).setHeader("content-type", "application/json").setBody(body))
            return try {
                advisor.check()
                "nada"
            } catch (e: AiException) {
                e.userMessage
            }
        }
        assertTrue(messageFor(401, """{"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key"}}""").contains("clave"))
        assertTrue(messageFor(400, """{"type":"error","error":{"type":"invalid_request_error","message":"Your credit balance is too low"}}""").contains("saldo"))
        assertTrue(messageFor(429, """{"type":"error","error":{"type":"rate_limit_error","message":"x"}}""").contains("Espera"))
    }

    @Test fun `el esquema solo admite simbolos permitidos`() {
        val schema = ClaudeAdvisor.planSchema(listOf("VOO", "BND")).toString()
        assertTrue(schema.contains("enum=[VOO, BND]"))
    }
}
