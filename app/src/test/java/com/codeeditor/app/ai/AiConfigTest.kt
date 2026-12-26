package com.codeeditor.app.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiConfigTest {
    @Test fun apiKeyIsRequiredToEnableAssistant() {
        assertFalse(AiConfig(model = "model-id", apiKey = "").isConfigured)
    }

    @Test fun modelIsRequiredToEnableAssistant() {
        assertFalse(AiConfig(model = "", apiKey = "user-key").isConfigured)
    }

    @Test fun endpointModelAndKeyEnableAssistant() {
        assertTrue(
            AiConfig(
                endpoint = "https://api.example.com/v1/chat/completions",
                model = "example-model",
                apiKey = "user-key"
            ).isConfigured
        )
    }
}
