---
name: Prompt and Model Tools
description: Release 10.5.0, the AI reads, changes and deletes saved prompts and deletes models.
tags:
  - agents/history
date: 2027-01-02
---

# Prompt and Model Tools

- `AgentDatabase` has `updatePrompt`, `deletePrompt` and `removeModel` in every backend. The central server needs MCEngine/server-axum 1.16.0 for them.
- `PromptEntryTools` holds `read_prompt`, `edit_prompt` and `delete_prompt`, `DeleteModelTool` holds `delete_model`. Changes ask for a confirmation.
- A model that saved conversations name stays, because those rows refer to it.
- `/agents model remove <model>` does the same by hand, with its own permission.
