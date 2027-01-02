# Extending MCAgents

Any server plugin can add its own AI tools and send its own prompts. It reaches
MCAgents through `AgentService`, an interface in
[MCLibs](https://github.com/MCEngine/mclibs) that MCAgents implements and
registers with Bukkit's services manager. A plugin compiles against MCLibs only
and keeps working when MCAgents is missing.

For one file per job that you can hand to an AI agent, see [`skills/`](../skills).

A plugin holds no API key of its own: it names the caller a request is for, and
MCAgents resolves the key from that caller — see [API key resolution](keys.md).

## Setting up

```gradle
repositories {
    maven {
        url = 'https://maven.pkg.github.com/MCEngine/mclibs'
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
}

dependencies {
    compileOnly 'io.github.mcengine:mclibs-api:0.12.0'
    compileOnly 'io.github.mcengine:mclibs-bukkit:0.12.0'
}
```

```yaml
# plugin.yml
depend: [MCLibs]
softdepend: [MCAgents]
```

## Finding the service

```java
AgentServices.find(plugin).ifPresent(agents -> { ... });
```

The service exists only while MCAgents is enabled, so look it up on each use
instead of keeping it.

## Adding tools

| Call | Adds |
|---|---|
| `AgentServices.register(plugin, tools)` | The plugin's tools, and logs whether MCAgents took them. |
| `registerTool(tool)` | One `AgentTool`. A tool with the same name is replaced. |
| `registerCategory(id, description)` | A tool category the workflow can select. An existing id is kept. |
| `tool(name)` | Finds a registered tool. |
| `tools(category)` | The tools of one category, such as `reward`. Running one with `execute` asks nobody to confirm it, so check the right to do so first. |

A tool is offered to a player only when the player is OP or holds the node its
`getPermission()` returns. Declare that node in your `plugin.yml` with the default
you want — `true` for a tool every player may use, `op` for an admin tool. See
[Tool permissions](tools.md#tool-permissions).

Read [`TOOL_CREATOR.md`](../TOOL_CREATOR.md) for the rules and a template.

## Sending prompts

```java
ToolCaller caller = ToolCaller.player(player.getUniqueId());
agents.resolveCredential(caller)
        .thenCompose(found -> agents.send(AgentRequest.of(caller, found.orElseThrow().model(), prompt)));
```

| On `AgentRequest` | Does |
|---|---|
| `of(caller, model, prompt)` | The master, with the slaves the caller allowed, answers the prompt on the caller's own key. |
| `withHistory(turns)` | Continues a conversation. The turns are sent so that the prompt cache can reuse them. |
| `withTools(tools)` | Limits the agents to exactly these tools. They need not be registered, and no other tool runs. |
| `withToken(key)` | Spends this key instead of the caller's. |
| `withProgress(listener)` | Reports each time a slave is assigned, finishes or finds something outside its scope, on any thread. |
| `withFollowUps(followUps)` | Lets the caller add messages with `followUps.offer(text)` while the agents work. It is false when the answer is already being written: send that message as a new request. |

`send` returns a future with the answer and the tokens it used. The future fails
when the caller has no key or the AI could not answer, so handle that case and show
the message. It completes off the main thread. See
[Master and slaves](tools.md#master-and-slaves).

`resolveCredential(caller)` tells which model a caller runs on and whether a key pays
for it. It never hands out the key. `log(caller, model, transcript, totalTokens)`
saves a finished conversation in the `ai_log` table.

`prompts()` reads the saved prompts of the server and of each account; see
[Prompts](prompts.md).

## More than the contract

`AgentService` covers asking and adding tools. `MCAgentsProvider` is the same
object with more functions: store or check an account's key, list, register and
choose models, save prompts, and ask the central server's agent. Compile against
it as well:

```gradle
// repositories: https://maven.pkg.github.com/MCPaimon/mcagents, with the same login
compileOnly 'io.github.mcpaimon:mcagents-common:10.3.0'
```

```java
MCAgentsProvider provider = getServer().getServicesManager().load(MCAgentsProvider.class);
```

It is null while MCAgents is not enabled. A class that names `MCAgentsProvider`
must only be loaded when MCAgents is installed. [Architecture](architecture.md)
lists the functions, and their Javadoc is the reference.

## The mode of the player

Every request follows the [mode](commands.md#agent-mode) of its caller, so a plugin has no setting for it. Return true from
`needsConfirmation()` of a tool that is dangerous, such as one that deletes something, costs money or cannot be undone.
`MCAgentsProvider.mode(caller)` tells the mode, should you need it. When a call waits for a person, `send` takes that much longer.

`MCAgentsProvider.limits(caller)` and `selectLimit(caller, limit, amount)` read and set the
[limits](commands.md#limits-of-your-agents) of a player.

## Files of your plugin

A plugin should keep its data in a database. When it does need files, MCAgents opens the folder of the plugin that asks,
`plugins/{Plugin}/`, and nothing outside it:

```java
DiskAccess disk = getServer().getServicesManager().load(DiskAccess.class);
Optional<String> notes = disk.open().read("notes/today.md");
```

Any plugin may use it. MCAgents finds the plugin by the class that calls `open()`, so no plugin can open the folder of another
one. A path that leaves the folder, also through a link, is refused. Reading and writing wait for the disk, so call them off the
game thread. The contract is `DiskAccess` and `DiskFolder` in MCLibs.

## The shared agents settings

The AI key and the models are settings of MCLibs, set once for every plugin: `agents.token` and `agents.{modality}`, where `global`, the default, means "use whatever MCAgents
uses". A plugin reads them with `AgentsConfig` of MCLibs and has no `agents` settings of its own.

`AgentsSettings` in MCLibs resolves them. It asks the service:

| Call | Returns |
|---|---|
| `model(modality)` | `agents.{modality}` from the settings of MCLibs, `openrouter/free` when it is `global`. For `TEXT` the model of the server, when an operator chose one of OpenRouter. |
| `token()` | The OpenRouter key of the server; blank when none is set. Ask again for each request: it can change. |
| `url()` | `openrouter.url`. |

## Events

MCAgents fires a cancellable event before one of its own tools touches a key: `SetTokenEvent`, `ChangeTokenEvent`,
`GetTokenEvent` and `DeleteTokenEvent`, in `io.github.mcpaimon.mcagents.bukkit.event`. They are
asynchronous. `getCaller()` is who the AI acts for, `getTarget()` is the account whose
key it is, and `setCancelReason(text)` is what the AI is told. No event holds a key. Listening to them is the
one reason to compile against `io.github.mcpaimon:mcagents-bukkit`.

## Migration notes

> **As of 11.0.0 nobody adds a model before it is chosen.** `selectModel` takes any text model, checks it and answers with the name
> it stored. `removeModel`, `CreateModelEvent`, the tools `create_model` and `delete_model`, `/agents model add` and `remove`, and the
> node `mcpaimon.mcagents.admin.model` are gone. The setting `modalities` is now the list `suggested_models`.

> **As of 10.3.0 MCAgents has no `agents` settings of its own.** The models are the `agents` settings of MCLibs, shared by
> every plugin. MCAgents needs MCLibs 0.16.0.

> **As of 10.1.0 the key of the server is no setting.** An operator sets it with `/agents server token set`, and `agents.token` is
> no longer read. `resolveCredential` and `send` give an operator the model and the key of the server.

> **As of 10.0.0 a master answers alone until the player wants slaves.** A progress listener hears nothing until then. The files
> `prompts.json`, `categories.json`, `modalities/` and `tools/` are no longer read: prompts, categories and models are in the
> settings, and script tools are in MCAgentsChat. `worker_timeout` is `slave_timeout`, and `infinite` is `unlimit`.

> **As of 9.0.0 there can be more than one AI provider.** `saveKey` and `hasKey` of `MCAgentsProvider` take the name of the provider,
> blank for OpenRouter. `SetTokenEvent` and `ChangeTokenEvent` hold no key, because the AI and other plugins never see it. A tool
> call that waits for a person answers the AI once the person decided, so `send` can take up to two minutes longer for each.

> **As of 8.0.0 `MCAgentsProvider` is an API again.** It implements `AgentService`
> and is registered with Bukkit's services manager under its own class too. Plugins
> that use `AgentService` need no change. The getters of 7.0.0 that handed out its
> parts, such as `accounts()` and `runner()`, are gone.

> **As of 7.0.0 `AgentService` is the only way in.** Nothing else in the plugin is
> an API, and binding to it by reflection no longer works.
>
> | Before | Now |
> |---|---|
> | `MCAgentsProvider` from the plugin instance | `AgentServices.find(plugin)` |
> | `AITool`, `AIAccount` | `AgentTool`, `ToolCaller` |
> | `sendPrompt`, `sendPromptWithTools`, `continueChat`, `continueChatWithTools` | `send(AgentRequest)` |
> | `getAgentsText()` and the other getters, `getAgentsToken()` | `model(modality)`, `token()` |
> | `insertLog` | `log(...)` |
> | `getPrompt`, `getAccountPrompts`, `reloadPrompts()` | `prompts()` |
> | `registerCallerType` | `AgentRequest.withToken(key)` |
> | `setupAccount`, `fetchAccount`, `setActiveSession`, `registerModel` | None. The `/agents` command and the tools change these. |
>
> `AgentTool#getPermission()` has no default: return a node of your own. The events
> carry a `ToolCaller`, and `PreGenerateSummaryEvent`, which was never fired, is gone.

> **As of 6.4.0 `openrouter.models` is gone.** The extra models it listed now
> live in `modalities/*.json`; the block is ignored when an older config.yml
> still carries it.

> **As of 6.3.0 MCAgents reads the nine modalities.** `agents.text` is the
> server default model, and each modality has a model of its own. The new
> `modalities/` folder lists alternative models per modality.

> **As of 6.2.0 the server's model and key live under `agents`.**
> `server_openrouter_api_key` becomes `agents.token`, and the server default
> model is `agents.model` (shipped as `openrouter/free`) instead of the first
> entry of `openrouter.models`. Since 7.0.0 the old keys are no longer read.

> **As of 6.0.0 MCAgents is a provider only.** `/ai` is gone: the two settings
> it still owns are `/agents token set` and
> `/agents model set <openrouter model>`. Ask mode, chat mode, conversation
> memory, saved-prompt running, and the automated tester are no longer part of
> this plugin — a feature that sends a prompt belongs to the plugin that owns
> it. Everything they were built on is unchanged and still reachable here, so an
> extension that ran prompts through a command now sends them through the
> provider itself.
>
> The `console` and `tester` configuration sections are replaced by
> `server_openrouter_api_key` (since 6.2.0 `agents.token`), and the `console` account type by the `server`
> caller type.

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
