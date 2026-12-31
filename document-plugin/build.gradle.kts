// SPDX-License-Identifier: Apache-2.0
import build.CucumberTaskSpec
import build.workspace.WorkspaceCatalogCoordinates

plugins {
    id("education.cccp.build.gradle-plugin")
    id("education.cccp.build.publishing")
    id("education.cccp.build.functional-test")
    id("education.cccp.build.cucumber")
    id("education.cccp.build.lint")
    // GBL-019 US-2 — deliverable smoke (usable artefact, @Tag("smoke"), never in check).
    id("education.cccp.build.smoke")
    // DOC-PRO-QUALITY — Kover coverage instrumentation + threshold gate.
    id("education.cccp.build.kover")
    // CNV-21-4 — frozen quality policy (warnings-as-errors, explicit API, ABI, locking).
    id("education.cccp.build.quality")
    // Portal publication (fallback while Central quota is exhausted).
    id("com.gradle.plugin-publish") version "2.2.1"
    // DOC-PRO-SECURITY / DOC-PRO-RELEASE (P0-4, P2-3) — CycloneDX SBOM of the
    // published runtime surface (CI job `SBOM`, required before release).
    id("org.cyclonedx.bom") version "3.6.1"
    // DOC-PRO-DOCS (P1-7) — API reference (Dokka HTML).
    id("org.jetbrains.dokka") version "2.3.1"
    // DOC-PRO-RELEASE (P2-4) — SPDX/Apache license header enforcement.
    id("com.diffplug.spotless") version "8.12.0"
    // CNV-HYG-3 — engineering hygiene convention resolved from the conventions
    // source tree (see `settings.gradle.kts` source substitution).
    id("education.cccp.build.hygiene")
}

// CNV-HYG-3 — `document-plugin/` is the Gradle build directory while the git
// repository root holds `.github/` and `CHANGELOG.md`.
hygieneConventions {
    actionsPinned {
        enabled = true
        rootDir = rootProject.projectDir.parentFile
    }
    changelog {
        enabled = true
        file = "../CHANGELOG.md"
    }
    evals {
        enabled = true
    }
}

group = "education.cccp"
// MEM-CAT-ROLLOUT-1 (D3) — self version derived from the published workspace catalog.
// `-Pversion` overrides it for tag-driven releases (DAG N1 -> N2 before catalog bump).
version =
    providers
        .gradleProperty("version")
        .getOrElse(
            ws.versions.document.plugin
                .get(),
        )

// GBL-014 — channel-projected BOM platform (Central = real platform, JitPack = POM-only).
// PINS-BOM-5 — channel-aware workspace-bom platform derived from the `ws` catalogue.
val workspaceBomPlatform: String =
    WorkspaceCatalogCoordinates.workspaceBomNotation(
        providers.gradleProperty("channel").getOrElse("central"),
        ws.versions.workspace.bom
            .get(),
    )

