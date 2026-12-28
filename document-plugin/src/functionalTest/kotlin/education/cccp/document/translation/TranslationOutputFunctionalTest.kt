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
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DOC-I18N-OUTPUT / DOC-OUT-4 — functional proof on real files: the production
 * [ContentTranslationService] runs against real source and target files with
 * the real pivot parser, renderer and [TranslationOutputIntegrity] guard.
 *
 * Two passes with an unchanged source must converge without duplicating a
 * block, without touching the artefact, and without re-sending a TRANSLATED
 * block to the model. A refused block stays PENDING on disk and converges once
 * the model recovers.
 */
class TranslationOutputFunctionalTest {
    @TempDir
    lateinit var tempDir: File

    private val parser = AsciiDocParser()
    private val renderer = AsciiDocRenderer()

    private class CountingService(
        private val refusedPhrase: String?,
        var refuse: Boolean,
    ) : TranslationService {
        var calls = 0
            private set

        private val english =
            mapOf(
                "Titre" to "Title",
                "Introduction" to "Introduction",
                "Conclusion" to "Conclusion",
                "Premier paragraphe sur le site." to "First paragraph on the site.",
                "Dernier paragraphe sur le site." to "Last paragraph on the site.",
            )

        override fun translate(request: TranslationRequest): TranslationResult {
            calls++
            return if (refuse && request.sourceText == refusedPhrase) {
                TranslationResult.Success("I'm sorry, I cannot translate this text.")
            } else {
                TranslationResult.Success(english[request.sourceText] ?: request.sourceText)
            }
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
    fun `two passes on real files are idempotent and never duplicate a block`() {
        val sourceFile = tempDir.resolve("source.adoc").apply { writeText(article) }
        val targetFile = tempDir.resolve("target.adoc")
        val service = CountingService(refusedPhrase = null, refuse = false)
        val runner =
            ContentTranslationService(
                GuardedTranslationService(service),
                parser,
                renderer,
                jbakeRenderer = JbakeNativeRenderer(),
            )

        val firstStatuses =
            runner.translateSingleFileWithBlockDelta(sourceFile, targetFile, emptyMap(), "fr", "en")
        val firstArtefact = targetFile.readText()
        val firstCalls = service.calls

        assertTrue(firstStatuses.isNotEmpty())
        assertTrue(firstStatuses.values.all { it.status == BlockTranslationStatus.TRANSLATED })
        assertEquals(
            parser.parse(sourceFile.readText()).blocks.size,
            parser.parse(firstArtefact).blocks.size,
        )

        val secondStatuses =
            runner.translateSingleFileWithBlockDelta(sourceFile, targetFile, firstStatuses, "fr", "en")

        assertEquals(firstArtefact, targetFile.readText(), "the second pass must not rewrite the artefact")
        assertEquals(firstCalls, service.calls, "no TRANSLATED block may be re-sent to the model")
        assertEquals(firstStatuses.keys, secondStatuses.keys)
        assertTrue(secondStatuses.values.all { it.status == BlockTranslationStatus.TRANSLATED })
    }

    @Test
    fun `a refused block is persisted PENDING and converges on the next pass`() {
        val sourceFile = tempDir.resolve("source.adoc").apply { writeText(article) }
        val targetFile = tempDir.resolve("target.adoc")
        val service = CountingService(refusedPhrase = "Dernier paragraphe sur le site.", refuse = true)
        val runner =
            ContentTranslationService(
                GuardedTranslationService(service),
                parser,
                renderer,
                jbakeRenderer = JbakeNativeRenderer(),
            )

        val firstStatuses =
            runner.translateSingleFileWithBlockDelta(sourceFile, targetFile, emptyMap(), "fr", "en")
        val pendingKey = firstStatuses.entries.first { it.value.status == BlockTranslationStatus.PENDING }.key

        assertTrue(firstStatuses.values.any { it.status == BlockTranslationStatus.TRANSLATED })
        assertTrue(targetFile.readText().contains("Dernier paragraphe sur le site."))
        assertFalse(targetFile.readText().contains("Last paragraph on the site."))

        service.refuse = false
        val secondStatuses =
            runner.translateSingleFileWithBlockDelta(sourceFile, targetFile, firstStatuses, "fr", "en")

        assertEquals(BlockTranslationStatus.TRANSLATED, secondStatuses.getValue(pendingKey).status)
        assertTrue(secondStatuses.values.all { it.status == BlockTranslationStatus.TRANSLATED })
        assertTrue(targetFile.readText().contains("Last paragraph on the site."))
    }

    @Test
    fun `a duplicating renderer is rejected before the artefact is written`() {
        val sourceFile = tempDir.resolve("source.adoc").apply { writeText(article) }
        val targetFile = tempDir.resolve("target.adoc")
        val duplicating =
            object : ArticleRenderer {
                private val delegate = AsciiDocRenderer()

                override fun render(article: PivotArticle): String = delegate.render(article) + "\n" + delegate.renderBlocks(article.blocks)
            }
        val runner =
            ContentTranslationService(
                translationService = FakeTranslationService(" [EN]"),
                parser = parser,
                renderer = duplicating,
                jbakeRenderer = JbakeNativeRenderer(),
            )

        val exception =
            assertFailsWith<TranslationException> {
                runner.translateSingleFileWithBlockDelta(sourceFile, targetFile, emptyMap(), "fr", "en")
            }

        assertTrue(exception.message.orEmpty().contains("duplicated"))
        assertFalse(targetFile.exists(), "the duplicated artefact must not be written")
    }
}
