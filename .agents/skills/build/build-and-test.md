---
name: Build and Test
description: How to build every mcagents module, run the JUnit tests and export the universal plugin jar. Use it to verify any code change.
tags:
  - agents/skill
  - area/build
related:
  - "[[test-suites]]"
  - "[[github-packages-credentials]]"
updated: 2026-12-04
---

# Build and Test

Builds every module with the Gradle wrapper, runs the tests and produces the universal `MCAgents` jar.

## When to Use

- After any change to Java sources, resources or Gradle files.

## Prerequisites

- JDK 25: the MCEngine convention plugin sets a Java 25 toolchain (comment in `build.gradle`); `settings.gradle` applies the foojay resolver to download it.
- `GITHUB_ACTOR` and `GITHUB_TOKEN` exported, so `settings.gradle` can resolve `io.github.mcengine.build-logic` ([[github-packages-credentials]]).
- The Gradle wrapper (`gradlew`, Gradle 9.5.0 in `gradle/wrapper/gradle-wrapper.properties`).

## Steps

1. Run the tests in `tools`, `common` and `bukkit`:
   ```bash
   ./gradlew test
   ```
2. Build every module. The engine build finishes with `exportJar`:
   ```bash
   ./gradlew build
   ```
3. To export only the universal jar:
   ```bash
   ./gradlew :platforms:engine:exportJar
   ```
   It copies the `MCAgents` jar to the root `build/` directory, and to `ENGINE_PLUGIN_JAR_PATH` when that variable names a directory.

## Verification

- `./gradlew build` ends with `BUILD SUCCESSFUL` and the `MCAgents` jar is in the root `build/` directory.
- Record the result in Build and Test Health of [[project-status]].

## Troubleshooting

> [!failure] `ArchitectureBoundaryTest` fails
> `bukkit` or a platform module names a `common` internal. Route the call through `MCAgentsProvider` ([[module-structure#^provider-facade]]).

> [!failure] The convention plugin cannot be resolved
> `GITHUB_ACTOR` or `GITHUB_TOKEN` is not exported.

## Related

- [[test-suites|Test Suites]]: what each test class covers.
