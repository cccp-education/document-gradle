# Contributing to document-gradle

Thanks for your interest! This repository hosts the `education.cccp.document`
Gradle plugin (AsciiDoc creation, enrichment, validation, multi-format
conversion and publication) plus its cloneable consumer example at the root.

## Local workflow (Local = Build, Tests = CI)

The project follows the workspace policy: the workstation compiles and builds,
the CI matrix runs the test suites (manual `workflow_dispatch` / tag release,
see `.github/workflows/test.yml`).

```bash
# consumer build (applies the published plugin)
./gradlew help

# plugin build
cd document-plugin
./gradlew compileKotlin compileTestKotlin compileFunctionalTestKotlin
./gradlew ktlintCheck validatePlugins
./gradlew build -x test
```

Tests (JUnit5 unit + GradleTestKit functional + Cucumber BDD) run in CI; a PR
must be green on the CI checks before merge. You can run a focused task
locally if you need to debug, but do not rely on local suites for validation.

## Content corpus tests (opt-in)

A few tests exercise the real scanned-content corpus (`office/metiers/FPA`),
which is **not** part of this public repository. They self-skip when absent.
To run them locally, point the build at your corpus:

```bash
./gradlew test -Pdocument.corpus.dir=/path/to/office/metiers/FPA
# or export DOCUMENT_CORPUS_DIR=/path/to/office/metiers/FPA
```

## Test reports and KPIs

Every test job (`Unit`, `Functional`, `BDD`, `Smoke`) uploads its JUnit XML
and HTML reports as workflow artifacts (`test-reports-<job>`) and appends a
markdown summary (tests, failures, errors, skipped, duration) to the GitHub
run summary via `ci/test-report.sh <results-dir> <label>`. The script can be
run locally on any `build/test-results` directory.

## Documentation site and API reference

- **Documentation site** — AsciiDoc sources live in `document-plugin/docs-site/`.
  The root consumer build converts them to HTML (dogfooding the plugin):
  `./gradlew buildDocsSite` → `build/docs-site/*.html` (CI job `Docs site`,
  artifact `docs-site-html`).
- **API reference** — Dokka HTML: `cd document-plugin &&
  ./gradlew dokkaGeneratePublicationHtml` → `document-plugin/build/dokka/html/`
  (CI job `API docs`, artifact `dokka-html`). Run it via `ci/run.sh dokka`.

## Supply chain (verification, locking, SBOM)

The `document-plugin` build is hardened for supply-chain integrity:

- `document-plugin/gradle/verification-metadata.xml` pins the SHA-256 checksum
  of every resolved artifact. Gradle checks it on every invocation; never
  disable dependency verification.
- `document-plugin/gradle.lockfile` and `document-plugin/settings-gradle.lockfile`
  pin the resolved versions of every configuration (including the workspace
  catalog), so a build cannot silently pick a different transitive version.
- `cyclonedxDirectBom` generates a CycloneDX SBOM of the published runtime
  surface (`build/reports/sbom/document-plugin.cdx.json` + `.xml`, CI job
  `SBOM`). License metadata resolution is enabled so each component carries its
  POM licenses. Run it locally with `cd document-plugin && ../ci/run.sh sbom` or
  `./gradlew cyclonedxDirectBom`.
- `ci/license-audit.sh` (CI job `SBOM`, `ci/run.sh licenseAudit`) audits the
  SBOM against `ci/license-allowlist.txt`; reviewed no-license exemptions live
  in `ci/license-exceptions.txt`. The audit fails on any disallowed or missing
  license. Run it locally after generating the SBOM with
  `cd document-plugin && ../ci/run.sh licenseAudit`.

`<verify-metadata>false</verify-metadata>` is intentional: artifact checksums
are enforced, metadata files (POM / Gradle Module Metadata) are not, so the
same metadata works both locally (where `mavenLocal()` may serve a locally
published POM) and in CI (remote repositories).

When you bump a dependency or the `workspace-bom` / `workspace-catalog` pin,
refresh the supply-chain files **in the same commit**:

```bash
cd document-plugin
./gradlew dependencies --write-locks
./gradlew --write-verification-metadata sha256 dependencies
sed -i 's|<verify-metadata>true</verify-metadata>|<verify-metadata>false</verify-metadata>|' \
  gradle/verification-metadata.xml
```

Review the diff: only the bumped artifacts should change. The CI `unit` job
proves the verification metadata and lockfiles are in sync with the resolved
graph (a stale lockfile fails resolution; a missing checksum fails verification).

