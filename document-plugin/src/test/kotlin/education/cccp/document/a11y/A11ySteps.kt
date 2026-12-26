// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.a11y

import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Assertions.assertTrue
import java.io.File
import java.nio.file.Files

/**
 * Step definitions for the `@a11y` scenarios (DOC-A11Y / GBL-011-3).
 *
 * BDD with a real Gradle build (TestKit): the steps write a document project,
 * run one conversion and the producer report, then assert the report consumed
 * by academy. All step texts carry the `a11y` prefix (anti-glue pattern).
 */
class A11ySteps {
    private lateinit var projectDir: File
    private lateinit var reportFile: File

    @Given("an a11y document project with language {string} and source {string}")
    fun `an a11y document project`(
        language: String,
        source: String,
    ) {
        projectDir = Files.createTempDirectory("doc-a11y-").toFile()
        projectDir.resolve("settings.gradle.kts").writeText("rootProject.name = \"doc-a11y\"\n")
        projectDir.resolve("build.gradle.kts").writeText(
            """
            plugins {
                id("education.cccp.document")
            }

            document {
                source.set(file("doc.adoc"))
                metadata {
                    language.set("$language")
                }
            }
            """.trimIndent(),
        )
        projectDir.resolve("doc.adoc").writeText(source.replace("\\n", "\n"))
        projectDir.resolve("scan.png").writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
        reportFile = projectDir.resolve("build/docs/document/a11y-report.json")
    }

    @When("the a11y {word} conversion and report run")
    fun `the a11y conversion and report run`(taskName: String) {
        GradleRunner
            .create()
            .withProjectDir(projectDir)
            .withArguments(taskName, "reportDocumentAccessibility")
            .withPluginClasspath()
            .forwardOutput()
            .build()
    }

    @Then("the a11y report has no {string} finding")
    fun `the a11y report has no finding`(rule: String) {
        val report = DocumentA11yReport.fromJson(reportFile.readText())
        val rules = report.deliverables.flatMap { it.findings }.map { it.rule }
        assertTrue(rule !in rules, "did not expect finding '$rule' in $rules")
    }

    @Then("the a11y report declares {string} with a limit")
    fun `the a11y report declares a limit`(rule: String) {
        val report = DocumentA11yReport.fromJson(reportFile.readText())
        val pdf = report.deliverables.firstOrNull { it.kind == "PDF" }
        assertTrue(pdf != null, "expected a PDF deliverable in ${report.deliverables.map { it.kind }}")
        assertTrue(pdf!!.findings.any { it.rule == rule }, "expected a '$rule' finding in ${pdf.findings.map { it.rule }}")
        assertTrue(pdf.limits.isNotEmpty(), "expected a declared limit on the PDF deliverable")
    }
}
