# Changelog: 8.3.0

**Released:** 2026-12-24

MCAgents runs as soon as it is installed. Nothing has to be switched on.

## Changed

- The `enable` key is gone from `config.yml`. The plugin always runs.
- Data is kept in SQLite, a file in the folder of the plugin, unless `database.type` names another storage.

## Upgrading

Replace the jar and restart. An `enable` key in an old `config.yml` is ignored. **A server that had
`enable: false` now runs the plugin.** Remove the jar to keep it off.
