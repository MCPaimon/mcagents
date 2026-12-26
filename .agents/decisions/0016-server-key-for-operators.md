---
name: 0016 Server Key for Operators
description: The server has one key and one model in the database, and its operators use them.
tags:
  - agents/decision
date: 2026-12-26
status: accepted
---

# 0016 Server Key for Operators

## Context

The key of the server was the setting `agents.token`, read at the start. The owner wants to set it once in the game, use it on every server, and have every operator use it, in every plugin.

## Decision

- The key and the text model of the server are those of the account `server`, in the same tables as the ones of players. `/agents server token set` and `/agents server model set` change them, node `mcpaimon.mcagents.command.server`.
- `Spending` gives an online operator (`ServerOperators`, `isOp`, not a node) the key and the model of the server, and their own only when the server has no key.
- The key is read for each request. When the API refuses it, `OpenRouterTransport` reads it again and tries once more when it changed.
- `token()` and `model(TEXT)` answer without waiting, so `ServerAccess` keeps the values and reads them again in the background. Both are only about OpenRouter, because `url()` is, and a key must not go to another provider.

## Consequences

- `agents.token` is gone, and so is a restart after a new key.
- What an operator chose with `/agents model set` waits until the server has no key. The command says so.
- A plugin that asks in the first moments after another server changed the key may be refused once by its own HTTP call; a request through `send` is not.
