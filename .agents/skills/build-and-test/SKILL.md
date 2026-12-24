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
- `GITHUB_ACTOR` and `GITHUB_TOKEN` with `read:packages`, for the MCLibs libraries on GitHub Packages. Export both yourself and never write their values into a file.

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
- Record the result and the date in the Build and Test Health table of `.agents/state/project-status.md`.

## Troubleshooting

> [!failure] `ArchitectureBoundaryTest` fails
> `bukkit` names a `common` internal. `bukkit` may use only `MCAgentsProvider` and what it gives to `MCAgentsProviderFactory`. Use a function of the provider, or add one.

> [!failure] `ProviderApiFileTest` fails
> `MCAgentsProvider` holds logic. Each function only calls one class in `common` and returns the answer. Move the rest into that class.

> [!failure] `401 Unauthorized` for `plugin-libs`
> `GITHUB_ACTOR` or `GITHUB_TOKEN` is not set, or the token has no `read:packages`.

## Related

- [[test-suites|Test Suites]]: what each test class covers.
