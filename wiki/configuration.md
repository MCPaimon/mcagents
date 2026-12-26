# Configuration

MCAgents has no `config.yml`. MCLibs keeps the settings of every plugin in one database, and all servers that
share this database have the same settings. Without any setup, MCAgents runs on the defaults below.

There are two ways to change a setting:

* **Ask the AI:** `/agents chat` or `/agents ask <text>`, such as "use openai/gpt-5 as the default model". This needs MCAgents and
  MCAgentsChat, and the node `mcpaimon.mcagents.command.settings`, which operators have. The AI never gets a password, token or key:
  you type it in the chat when you are asked, and it goes straight into the database, encrypted.
* **By hand:** write only the keys you want to change into a new `plugins/MCAgents/config.yml` and restart. The plugin
  moves them into the database and renames the file to `config.yml.moved`. An old `config.yml` moves the same way.

A change counts after a restart. [Settings of every plugin](https://github.com/MCEngine/mclibs/blob/master/wiki/guides/settings.md)
explains how servers share settings, the key file, and settings of one server only.

When MCLibs uses a shared database, MCAgents keeps its data there too. Set `database.type` only when MCAgents should use
another one.

## The AI models

OpenRouter is built in and serves many models behind one address. Other providers are added in the game, see
[Other AI providers](commands.md#other-ai-providers). A model of another provider is written `{provider}:{model}`.

```yaml
agents:
  # The OpenRouter API key everything running as the server spends.
  token: openrouter_api_key
  # One model per modality. 'text' is the server default model, used by any
  # caller that has not selected a model of its own.
  text: openrouter/free
  image: openrouter/free
  video: openrouter/free
  speech: openrouter/free
  decisions: openrouter/free
  embeddings: openrouter/free
  rerank: openrouter/free
  transcription: openrouter/free
  audio: openrouter/free
```

`openrouter/free` is OpenRouter's free router, which picks a free model for each
request. OpenRouter models are lower-cased when they are read; those of another provider are used as written. A modality
is used only when its provider also answers the request, because a key works at one provider only.

A modality that is missing runs on `openrouter/free`. Every modality's model is registered on startup.

### Your own OpenRouter-compatible service

`openrouter.url` is the base URL every AI request goes to:

```yaml
openrouter:
  url: "https://openrouter.ai/api/v1"
```

To offer another service beside OpenRouter, add it as a provider instead. This setting replaces OpenRouter: point it at your own
service, or any other that serves the same API (`/chat/completions`, `/models`, `/embeddings`), and every request for
OpenRouter goes there: player keys set with `/agents token set` and `agents.token` are sent to
that service, and the model names under `agents` must be ones it knows. A
trailing slash is ignored, and a blank or missing value means OpenRouter. The
URL is read on start; the platform row in storage keeps the URL it was first
created with, and this setting is laid over it, so switching services needs a
restart and nothing else.

With `database.type: central`, `ask_global` also sends this URL to the central
server as `api_url`, so the central agent spends the caller's key at the service
it belongs to. The central server refuses a private or local address there
(`localhost`, `10.x`, `192.168.x`, ...), so a service only your game server can
reach works for MCAgents' own agents but not for `ask_global`.

## Alternative models per modality

The folder `plugins/MCAgents/modalities` holds one JSON file per modality:
`text.json`, `image.json`, `video.json`, `speech.json`, `decisions.json`,
`embeddings.json`, `rerank.json`, `transcription.json` and `audio.json`. Each is
written on first start and never overwritten:

```json
{
  "model": "openrouter/free"
}
```

The models a file names are alternatives that can be used for that modality. They
are registered on startup, so players can select them with `/agents model set`.
Name one model with
`"model"`, or several with a `"models"` list:

```json
{
  "model": "openai/gpt-5",
  "models": ["deepseek/deepseek-v4-flash", "anthropic/claude-sonnet-5"]
}
```

A file that is not valid JSON is reported once at startup and contributes no
alternatives until it is fixed.

## API keys

Players store their own keys with `/agents token set`. Anything running as the server spends `agents.token`: type the same
command in the console. Leaving it as the placeholder `openrouter_api_key` is allowed: only requests that run as the server
fail, and players keep working on their own keys. See [API key resolution](keys.md).

## Plugins that say `global`

Plugins that use MCAgents carry an `agents` block of their own. Wherever one of
them sets a modality or `token` to `global`, it uses the same setting of MCAgents —
see [Extending MCAgents](extensions.md#the-global-agents-settings).

Players are unaffected by it and always spend their own key — the server key is
never a fallback for a player, and being an operator does not change that. The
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
max_workflow_iterations: 5        # or: infinite
worker_timeout: 300               # seconds; 0 waits for ever
```

Every prompt is answered by a manager and the agents it spawns (see
[Managers and agents](tools.md#managers-and-agents)). This value bounds both
loops: the manager's rounds of assignments, and each agent's staged tool
workflow (category selection, tool selection, execution, repeat).

Set a number, or `infinite` to let the manager and its agents loop as long as
they need, until they call `finish_task`. A value below one, or one that is
neither a number nor `infinite`, falls back to `5`. It applies to every plugin
that uses MCAgents, because they all run through the same engine.

`worker_timeout` is how long one agent may spend on its task. An agent that
runs out of time sends its manager `Timeout: worker '{id}' did not finish its
task within {n}s, so it has no answer.` instead of an answer, so the final
answer can combine real answers with timeouts. The time a player takes to confirm a tool counts, at most 120 seconds for each. The manager may also retry that
work with a new agent. A negative value is read as `0`, which waits for ever.
One call to the AI service ends after 120 seconds in any case, and is not repeated then.

Agents run on the model of their modality: text agents on the caller's own
model, and decisions, embeddings and rerank agents on `agents.decisions`,
`agents.embeddings` and `agents.rerank`.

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

MCAgents talks to the server under `/api/mcagents`. `central` also registers the `ask_global` tool, which asks the central
server's own agent (see [Tools](tools.md#two-brains-ask_global)). A plugin that
uses MCAgents does not need a route of its own on the central server.
