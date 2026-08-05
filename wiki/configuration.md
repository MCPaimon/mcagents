# Configuration

Everything on this page lives in `plugins/MCAgents/config.yml`.

## The AI platform

MCAgents talks to exactly one AI provider: **OpenRouter**. Its endpoint is built
in, so nothing has to be registered and no command takes a platform argument.
Models remain configurable, because OpenRouter serves many of them behind that
single endpoint:

```yaml
openrouter:
  # The models offered by '/ai active set <model>', registered on startup.
  # The first entry is the server default, used by an account that has not
  # selected a model of its own.
  models:
    - deepseek/deepseek-v4-flash
```

Every account authenticates with its own OpenRouter API key. Players store
theirs with `/ai token set <token>`; the console and the automated tester read
theirs from `config.yml`.

## Console and tester credentials

The console is not a player, so it cannot run `/ai token set`. Its model and
token live in `config.yml` and are read **on every prompt**, which means an edit
plus a reload takes effect immediately and no console token is ever written to
the database:

```yaml
console:
  model: "deepseek/deepseek-v4-flash"
  token: "your-console-token"

tester:
  model: deepseek/deepseek-v4-flash
  token: "your-tester-token"
```

Players are unaffected and always spend their own token: the configured
credential is never used as a fallback for a player account.

## Databases

The plugin stores platforms, models, accounts, sessions, player prompts, and
logs in the backend selected by `database.type`:

| Type | Backend |
|---|---|
| `sqlite` (default) | Local file database (`database.sqlite.file`). |
| `mysql` | MySQL or MariaDB server (`database.mysql.*`). |
| `postgresql` | PostgreSQL server (`database.postgresql.*`). |
| `mongodb` | MongoDB server (`database.mongodb.uri`, `database.mongodb.database`). |
| `api` | The central API server (see below). |

## Central API server

MCAgents is the main plugin of the MCPaimon ecosystem and can store its data on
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
module and reached only through `MCAgentsProvider`. A plugin that extends
MCAgents only adds tools — it does not need a route of its own on the central
server.

## Response countdown

Normal players have one AI request in flight at a time — until the AI answers
they cannot send another prompt or quit chat mode. The `ai_response_timeout`
value (default 60 seconds) unlocks them if a request hangs. The console and
operators are exempt.
