// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * Functional tests (TestKit, real Gradle run) for the GBL-016 US-6
 * [DiagnoseDocumentStructureTask] : neutral reader report with the default
 * reference engine, opt-in `asciidoc-kmp` selection, and the include guard.
 */
class DocumentStructureDiagnosticsFunctionalTest {
    @TempDir
    lateinit var projectDir: File

    private fun writeBuild(
        readerBlock: String = "",
        sourceContent: String,
    ) {
        projectDir.resolve("settings.gradle.kts").writeText("rootProject.name = \"test-structure-diagnostics\"\n")
        projectDir.resolve("build.gradle.kts").writeText(
            """
            plugins {
                id("education.cccp.document")
            }

            document {
                source.set(file("doc.adoc"))
                $readerBlock
            }
            """.trimIndent(),
        )
        projectDir.resolve("doc.adoc").writeText(sourceContent)
    }

    private fun run(vararg arguments: String) =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withArguments(*arguments)
            .withPluginClasspath()
            .forwardOutput()
            .build()

    private fun runAndFail(vararg arguments: String) =
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withArguments(*arguments)
            .withPluginClasspath()
            .forwardOutput()
            .buildAndFail()

    @Test
    fun `default reference engine writes the structure diagnostics report`() {
        writeBuild(
            sourceContent = "= Guide\n\n== Introduction\n\nA paragraph.\n",
        )

        run("diagnoseDocumentStructure")

        val report = projectDir.resolve("build/docs/document/structure-diagnostics.json")
        assertTrue(report.exists(), "the structure diagnostics report must be written")
        val json = report.readText()
        assertTrue(json.contains("\"asciidoctorj\""), "the reference engine must be reported: $json")
        assertTrue(json.contains("Introduction"), "the section outline must be reported: $json")
    }

    @Test
    fun `reader block selects the opt-in kmp engine`() {
        writeBuild(
            readerBlock = "reader { engine.set(\"asciidoc-kmp\") }",
            sourceContent = "= Guide\n\n== Introduction\n\nA paragraph.\n",
        )

        run("diagnoseDocumentStructure")

        val report = projectDir.resolve("build/docs/document/structure-diagnostics.json")
        assertTrue(report.exists(), "the structure diagnostics report must be written")
        val json = report.readText()
        assertTrue(json.contains("\"asciidoc-kmp\""), "the kmp adapter must be reported: $json")
        assertTrue(json.contains("Introduction"), "the section outline must be reported: $json")
    }

    @Test
    fun `an include escaping the source root is refused before the read`() {
        writeBuild(
            sourceContent = "= Guide\n\ninclude::/etc/passwd[]\n",
        )

        val result = runAndFail("diagnoseDocumentStructure")

        assertTrue(
            result.output.contains("structure diagnostics refused unsafe include"),
            "the task must refuse an unsafe include (output: ${result.output})",
        )
    }
}
