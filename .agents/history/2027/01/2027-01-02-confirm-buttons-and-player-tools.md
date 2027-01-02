---
name: Confirm Buttons and Player Tools
description: Clickable confirm commands, confirmation log, tools by category and global player lookups, version 10.4.0.
tags:
  - agents/history
date: 2027-01-02
---

# Confirm Buttons and Player Tools

- `ConfirmationMessage` has `[Run]` and commands that fill the chat line.
- `MCAgentsProvider#tools(category)`; tools are stored as registered, so a direct `execute` asks nobody.
- `ToolConfirmations` logs `tool.confirmation_requested`, `_confirmed`, `_denied` and `_expired`.
- `PlayerTools` are in the category `general`, which `ToolRegistry#withGeneral` adds to a request that names its tools.
- Needs MCLibs 0.16.0. Version 10.4.0.