dependencies {
    // Issue #5 — build-time only: publishing the platform pushed its
    // kotlin-stdlib 2.5.0 constraint onto the consumer's buildscript classpath.
    compileOnly(platform(workspaceBomPlatform))
    testImplementation(platform(workspaceBomPlatform))

    // Issue #5 — suppress the Kotlin plugin's default `kotlin-stdlib` publishing
    // (the Gradle runtime provides it).
    compileOnly(kotlin("stdlib"))

    // kotlin-stdlib is pulled transitively (and pinned by the BOM). The
    // kotlin-stdlib-jdk8 shim is an empty 953-byte artifact since Kotlin 1.8
    // (JDK7/8 extensions merged into kotlin-stdlib) and pointless on JDK 25 —
    // publishing it versionless to Central is rejected. Removed.

    // DOC-METADATA-VALIDATION — Jackson Kotlin module for data-class deserialization
    // (DocumentValidationReport.fromJson). Version constrained by workspace-bom.
    implementation(libs.jackson.module.kotlin)

    // AsciidoctorJ — implementation directe (boundary Codex : pas de compileOnly codex)
    implementation(libs.asciidoctorj)
    implementation(libs.asciidoctorj.diagram)
    implementation(libs.asciidoctorj.diagram.plantuml)
    // Session 233 (option C) — PDF/EPUB backend gems. The core asciidoctorj jar only
    // bundles the `asciidoctor` gem; the `pdf`/`epub3` backends live in their own
    // gem jars (versioned by the catalogue, present in repositories). runtimeOnly:
    // the converter gems are discovered from the classpath, no compile-time API used.
    runtimeOnly(libs.asciidoctorj.pdf)
    runtimeOnly(libs.asciidoctorj.epub3)

    // koog — orchestrateur de graphe agentique (EPIC L : koog orchestre, langchain4j execute)
    implementation(libs.koog.agents)

    // langchain4j — execution LLM (Ollama local, port 11437-11465)
    implementation(libs.langchain4j.ollama)

    // LLM bridge — partage avec planner-gradle (compileOnly, evite duplication)
    compileOnly(ws.planner.plugin)

    // PlantUML — composition (contenant→contenu), implementation pour validation syntaxique post-traduction
    implementation(ws.plantuml.plugin) {
        // Issue #5 — plantuml-plugin publishes kotlin-stdlib-jdk8:2.5.0; exclude it
        // so document consumers keep the Gradle-embedded Kotlin.
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
    }

    // N1 contract — engine-neutral AsciiDoc reader (GBL-016 US-6). The renderer
    // stays AsciidoctorJ; this dependency only powers structure diagnostics.
    implementation(ws.asciidoc.kernel) {
        // Issue #5 — asciidoc-kernel publishes kotlin-stdlib:2.5.0; exclude it so
        // document consumers keep the Gradle-embedded Kotlin.
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
        // PINS-BOM-5 — the kernel's api platform must not drag our BOM back to its build-time version.
        exclude(group = "education.cccp", module = "workspace-bom")
    }

    // N0 contract — PlantUML diagram block types (EPIC PLT-DIAGRAM-OWNERSHIP).
    // The validation type (SyntaxValidationResult) lives in the contract, not the
    // plugin: document consumes the N0 contract directly (D2 — ends the N2→N2 type
    // coupling; the plugin is kept only for PlantumlService, the native parser).
    implementation(ws.plantuml.contracts)

    // CB-I18N-SAFETY (DOC-OUT-3) — shared N1 translation output validation
    // (TranslationSafetyWrapper / TranslationSafetyVerdict). codebase is the LLM
    // hub; document consumes it instead of re-implementing the heuristics.
    implementation(ws.codebase.plugin) {
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk7")
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib-jdk8")
    }

    // N0 contracts — i18n (internationalisation documents)
    // + opencode-session (traçabilité release notes, vision MEM-4 — non implémenté, gardé pour roadmap)
    // + pipeline-contracts (release notes generator, MEM-2 DOC-8)
    implementation(ws.i18n.contracts)
    implementation(ws.opencode.session.contracts)
    implementation(ws.pipeline.contracts)

    // Coroutines — ContentTranslationService parallel translation
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.jdk8)

    // DOC-EPUBCHECK — W3C epubcheck as a Java library (org.w3c:epubcheck 5.2.1) for
    // the EpubCheckRunner port adapter. US-1 domain stays Gradle-free; this dep is
    // consumed only by the adapter (LibEpubCheckAdapter).
    implementation(libs.epubcheck)

    // DOC-PDF-CHECK — Apache PDFBox (org.apache.pdfbox:pdfbox, BOM-constrained 3.0.4)
    // for the PdfValidator port adapter. US-1 domain stays Gradle-free; this dep is
    // consumed only by the adapter (PdfBoxValidatorAdapter).
    implementation(libs.pdfbox)

    // SLF4J — logging in ContentTranslationService
    implementation(libs.slf4j.api)

    // Tests unitaires
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testRuntimeOnly("ch.qos.logback:logback-classic")
    testImplementation("org.assertj:assertj-core")
    testImplementation("org.mockito.kotlin:mockito-kotlin")
    testImplementation("org.mockito:mockito-junit-jupiter")

    // Cucumber BDD
    testImplementation("io.cucumber:cucumber-java")
    testImplementation("io.cucumber:cucumber-junit-platform-engine")
    testImplementation("io.cucumber:cucumber-picocontainer")
    testImplementation("org.junit.platform:junit-platform-suite")
}

