# Changelog: 10.1.2

**Released:** 2026-12-28

Players are told only about the commands they may use.

## Fixed

- The server no longer prints the operator commands of MCAgents to every player: the usage line of `/agents` only points to `/agents help`, which lists what the reader may use.
- `/agents model` and `/agents provider` name `add` only to someone who may use it.
- The message about a refused API key no longer names `/agents server token set`, which only operators can use.

## Upgrading

Stop the server, replace the jar and start it. Permissions you set stay as they are. Update MCLibs to 0.13.1 too, which answers `help` for commands that have no help of their own.
