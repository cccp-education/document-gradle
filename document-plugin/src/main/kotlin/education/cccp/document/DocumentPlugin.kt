// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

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
public class DocumentPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val ext = project.extensions.create("document", DocumentExtension::class.java)
        configureDocumentDsl(project, ext)

        // DOC-PRO-ARCH P1-3 — per-build AsciidoctorJ runtime, auto-injected into
        // every task that declares a @ServiceReference property.
        registerAsciidoctorService(project)
        DocumentContentRegistrar.register(project, ext)
        DocumentBookRegistrar.register(project, ext)
        DocumentConfigRegistrar.register(project, ext)
        DocumentTranslationRegistrar.register(project, ext)
        DocumentValidationRegistrar.register(project, ext)
    }
}
