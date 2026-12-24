---
name: prepare-release
description: How to prepare an mcagents release on a release/{version} branch so the Publish and Release workflows ship it. Use it only when the owner has approved a version.
metadata:
  tags: agents/skill area/release
  related: "gradle-properties release-workflows wiki-pages"
  updated: "2026-12-24"
---

# Prepare a Release

Produces a `release/{version}` pull request whose merge publishes the library modules, tags `v{version}` and attaches the universal jar to a GitHub release.

## When to Use

- The owner has approved a new `{Major}.{Minor}.{Patch}` version. Never choose or change a version without that approval.

## Prerequisites

- All changes for the release are merged into `master`, and the build passes.
- `project-version` in `gradle.properties` is the only version in the build; every module uses it.

## Steps

1. Branch `release/{version}` (no `v`) from `master`.
2. Set `project-version={version}` in `gradle.properties`.
3. Add `wiki/logs/{Major}/{Minor}/{Patch}/CHANGELOG.md`, following the format of the previous version's file (title `# Changelog — {version}`, a `**Released:**` date, then sections such as `## Added` and `## Changed` with pull request numbers).
4. Add the version's row at the top of the release log table in `wiki/README.md`.
5. Write the version into what names the coming one: `grep -rn "mcagents-.*:[0-9]" skills wiki/extensions.md`.
6. Update the version in `.agents/state/project-status.md`.
7. Commit as `chore(release): release {version}` and open the pull request into `master`.

## Verification

- After the merge, the Publish run succeeds and creates tag `v{version}`, then the Release run attaches `MCAgents-{version}.jar` to the GitHub release, with the changelog as its notes.
- GitHub Packages holds `mcagents-api`, `mcagents-common` and `mcagents-bukkit` with the version.

## Troubleshooting

> [!failure] Publish stops without publishing
> Tag `v{version}` already exists, or `{version}` in the branch name does not match `project-version`. Fix the version; retry with `workflow_dispatch` on `master`.
