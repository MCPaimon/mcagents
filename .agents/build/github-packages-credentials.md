---
name: GitHub Packages Credentials
description: The two environment variables mcagents uses to read the MCLibs libraries from GitHub Packages and to publish its own.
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

The convention plugin reads them to publish the library modules to the `MCPaimon/mcagents` package repository. A build needs them too: `packageRepositories` in `build.gradle` names `MCEngine/plugin-libs`, and GitHub Packages answers no anonymous request, so the token needs `read:packages`.

## Rules and Invariants

- Do not add other fallbacks such as `AGENT_GITHUB_*` or `USER_GITHUB_*`.
- To build or publish locally, export both variables yourself. Never write their values into any file.
