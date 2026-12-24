---
name: shared-core
description: How to write code in the mcagents bukkit module so it runs unchanged on SpigotMC, PaperMC and Folia. Use it whenever you edit anything under bukkit/.
metadata:
  tags: agents/skill area/bukkit
  related: "module-structure build-and-test"
  updated: "2026-12-24"
---

# Bukkit Shared Core Skill

Produces a change in `bukkit/` that compiles against the Spigot API only and works on every server.

## When to Use

- You edit anything under `bukkit/`.
- What the module holds and may depend on is in [[module-structure]].

## Steps

1. Check the threads the change runs on against [[server-threading]].
2. Use the Spigot API (`org.bukkit.*`) when it already does the job. Do not use reflection for what the API already exposes.
3. Prefer a `Listener` to a repeating task that polls state.
4. Wire a feature in `MCAgentsPlugin#onEnable`, before the `AgentService` is registered. Add a built-in AI tool to `BuiltInTools`, following `TOOL_CREATOR.md`.
5. Add one JUnit test in `bukkit/src/test` for non-trivial logic.

## Rules

- Spigot API only. No Paper, Folia or Spigot internals, and no `CraftBukkit` or NMS import.
- Never call `Bukkit.getScheduler()` here: it does not exist on Folia. Persistence and AI calls stay on `CompletableFuture` threads.
- Reach storage and the AI only through the functions of `MCAgentsProvider` ([[module-structure#^provider-facade]]).
- Player messages use `ChatColor`, because SpigotMC does not bundle Adventure.
- Null check every `getPlayer`, `getEntity` and `getWorld` lookup before use.
- Follow [[java-code-style]].

## Verification

- Run the tests and the full build from [Build and Test](../build-and-test/SKILL.md). `ArchitectureBoundaryTest` fails if `bukkit` names a `common` internal.

## Related

- [[server-threading|Server Threading]]: threads and Folia rules.
