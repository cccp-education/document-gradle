// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.ValidationMode
import education.cccp.document.batch.BatchDsl
import education.cccp.document.epub.EpubValidationMode
import education.cccp.document.pdf.PdfValidationMode
import education.cccp.document.security.IncludeGuardMode
import education.cccp.document.semantic.TableSemanticsMode
import education.cccp.document.template.TemplateDsl
import education.cccp.document.translation.TranslationDsl
import education.cccp.document.validation.HtmlLinkLintMode
import education.cccp.document.xref.XrefValidationMode
import org.asciidoctor.SafeMode
import org.gradle.api.Action
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

/**
 * Gradle extension `document { }` — entry point of the document DSL (DOC-12 unified).
 *
 * Pattern: abstract class + lazy Property<T> (planner/codebase pattern).
 * Precedence order: CLI (-P) > DSL (document { } block) > convention (default).
 *
 * DOC-12 — Unified DSL adds three nested blocks on top of the legacy flat
 * properties (kept for backward compatibility with DOC-9/DOC-10/DOC-11 wiring):
 *
 * ```
 * document {
 *     source.set(file("src/docs/book.adoc"))
 *     enrich {
 *         plantuml.set(true)
 *         images.set(true)
 *         passthrough.set(true)
 *     }
 *     outputs {
 *         html.set(true)
 *         pdf.set(true)
 *         epub.set(true)
 *     }
 *     theme {
 *         pdfTheme.set(file("theme.yml"))
 *         htmlStylesheet.set(file("style.css"))
 *     }
 *     metadata {
 *         title.set("My Book")
 *         author.set("Author")
 *         language.set("fr")
 *     }
 * }
 * ```
 */
public abstract class DocumentExtension {
    public abstract val source: RegularFileProperty
    public abstract val outputDir: DirectoryProperty
    public abstract val formats: ListProperty<DocumentFormat>
    public abstract val pdfTheme: RegularFileProperty
    public abstract val htmlStylesheet: RegularFileProperty

    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val enrichPlantUml: Property<Boolean>

    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val enrichImages: Property<Boolean>

    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val enrichPassthrough: Property<Boolean>

    /** AI generation prompt (DOC-2). When set, generateDocument invokes the LLM. */
    public abstract val prompt: Property<String>

    /** LLM mode: "ollama" (default, production) or "fake" (tests, no network). */
    public abstract val llmMode: Property<String>

    /** Optional system prompt (workspace AsciiDoc conventions). */
    public abstract val systemPrompt: Property<String>

    /** Visual theme (DOC-10) — EPUB stylesheet. */
    public abstract val epubStylesheet: RegularFileProperty

    /** Visual theme (DOC-10) — logo image for the PDF (cover image). */
    public abstract val logo: RegularFileProperty

    /** Book pipeline (DOC-11) — directory of OCR-ed AsciiDoc pages. */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookPagesDir: DirectoryProperty

    /** Book pipeline (DOC-11) — directory of original page photos. */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookPhotosDir: DirectoryProperty

    /** Book pipeline (DOC-11) — book title. */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookTitle: Property<String>

    /** Book pipeline (DOC-11) — book author. */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookAuthor: Property<String>

    /** Book pipeline (DOC-BOOK-VALIDATE-2) — table of contents file (AsciiDoc). */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookTocFile: RegularFileProperty

    /** Book pipeline (DOC-BOOK-VALIDATE-2) — directory of original scanned PDFs. */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookPdfsDir: DirectoryProperty

    /** Book pipeline (DOC-BOOK-VALIDATE-2) — validation strictness for [assembleBook]. */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookValidationMode: Property<ValidationMode>

    /** Book pipeline (DOC-BOOK-MATTER) — matter policy resolution mode for [assembleBook]. */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookMatterPolicy: Property<MatterPolicyMode>

