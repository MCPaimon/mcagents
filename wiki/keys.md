# API key resolution

Every request MCAgents sends to OpenRouter is paid for by somebody. This page
is the whole rule for deciding who.

## The rule

A request names the **caller type** it is made for. That type — not the sender,
not their permissions — decides which key is spent:

| Caller type | Key spent | Where it comes from |
|---|---|---|
| `player` | That player's own key | Stored by `/agents token set <openrouter api key>`, encrypted in the database. |
| `guild` | That guild's key | Stored under the guild's own identifier, exactly like a player's. |
| `server` | `agents.token` | Read from `config.yml` on every start; never stored in the database. |
| anything else | That owner's own key | Read from storage under its own type and identifier — the default for a type nobody registered. |

A caller with no key resolves to a blank key rather than to an error, and the
request that needed it reports "no API key" instead of failing somewhere deeper.

## What runs as the server

Everything acting on the server's own behalf resolves to `server` and therefore
spends `agents.token`:

- the **console**,
- an **operator command** run for the server rather than for a person,
- an **administrative action** a plugin performs itself,
- **scheduled or automated** work with no human behind it.

`CallerIdentity` in the bukkit layer is the single place this is decided: a
`Player` runs as `player` with their own UUID, and every other `CommandSender`
runs as `server`. An administrative action a plugin performs for the server asks
for `CallerIdentity.server()` directly rather than deriving an identity from
whoever triggered it.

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

It is read fresh from the file on every start, so an edit plus a restart takes
effect immediately and no server key is ever written to the database. Leaving it
as the placeholder `openrouter_api_key` is allowed: only requests that actually run as the server
fail, and players keep working on their own keys. MCAgents logs one warning at
startup when it is unset. The old top-level `agents.token` is
still read when `agents.token` is missing.

## Extending it with a new caller type

The design is open on purpose. There are two ways to add a kind of owner:

**1. Store its key the ordinary way — no code change.** A caller type nobody
registered falls back to reading the key stored under its own type and
identifier. A plugin that owns towns can call

```java
provider.setupAccount("town", townId, apiKey);
```

and every later request made as `("town", townId)` resolves to that key. Nothing
in MCAgents has to know what a town is.

**2. Register a source when the key lives somewhere else.** When the key belongs
to another plugin's storage, an environment variable, or a remote vault, register
where to find it:

```java
provider.registerCallerType("town", (callerType, callerId) ->
        townPlugin.lookupApiKey(callerId));           // returns CompletableFuture<String>
```

The source must not throw and must not block: return a future, and resolve an
owner with no key to a blank string. A source that fails anyway is treated as
"no key" rather than breaking the request it was resolving for.

Registering one of the built-in types replaces it, which is how a guild plugin
can serve `guild` keys from its own store instead of from MCAgents storage.

## Where it lives

| Piece | Location |
|---|---|
| The rule itself | `ApiKeyResolver` in `common.utils` — internal, reached only through the provider. |
| The public surface | `MCAgentsProvider.resolveApiKey`, `setServerApiKey`, `registerCallerType`, and the `ApiKeySource` contract. |
| Who a sender is | `CallerIdentity` in the bukkit layer. |
| The configured key | `agents.token` in `config.yml`, installed at enable time. |

Every path that needs a key — `sendPrompt`, `sendPromptWithTools`,
`continueChat`, `continueChatWithTools`, `resolveCredential` — goes through
`resolveApiKey`, so the rule is stated once and cannot drift between them.
`ApiKeyResolverTest` pins it.
