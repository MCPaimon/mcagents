# Extending MCAgents

MCAgents is the core provider the ecosystem is built on, and it is designed to
be built upon. An extension is an ordinary server plugin: it runs on its own,
picks MCAgents up at startup, and reaches everything through `MCAgentsProvider`
— registering its own AI tools, categories, and prompts, and sending the prompts
its own features need.

An extension holds no API key of its own: it names the caller a request is for,
and MCAgents resolves the key from that caller's type — see
[API key resolution](keys.md).

An extension never needs a route of its own on the central API server — it only
adds tools to this plugin, and the plugin's own backend stores everything.

## What an extension registers

| Through the provider | Adds |
|---|---|
| `provider.registerCategory(id, description)` | A tool category the workflow can select. |
| `provider.registerPrompt(id, prompt, tools)` | A reusable server prompt. |
| The `AITool` contract in the `tools` module | One AI tool, with its name, description, JSON schema, and permission node. |

A tool is offered to a player only when the player is OP or holds the node its
`getPermission()` returns (default `mcpaimon.mcagents.tool.<tool_name>`). Declare
that node in your `plugin.yml` with the default you want — `true` for a tool
every player may use, `op` for an admin tool. An add-on that builds its tools as
a reflective proxy of `AITool` should answer `getPermission`; a proxy that throws
on it gets the derived node. See [Tool permissions](tools.md#tool-permissions).
Providers can list what a caller may use with
`provider.getAvailableTools(accountType, accountUuid)`.

Read [`TOOL_CREATOR.md`](../TOOL_CREATOR.md) for the tool contract and its
universal template.

## What an extension sends

| Through the provider | Does |
|---|---|
| `provider.sendPrompt(type, id, model, prompt)` | Runs a manager and its agents on the prompt and returns the answer. |
| `provider.sendPromptWithTools(type, id, model, prompt, tools)` | The same, with the agents restricted to an explicit tool set. |
| `provider.continueChat(type, id, model, history, message)` | One conversational call carrying the prior turns, shaped so OpenRouter's prompt cache can reuse them. |
| `provider.continueChatWithTools(type, id, model, history, message)` | The same, answered by a manager and its agents with tools available. |

`sendPrompt`, `sendPromptWithTools` and `continueChatWithTools` each also take a
trailing `Consumer<String> progress`, in both the account form and the
`AICredential` form. It receives the manager's progress reports as they happen
(an agent was assigned, an agent finished), so a player waiting on a long
answer can see what is being done. Pass `null`, or use the shorter overloads,
to receive none. See [Managers and agents](tools.md#managers-and-agents).
| `provider.resolveCredential(type, id)` | The model and key that caller runs on, without sending anything. |

The `type` is the caller type, and it decides whose key is spent — see
[API key resolution](keys.md). Pass `player` with a player's UUID for something
a player asked for, and `server` for something the plugin does on the server's
own behalf.

## Reading the global agents settings

A plugin built on MCAgents carries its own `agents` block in its own
`config.yml`:

```yaml
agents:
  token: global
  text: global
  image: global
  video: global
  speech: global
  decisions: global
  embeddings: global
  rerank: global
  transcription: global
  audio: global
```

`global` means "use whatever MCAgents is configured with". The plugin resolves
it at runtime from two public methods on the MCAgents plugin instance:

| Method | Returns |
|---|---|
| `getAgentsText()`, `getAgentsImage()`, `getAgentsVideo()`, `getAgentsSpeech()`, `getAgentsDecisions()`, `getAgentsEmbeddings()`, `getAgentsRerank()`, `getAgentsTranscription()`, `getAgentsAudio()` | `agents.{modality}` from `plugins/MCAgents/config.yml`. `getAgentsText()` is the server default model. |
| `getAgentsModel(String modality)` | The same, by modality key, such as `"embeddings"`; `openrouter/free` for an unknown key. |
| `getAgentsModel()` | The text model. Kept for plugins written against 6.2.0. |
| `getAgentsAlternatives(String modality)` | The alternative models named in `modalities/{modality}.json`, as a `List<String>`. |
| `getAgentsToken()` | `agents.token` — the server's OpenRouter API key, blank when none is set. |

They are plain getters on `AbstractMCAgentsPlugin`, so a plugin can bind to
them by reflection without a compile dependency on MCAgents:

```java
Plugin mcagents = Bukkit.getPluginManager().getPlugin("MCAgents");
String text = (String) mcagents.getClass().getMethod("getAgentsText").invoke(mcagents);
String embeddings = (String) mcagents.getClass().getMethod("getAgentsEmbeddings").invoke(mcagents);
String token = (String) mcagents.getClass().getMethod("getAgentsToken").invoke(mcagents);
```

A plugin that must also run on MCAgents 6.2.0 falls back to `getAgentsModel()`
for the text model when `getAgentsText()` is missing.

They are read live, so call them when the value is needed rather than once at
startup: MCAgents may enable after the plugin asking. Their names and
signatures are part of the public contract.

## Migration notes

> **As of 6.4.0 `openrouter.models` is gone.** The extra models it listed now
> live in `modalities/*.json`; the block is ignored when an older config.yml
> still carries it.

> **As of 6.3.0 MCAgents reads the nine modalities.** `agents.text` is the
> server default model, with `agents.model` still read when `text` is missing,
> and each modality has its own getter for plugins that say `global`. The new
> `modalities/` folder lists alternative models per modality.

> **As of 6.2.0 the server's model and key live under `agents`.**
> `server_openrouter_api_key` becomes `agents.token`, and the server default
> model is `agents.model` (shipped as `openrouter/free`) instead of the first
> entry of `openrouter.models`. Files that still use the old keys keep working.

> **As of 6.0.0 MCAgents is a provider only.** `/ai` is gone: the two settings
> it still owns are `/agents token set <openrouter api key>` and
> `/agents model set <openrouter model>`. Ask mode, chat mode, conversation
> memory, saved-prompt running, and the automated tester are no longer part of
> this plugin — a feature that sends a prompt belongs to the plugin that owns
> it. Everything they were built on is unchanged and still reachable here, so an
> extension that ran prompts through a command now sends them through the
> provider itself.
>
> The `console` and `tester` configuration sections are replaced by
> `server_openrouter_api_key` (since 6.2.0 `agents.token`), and the `console` account type by the `server`
> caller type. An extension that passed `"console"` must pass
> `MCAgentsProvider.CALLER_TYPE_SERVER`.

> **As of 5.0.0 extensions must import `io.github.mcpaimon.mcagents.*`** and use
> the platform-free provider API — `setupAccount`, `fetchAccount`,
> `setActiveSession`, `registerModel`, `insertLog`, `sendPrompt`,
> `sendPromptWithTools`, `continueChat`, and `continueChatWithTools` no longer
> take a platform id.

> **As of 4.0.0 the MCExtension loader is gone.** The plugin no longer bundles
> `MCEngine/mcextension`, so it does not load extension jars itself and the
> `/mcaiextension` command no longer exists. An extension that was loaded that
> way needs to run as an ordinary plugin and register its tools through the
> provider.