    /** Book pipeline (DOC-BOOK-MATTER) — emit hard page breaks at matter transitions (opt-in). */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookMatterBreaks: Property<Boolean>

    /** Book pipeline (DOC-BOOK-CONSISTENCY-B6) — emit previous / next cross-references (opt-in). */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookNavigation: Property<Boolean>

    /** Book pipeline (DOC-BOOK-TRANSLATE) — language the scanned book is written in. */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookSourceLanguage: Property<String>

    /** Book pipeline (DOC-BOOK-TRANSLATE) — language `translateBook` produces (blank = no translation). */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookTargetLanguage: Property<String>

    /** Book pipeline (DOC-BOOK-MULTILANG) — expand the plan to the whole LanguageCatalog minus the source. */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookTranslateToAll: Property<Boolean>

    /** Book pipeline (DOC-BOOK-MULTILANG) — explicit target-language subset (takes precedence). */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookTargetLanguages: ListProperty<String>

    /** Book pipeline (DOC-BOOK-PUBLISH) — output formats for `publishBookAllLanguages`. */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookPublishFormats: ListProperty<String>

    /** Book pipeline (DOC-BOOK-PUBLISH US-5) — also publish the assembled source book (opt-in). */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val bookPublishIncludeSource: Property<Boolean>

    /**
     * AsciidoctorJ safe-mode guard applied to every conversion (DOC-CR3-2).
     * [SafeMode.SAFE] by default. Mirrors [converter].safeMode.
     */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val safeMode: Property<SafeMode>

    /**
     * Include-path guard strictness applied to every conversion (DOC-CR4).
     * [IncludeGuardMode.LENIENT] by default (warn + report). Mirrors
     * [converter].includeGuard.
     */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val includeGuard: Property<IncludeGuardMode>

    /**
     * Cross-reference validation strictness applied to every conversion (DOC-XREF-VALIDATE).
     * [XrefValidationMode.OFF] by default (backward-compatible). Mirrors [converter].xrefValidation.
     */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val xrefValidation: Property<XrefValidationMode>

    /**
     * Nested DSL block `enrich { }` (DOC-12). Concrete val initialised in the
     * plugin registration via the [org.gradle.api.model.ObjectFactory]. The
     * concrete [DocumentEnrichDsl] exposes its properties as `val` so the
     * Kotlin DSL resolves `plantuml`, `images`, `passthrough` inside the
     * block without managed-type accessor generation.
     */
    public lateinit var enrich: DocumentEnrichDsl
        private set

    /**
     * Nested DSL block `outputs { }` (DOC-12).
     */
    public lateinit var outputs: DocumentOutputsDsl
        private set

    /**
     * Nested DSL block `metadata { }` (DOC-12).
     */
    public lateinit var metadata: DocumentMetadataDsl
        private set

    /**
     * Nested DSL block `releaseNotes { }` (DOC-8) — git log → AsciiDoc.
     */
    public lateinit var releaseNotes: ReleaseNotesDsl
        private set

    /**
     * Nested DSL block `book { }` (DOC-12 extension — book pipeline DOC-11).
     */
    public lateinit var book: BookDsl
        private set

    /**
     * Nested DSL block `template { }` (DOC-13 — AsciiDoc template substitution).
     */
    public lateinit var template: TemplateDsl
        private set

    public lateinit var batch: BatchDsl
        private set

    public lateinit var translation: TranslationDsl
        private set

    /**
     * Nested DSL block `converter { }` (DOC-CR3-2).
     */
    public lateinit var converter: ConverterDsl
        private set

    /**
     * Nested DSL block `verification { }` (DOC-HTML-LINT extension).
     */
    public lateinit var verification: VerificationDsl
        internal set

    /**
     * Nested DSL block `semantic { }` (EPIC DOC-SEMANTIC-TABLE, US-3).
     * Declares the consumer schemas projected from annotated tables.
     */
    public lateinit var semantic: SemanticDsl
        private set

