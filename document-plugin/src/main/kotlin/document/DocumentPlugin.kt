// SPDX-License-Identifier: Apache-2.0
package document

import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Gradle plugin `education.cccp.document` — AsciiDoc creation and multi-format
 * document publication through AsciidoctorJ.
 *
 * Registers the `document { }` extension and the pipeline tasks through five
 * domain registrars (content, book, config, translation, validation).
 *
 * Parameter precedence order (planner/codebase pattern):
 *   CLI (-Pdocument.xxx) > DSL (document { } block) > convention (default)
 *
 * Boundary:
 * - Codex (Brooklyn) = READ + RAG — no dependency on codex.
 * - plantuml-gradle (HTOWN) = composition — compileOnly is legitimate.
 * - planner-gradle (Manhattan) = shared LLM bridge — compileOnly.
 */
class DocumentPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val ext = project.extensions.create("document", DocumentExtension::class.java)
        configureDocumentDsl(project, ext)

        val asciidoctorService = registerAsciidoctorService(project)
        DocumentContentRegistrar.register(project, ext, asciidoctorService)
        DocumentBookRegistrar.register(project, ext, asciidoctorService)
        DocumentConfigRegistrar.register(project, ext, asciidoctorService)
        DocumentTranslationRegistrar.register(project, ext)
        DocumentValidationRegistrar.register(project, ext, asciidoctorService)
    }
}
