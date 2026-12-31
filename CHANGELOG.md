# Changelog

All notable changes to `education.cccp:document-plugin` are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/)
and the project adheres to [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Changed
- Re-pinned workspace catalogue to 0.0.281 and conventions workspace plugin to 0.0.62; locks refreshed.
- CNV-20.7 guard deduplication: removed the local `DocumentPluginPublicationTest`
  copy in favour of the convention `verifyPublishedPin` guard;
  `verifyNoGuardDuplication.enabled=true` is now durably activated in
  `gradle.properties`, and convention plugin substitution is declared inside
  `pluginManagement` so the guard task resolves from the conventions source.
- Durable activation of `verifyWorkspaceBomPin` and `verifyCentralPortalCentralized` guards.
- Adoption of the `education.cccp.build.borough.plugin` convention facade
  (CNV-27 rollout): `gradle-plugin`, `publishing`, `quality`, `lint`, `kover`
  and `hygiene` are composed through a single plugin id; `functional-test`,
  `cucumber`, `smoke` and `kover` remain explicit plugin declarations.

### Removed
- **Flat DSL removed (breaking, 2.0.0)** — the 26 legacy mirror properties on
  `DocumentExtension` (`enrichPlantUml`, `enrichImages`, `enrichPassthrough`,
  `bookPagesDir`, `bookPhotosDir`, `bookTitle`, `bookAuthor`, `bookTocFile`,
  `bookPdfsDir`, `bookValidationMode`, `bookMatterPolicy`, `bookMatterBreaks`,
  `bookNavigation`, `bookSourceLanguage`, `bookTargetLanguage`,
  `bookTranslateToAll`, `bookTargetLanguages`, `bookPublishFormats`,
  `bookPublishIncludeSource`, `safeMode`, `includeGuard`, `xrefValidation`,
  `tableSemantics`, `htmlLinkLint`, `epubCheck`, `pdfCheck`) were deprecated in
  0.1.0 and are removed. Use the nested `document { }` blocks (`enrich { }`,
  `book { }`, `converter { }`, `semantic { }`); CLI properties
  (`-Pdocument.*`) are unchanged. `api/document-plugin.api` regenerated.

### Fixed
- **Revue S-340** — static review of 0.1.0 and hygiene fixes (no public surface
  change): `CliGitLogParser` now bounds `git` with a 60 s timeout, drains
  stderr and logs non-zero exits; `PivotYamlParser` tolerates a malformed
  attribute line without a colon; the consumer root documents-site build runs
  with secure defaults (`SafeMode.SAFE` + `IncludeGuardMode.LENIENT`); the
  local version catalog drops dead duplicate entries; `mavenLocal()` is opt-in
  (`-PuseMavenLocal=true`) in the plugin build.

### Changed
- **Revue S-340** — CI hygiene: `verify-gradle-wrapper` is pinned by commit SHA
  (`conventions-gradle` `v0.0.55`), the coverage gate is manual
  (`workflow_dispatch`) and documented as measuring the unit suite only
  (`test`, 86.51 %); `codeql.yml` stays on pull requests as a documented OSS
  exception. Documentation resynchronised to `0.1.0` (READMEs, SECURITY,
  backlog, session prompt).

### Added
- **DOC-I18N-OUTPUT (DOC-OUT-3)** — shared LLM output safety verdict wired via
  `GuardedTranslationService` and the Ollama adapters
  (`codebase.i18n.TranslationSafetyWrapper`, `codebase-plugin 0.0.20`): a
  refusal, source-language residue, lost placeholder, truncation or
  `PreserveRule` violation becomes a `TranslationResult.Failure`, so the delta
  store keeps the owning block `PENDING` (never a fake `TRANSLATED`).
- **DOC-PRO-CI (P2-2)** — lightweight PR gate (`.github/workflows/pr-gate.yml`):
  `pull_request` on `main` with documentation `paths-ignore`, running static
  (`ci/run.sh fast`), unit (`ci/run.sh test`) and functional TestKit shards a/b,
  with JUnit report artifacts and summaries. Full matrix (`test.yml`) and
  publication remain `workflow_dispatch`/tag only — documented OSS exception
  preserving manual validation. Guarded by `PrGateWorkflowTest`.
- **DOC-PRO-QUALITY (P0-2)** — coverage gate ratcheted **70 % → 85 %** on
  production code only (`includedSourceSets = main`); CI measured **86.51 %**
  (missed=26 150, covered=167 755, run `51861197920`). Gradle-only classes
  (tasks, plugin/registrar wiring, DSL extensions) are explicitly excluded from
  the report, and the Kover report is scoped to the `test` + `functionalTest`
  tasks (sequential) so the aggregate/dedicated Cucumber tasks are not
  duplicated.
- **DOC-PRO-QUALITY (P1-5)** — public API contract: the `main` compilation runs
  in explicit API mode (`-Xexplicit-api=strict`: explicit visibility on every
  public declaration and explicit return types), and the published ABI is
  versioned in `api/document-plugin.api` by Kotlin's built-in ABI validation
  (`updateKotlinAbi` / `checkKotlinAbi`, wired into `check` and CI
  `ci/run.sh fast`). The built-in validator supersedes
  `binary-compatibility-validator` 0.18.2, which cannot read Java 25 class
  files (major version 69).
- **DOC-PRO-QUALITY (P1-5)** — `ConversionOptions` value object (theme,
  safeMode, language) and `@JvmOverloads` / options-object overloads on every
  `DocumentConverter` conversion entry point for Java callers.
- **DOC-PRO-SECURITY (P0-4)** — supply-chain hardening:
  - `gradle/verification-metadata.xml` (SHA-256 artifact verification) and
    `gradle.lockfile` / `settings-gradle.lockfile` (dependency locking).
  - CycloneDX SBOM of the published runtime surface (`cyclonedxDirectBom`,
    `build/reports/sbom/document-plugin.cdx.json` + `.xml`, CI job `SBOM`,
    required before the tag release job).
- **DOC-PRO-RELEASE (P2-3)** — the tag release job creates/updates the GitHub
  Release (body from `CHANGELOG.md`) and attaches the CycloneDX SBOM as
  `document-plugin-X.Y.Z.cdx.json`; SemVer and release procedure documented in
  `CONTRIBUTING.md`.
- **DOC-PRO-RELEASE (P2-4)** — automated dependency license audit in CI:
  `ci/license-audit.sh` reads the runtime CycloneDX SBOM (license metadata
  resolution enabled), enforces `ci/license-allowlist.txt` and reviewed
  no-license exemptions (`ci/license-exceptions.txt`), and fails on any
  disallowed or missing license. Wired as the `Audit dependency licenses` step
  of the `SBOM` CI job (`ci/run.sh licenseAudit`).
- **DOC-PRO-RELEASE (P2-4)** — SPDX/Apache-2.0 header on every Kotlin source
  (Spotless `spotlessCheck` in CI `fast`, header template in
  `gradle/license-header.txt`), `NOTICE` file, license policy documented in
  `CONTRIBUTING.md`.
- **DOC-PRO-CI (P2-5) / DOC-TEST-PERF (US-6)** — observability: every test
  job uploads JUnit XML + HTML reports (`test-reports-<job>`) and appends a
  markdown test summary (tests, failures, errors, skipped, duration) to the
  GitHub run summary (`ci/test-report.sh`).

### Changed
- **DOC-PRO-CI (P2-6, breaking — 0.1.0)** — package root renamed from `document`
  to `education.cccp.document` (all subpackages included). The Gradle plugin id
  `education.cccp.document` and the `document { }` DSL are unchanged; update
  Kotlin/Java imports and programmatic consumers. `api/document-plugin.api`
  regenerated. Migration guide updated (`docs-site/migration.adoc`).
- **DOC-PRO-ARCH (P1-3)** — the AsciidoctorJ instance is now owned by the Gradle
  `BuildService` `AsciidoctorBuildService` (one per build, closed when the build
  ends) instead of the daemon-wide `AsciidoctorHolder` singleton. Every
  conversion task (`convertDocumentTo*`, `exportDeckHandout`,
  `publishBookAllLanguages`, `batchConvertDocuments`) and `collectTableSemantics`
  inject the service via `usesService`; direct library callers keep the
  `DocumentConverter` API through a standalone runtime. The runtime factory is
  constructor-injected (`AsciidoctorRuntime`) — the mutable test provider is
  removed.
- **DOC-PRO-SECURITY (P0-3)** — secure defaults: `safeMode` now defaults to
  `SafeMode.SAFE` (was `UNSAFE`) and `includeGuard` to `IncludeGuardMode.LENIENT`
  (was `OFF`); permissive behavior is an explicit opt-out. `SECURITY.md`,
  `docs-site/validation.adoc`, `migration.adoc` updated.
- **DOC-PRO-ARCH (P1-2)** — flat mirror DSL properties (`enrichPlantUml`,
  `book*`, `safeMode`, `includeGuard`, `xrefValidation`, `tableSemantics`,
  `htmlLinkLint`, `epubCheck`, `pdfCheck`) are `@Deprecated`; internal task
  wiring now reads the nested `document { }` blocks (canonical), while the flat
  properties remain supported as deprecated input aliases until the next major.
  Migration guide updated (`docs-site/migration.adoc`).

### Fixed
- **DOC-PRO-RELEASE (P0-5)** — the tag release job now publishes to the Gradle
  Plugin Portal through `ci/run.sh publish` (the plugin build) instead of
  invoking `publishPlugins` on the consumer root build.
- **`batchConvertDocuments`** now performs real AsciidoctorJ conversions
  (HTML/PDF/EPUB/DocBook/ManPage) with source-hash idempotence instead of
  copying the AsciiDoc source into `.html`/`.pdf` files. Functional test
  asserts real HTML and `%PDF` output.
- **DOC-PRO-DOCS (P1-7)** — documentation site build (`buildDocsSite` in the
  root consumer build, CI job `Docs site`, artifact `docs-site-html`) and
  Dokka API reference (`dokkaGeneratePublicationHtml`, CI job `API docs`,
  artifact `dokka-html`).

## [0.0.49] - 2026-12-24

### Added
- **DOC-A11Y / GBL-011-3** — accessible text deliverables:
  - `:lang:` injected from `metadata.language` (default `fr`) in HTML, EPUB,
    DocBook and ManPage conversions.
  - `EpubAccessibilityEnhancer` (idempotent) adds `alt=""` on images without
    alt, fallback `lang`/`xml:lang`, and EPUB 3 accessibility metadata in the
    OPF (`schema:accessMode`, `schema:accessModeSufficient`,
    `schema:accessibilityFeature`, `schema:accessibilityHazard`).
  - PDF limits declared in the report (`pdf-not-tagged` + `limits`).
  - BDD `@a11y` scenarios (`a11yCucumberTest`, shard d).
- `ConvertDocumentTask.metaLanguage` input (default `fr`, driven by
  `metadata.language` / `-Pdocument.metaLanguage`); `ExportDeckHandoutTask`
  and `PublishBookAllLanguagesTask` propagate the book language.
- README consumer guide and plugin internals guide.

### Changed
- Consumer root example aligned to `0.0.49` with the Gradle 9.9.4 buildscript
  force (`annotations` 26.0.2-1, `kotlin-stdlib` 2.5.0).

## [0.0.48] - 2026-12-22

### Added
- `exportDeckHandout` (`ExportDeckHandoutTask`, `DeckHandoutPlanner`): slide
  deck AsciiDoc → trainer handout PDF/HTML, no slider dependency.

## [0.0.47] - 2026-12-18

### Fixed
- Issue #5 — build-time platform no longer leaks `kotlin-stdlib` onto the
  consumer buildscript classpath (`compileOnly` platform).

## [0.0.44] - 2026-12-11

### Added
- DOC-TRANSLATION-PIPELINE phase 3 — code-comment translation: only comments
  of `[source]` blocks are sent to the model, code reinjected byte-identically
  with a reinjection guard; unsupported language keeps `PRESERVED`.

For earlier releases see the session reports in
`document-plugin/.agents/sessions/` and the release notes generator
(`releaseNotesGenerate`).
