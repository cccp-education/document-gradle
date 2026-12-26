// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.generation

/**
 * LLM call abstraction for AsciiDoc generation — Clean Architecture.
 *
 * Allows injecting a real model (local Ollama, port 11437-11465) in production
 * and a [FakeDocumentLlmProvider] in tests, with no API key and no network.
 *
 * Mirrors `codebase.koog.llm.LlmProvider` (Queens) — suspend contract `call(prompt)`.
 * koog orchestrates the graph nodes, langchain4j performs the LLM call.
 */
public fun interface DocumentLlmProvider {
    public suspend fun call(prompt: String): String
}
