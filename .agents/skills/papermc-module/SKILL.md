---
name: papermc-module
description: How to change the mcagents platforms/papermc module, its entry point, executor and plugin.yml. Use it when you edit platforms/papermc/.
metadata:
  tags: agents/skill area/platforms/papermc
  related: "papermc-concurrency shared-core"
  updated: "2026-12-14"
---

# PaperMC Module Skill

Produces a change to `platforms/papermc/` that keeps the module thin and in step with the other platforms.

## When to Use

- You edit anything under `platforms/papermc/`. How this module schedules work is in [[papermc-concurrency]].

## Steps

1. Keep the module to `MCAgentsPlugin` and `PaperPlatformSupport`. Move shared logic to `bukkit` ([Bukkit Shared Core Skill](../shared-core/SKILL.md)).
2. Keep world, entity and inventory work on the main thread. Never load chunks synchronously in a loop; use `World#getChunkAtAsync`.
3. When editing `platforms/papermc/src/main/resources/plugin.yml`, make the same change in the spigotmc, foliamc and engine `plugin.yml` files.

## Rules

- It compiles against `paper-api`, but player messages come from `bukkit` with `ChatColor`. Do not add Adventure or other Paper-only APIs here unless the feature is Paper only and has no place in `bukkit`.
- The plugin ships a plain `plugin.yml`, not `paper-plugin.yml`, so the same layout works for the universal engine jar.
- No NMS import.
- `plugin.yml` keeps `api-version: '1.20'`.
- The module builds the `MCAgentsPaperMC` jar, is not published and has no `exportJar`.

## Verification

- Run the full build from [Build and Test](../build-and-test/SKILL.md).

## Related

- [SpigotMC Module Skill](../spigotmc-module/SKILL.md), [FoliaMC Module Skill](../foliamc-module/SKILL.md): the sibling platform modules.
