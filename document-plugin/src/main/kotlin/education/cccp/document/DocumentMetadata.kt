// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import java.io.File
import java.time.Instant

/**
 * Metadata descriptor for document pipeline artifacts.
 *
 * Carries provenance information (source borough, model version, dependencies)
 * attached to every generated output — HTML, PDF, EPUB, DocBook, ManPage.
 *
 * Conforms to the de facto N3 runner-gradle contract: this metadata.json
 * is written alongside composite-context.json and ingested by
 * `assembleCompositeContext` in runner-gradle (N3).
 *
 * DOC-8.3 — the optional [releaseNotesPath] and [releaseNotesRenderer] carry
 * the path and renderer type of the release-notes file produced by
 * `releaseNotesGenerate`, so runner-gradle can deploy them via gh-pages.
 *
 * @property source originating borough slug (always "new-orleans" for Document)
 * @property type pipeline stage type (e.g. "retrieve", "composite-context")
 * @property sessions number of artifact entries in the companion JSON
 * @property generatedAt ISO-8601 timestamp of generation
 * @property model embedding model name (e.g. "onnx-local")
 * @property version artifact version string (always "1.0")
 * @property dependencies list of upstream borough slugs this artifact depends on
 * @property releaseNotesPath absolute path of the release-notes file (DOC-8.3, nullable)
 * @property releaseNotesRenderer renderer type that produced the release-notes file (DOC-8.3, nullable)
 * @property validationStatus overall composite validation status (DOC-METADATA-VALIDATION,
 *           nullable — "PASS"/"FAIL" derived from DocumentValidationReport.overallStatus();
 *           absent when no composite validation ran, backward-compatible NON_NULL)
 * @property tableSemanticsPath absolute path of the semantic-lifting artifact
 *           (`table-semantics.json`, DOC-SEMANTIC-TABLE D10, nullable — present
 *           only when `collectTableSemantics` ran, backward-compatible NON_NULL)
 */
public data class DocumentMetadata(
    val source: String,
    val type: String,
    val sessions: Int,
    val generatedAt: String,
    val model: String,
    val version: String,
    val dependencies: List<String>,
    val releaseNotesPath: String? = null,
    val releaseNotesRenderer: String? = null,
    val validationStatus: String? = null,
    val tableSemanticsPath: String? = null,
) {
    public companion object {
        private val mapper: ObjectMapper =
            ObjectMapper()
                .enable(SerializationFeature.INDENT_OUTPUT)
                .setDefaultPropertyInclusion(JsonInclude.Include.NON_NULL)

        /**
         * Writes metadata as a pretty-printed JSON file to the given directory.
         *
         * @param dir target directory (created if missing)
         * @param metadata the metadata to persist
         * @return the created [File] handle
         */
        public fun writeTo(
            dir: File,
            metadata: DocumentMetadata,
        ): File {
            dir.mkdirs()
            val file = File(dir, "metadata.json")
            file.writeText(mapper.writeValueAsString(metadata))
            return file
        }

        /**
         * Creates a standard DocumentMetadata instance for the New Orleans borough.
         *
         * @param type pipeline stage type (default: "retrieve")
         * @param model embedding model name (default: "onnx-local")
         * @param sessions number of artifact entries (default: 0)
         * @param dependencies upstream borough dependencies
         *        (default: ["brooklyn", "htown"] — Codex provides OCR AsciiDoc,
         *         plantuml-gradle provides diagrams)
         * @param releaseNotesPath absolute path of the release-notes file (DOC-8.3, default: null)
         * @param releaseNotesRenderer renderer type of the release-notes file (DOC-8.3, default: null)
         * @param validationStatus overall composite validation status (DOC-METADATA-VALIDATION, default: null)
         * @param tableSemanticsPath path of the semantic-lifting artifact (DOC-SEMANTIC-TABLE, default: null)
         * @return a new [DocumentMetadata] with source set to "new-orleans"
         */
        public fun forNewOrleans(
            type: String = "retrieve",
            model: String = "onnx-local",
            sessions: Int = 0,
            dependencies: List<String> = listOf("brooklyn", "htown"),
            releaseNotesPath: String? = null,
            releaseNotesRenderer: String? = null,
            validationStatus: String? = null,
            tableSemanticsPath: String? = null,
        ): DocumentMetadata =
            DocumentMetadata(
                source = "new-orleans",
                type = type,
                sessions = sessions,
                generatedAt = Instant.now().toString(),
                model = model,
                version = "1.0",
                dependencies = dependencies,
                releaseNotesPath = releaseNotesPath,
                releaseNotesRenderer = releaseNotesRenderer,
                validationStatus = validationStatus,
                tableSemanticsPath = tableSemanticsPath,
            )
    }
}
