// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

/**
 * DOC-SOURCE-FALLBACK follow-up — non-Latin target generalization: a multi-word
 * Latin fragment with no target-script character is a fallback, even when it is
 * not byte-identical to the source. No LLM, no network.
 */
class TranslationSourceFallbackNonLatinTest {
    private val parser = AsciiDocParser()

    private fun guard(
        source: String,
        rendered: String,
        sourceLanguage: String,
        targetLanguage: String,
    ) {
        TranslationSourceFallbackGuard.requireNoSourceFallback(
            sourceArticle = parser.parse(source),
            renderedContent = rendered,
            sourceLanguage = sourceLanguage,
            targetLanguage = targetLanguage,
            articleLabel = "fixture.adoc",
            parser = parser,
        )
    }

    @Test
    fun `an english multi-word echo for an arabic target is rejected`() {
        val source = "= Title\n\nA paragraph in English text.\n"
        val rendered = "= Title\n\nA slightly different English paragraph here.\n"

        assertThatThrownBy {
            guard(source, rendered, "en", "ar")
        }.isInstanceOf(TranslationException::class.java)
            .hasMessageContaining("returned the source text unchanged")
    }

    @Test
    fun `an arabic translation is accepted`() {
        val source = "= Title\n\nA paragraph in English text.\n"
        val rendered = "= عنوان\n\nفقرة مترجمة إلى العربية.\n"

        assertThatCode {
            guard(source, rendered, "en", "ar")
        }.doesNotThrowAnyException()
    }

    @Test
    fun `a single latin brand heading is not a fallback`() {
        val source = "= OpenCode\n"

        assertThatCode {
            guard(source, source, "en", "ar")
        }.doesNotThrowAnyException()
    }

    @Test
    fun `a latin target never uses the script check`() {
        val source = "= Title\n\nA paragraph in English text.\n"

        assertThatCode {
            guard(source, source, "en", "de")
        }.doesNotThrowAnyException()
    }

    @Test
    fun `latin frontmatter for an arabic target is rejected`() {
        val source = "= Hello world\n\nUnrelated body here.\n"
        val rendered = "= Hello world\n\nفقرة عربية.\n"

        assertThatThrownBy {
            guard(source, rendered, "en", "ar")
        }.isInstanceOf(TranslationException::class.java)
            .hasMessageContaining("frontmatter.title")
    }
}
