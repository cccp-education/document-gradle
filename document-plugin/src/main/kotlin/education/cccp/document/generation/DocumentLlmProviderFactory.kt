// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.generation

/**
 * [DocumentLlmProvider] factory — selects the provider from the configured mode.
 *
 * Modes:
 * - "ollama" (default, production): [OllamaDocumentLlmProvider] (langchain4j, local network).
 * - "fake" (tests, no network): [FakeDocumentLlmProvider] (predefined response).
 *
 * Lets functional tests (GradleTestKit) invoke `generateDocument` with the
 * fake LLM without an API key or a running Ollama.
 */
public object DocumentLlmProviderFactory {
    public fun create(mode: String = "ollama"): DocumentLlmProvider =
        when (mode.lowercase()) {
            "fake" -> FakeDocumentLlmProvider()
            "ollama" -> OllamaDocumentLlmProvider()
            else -> throw IllegalArgumentException("Unknown llmMode: '$mode' — expected 'ollama' or 'fake'")
        }
}