// DOC-PRO-SECURITY — the private content corpus is opt-in and never a hardcoded
// developer path: `-Pdocument.corpus.dir=<path>` (or the DOCUMENT_CORPUS_DIR
// environment variable read by CorpusDirectory) is forwarded to the test JVM.
// CNV-21 — the shared TestKit home (`~/.gradle-testkit` + its gradle.properties
// and `org.gradle.testkit.dir`) is supplied by conventions 0.0.56.
tasks.withType<Test>().configureEach {
    providers.gradleProperty("document.corpus.dir").orNull?.takeIf { it.isNotBlank() }?.let {
        systemProperty("document.corpus.dir", it)
    }
}

// DOC-PRO-QUALITY (P1-5) — warnings-as-errors, explicit API strict, ABI
// validation and dependency locking are frozen in the `quality` convention
// (CNV-21-4): no per-build block remains here.

// Forward the dogfooding publish flag to the test JVM so the BOOK-4
// integration test can copy generated artifacts into the private content
// corpus directory (office/metiers/...).
tasks.named<Test>("test") {
    systemProperty("content.book.publish", System.getProperty("content.book.publish") ?: "false")

    // DOC-CI-ISOLATION (D3, S-273) — inject the *published* workspace catalog
    // versions resolved by Gradle (from the ws catalog pin). The publication
    // hygiene guard must never read a neighbour repository's working tree
    // (`../workspace-bom/…`): that is racy between sessions and absent from an
    // isolated CI checkout (graphify D5-RACE, S-029; bakery pattern).
    systemProperty(
        "document.publishedCatalog.documentVersion",
        ws.versions.document.plugin
            .get(),
    )
    systemProperty(
        "document.publishedCatalog.bomVersion",
        ws.versions.workspace.bom
            .get(),
    )

    // DOC-TEST-PERF US-5 — the unit suite was the CI critical path after the
    // layer split (6m37s). The tests are pure domain (no shared temp dir, no
    // TestKit); two forks halve the execution while a single fork stays the
    // fallback on single-core runners. functionalTest keeps one fork: its
    // TestKit builds already fork Gradle and would contend.
    maxParallelForks = Runtime.getRuntime().availableProcessors().coerceIn(1, 2)
}

// GBL-021-4 — fast guard scope: Jupiter tests only (the Cucumber suite engine
// ignores the `--tests` selector and would run every BDD suite).
val guardsTest =
    tasks.register<Test>("guardsTest") {
        group = "verification"
        description = "GBL-021-4 — publication and stdlib boundary guards only."
        testClassesDirs = sourceSets["test"].output.classesDirs
        classpath = sourceSets["test"].runtimeClasspath
        useJUnitPlatform { includeEngines("junit-jupiter") }
        filter {
            includeTestsMatching("*PluginPublicationTest")
            includeTestsMatching("*PublishedKotlinStdBoundaryTest")
        }
        systemProperty("content.book.publish", System.getProperty("content.book.publish") ?: "false")
        systemProperty(
            "document.publishedCatalog.documentVersion",
            ws.versions.document.plugin
                .get(),
        )
        systemProperty(
            "document.publishedCatalog.bomVersion",
            ws.versions.workspace.bom
                .get(),
        )
    }

// DOC-TRANSLATE-RESILIENCE — the resilience proof runs the production
// ContentTranslationService (real files, real parser, real renderer) with a
// controllable failing LLM, so it needs the plugin's own classes on the
// functionalTest classpath (TestKit-only FTs never referenced them before).
configurations.named("functionalTestImplementation") {
    dependencies.add(project.dependencies.create(project.files(sourceSets.main.get().output)))
}

