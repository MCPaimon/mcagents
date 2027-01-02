---
name: Answers in Plain Words
description: Release 10.4.2, a player reads words and never JSON, a schema or a tool name.
tags:
  - agents/history
date: 2027-01-02
---

# Answers in Plain Words

- The confirmation showed the tool name and each argument as JSON. It shows the first sentence of the tool's description and each value as words (`JsonWords`).
- Some models write a tool call or a schema as text. `WrittenCalls` reads such a call of an offered tool and runs it as any other; a schema is no call.
- `PlainAnswer` takes calls and schemas out of an answer to a player and writes other JSON as lines. Answers to the server are not changed.
- The prompts forbid JSON, schemas and tool names.
