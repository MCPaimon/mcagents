---
name: Gradle Properties
description: The project identity keys and the single version carrier declared in gradle.properties for the mcagents build.
tags:
  - agents/domain
  - area/build
related:
  - "[Prepare a Release](../skills/prepare-release/SKILL.md)"
source-paths:
  - gradle.properties
updated: 2026-12-04
---

# Gradle Properties

`gradle.properties` declares the project identity that the MCEngine convention plugin (`io.github.mcengine.build-logic`) reads for every module.

## Key Concepts

Keep all of these keys:

```properties
project-group=io.github.mcpaimon
git-org-name=MCPaimon
git-repository=mcagents
git-repository-id=
project-version=
```

## Rules and Invariants

- `project-version` is the only version in the build. Every module, published or not, uses it.
- Change `project-version` only when a release is prepared, and only with the owner's approval (see [Prepare a Release](../skills/prepare-release/SKILL.md)). ^version-approval
- Release notes for a version live in `wiki/logs/{Major}/{Minor}/{Patch}/CHANGELOG.md`. The Release workflow attaches that file as the GitHub release notes ([[release-workflows]]).
