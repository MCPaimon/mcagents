---
name: 0010 A Person Confirms Tool Calls That Matter
description: A tool that needs a confirmation runs only after its caller typed a one-time code that the AI never sees.
tags:
  - agents/decision
date: 2026-12-25
status: accepted
related:
  - "[[2026-12-25-security-audit]]"
  - "[[0004-default-true-for-undeclared-tool-nodes]]"
---

# 0010 A Person Confirms Tool Calls That Matter

## Context

An agent reads text that players wrote, such as chat, signs and stories. A sentence in it can make the model call a tool with the rights of the operator or the console who asked. No wording of a prompt prevents that.

## Decision

`ToolRegistry#execute` does not run a tool whose `AgentTool#needsConfirmation` is true. `ToolConfirmations` keeps the call for 2 minutes and shows the tool and every argument to the caller through `ConfirmationMessage`, with a one-time code. `/agents confirm <code>` runs it for the same caller only, after a new permission check, and shows the result to them. The AI gets a text without the code.

`set_token`, `change_token`, `delete_token`, `create_model`, `create_prompt` and `add_prompt_tools` need it, also for the caller's own account: the contract has no argument, and a foreign text must not replace anyone's key.

## Consequences

- A caller nobody can reach, such as an offline player or a town, cannot use such a tool.
- Arguments over 4000 characters are refused, because a shortened text would hide what is confirmed.
- A background agent gets instances of its tools that need no confirmation, from the plugin that runs it.
- A node a tool names itself, and nobody declared, is for operators.

## Evidence

- `common/src/main/java/io/github/mcpaimon/mcagents/common/tool/ToolConfirmations.java`, `ToolRegistry.java`
- `ToolConfirmationsTest`
