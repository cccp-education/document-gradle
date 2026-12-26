// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.gradle.api.GradleException
import java.io.File

/**
 * Validates an assembled book against its table of contents.
 *
 * [BookValidator] is a pure object (no side effects, no Gradle dependencies)
 * that checks the consistency between:
 * - A directory of OCR-ed AsciiDoc pages (produced by codex-gradle)
 * - A list of [BookSection]s (the book's TOC — source of truth of the order)
 * - An optional directory of PDF files (the original scanned pages)
 *
 * Validation rules:
 * . *TOC coverage* — every TOC section has a corresponding AsciiDoc page
 *   (page number derived from the leading digits of the file name).
 * . *No orphan pages* — every AsciiDoc page has a corresponding TOC section.
 * . *No empty sections* — no AsciiDoc page is blank or whitespace-only.
 * . *No duplicate pages* — no two AsciiDoc pages share the same page number.
 * . *PDF resolution* — when [pdfsDir] is provided, every PDF referenced in the
 *   TOC must exist on disk.
 *
 * Ink Economy Law: the validation is deterministic and idempotent — running it
 * twice on the same inputs produces the same result. It never mutates any file.
 */
public object BookValidator {
    private val LEADING_DIGITS = Regex("""^(\d+)""")

    /**
     * Validates the book represented by [pagesDir] against [toc].
     *
     * @param pagesDir the directory containing the OCR-ed AsciiDoc pages
     * @param toc the table of contents (list of [BookSection]s — source of truth)
     * @param pdfsDir optional directory of PDF files; when null, PDF
     *   references are not checked (backward compatibility)
     * @return a [BookValidationResult] — [BookValidationResult.Valid] if all
     *   checks pass, [BookValidationResult.Invalid] with reasons otherwise
     */
    public fun validate(
        pagesDir: File,
        toc: List<BookSection>,
        pdfsDir: File? = null,
    ): BookValidationResult {
        val reasons = mutableListOf<String>()

        val adocFiles = loadAdocFiles(pagesDir)
        val pageNumbers = adocFiles.map { extractPageNumber(it.nameWithoutExtension) }
        val tocPages = toc.map { it.page }.toSet()

        // Rule 1: TOC coverage — every TOC section has a corresponding page
        for (section in toc) {
            if (section.page !in pageNumbers) {
                reasons.add("TOC section ${section.ref} '${section.title}' references page ${section.page} but no .adoc page found")
            }
        }

        // Rule 2: No orphan pages — every page has a corresponding TOC section
        for (pageNumber in pageNumbers) {
            if (pageNumber !in tocPages && pageNumber != Int.MAX_VALUE) {
                val fileName = adocFiles.find { extractPageNumber(it.nameWithoutExtension) == pageNumber }?.name ?: "unknown"
                reasons.add("Page $pageNumber ('$fileName') has no corresponding TOC section")
            }
        }

        // Rule 3: No empty sections — no blank or whitespace-only page
        for (file in adocFiles) {
            val text = file.readText().trim()
            if (text.isEmpty()) {
                reasons.add("Page '${file.name}' is empty (blank or whitespace-only content)")
            }
        }

        // Rule 4: No duplicate pages — no two files share the same page number
        val pageNumberCounts = pageNumbers.groupBy { it }.mapValues { it.value.size }
        for ((pageNumber, count) in pageNumberCounts) {
            if (count > 1 && pageNumber != Int.MAX_VALUE) {
                reasons.add("Duplicate page: $pageNumber appears $count times in the pages directory")
            }
        }

        // Rule 5: PDF resolution — when pdfsDir is provided, every referenced PDF must exist
        if (pdfsDir != null && pdfsDir.isDirectory) {
            for (section in toc) {
                val pdfFile = File(pdfsDir, section.pdfFile)
                if (!pdfFile.exists()) {
                    reasons.add("TOC section ${section.ref} references PDF '${section.pdfFile}' but file not found in ${pdfsDir.name}")
                }
            }
        }

        return if (reasons.isEmpty()) {
            BookValidationResult.Valid(pageCount = adocFiles.size)
        } else {
            BookValidationResult.Invalid(reasons = reasons)
        }
    }

