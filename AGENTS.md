---
name: Agent Entry File
description: Summary of the mcagents repository and the map to its detailed agent files
---

# MCAgents

`mcagents` builds **MCAgents**, the MCPaimon core AI provider. It gives other plugins
AI connectivity through OpenRouter, a tool registry and prompt caching. Talking to
players belongs to those plugins. One universal jar runs on SpigotMC, PaperMC and
FoliaMC.

## Modules

- `api`, `tools`, `common`: pure Java contracts, tools and the storage and AI workflow
  behind `MCAgentsProvider`.
- `bukkit`: the shared Bukkit core every platform builds on.
- `platforms/spigotmc`, `platforms/papermc`, `platforms/foliamc`: thin entry points.
- `platforms/engine`: the universal entry point and the shipped jar.

## Key boundaries

- `bukkit` and the platform modules reach storage and the AI only through
  `MCAgentsProvider`. A test enforces this.
- `/agents` has only `token` and `model`. No command here sends a prompt.

Branching, commits, pull requests and the plan workflow follow the owner's shared
conventions and are not restated in this repository.

## Where to read next

| Topic | File |
|---|---|
| Index of every agent file | [.agents/index/root-index.md](.agents/index/root-index.md) |
| Layout, commands, tests | [.agents/wiki/context/repository-map.md](.agents/wiki/context/repository-map.md) |
| Modules and boundaries | [.agents/architecture/structure.md](.agents/architecture/structure.md) |
| What the provider owns | [.agents/architecture/provider-scope.md](.agents/architecture/provider-scope.md) |
| Platform threading | [.agents/index/knowledge-index.md](.agents/index/knowledge-index.md) |
| Build identity and version | [.agents/gradle/properties.md](.agents/gradle/properties.md) |
| GitHub Packages credentials | [.agents/credentials/github.md](.agents/credentials/github.md) |
| Code style | [.agents/rule/style.md](.agents/rule/style.md) |
| Past task records | [.agents/index/memory-index.md](.agents/index/memory-index.md) |
| Module skills | [.agents/index/skills-index.md](.agents/index/skills-index.md) |
| Tool template | [TOOL_CREATOR.md](TOOL_CREATOR.md) |
