# Changelog — 7.0.0

**Released:** 2026-12-22

A major release. Other plugins now reach MCAgents through the `AgentService` of the
MCLibs plugin instead of reflection, and stored API keys are protected better. API keys
that were stored under the old default secret have to be set again; read
[Upgrading](#upgrading) first.

## Added

- `AgentService` and `PromptLibrary` of MCLibs, registered with Bukkit's services manager
  while MCAgents is enabled.
- `secret.key` in the plugin folder: a random secret, generated once when `token.secret`
  is not set.

## Changed

- MCAgents needs the MCLibs plugin, 0.1.0 or newer.
- A tool implements `AgentTool` of MCLibs instead of `AITool`. A tool that is registered
  again replaces the earlier one.
- A request that cannot be answered fails with the reason, instead of returning the error
  text as the answer.
- A tool whose permission check fails with an error is refused.
- `ask_global` and `get_token` work with the caller's own key, not with a key the calling
  plugin passed along.
- An unknown `database.type` or an address that is not valid stops MCAgents with one clear
  error.
- The events carry a `ToolCaller`, from `getCaller()` and `getTarget()`.
- The main class is `io.github.mcpaimon.mcagents.bukkit.MCAgentsPlugin`.
- The build uses `io.github.mcengine.build-logic` 0.3.0 from the Gradle Plugin Portal and
  needs a GitHub login for the MCLibs libraries.

## Removed

- The library API of earlier versions: the methods of `MCAgentsProvider`, the
  `getAgents...()` getters, `registerCallerType`, `AIAccount` and the other `AI...` models,
  and `PreGenerateSummaryEvent`, which was never fired. The
  [migration table](../../../../extensions.md#migration-notes) names the replacements.
- The `mcagents-tools` package.
- Settings of old `config.yml` files that were still read: `agents.model`,
  `server_openrouter_api_key`, `database.type: api` and `database.api`.
- The import of `prompts.yml` and `test_tools.yml` into `prompts.json`.
- The `exportJar` task and `ENGINE_PLUGIN_JAR_PATH`. Download the jar from the GitHub
  release, or take it from `platforms/engine/build/libs/` after a build.

## Fixed

- PostgreSQL: reading a key no longer leaks a database connection, which made the pool run
  dry.
- SQLite checks foreign keys on every connection.
- A conversation of the server, or of an account that stored no key, can be logged.
- `delete_token` works with `database.type: central`.
- `/agents model set` accepts a model typed in another case.
- `prompts.json` and `categories.json` are no longer overwritten when they contain a typo,
  and a failed reload keeps the prompts that were loaded.
- MCAgents starts on a server whose system language is Turkish.
- Stopping the server right after it started no longer closes the database while its tables
  are being created.

## Security

- The old default `token.secret`, `secretkey`, is public and no longer used.
- A key that cannot be encrypted is not saved. It used to be stored in plain text.
- `get_token` only reports whether a key is set. It used to send the key to the AI service.
- A request that is limited to certain tools can no longer run another registered tool.

## Upgrading

1. Install MCLibs 0.1.0 or newer.
2. Update the plugins that use MCAgents to a version made for 7.0.0. Older versions do not
   find it any more.
3. Check `token.secret` in `plugins/MCAgents/config.yml`:
   - **A secret of your own:** nothing to do. Stored keys keep working.
   - **Blank or `secretkey`, one server:** MCAgents writes a random secret to
     `plugins/MCAgents/secret.key` on the first start. Back that file up. The keys stored
     so far cannot be read any more: every player runs
     `/agents token set <openrouter api key>` again.
   - **Blank or `secretkey`, several servers on one database or on the central server:**
     set the same long random `token.secret` on every server before the first start. Players
     set their keys again, once.
4. Keys stored under the old default could be read by anyone with a copy of the database.
   Tell players to replace a key at <https://openrouter.ai/keys> if a copy may have left
   your hands.
5. Move old settings: `agents.model` to `agents.text`, `server_openrouter_api_key` to
   `agents.token`, and `database.type: api` with `database.api` to `database.type: central`
   with `central_server`.
6. If `prompts.yml` or `test_tools.yml` still exists, copy its entries into `prompts.json`.

The tables are unchanged, and so are the commands and permission nodes.
