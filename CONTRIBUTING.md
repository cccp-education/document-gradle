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

## Coding rules

- **English only** in code, identifiers, comments, KDoc, test names and Gherkin
  features (`Feature:`, `Scenario:`, `Given/When/Then`).
- Kotlin style enforced by ktlint + `.editorconfig` (`./gradlew ktlintCheck`,
  `./gradlew ktlintFormat` touches only your files — review the diff).
- No secret, token or personal path in source, tests or fixtures (use system
  properties / environment for local paths).
- Keep the plugin boundary: **Document = WRITE + PUBLISH**; Codex = READ + RAG;
  plantuml = diagram composition (`compileOnly`, no N2→N2 coupling).
- Preserve the Ink Economy contract (idempotent conversion by source hash) and
  the accessibility contract (`:lang:`, EPUB post-processing, PDF limit).
- Add tests for behaviour changes (unit for pure domain, functional/BDD for
  Gradle wiring and usage).

## Pull request checklist

- [ ] `./gradlew compileKotlin compileTestKotlin ktlintCheck validatePlugins`
      is green in `document-plugin/`
- [ ] New/changed behaviour is covered by a unit, functional or Cucumber test
- [ ] No secret, no hardcoded personal path
- [ ] README/DSL docs updated when a task, property or default changes
- [ ] Commits follow `feat|fix|docs|build|refactor|test(scope): summary`

## License

By contributing you agree that your contributions are licensed under the
Apache License 2.0 (see `LICENSE`).
