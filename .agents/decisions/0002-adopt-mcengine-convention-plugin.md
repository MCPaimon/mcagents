---
name: 0002 Adopt the MCEngine Convention Plugin
description: The root build applies io.github.mcengine.build-logic instead of carrying its own copy of the shared build logic.
tags:
  - agents/decision
date: 2026-11-08
status: accepted
related:
  - "[[2026-11-08-gradle-plugin-adoption]]"
  - "[[module-structure]]"
---

# 0002 Adopt the MCEngine Convention Plugin

## Context

The root `build.gradle` copied build logic (group, version, toolchain, publishing, Shadow) that other MCPaimon plugins also carried.

## Decision

Apply `id 'io.github.mcengine.build-logic' version '0.1.0'`, resolved from `https://maven.pkg.github.com/MCEngine/gradle-plugin` in `settings.gradle`, and keep only an `mcengineBuild { }` block for what differs from its defaults. Released as 6.8.1.

## Update 2026-12-22

The build uses version 0.3.0 from the Gradle Plugin Portal with `pluginName` set, so the plugin also supplies the server APIs, the tests, the module wiring and the shaded jar. No GitHub login is needed to build, `platforms/engine` is the only platform module, and `mcagents-tools` is no longer published. This replaces the resolution and coordinates below.

## Consequences

- Resolving the build needs `GITHUB_ACTOR` and `GITHUB_TOKEN` ([[github-packages-credentials]]).
- No module names a Shadow version; the plugin supplies it.
- Published coordinates stay `io.github.mcpaimon:mcagents-{api,common,bukkit,tools}`.

## Evidence

- `build.gradle`, `settings.gradle`
- Commit `238d0a6` (`build: apply the shared MCEngine convention plugin`)
- [[2026-11-08-gradle-plugin-adoption]]
