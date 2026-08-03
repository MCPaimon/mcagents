# Architecture & Technical Standards

`mcagents` is a single Gradle multi project build that produces the MCPaimon
Minecraft AI framework. Every module shares one semantic version
(`project-version` in `gradle.properties`, currently `4.0.0`) and the group
`io.github.mcpaimon`. Inter module dependencies are wired with Gradle project
references, not published coordinates.

## Modules

| Module | Path | Publishes | Purpose |
|---|---|---|---|
| api | `api/` | `io.github.mcpaimon:mcagents-api` | Pure Java interfaces and immutable data models (`IAIDatabase`, the `AI*` models). Async contracts via `CompletableFuture`. |
| tools | `tools/` | `io.github.mcpaimon:mcagents-tools` | Pure Java tool creation contracts: the `AITool` interface. Depends on `api` only. |
| common | `common/` | `io.github.mcpaimon:mcagents-common` | Pure Java cross platform data layer: SQLite, MySQL, PostgreSQL, MongoDB and central API backends, the workflow client, and `MCAgentsProvider`. Depends on `api` and `tools`. |
| bukkit | `bukkit/` | `io.github.mcpaimon:mcagents-bukkit` | Shared Bukkit platform core: `MCAgentsPlugin` (the entry point every platform jar declares), the `/ai` command and handlers, chat listener, events, prompt test manager, tab completer, and built-in AI tools reused by every platform. Compiles against the Spigot API. Depends on `api` and `common`; never on a platform module. |
| spigotmc | `platforms/spigotmc/` | not published | SpigotMC entry point. Shaded into the runnable `MCAgentsSpigotMC` jar. |
| papermc | `platforms/papermc/` | not published | PaperMC entry point. Shaded into the runnable `MCAgentsPaperMC` jar. |
| foliamc | `platforms/foliamc/` | not published | FoliaMC entry point, respecting regionised threading. Shaded into the runnable `MCAgentsFoliaMC` jar. |
| engine | `platforms/engine/` | not published | Universal packaging. One runnable `MCAgents` jar for every platform; no source of its own. |

## Boundaries

- `api` MUST stay pure Java: interfaces and immutable models only, no platform
  (Bukkit, Paper, Spigot, Folia) or database driver types, async via
  `CompletableFuture`.
- `tools` MUST stay pure Java: it contains the `AITool` interface and its own
  code only, so any project can depend on `mcagents-tools` to create custom
  tools. Tool implementations that need the Spigot API live in `bukkit` or in
  extensions, never here.
- `common` MUST stay pure Java and is strictly responsible for storage and the
  AI workflow. No platform code.
- `MCAgentsProvider` is the single source of truth and the module's whole
  public surface. It owns the storage backend and the workflow client and keeps
  both private; callers build one with `MCAgentsProvider.create(type, options,
  ...)`. The package-private `DatabaseFactory` is the ONLY place that may name a
  concrete backend. When a caller needs something new, add it to the provider —
  never reach past it. `ArchitectureBoundaryTest` in `common` fails the build if
  bukkit or a platform module names `IAIDatabase`, a backend, or the client.
- `bukkit` holds shared platform logic on the pure Bukkit API. Push shared
  bootstrap up here — `MCAgentsPlugin` owns the enable and disable lifecycle and
  `MCAgentsCore` the feature wiring — and keep the platform modules thin.
- Platform modules (`spigotmc`, `papermc`, `foliamc`, `engine`) are packaging
  only: a `plugin.yml`, a `config.yml`, and a build that shades the modules into
  a runnable jar. They carry NO Java source. Every one of them declares
  `io.github.mcpaimon.bukkit.MCAgentsPlugin` as its main class, because nothing
  in the plugin is platform specific.
- Keep it that way. If a platform ever needs behaviour of its own, put the
  abstraction in `bukkit` and let the platform module supply the one object that
  differs — do not grow a second bootstrap. Per platform threading rules live
  under `.agents/platforms/<platform>/concurrency.md`.
- The plugin never calls a server scheduler. Asynchronous work goes through
  `CompletableFuture` on the pure Java layer's own threads, which is what makes
  a single plugin class correct on Folia as well as Spigot.

## Dependencies

- Inter module: use `project(':api')`, `project(':common')` and so on. Never
  pin a published version for a sibling module.
- No dependency resolves from a private registry. The build needs no
  credentials, so a clean checkout builds offline of any GitHub Packages login.
  Do NOT reintroduce one without saying why here.
- The four library modules publish to the `MCPaimon/mcagents` GitHub Packages
  repository with stable artifact ids (`mcagents-api`, `mcagents-tools`,
  `mcagents-common`, `mcagents-bukkit`). The platform modules do NOT publish:
  they are distributed as plugin jars, so they must not carry `maven-publish`.
