// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.validation

public sealed class TableValidationResult {
    public data object Valid : TableValidationResult()

    public data class Invalid(
        val articleTitle: String,
        val tableIndex: Int,
        val reason: String,
    ) : TableValidationResult()
}
