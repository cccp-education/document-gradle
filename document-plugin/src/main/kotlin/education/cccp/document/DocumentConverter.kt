// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.a11y.DocumentA11yAttributes
import education.cccp.document.a11y.EpubAccessibilityEnhancer
import org.asciidoctor.Attributes
import org.asciidoctor.Options
import org.asciidoctor.SafeMode
import java.io.File
import java.security.MessageDigest

/**
 * Converts AsciiDoc documents to the formats supported by AsciidoctorJ.
 *
 * Ubiquitous language: a [DocumentConverter] transforms a [DocumentSource]
 * into a multi-format deliverable through AsciidoctorJ. The converter reads
 * the source (read-only — Rule 7) and produces the output file content.
 *
 * DOC-3: HTML5 conversion (html5 backend).
 * DOC-4: PDF conversion (pdf backend).
 * DOC-5: EPUB3, DocBook 5, ManPage conversions.
 * DOC-10: theme injection (DocumentTheme) through AsciidoctorJ attributes.
 *
 * Ink Economy law: before any conversion, check that an output file exists
 * and that the source hash matches the hash stored in the generated file
 * metadata. Never re-convert a valid result.
 */
public object DocumentConverter {
    private const val METADATA_MARKER = "<!-- document-gradle — source hash:"

    /**
     * Standalone runtime for direct library callers (non-Gradle).
     *
     * Gradle tasks never use it: they inject [AsciidoctorBuildService] and call
     * the internal overloads carrying [AsciidoctorOperations]. The standalone
     * runtime keeps the public [DocumentConverter] object API backward compatible.
     */
    private val standaloneRuntime: AsciidoctorOperations by lazy { AsciidoctorRuntime() }

    internal val defaultOperations: AsciidoctorOperations
        get() = standaloneRuntime

    /**
     * Converts a [DocumentSource] to HTML5 (AsciidoctorJ html5 backend).
     *
     * @param source the AsciiDoc source file (read-only)
     * @param theme the visual theme to apply (DOC-10, optional)
     * @return the produced HTML5 content
     */
    @JvmOverloads
    public fun convertToHtml(
        source: DocumentSource,
        theme: DocumentTheme = DocumentTheme(),
        safeMode: SafeMode = SafeMode.SAFE,
        language: String = DocumentA11yAttributes.DEFAULT_LANGUAGE,
    ): String = convertToHtml(source, ConversionOptions(theme, safeMode, language))

    public fun convertToHtml(
        source: DocumentSource,
        options: ConversionOptions,
    ): String = convertToHtml(source, options.theme, options.safeMode, options.language, standaloneRuntime)

    internal fun convertToHtml(
        source: DocumentSource,
        theme: DocumentTheme,
        safeMode: SafeMode,
        language: String,
        operations: AsciidoctorOperations,
    ): String = convert(source, "html5", theme, safeMode, language, operations)

    /**
     * Converts a [DocumentSource] to PDF (AsciidoctorJ pdf backend) and writes
     * the binary result to [output].
     *
     * DOC-4: AsciidoctorJ PDF writes directly to a file (no String return).
     * DOC-10: the YML theme and logo are injected through AsciidoctorJ attributes.
     *
     * @param source the AsciiDoc source file (read-only)
     * @param output the PDF output file to write
     * @param theme the visual theme to apply (DOC-10, optional)
     */
    @JvmOverloads
    public fun convertToPdf(
        source: DocumentSource,
        output: java.io.File,
        theme: DocumentTheme = DocumentTheme(),
        safeMode: SafeMode = SafeMode.SAFE,
        language: String = DocumentA11yAttributes.DEFAULT_LANGUAGE,
    ) {
        convertToPdf(source, output, ConversionOptions(theme, safeMode, language))
    }

    public fun convertToPdf(
        source: DocumentSource,
        output: java.io.File,
        options: ConversionOptions,
    ) {
        convertToPdf(source, output, options.theme, options.safeMode, options.language, standaloneRuntime)
    }

    internal fun convertToPdf(
        source: DocumentSource,
        output: java.io.File,
        theme: DocumentTheme,
        safeMode: SafeMode,
        language: String,
        operations: AsciidoctorOperations,
    ) {
        convertToFile(source, "pdf", output, theme, safeMode, language, operations)
    }

