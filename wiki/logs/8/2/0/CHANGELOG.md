# Changelog: 8.2.0

**Released:** 2026-12-24

MCAgents can tell you when a newer version exists.

## Added

- `/agents version check` tells you whether a newer version of MCAgents exists. It needs
  `mcpaimon.mcagents.command.version`, which operators have by default.
- MCAgents makes the same check once after every server start and writes the result to the
  server log.

## Changed

- Needs MCLibs 0.5.0 or newer.

## Upgrading

Update MCLibs to 0.5.0 or newer together with MCAgents, then restart. Data and existing commands
and permissions did not change. `config.yml` did not change.
