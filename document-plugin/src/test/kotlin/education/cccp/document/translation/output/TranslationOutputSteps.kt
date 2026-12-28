// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.output

import contracts.i18n.TranslationRequest
import contracts.i18n.TranslationResult
import contracts.i18n.TranslationService
import education.cccp.document.translation.ArticleRenderer
import education.cccp.document.translation.AsciiDocParser
import education.cccp.document.translation.AsciiDocRenderer
import education.cccp.document.translation.ContentTranslationService
import education.cccp.document.translation.GuardedTranslationService
import education.cccp.document.translation.JbakeNativeRenderer
import education.cccp.document.translation.PivotArticle
import education.cccp.document.translation.PivotBlock
import education.cccp.document.translation.PivotInline
import education.cccp.document.translation.TextTranslatableClassifier
import education.cccp.document.translation.TranslationException
import education.cccp.document.translation.delta.BlockChecksumEntry
import education.cccp.document.translation.delta.BlockTranslationStatus
import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import java.io.File
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DOC-I18N-OUTPUT / DOC-OUT-4 — the `@translation-output` BDD contract:
 * classifier, block deduplication and real block status (PENDING vs
 * TRANSLATED). Deterministic fakes only: no LLM, no network, no Gradle.
 *
 * Step wording is prefixed with "output" so it stays unique in the
 * `education.cccp.document.translation.output` glue (anti-collision rule S-088).
 */
class TranslationOutputSteps {
    private val parser = AsciiDocParser()
    private val renderer = AsciiDocRenderer()

    private var block: String = ""
    private var tempDir: File = Files.createTempDirectory("doc-output").toFile()
    private var sourceFile: File = tempDir.resolve("source.adoc")
    private var targetFile: File = tempDir.resolve("target.adoc")
    private var statuses: Map<String, BlockChecksumEntry> = emptyMap()
    private var firstArtefact: String = ""
    private var refusedPhrase: String? = null
    private var alwaysSafe: Boolean = false
    private var duplicateRenderer: Boolean = false

    private val article =
        """= Titre

== Introduction

Premier paragraphe sur le site.

== Conclusion

Dernier paragraphe sur le site.
"""

    private inner class ScriptedOutputService : TranslationService {
        var failPhrase: String? = refusedPhrase
        var safe: Boolean = alwaysSafe

        override fun translate(request: TranslationRequest): TranslationResult =
            when {
                failPhrase != null && request.sourceText == failPhrase ->
                    TranslationResult.Success("I'm sorry, I cannot translate this text.")
                safe ->
                    TranslationResult.Success(
                        ENGLISH[request.sourceText] ?: request.sourceText,
                    )
                else -> TranslationResult.Success(ENGLISH[request.sourceText] ?: request.sourceText)
            }
    }

    private companion object {
        val ENGLISH =
            mapOf(
                "Titre" to "Title",
                "Introduction" to "Introduction",
                "Conclusion" to "Conclusion",
                "Premier paragraphe sur le site." to "First paragraph on the site.",
                "Dernier paragraphe sur le site." to "Last paragraph on the site.",
            )
    }

    private class DuplicatingRenderer : ArticleRenderer {
        private val delegate = AsciiDocRenderer()

        override fun render(article: PivotArticle): String = delegate.render(article) + "\n" + delegate.renderBlocks(article.blocks)
    }

    private fun freshFixture(): File {
        tempDir = Files.createTempDirectory("doc-output").toFile()
        sourceFile = tempDir.resolve("source.adoc")
        targetFile = tempDir.resolve("target.adoc")
        statuses = emptyMap()
        firstArtefact = ""
        refusedPhrase = null
        alwaysSafe = false
        duplicateRenderer = false
        return tempDir
    }

    @Given("a translation output block {string}")
    fun aTranslationOutputBlock(value: String) {
        block = value
    }

    @When("the output classifier classifies the block")
    fun theOutputClassifierClassifiesTheBlock() {
        // The classification is a pure function: nothing to prepare.
    }

    @Then("the output block is not translatable")
    fun theOutputBlockIsNotTranslatable() {
        assertFalse(TextTranslatableClassifier.isTranslatable(block), block)
    }

    @Then("the output block is translatable")
    fun theOutputBlockIsTranslatable() {
        assertTrue(TextTranslatableClassifier.isTranslatable(block), block)
    }

    @Given("an output article with two paragraphs")
    fun anOutputArticleWithTwoParagraphs() {
        freshFixture()
        sourceFile.writeText(article)
        duplicateRenderer = true
    }

    @Given("a renderer that emits the article twice")
    fun aRendererThatEmitsTheArticleTwice() {
        duplicateRenderer = true
    }

    @Given("an output source article with two paragraphs")
    fun anOutputSourceArticleWithTwoParagraphs() {
        freshFixture()
        sourceFile.writeText(article)
    }

    @Given("an output source article whose conclusion paragraph is refused by the model")
    fun anOutputSourceArticleWithRefusedConclusion() {
        freshFixture()
        sourceFile.writeText(article)
        refusedPhrase = "Dernier paragraphe sur le site."
    }

    @Given("an output source article whose model always translates safely")
    fun anOutputSourceArticleWithSafeModel() {
        freshFixture()
        sourceFile.writeText(article)
        alwaysSafe = true
    }

