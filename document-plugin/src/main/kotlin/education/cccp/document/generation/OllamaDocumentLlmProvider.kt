// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.generation

import dev.langchain4j.model.ollama.OllamaChatModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import java.time.Duration

/**
 * Ollama LLM provider for production AsciiDoc generation (DOC-2).
 *
 * Uses langchain4j (OllamaChatModel) for LLM execution — koog orchestrates.
 *
 * ABSOLUTE RULE: no API key, no plaintext SSH token.
 * Ollama runs locally (Docker), port 11437-11465 (rotation, AGENTS.adoc).
 * Auth is handled by the container itself (SSH key mounted as a volume).
 *
 * Allowed models: gpt-oss:120b-cloud, gemma4:31b-cloud (AGENTS.adoc).
 * Default port: 11437 (first port of the available range).
 *
 * Override environment variables:
 * - OLLAMA_BASE_URL: Ollama base URL (default http://localhost:11437)
 * - OLLAMA_MODEL: model name (default gemma4:31b-cloud)
 */
public class OllamaDocumentLlmProvider(
    private val baseUrl: String = System.getenv("OLLAMA_BASE_URL") ?: DEFAULT_BASE_URL,
    private val model: String = System.getenv("OLLAMA_MODEL") ?: DEFAULT_MODEL,
    private val timeout: Duration = Duration.ofMinutes(5),
) : DocumentLlmProvider {
    private val log = LoggerFactory.getLogger(OllamaDocumentLlmProvider::class.java)

    private val chatModel by lazy {
        log.info("[OllamaDocumentLlmProvider] Creating OllamaChatModel: baseUrl={}, model={}", baseUrl, model)
        OllamaChatModel
            .builder()
            .baseUrl(baseUrl)
            .modelName(model)
            .timeout(timeout)
            .build()
    }

    override suspend fun call(prompt: String): String {
        log.info("[OllamaDocumentLlmProvider] Calling Ollama: model={}, promptLength={}", model, prompt.length)
        val response = withContext(Dispatchers.IO) { chatModel.chat(prompt) }
        log.info("[OllamaDocumentLlmProvider] Ollama response received: length={}", response.length)
        return response
    }

    public companion object {
        public const val DEFAULT_BASE_URL: String = "http://localhost:11437"
        public const val DEFAULT_MODEL: String = "gemma4:31b-cloud"
    }
}
