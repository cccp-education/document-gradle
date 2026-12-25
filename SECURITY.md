# Security Policy

## Supported versions

Security fixes are applied to the latest published `0.0.x` line of
`education.cccp:document-plugin` (and the matching `workspace-bom` catalog).

## Reporting a vulnerability

Please **do not open a public issue** for a security problem. Use GitHub's
private vulnerability reporting: repository **Security → Advisories → Report a
vulnerability** (or `gh security-advisory`). Include the affected version, a
minimal AsciiDoc reproducer when relevant, and the impact you observed.

We aim to acknowledge reports within 5 working days and to ship a fix in the
next patch release; a security advisory is published once a fixed version is
available on Maven Central and the Gradle Plugin Portal.

## Threat model — document conversion

`document-plugin` converts **untrusted AsciiDoc** (OCR output, LLM-generated
content, user-supplied files) through AsciidoctorJ. Secure defaults are
enabled since the Unreleased line:

- `safeMode` defaults to `SafeMode.SAFE` (filesystem access confined to the
  document jail; opt out explicitly with `SafeMode.UNSAFE` only for trusted
  content).
- `includeGuard` defaults to `IncludeGuardMode.LENIENT` (`include::` traversal
  and absolute paths are audited and reported as warnings; use `STRICT` to
  fail-fast or `OFF` to opt out explicitly).

Recommended configuration for untrusted sources (see the consumer README):

```kotlin
converter {
    safeMode     = SafeMode.SERVER    // SAFE if includes are needed
    includeGuard = IncludeGuardMode.STRICT
    xrefValidation = XrefValidationMode.LENIENT
}
```

The `includeGuard` audit, `DocumentSecurityPolicy` coherence check, xref and
HTML link validators are defense-in-depth signals, **not a sandbox**. Do not
convert untrusted AsciiDoc on a host holding sensitive files without a safe
mode.

## Secrets and network

- The plugin never commits or logs credentials. LLM adapters read provider
  configuration from the consumer environment / gitignored files only.
- No telemetry, no network calls during conversion. Network calls happen only
  when the consumer explicitly enables an LLM-backed task (generation,
  translation) against their configured provider.
- Published artefacts are GPG-signed on Maven Central; the Gradle Plugin Portal
  distribution is built from the same tagged commit.

## Supply chain

- Build dependencies are verified: `document-plugin/gradle/verification-metadata.xml`
  pins the SHA-256 checksum of every resolved artifact, and
  `gradle.lockfile` / `settings-gradle.lockfile` pin every resolved version.
  Gradle checks them on every invocation.
- Each full CI validation (and every tag release) generates a CycloneDX SBOM
  of the published runtime surface (`build/reports/sbom/document-plugin.cdx.json`
  and `.xml`, CI job `SBOM`).
- Dependabot and CodeQL run on the repository (see `.github/dependabot.yml` and
  `.github/workflows/codeql.yml`).
