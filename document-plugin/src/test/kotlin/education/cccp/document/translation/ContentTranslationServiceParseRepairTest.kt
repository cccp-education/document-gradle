// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * US-5 (suite) DOC-TRANSLATION-PIPELINE — the optional parse-repair hook wired
 * into [ContentTranslationService] (orchestrator `gemma4` seam).
 *
 * A fake [ParseRepairPort] stands in for the LLM: no network. The hook must be
 * the identity when disabled, use the validated repair when enabled, and fall
 * back to the legacy parse when the assistant cannot repair.
 */
class ContentTranslationServiceParseRepairTest {
    private val unclosedSource =
        """
        = Titre

[source,kotlin]
----
val x = 1
        """.trimIndent()

    @Test
    fun `without a repair port the source is the identity`() {
        val service = ContentTranslationService(FakeTranslationService(" [EN]"))
        val clean = "= Titre\n\nUn paragraphe.\n"

        assertEquals(unclosedSource, service.repairSource(unclosedSource))
        assertEquals(clean, service.repairSource(clean))
    }

    @Test
    fun `a validated repair returns the repaired canonical source`() {
        val port =
            ParseRepairPort { _, _ ->
                ParseRepairResult.Patch(
                    listOf(RepairEdit(6, RepairOperation.INSERT, "unclosed-source", "----")),
                )
            }
        val service = ContentTranslationService(FakeTranslationService(" [EN]"), parseRepair = port)

        val repaired = service.repairSource(unclosedSource)

        assertNotEquals(unclosedSource, repaired)
        assertTrue(repaired.contains("----"))
        assertIs<ParseOutcome.Parsed>(AsciiDocParser().parseStrict(repaired))
    }

    @Test
    fun `a rejected repair falls back to the original source`() {
        val service =
            ContentTranslationService(
                FakeTranslationService(" [EN]"),
                parseRepair = ParseRepairPort { _, _ -> ParseRepairResult.NoRepair },
            )

        assertEquals(unclosedSource, service.repairSource(unclosedSource))
    }

    @Test
    fun `a clean source is never rewritten`() {
        val service =
            ContentTranslationService(
                FakeTranslationService(" [EN]"),
                parseRepair = ParseRepairPort { _, _ -> error("the assistant must not be called on a valid source") },
            )
        val clean = "= Titre\n\nUn paragraphe.\n"

        assertEquals(clean, service.repairSource(clean))
    }
}
