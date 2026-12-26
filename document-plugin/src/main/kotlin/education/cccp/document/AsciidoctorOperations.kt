// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.asciidoctor.Options
import org.asciidoctor.ast.Document
import java.io.File

/**
 * Port over an AsciidoctorJ session: convert an AsciiDoc file and lift its
 * object model (AST).
 *
 * Implemented by [AsciidoctorRuntime] (standalone, constructor-injected factory)
 * and by [AsciidoctorBuildService] (Gradle-managed lifecycle, one instance per
 * build). Production tasks receive the Gradle service; direct library callers
 * go through the default standalone runtime exposed by [DocumentConverter].
 */
public interface AsciidoctorOperations {
    public fun convertFile(
        source: File,
        options: Options,
    ): String?

    public fun load(
        source: File,
        options: Options,
    ): Document
}
