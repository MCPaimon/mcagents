# Architecture & Technical Standards

`mcagents` is a single Gradle multi project build that produces the MCPaimon
core AI provider. Every module shares one semantic version
(`project-version` in `gradle.properties`, currently `6.0.0`) and the group
`io.github.mcpaimon`. Java sources live under the base package
`io.github.mcpaimon.mcagents`; the group id deliberately stays
`io.github.mcpaimon`, so the published coordinates are unaffected. Inter module
dependencies are wired with Gradle project references, not published
coordinates.

## Modules

| Module | Path | Publishes | Purpose |
|---|---|---|---|
| api | `api/` | `io.github.mcpaimon:mcagents-api` | Pure Java interfaces and immutable data models (`IAIDatabase`, the `AI*` models). Async contracts via `CompletableFuture`. |
| tools | `tools/` | `io.github.mcpaimon:mcagents-tools` | Pure Java tool creation contracts: the `AITool` interface, and the agent roster in `tools.agent` (`AGENT_TYPE`, `MODALITY`, and the `spawn_agent` and `finish_task` control tools). Depends on `api` only. |
| common | `common/` | `io.github.mcpaimon:mcagents-common` | Pure Java cross platform data layer: SQLite, MySQL, PostgreSQL, MongoDB and central API backends, the workflow client, and `MCAgentsProvider`. Depends on `api` and `tools`. |

OpenRouter is the only AI platform the framework integrates with. The provider
registers it on first use and every account, session, model, and log hangs off
it, so no layer above `MCAgentsProvider` selects a platform. Models stay
configurable, because OpenRouter serves many of them behind one endpoint.
| bukkit | `bukkit/` | `io.github.mcpaimon:mcagents-bukkit` | Shared Bukkit platform core: `AbstractMCAgentsPlugin`, the `/agents` command and its two handlers, caller identity, events, tab completer, and built-in AI tools reused by every platform. Compiles against the Spigot API. Depends on `api` and `common`; never on a platform module. |
| spigotmc | `platforms/spigotmc/` | not published | SpigotMC entry point. Shaded into the runnable `MCAgentsSpigotMC` jar. |
| papermc | `platforms/papermc/` | not published | PaperMC entry point. Shaded into the runnable `MCAgentsPaperMC` jar. |
| foliamc | `platforms/foliamc/` | not published | FoliaMC entry point, respecting regionised threading. Shaded into the runnable `MCAgentsFoliaMC` jar. |
| engine | `platforms/engine/` | not published | Universal entry point. Bundles the other three platform modules, detects the running server at enable time, and installs the matching `PlatformSupport`. Shaded into the runnable `MCAgents` jar. |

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
  public surface. It is a facade and holds no logic of its own: the
  token cipher, the platform resolver, the account manager, the API key
  resolver, the prompt dispatcher, the AI workflow engine, the model catalog,
  the account prompt store, the central agent gateway, the tool, category, and prompt registries,
  and the tool-list and conversation helpers all live in `common.utils`, which the boundary test keeps
  out of reach of bukkit and the platform modules just like `common.database`
  and `common.client`. Add a new responsibility there and delegate to it; do not
  inline it back into the provider. It owns the storage backend and the workflow client and keeps
  both private; callers build one with `MCAgentsProvider.create(type, options,
  ...)`. The package-private `DatabaseFactory` is the ONLY place that may name a
  concrete backend. When a caller needs something new, add it to the provider —
  never reach past it. `ArchitectureBoundaryTest` in `common` fails the build if
  bukkit or a platform module names `IAIDatabase`, a backend, or the client.
- `bukkit` holds shared platform logic on the pure Bukkit API. Push shared
  bootstrap up here — `AbstractMCAgentsPlugin` owns the enable and disable
  lifecycle and `MCAgentsCore` the feature wiring — and keep the platform
  modules thin.
- Platform modules (`spigotmc`, `papermc`, `foliamc`) are thin entry points plus
  resources. Each supplies one `PlatformSupport` implementation — the platform's
  async executor — and its `MCAgentsPlugin` does nothing but return it. Anything
  that would appear in all three belongs in `bukkit` instead. They shade their
  runtime classpath into the plugin jar and do NOT publish. Per platform
  threading rules live under `.agents/platforms/<platform>/concurrency.md`.
- `engine` is the universal entry point: it bundles the other three platform
  modules, detects the running server by reflection, and installs the matching
  `PlatformSupport`. It holds no platform logic of its own, so a new platform
  means a new `PlatformSupport`, not a new bootstrap. Keep it that way.
- The plugin's own persistence and AI calls never touch a server scheduler —
  they run on `CompletableFuture` and its threads. `PlatformSupport` exists for
  work that must be handed back to the server correctly on every platform, and
  is reached through `AbstractMCAgentsPlugin.getAsyncExecutor()`.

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
- Only `platforms/engine` registers an `exportJar` task. The universal jar is
  the artifact the project installs and tests with; the three per-platform
  modules build their shadow jar and stop there.

## Scope (CRITICAL)

MCAgents is a provider, not a place to talk to an AI from. It owns AI
connectivity, the tool registry, and prompt caching. It does NOT own a
conversation, a chat mode, conversation memory, or any command that sends a
prompt — those belong to the plugin that owns the feature, such as MCAgentsChat.
The `/agents` command has exactly two subcommands, `token` and `model`; adding a
third that talks to the AI is a design error, not a feature.