    /**
     * Validates the *structure* of the book table of contents itself
     * (DOC-BOOK-DOMAIN-6) — the tree-level counterpart of [validate]
     * (file-level). No I/O is performed: the check is purely structural.
     *
     * Validation rules:
     * . *ref continuity* — every multi-segment `ref` has its parent `ref`
     *   (the prefix truncated to the last segment) present in the TOC, so the
     *   assembled [BookTree] never synthesizes hidden ancestors (no level
     *   jump such as `1` → `1.1.1` without an intermediate `1.1`);
     * . *ref uniqueness* — no two sections share the same (`ref`, `page`)
     *   pair; the same `ref` with distinct pages is legitimate (multi-page
     *   sections expanded by [BookTocParser]);
     * . *matter completeness* — the book carries at least one FRONT section
     *   (`0.x` ref) and one BACK section (`9.x` ref);
     * . *page order monotonicity* — physical pages never regress in document
     *   order.
     *
     * Ink Economy Law: the validation is a pure function of the sections —
     * no I/O, no Gradle dependency, fully deterministic and idempotent.
     *
     * DOC-BOOK-MATTER (S-258 B3) — *matter completeness* is no longer a blind
     * `0.x`/`9.x` requirement: the [matterPolicy] classifies each ref and the
     * validator only reports a missing matter when the policy actually
     * *requires* it ([MatterPolicy.requiresFront] / [MatterPolicy.requiresBack]).
     * The default policy keeps the historical requirement (backward
     * compatible); [MatterPolicy.derive] removes the permanent false positive
     * on a body-only TOC.
     *
     * @param sections the table-of-contents sections (document order)
     * @param matterPolicy the classification/requirement policy (default:
     *   the legacy `0`/`9` convention)
     * @return a [BookValidationResult] — [BookValidationResult.Valid] when
     *   the structure is coherent, [BookValidationResult.Invalid] with
     *   reasons otherwise
     */
    public fun validateStructure(
        sections: List<BookSection>,
        matterPolicy: MatterPolicy = MatterPolicy.DEFAULT,
    ): BookValidationResult {
        val reasons = mutableListOf<String>()

        // Rule S1: ref continuity — no level jump, every parent ref exists
        val refs = sections.map { it.ref }.toSet()
        for (ref in refs.sorted()) {
            val parent = ref.substringBeforeLast('.', missingDelimiterValue = "")
            if (parent.isNotEmpty() && parent !in refs) {
                reasons.add("ref continuity: section '$ref' has no parent ref '$parent' in the TOC (level jump)")
            }
        }

        // Rule S2: uniqueness — same ref on distinct pages is a legit multi-page section
        val duplicatedPairs =
            sections
                .map { it.ref to it.page }
                .groupBy { it }
                .filterValues { it.size > 1 }
                .keys
        for ((ref, page) in duplicatedPairs) {
            reasons.add("duplicate section: ref '$ref' appears more than once for page $page")
        }

        // Rule S3: matter completeness — only when the policy requires the
        // matter (DOC-BOOK-MATTER: the policy is derived from the TOC, so a
        // body-only book is not permanently flagged).
        val matters = sections.map { matterPolicy.classify(it.ref) }.toSet()
        if (matterPolicy.requiresFront && Matter.FRONT !in matters) {
            reasons.add("matter: no FRONT section (policy roots: ${matterPolicy.frontRoots}) found in the TOC")
        }
        if (matterPolicy.requiresBack && Matter.BACK !in matters) {
            reasons.add("matter: no BACK section (policy roots: ${matterPolicy.backRoots}) found in the TOC")
        }

        // Rule S4: page order monotonicity — physical pages never regress
        sections.zipWithNext().forEach { (current, next) ->
            if (next.page < current.page) {
                reasons.add(
                    "page order: section '${next.ref}' (page ${next.page}) regresses before " +
                        "'${current.ref}' (page ${current.page})",
                )
            }
        }

        return if (reasons.isEmpty()) {
            BookValidationResult.Valid(pageCount = sections.size)
        } else {
            BookValidationResult.Invalid(reasons = reasons)
        }
    }

    /**
     * Enforces the [validationMode] against a list of [reasons].
     *
     * In [ValidationMode.LENIENT] the call is a no-op (the caller is expected to
     * log the reasons as warnings). In [ValidationMode.STRICT] any non-empty
     * [reasons] list raises a [GradleException] carrying the full report, so the
     * build fails fast.
     *
     * Ink Economy Law: deterministic — the same (mode, reasons) always produces
     * the same outcome (silent return or identical exception).
     */
    public fun enforce(
        validationMode: ValidationMode,
        reasons: List<String>,
    ) {
        if (validationMode == ValidationMode.STRICT && reasons.isNotEmpty()) {
            throw GradleException(
                "book validation failed (${reasons.size} finding(s)):\n" +
                    reasons.joinToString("\n") { "  - $it" },
            )
        }
    }

    private fun loadAdocFiles(pagesDir: File): List<File> {
        if (!pagesDir.exists() || !pagesDir.isDirectory) return emptyList()
        return pagesDir
            .listFiles { f -> f.isFile && f.extension.equals("adoc", ignoreCase = true) }
            .orEmpty()
            .toList()
    }

    private fun extractPageNumber(nameWithoutExtension: String): Int {
        val match = LEADING_DIGITS.find(nameWithoutExtension)
        return if (match != null) {
            match.groupValues[1].toInt()
        } else {
            Int.MAX_VALUE
        }
    }
}
