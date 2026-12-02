---
name: PaperMC Concurrency
description: How the mcagents PaperMC module schedules work off the main server thread
---

# PaperMC Concurrency

- `PaperPlatformSupport` returns an executor that runs each task with
  `Bukkit.getScheduler().runTaskAsynchronously(plugin, task)`, the scheduler Paper
  inherits from Bukkit.
- Heavy work, AI calls and database access stay off the main thread. Go back to the
  main thread only to call a thread-unsafe Bukkit or Paper API.
- Player messages are sent from the shared `bukkit` module with `ChatColor`, so this
  module sends none of its own.
