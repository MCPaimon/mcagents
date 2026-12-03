---
name: FoliaMC Module Skill
description: How to change the mcagents platforms/foliamc module safely on Folia's region threaded server
---

# FoliaMC Module Skill

Use this skill when you edit anything under `platforms/foliamc/`, or any code that must
run on Folia. How this module schedules work today is in
[FoliaMC Concurrency](../../platforms/foliamc/concurrency.md).

## Rules

- Keep the module thin: `MCAgentsPlugin` and `FoliaPlatformSupport`, nothing else. Shared
  logic goes to `bukkit`; see [Bukkit Shared Core Skill](../bukkit/shared-core.md).
- Never call `Bukkit.getScheduler()`. Pick the scheduler by what the work touches:
  - an entity: `entity.getScheduler().run(plugin, task, retired)`, always with a
    `retired` callback;
  - a block or location: `Bukkit.getRegionScheduler()`;
  - server wide state: `Bukkit.getGlobalRegionScheduler()`;
  - I/O with no world access: `Bukkit.getAsyncScheduler()`, which `FoliaPlatformSupport`
    already uses.
- Touch entity, chunk or block data only from the thread that owns it. Check with
  `Bukkit.isOwnedByCurrentRegion(...)` when crossing a boundary.
- Teleport with `teleportAsync`.
- Region ownership does not protect the plugin's own shared state. Use concurrent
  collections or synchronization for anything several threads touch.
- `folia-supported: true` must stay in the foliamc and engine `plugin.yml` files, or the
  plugin will not load on Folia.
- The module builds the `MCAgentsFoliaMC` jar, is not published and has no `exportJar`.
