// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * US-5 DOC-TRANSLATION-PIPELINE — the repair prompt and its strict JSON patch
 * codec. No LLM is involved here.
 */
class ParseRepairPromptTest {
    private val diagnostics =
        listOf(
            ParseDiagnostic(
                line = 4,
                construct = "unclosed-source",
                expected = "un délimiteur de fermeture",
                snippet = "[source,kotlin]",
            ),
        )

    @Test
    fun `the prompt carries the schema and the diagnostics`() {
        val prompt = ParseRepairPrompt.build("= Titre\n\n[source,kotlin]\n----\nval x = 1", diagnostics)

        assertTrue(prompt.contains("\"edits\""))
        assertTrue(prompt.contains("\"operation\""))
        assertTrue(prompt.contains("line 4 [unclosed-source]"))
        assertTrue(prompt.contains("val x = 1"))
    }

    @Test
    fun `a valid JSON patch is parsed`() {
        val json =
            """{"edits":[{"line":6,"operation":"INSERT","expectedConstruct":"unclosed-source","replacement":"----"}]}"""

        val result = ParseRepairPrompt.parse(json)

        val patch = assertIs<ParseRepairResult.Patch>(result)
        assertEquals(
            RepairEdit(6, RepairOperation.INSERT, "unclosed-source", "----"),
            patch.edits.single(),
        )
    }

    @Test
    fun `an empty edits array is a no-repair answer`() {
        val result = ParseRepairPrompt.parse("""{"edits":[]}""")

        assertIs<ParseRepairResult.NoRepair>(result)
    }

    @Test
    fun `invalid JSON is a failure`() {
        val result = ParseRepairPrompt.parse("not json")

        assertIs<ParseRepairResult.Failure>(result)
    }

    @Test
    fun `an unknown operation is a failure`() {
        val result =
            ParseRepairPrompt.parse(
                """{"edits":[{"line":1,"operation":"REWRITE","expectedConstruct":"x","replacement":"y"}]}""",
            )

        assertIs<ParseRepairResult.Failure>(result)
    }

    @Test
    fun `a multiline replacement is a failure`() {
        val result =
            ParseRepairPrompt.parse(
                """{"edits":[{"line":1,"operation":"INSERT","expectedConstruct":"x","replacement":"a\nb"}]}""",
            )

        assertIs<ParseRepairResult.Failure>(result)
    }
}
