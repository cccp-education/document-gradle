// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.a11y

/**
 * DOC-A11Y / GBL-011-3 — the AsciidoctorJ attributes the producer injects for
 * accessibility (the reader contract starts with the document language).
 *
 * `lang` drives `<html lang="...">` in HTML5, `xml:lang` / `lang` on EPUB XHTML
 * and `dc:language` in the OPF. A blank language falls back to
 * [DEFAULT_LANGUAGE] (the plugin default, matching `metadata.language`).
 */
public object DocumentA11yAttributes {
    public const val DEFAULT_LANGUAGE: String = "fr"

    /** Normalized language code; blank falls back to [DEFAULT_LANGUAGE]. */
    public fun normalize(language: String?): String = language?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_LANGUAGE

    /** The AsciidoctorJ attributes for the document language. */
    public fun forLanguage(language: String?): Map<String, String> = mapOf("lang" to normalize(language))
}
