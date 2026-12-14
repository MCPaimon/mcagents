---
name: SpigotMC Concurrency
description: How the mcagents SpigotMC module schedules work off the main server thread.
tags:
  - agents/domain
  - area/platforms/spigotmc
related:
  - "[SpigotMC Module Skill](../skills/spigotmc-module/SKILL.md)"
source-paths:
  - platforms/spigotmc/
updated: 2026-12-04
---

# SpigotMC Concurrency

The SpigotMC module uses the Bukkit scheduler for off-thread work.

## Key Concepts

- `SpigotPlatformSupport` returns an executor that runs each task with `Bukkit.getScheduler().runTaskAsynchronously(plugin, task)`.
- Heavy work, AI calls and database access stay off the main thread. Go back to the main thread only to call a thread-unsafe Bukkit API.
- SpigotMC does not bundle Adventure. Player messages are sent from `bukkit` with the legacy `ChatColor` API, which runs on every platform.
