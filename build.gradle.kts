// SPDX-License-Identifier: Apache-2.0
import education.cccp.document.ConvertDocumentTask
import education.cccp.document.DocumentFormat
import education.cccp.document.security.IncludeGuardMode
import education.cccp.document.xref.XrefValidationMode
import org.asciidoctor.SafeMode

// Gradle 9.9.4 pins the embedded Kotlin annotations (`strictly 13.0`) while the
// plugin classpath pulls kotlin-stdlib 2.5.0 + workspace-bom 26.0.2-1 (koog).
// The root consumer build (dogfooding `education.cccp.document`) forces the
// aligned pair, exactly like the other CCCP consumer roots.
buildscript {
    configurations.all {
        resolutionStrategy {
            force("org.jetbrains.kotlin:kotlin-stdlib:2.5.0")
            force("org.jetbrains:annotations:26.0.2-1")
        }
    }
}

plugins {
    alias(libs.plugins.document)
}

repositories {
    mavenLocal()
    mavenCentral()
}

// DOC-PRO-DOCS (P1-7) — versioned documentation site (AsciiDoc sources under
// `document-plugin/docs-site/`) built with the published document plugin
// (dogfooding). Output: `build/docs-site/*.html`.
val docsSitePages =
    listOf(
        "index",
        "quickstart",
        "tasks",
        "accessibility",
        "book",
        "translation",
        "validation",
        "migration",
    )
val buildDocsSite =
    tasks.register("buildDocsSite") {
        group = "documentation"
        description = "Builds the documentation site HTML from docs-site/*.adoc."
    }
docsSitePages.forEach { page ->
    val convertTask =
        tasks.register<ConvertDocumentTask>("convertDocsSite${page.replaceFirstChar { it.uppercase() }}") {
            group = "documentation"
            description = "Converts docs-site/$page.adoc to HTML."
            sourceFile.set(layout.projectDirectory.file("document-plugin/docs-site/$page.adoc"))
            format.set(DocumentFormat.HTML)
            safeMode.set(SafeMode.UNSAFE)
            includeGuard.set(IncludeGuardMode.OFF)
            xrefValidation.set(XrefValidationMode.OFF)
            metaLanguage.set("en")
            outputFile.set(layout.buildDirectory.file("docs-site/$page.html"))
        }
    buildDocsSite.configure { dependsOn(convertTask) }
}
