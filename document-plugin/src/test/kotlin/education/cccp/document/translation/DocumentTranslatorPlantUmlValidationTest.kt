// SPDX-License-Identifier: Apache-2.0
package education.cccp.document.translation

import education.cccp.document.translation.validation.PlantUmlSyntaxValidator
import education.cccp.document.translation.validation.PlantUmlValidationResult
import education.cccp.document.translation.validation.ValidationMode
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

class DocumentTranslatorPlantUmlValidationTest {
    private val fakeService = FakeTranslationService(" [EN]")

    private fun alwaysInvalidValidator(): PlantUmlSyntaxValidator =
        object : PlantUmlSyntaxValidator {
            override fun validate(
                plantumlCode: String,
                articleTitle: String,
                blockIndex: Int,
                strategy: String,
            ): PlantUmlValidationResult =
                PlantUmlValidationResult.Invalid(
                    articleTitle = articleTitle,
                    blockIndex = blockIndex,
                    strategy = strategy,
                    reason = "Simulated corruption: unmatched quotes in label",
                )
        }

    @Test
    fun `plantUML validation in LENIENT mode warns but does not throw`() {
        val translator =
            DocumentTranslator(
                fakeService,
                plantUmlPort = FakePlantUmlPort(fakeService),
                plantUmlValidationMode = ValidationMode.LENIENT,
                plantUmlSyntaxValidator = alwaysInvalidValidator(),
            )

        val source = """title=Diagram
date=2026-07-20
type=page
status=published
~~~~~~

== Architecture

[plantuml]
----
@startuml
class "Utilisateur"
@enduml
----
"""

        val outcome = translator.translateOutcome(source, "fr", "en")

        assertTrue(outcome.content.contains("@startuml"))
        assertEquals(1, outcome.trace.plantUmlValidationResults.size)
    }

    @Test
    fun `plantUML validation in STRICT mode throws TranslationException`() {
        val translator =
            DocumentTranslator(
                fakeService,
                plantUmlPort = FakePlantUmlPort(fakeService),
                plantUmlValidationMode = ValidationMode.STRICT,
                plantUmlSyntaxValidator = alwaysInvalidValidator(),
            )

        val source = """title=Diagram
date=2026-07-20
type=page
status=published
~~~~~~

== Architecture

[plantuml]
----
@startuml
class "Utilisateur"
@enduml
----
"""

        try {
            translator.translate(source, "fr", "en")
            fail("Expected TranslationException")
        } catch (e: TranslationException) {
            assertTrue(e.message!!.contains("PlantUML validation failed"))
        }
    }

    @Test
    fun `plantUML validation in OFF mode skips validation`() {
        val translator =
            DocumentTranslator(
                fakeService,
                plantUmlPort = FakePlantUmlPort(fakeService),
                plantUmlValidationMode = ValidationMode.OFF,
                plantUmlSyntaxValidator = alwaysInvalidValidator(),
            )

        val source = """title=Diagram
date=2026-07-20
type=page
status=published
~~~~~~

== Architecture

[plantuml]
----
@startuml
class "Utilisateur"
@enduml
----
"""

        val outcome = translator.translateOutcome(source, "fr", "en")

        assertTrue(outcome.content.contains("@startuml"))
        assertTrue(outcome.trace.plantUmlValidationResults.isEmpty())
    }

    @Test
    fun `valid plantUML diagram passes validation in LENIENT mode`() {
        val translator =
            DocumentTranslator(
                fakeService,
                plantUmlPort = FakePlantUmlPort(fakeService),
                plantUmlValidationMode = ValidationMode.LENIENT,
            )

        val source = """title=Diagram
date=2026-07-20
type=page
status=published
~~~~~~

== Architecture

[plantuml]
----
@startuml
class "Utilisateur"
class "Service"
"Utilisateur" --> "Service"
@enduml
----
"""

        val outcome = translator.translateOutcome(source, "fr", "en")

        assertTrue(outcome.content.contains("@startuml"))
        assertTrue(outcome.trace.plantUmlValidationResults.isEmpty())
    }

    @Test
    fun `multiple plantUML blocks accumulate validation results`() {
        val translator =
            DocumentTranslator(
                fakeService,
                plantUmlPort = FakePlantUmlPort(fakeService),
                plantUmlValidationMode = ValidationMode.LENIENT,
                plantUmlSyntaxValidator = alwaysInvalidValidator(),
            )

        val source = """title=Diagrams
date=2026-07-20
type=page
status=published
~~~~~~

== First

[plantuml]
----
@startuml
class "A"
@enduml
----

== Second

[plantuml]
----
@startuml
class "B"
@enduml
----
"""

        val outcome = translator.translateOutcome(source, "fr", "en")

        assertTrue(outcome.content.contains("@startuml"))
        assertEquals(2, outcome.trace.plantUmlValidationResults.size)
    }
}
