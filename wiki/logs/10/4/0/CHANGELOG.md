# Changelog: 10.4.0

**Released:** 2027-01-02

MCAgents needs MCLibs 0.16.0.

## Added

- The AI can look up a player by name or UUID and list who is online, in every conversation. It never gets a place or an address. Nodes: `mcpaimon.mcagents.tool.find_player` and `mcpaimon.mcagents.tool.list_online_players`, for everyone.
- Click `/agents confirm <code>` or `/agents deny <code>` in the message to put it in your chat line.
- Confirmations that are asked, given, refused or too late are in the log.
- Plugins can list the tools of one category, such as the rewards.

## Changed

- The button `[Run it]` is now `[Run]`.

## Upgrading

Stop the server, update MCLibs to 0.16.0 and replace the jar.
