# Changelog: 9.0.0

**Released:** 2026-12-26

Every player chooses how freely the AI may act, operators can add more AI providers, and the AI can set MCAgents up for you.

## Added

- `/agents mode <agentic|filter|manual>`: `agentic` never asks you before the AI uses a tool, `filter` asks before a dangerous tool and is the default, `manual` asks before every tool. Each player has their own mode, and it counts in every plugin that uses MCAgents.
- `/agents deny <code>` refuses a tool call that waits for you.
- More AI providers: `/agents provider add <name> <url>` adds a service that speaks chat completions as OpenAI does, and `/agents model add <provider>:<model>` one of its models. Each player stores a key with `/agents token set <provider>`. `/agents provider list` shows them.
- `/agents ask <text>` and `/agents chat [text]` let the AI change your mode, model, key and, for operators, providers and settings. They need MCAgentsChat and send only the tools of MCAgents.
- AI tools `get_ai_settings`, `set_agent_mode`, `select_model` and `add_provider`.
- `/agents token set` in the console stores the key of the server.

## Changed

- The AI waits while you decide about a tool call, up to two minutes, and goes on with the result. Before, it only heard that the call waits.
- The AI never gets an API key: `set_token` and `change_token` have the game ask you for it.
- There is no `config.yml` any more. MCLibs keeps the settings in a database, so servers that share it share the settings.
- With a shared database in MCLibs, MCAgents keeps its data there by default.
- `worker_timeout` is 300 seconds by default, because the time you need to confirm a tool counts.
- For developers: `saveKey` and `hasKey` of `MCAgentsProvider` take the name of the provider, blank for OpenRouter. `SetTokenEvent` and `ChangeTokenEvent` hold no key any more.

## Upgrading

- Install MCLibs 0.9.0 first. With `database.type: central`, the central server has to be 1.2.0 or newer.
- An existing `config.yml` moves into the database at the first start and is renamed to `config.yml.moved`.
- The file `secret.key` is no longer read. Put its content into `token.secret` of the `config.yml` before the first start, or players have to store their keys again.
