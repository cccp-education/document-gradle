// SPDX-License-Identifier: Apache-2.0
@file:Suppress("UnstableApiUsage")

pluginManagement {
    repositories {
        // Bootstrap only: the settings plugin resolves itself through these.
        // Local repository is opt-in (`-PuseMavenLocal=true`): a published plugin
        // build must resolve released artifacts, never a stale local shadow.
        if (providers.gradleProperty("useMavenLocal").orNull == "true") {
            mavenLocal()
        }
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention").version("1.0.0")
    id("com.gradleup.nmcp.settings").version("1.5.0")
    // CNV-20.6 / CNV-21-4 — channel, repositories, workspace catalogue `ws` and
    // JitPack shim are supplied by the shared settings plugin (data below).
    id("education.cccp.build.workspace") version "0.0.57"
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

workspaceConventions {
    catalogVersion = "0.0.268"
    jitpackCatalogVersion = "0.0.266"
    jitpackConventionsVersion = "0.0.57"
    projectName = "document-plugin"
}
