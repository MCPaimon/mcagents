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
updated: 2026-12-26
---

# API Key Safety

## Key Concepts

- `AccountStore` is the only class that reads or writes a stored key, and `TokenCipher` encrypts it on the way in, with AES-256-GCM and the account type, UUID and platform id as additional data.
- `TokenSecret` picks the secret: the setting `token.secret`, or a random one it saves there when the setting is blank. MCLibs keeps it encrypted.
- A secret of 32 random bytes in Base64 is the key. Any other goes through PBKDF2-HMAC-SHA-256 with 600,000 rounds, once when the plugin starts. The salt is fixed, because servers that share a database share only the secret.
- `ApiKeys` knows what a key looks like: `isUsable` refuses one that no header can carry, `mask` hides keys in texts.
- `KeyQuestion` takes a key from a cancelled chat message, for the command and for the tools `set_token` and `change_token`. The AI only hears whether it was saved.
- The server's key for OpenRouter, `agents.token`, is a setting. MCLibs keeps it encrypted with `settings.key`.

## Rules and Invariants

- A key that cannot be encrypted fails the save. Never fall back to plain text.
- A stored value that cannot be decrypted counts as no key and is logged without its value.
- Never fall back to a secret that is in the source or in a shipped file.
- A tool answer goes to an AI service. No tool returns a key; `get_token` only reports whether one is set.
- Never take a key from a command line: the server logs it. `AccountStore#log` masks keys in every transcript.
- No tool has an argument for a key, and no event holds one.
- A key is sent only to the provider it was stored for. The address of a provider never changes, because the keys would go to the new one.
- Never write a key or the secret to the log, an exception message or an event reason.

## Related

- Human docs: `wiki/configuration.md` (Key encryption), `wiki/keys.md`.
