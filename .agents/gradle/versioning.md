# Versioning Specification & CI/CD

## Versioning

The build uses a single semantic version shared by every module, declared once
as `project-version` in `gradle.properties` (currently `1.0.0`). There is no
`project-iteration` counter.

### Format

```text
MAJOR.MINOR.PATCH
```

- **MAJOR**: incompatible API changes.
- **MINOR**: backward compatible functionality.
- **PATCH**: backward compatible fixes.

CI builds may append build metadata, for example `1.0.0-build.${build number}`.
Releases use the bare `MAJOR.MINOR.PATCH`.

### Workflow

Bump `project-version` in `gradle.properties` only when preparing a release. A
code change that affects the built plugin does not require a separate counter
bump; the semantic version is the single source of truth for every module.
