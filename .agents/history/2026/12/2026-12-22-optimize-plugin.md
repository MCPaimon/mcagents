---
name: 2026-12-22 Optimize Plugin
description: Task record for building MCAgents from one platform module, moving its shared code to MCLibs and fixing how API keys are kept; closes with release 7.0.0.
tags:
  - agents/history
  - area/build
date: 2026-12-22
---

# 2026-12-22 Optimize Plugin

**Status:** in progress

*Opened on project version 6.10.0.*

## Goal

Less code to maintain with the same behaviour. The build comes from the convention plugin, one platform module is left, code that other MCEngine family plugins also carry comes from the MCLibs plugin, and every other plugin reaches the AI through the `AgentService` contract of MCLibs. API keys are never shown to an AI and never stored in plain text.

## Tasks

| # | Title | Branch | Scope |
|---|---|---|---|
| 1 | Build with the convention plugin only | `build/convention-plugin` | Gradle files, `platforms/`, build docs |
| 2 | Use MCLibs and give every class one responsibility | `refactor/single-responsibility` | All modules, `AgentService` implementation |
| 3 | Keep keys safe | `fix/key-safety` | Token cipher, token tools, `token.secret`, JDBC connections |
| 4 | Release 7.0.0 | `release/7.0.0` | Version, changelog, `wiki/`, agent docs |

## Progress
