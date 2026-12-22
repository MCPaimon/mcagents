---
name: 0006 MCAgentsProvider as the Only Storage and AI Boundary
description: The bukkit and platform modules reach storage and the AI only through the MCAgentsProvider facade, enforced by a test.
tags:
  - agents/decision
status: superseded
superseded-by: "[[0007-shared-code-from-mclibs]]"
related:
  - "[[module-structure]]"
  - "[[test-suites]]"
---

# 0006 MCAgentsProvider as the Only Storage and AI Boundary

## Context

Other plugins and the Bukkit layer need one stable surface for storage and AI calls while `common` internals change.

## Decision

`MCAgentsProvider` is the whole public surface of `common`. `bukkit` and the platform modules may not name `IAIDatabase`, a backend, the workflow client or a `common.utils` internal. `ArchitectureBoundaryTest` enforces this.

## Consequences

- New responsibilities go into `common.utils` and the provider delegates to them ([[module-structure#^provider-facade]]).
- `MCAgentsProvider` stays long because its public overloads and Javadoc are the API other plugins compile against.

## Evidence

- `common/src/test/java/io/github/mcpaimon/mcagents/common/ArchitectureBoundaryTest.java`
- `wiki/architecture.md`
