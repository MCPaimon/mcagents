---
name: FoliaMC Concurrency
description: How the mcagents FoliaMC module schedules work on Folia's region threaded server.
tags:
  - agents/domain
  - area/platforms/foliamc
related:
  - "[FoliaMC Module Skill](../skills/foliamc-module/SKILL.md)"
source-paths:
  - platforms/foliamc/
updated: 2026-12-04
---

# FoliaMC Concurrency

Folia has no single main thread and no Bukkit scheduler.

## Key Concepts

- `FoliaPlatformSupport` returns an executor that runs each task with `Bukkit.getAsyncScheduler().runNow(plugin, task)`, which is region independent and safe to call from any thread.
- Player messages are sent from the shared `bukkit` module with `ChatColor`, so this module sends none of its own.
- `folia-supported: true` is declared in `platforms/foliamc/src/main/resources/plugin.yml` and `platforms/engine/src/main/resources/plugin.yml`.
