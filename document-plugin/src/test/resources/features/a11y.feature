@a11y
Feature: Accessibility producer report and accessible render (GBL-011-3)

  The converter injects the document language and post-processes the EPUB so
  the accessible deliverables satisfy the producer checks; the audit report
  declares the PDF limit (not PDF/UA).

  Scenario: The HTML deliverable declares the document language
    Given an a11y document project with language "de" and source "= Livre\n\n== Section\n\nParagraphe."
    When the a11y convertDocumentToHtml conversion and report run
    Then the a11y report has no "html-lang-missing" finding

  Scenario: The EPUB deliverable carries alt attributes and accessibility metadata
    Given an a11y document project with language "fr" and source "= Livre\n\n== Section\n\nimage::scan.png[]"
    When the a11y convertDocumentToEpub conversion and report run
    Then the a11y report has no "epub-image-alt-missing" finding
    And the a11y report has no "epub-accessibility-metadata-missing" finding

  Scenario: The PDF deliverable declares its limit
    Given an a11y document project with language "fr" and source "= Livre\n\n== Section\n\nParagraphe."
    When the a11y convertDocumentToPdf conversion and report run
    Then the a11y report declares "pdf-not-tagged" with a limit
