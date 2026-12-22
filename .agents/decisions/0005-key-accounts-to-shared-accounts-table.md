---
name: 0005 Key Account Rows to the Shared Accounts Table
description: Every account-keyed MCAgents table references the shared accounts table created with the canonical statement of each SQL dialect.
tags:
  - agents/decision
date: 2026-11-14
status: accepted
related:
  - "[[2026-11-14-shared-accounts]]"
  - "[[test-suites]]"
---

# 0005 Key Account Rows to the Shared Accounts Table

## Context

MCMultiverse and MCRealm create a shared `accounts` table that account-keyed plugins on the same database point at. MCAgents keyed its rows by `(account_type, account_uuid)` without any registry.

## Decision

- Every SQL backend creates `accounts` from `common/src/main/resources/schema/accounts/{sqlite,mysql,postgresql}.sql`, read by `SharedAccounts`, byte for byte.
- `ai_accounts`, `ai_log`, `ai_account_active_session` and `ai_prompts` reference `accounts (account_type, account_uuid)`; `ON DELETE CASCADE` on keys, sessions and prompts, `RESTRICT` on logs.
- PostgreSQL connects with `stringtype=unspecified` so `String` identifiers bind to `UUID` columns.
- MongoDB upserts an `accounts` document; the central backend is untouched.
- Every `plugin.yml` soft depends on MCMultiverse and MCRealm. Released as 6.10.0.

## Consequences

- Do not edit the canonical statements: `SharedAccountsTest` pins their SHA-256.
- The account row is inserted if missing before every account-keyed write.
- Since 7.0.0 the statements and `SharedAccounts` come from MCLibs, which pins them ([[0007-shared-code-from-mclibs]]).

## Evidence

- Commit `d6a2da9` (`feat(database): key every account row to the shared accounts table`)
- [[2026-11-14-shared-accounts]]
