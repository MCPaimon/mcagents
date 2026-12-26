---
name: mcagents-read-settings
description: Lets another plugin use the AI models, the API address and the server key that the owner set in MCAgents, so they are configured once. Use it when your plugin has its own agents settings or calls an AI service itself, for example for embeddings.
metadata:
  tags: agents/skill plugin/mcagents
  updated: "2026-12-26"
---

# Read the AI Settings of MCAgents

Reads the model of each kind of work, the address and the key of the server from the configuration of MCAgents.

## When to Use

- Your plugin calls an OpenRouter compatible service itself for work that MCAgents does not do, such as embeddings.
- The settings of your plugin let the owner write `global` for "the same as MCAgents".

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
    compileOnly 'io.github.mcengine:mclibs-api:0.12.0'
    compileOnly 'io.github.mcengine:mclibs-bukkit:0.12.0'
}
```

- `compileOnly` matters: the server loads these classes from the plugins, so never put them into your jar.
- `plugin.yml`, with these exact names:

```yaml
depend: [MCLibs]
softdepend: [MCAgents]
```

## Steps

1. Put an `agents` block into the `settings.yml` or `config.yml` of your jar. `global` means "whatever MCAgents uses":

```yaml
agents:
  token: global
  embeddings: global
```

2. Resolve it when you need it:

```java
package com.example.search;

import io.github.mcengine.mclibs.api.agent.AgentService;
import io.github.mcengine.mclibs.api.agent.AgentsSettings;
import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcengine.mclibs.bukkit.agent.AgentServices;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.Optional;

/** What the embedding calls of this plugin run on. A blank key or model means they are off. */
public record EmbeddingSettings(String url, String key, String model) {

    private static final String OPENROUTER = "https://openrouter.ai/api/v1";

    public static EmbeddingSettings read(Plugin plugin) {
        ConfigurationSection config = plugin.getConfig();
        AgentsSettings own = new AgentsSettings(config.getString("agents.token"),
                Map.of(Modality.EMBEDDINGS, config.getString("agents.embeddings", "global")));
        Optional<AgentService> agents = AgentServices.find(plugin);
        return new EmbeddingSettings(agents.map(AgentService::url).orElse(OPENROUTER),
                own.resolveToken(agents), own.resolveModel(Modality.EMBEDDINGS, agents));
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

`AgentsSettings(String token, Map<Modality, String> models)` holds your block. A missing value counts as `global`. `String resolveToken(Optional<AgentService> service)` and `String resolveModel(Modality modality, Optional<AgentService> service)` answer with your own value, or with that of MCAgents for `global`, and are blank when neither has one.

## Rules

- `token()` is a secret that costs the owner money. Never log it, show it, store it or send it anywhere but to `url()`.
- Spend it only for work of the server. What a player asks for runs on their own key, through an agent.
- The calls return at once from memory and are safe on any thread. Make them again for each request and do not keep the answer: an operator can change the key on any server. Your own HTTP calls are not: make them off the game thread.

## Without the Plugin

Every `global` becomes blank. Turn the feature off and say so once in the log. A value the owner wrote into your own block still works.

## Verification

1. Without MCAgents and with `global`, the key and the model are blank and your plugin starts.
2. With MCAgents enabled, the model is the `agents.embeddings` of its settings.
3. Search the log for the key. It is not there.
