---
name: SpigotMC Module Skill
description: How to change the mcagents platforms/spigotmc module, its entry point, executor and plugin.yml
---

# SpigotMC Module Skill

Use this skill when you edit anything under `platforms/spigotmc/`. How this module
schedules work is in [SpigotMC Concurrency](../../platforms/spigotmc/concurrency.md).

## Rules

- Keep the module thin: `MCAgentsPlugin` and `SpigotPlatformSupport`, nothing else. Shared
  logic goes to `bukkit`; see [Bukkit Shared Core Skill](../bukkit/shared-core.md).
- `SpigotPlatformSupport` is the only place that names `Bukkit.getScheduler()` for this
  platform.
- World, entity, block and inventory access runs on the main thread. Async is for blocking
  I/O only; capture world data on the main thread first.
- No NMS or `CraftBukkit` import.
- `plugin.yml` stays minimal and accurate: `main`, `api-version: '1.20'`, and real
  `depend` or `softdepend` entries only. Keep commands and permission nodes in step with
  the other three `plugin.yml` files (papermc, foliamc, engine).
- The module builds the `MCAgentsSpigotMC` jar, is not published and has no `exportJar`.