## Releasing and versioning

- Versions follow **SemVer** (`MAJOR.MINOR.PATCH`); the version is derived from
  the published workspace catalog (`ws.versions.document.plugin`), or overridden
  on the tag via `-Pversion`. The changelog is maintained in `CHANGELOG.md`
  (Keep a Changelog format); breaking changes and the flat-DSL deprecation plan
  are documented in `document-plugin/docs-site/migration.adoc`.
- **Release procedure**: update `CHANGELOG.md` and the version pin, then push an
  annotated tag `vX.Y.Z`. The tag workflow runs the full matrix and the
  `publish` job:
  1. publishes to Maven Central (nmcp) and the Gradle Plugin Portal (`portal`);
  2. creates/updates the **GitHub Release** with the `CHANGELOG.md` section for
     that version as body;
  3. attaches the CycloneDX SBOM as release asset
     `document-plugin-X.Y.Z.cdx.json`.
- Release notes can also be generated from git history with
  `./gradlew releaseNotesGenerate` (`releaseNotes { }` DSL).

## CI validation

- **Pull requests**: `.github/workflows/pr-gate.yml` runs the lightweight gate
  (static + unit + functional shards a/b) automatically on `pull_request` to
  `main`, ignoring documentation-only paths (`**/*.md`, `**/*.adoc`,
  `.agents/**`, `docs/**`, `document-plugin/docs-site/**`).
- **Full validation** stays manual (`workflow_dispatch`): run
  `gh workflow run test.yml --repo cccp-education/document-gradle`; the
  coverage gate is `coverage.yml`. Publication runs from a `v*` tag
  (`workflow_dispatch --ref vX.Y.Z`).

## Coding rules

- **English only** in code, identifiers, comments, KDoc, test names and Gherkin
  features (`Feature:`, `Scenario:`, `Given/When/Then`).
- Kotlin style enforced by ktlint + `.editorconfig` (`./gradlew ktlintCheck`,
  `./gradlew ktlintFormat` touches only your files — review the diff).
- **Public API contract**: the `main` compilation runs in explicit API mode
  (`-Xexplicit-api=strict`) and the published ABI is versioned in
  `api/document-plugin.api`. After any public API change run
  `./gradlew updateKotlinAbi` and commit the dump; `./gradlew checkKotlinAbi`
  (part of `check` and the CI `static` job via `ci/run.sh fast`) rejects an
  undeclared binary-compatibility break.
- No secret, token or personal path in source, tests or fixtures (use system
  properties / environment for local paths).
- Keep the plugin boundary: **Document = WRITE + PUBLISH**; Codex = READ + RAG;
  plantuml = diagram composition (`compileOnly`, no N2→N2 coupling).
- Preserve the Ink Economy contract (idempotent conversion by source hash) and
  the accessibility contract (`:lang:`, EPUB post-processing, PDF limit).
- New consumer code uses the nested `document { }` blocks (`enrich { }`,
  `book { }`, `converter { }`, `outputs { }`, `metadata { }`, `semantic { }`,
  `template { }`, `verification { }`); legacy flat mirror properties are
  deprecated and removed in the next major (see `docs-site/migration.adoc`).
- Add tests for behaviour changes (unit for pure domain, functional/BDD for
  Gradle wiring and usage).

## Pull request checklist

- [ ] `./gradlew compileKotlin compileTestKotlin ktlintCheck validatePlugins checkKotlinAbi`
      is green in `document-plugin/` (run `./gradlew updateKotlinAbi` when the public API changes)
- [ ] New/changed behaviour is covered by a unit, functional or Cucumber test
- [ ] No secret, no hardcoded personal path
- [ ] README/DSL docs updated when a task, property or default changes
- [ ] Commits follow `feat|fix|docs|build|refactor|test(scope): summary`

## License

By contributing you agree that your contributions are licensed under the
Apache License 2.0 (see `LICENSE` and `NOTICE`).

Every Kotlin source file carries the SPDX header
`// SPDX-License-Identifier: Apache-2.0` (header template in
`document-plugin/gradle/license-header.txt`). The rule is enforced by Spotless:
`./gradlew spotlessCheck` (CI `fast` job), auto-fixable with
`./gradlew spotlessApply`. New source files must include the header. Dependency
versions and licenses follow the workspace `workspace-bom` release train; the
CycloneDX SBOM attached to each release inventories the published runtime
components.
