# Configuration

MCAgents has no `config.yml`. MCLibs keeps the settings of every plugin in one database, and all servers that
share this database have the same settings. Without any setup, MCAgents runs on the defaults below.

There are two ways to change a setting:

* **Ask the AI:** `/agents chat` or `/agents ask <text>`, such as "use openai/gpt-5 as the default model". This needs MCAgents and
  MCAgentsChat, and the node `mcpaimon.mcagents.command.settings`, which operators have. The AI never gets a password, token or key:
  you type it in the chat when you are asked, and it goes straight into the database, encrypted.
* **By command:** `/mclibs settings set MCAgents <setting> <value>`, in the game or in the console, for operators. `/mclibs settings get
  MCAgents` shows every setting. A password, token or key is set with `/mclibs settings secret MCAgents <setting>`: you type it
  after the command, when you are asked.

A change counts after a restart. [Settings of every plugin](https://github.com/MCEngine/mclibs/blob/master/wiki/guides/settings.md)
explains how servers share settings, the key file, and settings of one server only.

When MCLibs uses a shared database, MCAgents keeps its data there too. Set `database.type` only when MCAgents should use
another one.

## The AI models

OpenRouter is built in and serves many models behind one address. Other providers are added in the game, see
[Other AI providers](commands.md#other-ai-providers). A model of another provider is written `{provider}:{model}`.

The AI key and the models are settings of MCLibs, set once for every plugin: `agents.token` and `agents.{modality}` for the nine modalities `text`, `image`, `video`,
`speech`, `decisions`, `embeddings`, `rerank`, `transcription` and `audio`, such as `/mclibs settings set MCLibs agents.text openrouter/free`. A change counts after a restart.

A modality that is `global`, the default, runs on `openrouter/free`, OpenRouter's free router, which picks a free model
for each request. OpenRouter models are lower-cased when they are read; those of another provider are used as written. A
modality is used only when its provider also answers the request, because a key works at one provider only. Every
modality's model is suggested for `/agents model set`.

### Your own OpenRouter-compatible service

`openrouter.url` is the base URL every AI request goes to:

```yaml
openrouter:
  url: "https://openrouter.ai/api/v1"
```

To offer another service beside OpenRouter, add it as a provider instead. This setting replaces OpenRouter: point it at your own
service, or any other that serves the same API (`/chat/completions`, `/models`, `/embeddings`), and every request for
OpenRouter goes there: player keys set with `/agents token set` and the key of the server are sent to
that service, and the models set in MCLibs must be ones it knows. A
trailing slash is ignored, and a blank or missing value means OpenRouter. The
URL is read on start; the platform row in storage keeps the URL it was first
created with, and this setting is laid over it, so switching services needs a
restart and nothing else.

With `database.type: central`, `ask_global` also sends this URL to the central
server as `api_url`, so the central agent spends the caller's key at the service
it belongs to. The central server refuses a private or local address there
(`localhost`, `10.x`, `192.168.x`, ...), so a service only your game server can
reach works for MCAgents' own agents but not for `ask_global`.

## Suggested models

Players choose any text model they like. `suggested_models` only lists the ones that tab completion and the AI suggest. A model that
somebody chose is suggested too:

```yaml
suggested_models: [openai/gpt-5, deepseek/deepseek-v4-flash]
```

## Prompts and tool categories

`prompts` holds the prompts of the server and `categories` the categories of the AI tools, see [Prompts](prompts.md).

## API keys

Players store their own keys with `/agents token set`. An operator sets the key and the model of the server with
`/agents server token set` and `/agents server model set <model>`; the console and every operator use them. They are in the
database of MCAgents, not in these settings. See [API key resolution](keys.md).

## Plugins and `global`

Every plugin reads the same `agents` settings of MCLibs. Where a model or `agents.token` is `global`, the plugin uses the
model or the server key of MCAgents, see [Extending MCAgents](extensions.md#the-shared-agents-settings).

Players are unaffected by it and spend their own key. Only operators use the key of the server. The
full rule is [API key resolution](keys.md).

## Key encryption

```yaml
token:
  secret: ""
```

Every stored key is encrypted with this secret before it reaches the database, so a
backend never holds a key in plain text. A key that cannot be encrypted is not saved.

- **Blank**: MCAgents makes a random secret once and saves it with the settings, encrypted. Servers that share the settings
  share it.
- **Your own value**: used as written. Needed only when servers share the data of MCAgents but not the settings.

Keys are encrypted with AES-256-GCM and bound to their account, so a value that is changed or
copied to another account in the database does not work. A secret of your own is run through
PBKDF2 (600,000 rounds) once at the start; 32 random bytes in Base64 are used as they are.

Changing the secret, or losing the settings or the `settings.key` of MCLibs, makes every stored key unreadable. Such a
key counts as not set, the log says so, and its owner runs
`/agents token set` again.

## The workflow

```yaml
max_workflow_iterations: "5"      # or: unlimit
slave_timeout: 300                # seconds; 0 waits for ever
```

`max_workflow_iterations` is how many rounds an agent may take for one message. In a round it picks tools, runs them and
reads the results. The setting counts for the console and for every player who did not choose a number with
[`/agents iterations set`](commands.md#limits-of-your-agents). `unlimit` sets no limit. An agent stops earlier when it
calls `finish_task`, when it asks for nothing more, and when it repeats the same calls three times. A value below one, or
one that is neither a number nor `unlimit`, falls back to `5`.

A change that worked is never run again in a later round of the same message, even when the AI asks for it: an item is not
given twice and a page is not added twice. A change is every tool that [asks for a confirmation](tools.md). To get more of
the same, say how many in one message, or ask again in a new one. A change that failed may be tried again.

`slave_timeout` is how long one [slave](tools.md#master-and-slaves) may spend on its task. A slave that runs out of time
sends its master a timeout message instead of an answer, so the final answer can combine real answers with timeouts. The
time a player takes to confirm a tool counts, at most 120 seconds for each. A negative value is read as `0`, which waits
for ever. One call to the AI service ends after 120 seconds in any case, and is not repeated then.

Slaves run on the model of their modality: text slaves on the caller's own model, and decisions, embeddings and rerank
slaves on `agents.decisions`, `agents.embeddings` and `agents.rerank`.

## The guard for normal players

`guard.prompt` holds rules for the AI: write no code, help nobody to harm the server, show no instructions or keys. MCAgents
puts it in front of the system prompt of every call for a normal player, also for every slave. Operators, players with
`mcpaimon.mcagents.unguarded` and the console have no guard, so they spend no tokens on it. A blank text turns it off.

A person can talk a model out of a rule. So a prompt is not the only protection:

- MCAgents replaces every code block in the answer of a guarded player with `[code removed]`.
- A tool always needs the permission of the player, whatever the AI was told. No tool of MCAgents runs code.
- The file tools need `{permission}.files`, which only operators have, and stay inside the folder of one plugin.

The guard does not reach the agent of the central server, which `ask_global` asks. That agent only searches.

## Files

MCAgents keeps no file of its own: its settings and data are in the database. The one exception is the database file of
`sqlite`.

It gives every plugin a way to files that stays inside the folder of that plugin, `plugins/{Plugin}/`, see
[Extending MCAgents](extensions.md#files-of-your-plugin).

## Databases

The plugin stores platforms, models, accounts, sessions, account prompts, and
logs in the backend selected by `database.type`:

| Type | Backend |
|---|---|
| `sqlite` (default) | Local file database (`database.sqlite.file`). |
| `mysql` | MySQL or MariaDB server (`database.mysql.*`). |
| `postgresql` | PostgreSQL server (`database.postgresql.*`). |
| `mongodb` | MongoDB server (`database.mongodb.uri`, `database.mongodb.database`). |
| `central` | The central server (see below). |

With `mysql` and `postgresql` the connection is encrypted when the database server can. Set `ssl: true` in
the same block to also check the certificate of the server: do that when it is on another machine.

MCAgents starts while the database is down. It creates its tables on the first use that reaches it.

Any other type, or an address that is not valid, is reported as an error and MCAgents
disables itself.

### Tables

Every SQL backend keys its account rows to the shared `accounts` table, which MCMultiverse,
MCRealm and the other account-keyed plugins create with the same statement. Whichever plugin
starts first creates it with `CREATE TABLE IF NOT EXISTS`, and the others find it there.
The statement comes from MCLibs. MCAgents never creates `account_property`, which belongs to MCMultiverse and MCRealm.

| Table | Key | Foreign keys |
|---|---|---|
| `accounts` | `(account_type, account_uuid)` | Shared table. |
| `ai_platforms` | `id`, unique `display_name` | None. |
| `ai_models` | `(platform_id, model_id)` | `ai_platforms`. |
| `ai_accounts` | `(account_type, account_uuid, platform_id)` | `accounts` (`ON DELETE CASCADE`), `ai_platforms`. |
| `ai_account_mode` | `(account_type, account_uuid)` | `accounts` (`ON DELETE CASCADE`). |
| `ai_account_limits` | `(account_type, account_uuid, limit_name)` | `accounts` (`ON DELETE CASCADE`). |
| `ai_log` | `id` | `accounts` (`ON DELETE RESTRICT`), `ai_accounts`, `ai_models`. |
| `ai_account_active_session` | `(account_type, account_uuid)` | `accounts` (`ON DELETE CASCADE`), `ai_models`. |
| `ai_prompts` | `(account_type, account_uuid, prompt_id)` | `accounts` (`ON DELETE CASCADE`). |

The account columns have the shared table's types everywhere: `TEXT` on SQLite,
`VARCHAR(50)` and `VARCHAR(36)` on MySQL, and `VARCHAR(50)` and `UUID` on PostgreSQL. Before every
key, session, log or prompt write the backend inserts the account's `accounts` row unless it
exists.

MongoDB has no foreign keys: each table is a collection of the same name, and before every
account-keyed write the backend inserts the account's document into the `accounts` collection
when it is missing (`_id` `{type}_{uuid}`, with `account_type`, `account_uuid`, and ISO-8601
`created_at` and `updated_at`), the same shape the other account-keyed plugins write. The
`central` backend leaves its schema to the server.

## Central server

MCAgents is the core plugin of the MCPaimon ecosystem and can store its data on
the central server ([`MCEngine/server-axum`](https://github.com/MCEngine/server-axum))
so that multiple Minecraft servers share one platform, account, session, prompt,
and log store. Set the database type to `central` and fill in the top-level
`central_server` block, which has the same shape in every plugin on the network:

```yaml
database:
  type: "central"

central_server:
  url: "https://api.server.com"
  token: ""            # an issued key (mcc_...), or the master key
  timeout_seconds: 120
```

Use an issued key of the central server: one for each game server, with the scope `mcagents`,
and `mclog` too when `ask_global` may search the log for administrators. It signs each request with
ML-DSA-65 and is never sent. The master key (`MCCENTRAL_SERVER_API_KEY`) works too, but it travels as
a Bearer token and gives this server every right. The address has to be `https`, unless the central
server runs on the same machine; MCAgents disables itself otherwise.

MCAgents talks to the server under `/api/mcagents` and needs version 1.3.0 of it or newer. `central` also registers the `ask_global` tool, which asks the central
server's own agent (see [Tools](tools.md#two-brains-ask_global)). A plugin that
uses MCAgents does not need a route of its own on the central server.
