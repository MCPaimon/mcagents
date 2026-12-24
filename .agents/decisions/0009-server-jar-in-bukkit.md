---
name: 0009 Server Jar in bukkit
description: The platforms/engine module is gone; bukkit holds plugin.yml and config.yml and builds the server jar.
tags:
  - agents/decision
date: 2026-12-24
status: accepted
---

# 0009 Server Jar in bukkit

## Context

`bukkit` holds the plugin for every server. `platforms/engine` had no Java: it held `plugin.yml` and `config.yml` and shaded the jar.

## Decision

- `bukkit/src/main/resources` holds the resources, and `bukkit` builds the server jar into the root `build/libs/`.
- `io.github.mcengine.build-logic` 0.5.0 does this for a build without a module named `engine`. It leaves `plugin.yml` out of the published `bukkit` library, so nobody can install that library as a plugin.

## Consequences

- The published `bukkit` library contains `config.yml`.
- What only the server jar needs goes into `bundledModules` in `bukkit/build.gradle`, not into `implementation`, which would reach the published library.
