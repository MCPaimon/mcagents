---
name: shared-core
description: How to write code in the mcagents bukkit module so it runs unchanged on SpigotMC, PaperMC and Folia. Use it whenever you edit anything under bukkit/.
metadata:
  tags: agents/skill area/bukkit
  related: "module-structure build-and-test"
  updated: "2026-12-14"
---

# Bukkit Shared Core Skill

Produces a change in `bukkit/` that compiles against the Spigot API only and works on every platform module.

## When to Use

- You edit anything under `bukkit/`.
- What the module holds and may depend on is in [[module-structure]].

## Steps

1. Decide whether the change belongs here. If it differs per platform, add a method to `PlatformSupport` and let each platform module implement it; `bukkit` ships the abstraction only.
2. Use the Spigot API (`org.bukkit.*`) when it already does the job. Do not use reflection for what the API already exposes.
3. Prefer a `Listener` to a repeating task that polls state.
4. Wire a feature that would appear in all three platform modules in `MCAgentsCore`. Keep the enable and disable lifecycle in `AbstractMCAgentsPlugin`.
5. Add one JUnit test in `bukkit/src/test` for non-trivial logic.

## Rules

- Spigot API only. No Paper, Folia or Spigot internals, and no `CraftBukkit` or NMS import.
- Never call `Bukkit.getScheduler()` here: it does not exist on Folia. Work that must go back to the server uses `AbstractMCAgentsPlugin.getAsyncExecutor()`. Persistence and AI calls stay on `CompletableFuture` threads.
- Reach storage and the AI only through `MCAgentsProvider` ([[module-structure#^provider-facade]]).
- Player messages use `ChatColor`, because SpigotMC does not bundle Adventure.
- Null check every `getPlayer`, `getEntity` and `getWorld` lookup before use.
- Follow [[java-code-style]].

## Verification

- Run the tests and the full build from [Build and Test](../build-and-test/SKILL.md). `ArchitectureBoundaryTest` fails if `bukkit` names a `common` internal.

## Related

- [SpigotMC Module Skill](../spigotmc-module/SKILL.md), [PaperMC Module Skill](../papermc-module/SKILL.md), [FoliaMC Module Skill](../foliamc-module/SKILL.md): the platform modules built on this core.
