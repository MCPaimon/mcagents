---
name: 2026-11-08 Gradle Plugin Adoption
description: Task record for moving the mcagents root build.gradle onto the shared io.github.mcengine.build-logic convention plugin, released as 6.8.1.
tags:
  - agents/history
  - area/build
date: 2026-11-08
related:
  - "[[0002-adopt-mcengine-convention-plugin]]"
  - "[[gradle-properties]]"
---

# 2026-11-08 Gradle Plugin Adoption

**Status:** done

## Goal

Replace the build logic this repository's root `build.gradle` copies from the other
plugins with `id 'io.github.mcengine.build-logic' version '0.1.0'` from
MCEngine/gradle-plugin, without changing what the build produces.

## Objective

* `settings.gradle` resolves the plugin from
  `https://maven.pkg.github.com/MCEngine/gradle-plugin`.
* The root `build.gradle` is the `plugins { }` block plus an `mcengineBuild { }` block
  for what differs from the plugin's defaults.
* No module names a Shadow version; the plugin supplies Shadow 9.4.1.
* Published coordinates stay `io.github.mcpaimon:mcagents-{api,common,bukkit,tools}`.
* `./gradlew build` passes; Publish and Release green on 6.8.1.

## Decisions

The owner was away and asked for the recommended option at every fork.

* Release as **6.8.1**.
* Instruction files under `.agents/rules/` that describe the old root build are left for
  the owner as discovery findings.

## Tasks

| # | Title | Branch | PR |
|---|---|---|---|
| 1 | Plan and task record | `plan/gradle-plugin-adoption` | #64 |
| 2 | Apply the convention plugin | `build/gradle-plugin` | #65 |
| 3 | Release 6.8.1 | `release/6.8.1` | #66 |

## Progress

### Task 1 — plan/gradle-plugin-adoption

Wrote this record.

### Task 2 — build/gradle-plugin

`settings.gradle` gained the `pluginManagement` repository for the plugin; the root
`build.gradle` is now the plugin plus `mcengineBuild { }`; module builds dropped the
Shadow version. Modules read `rootProject.name` instead of the removed `rootProject.ext.artifactPrefix` (same value); `tools` stays published. Verified locally with `./gradlew build` against the plugin
published to Maven Local.

### Task 3 — release/6.8.1

`project-version` → 6.8.1, `wiki/logs/6/8/1/CHANGELOG.md`, the log index row
where the repository keeps one, and the PR column. Record closed.
