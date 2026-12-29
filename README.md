<!-- master source — other languages are translations of this file -->
# document-gradle — Consumer Guide

> Cloneable consumer of the `document-gradle` plugin — create, enrich, validate, convert and publish AsciiDoc documents to HTML, PDF, EPUB, DocBook and ManPage through AsciidoctorJ, with a structured Book pipeline, translation pipeline and accessibility reporting.

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/document-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/document-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.document.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.document)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/document-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/document-gradle/actions/workflows/test.yml)
[![License](https://img.shields.io/github/license/cccp-education/document-gradle?label=License)](LICENSE)

- **Plugin version**: `2.0.0` · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.document`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4
- **Rendering**: AsciidoctorJ `3.0.1` — backends `html5`, `pdf` (`2.3.23`), `epub3` (`2.2.0`), `docbook5`, `manpage`; Asciidoctor Diagram `3.2.1` + PlantUML `1.2026.2`
- **Publication**: Maven Central **and** Gradle Plugin Portal — same commit, tag `vX.Y.Z`
- **Boundary**: **Document = WRITE + PUBLISH** (New Orleans borough, DAG N2). Codex (Brooklyn) = READ + RAG; plantuml-gradle (HTOWN) = diagram composition.

---

## What this repository is

This repository is a **consumer example**: the root build applies the published
plugin exactly as an external project would. The plugin itself lives in its own
**independent build** under [`document-plugin/`](document-plugin/README.md) (its
own wrapper, settings, version catalog, sources, tests and CI). The root never
builds the plugin: it consumes a published version.

```
.
├── build.gradle.kts              # consumer build — applies education.cccp.document
├── settings.gradle.kts           # rootProject.name = "document-gradle"
├── gradle/libs.versions.toml     # minimal consumer catalog (plugin version)
├── BACKLOG.adoc                  # borough backlog and remaining work
└── document-plugin/              # independent plugin build (see its README)
```

## Quick start

```bash
git clone <repository-url>
cd document-gradle

./gradlew tasks                       # the consumer build resolves the published plugin
```

To exercise a local build of the plugin instead of the published one:

```bash
cd document-plugin && ./gradlew publishToMavenLocal && cd ..
./gradlew tasks
```

## Consuming the plugin in a build script

### Gradle 9.9.4 buildscript note

The plugin classpath pulls `org.jetbrains:annotations` 26.0.2-1 (via koog) while
Gradle's embedded Kotlin pins it `strictly 13.0`. Add this force to your
consumer `build.gradle.kts` (same workaround as the other CCCP plugin consumers):

```kotlin
buildscript {
    configurations.all {
        resolutionStrategy {
            force("org.jetbrains:annotations:26.0.2-1")
        }
    }
}
```

### Minimal setup

```kotlin
plugins {
    id("education.cccp.document") version "2.0.0"
}

document {
    source.set(file("src/docs/article.adoc"))
    metadata {
        language.set("fr")
    }
    outputs {
        html.set(true)
        pdf.set(true)
        epub.set(true)
    }
}
```

Then run `./gradlew convertDocumentToHtml` (or `convertDocumentToPdf`,
`convertDocumentToEpub`, `convertDocumentToDocBook`, `convertDocumentToManPage`),
the compound `validateDocument` / `bookPipeline`, or
`reportDocumentAccessibility`.

## Tasks

| Task | Purpose |
|---|---|
| `generateDocument` | LLM-assisted AsciiDoc skeleton generation |
| `enrichDocument` | PlantUML blocks, images, includes, passthrough |
| `applyDocumentTemplate` | `{{variable}}` substitution (no LLM) |
| `translateDocument` / `translateDocumentBatch` | AsciiDoc translation pipeline (LLM) |
| `retranslateFrontmatter` | Frontmatter re-translation |
| `convertDocumentToHtml/Pdf/Epub/DocBook/ManPage` | AsciidoctorJ backends |
| `assembleBook` / `bookPipeline` | Scanned-content book assembly + full pipeline |
| `translateBook` / `translateBookAllLanguages` | Structured book translation (one / all languages) |
| `publishBookAllLanguages` | Publish every translated book into each requested format |
| `exportDeckHandout` | Deck AsciiDoc → trainer handout PDF/HTML (`GBL-035`) |
| `validateDocument` | Composite pre-flight: includeGuard + xref + security + htmlLint |
| `validateDocumentXref` / `validateDocumentEpub` / `validateDocumentPdf` | Dedicated xref / epubcheck / PDFBox audits |
| `lintHtmlDocument` / `verifyHtmlLinks` | Rendered-HTML navigability lint |
| `collectTableSemantics` | Opt-in typed table extraction (`table-semantics.json`) |
| `reportDocumentAccessibility` | Producer accessibility report (`a11y-report.json`) |
| `collectDocumentRetrieve` | N3 `metadata.json` + `composite-context.json` |
| `serializeDocumentConfig` / `deserializeDocumentConfig` | DSL round-trip |
| `releaseNotesGenerate` | git log → AsciiDoc/Markdown/JSON |
| `batchConvertDocuments` | Batch document conversion helper |

## Guards (typed enums)

The six guard knobs on the `converter { }` block are **typed enums**: they must
be imported in the consumer build script.

```kotlin
import education.cccp.document.epub.EpubValidationMode        // converter { epubCheck }
import education.cccp.document.pdf.PdfValidationMode          // converter { pdfCheck }
import education.cccp.document.security.IncludeGuardMode      // converter { includeGuard }
import education.cccp.document.validation.HtmlLinkLintMode    // converter { htmlLinkLint }
import education.cccp.document.xref.XrefValidationMode        // converter { xrefValidation }
import org.asciidoctor.SafeMode                // converter { safeMode }

document {
    source.set(file("src/docs/article.adoc"))
    converter {
        includeGuard   = IncludeGuardMode.STRICT
        xrefValidation = XrefValidationMode.LENIENT
        htmlLinkLint   = HtmlLinkLintMode.STRICT
        epubCheck      = EpubValidationMode.STRICT
        pdfCheck       = PdfValidationMode.STRICT
        safeMode       = SafeMode.SERVER
    }
}
```

Guard defaults: `safeMode = SafeMode.SAFE` and `includeGuard = IncludeGuardMode.LENIENT`
(warn + JSON report — opt out explicitly with `OFF` only for trusted content);
`xrefValidation`, `htmlLinkLint`, `epubCheck` and `pdfCheck` default to `OFF`
(no-op, backward-compatible).
Severity semantics for every guard: `OFF` (no-op), `LENIENT` (warn + JSON report),
`STRICT` (fail-fast `GradleException` after the report is written).

## Accessibility (DOC-A11Y / GBL-011-3)

The accessible text deliverables are **HTML** and **EPUB**; the **PDF is not
PDF/UA** and this limit is declared in every report (`pdf-not-tagged` +
`deliverables[].limits`) — never claim the PDF accessible.

- `:lang:` is injected from `metadata.language` (default `fr`) into HTML
  (`<html lang>`), EPUB XHTML (`xml:lang`/`lang`) and the OPF `dc:language`.
- After EPUB conversion, the producer guarantees every `<img>` carries an `alt`
  attribute (`alt=""` for a decorative image) and the OPF declares the EPUB 3
  accessibility metadata (`schema:accessMode`, `schema:accessibilityFeature`,
  `schema:accessibilityHazard`). The pass is idempotent.
- Tables with a header must be authored with Asciidoctor's `options="header"`
  so the `<th>` header cells exist; otherwise the audit reports
  `html-table-header-missing` / `epub-table-header-missing` as a warning.
- `reportDocumentAccessibility` scans `build/docs/document` and writes
  `a11y-report.json` (advisory by default; `-Pdocument.a11yStrict=true` fails on
  `ERROR` findings). The JSON shape is consumed by `academy`.

## Book pipeline (scanned content)

```
pages (codex OCR) + TOC + photos
   → assembleBook (BookTree, Matter, numbering, images, navigation)
   → translateBook / translateBookAllLanguages (domain book translation)
   → enrichDocument → convertDocumentToHtml / Pdf / Epub
   → publishBookAllLanguages (fan-out language × format)
   → collectDocumentRetrieve (metadata.json + composite-context.json for N3)
```

The assembled book follows the TOC structure (`:doctype: book`, `toc::[]`,
anchors `[[ref]]`) and never modifies the source AsciiDoc (boundary rule:
document consumes AsciiDoc read-only). See `BACKLOG.adoc` and `.agents/` for the
documented EPICs (`DOC-BOOK-*`, `DOC-TRANSLATE*`, `DOC-A11Y`, `DOC-SEMANTIC-TABLE`,
`DOC-SLD-1`).

## Precedence

CLI (`-Pdocument.xxx`) > DSL (`document { }` block) > convention (default).

## Contributing and links

- [Contributing guide](CONTRIBUTING.md) · [Code of Conduct](CODE_OF_CONDUCT.md) · [Security policy](SECURITY.md) · [Changelog](CHANGELOG.md)
- [Documentation sources](document-plugin/docs-site/index.adoc) — quickstart, task reference, accessibility, book, translation, validation, migration
- [Plugin internals guide](document-plugin/README.md) — module layout, contracts, release process
- Borough governance (`.adoc`): `document-plugin/.agents/` (`INDEX.adoc`, `BACKLOG.adoc`, `PROMPT_REPRISE.adoc`, `ARCHITECTURE_BOUNDARY.adoc`)
- Issues: <https://github.com/cccp-education/document-gradle/issues>
- License: Apache 2.0 (`LICENSE`)
