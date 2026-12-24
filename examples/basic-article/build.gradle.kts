buildscript {
    configurations.all {
        resolutionStrategy {
            force("org.jetbrains.kotlin:kotlin-stdlib:2.5.0")
            force("org.jetbrains:annotations:26.0.2-1")
        }
    }
}

plugins {
    id("education.cccp.document") version "0.0.49"
}

document {
    source.set(file("src/docs/article.adoc"))
    metadata {
        title.set("Sample Article")
        author.set("CCCP Education")
        language.set("en")
    }
    outputs {
        html.set(true)
        epub.set(true)
    }
}
