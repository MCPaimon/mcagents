---
name: Prepare a Release
description: How to prepare an mcagents release on a release/{version} branch so the Publish and Release workflows ship it. Use it only when the owner has approved a version.
tags:
  - agents/skill
  - area/release
related:
  - "[[gradle-properties]]"
  - "[[release-workflows]]"
  - "[[wiki-pages]]"
updated: 2026-12-04
---

# Prepare a Release

Produces a `release/{version}` pull request whose merge publishes the library modules, tags `v{version}` and attaches the universal jar to a GitHub release.

## When to Use

- The owner has approved a new `{Major}.{Minor}.{Patch}` version ([[gradle-properties#^version-approval]]).

## Prerequisites

- All changes for the release are merged into `master`.

## Steps

1. Branch `release/{version}` (no `v`) from `master`.
2. Set `project-version={version}` in `gradle.properties`.
3. Add `wiki/logs/{Major}/{Minor}/{Patch}/CHANGELOG.md`, following the format of the previous version's file (title `# Changelog — {version}`, a `**Released:**` date, then sections such as `## Added` and `## Changed` with pull request numbers).
4. Add the version's row at the top of the release log table in `wiki/README.md`.
5. Commit as `chore(release): release {version}` and open the pull request into `master`.

## Verification

- After the merge, the Publish run succeeds and creates tag `v{version}`, then the Release run attaches `MCAgents-{version}.jar` ([[release-workflows]]).

## Troubleshooting

> [!failure] Publish stops without publishing
> Tag `v{version}` already exists, or `{version}` in the branch name does not match `project-version`. Fix the version; retry with `workflow_dispatch` on `master`.
