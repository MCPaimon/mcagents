---
name: 0008 MCAgentsProvider as the One API File
description: MCAgentsProvider implements AgentService and declares every other API function, each of which hands over to one class that does the work.
tags:
  - agents/decision
date: 2026-12-24
status: accepted
related:
  - "[[0007-shared-code-from-mclibs]]"
  - "[[module-structure]]"
  - "[[provider-scope]]"
---

# 0008 MCAgentsProvider as the One API File

## Context

The API was split. `MCAgentsService` answered other plugins, and the command and the built-in tools worked on parts that `MCAgentsProvider` handed out. The rules of a prompt or of a question to the central server were in the tools, so another plugin could not use them. The owner wants every plugin to have one class that holds its whole API.

## Decision

- `MCAgentsProvider` implements the MCLibs `AgentService` and declares every function the plugin offers. It is the only place where they are documented.
- A function checks at most one condition, calls one part and returns the answer. The parts are never handed out.
- `MCAgentsProviderFactory` connects the parts.
- The command, the built-in tools and other plugins call the provider. It is registered with the services manager as `AgentService` and as `MCAgentsProvider`.
- No function returns an API key an account stored.

## Consequences

- Plugins that use `AgentService` need no change.
- `MCAgentsService` and the getters of `MCAgentsProvider` are gone, which raises the major version.
- A new API function is a method in the provider and the logic behind it in a part. `ProviderApiFileTest` and `ArchitectureBoundaryTest` fail the build otherwise.

## Evidence

- `common/src/main/java/io/github/mcpaimon/mcagents/common/MCAgentsProvider.java`
- [[2026-12-24-provider-api]]
