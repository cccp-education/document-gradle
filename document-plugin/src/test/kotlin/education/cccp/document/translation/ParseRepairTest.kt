// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * US-5 DOC-TRANSLATION-PIPELINE — assisted parsing repair (phase 1).
 *
 * The assistant only proposes; the code validates. These tests use a fake port:
 * no LLM, no network.
 */
class ParseRepairTest {
    private val unclosedSource =
        """
        = Titre

[source,kotlin]
----
val x = 1
        
        """.trimIndent()

    private fun pipeline(
        port: ParseRepairPort,
        cache: ParseRepairCache = ParseRepairCache(),
    ) = ParseRepairPipeline(port, AsciiDocParser(), cache)

    @Test
    fun `a valid source is parsed without calling the assistant`() {
        val calls = AtomicInteger(0)
        val port =
            ParseRepairPort { _, _ ->
                calls.incrementAndGet()
                ParseRepairResult.NoRepair
            }

        val outcome = pipeline(port).repair("= Titre\n\nUn paragraphe.\n")

        val parsed = assertIs<ParseRepairOutcome.Parsed>(outcome)
        assertTrue(!parsed.repaired)
        assertEquals(0, calls.get(), "the assistant must not be called on a valid source")
    }

    @Test
    fun `a valid close-delimiter patch repairs an unclosed source block`() {
        val port =
            ParseRepairPort { _, diagnostics ->
                assertTrue(diagnostics.any { it.construct == "unclosed-source" })
                ParseRepairResult.Patch(
                    listOf(RepairEdit(6, RepairOperation.INSERT, "unclosed-source", "----")),
                )
            }

        val outcome = pipeline(port).repair(unclosedSource)

        val parsed = assertIs<ParseRepairOutcome.Parsed>(outcome)
        assertTrue(parsed.repaired)
        assertEquals(1, parsed.article.blocks.count { it is PivotBlock.Source })
    }

    @Test
    fun `a patch that does not repair the source is rejected`() {
        val port =
            ParseRepairPort { _, _ ->
                ParseRepairResult.Patch(
                    listOf(RepairEdit(6, RepairOperation.INSERT, "unclosed-source", "un paragraphe")),
                )
            }

        val outcome = pipeline(port).repair(unclosedSource)

        val failed = assertIs<ParseRepairOutcome.Failed>(outcome)
        assertTrue(failed.reason.contains("repair rejected"))
    }

    @Test
    fun `an out-of-bounds edit is rejected`() {
        val port =
            ParseRepairPort { _, _ ->
                ParseRepairResult.Patch(
                    listOf(RepairEdit(99, RepairOperation.REPLACE, "unclosed-source", "x")),
                )
            }

        val outcome = pipeline(port).repair(unclosedSource)

        val failed = assertIs<ParseRepairOutcome.Failed>(outcome)
        assertTrue(failed.reason.contains("out of bounds"))
    }

    @Test
    fun `a no-repair answer leaves the document failed`() {
        val outcome = pipeline(ParseRepairPort { _, _ -> ParseRepairResult.NoRepair }).repair(unclosedSource)

        val failed = assertIs<ParseRepairOutcome.Failed>(outcome)
        assertTrue(failed.reason.contains("no repair proposed"))
    }

    @Test
    fun `an assistant failure leaves the document failed`() {
        val outcome =
            pipeline(ParseRepairPort { _, _ -> ParseRepairResult.Failure("quota exceeded") }).repair(unclosedSource)

        val failed = assertIs<ParseRepairOutcome.Failed>(outcome)
        assertTrue(failed.reason.contains("quota exceeded"))
    }

    @Test
    fun `the assistant is called once for the same source and diagnostics`() {
        val calls = AtomicInteger(0)
        val port =
            ParseRepairPort { _, _ ->
                calls.incrementAndGet()
                ParseRepairResult.Patch(
                    listOf(RepairEdit(6, RepairOperation.INSERT, "unclosed-source", "----")),
                )
            }
        val pipeline = pipeline(port)

        pipeline.repair(unclosedSource)
        pipeline.repair(unclosedSource)

        assertEquals(1, calls.get(), "the proposal must be cached by source + diagnostics")
    }
}
