// Gradle 9.9.4 pins the embedded Kotlin annotations (`strictly 13.0`) while the
// plugin classpath pulls kotlin-stdlib 2.5.0 + workspace-bom 26.0.2-1 (koog).
// The root consumer build (dogfooding `education.cccp.document`) forces the
// aligned pair, exactly like the other CCCP consumer roots.
buildscript {
    configurations.all {
        resolutionStrategy {
            force("org.jetbrains.kotlin:kotlin-stdlib:2.5.0")
            force("org.jetbrains:annotations:26.0.2-1")
        }
    }
}

plugins {
    alias(libs.plugins.document)
}

repositories {
    mavenLocal()
    mavenCentral()
}
