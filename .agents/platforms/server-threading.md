---
name: Server Threading
description: Which threads MCAgents work runs on, and the rules that let one jar run on SpigotMC, PaperMC and Folia.
tags:
  - agents/domain
  - area/platforms
related:
  - "[Bukkit Shared Core Skill](../skills/shared-core/SKILL.md)"
  - "[[module-structure]]"
source-paths:
  - bukkit/
  - platforms/engine/
updated: 2026-12-22
---

# Server Threading

## Key Concepts

- Storage and AI calls run on `CompletableFuture` threads and the HTTP client's own threads, never on a server scheduler. MCAgents schedules no server task.
- A tool runs on whatever thread completed the previous step of the AI run, so it must not touch world, entity or inventory state directly.
- Player messages use the legacy `ChatColor` API, because SpigotMC does not bundle Adventure.

## Rules and Invariants

- Never call `Bukkit.getScheduler()`: Folia has no such scheduler and throws.
- Never block a server thread on a future. The two exceptions are enable, which waits for storage, and disable, which waits for it to close.
- `folia-supported: true` stays in `platforms/engine/src/main/resources/plugin.yml`, or the plugin does not load on Folia.
