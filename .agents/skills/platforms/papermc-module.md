---
name: PaperMC Module Skill
description: How to change the mcagents platforms/papermc module, its entry point, executor and plugin.yml
---

# PaperMC Module Skill

Use this skill when you edit anything under `platforms/papermc/`. How this module
schedules work is in [PaperMC Concurrency](../../platforms/papermc/concurrency.md).

## Rules

- Keep the module thin: `MCAgentsPlugin` and `PaperPlatformSupport`, nothing else. Shared
  logic goes to `bukkit`; see [Bukkit Shared Core Skill](../bukkit/shared-core.md).
- It compiles against `paper-api`, but player messages come from `bukkit` with
  `ChatColor`. Do not add Adventure or other Paper-only APIs here unless the feature is
  Paper only and has no place in `bukkit`.
- The plugin ships a plain `plugin.yml`, not `paper-plugin.yml`, so the same layout works
  for the universal engine jar.
- World, entity and inventory work stays on the main thread. Never load chunks
  synchronously in a loop; use `World#getChunkAtAsync`.
- No NMS import.
- `plugin.yml` keeps `api-version: '1.20'` and stays in step with the other three
  `plugin.yml` files (spigotmc, foliamc, engine).
- The module builds the `MCAgentsPaperMC` jar, is not published and has no `exportJar`.
