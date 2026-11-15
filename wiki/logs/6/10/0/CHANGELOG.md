# Changelog — 6.10.0

**Released:** 2026-11-15

A minor release. Every account row is keyed to the shared `accounts` table that
MCMultiverse, MCRealm and the other account-keyed plugins create with the same statement,
and MCAgents loads after MCMultiverse and MCRealm when they are installed.

## Added

- The shared `accounts` table, created on every SQL backend with the canonical statement of
  its dialect, read from `schema/accounts/{dialect}.sql` by `SharedAccounts` (#71).
- `SharedAccountsTest`, pinning the SHA-256 of each dialect's statement, and
  `SQLiteSharedAccountsTest` (#71).
- `softdepend: [MCMultiverse, MCRealm]` in every `plugin.yml` (#72).

## Changed

- `ai_accounts`, `ai_log`, `ai_account_active_session` and `ai_prompts` reference
  `accounts (account_type, account_uuid)` (#71).
- The account columns use the shared types: `account_type` is `VARCHAR(50)` instead of
  `VARCHAR(100)` on MySQL and PostgreSQL, and `account_uuid` is `UUID` on PostgreSQL (#71).
- The account row is inserted if missing before every key, session, log or prompt write;
  MongoDB inserts it into the `accounts` collection (#71).
- The PostgreSQL connection sets `stringtype=unspecified` (#71).

## Upgrading

There is no migration: the plugin was not in production. The central backend is unchanged.
