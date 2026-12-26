// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.validation

import contracts.plantuml.SyntaxValidationResult
import plantuml.service.PlantumlService

public interface PlantUmlSyntaxValidator {
    public fun validate(
        plantumlCode: String,
        articleTitle: String = "",
        blockIndex: Int = 0,
        strategy: String = "",
    ): PlantUmlValidationResult

    public companion object {
        public fun create(): PlantUmlSyntaxValidator = PlantumlServiceSyntaxValidator()
    }
}

private class PlantumlServiceSyntaxValidator : PlantUmlSyntaxValidator {
    private val plantumlService = PlantumlService()

    override fun validate(
        plantumlCode: String,
        articleTitle: String,
        blockIndex: Int,
        strategy: String,
    ): PlantUmlValidationResult =
        when (val result = plantumlService.validateSyntax(plantumlCode)) {
            is SyntaxValidationResult.Valid -> PlantUmlValidationResult.Valid
            is SyntaxValidationResult.Invalid ->
                PlantUmlValidationResult.Invalid(
                    articleTitle = articleTitle,
                    blockIndex = blockIndex,
                    strategy = strategy,
                    reason = result.errorMessage,
                )
        }
}