    /**
     * Converts a [DocumentSource] to EPUB3 (AsciidoctorJ epub3 backend) and writes
     * the binary result to [output].
     *
     * DOC-5: AsciidoctorJ EPUB3 writes directly to a file (no String return).
     * An EPUB is a zip archive (PK\x03\x04 signature).
     * DOC-10: the EPUB stylesheet is injected through an AsciidoctorJ attribute.
     *
     * @param source the AsciiDoc source file (read-only)
     * @param output the EPUB output file to write
     * @param theme the visual theme to apply (DOC-10, optional)
     */
    @JvmOverloads
    public fun convertToEpub(
        source: DocumentSource,
        output: java.io.File,
        theme: DocumentTheme = DocumentTheme(),
        safeMode: SafeMode = SafeMode.SAFE,
        language: String = DocumentA11yAttributes.DEFAULT_LANGUAGE,
    ) {
        convertToEpub(source, output, ConversionOptions(theme, safeMode, language))
    }

    public fun convertToEpub(
        source: DocumentSource,
        output: java.io.File,
        options: ConversionOptions,
    ) {
        convertToEpub(source, output, options.theme, options.safeMode, options.language, standaloneRuntime)
    }

    internal fun convertToEpub(
        source: DocumentSource,
        output: java.io.File,
        theme: DocumentTheme,
        safeMode: SafeMode,
        language: String,
        operations: AsciidoctorOperations,
    ) {
        convertToFile(source, "epub3", output, theme, safeMode, language, operations)
    }

    /**
     * Converts a [DocumentSource] to DocBook 5 (AsciidoctorJ docbook5 backend).
     *
     * DOC-5: DocBook 5 is an XML text format (String return, standalone true).
     *
     * @param source the AsciiDoc source file (read-only)
     * @return the produced DocBook 5 content
     */
    @JvmOverloads
    public fun convertToDocBook(
        source: DocumentSource,
        safeMode: SafeMode = SafeMode.SAFE,
        language: String = DocumentA11yAttributes.DEFAULT_LANGUAGE,
    ): String = convertToDocBook(source, ConversionOptions(safeMode = safeMode, language = language))

    public fun convertToDocBook(
        source: DocumentSource,
        options: ConversionOptions,
    ): String = convert(source, "docbook5", options.theme, options.safeMode, options.language, standaloneRuntime)

    internal fun convertToDocBook(
        source: DocumentSource,
        safeMode: SafeMode,
        language: String,
        operations: AsciidoctorOperations,
    ): String = convert(source, "docbook5", DocumentTheme(), safeMode, language, operations)

    /**
     * Converts a [DocumentSource] to a UNIX manual page (AsciidoctorJ manpage backend).
     *
     * DOC-5: the manpage format produces troff (String return, standalone true).
     * The AsciiDoc source must have `:doctype: manpage` and a NAME section.
     *
     * @param source the AsciiDoc source file (read-only, doctype manpage)
     * @return the produced troff content
     */
    @JvmOverloads
    public fun convertToManPage(
        source: DocumentSource,
        safeMode: SafeMode = SafeMode.SAFE,
        language: String = DocumentA11yAttributes.DEFAULT_LANGUAGE,
    ): String = convertToManPage(source, ConversionOptions(safeMode = safeMode, language = language))

    public fun convertToManPage(
        source: DocumentSource,
        options: ConversionOptions,
    ): String = convert(source, "manpage", options.theme, options.safeMode, options.language, standaloneRuntime)

    internal fun convertToManPage(
        source: DocumentSource,
        safeMode: SafeMode,
        language: String,
        operations: AsciidoctorOperations,
    ): String = convert(source, "manpage", DocumentTheme(), safeMode, language, operations)

    /**
     * Converts a [DocumentSource] to the requested AsciidoctorJ backend.
     *
     * @param source the AsciiDoc source file (read-only)
     * @param backend the AsciidoctorJ backend ("html5", "pdf", "epub3", "docbook5", "manpage")
     * @param theme the visual theme to apply (DOC-10, optional — ignored for DocBook/ManPage)
     * @return the output file content
     */
    @JvmOverloads
    public fun convert(
        source: DocumentSource,
        backend: String,
        theme: DocumentTheme = DocumentTheme(),
        safeMode: SafeMode = SafeMode.SAFE,
        language: String = DocumentA11yAttributes.DEFAULT_LANGUAGE,
    ): String = convert(source, backend, ConversionOptions(theme, safeMode, language))

    public fun convert(
        source: DocumentSource,
        backend: String,
        options: ConversionOptions,
    ): String = convert(source, backend, options.theme, options.safeMode, options.language, standaloneRuntime)

