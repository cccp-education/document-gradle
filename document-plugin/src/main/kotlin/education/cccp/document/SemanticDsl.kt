// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import education.cccp.document.semantic.SemanticColumnSpec
import education.cccp.document.semantic.SemanticTableSchema
import education.cccp.document.semantic.TableSemanticsMode
import org.gradle.api.Action
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

/**
 * Per-schema builder used inside the `semantic { schema("<name>") { … } }` block
 * (EPIC DOC-SEMANTIC-TABLE, US-3, decision D9).
 *
 * The consumer declares the column → role mapping ; the plugin public repository
 * never knows a business word (decision D4, gate OSS-clean). A column targets a
 * raw column either by its zero-based index ([column]) or by its header text
 * ([column] with a `String`).
 */
public class SemanticSchemaDsl(
    public val name: String,
) {
    private val columns = mutableListOf<SemanticColumnSpec>()

    /** Declares a column addressed by its zero-based [index]. */
    public fun column(
        index: Int,
        role: String,
        required: Boolean = false,
    ) {
        columns += SemanticColumnSpec.byIndex(index, role, required)
    }

    /** Declares a column addressed by its [header] text (case-insensitive). */
    public fun column(
        header: String,
        role: String,
        required: Boolean = false,
    ) {
        columns += SemanticColumnSpec.byHeader(header, role, required)
    }

    internal fun build(): SemanticTableSchema = SemanticTableSchema(name = name, columns = columns.toList())
}

/**
 * Nested DSL block `semantic { }` (EPIC DOC-SEMANTIC-TABLE, US-3, decision D9).
 *
 * Concrete class with eagerly-initialised [Property]s so the Kotlin DSL resolves
 * `tableSemantics` and `schema("<name>") { … }` inside the block (pattern
 * [DocumentEnrichDsl] / [BookDsl]).
 *
 * ```
 * document {
 *     semantic {
 *         tableSemantics.set(TableSemanticsMode.LENIENT)   // OFF by default
 *         schema("planning") {
 *             column(0, role = "reference")
 *             column("Title", role = "title")
 *             column(2, role = "objective", required = true)
 *         }
 *     }
 * }
 * ```
 */
public class SemanticDsl(
    public val tableSemantics: Property<TableSemanticsMode>,
    public val schemas: ListProperty<SemanticTableSchema>,
) {
    /**
     * Registers a named schema. Each invocation appends one schema to
     * [schemas] ; the annotation `[.semantic-<name>]` in the source selects it
     * (decision D3).
     */
    public fun schema(
        name: String,
        action: Action<SemanticSchemaDsl>,
    ) {
        val builder = SemanticSchemaDsl(name)
        action.execute(builder)
        schemas.add(builder.build())
    }
}
