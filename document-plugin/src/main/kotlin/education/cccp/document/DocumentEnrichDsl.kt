// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.gradle.api.provider.Property

/**
 * Nested DSL block `enrich { }` (DOC-12).
 *
 * Groups the three enrichment toggles in the unified `document { }` DSL.
 * The properties default to false and are wired by the plugin registration
 * onto the legacy flat properties of [DocumentExtension] (enrichPlantUml,
 * enrichImages, enrichPassthrough) so existing tasks stay unchanged.
 *
 * Concrete class with eagerly-initialised [Property]s so the Kotlin DSL
 * resolves `plantuml`, `images` and `passthrough` inside the block without
 * requiring Gradle-managed-type generation.
 */
public class DocumentEnrichDsl(
    public val plantuml: Property<Boolean>,
    public val images: Property<Boolean>,
    public val passthrough: Property<Boolean>,
)
