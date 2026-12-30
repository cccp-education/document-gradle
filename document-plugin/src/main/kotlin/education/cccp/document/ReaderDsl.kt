// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.gradle.api.provider.Property

/**
 * Engine-neutral AsciiDoc reader DSL block (`reader { }`, GBL-016 US-6).
 *
 * The reader powers structure diagnostics only; the renderer stays
 * AsciidoctorJ (HTML/PDF/EPUB/DocBook/ManPage).
 */
public class ReaderDsl(
    public val engine: Property<String>,
)
