// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * EPIC DOC-BOOK-PUBLISH — US-1: the pure book publication plan domain.
 *
 * [BookPublicationPlanner] derives the publication fan-out of a multi-language
 * book run — one `<base>-<lang>.<ext>` output per (translated language, format)
 * pair. The language source of truth is [BookLanguagePlanner] (N0
 * `LanguageCatalog`, decision D2); the format source of truth is
 * [DocumentFormat] (decision D3). The domain is Gradle-free and pure: unknown
 * format codes are ignored, duplicates collapsed (first occurrence), order
 * deterministic (language-major, then requested format order).
 */
class BookPublicationPlannerTest {
    private val languages =
        listOf(
            BookLanguageTarget(code = "en", name = "English", nativeName = "English", rtl = false),
            BookLanguageTarget(code = "de", name = "German", nativeName = "Deutsch", rtl = false),
        )

    @Test
    fun `no format yields an empty no-op plan`() {
        val plan = BookPublicationPlanner.plan(languages, baseName = "book", requestedFormats = emptyList())

        assertTrue(plan.isEmpty(), "no format selected must be a no-op, got: ${plan.map { it.outputFileName }}")
    }

    @Test
    fun `no language yields an empty plan`() {
        val plan = BookPublicationPlanner.plan(emptyList(), baseName = "book", requestedFormats = listOf("html"))

        assertTrue(plan.isEmpty(), "no language selected must yield no output, got: ${plan.map { it.outputFileName }}")
    }

    @Test
    fun `a blank language code is ignored`() {
        // The DSL/CLI can surface a blank code (e.g. `book-targetLanguages=""`);
        // an unresolved language must never yield a `book-.html` ghost artifact.
        val blank =
            listOf(BookLanguageTarget(code = "", name = "", nativeName = "", rtl = false))
        val plan = BookPublicationPlanner.plan(blank, baseName = "book", requestedFormats = listOf("html"))

        assertTrue(plan.isEmpty(), "a blank language code must be ignored, got: ${plan.map { it.outputFileName }}")
    }

    @Test
    fun `a blank language code is dropped but valid languages survive`() {
        val mixed =
            listOf(
                BookLanguageTarget(code = "", name = "", nativeName = "", rtl = false),
                BookLanguageTarget(code = "en", name = "English", nativeName = "English", rtl = false),
            )
        val plan = BookPublicationPlanner.plan(mixed, baseName = "book", requestedFormats = listOf("html"))

        assertEquals(listOf("book-en.html"), plan.map { it.outputFileName })
    }

    @Test
    fun `each language is published in every requested format`() {
        val plan = BookPublicationPlanner.plan(languages, baseName = "book", requestedFormats = listOf("html", "pdf"))

        assertEquals(
            listOf("book-en.html", "book-en.pdf", "book-de.html", "book-de.pdf"),
            plan.map { it.outputFileName },
        )
    }

    @Test
    fun `a target carries the source book, the output book and the resolved format`() {
        val plan = BookPublicationPlanner.plan(languages, baseName = "book", requestedFormats = listOf("pdf"))
        val target = plan.single { it.language == "de" }

        assertEquals("de", target.language)
        assertEquals(DocumentFormat.PDF, target.format)
        assertEquals("book-de.adoc", target.sourceFileName)
        assertEquals("book-de.pdf", target.outputFileName)
    }

    @Test
    fun `the base name drives both the source and the output conventions`() {
        val plan = BookPublicationPlanner.plan(languages, baseName = "livre", requestedFormats = listOf("epub"))
        val target = plan.single { it.language == "en" }

        assertEquals("livre-en.adoc", target.sourceFileName)
        assertEquals("livre-en.epub", target.outputFileName)
    }

    @Test
    fun `an unknown format code is ignored`() {
        val plan = BookPublicationPlanner.plan(languages, baseName = "book", requestedFormats = listOf("html", "xx", "pdf"))

        assertEquals(
            listOf("book-en.html", "book-en.pdf", "book-de.html", "book-de.pdf"),
            plan.map { it.outputFileName },
        )
    }

