---
name: Server Key
description: One key and one model of the server for the console and every operator, in the database.
tags:
  - agents/history
date: 2026-12-26
related:
  - "[[0016-server-key-for-operators]]"
---

# Server Key

- `Spending`, `ServerAccess`, `ServerOperators` and `ServerSubcommand` are new. `ApiKeyResolver`, `ProviderSettings#serverKey` and the setting `agents.token` are gone.
- `ModelAccess` can read its key again after a refusal.
- The console can choose its agent mode (`AccountStore#hasMode`).
- MCLibs 0.12.0.
