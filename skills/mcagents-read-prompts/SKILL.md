---
name: mcagents-read-prompts
description: Lets another plugin read the prompts that the server and each player saved in MCAgents, with the tools each one is limited to. Use it when your plugin lists saved prompts or runs one by its name.
metadata:
  tags: agents/skill plugin/mcagents
  updated: "2026-12-24"
---

# Read Saved Prompts with MCAgents

Lists and finds prompts that are saved in MCAgents. The prompts of the server are in its `prompts.json`; those of an account are in its database.

## When to Use

- A command of your plugin offers the saved prompts of a player to choose from.
- Your plugin runs a prompt the server owner wrote in `prompts.json`.

Not for saving or changing a prompt.

## Prerequisites

- Java 25 and Gradle. The libraries are on GitHub Packages, which needs a login: set the environment variables `GITHUB_ACTOR` (a GitHub user) and `GITHUB_TOKEN` (a token with `read:packages`). Never write their values into a file.

```gradle
repositories {
    maven {
        url = 'https://maven.pkg.github.com/MCEngine/plugin-libs'
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
}

dependencies {
    compileOnly 'io.github.mcengine:plugin-libs-api:0.3.0'
    compileOnly 'io.github.mcengine:plugin-libs-bukkit:0.3.0'
}
```

- `compileOnly` matters: the server loads these classes from the plugins, so never put them into your jar.
- `plugin.yml`, with these exact names:

```yaml
depend: [MCLibs]
softdepend: [MCAgents]
```

## Steps

1. Add the class that reads:

```java
package com.example.prompts;

import io.github.mcengine.mclibs.api.agent.AgentService;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.bukkit.agent.AgentServices;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Reads the prompts saved in MCAgents. Everything is empty without it. */
public final class SavedPromptReader {

    private final Plugin plugin;

    public SavedPromptReader(Plugin plugin) {
        this.plugin = plugin;
    }

    public List<String> serverPromptIds() {
        return service().map(agents -> agents.prompts().serverPromptIds()).orElse(List.of());
    }

    public Optional<SavedPrompt> serverPrompt(String id) {
        return service().flatMap(agents -> agents.prompts().serverPrompt(id));
    }

    public CompletableFuture<List<SavedPrompt>> ofPlayer(UUID player) {
        return service().map(agents -> agents.prompts().accountPrompts(ToolCaller.player(player)))
                .orElseGet(() -> CompletableFuture.completedFuture(List.of()));
    }

    public CompletableFuture<Optional<SavedPrompt>> ofPlayer(UUID player, String id) {
        return service().map(agents -> agents.prompts().accountPrompt(ToolCaller.player(player), id))
                .orElseGet(() -> CompletableFuture.completedFuture(Optional.empty()));
    }

    private Optional<AgentService> service() {
        return AgentServices.find(this.plugin);
    }
}
```

2. When you run a prompt, respect its limit. A prompt with tool names may use only those tools: look each up with `Optional<AgentTool> tool(String name)` on the `AgentService` and pass them to `AgentRequest.withTools(...)`. An empty list means no limit; do not call `withTools` then.

## What You Get

`SavedPrompt(String id, String prompt, List<String> tools)`, in `io.github.mcengine.mclibs.api.agent`: the name, the text, and the names of the only tools it may use. A named tool may belong to a plugin that is not installed now.

`PromptLibrary prompts()` on the `AgentService` has these functions:

| Function | Returns |
|---|---|
| `List<String> serverPromptIds()` | The ids of the server's prompts, from memory. |
| `Optional<SavedPrompt> serverPrompt(String id)` | One of them, from memory. |
| `CompletableFuture<List<SavedPrompt>> accountPrompts(ToolCaller caller)` | The prompts an account saved. |
| `CompletableFuture<Optional<SavedPrompt>> accountPrompt(ToolCaller caller, String id)` | One of them. |
| `boolean reload()` | Reads `prompts.json` again. False when the file is not valid JSON; the prompts in memory stay. It reads a file, so call it off the game thread. |

`ToolCaller(String accountType, String accountUuid)` names the account. Use `ToolCaller.player(UUID playerUuid)` for something a player asked for and `ToolCaller.SERVER` for what the server does by itself. Another kind of owner, such as a town, is `new ToolCaller("town", townUuid.toString())`; the identifier must be a UUID.

## Failures and Threads

- The futures fail when the database cannot be reached or the identifier is not a UUID.
- The function returns at once and may be called on a game thread. The future completes on another thread, so go back through the scheduler before you touch a player, a world or an inventory. This also holds on Folia. Never call `join()` or `get()` on a game thread.

## Without the Plugin

Every list is empty and nothing fails. Look the service up on each use, as above; it is gone while MCAgents is not enabled.

## Verification

1. Without MCAgents, `serverPromptIds()` is empty and the log has no error.
2. With MCAgents enabled, `serverPromptIds()` holds `example`, which its first start writes into `plugins/MCAgents/prompts.json`.
