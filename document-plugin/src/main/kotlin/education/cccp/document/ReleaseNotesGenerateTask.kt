// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import contracts.pipeline.ReleaseNotesConfig
import education.cccp.document.generation.DocumentLlmProviderFactory
import education.cccp.document.releasenotes.CliGitLogParser
import education.cccp.document.releasenotes.GitReleaseNotesGenerator
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Task `releaseNotesGenerate` (DOC-8.1 + DOC-8.2) — generates release notes
 * AsciiDoc/Markdown/JSON from the git log between two tags.
 *
 * DOC-8.2 — the [rendererType] selects the output format ("asciidoc" default,
 * "markdown", "json") and the optional [categories] overrides the default
 * Conventional Commit category labels.
 *
 * Uses [CliGitLogParser] (git CLI) and a config-driven [GitReleaseNotesGenerator].
 * The project directory is the working directory of the git commands.
 */
@DisableCachingByDefault(because = "Git log is non-deterministic across runs")
public abstract class ReleaseNotesGenerateTask : DefaultTask() {
    @get:Input
    @get:Optional
    public abstract val fromTag: Property<String>

    @get:Input
    public abstract val toTag: Property<String>

    @get:Input
    @get:Optional
    public abstract val version: Property<String>

    @get:Input
    public abstract val includeDownloads: Property<Boolean>

    @get:Input
    public abstract val rendererType: Property<String>

    @get:Input
    public abstract val categories: MapProperty<String, String>

    /**
     * DOC-8.4 — LLM mode for the `ollama-asciidoc` rendererType.
     * "fake" (tests, no network) or "ollama" (production, local Ollama).
     * Ignored when [rendererType] is not `"ollama-asciidoc"`.
     */
    @get:Input
    public abstract val llmMode: Property<String>

    @get:OutputDirectory
    public abstract val outputDir: DirectoryProperty

    init {
        group = "document"
        description = "Generates release notes AsciiDoc/Markdown/JSON from git log between two tags (DOC-8)."
    }

    @TaskAction
    public fun generate() {
        val projectDir = project.projectDir
        val parser = CliGitLogParser(projectDir)
        val resolvedRendererType = rendererType.getOrElse("asciidoc")
        val generator =
            if (resolvedRendererType == "ollama-asciidoc") {
                val provider = DocumentLlmProviderFactory.create(llmMode.getOrElse("ollama"))
                GitReleaseNotesGenerator.configDrivenWithLlm(projectDir, parser, provider)
            } else {
                GitReleaseNotesGenerator.configDriven(projectDir, parser)
            }

        val customCategories = categories.get().takeIf { it.isNotEmpty() }
        val config =
            ReleaseNotesConfig(
                fromTag = fromTag.orNull,
                toTag = toTag.getOrElse("HEAD"),
                version = version.orNull,
                includeDownloads = includeDownloads.getOrElse(true),
                outputDir = outputDir.get().asFile.toRelativeString(projectDir),
                rendererType = resolvedRendererType,
                categories = customCategories ?: ReleaseNotesConfig().categories,
            )
        val result = generator.generate(config)
        logger.lifecycle("releaseNotesGenerate -> {}", result.absolutePath)
    }
}
