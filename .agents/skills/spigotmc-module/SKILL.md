---
name: spigotmc-module
description: How to change the mcagents platforms/spigotmc module, its entry point, executor and plugin.yml. Use it when you edit platforms/spigotmc/.
metadata:
  tags: agents/skill area/platforms/spigotmc
  related: "spigotmc-concurrency shared-core"
  updated: "2026-12-14"
---

# SpigotMC Module Skill

Produces a change to `platforms/spigotmc/` that keeps the module thin and in step with the other platforms.

## When to Use

- You edit anything under `platforms/spigotmc/`. How this module schedules work is in [[spigotmc-concurrency]].

## Steps

1. Keep the module to `MCAgentsPlugin` and `SpigotPlatformSupport`. Move shared logic to `bukkit` ([Bukkit Shared Core Skill](../shared-core/SKILL.md)).
2. Run world, entity, block and inventory access on the main thread. Use async only for blocking I/O, and capture world data on the main thread first.
3. When editing `platforms/spigotmc/src/main/resources/plugin.yml`, keep commands and permission nodes in step with the papermc, foliamc and engine `plugin.yml` files.

## Rules

- `SpigotPlatformSupport` is the only place that names `Bukkit.getScheduler()` for this platform.
- No NMS or `CraftBukkit` import.
- `plugin.yml` stays minimal and accurate: `main`, `api-version: '1.20'`, and real `depend` or `softdepend` entries only.
- The module builds the `MCAgentsSpigotMC` jar, is not published and has no `exportJar`.

## Verification

- Run the full build from [Build and Test](../build-and-test/SKILL.md).

## Related

- [PaperMC Module Skill](../papermc-module/SKILL.md), [FoliaMC Module Skill](../foliamc-module/SKILL.md): the sibling platform modules.
