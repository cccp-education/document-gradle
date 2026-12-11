@code-comments @translation @pipeline
Feature: Code comment translation (phase 3)

  As a document translator
  I want to translate only the comments of a source block
  So that the code is never sent to the model and stays byte-identical

  Scenario: Kotlin comments are translated and the code is preserved
    Given a document with a Kotlin source block and comments
    When I translate the document to "en" with the comment translator
    Then the translated document contains "// À FAIRE"
    And the translated document contains "val x = 1"
    And the translated document does not contain "val x = 1 [EN]"

  Scenario: A multi-line answer for a line comment is collapsed
    Given a document with a Kotlin source block and comments
    When I translate the document to "en" with the multi-line translator
    Then the translated document contains "// traduit sur deux lignes"
    And the translated document contains "val x = 1"

  Scenario: An unsupported language never reaches the model
    Given a document with a Mermaid source block
    When I translate the document to "en" with the counting translator
    Then the translator was called 0 times
    And the translated document contains "graph TD"
