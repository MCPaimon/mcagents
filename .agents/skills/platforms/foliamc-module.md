---
name: FoliaMC Module Skill
description: How to change the mcagents platforms/foliamc module safely on Folia's region threaded server. Use it when you edit platforms/foliamc/ or any code that must run on Folia.
tags:
  - agents/skill
  - area/platforms/foliamc
related:
  - "[[foliamc-concurrency]]"
  - "[[shared-core]]"
updated: 2026-12-04
---

# FoliaMC Module Skill

Produces a change to `platforms/foliamc/` that keeps the module thin and Folia safe.

## When to Use

- You edit anything under `platforms/foliamc/`, or any code that must run on Folia.
- How this module schedules work today is in [[foliamc-concurrency]].

## Steps

1. Keep the module to `MCAgentsPlugin` and `FoliaPlatformSupport`. Move shared logic to `bukkit` ([[shared-core]]).
2. Pick the scheduler by what the work touches. Never call `Bukkit.getScheduler()`:
   - an entity: `entity.getScheduler().run(plugin, task, retired)`, always with a `retired` callback;
   - a block or location: `Bukkit.getRegionScheduler()`;
   - server wide state: `Bukkit.getGlobalRegionScheduler()`;
   - I/O with no world access: `Bukkit.getAsyncScheduler()`, which `FoliaPlatformSupport` already uses.
3. Touch entity, chunk or block data only from the thread that owns it. Check with `Bukkit.isOwnedByCurrentRegion(...)` when crossing a boundary. Teleport with `teleportAsync`.
4. Protect the plugin's own shared state with concurrent collections or synchronization; region ownership does not protect it.

## Rules

- `folia-supported: true` must stay in the foliamc and engine `plugin.yml` files, or the plugin will not load on Folia.
- The module builds the `MCAgentsFoliaMC` jar, is not published and has no `exportJar`.

## Verification

- Run the full build from [[build-and-test]].

## Related

- [[papermc-module]], [[spigotmc-module]]: the sibling platform modules.
