# Changelog: 9.0.1

**Released:** 2026-12-26

Tab works on `/agents` again.

## Fixed

- Tab offered only `ask`, `chat` and `version`. It now offers every subcommand you may use, and what comes after it: `token set`, `model set` and `add`, `provider list` and `add`, the agent modes and the registered models.

## Added

- `/agents token set` offers the names of the AI providers.

## Upgrading

Replace the jar and restart. Data, settings, commands and permissions did not change.
