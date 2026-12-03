---
name: Bukkit Shared Core Skill
description: How to write code in the mcagents bukkit module so it runs unchanged on SpigotMC, PaperMC and Folia
---

# Bukkit Shared Core Skill

Use this skill when you edit anything under `bukkit/`. What the module holds and may
depend on is in [Module Structure and Boundaries](../../architecture/structure.md).

## Decide first

1. Does the change belong here? If it differs per platform, it goes behind
   `PlatformSupport` and into a platform module. Build nothing platform specific here.
2. Does the Spigot API (`org.bukkit.*`) already do it? Use it.
3. Does behaviour differ per platform? Add a method to `PlatformSupport` and let each
   platform module implement it. `bukkit` ships the abstraction only.
4. Prefer a `Listener` to a repeating task that polls state.

## Rules

- Spigot API only. No Paper, Folia or Spigot internals, and no `CraftBukkit` or NMS
  import.
- Never call `Bukkit.getScheduler()` here: it does not exist on Folia. Work that must go
  back to the server uses `AbstractMCAgentsPlugin.getAsyncExecutor()`. Persistence and AI
  calls stay on `CompletableFuture` threads.
- Reach storage and the AI only through `MCAgentsProvider`. `ArchitectureBoundaryTest`
  fails the build otherwise.
- Player messages use `ChatColor`, because SpigotMC does not bundle Adventure.
- Null check every `getPlayer`, `getEntity` and `getWorld` lookup before use.
- Do not use reflection for what the API already exposes.
- A feature that would appear in all three platform modules lives here, wired in
  `MCAgentsCore`. The enable and disable lifecycle stays in `AbstractMCAgentsPlugin`.
- Non-trivial logic gets one JUnit test in `bukkit/src/test`.
