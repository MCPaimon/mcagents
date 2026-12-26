---
name: 0015 No Files, and a Disk Function for Every Plugin
description: MCAgents keeps everything in the database and offers every plugin a function that opens only its own folder.
tags:
  - agents/decision
date: 2026-12-26
status: accepted
related:
  - "[[0013-settings-and-ask-from-mclibs]]"
---

# 0015 No Files, and a Disk Function for Every Plugin

## Context

The owner wants plugins to work with memory and the database only, and files to be reached through one function of MCAgents that any plugin may use for its own folder.

## Decision

- `prompts.json`, `categories.json` and `modalities/` are blocks of the settings. Script tools moved to MCAgentsChat. No old file is read.
- `PluginDiskAccess` implements `DiskAccess` of MCLibs and is registered with the services manager. It finds the plugin by the class that calls `open()`, so no plugin opens another folder.
- The AI gets the file tools of MCLibs only for operators and holders of `{permission}.files`.

## Consequences

- MCAgents touches the disk only for the SQLite file.