    @When("the output translation writes the article")
    fun theOutputTranslationWritesTheArticle() {
        val rendererToUse: ArticleRenderer = if (duplicateRenderer) DuplicatingRenderer() else renderer
        val service =
            ContentTranslationService(
                translationService = ScriptedOutputService().apply { safe = true },
                parser = parser,
                renderer = rendererToUse,
                jbakeRenderer = JbakeNativeRenderer(),
            )
        val exception =
            assertFailsWith<TranslationException> {
                service.translateSingleFileWithBlockDelta(sourceFile, targetFile, emptyMap(), "fr", "en")
            }
        assertTrue(exception.message.orEmpty().contains("duplicated"), exception.message.orEmpty())
    }

    @When("the output translation runs")
    fun theOutputTranslationRuns() {
        val service =
            ContentTranslationService(
                translationService = GuardedTranslationService(ScriptedOutputService()),
                parser = parser,
                renderer = renderer,
                jbakeRenderer = JbakeNativeRenderer(),
            )
        statuses =
            service.translateSingleFileWithBlockDelta(
                sourceFile = sourceFile,
                targetFile = targetFile,
                previousBlockChecksums = statuses,
                sourceLanguage = "fr",
                targetLanguage = "en",
            )
        if (firstArtefact.isEmpty() && targetFile.isFile) firstArtefact = targetFile.readText()
    }

    @When("the output delta translation runs")
    fun theOutputDeltaTranslationRuns() {
        theOutputTranslationRuns()
    }

    @When("the output translation runs a second time with the same delta")
    fun theOutputTranslationRunsASecondTime() {
        theOutputTranslationRuns()
    }

    @Then("the output translation is rejected as duplicated")
    fun theOutputTranslationIsRejectedAsDuplicated() {
        // Asserted inside the write step before any artefact exists.
        assertFalse(targetFile.exists(), "the duplicated artefact must not be written")
    }

    @Then("the output target file does not exist")
    fun theOutputTargetFileDoesNotExist() {
        assertFalse(targetFile.exists())
    }

    @Then("the output artefact is byte-identical")
    fun theOutputArtefactIsByteIdentical() {
        assertEquals(firstArtefact, targetFile.readText(), "the second pass must not rewrite the artefact")
    }

    @Then("the output block count equals the source block count")
    fun theOutputBlockCountEqualsTheSourceBlockCount() {
        val sourceBlocks = parser.parse(sourceFile.readText()).blocks
        val targetBlocks = parser.parse(targetFile.readText()).blocks
        assertEquals(sourceBlocks.size, targetBlocks.size)
    }

    @Then("the output block of the conclusion paragraph is pending")
    fun theOutputConclusionBlockIsPending() {
        val key = indexOfBlockContaining("Dernier paragraphe sur le site.")
        assertEquals(BlockTranslationStatus.PENDING, statuses.getValue(key).status)
    }

    @Then("the output block of the introduction paragraph is translated")
    fun theOutputIntroductionBlockIsTranslated() {
        val key = indexOfBlockContaining("Premier paragraphe sur le site.")
        assertEquals(BlockTranslationStatus.TRANSLATED, statuses.getValue(key).status)
    }

    @Then("the output target still contains the refused source paragraph")
    fun theOutputTargetStillContainsTheRefusedSourceParagraph() {
        assertTrue(targetFile.readText().contains("Dernier paragraphe sur le site."))
    }

    @Then("every output block is translated")
    fun everyOutputBlockIsTranslated() {
        assertTrue(statuses.isNotEmpty())
        assertTrue(statuses.values.all { it.status == BlockTranslationStatus.TRANSLATED })
        assertTrue(targetFile.readText().contains("First paragraph on the site."))
    }

    private fun indexOfBlockContaining(phrase: String): String {
        val parsed = parser.parse(sourceFile.readText())
        parsed.blocks.forEachIndexed { index, pivotBlock ->
            if (blockContains(pivotBlock, phrase)) return index.toString()
        }
        error("No top-level block contains '$phrase'")
    }

    private fun blockContains(
        pivotBlock: PivotBlock,
        phrase: String,
    ): Boolean =
        when (pivotBlock) {
            is PivotBlock.Heading -> pivotBlock.text == phrase
            is PivotBlock.Paragraph -> inlinesContain(pivotBlock.inline, phrase)
            is PivotBlock.ListBlock -> pivotBlock.items.any { inlinesContain(it, phrase) }
            is PivotBlock.Table -> (pivotBlock.header + pivotBlock.rows.flatten()).any { inlinesContain(it, phrase) }
            is PivotBlock.DescriptionList ->
                pivotBlock.items.any { inlinesContain(it.term, phrase) || inlinesContain(it.definition, phrase) }
            is PivotBlock.Admonition -> pivotBlock.blocks.any { blockContains(it, phrase) }
            is PivotBlock.Source -> false
            is PivotBlock.BlockMacro -> false
            PivotBlock.Hr -> false
        }

    private fun inlinesContain(
        inlines: List<PivotInline>,
        phrase: String,
    ): Boolean =
        inlines.any { inline ->
            when (inline) {
                is PivotInline.Text -> inline.text == phrase
                is PivotInline.Bold -> inline.text == phrase
                is PivotInline.Link -> inline.label == phrase
                is PivotInline.Code -> false
                PivotInline.LineBreak -> false
            }
        }
}
