// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import contracts.i18n.TranslationRequest
import contracts.i18n.TranslationResult
import contracts.i18n.TranslationService
import education.cccp.document.translation.delta.BlockChecksum
import education.cccp.document.translation.delta.BlockChecksumEntry
import education.cccp.document.translation.delta.BlockTranslationStatus
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * DOC-TRANSLATE-RESILIENCE — a block whose LLM call failed must never be frozen
 * as TRANSLATED. The delta preserves a TRANSLATED block whose source hash is
 * unchanged, so promoting a silent French fallback to TRANSLATED makes the
 * failure permanent (the batch reports 0 errors without ever converging).
 */
class TranslationResilienceTest {
    private val parser = AsciiDocParser()
    private val renderer = AsciiDocRenderer()

    @TempDir
    lateinit var tempDir: File

    private fun sourceArticle(): String =
        """= Intro

== Heading One

First paragraph.

== Heading Two

Second paragraph.
"""

    @Test
    fun `a block whose LLM call fails is stored PENDING not TRANSLATED`() {
        val service = FlakyTranslationService { it == "Second paragraph." }
        val contentService = ContentTranslationService(service, parser, renderer, jbakeRenderer = JbakeNativeRenderer())
        val sourceFile = tempDir.resolve("source.adoc").apply { writeText(sourceArticle()) }
        val targetFile = tempDir.resolve("target.adoc")

        val checksums =
            contentService.translateSingleFileWithBlockDelta(
                sourceFile,
                targetFile,
                emptyMap(),
                "fr",
                "en",
            )

        // index 1 = first paragraph (translated), index 3 = second paragraph (failed)
        assertEquals(BlockTranslationStatus.TRANSLATED, checksums.getValue("1").status)
        assertEquals(BlockTranslationStatus.PENDING, checksums.getValue("3").status)
        // the silent fallback is still emitted (the rendered article stays complete)
        assertTrue(targetFile.readText().contains("Second paragraph."))
    }

    @Test
    fun `a fully successful translation stores every block TRANSLATED`() {
        val service = FlakyTranslationService { false }
        val contentService = ContentTranslationService(service, parser, renderer, jbakeRenderer = JbakeNativeRenderer())
        val sourceFile = tempDir.resolve("source.adoc").apply { writeText(sourceArticle()) }
        val targetFile = tempDir.resolve("target.adoc")

        val checksums =
            contentService.translateSingleFileWithBlockDelta(
                sourceFile,
                targetFile,
                emptyMap(),
                "fr",
                "en",
            )

        assertTrue(checksums.values.all { it.status == BlockTranslationStatus.TRANSLATED })
        assertTrue(targetFile.readText().contains("Second paragraph. [EN]"))
    }

    @Test
    fun `a PENDING block is re-attempted on the next run and converges`() {
        val failing = FlakyTranslationService { it == "Second paragraph." }
        val firstService = ContentTranslationService(failing, parser, renderer, jbakeRenderer = JbakeNativeRenderer())
        val sourceFile = tempDir.resolve("source.adoc").apply { writeText(sourceArticle()) }
        val targetFile = tempDir.resolve("target.adoc")

        val firstRun =
            firstService.translateSingleFileWithBlockDelta(
                sourceFile,
                targetFile,
                emptyMap(),
                "fr",
                "en",
            )
        assertEquals(BlockTranslationStatus.PENDING, firstRun.getValue("3").status)

        // The pool recovered: same source, same hashes.
        val recovered =
            ContentTranslationService(
                FlakyTranslationService { false },
                parser,
                renderer,
                jbakeRenderer = JbakeNativeRenderer(),
            )
        val secondRun =
            recovered.translateSingleFileWithBlockDelta(
                sourceFile,
                targetFile,
                firstRun,
                "fr",
                "en",
            )

        assertEquals(BlockTranslationStatus.TRANSLATED, secondRun.getValue("3").status)
        assertTrue(targetFile.readText().contains("Second paragraph. [EN]"))
    }

    @Test
    fun `translateArticleWithDelta marks the failing block index PENDING`() {
        val sourceArticle = parser.parse(sourceArticle())
        val previousTranslated = parser.parse(sourceArticle())
        val currentHashes = BlockChecksum.computeForBlocks(sourceArticle.blocks)
        val previousEntries =
            currentHashes.mapValues {
                BlockChecksumEntry(it.value, BlockTranslationStatus.TRANSLATED)
            }
        // force index 1 (first paragraph) to be re-translated
        val previous = previousEntries.toMutableMap()
        previous["1"] = BlockChecksumEntry("different", BlockTranslationStatus.TRANSLATED)
        val delta =
            education.cccp.document.translation.delta.BlockDelta
                .compute(previous, currentHashes)

        val failing = FlakyTranslationService { it == "First paragraph." }
        val translator = DocumentTranslator(failing)
        val outcome =
            translator.translateArticleWithDeltaOutcome(sourceArticle, previousTranslated, delta, "fr", "en")

        assertTrue("1" in outcome.trace.translationFailures)
    }

