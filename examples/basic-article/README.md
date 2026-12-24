# basic-article

Minimal consumer of `education.cccp.document`.

```bash
cd examples/basic-article
../../gradlew -p . convertDocumentToHtml convertDocumentToEpub reportDocumentAccessibility
```

Outputs land in `build/docs/document/` (`article.html`, `article.epub`,
`a11y-report.json`). Requires Gradle 9.9.4 + JDK 25 and the plugin resolved
from Maven Central / the Gradle Plugin Portal (or `publishToMavenLocal` from
`../../document-plugin`).
