// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.gradle.api.provider.Property

/**
 * Nested DSL block `metadata { }` (DOC-12).
 *
 * Front-matter metadata (title, author, language) for the unified
 * `document { }` DSL. Wired by the plugin onto the serializer
 * [DocumentConfigSerializer] for the `document-config.json` N3 contract.
 *
 * Concrete class with eagerly-initialised [Property]s for Kotlin DSL access.
 */
public class DocumentMetadataDsl(
    public val title: Property<String>,
    public val author: Property<String>,
    public val language: Property<String>,
)
