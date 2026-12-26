// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.a11y.DocumentA11yAttributes
import org.asciidoctor.SafeMode

/**
 * Conversion parameters grouped as a value object (DOC-PRO-QUALITY P1-5).
 *
 * The positional overloads of [DocumentConverter] keep their Kotlin defaults,
 * but default parameters do not generate Java overloads. Pass a
 * [ConversionOptions] (or use the `@JvmOverloads` overloads) to configure a
 * conversion without relying on Kotlin-only default arguments.
 *
 * @property theme the visual theme to apply (PDF theme, HTML/EPUB stylesheet, logo)
 * @property safeMode the AsciidoctorJ safe-mode guard (default [SafeMode.SAFE])
 * @property language the document language injected as `:lang:`
 */
public data class ConversionOptions(
    public val theme: DocumentTheme = DocumentTheme(),
    public val safeMode: SafeMode = SafeMode.SAFE,
    public val language: String = DocumentA11yAttributes.DEFAULT_LANGUAGE,
)
