<!-- master source — other languages are translations of this file -->
# document-gradle — Plugin Internals

> Developer & contributor guide for the `document-plugin` Gradle plugin.

[![Maven Central](https://img.shields.io/maven-central/v/education.cccp/document-plugin.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/education.cccp/document-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.document.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.document)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/document-gradle/test.yml?branch=main&label=tests)](https://github.com/cccp-education/document-gradle/actions/workflows/test.yml)
[![License](https://img.shields.io/github/license/cccp-education/document-gradle?label=License)](../LICENSE)

- **Version**: `0.1.0` (derived from `ws.versions.document.plugin`) · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.document`
- **Toolchain**: Java 25 · Kotlin 2.5.0 · Gradle 9.9.4
- **Build conventions**: `education.cccp.build.*` `0.0.33`
- **Rendering**: AsciidoctorJ `3.0.1` (html5, pdf `2.3.23`, epub3 `2.2.0`, docbook5, manpage) · Diagram `3.2.1` + PlantUML `1.2026.2`
- **Build**: `./gradlew build -x test` · **Tests** (CI): `test` + `functionalTest` + `smokeTest` + 34 focused Cucumber runners
- **Consumer guide**: [../README.md](../README.md)

---

## Module layout

```
document-plugin/                   # autonomous build (wrapper, settings, catalog)
├── build.gradle.kts               # plugin definition, publication, tests, smoke
├── settings.gradle.kts            # channel-aware ws catalog pin (0.0.264)
├── gradle/libs.versions.toml      # local version catalog
└── src/
    ├── main/kotlin/education/cccp/document/
    │   ├── DocumentPlugin.kt      # plugin entry point — registers extensions + tasks
    │   ├── DocumentExtension.kt   # typed `document { }` DSL (legacy flat + nested blocks)
    │   ├── DocumentConverter.kt   # AsciidoctorJ adapter (theme, language, EPUB enhancement)
    │   ├── ConvertDocumentTask.kt # convertDocumentToHtml/Pdf/Epub/DocBook/ManPage
    │   ├── a11y/                  # DOC-A11Y report, HTML/EPUB inspectors, EPUB enhancer
    │   ├── batch/                 # batchConvertDocuments helper
    │   ├── epub/                  # epubcheck adapter + report
    │   ├── pdf/                   # PDFBox adapter + report
    │   ├── generation/            # LLM-assisted generateDocument (koog + langchain4j)
    │   ├── rag/                   # retrieval context for generation
    │   ├── releasenotes/          # releaseNotesGenerate (asciidoc / markdown / json)
    │   ├── security/              # include guard + security policy
    │   ├── semantic/              # opt-in typed table extraction (AST)
    │   ├── template/              # applyDocumentTemplate
    │   ├── translation/           # translateDocument, book translation, pipeline
    │   ├── validation/            # validateDocument composite + HTML lint
    │   └── xref/                  # xref validation
    ├── test/                      # JUnit5 unit tests + Cucumber features/steps
    │   └── resources/features/    # 34 feature files (@a11y, @book-*, @xref-*, …)
    └── functionalTest/            # GradleTestKit functional tests + smoke fixture
```

## Consumed artefacts (N0 / N1 → N2)

- `workspace-catalog` `0.0.264` (channel-aware, Central by default) provides
  `ws.*` dependencies; the plugin **version is derived** from
  `ws.versions.document.plugin` and guarded by `DocumentPluginPublicationTest`
  (build == published catalog == local catalog).
- `workspace-bom` `0.0.264` is pinned as a `platform` (Central channel) for
  third-party alignment (Kotlin 2.5.0, Jackson 2.21.2, koog 1.3.0,
  langchain4j 1.22.0, …).
- Contracts `plantuml-contracts`, `i18n-contracts`,
  `opencode-session-contracts`, `pipeline-contracts` (N0, resolved from the
  workspace catalog pin).
- Composition only (compileOnly, no cycle): `planner-plugin` (LLM bridge) and
  `plantuml-plugin` (diagram composition). No direct dependency on `codex`
  (parallel N2, boundary: AsciiDoc on disk is the only bridge).

## Key dependencies

`gradle/libs.versions.toml` (version refs resolved from the catalog/BOM):

- **AsciidoctorJ** `3.0.1`, **diagram** `3.2.1`, **diagram-plantuml** `1.2026.2`,
  **pdf** `2.3.23`, **epub3** `2.2.0`
- **koog** `1.3.0` + **langchain4j-ollama** `1.22.0` — generation / translation
- **Jackson** `2.21.2`, **PDFBox** `3.0.4`, **epubcheck** `5.2.1`,
  **kotlinx-coroutines** `1.10.2`, **slf4j** `2.0.17` + **logback** `1.5.32`
- Test stack: **JUnit5** + **AssertJ** `3.27.7` + **Mockito Kotlin** `6.2.3`
  + **Cucumber** `7.34.3` + **GradleTestKit** (functional)

## Tasks

| Task | Group | Purpose |
|---|---|---|
| `generateDocument` | document | LLM-assisted AsciiDoc skeleton (or copy when no prompt) |
| `enrichDocument` | document | PlantUML blocks, images, includes, passthrough |
| `applyDocumentTemplate` | document | `{{variable}}` substitution (no LLM) |
| `translateDocument` / `translateDocumentBatch` | document | AsciiDoc translation pipeline (LLM) |
| `retranslateFrontmatter` | document | Frontmatter re-translation |
| `convertDocumentToHtml/Pdf/Epub/DocBook/ManPage` | document | AsciidoctorJ backends |
| `assembleBook` | document | Assemble OCR-ed pages + TOC into a structured book |
| `translateBook` / `translateBookAllLanguages` | document | Domain-level book translation |
| `publishBookAllLanguages` | document | Fan-out language × format publication |
| `bookPipeline` | document | Compound assemble → translate → enrich → convert → collect |
| `exportDeckHandout` | document | Deck AsciiDoc → trainer handout PDF/HTML (`GBL-035`) |
| `validateDocument` | document | Composite pre-flight (include guard, xref, security, html lint) |
| `validateDocumentXref` / `validateDocumentEpub` / `validateDocumentPdf` | verification | Dedicated audits (xref, epubcheck, PDFBox) |
| `lintHtmlDocument` / `verifyHtmlLinks` | verification | Rendered HTML navigability lint |
| `collectTableSemantics` | document | Opt-in typed table extraction → `table-semantics.json` |
| `reportDocumentAccessibility` | document | Producer a11y report → `a11y-report.json` |
| `collectDocumentRetrieve` | document | N3 `metadata.json` + `composite-context.json` |
| `serializeDocumentConfig` / `deserializeDocumentConfig` | document | DSL round-trip |
| `releaseNotesGenerate` | document | git log → AsciiDoc/Markdown/JSON |
| `batchConvertDocuments` | document | Batch conversion helper |

## Key runtime contracts

- **Boundary**: Document consumes AsciiDoc **read-only** (never modifies the
  source). Codex = READ + RAG, Document = WRITE + PUBLISH; no `document → codex`
  dependency.
- **Ink Economy Law**: conversion idempotence by source hash — text formats
  carry an in-band metadata header, binary formats (PDF/EPUB) carry a
  `<output>.sourcehash` sidecar; an unchanged source is skipped.
- **Configuration cascade**: CLI `-Pdocument.xxx` > DSL `document { }` >
  convention (resolved inside task configuration actions, not eager project
  reads).
- **Guards** (typed enums; secure defaults `includeGuard = LENIENT`,
  `safeMode = SAFE`, other guards `OFF`): `IncludeGuardMode` (include audit),
  `XrefValidationMode` (unresolved `<<id>>`/`xref:`), `HtmlLinkLintMode`
  (rendered HTML dead anchors), `EpubValidationMode` (epubcheck),
  `PdfValidationMode` (PDFBox load/pages/extractable text), `SafeMode`
  (AsciidoctorJ), plus `DocumentSecurityPolicy` coherence advice.
- **Book domain**: `BookTreeBuilder` (TOC → tree), `BookLayout` (Matter
  FRONT/BODY/BACK, numbering, anchors, images, opt-in navigation), `BookAssembler`,
  `BookValidator` (LENIENT/STRICT validation reports).
- **Translation**: `DocumentTranslator` + `ContentTranslationService` (pivot
  blocks, `PENDING` on failure, source-fallback guard, non-latin script guard,
  code comments-only translation with byte-identical code, table/plantuml
  validation).
- **Semantic tables (opt-in)**: `[semantic=<name>]` or `[.semantic-<name>]`
  annotation + consumer-provided schema (`semantic { schema("…") { column(…) } }`);
  the plugin carries **no domain vocabulary**.
- **Accessibility (DOC-A11Y / GBL-011-3)**: `:lang:` injected from
  `metadata.language` (default `fr`); EPUB post-processing
  (`EpubAccessibilityEnhancer`) adds `alt=""` on images without alt and the
  EPUB 3 accessibility metadata in the OPF (idempotent, `mimetype` first
  stored); PDF is declared **not PDF/UA** (`pdf-not-tagged` + `limits`);
  `reportDocumentAccessibility` is advisory by default
  (`-Pdocument.a11yStrict=true` fails on `ERROR`).
- **Publication guards**: version derived from the catalog (no duplicated
  literal), channel-projected BOM platform (Central default; `jitpack` is the
  disabled fallback channel, kept on purpose),
  `DocumentPluginPublicationTest` (4 guards), `guardsTest` scope.
- **Ollama constraint (global)**: ports `11434–11436` forbidden; rotate over
  `11437–11465`; authorized models `gpt-oss:120b-cloud`, `gemma4:31b-cloud`,
  `deepseek-v4.1-flash:cloud` (exception `11434` for documented dogfooding).

## Test matrix & CI

`Local = Build, Tests = CI` — local commands are limited to compilation,
`ktlintCheck`, `validatePlugins`, `assemble` (and `publishToMavenLocal` when
needed). CI is **manual** (`workflow_dispatch`) and runs:

- `static` — `ci/run.sh fast` (`ktlintCheck`, `validatePlugins`, `verifyChannel`)
- `unit` — `test`
- `functional` ×2 shards — GradleTestKit functional tests
- `bdd` ×5 shards (a–e) — 34 focused Cucumber runners (partition guarded by
  `CucumberShardPartitionTest`, aggregate `cucumberTest` kept out of `check`)
- `smoke` — `ci/run.sh smoke` (`smokeTest`, deliverable usage proof, `@Tag("smoke")`)
- `publish-local` — `ci/run.sh publish` (POM check)
- `publish` — tag `v*` only (`ci/run.sh publish` with `CCCP_PUBLISH=true`)

Scripts: `ci/run.sh fast|test|guards|smoke|publish`. Reports land in
`build/docs/document/` (`*-validation-report.json`, `table-semantics.json`,
`a11y-report.json`, `metadata.json`, `composite-context.json`).

## Release process

1. Feature/fix validated on `main` by a green manual CI run.
2. `workspace-bom`: `./gradlew workspaceBump -Pworkspace.bump=document-plugin,workspace-bom -Pworkspace.confirmBump=true -Pworkspace.releaseReason="…"`, publish catalogue/BOM (Central), wait propagation.
3. Re-pin `workspace-catalog`/`workspace-bom` + local toml `document` version in this repo.
4. Push annotated tag `vX.Y.Z`; CI tag run publishes Central
   (`publishAggregationToCentralPortal`); `./gradlew publishPlugins` publishes
   the Gradle Plugin Portal (same commit/tag).
5. Verify propagation (POM/JAR/marker 200), then close the train
   (`workspaceLock`, `workspaceTrainPlan`, locks and guards in `workspace-bom`).

## Governance

Borough docs (`.adoc`, French) live in `.agents/`: `INDEX.adoc` (roadmap /
status), `BACKLOG.adoc` (remaining work), `PROMPT_REPRISE.adoc` (session
continuation), `ARCHITECTURE_BOUNDARY.adoc`, `SESSION_CHECKLIST.adoc`,
per-session reports under `.agents/sessions/`. Absolute rules: `AGENT.adoc`.
