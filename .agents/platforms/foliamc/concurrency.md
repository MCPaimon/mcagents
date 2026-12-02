---
name: FoliaMC Concurrency
description: How the mcagents FoliaMC module schedules work on Folia's region threaded server
---

# FoliaMC Concurrency

- Folia has no single main thread and no Bukkit scheduler.
- `FoliaPlatformSupport` returns an executor that runs each task with
  `Bukkit.getAsyncScheduler().runNow(plugin, task)`, which is region independent and
  safe to call from any thread.
- Player messages are sent from the shared `bukkit` module with `ChatColor`, so this
  module sends none of its own.
