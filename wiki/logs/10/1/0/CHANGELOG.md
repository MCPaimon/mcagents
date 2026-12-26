# Changelog: 10.1.0

**Released:** 2026-12-26

The server has one API key and one model, set in the game, and every operator uses them.

## Added

- **`/agents server token set [provider]`** asks an operator for the key of the server. It is typed in the chat, reaches no other player and no AI, and is stored encrypted.
- **`/agents server model set <model>`** chooses the model of the server.
- **Every operator uses them,** in every plugin that asks the AI. Their own key counts only when the server has none. Every other player still uses only their own key.
- **One place for a whole network:** the key and the model are in the database, and every server with the same database uses them without a restart.
- When the AI provider refuses a key, MCAgents reads it from the database again and tries once more when it changed.
- **The console has an agent mode.** Type `/agents mode <agentic|filter|manual>` in the console. It is `filter` until you choose another one, and it also counts for plugins that use the AI in the background.
- The game tells you when the model you chose has no key yet.

## Changed

- In the console, `/agents token set` counts at once. No restart is needed.

## Removed

- The setting `agents.token`.

## Upgrading

- MCLibs 0.12.0 or newer is needed.
- Set the key of the server again with `/agents server token set`.
