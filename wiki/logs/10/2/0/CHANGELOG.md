# Changelog: 10.2.0

**Released:** 2026-12-28

MCAgents keeps an event log and an audit log.

## Added

- `/agents log events` shows what happened, and `/agents log audit` who changed what, with filters for the player, the type, the severity, the time and the server. Both need `mcpaimon.mcagents.command.log`, which operators have. Whoever has it can also ask the AI, with `/agents ask`.
- Entries of MCAgents itself:
  - `conversation.saved`: An exchange with the AI was saved: the model and the tokens, never what was said.
  - `key.saved`: A player or the server got an API key. The key is never written.
  - `key.removed`: A key was removed.
  - `model.added`: A model was added to the list.
  - `model.selected`: A player chose a model.
  - `mode.changed`: A player chose another agent mode.
  - `limit.changed`: A limit of a player changed.
  - `prompt.saved`: A prompt was saved: its id, never its text.
  - `prompt.tools_changed`: The tools of a saved prompt changed.
- Every use of a command, every menu, every use of an AI tool, each changed setting, failed and slow database calls, warnings, the start and the stop are recorded too.

The log never holds chat, passwords, tokens, keys, addresses, coordinates or items.

## Upgrading

Stop the server, update MCLibs to 0.14.0 or newer, replace the jar and start the server. Permissions you set stay as they are. With `database.type: central` in MCLibs, the central server needs 1.8.0 or newer.
