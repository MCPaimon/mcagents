---
name: Known Issues
description: Known bugs, limitations, and technical debt currently present in the mcagents repository.
tags:
  - agents/state
updated: 2026-12-04
---

# Known Issues

## TOOL_CREATOR.md Example Coordinates Differ from Published Artifacts ^tool-creator-coordinates

- **Where:** `TOOL_CREATOR.md` (Gradle example and module list)
- **Symptom:** The example uses `io.github.mcpaimon:common:1.0.0` and names `bukkit` as `io.github.mcpaimon:bukkit`, with version `1.0.0`. The published artifact ids are `mcagents-common` and `mcagents-bukkit` (`wiki/installation.md`), and the current version is `6.10.0`.
- **Workaround:** Use the coordinates in `wiki/installation.md` and the current `project-version`.
- **Evidence:** `TOOL_CREATOR.md` lines 25 to 43, `wiki/installation.md` module table.
