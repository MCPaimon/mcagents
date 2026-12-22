---
name: GitHub Packages Credentials
description: The two environment variables mcagents uses to publish its library modules to GitHub Packages.
tags:
  - agents/domain
  - area/build
related:
  - "[Build and Test](../skills/build-and-test/SKILL.md)"
source-paths:
  - build.gradle
updated: 2026-12-22
---

# GitHub Packages Credentials

GitHub Packages access uses exactly two environment variables, which GitHub Actions provides.

## Key Concepts

| Variable | Used as |
|---|---|
| `GITHUB_ACTOR` | Username. |
| `GITHUB_TOKEN` | Password or token. |

The convention plugin reads them to publish the library modules to the `MCPaimon/mcagents` package repository. A plain build needs neither: the convention plugin itself comes from the Gradle Plugin Portal.

## Rules and Invariants

- Do not add other fallbacks such as `AGENT_GITHUB_*` or `USER_GITHUB_*`.
- To publish locally, export both variables yourself. Never write their values into any file.
