---
name: 2026-12-04 Rebuild the Agent Docs to the Agent Docs Rules
description: Reorganized AGENTS.md and .agents/ into domain folders, skills, state, decisions and history with the required frontmatter and wikilinks.
tags:
  - agents/history
  - area/agent-docs
date: 2026-12-04
related:
  - "[Maintain Agent Docs](../../../skills/maintain-agent-docs/SKILL.md)"
---

# 2026-12-04 Rebuild the Agent Docs to the Agent Docs Rules

## Summary

The agent docs were rebuilt so every file has one responsibility, a unique file name, the required frontmatter and wikilinks. Index routers were replaced by `AGENTS.md`, task records became history entries, and state, decisions and a maintenance skill were added. No code, build file or version changed.

## Changes

- `.gitignore`: ignore `.agents/plans/`.
- `AGENTS.md`: rewritten as the entry index with relative links.
- `.gitignore`: re-include `.agents/**/build/` so the `**/build/` rule does not hide agent docs.

## Verification

- Duplicate file name, frontmatter, wikilink and `AGENTS.md` link checks from [Maintain Agent Docs](../../../skills/maintain-agent-docs/SKILL.md): pass.
- `./gradlew build`: not run (JDK 25 toolchain not available in the docs environment).

## Agent Docs Updated

Moved (and updated):

- `.agents/architecture/structure.md` to [[module-structure]]
- `.agents/gradle/properties.md` to [[gradle-properties]]
- `.agents/credentials/github.md` to [[github-packages-credentials]]
- `.agents/rule/style.md` to [[java-code-style]]
- `.agents/platforms/{spigotmc,papermc,foliamc}/concurrency.md` to [[spigotmc-concurrency]], [[papermc-concurrency]], [[foliamc-concurrency]]
- `.agents/wiki/context/repository-map.md` to [[wiki-pages]] (layout moved to `AGENTS.md`, commands to [Build and Test](../../../skills/build-and-test/SKILL.md), tests to [[test-suites]])
- `.agents/memory/tasks/plugin-refactor.md` to [[2026-10-28-plugin-refactor]]
- `.agents/memory/tasks/gradle-plugin-adoption.md` to [[2026-11-08-gradle-plugin-adoption]]
- `.agents/memory/tasks/tool-permissions.md` to [[2026-11-12-tool-permissions]]
- `.agents/memory/tasks/shared-accounts.md` to [[2026-11-14-shared-accounts]]

Updated:

- `AGENTS.md`, [[provider-scope]], [Bukkit Shared Core Skill](../../../skills/shared-core/SKILL.md), [SpigotMC Module Skill](../../../skills/spigotmc-module/SKILL.md), [PaperMC Module Skill](../../../skills/papermc-module/SKILL.md), [FoliaMC Module Skill](../../../skills/foliamc-module/SKILL.md)

Created:

- [[test-suites]], [[release-workflows]], [Build and Test](../../../skills/build-and-test/SKILL.md), [Prepare a Release](../../../skills/prepare-release/SKILL.md), [Maintain Agent Docs](../../../skills/maintain-agent-docs/SKILL.md)
- [[project-status]], [[open-work]], [[known-issues]]
- [[decisions-index]], [[0001-openrouter-only-ai-platform]], [[0002-adopt-mcengine-convention-plugin]], [[0003-gate-admin-actions-by-op-or-node]], [[0004-default-true-for-undeclared-tool-nodes]], [[0005-key-accounts-to-shared-accounts-table]], [[0006-provider-facade-boundary]]
- [[history-index]], this entry

Removed:

- `.agents/README.md`, `.agents/index/root-index.md`, `.agents/index/knowledge-index.md`, `.agents/index/memory-index.md`, `.agents/index/skills-index.md` (replaced by `AGENTS.md`)

