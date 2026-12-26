// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * US-4 DOC-TRANSLATION-PIPELINE — the strict parser reports structural
 * diagnostics instead of silently degrading the AST.
 */
class AsciiDocParserStrictTest {
    private val parser = AsciiDocParser()

    private fun article(body: String): String =
        """= Titre

:jbake-type: post

""" + body

    @Test
    fun `a valid article parses without any error`() {
        val text =
            article(
                """
                == Introduction

                Un paragraphe de prose.

                [source,kotlin]
                ----
                val x = 1
                ----

                [cols="1,2",options="header"]
                |===
                | A | B
                | 1 | 2
                |===
                """.trimIndent(),
            )

        val outcome = parser.parseStrict(text)

        assertTrue(outcome is ParseOutcome.Parsed, "a valid article must parse, got: $outcome")
        assertTrue(outcome.diagnostics.isEmpty(), "no diagnostic expected, got: ${outcome.diagnostics}")
        assertEquals(
            DocumentTranslator.structureSignature(parser.parse(text).blocks),
            DocumentTranslator.structureSignature(outcome.article.blocks),
        )
    }

    @Test
    fun `an unclosed source block is an error`() {
        val outcome = parser.parseStrict(article("[source,kotlin]\n----\nval x = 1\n"))

        assertTrue(outcome is ParseOutcome.Failed, "an unclosed source block must fail, got: $outcome")
        assertTrue(
            outcome.diagnostics.any { it.severity == ParseSeverity.ERROR && it.construct == "unclosed-source" },
            "expected unclosed-source, got: ${outcome.diagnostics}",
        )
    }

    @Test
    fun `a source attribute without a delimiter is an error`() {
        val outcome = parser.parseStrict(article("[source,kotlin]\n\nUn paragraphe.\n"))

        assertTrue(outcome is ParseOutcome.Failed, "a source attribute without delimiter must fail, got: $outcome")
        assertTrue(
            outcome.diagnostics.any { it.construct == "source-without-delimiter" },
            "expected source-without-delimiter, got: ${outcome.diagnostics}",
        )
    }

    @Test
    fun `an unclosed table is an error`() {
        val outcome = parser.parseStrict(article("|===\n| A | B\n| 1 | 2\n"))

        assertTrue(outcome is ParseOutcome.Failed, "an unclosed table must fail, got: $outcome")
        assertTrue(
            outcome.diagnostics.any { it.construct == "unclosed-table" },
            "expected unclosed-table, got: ${outcome.diagnostics}",
        )
    }

    @Test
    fun `an indented source block under a list is valid (S-105 regression)`() {
        val body =
            """
            * `settings.gradle.kts` : définit les modules inclus.
                [source,kotlin]
                ----
                rootProject.name = "site-baker"
                ----
            * `plugin/build.gradle.kts` : cœur de la configuration.
            """.trimIndent()

        val outcome = parser.parseStrict(article(body))

        assertTrue(outcome is ParseOutcome.Parsed, "the indented source block is valid, got: $outcome")
        assertTrue(
            outcome.diagnostics.none { it.severity == ParseSeverity.ERROR },
            "no error expected, got: ${outcome.diagnostics}",
        )
    }

    @Test
    fun `an unterminated attribute is a warning and the article still parses`() {
        val outcome = parser.parseStrict(article("[source,kotlin\n\nUn paragraphe.\n"))

        assertTrue(outcome is ParseOutcome.Parsed, "a warning must not block parsing, got: $outcome")
        assertTrue(
            outcome.diagnostics.any { it.severity == ParseSeverity.WARNING && it.construct == "block-attribute" },
            "expected block-attribute warning, got: ${outcome.diagnostics}",
        )
    }
}
