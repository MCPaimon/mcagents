---
name: 2026-11-14 Shared Accounts
description: Task record for keying every MCAgents account row to the shared accounts table and soft depending on MCMultiverse and MCRealm, released as 6.10.0.
tags:
  - agents/history
  - area/database
date: 2026-11-14
related:
  - "[[0005-key-accounts-to-shared-accounts-table]]"
---

# 2026-11-14 Shared Accounts

**Status:** done

*Opened on project version 6.9.0; closed on 6.10.0.*

## Goal

MCMultiverse and MCRealm create a shared `accounts` table that every account-keyed plugin
on the same database can point at. MCAgents keys its keys, sessions, logs and prompts by
`(account_type, account_uuid)` without any registry of accounts, so every one of those rows
gains a foreign key to `accounts`, and MCAgents loads after MCMultiverse and MCRealm when
they are installed.

## Objective

* Every SQL backend creates `accounts` with the canonical statement for its dialect, byte
  for byte, and a unit test pins each statement's SHA-256.
* `ai_accounts`, `ai_log`, `ai_account_active_session` and `ai_prompts` reference
  `accounts (account_type, account_uuid)`, with the shared column types: `TEXT` on SQLite,
  `VARCHAR(50)`/`VARCHAR(36)` on MySQL, `VARCHAR(50)`/`UUID` on PostgreSQL. The old
  `VARCHAR(100)` account type is gone.
* The account row is inserted if missing before every account-keyed write.
* The MongoDB backend upserts the account into an `accounts` collection.
* The central backend is untouched: the server owns its schema.
* Every `plugin.yml` soft depends on MCMultiverse and MCRealm, keeping its entries.
* No migration and no legacy table: nothing is in production yet. No `account_property`.

## Decisions taken while the owner was away

| Question | Choice |
|---|---|
| Where the canonical DDL lives | `common/src/main/resources/schema/accounts/{sqlite,mysql,postgresql}.sql`, copied byte for byte, read by `SharedAccounts`. |
| PostgreSQL `UUID` binding | The JDBC URL sets `stringtype=unspecified`, so the `String` account identifiers of the published API bind to the `UUID` columns without changing a query or a signature. |
| MongoDB account document | Same shape as MCEconomy's: `_id` `{type}_{uuid}`, `account_type`, `account_uuid`, and ISO-8601 `created_at` and `updated_at`, inserted only when missing, so plugins sharing a database read each other's documents. |
| `ON DELETE` of the new foreign keys | `CASCADE` on keys, sessions and prompts; `RESTRICT` on logs, matching the existing log rule. |
| Version | `6.10.0`: the schema changes, the public API does not. |

## Tasks

| # | Title | Branch | PR |
|---|---|---|---|
| 1 | Record the plan | `plan/shared-accounts` | #70 |
| 2 | Adopt the shared accounts table | `feat/shared-accounts` | #71 |
| 3 | Soft depend on MCMultiverse and MCRealm | `chore/softdepend-universe` | #72 |
| 4 | Release 6.10.0 | `release/6.10.0` | #73 |

## Progress

### Task 1 — plan/shared-accounts

Record opened. Nothing built yet.

### Task 2 — feat/shared-accounts

* `common.database.SharedAccounts` reads the canonical statement of each dialect from
  `common/src/main/resources/schema/accounts/` and inserts an account unless it exists.
* SQLite, MySQL and PostgreSQL create `accounts` first; `ai_accounts`, `ai_log`,
  `ai_account_active_session` and `ai_prompts` reference it with the shared column types;
  the four account-keyed writes call `ensure` on the same connection. PostgreSQL connects
  with `stringtype=unspecified`.
* MongoDB inserts the account document into `accounts` before the same four writes.
* Tests: `SharedAccountsTest` (SHA-256 pins) and `SQLiteSharedAccountsTest` (tables,
  foreign keys, writes, second start). HikariCP and sqlite-jdbc joined the test classpath.
* Docs: the Tables section of `wiki/configuration.md`.

### Task 3 — chore/softdepend-universe

All four `plugin.yml` declare `softdepend: [MCMultiverse, MCRealm]`; none had a
`softdepend` before.

### Task 4 — release/6.10.0

`project-version` 6.10.0, `wiki/logs/6/10/0/CHANGELOG.md`, the missing 6.8.1 and 6.9.0 rows
and the 6.10.0 row in the wiki release log table, record closed.
