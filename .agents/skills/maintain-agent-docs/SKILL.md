---
name: maintain-agent-docs
description: How the mcagents agent docs (AGENTS.md and .agents/) are organized and how to keep them current. Use it at the start and end of every task that changes this repository.
metadata:
  tags: agents/skill area/agent-docs
  related: "project-status history-index decisions-index"
  updated: "2026-12-24"
---

# Maintain Agent Docs

Keeps `AGENTS.md` and `.agents/**` accurate after every change to this repository.

## When to Use

- At the start of a task (read) and at the end of every task that changed the repository (write).

## Audience and Scope

- `AGENTS.md` and everything under `.agents/` are written for AI agents. Human documentation lives in `README.md`, `wiki/` and `TOOL_CREATOR.md`; reference it by path, never copy it here.
- There are two kinds of skills. `.agents/skills/` is for people who change this repository. `skills/mcagents-{verb}-{noun}/SKILL.md` at the root is for developers of other plugins. The website publishes every file there, so only the public contract goes in: no internal class, path or plan.
- Every skill stands alone and does one job. A reader follows it with nothing but that file, so the facts it needs are in it. Links are only an optional "Related".
- These docs describe only this repository. Other repositories and plugins (MCAgentsChat, MCMultiverse, MCRealm, the MCEngine convention plugin and actions) are named only at the contract level, without links into them.
- `.agents/plans/` holds local, untracked plans and is ignored by `.gitignore`.

## Folder Map

| Folder | Holds |
|---|---|
| `.agents/architecture/` | Module structure, boundaries, provider scope. |
| `.agents/build/` | `gradle.properties` identity and GitHub Packages credentials. |
| `.agents/ci/` | The Publish and Release workflows. |
| `.agents/conventions/` | Java code style. |
| `.agents/platforms/` | Server threading facts. |
| `.agents/security/` | How stored API keys are protected. |
| `.agents/testing/` | Test classes and what they cover. |
| `.agents/wiki/` | Map of the human `wiki/` pages. |
| `.agents/skills/{skill-name}/SKILL.md` | Procedures, one folder per skill. |
| `skills/` (root) | The published skills for users of the plugin. |
| `.agents/state/` | `project-status.md`, `open-work.md`, `known-issues.md` (present tense only). |
| `.agents/history/{YYYY}/{MM}/` | One `{YYYY-MM-DD}-{slug}.md` per completed change set, plus `history-index.md`. Append-only. |
| `.agents/decisions/` | `{NNNN}-{slug}.md` records plus `decisions-index.md`. |

## Naming and Links

- File names are lowercase kebab-case and unique across all of `.agents/`, except `SKILL.md`.
- Inside `.agents/`, link with wikilinks by file name: `[[module-structure]]`, `[[module-structure#^provider-facade]]`. Escape the alias pipe inside tables.
- `AGENTS.md` uses relative Markdown links only, such as `.agents/build/gradle-properties.md`.
- Source files are referenced by repository-relative path in inline code, never by wikilink.

## Frontmatter

- Every file starts on line 1 with YAML frontmatter: `name` (Title Case title) and `description` first, then optional `tags`, `aliases`, `related` (quoted wikilinks), `updated`, `date`, `status`, `source-paths`.
- Exactly one type tag: `agents/entry`, `agents/overview`, `agents/domain`, `agents/skill`, `agents/state`, `agents/history` or `agents/decision`.

## Steps

1. Read `AGENTS.md`, [[project-status]], [[open-work]] and [[known-issues]].
2. Find the docs and skills for the paths you will touch by searching `source-paths` in `.agents/`.
3. While working, update the owning doc as soon as a change makes it inaccurate: module or boundary changes in [[module-structure]], new tests in [[test-suites]], a changed function of `MCAgentsProvider`, `AgentService` or an event in the `skills/` file that shows it (in the same commit), commands in the owning skill, new wiki pages in [[wiki-pages]], new or moved `.agents/` files in `AGENTS.md`.
4. Record a significant technical choice as the next `{NNNN}-{slug}.md` in `.agents/decisions/` and add it to [[decisions-index]].
5. Update [[open-work]] and [[known-issues]]: add what remains, remove what is finished or fixed.
6. Write `.agents/history/{YYYY}/{MM}/{YYYY-MM-DD}-{slug}.md` for the change set and add it at the top of [[history-index]].
7. Update [[project-status]]: capabilities, Build and Test Health with the date, Versions and Environment, Last Change.
8. Set `updated` to today (`date +%F`) on every file you changed or re-verified.
9. From the repository root, check that these print nothing:
   ```bash
   find .agents -name '*.md' -not -name SKILL.md -exec basename {} \; | sort | uniq -d
   for f in AGENTS.md $(find .agents skills -name '*.md' -not -path '.agents/plans/*'); do head -n1 "$f" | grep -qx -- '---' || echo "$f"; done
   ```
   Compile the Java of a `skills/` file you changed, in a folder outside the repository. Then confirm every wikilink target matches an existing file name and every link in `AGENTS.md` resolves.

## Verification

- The checks in step 9 print nothing, and the new history entry is linked from [[history-index]] and [[project-status]].
