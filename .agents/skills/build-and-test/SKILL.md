---
name: build-and-test
description: How to build every mcagents module, run the JUnit tests and find the universal plugin jar. Use it to verify any code change.
metadata:
  tags: agents/skill area/build
  related: "test-suites"
  updated: "2026-12-24"
---

# Build and Test

Builds every module with the Gradle wrapper, runs the tests and produces the universal `MCAgents` jar.

## When to Use

- After any change to Java sources, resources or Gradle files.

## Prerequisites

- JDK 25: the MCEngine convention plugin sets a Java 25 toolchain; `settings.gradle` applies the foojay resolver to download it.
- The Gradle wrapper (`gradlew`, Gradle 9.5.0 in `gradle/wrapper/gradle-wrapper.properties`).
- `GITHUB_ACTOR` and `GITHUB_TOKEN` with `read:packages`, for the MCLibs libraries ([[github-packages-credentials]]).

## Steps

1. Run the tests in `tools`, `common` and `bukkit`:
   ```bash
   ./gradlew test
   ```
2. Build every module and the jar:
   ```bash
   ./gradlew build
   ```

## Verification

- `./gradlew build` ends with `BUILD SUCCESSFUL` and `platforms/engine/build/libs/MCAgents-{version}.jar` exists.
- Record the result in Build and Test Health of [[project-status]].

## Troubleshooting

> [!failure] `ArchitectureBoundaryTest` fails
> `bukkit` names a `common` internal. Use a function of `MCAgentsProvider`, or add one ([[module-structure#^provider-facade]]).

## Related

- [[test-suites|Test Suites]]: what each test class covers.
