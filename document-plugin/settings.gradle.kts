// SPDX-License-Identifier: Apache-2.0
@file:Suppress("UnstableApiUsage")

pluginManagement {
    repositories {
        // Local repository is opt-in (`-PuseMavenLocal=true`): a published plugin
        // build must resolve released artifacts, never a stale local shadow.
        if (providers.gradleProperty("useMavenLocal").orNull == "true") {
            mavenLocal()
        }
        gradlePluginPortal()
        mavenCentral()
    }
}
// GBL-014 — the publication channel is a build property, never a branch.
val publicationChannel = providers.gradleProperty("channel").getOrElse("central")

if (publicationChannel == "jitpack") {
    // CNV-16 — JitPack mirror for the education.cccp.build.* conventions
    // (bypasses Sonatype / Gradle Plugin Portal). The JitPack tag is pinned while
    // the canonical plugin declarations may stay on the released version.
    pluginManagement.repositories.maven("https://jitpack.io")
    pluginManagement.resolutionStrategy.eachPlugin {
        if (requested.id.id.startsWith("education.cccp.build.")) {
            useModule("com.github.cccp-education.conventions-gradle:conventions-plugin:0.0.20")
        }
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention").version("1.0.0")
    id("com.gradleup.nmcp.settings").version("1.5.0")
}

val globalProps =
    java.util.Properties().also {
        val globalFile = file(System.getProperty("user.home") + "/.gradle/gradle.properties")
        if (globalFile.exists()) it.load(globalFile.inputStream())
    }

// DOC-CI-ISOLATION (D2) — credentials are OPTIONAL at configuration time.
// A GitHub runner has no ~/.gradle/gradle.properties; hard-failing here
// (`?: error(...)`) kills every invocation — `./gradlew build` included —
// before a single test runs, neutralising "Local = Build, Tests = CI".
// bakery BKY-CI-ISOLATION (S-243) proved the `?: ""` fallback: an isolated
// checkout configures and tests fine; only a real
// publishAggregationToCentralPortal fails later, without credentials.
nmcpSettings {
    centralPortal {
        username = globalProps.getProperty("ossrhUsername") ?: ""
        password = globalProps.getProperty("ossrhPassword") ?: ""
        publishingType = "AUTOMATIC"
    }
}

dependencyResolutionManagement {
    // DOC-CI-ISOLATION — the conventions plugin adds `mavenLocal()` at project
    // level (PREFER_PROJECT by default), which would shadow released artifacts
    // even when our opt-in is off. PREFER_SETTINGS keeps the repositories block
    // below authoritative (`mavenLocal()` only with -PuseMavenLocal=true).
    repositoriesMode.set(org.gradle.api.initialization.resolve.RepositoriesMode.PREFER_SETTINGS)
    repositories {
        if (providers.gradleProperty("useMavenLocal").orNull == "true") {
            mavenLocal()
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

// ── MEM-CAT-ROLLOUT-1 — Catalog workspace published (MEMPHIS): single pin per borough (D4) ──
// Catalog workspace served by JitPack (CNV-17) — single pin per borough (D4)
dependencyResolutionManagement {
    versionCatalogs {
        create("ws") {
            if (publicationChannel == "central") {
                from("education.cccp:workspace-catalog:0.0.265")
            } else {
                from("com.github.cccp-education.workspace-bom:workspace-catalog:0.0.264")
            }
        }
    }
}

rootProject.name = "document-plugin"

if (publicationChannel == "jitpack") {
    dependencyResolutionManagement.repositories.maven("https://jitpack.io")
}
