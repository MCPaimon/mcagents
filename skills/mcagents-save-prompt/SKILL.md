---
name: mcagents-save-prompt
description: Lets another plugin save a reusable AI prompt for the server or a player in MCAgents, change the tools it is limited to, and get suggestions for fitting tools. Use it when your plugin has its own editor or command for prompts.
metadata:
  tags: agents/skill plugin/mcagents
  updated: "2026-12-26"
---

# Save a Prompt with MCAgents

Saves a prompt under a name, for the server in the settings of MCAgents or for an account in the database of MCAgents.

## When to Use

- A command or menu of your plugin lets a player keep a prompt for later.
- Your plugin brings a prompt for the server that its owner can edit.

## Prerequisites

- Java 25 and Gradle. The libraries are on GitHub Packages, which needs a login: set the environment variables `GITHUB_ACTOR` (a GitHub user) and `GITHUB_TOKEN` (a token with `read:packages`). Never write their values into a file.

```gradle
repositories {
    maven {
        url = 'https://maven.pkg.github.com/MCEngine/mclibs'
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
    maven {
        url = 'https://maven.pkg.github.com/MCPaimon/mcagents'
        credentials {
            username = System.getenv('GITHUB_ACTOR')
            password = System.getenv('GITHUB_TOKEN')
        }
    }
}

dependencies {
    compileOnly 'io.github.mcengine:mclibs-api:0.12.0'
    compileOnly 'io.github.mcengine:mclibs-bukkit:0.12.0'
    compileOnly 'io.github.mcpaimon:mcagents-common:10.3.0'
}
```

- `compileOnly` matters: the server loads these classes from the plugins, so never put them into your jar.
- `plugin.yml`, with these exact names:

```yaml
depend: [MCLibs]
softdepend: [MCAgents]
```

## Steps

1. Add the class that saves:

```java
package com.example.prompts;

import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Saves prompts in MCAgents and says what happened. */
public final class PromptSaver {

    /** Saves a new prompt, limited to the named tools; an empty list means no limit. */
    public CompletableFuture<String> save(ToolCaller owner, String id, String text, List<String> tools) {
        MCAgentsProvider provider = provider();
        if (provider == null) {
            return CompletableFuture.completedFuture("MCAgents is not running.");
        }
        SavedPrompt prompt = new SavedPrompt(id, text, tools);
        return provider.createPrompt(owner, prompt).thenCompose(created -> created
                ? provider.suggestTools(owner, prompt).thenApply(names -> names.isEmpty() ? "Saved."
                        : "Saved. These tools may help: " + String.join(", ", names))
                : CompletableFuture.completedFuture("There is a prompt with this name already."));
    }

    /** Replaces the tools of a saved prompt. */
    public CompletableFuture<String> limit(ToolCaller owner, String id, List<String> tools) {
        MCAgentsProvider provider = provider();
        if (provider == null) {
            return CompletableFuture.completedFuture("MCAgents is not running.");
        }
        return provider.updatePromptTools(owner, id, tools).thenApply(updated -> updated
                ? "Changed." : "There is no such prompt.");
    }

    private static MCAgentsProvider provider() {
        return Bukkit.getPluginManager().isPluginEnabled("MCAgents")
                ? Bukkit.getServicesManager().load(MCAgentsProvider.class) : null;
    }
}
```

2. Refuse a blank name before you call `save`.

The provider exists only while MCAgents is enabled, so look it up on each use and do not keep it. The class `PromptSaver` is the only one that names `MCAgentsProvider`. The check for the plugin comes first, so nothing fails on a server without MCAgents. Do not name `MCAgentsProvider` in your main class.

## What You Call

On `io.github.mcpaimon.mcagents.common.MCAgentsProvider`:

| Function | Result |
|---|---|
| `CompletableFuture<Boolean> createPrompt(ToolCaller caller, SavedPrompt prompt)` | False when the name is taken. A prompt is never overwritten. |
| `CompletableFuture<Boolean> updatePromptTools(ToolCaller caller, String id, List<String> tools)` | Replaces the whole list of tools. False when the caller has no such prompt. |
| `CompletableFuture<Boolean> updatePrompt(ToolCaller caller, SavedPrompt prompt)` | Replaces the text and the tools of a prompt. False when the caller has no such prompt. |
| `CompletableFuture<Boolean> deletePrompt(ToolCaller caller, String id)` | Removes a prompt. False when there is none. |
| `CompletableFuture<List<String>> promptIds(ToolCaller caller)` | The names of the prompts of the caller. |
| `CompletableFuture<Optional<SavedPrompt>> savedPrompt(ToolCaller caller, String id)` | One prompt of the caller. Use it to add a tool: read the list, add to it and pass it to `updatePromptTools`. |
| `CompletableFuture<List<String>> suggestTools(ToolCaller caller, SavedPrompt prompt)` | Names of other registered tools that may fit. It asks the AI once, on the caller's key, and is empty when that is not possible. Nothing is changed. |

`SavedPrompt(String id, String prompt, List<String> tools)` is in `io.github.mcengine.mclibs.api.agent`: the name, the text, and the names of the only tools the prompt may use. A tool may be named before its plugin registers it.

`ToolCaller(String accountType, String accountUuid)` names the account. Use `ToolCaller.player(UUID playerUuid)` for something a player asked for and `ToolCaller.SERVER` for what the server does by itself. Another kind of owner, such as a town, is `new ToolCaller("town", townUuid.toString())`; the identifier must be a UUID. `ToolCaller.SERVER` saves into the settings.

## Rules

- Let a player save only for themselves, and only operators or the server for `ToolCaller.SERVER`.
- Do not add suggested tools by yourself. Ask the owner of the prompt first.

## Failures and Threads

- `createPrompt` fails for an account that has 50 prompts, for an id that is not 1 to 64 lower case letters, digits, `_` or `-`, and for a text over 4000 characters.
- The futures of an account fail when the database cannot be reached or the identifier is not a UUID.
- With `ToolCaller.SERVER` a small file is written before the function returns. For an account nothing blocks.
- The function returns at once and may be called on a game thread. The future completes on another thread, so go back through the scheduler before you touch a player, a world or an inventory. This also holds on Folia. Never call `join()` or `get()` on a game thread. The scheduler is `PlatformSchedulers.create(plugin)` in `io.github.mcengine.mclibs.bukkit.scheduler`: `runForEntity(player, task)`.

## Without the Plugin

Nothing is saved, and the text says that MCAgents is not running.

## Verification

1. Without MCAgents, save a prompt. You read `MCAgents is not running.` and the log has no `NoClassDefFoundError`.
2. With it, save one for `ToolCaller.SERVER`. `/mclibs settings get MCAgents` shows it below `prompts`.
3. Save the same name again. You read that it exists, and the first text is unchanged.
