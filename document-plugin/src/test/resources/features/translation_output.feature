@translation-output
Feature: DOC-I18N-OUTPUT — the translated output contract

  Document owns the classifier and the writer of the AsciiDoc AST. A translated
  article must never ship a translated AsciiDoc macro, a duplicated block, or a
  block wrongly marked TRANSLATED when the model refused or broke an invariant.

  Scenario: A pure macro block never reaches the translation model
    Given a translation output block "toc::[]"
    When the output classifier classifies the block
    Then the output block is not translatable

  Scenario: The classifier still sends prose that cites a macro
    Given a translation output block "Voir toc::[] pour la table des matières"
    When the output classifier classifies the block
    Then the output block is translatable

  Scenario: A duplicated rendering is rejected before the artefact is written
    Given an output article with two paragraphs
    And a renderer that emits the article twice
    When the output translation writes the article
    Then the output translation is rejected as duplicated
    And the output target file does not exist

  Scenario: A second pass on an unchanged source is idempotent
    Given an output source article with two paragraphs
    When the output translation runs
    And the output translation runs a second time with the same delta
    Then the output artefact is byte-identical
    And the output block count equals the source block count

  Scenario: A refused block is stored PENDING, never TRANSLATED
    Given an output source article whose conclusion paragraph is refused by the model
    When the output delta translation runs
    Then the output block of the conclusion paragraph is pending
    And the output block of the introduction paragraph is translated
    And the output target still contains the refused source paragraph

  Scenario: A safe translation marks every block TRANSLATED
    Given an output source article whose model always translates safely
    When the output delta translation runs
    Then every output block is translated
