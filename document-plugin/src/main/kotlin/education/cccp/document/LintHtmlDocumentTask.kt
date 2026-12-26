// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.validation.HtmlLinkLintMode
import education.cccp.document.validation.HtmlLinkLintResult
import education.cccp.document.validation.HtmlLinkLinter
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.logging.Logger
import org.gradle.api.logging.Logging
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Lints the HTML document produced by [convertDocumentToHtml] for navigability.
 */
@DisableCachingByDefault(because = "Lint output depends on external links and rendered HTML which may change outside Gradle's tracking")
public abstract class LintHtmlDocumentTask : DefaultTask() {
    private val logger: Logger = Logging.getLogger(this::class.java)

    /**
     * The HTML file to lint. This is set by the plugin to the output of [convertDocumentToHtml].
     */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    public abstract val htmlFile: RegularFileProperty

    /**
     * The mode of linting (OFF, LENIENT, STRICT). This is set by the plugin from the converter block.
     */
    @get:Input
    public abstract val htmlLinkLint: Property<HtmlLinkLintMode>

    @TaskAction
    public fun lintHtmlDocument() {
        val mode = htmlLinkLint.get()
        when (mode) {
            HtmlLinkLintMode.OFF -> {
                logger.lifecycle("HTML link linting is disabled (OFF).")
                return
            }
            HtmlLinkLintMode.LENIENT, HtmlLinkLintMode.STRICT -> {
                val html = htmlFile.get().getAsFile().readText()
                val result = HtmlLinkLinter.validate(html)
                when (result) {
                    is HtmlLinkLintResult.Valid -> {
                        logger.lifecycle("HTML link linting passed: no dead internal links found.")
                    }
                    is HtmlLinkLintResult.Invalid -> {
                        val invalid = result
                        val deadLinks = invalid.deadLinks.joinToString { "\"$it\"" }
                        val message = "HTML link linting failed: dead internal link(s) found: $deadLinks"
                        when (mode) {
                            HtmlLinkLintMode.LENIENT -> {
                                logger.warn(message)
                                // In LENIENT mode, we only warn, so we do not fail the task.
                            }
                            HtmlLinkLintMode.STRICT -> {
                                throw IllegalStateException(message)
                            }
                        }
                    }
                }
            }
        }
    }
}
