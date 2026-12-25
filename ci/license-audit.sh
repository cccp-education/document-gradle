#!/usr/bin/env bash
# DOC-PRO-RELEASE (P2-4) — dependency license audit from the CycloneDX SBOM.
#
# Reads the runtime SBOM (`document-plugin/build/reports/sbom/document-plugin.cdx.json`),
# accepts a component when at least one of its licenses is in
# `ci/license-allowlist.txt`, honors reviewed no-license exemptions from
# `ci/license-exceptions.txt`, and fails on any disallowed/missing license.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SBOM="${1:-$ROOT/document-plugin/build/reports/sbom/document-plugin.cdx.json}"
ALLOWLIST="${2:-$ROOT/ci/license-allowlist.txt}"
EXCEPTIONS="${3:-$ROOT/ci/license-exceptions.txt}"

if [ ! -f "$SBOM" ]; then
  printf 'SBOM not found: %s (run ci/run.sh sbom first)\n' "$SBOM" >&2
  exit 2
fi
if ! command -v jq >/dev/null 2>&1; then
  printf 'jq is required for the dependency license audit\n' >&2
  exit 2
fi

declare -A allowed=()
while IFS= read -r line; do
  line="${line%%#*}"
  line="$(printf '%s' "$line" | sed 's/^[[:space:]]*//; s/[[:space:]]*$//')"
  [ -n "$line" ] && allowed["$line"]=1
done < "$ALLOWLIST"

declare -A exemptions=()
if [ -f "$EXCEPTIONS" ]; then
  while IFS= read -r line; do
    line="${line%%#*}"
    line="$(printf '%s' "$line" | sed 's/^[[:space:]]*//; s/[[:space:]]*$//')"
    [ -n "$line" ] && exemptions["$line"]=1
  done < "$EXCEPTIONS"
fi

total=0
compliant=0
exempted=0
violations=0

while IFS=$'\t' read -r group name version licenses; do
  [ -n "$name" ] || continue
  total=$((total + 1))
  id="$group:$name"
  ok=0
  if [ -n "$licenses" ]; then
    IFS='|' read -r -a parts <<< "$licenses"
    for license in "${parts[@]}"; do
      if [ -n "${allowed[$license]:-}" ]; then
        ok=1
        break
      fi
    done
  fi
  if [ "$ok" -eq 1 ]; then
    compliant=$((compliant + 1))
  elif [ -n "${exemptions[$id]:-}" ]; then
    exempted=$((exempted + 1))
    printf 'EXEMPT  %s (%s)\n' "$id" "${licenses:-missing}"
  else
    violations=$((violations + 1))
    printf 'DENIED  %s:%s [%s]\n' "$id" "$version" "${licenses:-missing}"
  fi
done < <(
  jq -r '
    .components[] |
    [
      (.group // ""),
      (.name // ""),
      (.version // ""),
      ((.licenses // []) |
        map(
          if .license.id then .license.id
          elif .license.name then .license.name
          elif .expression then .expression
          else "UNKNOWN"
          end
        ) | join("|"))
    ] | @tsv
  ' "$SBOM"
)

printf 'License audit: %d components — %d allowed, %d exempted, %d violations\n' \
  "$total" "$compliant" "$exempted" "$violations"
if [ "$violations" -gt 0 ]; then
  printf 'License audit FAILED: %d disallowed or missing license(s).\n' "$violations" >&2
  exit 1
fi
printf 'License audit PASSED.\n'
