---
name: Plugin Class and Version Check
description: Only start and stop left in the plugin class, and a version check from the repository tags.
tags:
  - agents/history
date: 2026-12-24
---

# Plugin Class and Version Check

## Plugin Class

- `MCAgentsPlugin` holds only the calls of the server. `MCAgentsLifecycle` starts and stops the parts, as the plugin class did before.
- Compiles against MCLibs 0.5.0, which a server now needs.

## Version Check

- `/agents version check`, node `mcpaimon.mcagents.command.version` (op), and one check after every server start. Both come from `PluginVersions.enable` of MCLibs, called once the command is registered.
- The running version is `version` of `plugin.yml`, which Gradle fills from `project-version`. The repository is `website` of `plugin.yml`. No Java file names a version.
