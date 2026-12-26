// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.validation

public sealed class PlantUmlValidationResult {
    public data object Valid : PlantUmlValidationResult()

    public data class Invalid(
        val articleTitle: String,
        val blockIndex: Int,
        val strategy: String,
        val reason: String,
    ) : PlantUmlValidationResult()
}
