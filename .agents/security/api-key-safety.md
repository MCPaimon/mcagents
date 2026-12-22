---
name: API Key Safety
description: How MCAgents encrypts stored API keys, where the secret comes from, and what must never show a key.
tags:
  - agents/domain
  - area/security
related:
  - "[[provider-scope]]"
  - "[[module-structure]]"
source-paths:
  - common/src/main/java/io/github/mcpaimon/mcagents/common/account/
  - bukkit/src/main/java/io/github/mcpaimon/mcagents/bukkit/config/TokenSecret.java
  - bukkit/src/main/java/io/github/mcpaimon/mcagents/bukkit/tools/
updated: 2026-12-22
---

# API Key Safety

## Key Concepts

- `AccountStore` is the only class that reads or writes a stored key, and `TokenCipher` encrypts it on the way in.
- `TokenSecret` picks the secret: `token.secret` from `config.yml`, or a random one kept in `secret.key` in the plugin folder when the setting is blank or the old public default `secretkey`.
- The server's key, `agents.token`, stays in `config.yml` and never reaches the database.

## Rules and Invariants

- A key that cannot be encrypted fails the save. Never fall back to plain text.
- A stored value that cannot be decrypted counts as no key and is logged without its value.
- Never fall back to a secret that is in the source or in a shipped file.
- A tool answer goes to an AI service. No tool returns a key; `get_token` only reports whether one is set.
- Never write a key or the secret to the log, an exception message or an event reason.

## Related

- Human docs: `wiki/configuration.md` (Key encryption), `wiki/keys.md`.
