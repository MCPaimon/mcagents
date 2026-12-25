---
name: mcagents-ask-agent
description: Lets another plugin send a prompt or the next message of a conversation to an AI agent through MCAgents and show the answer, paid with the player's own key. Use it when a feature of your plugin needs an answer of an AI, on SpigotMC, PaperMC or Folia.
metadata:
  tags: agents/skill plugin/mcagents
  updated: "2026-12-24"
---

# Ask an AI Agent with MCAgents

Sends a prompt to an agent of MCAgents and gets the answer. The agent may use the tools of the server, as far as the caller may use them.

## When to Use

- Your plugin needs a text from an AI, such as an answer, a summary or a story.
- Your plugin holds a conversation and needs the next answer.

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
    compileOnly 'io.github.mcengine:plugin-libs-api:0.7.0'
    compileOnly 'io.github.mcengine:plugin-libs-common:0.7.0'
    compileOnly 'io.github.mcengine:plugin-libs-bukkit:0.7.0'
}
```

- `compileOnly` matters: the server loads these classes from the plugins, so never put them into your jar.
- `plugin.yml`, with these exact names:

```yaml
depend: [MCLibs]
softdepend: [MCAgents]
```

- Each caller pays with a key of their own. A player stores one with `/agents token set`. The server uses `agents.token` in the `config.yml` of MCAgents.

## Steps

1. Add the class that asks:

```java
package com.example.oracle;

import io.github.mcengine.mclibs.api.agent.AgentRequest;
import io.github.mcengine.mclibs.api.agent.AgentService;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.bukkit.agent.AgentServices;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import io.github.mcengine.mclibs.common.text.ErrorText;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Asks an AI agent for a player and shows the answer. */
public final class Oracle {

    private final Plugin plugin;
    private final PlatformScheduler scheduler;

    public Oracle(Plugin plugin, PlatformScheduler scheduler) {
        this.plugin = plugin;
        this.scheduler = scheduler;
    }

    public void ask(Player player, String prompt) {
        Optional<AgentService> agents = AgentServices.find(this.plugin);
        if (agents.isEmpty()) {
            player.sendMessage("The oracle sleeps. This server has no AI.");
            return;
        }
        ToolCaller caller = ToolCaller.player(player.getUniqueId());
        agents.get().resolveCredential(caller)
                .thenCompose(found -> found.isEmpty()
                        ? CompletableFuture.failedFuture(new IllegalStateException("No AI model is set."))
                        : agents.get().send(AgentRequest.of(caller, found.get().model(), prompt)))
                .whenComplete((reply, error) -> this.scheduler.runForEntity(player, () -> player.sendMessage(
                        error == null ? reply.content() : "The oracle is silent: " + ErrorText.of(error))));
    }
}
```

   `ErrorText` finds the message inside the wrappers a future adds.

2. Create it in `onEnable` with `new Oracle(this, PlatformSchedulers.create(this))`, from `io.github.mcengine.mclibs.bukkit.scheduler.PlatformSchedulers`.

3. For a conversation, keep the turns yourself and send them with the next message. Afterwards you may save it in the log of MCAgents:

```java
package com.example.oracle;

import io.github.mcengine.mclibs.api.agent.AgentReply;
import io.github.mcengine.mclibs.api.agent.AgentRequest;
import io.github.mcengine.mclibs.api.agent.AgentService;
import io.github.mcengine.mclibs.api.agent.ChatTurn;
import io.github.mcengine.mclibs.api.agent.ToolCaller;

import java.util.List;
import java.util.concurrent.CompletableFuture;

final class Conversation {

    /** Sends the next message after the earlier turns, oldest first. */
    static CompletableFuture<AgentReply> next(AgentService agents, ToolCaller caller, String model,
                                              List<ChatTurn> turns, String message) {
        return agents.send(AgentRequest.of(caller, model, message).withHistory(turns));
    }

    /** Saves the finished conversation. */
    static CompletableFuture<Void> save(AgentService agents, ToolCaller caller, String model, String text, int tokens) {
        return agents.log(caller, model, text, tokens);
    }
}
```

## What You Send and Get

The types are in `io.github.mcengine.mclibs.api.agent`.

- `CompletableFuture<AgentReply> send(AgentRequest request)`. `AgentReply(String content, int promptTokens, int completionTokens, int totalTokens)`.
- Cancel the future of `send`, or give it a timeout with `orTimeout`, to stop the agents. They spend no more then.
- `CompletableFuture<Optional<AgentCredential>> resolveCredential(ToolCaller caller)`. `AgentCredential(String model, boolean hasKey)`: the model of the caller, or empty when there is none.
- `CompletableFuture<Void> log(ToolCaller caller, String model, String transcript, int totalTokens)`. It fails when the model is not registered with MCAgents.
- `ChatTurn(String role, String content)`: `role` is `user` or `assistant`.
- `ToolCaller(String accountType, String accountUuid)` names the account. Use `ToolCaller.player(UUID playerUuid)` for something a player asked for and `ToolCaller.SERVER` for what the server does by itself. Another kind of owner, such as a town, is `new ToolCaller("town", townUuid.toString())`; the identifier must be a UUID.

`AgentRequest.of(ToolCaller caller, String model, String prompt)` starts a request. Each of these returns a changed copy:

| Function | Does |
|---|---|
| `withHistory(List<ChatTurn> turns)` | Continues a conversation. |
| `withTools(List<? extends AgentTool> only)` | The agent may use exactly these tools and no other. They need not be registered. An empty list means no tools. |
| `withToken(String key)` | Pays with this key instead of the caller's. |
| `withProgress(Consumer<String> listener)` | Reports, on any thread, when a part of the work is given out or finished. |

## Failures and Threads

- The future of `send` fails when no key pays for the request (`No API token found. Please register your token first.`) or the AI could not answer. An error never arrives as the answer. Always show the message.
- An answer can take minutes. Tell the player that you are waiting, and do not start a second request for the same player meanwhile.
- The function returns at once and may be called on a game thread. The future completes on another thread, so go back through the scheduler before you touch a player, a world or an inventory. This also holds on Folia. Never call `join()` or `get()` on a game thread.

## Without the Plugin

`AgentServices.find(plugin)` is empty while MCAgents is missing or not enabled. Look it up on each use and do not keep the service.

## Verification

1. Without MCAgents, ask. The player reads that the server has no AI, and the log has no error.
2. With MCAgents and no key, ask. The player reads that a token is needed.
3. Store a key with `/agents token set` and ask. The answer appears.