// GBL-019 US-2 — the deliverable smoke converts in-process, so the AsciidoctorJ
// converter gems must be on the *functional test runtime* too: `runtimeOnly`
// is not inherited by a custom source set (the smoke silently failed with
// `no such file to load -- asciidoctor-pdf`).
dependencies {
    add("functionalTestRuntimeOnly", libs.asciidoctorj.pdf.get())
    add("functionalTestRuntimeOnly", libs.asciidoctorj.epub3.get())
}

cucumberConventions {
    // DOC-CI-ISOLATION — the dedicated runners below must run in `check` (and
    // therefore in CI). With conventions-plugin 0.0.7+ the additional Cucumber
    // tasks are opt-in (fast default `check`), and the global `cucumberTest`
    // only owns document/release-notes/frontmatter (S-238). Without this opt-in
    // every @book-*/@xref-*/... scenario would silently stop being executed in
    // CI — a green build covering nothing.
    additionalTasksInCheck = true
    additionalTasks =
        listOf(
            // DOC-TEST-PERF US-4 — document.feature (@document) and
            // release-notes.feature (@doc8) had no focused runner: their
            // scenarios were executed by no task. The shared
            // `education.cccp.document.scenarios` glue owns their steps.
            CucumberTaskSpec(
                name = "coreDocumentCucumberTest",
                runnerClass = "education.cccp.document.scenarios.CoreDocumentCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "preserveCucumberTest",
                features = listOf("src/test/resources/features/preserve_n0.feature"),
                tags = listOf("@preserve"),
                runnerClass = "education.cccp.document.translation.PreserveCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "tableTranslationCucumberTest",
                features = listOf("src/test/resources/features/table_translation.feature"),
                tags = listOf("@table"),
                runnerClass = "education.cccp.document.translation.TableTranslationCucumberRunner",
            ),
            // DOC-TRANSLATION-PIPELINE US-6 — phase 3: only the comments of a
            // [source] block are translated; the code is never sent to the model.
            CucumberTaskSpec(
                name = "codeCommentTranslationCucumberTest",
                features = listOf("src/test/resources/features/code_comment_translation.feature"),
                tags = listOf("@code-comments"),
                runnerClass = "education.cccp.document.translation.CodeCommentTranslationCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "tableValidationCucumberTest",
                features = listOf("src/test/resources/features/table_validation.feature"),
                tags = listOf("@table-validation"),
                runnerClass = "education.cccp.document.translation.validation.TableValidationCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "plantumlValidationCucumberTest",
                features = listOf("src/test/resources/features/plantuml_validation.feature"),
                tags = listOf("@plantuml-validation"),
                runnerClass = "education.cccp.document.plantumlvalidation.PlantUmlValidationCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "frontmatterRetranslateCucumberTest",
                features = listOf("src/test/resources/features/frontmatter_retranslate.feature"),
                tags = listOf("@frontmatter-retranslate"),
                runnerClass = "education.cccp.document.translation.FrontmatterRetranslateCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "crossBoroughCucumberTest",
                features = listOf("src/test/resources/features/cross_borough_book.feature"),
                tags = listOf("@cross-borough"),
                runnerClass = "education.cccp.document.crossborough.CrossBoroughCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "bookTreeCucumberTest",
                features = listOf("src/test/resources/features/book_tree.feature"),
                tags = listOf("@book-tree"),
                runnerClass = "education.cccp.document.booktree.BookTreeCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "bookValidationCucumberTest",
                features = listOf("src/test/resources/features/book_validation.feature"),
                tags = listOf("@book-validation"),
                runnerClass = "education.cccp.document.bookvalidation.BookValidationCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "ocrQualityCucumberTest",
                features = listOf("src/test/resources/features/ocr_quality.feature"),
                tags = listOf("@ocr-quality"),
                runnerClass = "education.cccp.document.ocrquality.OcrQualityCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "converterSafeModeCucumberTest",
                features = listOf("src/test/resources/features/converter_safe_mode.feature"),
                tags = listOf("@converter-safe-mode"),
                runnerClass = "education.cccp.document.convertersafemode.ConverterSafeModeCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "includeGuardCucumberTest",
                features = listOf("src/test/resources/features/converter_include_guard.feature"),
                tags = listOf("@converter-include-guard"),
                runnerClass = "education.cccp.document.includeguard.IncludeGuardCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "securityPolicyCucumberTest",
                features = listOf("src/test/resources/features/converter_security_policy.feature"),
                tags = listOf("@converter-security-policy"),
                runnerClass = "education.cccp.document.securitypolicy.SecurityPolicyCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "xrefValidationCucumberTest",
                features = listOf("src/test/resources/features/xref_validation.feature"),
                tags = listOf("@xref-validation"),
                runnerClass = "education.cccp.document.xrefvalidation.XrefValidationCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "documentValidationCucumberTest",
                features = listOf("src/test/resources/features/document_validation.feature"),
                tags = listOf("@document-validation"),
                runnerClass = "education.cccp.document.validation.DocumentValidationCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "htmlLinkLintCucumberTest",
                features = listOf("src/test/resources/features/html_link_lint.feature"),
                tags = listOf("@html-link-lint"),
                runnerClass = "education.cccp.document.htmllint.HtmlLinkLintCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "metadataValidationCucumberTest",
                features = listOf("src/test/resources/features/metadata_validation.feature"),
                tags = listOf("@metadata-validation"),
                runnerClass = "education.cccp.document.metadatavalidation.MetadataValidationCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "n3PipelineCucumberTest",
                features = listOf("src/test/resources/features/n3_pipeline.feature"),
                tags = listOf("@n3-pipeline"),
                runnerClass = "education.cccp.document.n3pipeline.N3PipelineCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "n3CollectCustomCucumberTest",
                features = listOf("src/test/resources/features/n3_collect_custom.feature"),
                tags = listOf("@n3-collect-custom"),
                runnerClass = "education.cccp.document.n3collect.N3CollectCustomCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "epubCheckCucumberTest",
                features = listOf("src/test/resources/features/epub_check.feature"),
                tags = listOf("@epub-check"),
                runnerClass = "education.cccp.document.epubcheck.EpubCheckCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "pdfCheckCucumberTest",
                features = listOf("src/test/resources/features/pdf_check.feature"),
                tags = listOf("@pdf-check"),
                runnerClass = "education.cccp.document.pdfcheck.PdfCheckCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "bookImagesCucumberTest",
                features = listOf("src/test/resources/features/book_images.feature"),
                tags = listOf("@book-images"),
                runnerClass = "education.cccp.document.bookimages.BookImagesCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "bookMatterCucumberTest",
                features = listOf("src/test/resources/features/book_matter.feature"),
                tags = listOf("@book-matter"),
                runnerClass = "education.cccp.document.bookmatter.BookMatterCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "bookNavigationCucumberTest",
                features = listOf("src/test/resources/features/book_navigation.feature"),
                tags = listOf("@book-navigation"),
                runnerClass = "education.cccp.document.booknavigation.BookNavigationCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "bookTranslateCucumberTest",
                features = listOf("src/test/resources/features/book_translate.feature"),
                tags = listOf("@book-translate"),
                runnerClass = "education.cccp.document.booktranslate.BookTranslateCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "bookMultilangCucumberTest",
                features = listOf("src/test/resources/features/book_multilang.feature"),
                tags = listOf("@book-multilang"),
                runnerClass = "education.cccp.document.bookmultilang.BookMultilangCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "bookPublishCucumberTest",
                features = listOf("src/test/resources/features/book_publish.feature"),
                tags = listOf("@book-publish"),
                runnerClass = "education.cccp.document.bookpublish.BookPublishCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "releaseGateCucumberTest",
                features = listOf("src/test/resources/features/release_gate.feature"),
                tags = listOf("@release-gate"),
                runnerClass = "education.cccp.document.ci.ReleaseGateCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "tableSemanticCucumberTest",
                features = listOf("src/test/resources/features/table_semantic.feature"),
                tags = listOf("@table-semantic"),
                runnerClass = "education.cccp.document.tablesemantic.TableSemanticCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "translationResilienceCucumberTest",
                features = listOf("src/test/resources/features/translation_resilience.feature"),
                tags = listOf("@translation-resilience"),
                runnerClass = "education.cccp.document.translation.resilience.TranslationResilienceCucumberRunner",
            ),
            // DOC-I18N-OUTPUT / DOC-OUT-4 — classifier, block dedup and real block status.
            CucumberTaskSpec(
                name = "translationOutputCucumberTest",
                features = listOf("src/test/resources/features/translation_output.feature"),
                tags = listOf("@translation-output"),
                runnerClass = "education.cccp.document.translation.output.TranslationOutputCucumberRunner",
            ),
            CucumberTaskSpec(
                name = "articleTreeCucumberTest",
                features = listOf("src/test/resources/features/article_tree.feature"),
                tags = listOf("@article-tree"),
                runnerClass = "education.cccp.document.translation.tree.ArticleTreeCucumberRunner",
            ),
            // DOC-A11Y / GBL-011-3 — accessible render + producer report.
            CucumberTaskSpec(
                name = "a11yCucumberTest",
                features = listOf("src/test/resources/features/a11y.feature"),
                tags = listOf("@a11y"),
                runnerClass = "education.cccp.document.a11y.A11yCucumberRunner",
            ),
        )
}

