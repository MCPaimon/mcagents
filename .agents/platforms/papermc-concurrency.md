---
name: PaperMC Concurrency
description: How the mcagents PaperMC module schedules work off the main server thread.
tags:
  - agents/domain
  - area/platforms/papermc
related:
  - "[PaperMC Module Skill](../skills/papermc-module/SKILL.md)"
source-paths:
  - platforms/papermc/
updated: 2026-12-04
---

# PaperMC Concurrency

The PaperMC module uses the scheduler Paper inherits from Bukkit.

## Key Concepts

- `PaperPlatformSupport` returns an executor that runs each task with `Bukkit.getScheduler().runTaskAsynchronously(plugin, task)`.
- Heavy work, AI calls and database access stay off the main thread. Go back to the main thread only to call a thread-unsafe Bukkit or Paper API.
- Player messages are sent from the shared `bukkit` module with `ChatColor`, so this module sends none of its own.
