#!/usr/bin/env bash
# GBL-013 US-5 (wave 2) — CI contract for document-gradle.
# The functional/BDD shards and the release publishing stay on the sharded jobs;
# this contract covers the static, unit and publication gates.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT/document-plugin"

job="${1:-}"
# GBL-014 — publication channel: default central; `jitpack` is the disabled
# fallback channel (`-Pchannel=jitpack`), kept on purpose (never removed).
channel="${CHANNEL:-central}"
case "$job" in
  fast)
    ./gradlew ktlintCheck spotlessCheck validatePlugins checkKotlinAbi verifyChannel -Pchannel="$channel" --no-daemon --console=plain
    ;;
  test)
    ./gradlew test verifyChannel -Pchannel="$channel" --no-daemon --console=plain
    ;;
  guards)
    # GBL-021-4 — fast scope: publication + stdlib boundary guards only.
    ./gradlew guardsTest -Pchannel="$channel" --no-daemon --console=plain
    ./gradlew verifyChannel -Pchannel="$channel" --no-daemon --console=plain
    ;;
  smoke)
    # GBL-019 US-2 — the deliverable smoke: converts the reduced fixture through
    # the production converter and asserts the *usage* properties (PDFBox,
    # epubcheck). Deliberately outside `check`: never a green build for an
    # unusable artefact.
    ./gradlew smokeTest -Pchannel="$channel" --no-daemon --console=plain
    ;;
  coverage)
    # DOC-PRO-QUALITY — Kover gate: the unit suite (`test`) is instrumented, the
    # XML report is generated and the 85 % threshold is enforced by the
    # conventions task. `functionalTest` also feeds coverage when run, but this
    # gate job deliberately measures the unit suite only (86.51 % measured, run
    # 51861197920); the functional/BDD shards keep their own jobs.
    ./gradlew test koverThresholdCheck -Pchannel="$channel" --no-daemon --console=plain
    ;;
  sbom)
    # DOC-PRO-SECURITY (P0-4) — CycloneDX SBOM of the published runtime surface.
    ./gradlew cyclonedxDirectBom -Pchannel="$channel" --no-daemon --console=plain
    ;;
  licenseAudit)
    # DOC-PRO-RELEASE (P2-4) — dependency license audit from the generated SBOM.
    "$ROOT/ci/license-audit.sh"
    ;;
  dokka)
    # DOC-PRO-DOCS (P1-7) — API reference (Dokka HTML).
    ./gradlew dokkaGeneratePublicationHtml -Pchannel="$channel" --no-daemon --console=plain
    ;;
  publish)
    case "${PUBLISH_TARGET:-local}" in
      local)
        ./gradlew publishToMavenLocal -Pchannel="$channel" --no-daemon --console=plain
        ;;
      central)
        # GBL-014 — the nmcp aggregation is a central-channel task only.
        ./gradlew publishAggregationToCentralPortal -Pchannel=central --no-daemon --console=plain
        ;;
      portal)
        ./gradlew publishPlugins -Pchannel=central --no-daemon --console=plain
        ;;
      *)
        printf 'unsupported publish target for document-gradle: %s\n' "$PUBLISH_TARGET" >&2
        printf 'supported: local | central | portal\n' >&2
        exit 2
        ;;
    esac
    ;;
  *)
    printf 'unsupported job for document-gradle: %s\n' "${job:-<none>}" >&2
    printf 'supported: fast | test | guards | smoke | coverage | sbom | licenseAudit | dokka | publish\n' >&2
    exit 2
    ;;
esac