gradlePlugin {
    website.set("https://github.com/cccp-education/document-gradle/")
    vcsUrl.set("https://github.com/cccp-education/document-gradle.git")

    plugins {
        create("document") {
            id = "education.cccp.document"
            implementationClass = "education.cccp.document.DocumentPlugin"
            displayName = "Document Plugin"
            description = "Gradle plugin for AsciiDoc document creation and multi-format publication (HTML, PDF, EPUB, DocBook, ManPage) via AsciidoctorJ."
            tags.set(listOf("asciidoc", "documentation", "pdf", "html", "epub", "asciidoctorj", "publishing"))
        }
    }
}

publishingConventions {
    publicationType = "PLUGIN"
    pomName = gradlePlugin.plugins.getByName("document").displayName
    pomDescription = gradlePlugin.plugins.getByName("document").description
    // CNV-21-3 / CNV-20 — the published-pin guard lives in conventions 0.0.56; the
    // borough only supplies its data (injected from the published ws catalogue).
    // `verifyPublishedPom` stays intentionally disabled: issue #5 keeps the BOM
    // `compileOnly` so the published POM carries no `dependencyManagement` import
    // (PublishedKotlinStdBoundaryTest). The shard guard stays local too: the
    // focused runners are tag-selected (`@SelectClasspathResource("features")`)
    // and sharded by CI task names, not by `CucumberShard*Runner` files.
    publishedPinArtifact = "document-plugin"
    publishedPinExpectedVersion =
        ws.versions.document.plugin
            .get()
    publishedPinPluginId = "education.cccp.document"
}

