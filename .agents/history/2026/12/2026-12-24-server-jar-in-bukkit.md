---
name: Server Jar in bukkit
description: platforms/engine deleted, and bukkit builds the server jar.
tags:
  - agents/history
date: 2026-12-24
---

# Server Jar in bukkit

- `platforms/engine` is deleted. Its resources and tests are in `bukkit`, which builds the server jar. See [[0009-server-jar-in-bukkit]].
- `io.github.mcengine.build-logic` 0.4.1 to 0.5.0. The server jar is `build/libs/{Plugin}-{version}.jar`.
- Checked: `./gradlew build` passes, and every file of the server jar is the same as before.