    @Test
    fun `a duplicated format is collapsed keeping the first occurrence`() {
        val plan = BookPublicationPlanner.plan(languages, baseName = "book", requestedFormats = listOf("html", "pdf", "html"))
        val en = plan.filter { it.language == "en" }

        assertEquals(listOf("book-en.html", "book-en.pdf"), en.map { it.outputFileName })
    }

    @Test
    fun `format codes are case-insensitive`() {
        val plan = BookPublicationPlanner.plan(languages, baseName = "book", requestedFormats = listOf("HTML", "Pdf"))

        assertEquals(listOf("book-en.html", "book-en.pdf", "book-de.html", "book-de.pdf"), plan.map { it.outputFileName })
    }

    @Test
    fun `the order is language-major then the requested format order`() {
        val plan = BookPublicationPlanner.plan(languages, baseName = "book", requestedFormats = listOf("pdf", "html"))

        assertEquals(
            listOf("book-en.pdf", "book-en.html", "book-de.pdf", "book-de.html"),
            plan.map { it.outputFileName },
        )
    }

    // --- DOC-BOOK-PUBLISH US-5 — includeSource (D8) ---

    @Test
    fun `includeSource is off by default`() {
        val plan = BookPublicationPlanner.plan(languages, baseName = "book", requestedFormats = listOf("html"))

        assertTrue(plan.none { it.isSource }, "the source book must not be published by default")
        assertEquals(listOf("book-en.html", "book-de.html"), plan.map { it.outputFileName })
    }

    @Test
    fun `includeSource publishes the source book in every requested format first`() {
        val plan =
            BookPublicationPlanner.plan(
                languages,
                baseName = "book",
                requestedFormats = listOf("html", "pdf"),
                sourceLanguage = "fr",
                includeSource = true,
            )

        assertEquals(
            listOf("book.html", "book.pdf", "book-en.html", "book-en.pdf", "book-de.html", "book-de.pdf"),
            plan.map { it.outputFileName },
        )
        assertTrue(plan.first().isSource, "the source book must come first (deterministic order)")
    }

    @Test
    fun `includeSource pairs the assembled source book with its output`() {
        val plan =
            BookPublicationPlanner.plan(
                languages,
                baseName = "book",
                requestedFormats = listOf("epub"),
                sourceLanguage = "fr",
                includeSource = true,
            )
        val source = plan.single { it.isSource }

        assertEquals("fr", source.language)
        assertEquals(DocumentFormat.EPUB, source.format)
        assertEquals("book.adoc", source.sourceFileName)
        assertEquals("book.epub", source.outputFileName)
    }

    @Test
    fun `includeSource with no format stays a strict no-op`() {
        val plan =
            BookPublicationPlanner.plan(
                languages,
                baseName = "book",
                requestedFormats = emptyList(),
                sourceLanguage = "fr",
                includeSource = true,
            )

        assertTrue(plan.isEmpty(), "no format selected must be a no-op even with includeSource")
    }

    @Test
    fun `includeSource applies the base name to the source book`() {
        val plan =
            BookPublicationPlanner.plan(
                languages,
                baseName = "livre",
                requestedFormats = listOf("html"),
                sourceLanguage = "fr",
                includeSource = true,
            )
        val source = plan.single { it.isSource }

        assertEquals("livre.adoc", source.sourceFileName)
        assertEquals("livre.html", source.outputFileName)
    }

    @Test
    fun `every document format is resolvable by its lowercase name`() {
        val names = DocumentFormat.ALL.map { it.name.lowercase() }
        val plan =
            BookPublicationPlanner.plan(
                languages.take(1),
                baseName = "book",
                requestedFormats = names,
            )

        assertEquals(DocumentFormat.ALL.size, plan.size, "every catalog format must be resolvable")
        assertEquals(names, plan.map { it.format.name.lowercase() })
        assertEquals(DocumentFormat.ALL.map { "book-en.${it.extension}" }, plan.map { it.outputFileName })
    }
}