// DOC-PRO-QUALITY — coverage gate (Kover) wired into `check` and the CI coverage job.
koverConventions {
    enabled = true
    // Only the published production classes are measured (the functionalTest
    // source set holds test classes, not production code).
    includedSourceSets = listOf("main")
    // S-324 baseline was 72.34 % (main + functionalTest); DOC-PRO-QUALITY ratchets
    // the production coverage gate to 85 %, with Gradle-only classes excluded
    // (tasks, plugin/registrars wiring, DSL extensions — see the filter below).
    threshold = 85.0
}

// DOC-PRO-QUALITY — documented exclusion of Gradle-only classes from coverage:
// tasks, plugin/registrar wiring and DSL/extension plumbing are exercised by
// functional/BDD TestKit builds (outside the in-process unit coverage run).
// Pure domain and adapters stay measured.
afterEvaluate {
    val kover = extensions.findByName("kover")
    if (kover is kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension) {
        // Only the `test` and `functionalTest` tasks feed coverage. The
        // aggregate `cucumberTest` and the dedicated Cucumber runners re-run
        // suites already covered by `test` (duplicated work + concurrent
        // TestKit daemons in the coverage job).
        kover.currentProject {
            instrumentation {
                disabledForTestTasks.set(
                    tasks.names
                        .filter {
                            it == "cucumberTest" ||
                                it.endsWith("CucumberTest") ||
                                it == "smokeTest" ||
                                it == "guardsTest"
                        }.toSet(),
                )
            }
        }
        kover.reports {
            filters {
                excludes {
                    classes(
                        "education.cccp.document.*Task",
                        "education.cccp.document.*Task\$*",
                        "education.cccp.document.*Registrar",
                        "education.cccp.document.*Registrar\$*",
                        "education.cccp.document.DocumentPlugin*",
                        "education.cccp.document.*Dsl",
                        "education.cccp.document.*Dsl\$*",
                        "education.cccp.document.DocumentDslDefaults*",
                        "education.cccp.document.DocumentExtension*",
                    )
                }
            }
        }
    }
}

