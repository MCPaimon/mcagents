# Configuration

Everything on this page lives in `plugins/MCAgents/config.yml`.

## The AI platform

MCAgents talks to exactly one AI provider: **OpenRouter**. Its endpoint is built
in, so nothing has to be registered and no command takes a platform argument.
Models remain configurable, because OpenRouter serves many of them behind that
single endpoint:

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

openrouter:
  # Further models offered by '/agents model set <model>', registered on startup
  # next to agents.text.
  models: []
```

`openrouter/free` is OpenRouter's free router, which picks a free model for each
request. Model identifiers are lower-cased when they are read.

MCAgents 6.2.0 does not read the nine modality keys yet. It runs on its built-in
default, `openrouter/free`, or on `agents.model` when an older `config.yml` still
carries it. The keys are what other plugins' `global` modalities resolve against,
and the block a later MCAgents reads.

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
deprecation warning — and a file without `agents.model` uses the first entry of
`openrouter.models` as the default.

## Plugins that say `global`

Plugins built on MCAgents carry an `agents` block of their own. Wherever one of
them sets `model` or `token` to `global`, it uses `agents.model` or
`agents.token` from this file, read at runtime through
`AbstractMCAgentsPlugin#getAgentsModel()` and `#getAgentsToken()` — see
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

## The tool workflow

```yaml
max_workflow_iterations: 5
```

Bounds the staged tool workflow — category selection, tool selection, execution,
repeat — so a tool loop cannot run forever. It applies to every plugin built on
the provider, because they all run through the same engine inside MCAgents.

## Databases

The plugin stores platforms, models, accounts, sessions, account prompts, and
logs in the backend selected by `database.type`:

| Type | Backend |
|---|---|
| `sqlite` (default) | Local file database (`database.sqlite.file`). |
| `mysql` | MySQL or MariaDB server (`database.mysql.*`). |
| `postgresql` | PostgreSQL server (`database.postgresql.*`). |
| `mongodb` | MongoDB server (`database.mongodb.uri`, `database.mongodb.database`). |
| `api` | The central API server (see below). |

## Central API server

MCAgents is the core plugin of the MCPaimon ecosystem and can store its data on
the central API server ([`MCEngine/server-expressjs`](https://github.com/MCEngine/server-expressjs))
so that multiple Minecraft servers share one platform, account, session, prompt,
and log store. Set the database type to `api`:

```yaml
database:
  type: "api"
  api:
    url: "http://localhost:3000"
    token: "your-api-token"
```

The backend behind that type talks to the server under the `/api/mcagents`
route using a Bearer token; like every backend it is internal to the `common`
module and reached only through `MCAgentsProvider`. A plugin that builds on
MCAgents only adds tools — it does not need a route of its own on the central
server.
