// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import contracts.i18n.TranslationRequest
import contracts.i18n.TranslationResult
import contracts.i18n.TranslationService
import education.cccp.document.translation.delta.BlockTranslationStatus
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * DOC-OUT-3 / CB-I18N-SAFETY — a safety-rejected LLM response (refusal, source
 * language residue, lost placeholder, truncation, PreserveRule violation) is a
 * failure: the owning block is stored `PENDING`, never a fake `TRANSLATED`.
 */
class TranslationSafetyTest {
    private val parser = AsciiDocParser()
    private val renderer = AsciiDocRenderer()

    @TempDir
    lateinit var tempDir: File

    private class FixedResponseService(
        private val response: String,
    ) : TranslationService {
        override fun translate(request: TranslationRequest): TranslationResult = TranslationResult.Success(response)
    }

    private class RefuseOneBlockService(
        private val refused: String,
    ) : TranslationService {
        override fun translate(request: TranslationRequest): TranslationResult =
            if (request.sourceText == refused) {
                TranslationResult.Success("I'm sorry, I cannot translate this text.")
            } else {
                TranslationResult.Success("Translated text")
            }
    }

    private val article =
        """= Titre

== Introduction

Premier paragraphe sur le site.

== Conclusion

Dernier paragraphe sur le site.
"""

    @Test
    fun `a refusal response marks the top-level block failed`() {
        val outcome =
            DocumentTranslator(GuardedTranslationService(FixedResponseService("I'm sorry, I cannot translate this text.")))
                .translateOutcome(article, "fr", "en")

        assertTrue(outcome.trace.translationFailures.isNotEmpty())
    }

    @Test
    fun `a source-language residue marks the top-level block failed`() {
        val outcome =
            DocumentTranslator(GuardedTranslationService(FixedResponseService("Le chat est dans la maison")))
                .translateOutcome("= Titre\n\nLe chat dort dans la maison.", "fr", "en")

        assertTrue(outcome.trace.translationFailures.isNotEmpty())
    }

    @Test
    fun `a lost placeholder marks the top-level block failed`() {
        val outcome =
            DocumentTranslator(GuardedTranslationService(FixedResponseService("Value here.")))
                .translateOutcome("= Titre\n\nValeur __PLT0__ ici.", "fr", "en")

        assertTrue(outcome.trace.translationFailures.isNotEmpty())
    }

    @Test
    fun `a truncated response marks the top-level block failed`() {
        val longParagraph = "Le chat dort paisiblement dans la maison pendant que le soleil se couche."
        val outcome =
            DocumentTranslator(GuardedTranslationService(FixedResponseService("Hello")))
                .translateOutcome("= Titre\n\n$longParagraph", "fr", "en")

        assertTrue(outcome.trace.translationFailures.isNotEmpty())
    }

    @Test
    fun `a preserve rule violation is rejected by the guarded service`() {
        val request = TranslationRequest("Voir toc::[] ici.", "fr", "en")

        val result = GuardedTranslationService(FixedResponseService("See tik::[] here.")).translate(request)

        assertTrue(result is TranslationResult.Failure)
        assertTrue(result.reason.contains("preserve-rule-violation"))
    }

    @Test
    fun `a safe translation reports no failure`() {
        val outcome =
            DocumentTranslator(GuardedTranslationService(FixedResponseService("The cat sleeps in the house.")))
                .translateOutcome("= Titre\n\nLe chat dort dans la maison.", "fr", "en")

        assertTrue(outcome.trace.translationFailures.isEmpty())
        assertTrue(outcome.content.contains("The cat sleeps in the house."))
    }

    @Test
    fun `guarded service maps safe output to success and rejected output to failure`() {
        val request = TranslationRequest("Bonjour le monde", "fr", "en")

        val safe = GuardedTranslationService(FixedResponseService("Hello world")).translate(request)
        assertTrue(safe is TranslationResult.Success)

        val rejected =
            GuardedTranslationService(FixedResponseService("I'm sorry, I cannot translate this text.")).translate(request)
        assertTrue(rejected is TranslationResult.Failure)
    }

    @Test
    fun `a refused block is stored PENDING in the delta statuses, never TRANSLATED`() {
        val sourceFile = tempDir.resolve("source.adoc").apply { writeText(article) }
        val targetFile = tempDir.resolve("target.adoc")
        val contentService =
            ContentTranslationService(
                GuardedTranslationService(RefuseOneBlockService("Dernier paragraphe sur le site.")),
                parser,
                renderer,
                jbakeRenderer = JbakeNativeRenderer(),
            )

        val checksums =
            contentService.translateSingleFileWithBlockDelta(
                sourceFile,
                targetFile,
                emptyMap(),
                "fr",
                "en",
            )

        // index 1 = preserved paragraph (translated), index 3 = refused paragraph (PENDING)
        assertEquals(BlockTranslationStatus.TRANSLATED, checksums.getValue("1").status)
        assertEquals(BlockTranslationStatus.PENDING, checksums.getValue("3").status)
        assertTrue(targetFile.readText().contains("Dernier paragraphe sur le site."))
    }
}
