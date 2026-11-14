# Configuration

Everything on this page lives in `plugins/MCAgents/config.yml`.

## The AI platform

MCAgents talks to exactly one AI provider: **OpenRouter**, or any service that
speaks the same API. Nothing has to be registered and no command takes a platform
argument. Models remain configurable, because OpenRouter serves many of them
behind that single endpoint:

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
request. Model identifiers are lower-cased when they are read.

A file written before the modalities existed keeps working: when `agents.text` is
missing, its `agents.model` is read as the text model. Any other missing modality
runs on `openrouter/free`. Every modality's model is registered on startup.

### Your own OpenRouter-compatible service

`openrouter.url` is the base URL every AI request goes to:

```yaml
openrouter:
  url: "https://openrouter.ai/api/v1"
```

Point it at your own service, or any other that serves the same API
(`/chat/completions`, `/models`, `/embeddings`), and every request goes there
instead: player keys set with `/agents token set` and `agents.token` are sent to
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

The `modalities` folder next to `config.yml` holds one JSON file per modality:
`text.json`, `image.json`, `video.json`, `speech.json`, `decisions.json`,
`embeddings.json`, `rerank.json`, `transcription.json` and `audio.json`. Each is
written on first start and never overwritten:

```json
{
  "model": "openrouter/free"
}
```

The models a file names are alternatives that can be used for that modality. They
are registered on startup, so players can select them with `/agents model set`,
and plugins built on MCAgents can list them through
`AbstractMCAgentsPlugin#getAgentsAlternatives(String)`. Name one model with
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

Every caller authenticates with its own OpenRouter API key, and which key that
is follows from the caller's type. Players store theirs with
`/agents token set <openrouter api key>`; anything running as the server uses the
one configured here:

```yaml
agents:
  # Anything acting for the server itself — the console, an operator command run
  # on the server's behalf, an administrative action, any scheduled work —
  # resolves to the 'server' caller type and spends this key.
  token: openrouter_api_key
```

It is read from the file on every start and never written to the database, so
an edit plus a restart takes effect immediately. Leaving it as the placeholder
`openrouter_api_key` is allowed: only requests that actually run as the server
fail, and players keep working on their own keys.

`agents.token` replaces the old top-level `server_openrouter_api_key`. A file
that still has only the old key keeps working — MCAgents reads it and logs a
deprecation warning — and a file with neither `agents.text` nor `agents.model`
runs on `openrouter/free`.

The `openrouter.models` list was removed in 6.4.0: further models are now listed
per modality in the `modalities` folder. A file that still carries the block
starts normally; the list is ignored, so move its models into the matching
`modalities/*.json` file.

## Plugins that say `global`

