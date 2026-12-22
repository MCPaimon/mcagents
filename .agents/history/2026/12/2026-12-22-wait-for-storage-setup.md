---
name: 2026-12-22 Wait For Storage Setup
description: Makes closing a storage backend wait for its table or index creation; found when the 7.0.0 publish run failed on it.
tags:
  - agents/history
  - area/storage
date: 2026-12-22
---

# 2026-12-22 Wait For Storage Setup

**Status:** done

## What Changed

- `JdbcAgentDatabase.close()` and `MongoAgentDatabase.close()` wait until the setup started by the constructor has ended, whether it succeeded or not, and close after it.
- `SQLiteSharedAccountsTest.closingRightAfterOpeningWaitsForTheTables` opens and closes a new file 20 times and checks that the last table exists. 10 of the 20 runs failed on the old code.

## Why

`MCAgentsServiceTest` closed the provider while the tables were still being created, so SQLite wrote into the temporary folder that JUnit was deleting. The Publish run of 7.0.0 failed on it before anything was published or tagged. The changelog of 7.0.0 therefore includes this fix.

## Verification

- `./gradlew test` passes with 100 tests, counting each repetition.
