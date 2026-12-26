package com.codeeditor.app.ai

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.SocketTimeoutException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiAssistantClientTest {
    private val secretKey = "sk-test-super-secret-998877"
    private val validConfig = AiConfig(
        endpoint = "https://mock.local/v1/chat/completions",
        model = "gpt-test",
        apiKey = secretKey
    )

    private fun clientWith(handler: (Interceptor.Chain) -> Response): AiAssistantClient {
        val okHttp = OkHttpClient.Builder().addInterceptor(handler).build()
        return AiAssistantClient(RuntimeEnvironment.getApplication(), okHttp)
    }

    private fun okJsonResponse(chain: Interceptor.Chain, content: String): Response {
        val body = JSONObject()
            .put("choices", JSONArray().put(
                JSONObject().put("message", JSONObject().put("role", "assistant").put("content", content))
            ))
            .toString()
            .toResponseBody("application/json".toMediaType())
        return Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(body)
            .build()
    }

    private fun errorResponse(chain: Interceptor.Chain, code: Int, message: String): Response =
        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("Error")
            .body(message.toResponseBody("application/json".toMediaType()))
            .build()

    @Test fun rejectsHttpEndpointsOnSaveAndChat() = runBlocking {
        val client = clientWith { okJsonResponse(it, "ok") }
        val insecure = validConfig.copy(endpoint = "http://insecure.local/v1/chat/completions")
        assertThrows(IllegalArgumentException::class.java) { client.saveConfig(insecure) }
        val error = try {
            client.ask(insecure, "hello", "")
            null
        } catch (t: IllegalArgumentException) {
            t
        }
        assertTrue(error?.message.orEmpty().contains("HTTPS", ignoreCase = true))
    }

    @Test fun rejectsDisabledConfigWhenKeyOrModelMissing() = runBlocking {
        val client = clientWith { okJsonResponse(it, "ok") }
        val missingKey = validConfig.copy(apiKey = "")
        val error = try {
            client.ask(missingKey, "hello", "")
            null
        } catch (t: IllegalArgumentException) {
            t
        }
        assertTrue(error?.message.orEmpty().contains("disabled", ignoreCase = true))
    }

    @Test fun askAndExplainSendAuthorizationHeaderAndParseAnswer() = runBlocking {
        var authHeader = ""
        val client = clientWith { chain ->
            authHeader = chain.request().header("Authorization").orEmpty()
            okJsonResponse(chain, "This function prints a greeting.")
        }
        val answer = client.ask(validConfig, "What does this do?", "fun greet() = println(\"hi\")")
        assertEquals("Bearer $secretKey", authHeader)
        assertEquals("This function prints a greeting.", answer)

        val explanation = client.explain(validConfig, "fun add(a: Int, b: Int) = a + b", "Kotlin")
        assertEquals("This function prints a greeting.", explanation)
    }

    @Test fun generateEditSupportsAllFourTasks() = runBlocking {
        val original = "fun main() {\n    val x = 1\n}"
        val client = clientWith { chain ->
            val raw = okJsonResponse(
                chain,
                JSONObject()
                    .put("summary", "Updated code")
                    .put("explanation", "Applied requested task")
                    .put("code", if (chain.request().body.toString().isNotEmpty()) "fun main() {\n    val x = 2\n}" else "")
                    .toString()
            )
            raw
        }

        val inline = client.generateEdit(validConfig, AiEditTask.INLINE_COMPLETION, "complete", "val a = ", "Kotlin", 8)
        assertTrue(inline.resultingDocument.startsWith("val a = "))
        assertEquals(AiEditTask.INLINE_COMPLETION, inline.task)

        for (task in listOf(AiEditTask.DEBUG_FIX, AiEditTask.REFACTOR, AiEditTask.GENERATE_PATCH)) {
            val proposal = client.generateEdit(validConfig, task, "improve", original, "Kotlin", 0)
            assertEquals(task, proposal.task)
            assertEquals(original, proposal.originalDocument)
            assertEquals("fun main() {\n    val x = 2\n}", proposal.resultingDocument)
        }
    }

    @Test fun handlesAuthRateLimitServerMalformedJsonAndTimeoutAndRedactsSecret() = runBlocking {
        val authClient = clientWith {
            errorResponse(it, 401, """{"error":{"message":"Invalid key $secretKey with Bearer $secretKey"}}""")
        }
        val authErr = runCatching { authClient.ask(validConfig, "hi", "") }.exceptionOrNull()
        assertTrue(authErr?.message.orEmpty().contains("401"))
        assertFalse("API key must never appear in error messages", authErr?.message.orEmpty().contains(secretKey))
        assertTrue(authErr?.message.orEmpty().contains("[REDACTED]"))

        val rateClient = clientWith { errorResponse(it, 429, """{"error":{"message":"Too many requests"}}""") }
        val rateErr = runCatching { rateClient.ask(validConfig, "hi", "") }.exceptionOrNull()
        assertTrue(rateErr?.message.orEmpty().contains("429"))

        val serverClient = clientWith { errorResponse(it, 503, "Service unavailable") }
        val serverErr = runCatching { serverClient.ask(validConfig, "hi", "") }.exceptionOrNull()
        assertTrue(serverErr?.message.orEmpty().contains("503"))

        val malformedClient = clientWith { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("not-json-at-all".toResponseBody("application/json".toMediaType()))
                .build()
        }
        val malformedErr = runCatching { malformedClient.ask(validConfig, "hi", "") }.exceptionOrNull()
        assertTrue(malformedErr?.message.orEmpty().contains("Malformed JSON", ignoreCase = true))

        val timeoutClient = clientWith { throw SocketTimeoutException("read timed out") }
        val timeoutErr = runCatching { timeoutClient.ask(validConfig, "hi", "") }.exceptionOrNull()
        assertTrue(timeoutErr?.message.orEmpty().contains("timed out", ignoreCase = true))
    }
}
