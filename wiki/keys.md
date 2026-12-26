# API key resolution

Every request MCAgents sends to an AI provider is paid for by somebody. This page
is the whole rule for deciding who.

## The rule

A request names the **caller type** it is made for. That type — not the sender,
not their permissions — decides which key is spent:

| Caller type | Key spent | Where it comes from |
|---|---|---|
| `player` | That player's own key | Stored by `/agents token set`, encrypted in the database. |
| `guild` | That guild's key | Stored under the guild's own identifier, exactly like a player's. |
| `server` | `agents.token` on OpenRouter, else the key stored for `server` | A setting of MCAgents, stored encrypted. |
| anything else | That owner's own key | Read from storage under its own type and identifier. |

A caller with no key resolves to a blank key rather than to an error, and the
request that needed it reports "no API key" instead of failing somewhere deeper.
When the database cannot be read, the request reports that instead.

The key also depends on the **AI provider** of the model. A model `openai:gpt-5` spends the key stored for `openai`, any
model without a provider in front the one for OpenRouter. A key is only ever sent to the provider it was stored for.

## What runs as the server

Everything acting on the server's own behalf resolves to `server` and therefore
spends `agents.token`:

- the **console**,
- an **operator command** run for the server rather than for a person,
- an **administrative action** a plugin performs itself,
- **scheduled or automated** work with no human behind it.

A plugin says who a request is for with a `ToolCaller` of MCLibs:
`ToolCaller.player(uuid)` for something a player asked for, and
`ToolCaller.SERVER` for everything above.

### An operator is still a player

Holding a permission node does not change whose key is spent. An operator who
runs a command *as themselves* is a `player` caller and pays with their own key,
exactly like everybody else. The server key is for what the server does, not for
who is allowed to do it.

## Configuring the server key

```yaml
agents:
  # Anything acting for the server itself — the console, an operator command run
  # on the server's behalf, an administrative action, any scheduled work —
  # resolves to the 'server' caller type and spends this key.
  token: openrouter_api_key
```

Type `/agents token set` in the console, or ask the AI as an operator: the game asks you for the key, stores it encrypted
and uses it after a restart. `/agents token set openai` in the console stores the server's key for another provider. Leaving it
as the placeholder `openrouter_api_key` is allowed: only requests that actually run as the server
fail, and players keep working on their own keys. MCAgents logs one warning at
startup when it is unset.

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
| The rule itself | `ApiKeyResolver` in `common.account`. |
| Who a request is for | `ToolCaller` in MCLibs. |
| The configured key | The setting `agents.token`, read when the plugin enables. |

Every path that needs a key goes through `ApiKeyResolver`, so the rule is stated
once. `ApiKeyResolverTest` pins it.