Plugins built on MCAgents carry an `agents` block of their own. Wherever one of
them sets a modality or `token` to `global`, it uses the same key from this file,
read at runtime through `AbstractMCAgentsPlugin`'s `getAgents{Modality}()` getters
(such as `getAgentsText()`) and `#getAgentsToken()` — see
[Extending MCAgents](extensions.md#reading-the-global-agents-settings).

Players are unaffected by it and always spend their own key — the server key is
never a fallback for a player, and being an operator does not change that. The
full rule, including how to add a caller type of your own, is
[API key resolution](keys.md).

## Key encryption

```yaml
token:
  secret: "secretkey"
```

Every stored key is encrypted with this secret before it reaches the database
and decrypted on the way out, so a backend never holds a key in plain text.
Change it before the first start and keep it: rotating it makes every already
stored key unreadable, and their owners have to set them again.

## The workflow

```yaml
max_workflow_iterations: 5        # or: infinite
worker_timeout: 120               # seconds; 0 waits for ever
```

Every prompt is answered by a manager and the agents it spawns (see
[Managers and agents](tools.md#managers-and-agents)). This value bounds both
loops: the manager's rounds of assignments, and each agent's staged tool
workflow (category selection, tool selection, execution, repeat).

Set a number, or `infinite` to let the manager and its agents loop as long as
they need, until they call `finish_task`. A value below one, or one that is
neither a number nor `infinite`, falls back to `5`. It applies to every plugin
built on the provider, because they all run through the same engine inside
MCAgents.

`worker_timeout` is how long one agent may spend on its task. An agent that
runs out of time sends its manager `Timeout: worker '{id}' did not finish its
task within {n}s, so it has no answer.` instead of an answer, so the final
answer can combine real answers with timeouts; the manager may also retry that
work with a new agent. A negative value is read as `0`, which waits for ever.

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
| `central` | The central server (see below). `api` is its old name and still works. |

### Tables

Every SQL backend keys its account rows to the shared `accounts` table, which MCMultiverse,
MCRealm and the other account-keyed plugins create with the same statement. Whichever plugin
starts first creates it with `CREATE TABLE IF NOT EXISTS`, and the others find it there.
MCAgents reads the statement byte for byte from `common/src/main/resources/schema/accounts/`,
and `SharedAccountsTest` pins the SHA-256 of each dialect's file. MCAgents never creates
`account_property`, which belongs to MCMultiverse and MCRealm.

| Table | Key | Foreign keys |
|---|---|---|
| `accounts` | `(account_type, account_uuid)` | Shared table. |
| `ai_platforms` | `id`, unique `display_name` | None. |
| `ai_models` | `(platform_id, model_id)` | `ai_platforms`. |
| `ai_accounts` | `(account_type, account_uuid, platform_id)` | `accounts` (`ON DELETE CASCADE`), `ai_platforms`. |
| `ai_log` | `id` | `accounts` (`ON DELETE RESTRICT`), `ai_accounts`, `ai_models`. |
| `ai_account_active_session` | `(account_type, account_uuid)` | `accounts` (`ON DELETE CASCADE`), `ai_models`. |
| `ai_prompts` | `(account_type, account_uuid, prompt_id)` | `accounts` (`ON DELETE CASCADE`). |

The account columns have the shared table's types everywhere: `TEXT` on SQLite,
`VARCHAR(50)` and `VARCHAR(36)` on MySQL, and `VARCHAR(50)` and `UUID` on PostgreSQL, whose
connection sets `stringtype=unspecified` so the text identifiers bind to `UUID`. Before every
key, session, log or prompt write the backend inserts the account's `accounts` row unless it
exists.

MongoDB has no foreign keys: each table is a collection of the same name, and before every
account-keyed write the backend inserts the account's document into the `accounts` collection
when it is missing (`_id` `{type}_{uuid}`, with `account_type`, `account_uuid`, and ISO-8601
`created_at` and `updated_at`), the same shape the other account-keyed plugins write. The
`central` backend leaves its schema to the server.

## Central server

MCAgents is the core plugin of the MCPaimon ecosystem and can store its data on
the central server ([`MCEngine/server-expressjs`](https://github.com/MCEngine/server-expressjs))
so that multiple Minecraft servers share one platform, account, session, prompt,
and log store. Set the database type to `central` and fill in the top-level
`central_server` block, which has the same shape in every plugin on the network:

```yaml
database:
  type: "central"

central_server:
  url: "https://api.server.com"
  token: ""            # the central server's SERVER_API_TOKEN
  timeout_seconds: 120
```

The client lives in `io.github.mcpaimon.mcagents.common.central` and talks to
the server under `/api/mcagents` with the token as a Bearer token; like every
backend it is internal to the `common` module and reached only through
`MCAgentsProvider`. A config.yml from before 6.6.0 that says `type: "api"` with
a `database.api` block keeps working: `api` is read as `central`, and
`database.api` is read underneath `central_server`. `central` also registers the
`ask_global` tool, which asks the central server's own agent (see
[Tools](tools.md#two-brains-ask_global)); `api` does not. A plugin that builds on
MCAgents only adds tools — it does not need a route of its own on the central
server.
