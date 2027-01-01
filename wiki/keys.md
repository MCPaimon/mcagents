# API key resolution

Every request MCAgents sends to an AI provider is paid for by somebody. This page
is the whole rule for deciding who.

## The rule

A request names the **caller type** it is made for, which decides whose key is spent:

| Caller type | Key spent |
|---|---|
| `player` | That player's own key, stored with `/agents token set`. |
| `player` who is an operator | The key of the server. Their own only when the server has none. |
| `guild` | That guild's key, stored under the guild's own identifier. |
| `server` | The key of the server, stored with `/agents server token set`. |
| anything else | That owner's own key, stored under its own type and identifier. |

Every key is in the database of MCAgents, encrypted. The model follows the same rule: an operator gets the model of the
server when the server has a key for it.

A caller with no key resolves to a blank key rather than to an error, and the
request that needed it reports "no API key" instead of failing somewhere deeper.
When the database cannot be read, the request reports that instead.

The key also depends on the **AI provider** of the model. A model `openai:gpt-5` spends the key stored for `openai`, any
model without a provider in front the one for OpenRouter. A key is only ever sent to the provider it was stored for.

## What runs as the server

Everything acting on the server's own behalf resolves to `server`:

- the **console**,
- an **administrative action** a plugin performs itself,
- **scheduled or automated** work with no human behind it.

A plugin says who a request is for with a `ToolCaller` of MCLibs:
`ToolCaller.player(uuid)` for something a player asked for, and
`ToolCaller.SERVER` for everything above.

### Operators

An operator who asks the AI in the game uses the key and the model of the server, in every plugin. Being an operator counts,
not a permission node, and only while the operator is online. Every other player always spends their own key, never the one of the server.

## The key and the model of the server

* `/agents server token set [provider]` asks you for the key. Your next chat message is taken as the key; it reaches no other
  player, no log and no AI. Without a provider it is the key for OpenRouter.
* `/agents server model set <model>` chooses the model.

Both need `mcpaimon.mcagents.command.server`, for operators by default. In the console, `/agents token set` and `/agents model
set` do the same.

They are stored under the account `server`. **Every server with the same database uses them, without a restart.** To share them,
set `database.type` of MCAgents to a database all servers reach, and let the servers share the settings of MCLibs, which hold the
secret the keys are encrypted with ([Key encryption](configuration.md#key-encryption)).

MCAgents reads the key from the database for each request. When the AI provider refuses it, MCAgents reads it once more and
tries again when it changed.

Plugins that work in the background or leave the shared `agents` settings at `global` use the OpenRouter key and model of the server.
A model of another provider counts for the console and operators only; these plugins then use the `agents.text` setting of MCLibs.

## Keys of other owners

An account type MCAgents does not know works like a player: a request made for
it spends the key stored under its own type and identifier. A plugin that owns
towns asks as

```java
ToolCaller town = new ToolCaller("town", townUuid.toString());
```

The identifier must be a UUID. The key is stored with the `set_token` tool, whose
`targetAccountType` and `targetAccountUuid` name the owner; naming another
account needs `mcpaimon.mcagents.admin.token` (see [Tools](tools.md)).

A plugin that keeps keys somewhere else passes the key with the request instead:
`AgentRequest.withToken(key)` spends that key and stores nothing.

## Where it lives

| Piece | Location |
|---|---|
| The rule itself | `Spending` in `common.account`. |
| Who a request is for | `ToolCaller` in MCLibs. |
| The key of the server for other plugins | `ServerAccess` in `common.account`, read again at most every 30 seconds. |

Every path that needs a key goes through `Spending`, so the rule is stated once.