// Keep the two coverage test tasks sequential: they share the TestKit home,
// and concurrent TestKit builds would contend on the same Gradle daemon.
tasks.matching { it.name == "functionalTest" }.configureEach {
    mustRunAfter("test")
}

// DOC-PRO-RELEASE — Plugin Portal compatibility declaration (proven in CI with
// Configuration Cache + Isolated Projects enabled in the build).
gradlePluginConventions {
    configurationCache = true
    isolatedProjects = true
}

// DOC-PRO-RELEASE (P2-4) — SPDX/Apache-2.0 header on every Kotlin source.
spotless {
    kotlin {
        target("src/**/*.kt")
        licenseHeaderFile(file("gradle/license-header.txt"))
    }
}

tasks.named("check") {
    dependsOn("spotlessCheck")
}

// DOC-PRO-SECURITY / DOC-PRO-RELEASE (P0-4, P2-3) — CycloneDX SBOM of the
// published runtime surface only: the Gradle API and test tooling are not
// shipped, so only `runtimeClasspath` is inventoried. Built on every full CI
// validation (job `SBOM`, uploaded artifact) and required before the tag
// release job publishes.
tasks.named<org.cyclonedx.gradle.CyclonedxDirectTask>("cyclonedxDirectBom") {
    includeConfigs.set(listOf("runtimeClasspath"))
    schemaVersion.set(org.cyclonedx.Version.VERSION_16)
    jsonOutput.set(layout.buildDirectory.file("reports/sbom/document-plugin.cdx.json"))
    xmlOutput.set(layout.buildDirectory.file("reports/sbom/document-plugin.cdx.xml"))
    includeBuildSystem.set(false)
    // License metadata resolution enabled for the dependency license audit (DOC-PRO-RELEASE).
    includeMetadataResolution.set(true)
}

// GBL-019 US-2 — the deliverable is a *usable* PDF/EPUB pair, proven by the
// @Tag("smoke") test in `functionalTest` (DocumentSmokeTest). Declaring the
// deliverable also enables `verifySmokeCoverage` (wired to `check`): the
// declaration can never outlive its proof.
smoke {
    deliverable = "pdf"
}

// RELOCATION : garde comme echappatoire future.
// Activable avec -Prem relocationGroup="<futur-namespace>"

publishing {
    repositories.mavenCentral()
}

// DOC-TEST-PERF US-2 — the aggregate `cucumberTest` re-runs the very same 30
// tag-scoped suites the focused runners already execute (~16 min for nothing in
// the monolithic build). The convention wires it to `check`; we unwire it here,
// after the convention's own `afterEvaluate` (registered at plugin-apply time,
// so this block runs last). Coverage contract remains the 30 focused runners
// (`additionalTasksInCheck = true`); `cucumberTest` stays runnable on demand.
afterEvaluate {
    tasks.named("check") {
        setDependsOn(
            dependsOn.filterNot { dependency ->
                when (dependency) {
                    is TaskProvider<*> -> dependency.name == "cucumberTest"
                    is Task -> dependency.name == "cucumberTest"
                    else -> dependency.toString() == "cucumberTest"
                }
            },
        )
    }
}
