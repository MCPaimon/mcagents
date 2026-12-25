---
name: shared-core
description: How to write code in the mcagents bukkit module so it runs unchanged on SpigotMC, PaperMC and Folia. Use it whenever you edit anything under bukkit/.
metadata:
  tags: agents/skill area/bukkit
  related: "module-structure server-threading"
  updated: "2026-12-24"
---

# Bukkit Shared Core Skill

Produces a change in `bukkit/` that compiles against the Spigot API only and works on every server.

## When to Use

- You edit anything under `bukkit/`. It holds `MCAgentsLifecycle`, which the main class starts, the `/agents` command, the readers of `config.yml` and the JSON files, the events and the built-in tools.

## Steps

1. Use the Spigot API (`org.bukkit.*`) when it already does the job. No reflection for what the API exposes, and no Paper, Folia, `CraftBukkit` or NMS import.
2. Prefer a `Listener` to a repeating task that polls state.
3. Reach storage and the AI only through a function of `MCAgentsProvider`. Do not name `AgentDatabase`, `OpenRouterPlatform`, `SavedPrompts`, `AccountPrompts` or anything in `common.account`, `common.central`, `common.client`, `common.database` or `common.workflow`.
4. Wire a feature in `MCAgentsLifecycle#start`, before the provider is registered with the services manager. `stop` unregisters it and then closes the storage; keep that order.
5. Add one JUnit test in `bukkit/src/test` for logic with a branch or a loop.
6. Run `./gradlew build`.

## Rules

- Never call `Bukkit.getScheduler()`: Folia has no such scheduler and throws. MCAgents schedules no server task.
- Storage and AI calls return a `CompletableFuture` that completes on another thread. Never wait for one on a server thread. The two exceptions are enable, which waits for storage, and disable, which waits for it to close.
- Do not touch a world, an entity or an inventory from such a thread. Sending a message is fine.
- Player messages use `ChatColor`, because SpigotMC does not bundle Adventure.
- Null check every `getPlayer`, `getEntity` and `getWorld` lookup.
- `/agents` has only `token`, `model` and `confirm`. A command that sends a prompt belongs to another plugin.
- Import classes instead of writing full names in code. Comments are in English and say why.

## Verification

- `./gradlew build` passes. `ArchitectureBoundaryTest` fails when `bukkit` names a class behind the provider.
- `folia-supported: true` is still in `bukkit/src/main/resources/plugin.yml`.
