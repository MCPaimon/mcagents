# Changelog — 6.9.0

**Released:** 2026-11-12

A minor release. Every AI tool has a permission node, and a player's request only carries
the tools that player may use, so nobody spends tokens on tool definitions they cannot
call.

## Added

- `AITool#getPermission()`: the node a player needs before a tool is offered or run;
  defaults to `mcpaimon.mcagents.tool.<tool_name>` (#68).
- `ToolAccess` in the `tools` module, and `MCAgentsProvider#setToolAccess`,
  `#getAvailableTools`, `#canUseTool`, `#setToolRegistrationListener` (#68).
- `mcpaimon.mcagents.tool.*` and one `default: true` node per built-in tool (#68).
- Script tools read an optional `[PERMISSION]:` line (#68).

## Changed

- The workflow offers a player only the tools they are OP for or hold the node of, and
  only the categories holding one of them; with none, the tool calls are skipped (#68).
- A tool call the caller may not use is refused with `Error: Access Denied` (#68).
- `create_model` is gated on `mcpaimon.mcagents.admin.model` before it is offered (#68).

## Upgrading

Drop in the new jar. A tool whose node no plugin declares is registered with
`default: true`, so players keep the tools they have today; deny a node to take one away.
