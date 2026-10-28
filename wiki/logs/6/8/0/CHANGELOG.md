# Changelog — 6.8.0

**Released:** 2026-10-28

The AI tools that reach past the caller's own account are guarded by
permission nodes, and the largest classes are split into single-responsibility
files with no change to the public API.

## Added

- **Admin permission nodes** (#61), default `op`:
  `mcpaimon.mcagents.admin.model` for the `create_model` tool and
  `mcpaimon.mcagents.admin.token` for the token tools aimed at another account,
  under `mcpaimon.mcagents.admin` and the `mcpaimon.mcagents.*` wildcard. An
  operator passes without them; granting one opens the action to a
  non-operator. See [Commands and permissions](../../../../commands.md#admin-nodes).

## Changed

- The provider, OpenRouter client, workflow engine, central and MongoDB
  backends, and plugin bootstrap delegate to new internal classes (#62). Public
  classes, packages, method signatures, config keys, schemas, and messages are
  unchanged, so plugins built on MCAgents need no update.

## Fixed

- `:common:javadoc` no longer fails on a stale `@param` (#62).
