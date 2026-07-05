# Architecture & Technical Standards

`mcagents` is a single Gradle multi project build that produces the MCPaimon
Minecraft AI framework. Every module shares one semantic version
(`project-version` in `gradle.properties`, currently `1.0.0`) and the group
`io.github.mcpaimon`. Inter module dependencies are wired with Gradle project
references, not published coordinates.

## Modules

| Module | Path | Publishes | Purpose |
|---|---|---|---|
| api | `api/` | `io.github.mcpaimon:api` | Pure Java interfaces and immutable data models (`IAIDatabase`, the `AI*` models). Async contracts via `CompletableFuture`. |
| tools | `tools/` | `io.github.mcpaimon:mcagents-tools` | Pure Java tool creation contracts: the `AITool` interface. Depends on `api` only. |
| common | `common/` | `io.github.mcpaimon:common` | Pure Java cross platform data layer: SQLite, MySQL, PostgreSQL and MongoDB backends, the remote API client, and `MCAgentsProvider`. Depends on `api` and `tools`. |
| bukkit | `bukkit/` | `io.github.mcpaimon:bukkit` | Shared Bukkit platform core: the `/ai` command and handlers, chat listener, events, prompt test manager, tab completer, and built-in AI tools reused by every platform. Compiles against the Spigot API. Depends on `api` and `common`; never on a platform module. |
| spigotmc | `platforms/spigotmc/` | `io.github.mcpaimon:spigotmc` | SpigotMC entry point. Shaded into the runnable `MCAgentsSpigotMC` jar. |
| papermc | `platforms/papermc/` | `io.github.mcpaimon:papermc` | PaperMC entry point. Shaded into the runnable `MCAgentsPaperMC` jar. |
| foliamc | `platforms/foliamc/` | `io.github.mcpaimon:foliamc` | FoliaMC entry point, respecting regionised threading. Shaded into the runnable `MCAgentsFoliamc` jar. |

## Boundaries

- `api` MUST stay pure Java: interfaces and immutable models only, no platform
  (Bukkit, Paper, Spigot, Folia) or database driver types, async via
  `CompletableFuture`.
- `tools` MUST stay pure Java: it contains the `AITool` interface and its own
  code only, so any project can depend on `mcagents-tools` to create custom
  tools. Tool implementations that need the Spigot API live in `bukkit` or in
  extensions, never here.
- `common` MUST stay pure Java and is strictly responsible for getting and
  setting data from the database and the remote API client. No platform code.
- `bukkit` holds shared platform logic on the pure Bukkit API. Push shared
  bootstrap up here (see `MCAgentsCore`) and keep the platform modules thin.
- Platform modules (`spigotmc`, `papermc`, `foliamc`) are thin entry points plus
  resources. They depend on `api` and `common` and the relevant
  `io.github.mcengine` artifacts, and shade their runtime classpath into the
  plugin jar. Per platform threading rules live under
  `.agents/platforms/<platform>/concurrency.md`.

## Dependencies

- Inter module: use `project(':api')`, `project(':common')` and so on. Never
  pin a published version for a sibling module.
- `io.github.mcengine` artifacts use static published versions resolved from the
  MCEngine GitHub Packages repository.
- Every module publishes to the `MCPaimon/mcagents` GitHub Packages repository
  with stable artifact ids (`api`, `mcagents-tools`, `common`, `bukkit`,
  `spigotmc`, `papermc`, `foliamc`).
