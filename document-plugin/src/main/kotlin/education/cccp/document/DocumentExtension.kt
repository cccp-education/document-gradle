// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.batch.BatchDsl
import education.cccp.document.template.TemplateDsl
import education.cccp.document.translation.TranslationDsl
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
 * DOC-12 — Unified DSL: configuration lives in the nested blocks
 * (`enrich { }`, `outputs { }`, `theme { }`, `metadata { }`, `book { }`,
 * `converter { }`, `semantic { }`, ...). The legacy flat mirror properties
 * were removed in 2.0 (breaking change, see docs-site/migration.adoc).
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
     * Nested DSL block `reader { }` (GBL-016 US-6) — engine-neutral AsciiDoc
     * reader for structure diagnostics (renderer stays AsciidoctorJ).
     */
    public lateinit var reader: ReaderDsl
        private set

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
        reader: ReaderDsl,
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
        this.reader = reader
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

    /**
     * Nested DSL block `reader { }` (GBL-016 US-6).
     */
    public fun reader(action: Action<ReaderDsl>) {
        action.execute(reader)
    }

    public fun formats(vararg formats: DocumentFormat) {
        this.formats.set(formats.toList())
    }
}
