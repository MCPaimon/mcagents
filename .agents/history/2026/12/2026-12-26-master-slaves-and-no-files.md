---
name: Master, Slaves, Guard and No Files
description: Players choose slaves and iterations, slaves have scopes, normal players are guarded, and MCAgents keeps no file.
tags:
  - agents/history
date: 2026-12-26
related:
  - "[[0014-master-slaves-and-limits]]"
  - "[[0015-no-files-and-disk-access]]"
---

# Master, Slaves, Guard and No Files

## Changes

- `AgentManager` became `MasterAgent` with `SlaveCrew` and `Slave`; `spawn_agent` became `spawn_slave`, with `continue_slave` and `report_to_master` beside it.
- `AgentLimit`, the table `ai_account_limits`, `/agents slave`, `/agents iterations`, `/agents set unlimit`, `set_slaves` and `set_iterations`.
- Messages reach a running request through `FollowUps`.
- `PlayerGuard`, `guard.prompt` and `CodeBlocks`.
- `PromptSettings` and `CategorySettings` replace the JSON files, and `modalities` is a setting. Script tools left for MCAgentsChat.
- `PluginDiskAccess` for every plugin.
- MCLibs 0.11.0.

## Verification

- All modules compiled and tested on JDK 21 with stand-ins for GitHub Packages. The real build ran in the Publish workflow.
