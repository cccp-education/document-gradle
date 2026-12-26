// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.generation

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DocumentLlmProviderFactoryTest {
    @Test
    fun `fake mode returns the fake provider with its default response`() {
        val provider = DocumentLlmProviderFactory.create("fake")

        assertTrue(provider is FakeDocumentLlmProvider)
        val response = runBlocking { provider.call("ignored") }
        assertEquals(FakeDocumentLlmProvider.DEFAULT_RESPONSE, response)
    }

    @Test
    fun `mode is case-insensitive`() {
        assertTrue(DocumentLlmProviderFactory.create("FAKE") is FakeDocumentLlmProvider)
        assertTrue(DocumentLlmProviderFactory.create("OLLAMA") is OllamaDocumentLlmProvider)
    }

    @Test
    fun `default mode is ollama`() {
        assertTrue(DocumentLlmProviderFactory.create() is OllamaDocumentLlmProvider)
        assertEquals("http://localhost:11437", OllamaDocumentLlmProvider.DEFAULT_BASE_URL)
        assertEquals("gemma4:31b-cloud", OllamaDocumentLlmProvider.DEFAULT_MODEL)
    }

    @Test
    fun `unknown mode fails with an actionable message`() {
        val failure = assertThrows(IllegalArgumentException::class.java) { DocumentLlmProviderFactory.create("unknown") }

        assertTrue(failure.message.orEmpty().contains("Unknown llmMode"))
    }
}
