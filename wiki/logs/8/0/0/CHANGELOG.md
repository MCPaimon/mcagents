# Changelog — 8.0.0

**Released:** 2026-12-24

A major release for plugin developers. `MCAgentsProvider` is now the one class that holds
the whole API of MCAgents. Plugins that use the `AgentService` of MCLibs need no change,
and neither do servers.

## Added

- `MCAgentsProvider` is registered with Bukkit's services manager while MCAgents is
  enabled, next to `AgentService`. It is the same object with more functions:
  - `saveKey` and `hasKey` for the API key of an account. The key is never handed out.
  - `models`, `addModel` and `selectModel` for the models accounts can choose.
  - `savedPrompt`, `createPrompt`, `updatePromptTools` and `suggestTools` for saved
    prompts.
  - `hasGlobalAgent` and `askGlobalAgent` for the agent of the central server.
- `skills/`: one file for each job another plugin has with MCAgents, such as adding a tool
  or asking an agent. Each works without any other file.

## Changed

- `MCAgentsProvider` implements `AgentService`.
- The `/agents` command and the built-in tools use the same functions as other plugins.
- MCAgents stops offering itself before it closes its storage.

## Removed

- `MCAgentsService` and `MCAgentsProvider.create`. `MCAgentsProviderFactory` connects the
  parts.
- The getters of `MCAgentsProvider` that handed out its parts: `settings`, `platform`,
  `accounts`, `keys`, `accountPrompts`, `tools`, `categories`, `runner` and `globalAgent`.

## Upgrading

Replace the jar. Stored data, `config.yml`, commands, permission nodes and tool names are
unchanged. A plugin that used `MCAgentsProvider` from `mcagents-common` follows
[the migration notes](../../../../extensions.md#migration-notes).