    @Test
    fun `resolveStatuses promotes every non-failed block to TRANSLATED`() {
        val hashes = mapOf("0" to "h0", "1" to "h1", "2" to "h2")
        val statuses = BlockChecksum.resolveStatuses(hashes, setOf("1"))

        assertEquals(BlockTranslationStatus.TRANSLATED, statuses.getValue("0").status)
        assertEquals(BlockTranslationStatus.PENDING, statuses.getValue("1").status)
        assertEquals(BlockTranslationStatus.TRANSLATED, statuses.getValue("2").status)
        assertEquals("h1", statuses.getValue("1").hash)
    }

    @Test
    fun `resolveStatuses with no failures is all TRANSLATED`() {
        val hashes = mapOf("0" to "h0", "1" to "h1")
        val statuses = BlockChecksum.resolveStatuses(hashes, emptySet())
        assertTrue(statuses.values.all { it.status == BlockTranslationStatus.TRANSLATED })
    }

    @Test
    fun `a full rebuild writes a preserved source block and stores it PENDING`() {
        val source =
            """= Titre

== Introduction

Premier paragraphe sur le site.

== Conclusion

Dernier paragraphe sur le site.
"""
        val sourceFile = tempDir.resolve("source.adoc").apply { writeText(source) }
        val targetFile = tempDir.resolve("target.adoc")
        val service = EchoOneBlockService("Premier paragraphe sur le site.")
        val contentService = ContentTranslationService(service, parser, renderer, jbakeRenderer = JbakeNativeRenderer())

        val checksums =
            contentService.translateSingleFileWithBlockDelta(
                sourceFile,
                targetFile,
                emptyMap(),
                "fr",
                "de",
            )

        assertTrue(targetFile.exists(), "a partial rebuild must write the article")
        assertTrue(targetFile.readText().contains("Premier paragraphe sur le site."))
        assertTrue(targetFile.readText().contains("Dernier paragraphe sur le site. [AR]"))
        // index 1 = preserved paragraph, index 3 = translated paragraph
        assertEquals(BlockTranslationStatus.PENDING, checksums.getValue("1").status)
        assertEquals(BlockTranslationStatus.TRANSLATED, checksums.getValue("3").status)
    }

    @Test
    fun `a delta translation that returns the source is rejected and the variant preserved`() {
        val source =
            """= Titre

== Introduction

Premier paragraphe sur le site.

== Conclusion

Dernier paragraphe sur le site.
"""
        val previousVariant =
            """= Titre [AR]

== Introduction [AR]

Premier paragraphe sur le site. [AR]

== Conclusion [AR]

Dernier paragraphe sur le site. [AR]
"""
        val sourceFile = tempDir.resolve("source.adoc").apply { writeText(source) }
        val targetFile = tempDir.resolve("target.adoc").apply { writeText(previousVariant) }
        val sourceArticle = parser.parse(source)
        val currentHashes = BlockChecksum.computeForBlocks(sourceArticle.blocks)
        val previous =
            currentHashes
                .mapValues { BlockChecksumEntry(it.value, BlockTranslationStatus.TRANSLATED) }
                .toMutableMap()
        previous["1"] = BlockChecksumEntry("stale", BlockTranslationStatus.TRANSLATED)
        val service = EchoOneBlockService("Premier paragraphe sur le site.")
        val contentService = ContentTranslationService(service, parser, renderer, jbakeRenderer = JbakeNativeRenderer())

        val exception =
            assertFailsWith<TranslationException> {
                contentService.translateSingleFileWithBlockDelta(
                    sourceFile,
                    targetFile,
                    previous,
                    "fr",
                    "de",
                )
            }

        assertTrue(exception.message.orEmpty().contains("returned the source text unchanged"))
        assertEquals(previousVariant, targetFile.readText(), "the validated variant must not be overwritten")
    }