    internal fun convert(
        source: DocumentSource,
        backend: String,
        theme: DocumentTheme,
        safeMode: SafeMode,
        language: String,
        operations: AsciidoctorOperations,
    ): String {
        val format = DocumentFormat.ALL.firstOrNull { it.backend == backend }
        val options =
            buildOptions(
                backend,
                theme,
                format,
                outputFile = null,
                safeMode = safeMode,
                language = language,
                sourceFile = source.file,
            )
        return operations.convertFile(source.file, options)
            ?: throw IllegalStateException("AsciidoctorJ produced a null output for ${source.file.name} (backend=$backend)")
    }

    /**
     * Converts a [DocumentSource] to a binary backend (pdf, epub3) and writes the
     * result directly to [output].
     *
     * AsciidoctorJ writes binary formats to a file (no String return).
     * DOC-10: the theme is injected through AsciidoctorJ attributes.
     *
     * @param source the AsciiDoc source file (read-only)
     * @param backend the AsciidoctorJ backend ("pdf", "epub3")
     * @param output the output file to write
     * @param theme the visual theme to apply (DOC-10, optional)
     */
    @JvmOverloads
    public fun convertToFile(
        source: DocumentSource,
        backend: String,
        output: java.io.File,
        theme: DocumentTheme = DocumentTheme(),
        safeMode: SafeMode = SafeMode.SAFE,
        language: String = DocumentA11yAttributes.DEFAULT_LANGUAGE,
    ) {
        convertToFile(source, backend, output, ConversionOptions(theme, safeMode, language))
    }

    public fun convertToFile(
        source: DocumentSource,
        backend: String,
        output: java.io.File,
        options: ConversionOptions,
    ) {
        convertToFile(source, backend, output, options.theme, options.safeMode, options.language, standaloneRuntime)
    }

    internal fun convertToFile(
        source: DocumentSource,
        backend: String,
        output: java.io.File,
        theme: DocumentTheme,
        safeMode: SafeMode,
        language: String,
        operations: AsciidoctorOperations,
    ) {
        output.parentFile.mkdirs()
        val format = DocumentFormat.ALL.firstOrNull { it.backend == backend }
        val options =
            buildOptions(
                backend,
                theme,
                format,
                outputFile = output,
                safeMode = safeMode,
                language = language,
                sourceFile = source.file,
            )
        operations.convertFile(source.file, options)
        if (backend == "epub3") {
            EpubAccessibilityEnhancer.enhance(output, language)
        }
    }

    /**
     * Builds AsciidoctorJ [Options] for the given backend, injecting theme attributes (DOC-10).
     *
     * DOC-CR3-2 — the AsciidoctorJ [SafeMode] is configurable (default [SafeMode.SAFE]
     * for backward compatibility). It governs filesystem access during conversion
     * (includes, images, stylesheets).
     *
     * @param backend the AsciidoctorJ backend ("html5", "pdf", "epub3", "docbook5", "manpage")
     * @param theme the visual theme to apply (attributes injected per format)
     * @param format the [DocumentFormat] (null -> no theme attributes injected)
     * @param outputFile the output file (null -> in-memory String conversion)
     * @param safeMode the AsciidoctorJ safe-mode guard (UNSAFE/SERVER/SECURE)
     */
    internal fun buildOptions(
        backend: String,
        theme: DocumentTheme,
        format: DocumentFormat?,
        outputFile: java.io.File?,
        safeMode: SafeMode = SafeMode.SAFE,
        language: String = DocumentA11yAttributes.DEFAULT_LANGUAGE,
        sourceFile: java.io.File? = null,
    ): Options {
        val request = conversionRequest(backend, theme, format, outputFile, safeMode, language)
        val builder =
            Options
                .builder()
                .backend(request.backend)
                .safe(request.safeMode)
                .standalone(request.standalone)
                .option("sourcemap", request.sourcemap.toString())

        // SafeMode.SAFE jails filesystem access to a base directory: anchor it
        // on the common ancestor of the source and output so conversions to a
        // build/ output directory work while includes stay confined to the tree.
        computeSafeBaseDir(sourceFile, request.outputFile)?.let { builder.baseDir(it) }

        if (request.outputFile != null) {
            builder.toFile(request.outputFile)
        } else {
            builder.toFile(false)
        }

        if (request.attributes.isNotEmpty()) {
            val attrs = Attributes.builder()
            request.attributes.forEach { (key, value) ->
                attrs.attribute(key, value)
            }
            builder.attributes(attrs.build())
        }

        return builder.build()
    }

