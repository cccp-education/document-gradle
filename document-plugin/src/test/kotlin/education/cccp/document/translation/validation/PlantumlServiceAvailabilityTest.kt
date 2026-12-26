// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation.validation

import contracts.plantuml.SyntaxValidationResult
import org.junit.jupiter.api.Test
import plantuml.service.PlantumlService
import kotlin.test.assertIs

class PlantumlServiceAvailabilityTest {
    @Test
    fun `PlantumlService is instantiable and validates syntax`() {
        val service = PlantumlService()

        val result =
            service.validateSyntax(
                """
                @startuml
                class Test
                @enduml
                """.trimIndent(),
            )

        assertIs<SyntaxValidationResult.Valid>(result)
    }
}