    @Test
    fun `a PENDING block reopened for a refusal is written as source PENDING instead of preserving the refusal`() {
        // S-105 — `reopenRefusals` evicts the block store of a variant that shows
        // an LLM refusal. If the provider then returns the source unchanged, the
        // strict delta guard preserved the *old refusal* forever. A block that is
        // explicitly PENDING is not validated content: the source may replace the
        // refusal and the block stays PENDING for the next retry.
        val source =
            """= Titre

== Introduction

Premier paragraphe sur le site.

== Conclusion

Dernier paragraphe sur le site.
"""
        val previousVariant =
            """= Titre

== Introduction

Aucun texte source fourni.

== Conclusion

Dernier paragraphe sur le site. [AR]
"""
        val sourceFile = tempDir.resolve("source.adoc").apply { writeText(source) }
        val targetFile = tempDir.resolve("target.adoc").apply { writeText(previousVariant) }
        val sourceArticle = parser.parse(source)
        val currentHashes = BlockChecksum.computeForBlocks(sourceArticle.blocks)
        val previous =
            currentHashes
                .mapValues { BlockChecksumEntry(it.value, BlockTranslationStatus.TRANSLATED) }
                .toMutableMap()
        previous["1"] = BlockChecksumEntry("stale", BlockTranslationStatus.PENDING)
        val contentService =
            ContentTranslationService(
                EchoOneBlockService("Premier paragraphe sur le site."),
                parser,
                renderer,
                jbakeRenderer = JbakeNativeRenderer(),
            )

        val statuses =
            contentService.translateSingleFileWithBlockDelta(
                sourceFile,
                targetFile,
                previous,
                "fr",
                "de",
            )

        assertTrue(targetFile.readText().contains("Premier paragraphe sur le site."))
        assertTrue(!targetFile.readText().contains("Aucun texte source fourni."), "the refusal must be replaced")
        assertEquals(BlockTranslationStatus.PENDING, statuses.getValue("1").status)
        assertEquals(BlockTranslationStatus.TRANSLATED, statuses.getValue("3").status)
    }

    @Test
    fun `a preserved source-identical block no longer blocks a reopened refusal translation`() {
        // S-105 follow-up — an old partial translation may keep a source-identical
        // (French) block that the delta *preserves*. The strict guard used to flag
        // it and reject the whole file, so a reopened refusal in another block was
        // never written. A preserved block is unchanged by this run; only a
        // re-translated block that echoes the source is a real content loss.
        val source =
            """= Titre

== Introduction

Premier paragraphe sur le site.

== Conclusion

Dernier paragraphe sur le site.
"""
        val previousVariant =
            """= Titre

== Introduction

Premier paragraphe sur le site.

== Conclusion

Dernier paragraphe sur le site. [AR]
"""
        val sourceFile = tempDir.resolve("source.adoc").apply { writeText(source) }
        val targetFile = tempDir.resolve("target.adoc").apply { writeText(previousVariant) }
        val sourceArticle = parser.parse(source)
        val currentHashes = BlockChecksum.computeForBlocks(sourceArticle.blocks)
        val previous =
            currentHashes
                .mapValues { BlockChecksumEntry(it.value, BlockTranslationStatus.TRANSLATED) }
                .toMutableMap()
        previous["3"] = BlockChecksumEntry("stale", BlockTranslationStatus.PENDING)
        val contentService =
            ContentTranslationService(
                EchoOneBlockService(""),
                parser,
                renderer,
                jbakeRenderer = JbakeNativeRenderer(),
            )

        val statuses =
            contentService.translateSingleFileWithBlockDelta(
                sourceFile,
                targetFile,
                previous,
                "fr",
                "de",
            )

        assertTrue(targetFile.readText().contains("Dernier paragraphe sur le site. [AR]"))
        assertEquals(BlockTranslationStatus.PENDING, statuses.getValue("1").status)
        assertEquals(BlockTranslationStatus.TRANSLATED, statuses.getValue("3").status)
    }

    private class EchoOneBlockService(
        private val echo: String,
    ) : TranslationService {
        override fun translate(request: TranslationRequest): TranslationResult =
            if (request.sourceText == echo) {
                TranslationResult.Success(request.sourceText)
            } else {
                TranslationResult.Success("${request.sourceText} [AR]")
            }
    }

    private class FlakyTranslationService(
        private val failFor: (String) -> Boolean,
    ) : TranslationService {
        override fun translate(request: TranslationRequest): TranslationResult =
            if (failFor(request.sourceText)) {
                TranslationResult.Failure("LLM quota exceeded")
            } else {
                TranslationResult.Success("${request.sourceText} [EN]")
            }
    }
}
