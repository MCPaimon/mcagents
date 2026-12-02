---
name: GitHub Credentials
description: The two environment variables mcagents uses to authenticate with GitHub Packages
---

# GitHub Credentials

GitHub Packages access uses exactly two environment variables, which GitHub Actions
provides:

| Variable | Used as |
|---|---|
| `GITHUB_ACTOR` | Username. |
| `GITHUB_TOKEN` | Password or token. |

They are read in two places:

- `settings.gradle`, to resolve the MCEngine convention plugin from
  `https://maven.pkg.github.com/MCEngine/gradle-plugin`.
- The convention plugin's publishing setup, to publish the library modules to the
  `MCPaimon/mcagents` package repository.

Do not add other fallbacks such as `AGENT_GITHUB_*` or `USER_GITHUB_*`. To build or
publish locally, export both variables yourself.