    /**
     * Semantic lifting strictness (EPIC DOC-SEMANTIC-TABLE, US-3). [TableSemanticsMode.OFF]
     * by default (backward-compatible, zero AST read). Mirrors [semantic].tableSemantics.
     */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val tableSemantics: Property<TableSemanticsMode>

    /**
     * HTML link linting mode (DOC-HTML-LINT). Mirrors [converter].htmlLinkLint.
     */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val htmlLinkLint: Property<HtmlLinkLintMode>

    /**
     * EPUB (epubcheck) validation strictness for the converted artifact
     * (DOC-EPUBCHECK). [EpubValidationMode.OFF] by default (backward-compatible).
     * Mirrors [converter].epubCheck.
     */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val epubCheck: Property<EpubValidationMode>

    /**
     * PDF (PDFBox) structural validation strictness for the converted artifact
     * (DOC-PDF-CHECK). [PdfValidationMode.OFF] by default (backward-compatible).
     * Mirrors [converter].pdfCheck.
     */
    @Deprecated("Use the nested document { ... } DSL block instead (see docs-site/migration.adoc); flat properties will be removed in the next major.")
    public abstract val pdfCheck: Property<PdfValidationMode>

    internal fun initNested(
        enrich: DocumentEnrichDsl,
        outputs: DocumentOutputsDsl,
        metadata: DocumentMetadataDsl,
        releaseNotes: ReleaseNotesDsl,
        book: BookDsl,
        template: TemplateDsl,
        batch: BatchDsl,
        translation: TranslationDsl,
        converter: ConverterDsl,
        verification: VerificationDsl,
        semantic: SemanticDsl,
    ) {
        this.enrich = enrich
        this.outputs = outputs
        this.metadata = metadata
        this.releaseNotes = releaseNotes
        this.book = book
        this.template = template
        this.batch = batch
        this.translation = translation
        this.converter = converter
        this.verification = verification
        this.semantic = semantic
    }

    /**
     * Nested DSL block `theme { }` for visual theming (DOC-10).
     */
    public fun theme(action: Action<DocumentExtension>) {
        action.execute(this)
    }

    /**
     * Nested DSL block `enrich { }` (DOC-12).
     */
    public fun enrich(action: Action<DocumentEnrichDsl>) {
        action.execute(enrich)
    }

    /**
     * Nested DSL block `outputs { }` (DOC-12).
     */
    public fun outputs(action: Action<DocumentOutputsDsl>) {
        action.execute(outputs)
    }

    /**
     * Nested DSL block `metadata { }` (DOC-12).
     */
    public fun metadata(action: Action<DocumentMetadataDsl>) {
        action.execute(metadata)
    }

    /**
     * Nested DSL block `releaseNotes { }` (DOC-8).
     */
    public fun releaseNotes(action: Action<ReleaseNotesDsl>) {
        action.execute(releaseNotes)
    }

    /**
     * Nested DSL block `book { }` (DOC-12 extension — book pipeline DOC-11).
     */
    public fun book(action: Action<BookDsl>) {
        action.execute(book)
    }

    /**
     * Nested DSL block `template { }` (DOC-13 — AsciiDoc template substitution).
     */
    public fun template(action: Action<TemplateDsl>) {
        action.execute(template)
    }

    public fun batch(action: Action<BatchDsl>) {
        action.execute(batch)
    }

    public fun translation(action: Action<TranslationDsl>) {
        action.execute(translation)
    }

    /**
     * Nested DSL block `converter { }` (DOC-CR3-2).
     */
    public fun converter(action: Action<ConverterDsl>) {
        action.execute(converter)
    }

    /**
     * Nested DSL block `semantic { }` (EPIC DOC-SEMANTIC-TABLE, US-3).
     */
    public fun semantic(action: Action<SemanticDsl>) {
        action.execute(semantic)
    }

    public fun formats(vararg formats: DocumentFormat) {
        this.formats.set(formats.toList())
    }
}
