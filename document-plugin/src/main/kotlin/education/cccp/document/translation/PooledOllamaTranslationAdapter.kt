// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import codebase.i18n.TranslationSafetyWrapper
import contracts.i18n.TranslationRequest
import contracts.i18n.TranslationResult
import contracts.i18n.TranslationService
import dev.langchain4j.model.ollama.OllamaChatModel
import education.cccp.document.rag.DocKnowledgeBase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import java.time.Duration
import java.util.concurrent.atomic.AtomicInteger

public class PooledOllamaTranslationAdapter(
    internal val baseUrls: List<String>,
    internal val model: String = DEFAULT_MODEL,
    internal val timeout: Duration = Duration.ofMinutes(5),
    internal val docKnowledgeBase: DocKnowledgeBase = DocKnowledgeBase.forAsciiDoc(),
) : TranslationService {
    private val log = LoggerFactory.getLogger(PooledOllamaTranslationAdapter::class.java)
    private val index = AtomicInteger(0)

    private val chatModels by lazy {
        log.info("[PooledOllamaTranslationAdapter] Creating {} OllamaChatModel(s) for model={}", baseUrls.size, model)
        baseUrls.map { baseUrl ->
            OllamaChatModel
                .builder()
                .baseUrl(baseUrl)
                .modelName(model)
                .timeout(timeout)
                .build()
        }
    }

    override fun translate(request: TranslationRequest): TranslationResult {
        val prompt = buildPrompt(request)
        val startIdx = index.getAndIncrement() % chatModels.size
        var lastError: Exception? = null

        for (offset in 0 until chatModels.size) {
            val idx = (startIdx + offset) % chatModels.size
            val chatModel = chatModels[idx]
            val baseUrl = baseUrls[idx]
            try {
                val raw =
                    kotlinx.coroutines.runBlocking {
                        withContext(Dispatchers.IO) { chatModel.chat(prompt) }
                    }
                val cleaned = raw.trim().trim('"', '\u00AB', '\u00BB', '`', '\n')
                if (cleaned.isBlank() || isRefusalOrMetaResponse(cleaned)) {
                    val reason = if (cleaned.isBlank()) "Blank response" else "Refusal/meta response"
                    log.warn("[PooledOllamaTranslationAdapter] {} returned {}, trying next", baseUrl, reason)
                    lastError = RuntimeException("$reason from $baseUrl")
                    continue
                }
                val guarded = TranslationSafetyWrapper.guard(request, cleaned)
                if (guarded !is TranslationResult.Success) {
                    val rejected = (guarded as TranslationResult.Failure).reason
                    log.warn("[PooledOllamaTranslationAdapter] {} rejected by safety gate: {}", baseUrl, rejected)
                    lastError = RuntimeException(rejected)
                    continue
                }
                return guarded
            } catch (e: Exception) {
                log.warn("[PooledOllamaTranslationAdapter] {} failed: {}, trying next", baseUrl, e.message)
                lastError = e
            }
        }
        val reason = lastError?.message ?: "All ${chatModels.size} endpoints failed"
        log.error("[PooledOllamaTranslationAdapter] All endpoints exhausted: {}", reason)
        return TranslationResult.Failure(reason)
    }

    internal fun isRefusalOrMetaResponse(text: String): Boolean {
        val lower = text.lowercase()
        val patterns =
            listOf(
                "please provide the text",
                "please provide the source text",
                "please provide more text",
                "please share the text",
                "please send me the text",
                "please paste the text",
                "please give me the text",
                "please provide the content",
                "the text you would like me to translate",
                "text you want me to translate",
                "text you wish to translate",
                "please provide a text",
                "i would be happy to translate",
                "i'd be happy to translate",
                "here is the translation",
                "the translation is",
                "translate the following text",
                "please provide the french text",
                "you haven't provided any text",
                "no text was provided",
                "no source text",
                "it looks like you didn't provide",
                "looks like you didn't provide",
                "as an ai language model",
                "i am an ai language model",
                "i'm an ai language model",
                "cannot translate",
                "can't translate",
            )
        return patterns.any { lower.contains(it) }
    }

    internal fun buildPrompt(request: TranslationRequest): String {
        val docContext = docKnowledgeBase.queryContext(request.sourceText)
        val docSection =
            if (docContext.isNotBlank()) {
                """AsciiDoc syntax rules (this is AsciiDoc, NOT Markdown):
$docContext

"""
            } else {
                ""
            }

        return """${docSection}Translate from ${request.sourceLanguage} to ${request.targetLanguage}.
Preserve ALL backtick code spans (`...`) exactly as-is — never modify backtick content, spacing, or position.
Preserve ALL placeholders of the form __PLT<number>__ exactly as-is — they stand for protected code terms.
Translate every word, including parentheticals, labels after a colon, and note bodies; never leave a word in the source language.
This text may be a fragment of a larger sentence — translate the fragment without requesting more context.
Output ONLY the translated text with zero explanation, commentary, introduction, or options.

${request.sourceText}"""
    }

    public companion object {
        public const val DEFAULT_MODEL: String = "gemma4:31b-cloud"
        public val DEFAULT_PORT_RANGE: IntRange = 11437..11465

        public fun create(
            portRange: IntRange = DEFAULT_PORT_RANGE,
            model: String = DEFAULT_MODEL,
            timeout: Duration = Duration.ofMinutes(5),
        ): PooledOllamaTranslationAdapter {
            val urls = portRange.map { port -> "http://localhost:$port" }
            return PooledOllamaTranslationAdapter(urls, model, timeout)
        }
    }
}
