// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * DOC-PRO-ARCH P1-3 — the AsciidoctorJ runtime is a Gradle `BuildService`
 * registered once per build and consumed by the conversion tasks.
 */
class AsciidoctorBuildServiceFunctionalTest {
    @TempDir
    lateinit var projectDir: File

    private fun writeProject() {
        projectDir.resolve("settings.gradle.kts").writeText("rootProject.name = \"doc-asciidoctor-service\"\n")
        projectDir.resolve("build.gradle.kts").writeText(
            """
            import education.cccp.document.ConvertDocumentTask

            plugins {
                id("education.cccp.document")
            }

            document {
                source.set(file("doc.adoc"))
            }

            val htmlTask = tasks.named("convertDocumentToHtml", ConvertDocumentTask::class.java)

            tasks.register("printAsciidoctorServices") {
                doLast {
                    val names =
                        gradle.sharedServices.registrations
                            .map { it.name }
                            .filter { it == "documentAsciidoctor" }
                            .sorted()
                    println("ASCIIDOCTOR_SERVICES=" + names.joinToString(","))
                    println("TASK_SERVICE_PRESENT=" + (htmlTask.get().asciidoctorService.orNull != null))
                }
            }
            """.trimIndent(),
        )
        projectDir.resolve("doc.adoc").writeText("= Title\n\nText.\n")
    }

    @Test
    fun `plugin registers the per-build asciidoctor build service`() {
        writeProject()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withArguments("printAsciidoctorServices")
                .withPluginClasspath()
                .build()

        assertTrue(
            result.output.contains("ASCIIDOCTOR_SERVICES=${AsciidoctorBuildService.SERVICE_NAME}"),
            "the shared service must be registered under ${AsciidoctorBuildService.SERVICE_NAME}",
        )
        assertTrue(
            result.output.contains("TASK_SERVICE_PRESENT=true"),
            "the conversion task must receive the service through @ServiceReference",
        )
    }

    @Test
    fun `conversion runs through the registered build service`() {
        writeProject()

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir)
                .withArguments("convertDocumentToHtml")
                .withPluginClasspath()
                .build()

        assertEquals(TaskOutcome.SUCCESS, result.task(":convertDocumentToHtml")?.outcome)
        val html = projectDir.resolve("build/docs/document/document.html")
        assertTrue(html.exists(), "the conversion must write build/docs/document/document.html")
        assertTrue(html.readText().contains("Title"), "the HTML must carry the rendered document content")
    }
}
