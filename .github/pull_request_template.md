## Summary

<!-- What does this PR change and why? -->

## Type

- [ ] Bug fix
- [ ] Feature
- [ ] Documentation / governance
- [ ] Build / CI / release

## Checklist

- [ ] `cd document-plugin && ./gradlew compileKotlin compileTestKotlin compileFunctionalTestKotlin ktlintCheck validatePlugins` is green
- [ ] Behaviour change is covered by a unit / functional / Cucumber test
- [ ] No secret, no hardcoded personal path
- [ ] Docs (README / task descriptions / CHANGELOG) updated when needed
- [ ] `test` is delegated to CI (Local = Build, Tests = CI)
