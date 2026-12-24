---
name: Run by Default
description: The enable key is gone, and the plugin runs as soon as it is installed.
tags:
  - agents/history
date: 2026-12-24
---

# Run by Default

- The `enable` key is gone from `config.yml`, with its check: the plugin runs as soon as it is installed.
- SQLite stays the default storage, so the first start needs no setup.
- Checked: `./gradlew build` passes.
