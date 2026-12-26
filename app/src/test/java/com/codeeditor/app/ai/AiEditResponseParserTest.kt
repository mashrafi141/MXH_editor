package com.codeeditor.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiEditResponseParserTest {
    @Test fun parsesStructuredJsonResponse() {
        val parsed = AiEditResponseParser.parse("""{"summary":"Fixed null check","explanation":"Avoids crash","code":"fun main() {}"}""")
        assertEquals("Fixed null check", parsed.summary)
        assertEquals("Avoids crash", parsed.explanation)
        assertEquals("fun main() {}", parsed.code)
    }

    @Test fun parsesJsonWrappedByModelPreamble() {
        val parsed = AiEditResponseParser.parse("Result:\n{\"code\":\"val x = 1\"}")
        assertEquals("val x = 1", parsed.code)
    }

    @Test fun supportsFencedCodeFallback() {
        val parsed = AiEditResponseParser.parse("Here is the replacement:\n```kotlin\nfun main() {}\n```")
        assertEquals("fun main() {}", parsed.code)
    }

    @Test fun rejectsUnstructuredResponseWithoutCodeBlock() {
        assertThrows(IllegalStateException::class.java) { AiEditResponseParser.parse("I think it looks fine.") }
    }
}
