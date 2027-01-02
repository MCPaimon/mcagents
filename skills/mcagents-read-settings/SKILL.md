---
name: mcagents-read-settings
description: Lets another plugin use the AI models, the API address and the server key that the owner set in MCAgents, so they are configured once. Use it when your plugin calls an AI service itself, for example for embeddings.
metadata:
  tags: agents/skill plugin/mcagents
  updated: "2027-01-01"
---

# Read the AI Settings of MCAgents

Reads the model of each kind of work and the key that all MCEngine plugins share, and the address of the AI service from MCAgents.

## When to Use

- Your plugin calls an OpenRouter compatible service itself for work that MCAgents does not do, such as embeddings.
- Your plugin needs the model or key the server owner chose. Do not add a key or model setting of your own.

Not for a prompt: send that to an agent of MCAgents, which finds the model and key itself.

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
}

dependencies {
    compileOnly 'io.github.mcengine:mclibs-api:0.16.0'
    compileOnly 'io.github.mcengine:mclibs-bukkit:0.16.0'
}
```

- `compileOnly` matters: the server loads these classes from the plugins, so never put them into your jar.
- MCLibs 0.16.0 or newer on the server.
- `plugin.yml`, with these exact names:

```yaml
depend: [MCLibs]
softdepend: [MCAgents]
```

## Steps

1. Nothing goes into your settings. The AI key and the models are settings of MCLibs, set once for every plugin: `agents.token` and `agents.{modality}`, and `global` means "whatever MCAgents uses".

2. Resolve them when your plugin starts, off nothing but `onEnable`, because it reads the database:

```java
package com.example.search;

import io.github.mcengine.mclibs.api.agent.AgentService;
import io.github.mcengine.mclibs.api.agent.AgentsSettings;
import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcengine.mclibs.bukkit.agent.AgentServices;
import io.github.mcengine.mclibs.bukkit.agent.AgentsConfig;
import org.bukkit.plugin.Plugin;

import java.util.Optional;

/** What the embedding calls of this plugin run on. A blank key or model means they are off. */
public record EmbeddingSettings(String url, String key, String model) {

    private static final String OPENROUTER = "https://openrouter.ai/api/v1";

    public static EmbeddingSettings read(Plugin plugin) {
        AgentsSettings shared = AgentsConfig.shared();
        Optional<AgentService> agents = AgentServices.find(plugin);
        return new EmbeddingSettings(agents.map(AgentService::url).orElse(OPENROUTER),
                shared.resolveToken(agents), shared.resolveModel(Modality.EMBEDDINGS, agents));
    }

    /** Leaves the key out, so logging the settings never shows it. */
    @Override
    public String toString() {
        return "EmbeddingSettings[url=" + this.url + ", model=" + this.model + "]";
    }
}
```

## What You Get

On `io.github.mcengine.mclibs.api.agent.AgentService`:

| Function | Returns |
|---|---|
| `String model(Modality modality)` | The model for a kind of work, blank when none is set. |
| `String token()` | The API key of the server, blank when none is set. |
| `String url()` | The address of the service, without a trailing slash. |

`Modality` has `TEXT`, `IMAGE`, `VIDEO`, `SPEECH`, `DECISIONS`, `EMBEDDINGS`, `RERANK`, `TRANSCRIPTION` and `AUDIO`. `key()` is the name in the settings, such as `embeddings`.

`AgentsConfig.shared()` returns `AgentsSettings(String token, Map<Modality, String> models)`. A missing value counts as `global`. `String resolveToken(Optional<AgentService> service)` and `String resolveModel(Modality modality, Optional<AgentService> service)` answer with the shared value, or with that of MCAgents for `global`, and are blank when neither has one.

## Rules

- `token()` is a secret that costs the owner money. Never log it, show it, store it or send it anywhere but to `url()`.
- Spend it only for work of the server. What a player asks for runs on their own key, through an agent.
- `AgentsConfig.shared()` reads the database, so call it in `onEnable`. The calls of `AgentService` return at once from memory and are safe on any thread: make them again for each request, because an operator can change the key on any server. Make your own HTTP calls off the game thread.

## Without the Plugin

Every `global` becomes blank. Turn the feature off and say so once in the log. A value the owner set in MCLibs still works.

## Verification

1. Without MCAgents and with `global`, the key and the model are blank and your plugin starts.
2. With MCAgents enabled, the model is what MCAgents answers for `embeddings`.
3. Search the log for the key. It is not there.