    /**
     * Builds the pure [AsciidoctorConversionRequest] that [buildOptions] adapts to AsciidoctorJ.
     *
     * WARN-14 — this is the assertable contract: tests read the request (backend,
     * safe-mode, output, attributes) instead of the deprecated `Options.map()`.
     *
     * @param backend the AsciidoctorJ backend ("html5", "pdf", "epub3", "docbook5", "manpage")
     * @param theme the visual theme to apply (attributes injected per format)
     * @param format the [DocumentFormat] (null -> no theme attributes injected)
     * @param outputFile the output file (null -> in-memory String conversion)
     * @param safeMode the AsciidoctorJ safe-mode guard (UNSAFE/SERVER/SECURE)
     */
    private fun computeSafeBaseDir(
        sourceFile: java.io.File?,
        outputFile: java.io.File?,
    ): java.io.File? {
        val sourceDir = sourceFile?.absoluteFile?.normalize()?.parentFile ?: return outputFile?.absoluteFile?.normalize()?.parentFile
        val outputDir = outputFile?.absoluteFile?.normalize()?.parentFile ?: return sourceDir
        var common = sourceDir.toPath()
        val target = outputDir.toPath()
        while (!target.startsWith(common)) {
            common = common.parent ?: return null
        }
        return common.toFile()
    }

    internal fun conversionRequest(
        backend: String,
        theme: DocumentTheme,
        format: DocumentFormat?,
        outputFile: java.io.File?,
        safeMode: SafeMode = SafeMode.SAFE,
        language: String = DocumentA11yAttributes.DEFAULT_LANGUAGE,
    ): AsciidoctorConversionRequest =
        AsciidoctorConversionRequest(
            backend = backend,
            safeMode = safeMode,
            outputFile = outputFile,
            attributes =
                DocumentA11yAttributes.forLanguage(language) +
                    if (format != null && !theme.isEmpty()) theme.toAttributes(format) else emptyMap(),
        )

    /**
     * Decides whether the conversion must be skipped (Ink Economy).
     *
     * @param source the AsciiDoc source file
     * @param output the existing output file (or absent)
     * @return true if the file exists and the source hash matches the hash stored in metadata
     */
    public fun shouldSkipConversion(
        source: DocumentSource,
        output: File,
    ): Boolean {
        if (!output.exists()) return false
        val expectedHash = sourceHash(source)
        val firstLines =
            output.bufferedReader().useLines { sequence ->
                sequence.take(3).joinToString("\n")
            }
        return firstLines.contains("$METADATA_MARKER $expectedHash")
    }

    /**
     * Computes the SHA-256 hash of the AsciiDoc source content.
     * Serves as the signature for invalidation (Ink Economy).
     */
    public fun sourceHash(source: DocumentSource): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest
            .digest(source.readText().toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    /**
     * Builds the metadata header inserted at the top of the output file.
     * Enables invalidation by source hash (Ink Economy).
     */
    public fun buildMetadataHeader(source: DocumentSource): String = "$METADATA_MARKER ${sourceHash(source)} -->\n"

    /**
     * Decides whether the conversion of a binary format (PDF, EPUB) must be skipped.
     *
     * For binary formats the hash cannot be inserted into the file itself.
     * A `<output>.sourcehash` sidecar file stores the source hash.
     *
     * @param source the AsciiDoc source file
     * @param output the existing binary output file (or absent)
     * @return true if the file exists, the sidecar exists and the hash matches
     */
    public fun shouldSkipBinaryConversion(
        source: DocumentSource,
        output: java.io.File,
    ): Boolean {
        if (!output.exists()) return false
        val sidecar = java.io.File(output.parentFile, output.name + BINARY_HASH_SUFFIX)
        if (!sidecar.exists()) return false
        val expectedHash = sourceHash(source)
        return sidecar.readText().trim() == expectedHash
    }

    /**
     * Writes the source hash to a `<output>.sourcehash` sidecar file.
     * Enables invalidation by source hash for binary formats (Ink Economy).
     *
     * @param source the AsciiDoc source file
     * @param output the binary output file
     */
    public fun writeBinaryMetadataHeader(
        source: DocumentSource,
        output: java.io.File,
    ) {
        val sidecar = java.io.File(output.parentFile, output.name + BINARY_HASH_SUFFIX)
        sidecar.writeText(sourceHash(source))
    }

    private const val BINARY_HASH_SUFFIX = ".sourcehash"
}
