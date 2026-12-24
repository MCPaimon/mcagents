# Changelog — 8.1.0

**Released:** 2026-12-24

MCAgents supports Minecraft 26.4 and needs MCLibs 0.4.0.

## Changed

- MCAgents is built and tested against the Minecraft 26.4 API. The same jar still runs on 26.3. Folia
  has no 26.4 version yet.
- Every library is at its newest release, which removes versions with known vulnerabilities.
- MCLibs now downloads the database drivers for every plugin, so MCAgents no longer downloads its own.
- The documentation calls the central server by its new name, `MCEngine/server-axum`, and names the
  setting that holds its key, `MCCENTRAL_SERVER_API_KEY`. The plugin works with it as before.

## Upgrading

Update MCLibs to 0.4.0 or newer together with MCAgents, then restart. Data, commands, permissions and
config did not change.
