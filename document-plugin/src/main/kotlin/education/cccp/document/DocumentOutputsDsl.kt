// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.gradle.api.provider.Property

/**
 * Nested DSL block `outputs { }` (DOC-12).
 *
 * Selects which AsciidoctorJ backends to invoke via five boolean toggles.
 * The plugin maps the enabled flags to the legacy [DocumentExtension.formats]
 * list so existing conversion tasks stay unchanged.
 *
 * Concrete class with eagerly-initialised [Property]s for Kotlin DSL access.
 */
public class DocumentOutputsDsl(
    public val html: Property<Boolean>,
    public val pdf: Property<Boolean>,
    public val epub: Property<Boolean>,
    public val docbook: Property<Boolean>,
    public val manpage: Property<Boolean>,
)
