#!/usr/bin/env bash
# DOC-PRO-CI (P2-5) / DOC-TEST-PERF (US-6) — summarize JUnit XML results.
# Usage: ci/test-report.sh <results-dir> <label>
# Appends a markdown summary to $GITHUB_STEP_SUMMARY (or stdout locally).
set -euo pipefail

results_dir="${1:?results directory required}"
label="${2:-tests}"

if [ ! -d "$results_dir" ]; then
    printf 'No test results directory: %s\n' "$results_dir"
    exit 0
fi

mapfile -t files < <(find "$results_dir" -name 'TEST-*.xml' -type f 2>/dev/null | sort)
if [ "${#files[@]}" -eq 0 ]; then
    printf 'No JUnit XML reports in %s\n' "$results_dir"
    exit 0
fi

read -r tests failures errors skipped time_secs <<<"$(
    LC_ALL=C awk '
        /<testsuite / {
            if (match($0, /tests="[0-9]+"/)) { tests += substr($0, RSTART + 7, RLENGTH - 8) }
            if (match($0, /failures="[0-9]+"/)) { failures += substr($0, RSTART + 10, RLENGTH - 11) }
            if (match($0, /errors="[0-9]+"/)) { errors += substr($0, RSTART + 8, RLENGTH - 9) }
            if (match($0, /skipped="[0-9]+"/)) { skipped += substr($0, RSTART + 9, RLENGTH - 10) }
            if (match($0, /time="[0-9.]+"/)) { time += substr($0, RSTART + 6, RLENGTH - 7) }
        }
        END { printf "%d %d %d %d %.3f\n", tests, failures, errors, skipped, time }
    ' "${files[@]}"
)"

out="${GITHUB_STEP_SUMMARY:-/dev/stdout}"
{
    printf '### Test summary — %s\n\n' "$label"
    printf '| tests | failures | errors | skipped | time (s) |\n'
    printf '|---|---|---|---|---|\n'
    printf '| %s | %s | %s | %s | %s |\n\n' "$tests" "$failures" "$errors" "$skipped" "$time_secs"
} >>"$out"
