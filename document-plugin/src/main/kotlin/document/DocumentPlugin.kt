package document

import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Plugin Gradle `education.cccp.document` — creation et publication
 * documentaire AsciiDoc multi-format via AsciidoctorJ.
 *
 * DOC-1 (stub) : enregistre l'extension `document { }` et les taches
 * du pipeline. Les conversions (HTML/PDF/EPUB/DocBook/ManPage) sont
 * des stubs no-op ; l'implementation arrive dans DOC-2 -> DOC-5.
 *
 * Ordre de precedent des parametres (pattern planner/codebase) :
 *   CLI (-Pdocument.xxx) > DSL (block document { }) > convention (defaut)
 *
 * Boundary :
 * - Codex (Brooklyn) = READ + RAG — pas de dependance vers codex.
 * - plantuml-gradle (HTOWN) = composition — compileOnly legitime.
 * - planner-gradle (Manhattan) = LLM bridge partage — compileOnly.
 */
class DocumentPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val ext = project.extensions.create("document", DocumentExtension::class.java)
        configureDocumentDsl(project, ext)

        DocumentContentRegistrar.register(project, ext)
        DocumentBookRegistrar.register(project, ext)
        DocumentConfigRegistrar.register(project, ext)
        DocumentTranslationRegistrar.register(project, ext)
        DocumentValidationRegistrar.register(project, ext)
    }
}
