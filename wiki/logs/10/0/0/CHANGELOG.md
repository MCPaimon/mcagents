# Changelog: 10.0.0

**Released:** 2026-12-26

You choose how many agents work for you, normal players talk to the AI behind a guard, and MCAgents keeps no files.

## Added

- `/agents slave set <0-10|unlimit>`: how many slaves your master may use at once. With 0, the default, the master does the work itself. With 1 or more it only gives work to slaves, and uses only as many as the task needs.
- `/agents set unlimit`: any number of slaves. You are warned, because a big task can use up all your tokens.
- `/agents iterations set <1-100|unlimit>`: how many rounds an agent may take for one message, 5 by default.
- Every slave has a scope of its own. What it finds outside the scope goes to the master, which decides who works on it.
- You can write to the AI while it works, in a plugin that supports it.
- A guard for normal players: the AI writes no code for them and helps nobody to harm the server. Operators, players with `mcpaimon.mcagents.unguarded` and the console have none.
- The AI can read and change text files in `plugins/MCAgents/` for operators and players with `mcpaimon.mcagents.command.files`.
- For developers: `DiskAccess`, which opens the folder of the plugin that asks and nothing else.

## Changed

- Prompts, tool categories and the models to choose from are in the settings, in the database.
- An agent that repeats the same calls is stopped.
- `worker_timeout` is now `slave_timeout`, and `max_workflow_iterations` takes `unlimit` instead of `infinite`.

## Removed

- The files `prompts.json`, `categories.json` and the folder `modalities`. They are no longer read.
- Tools written as scripts. They are in MCAgentsChat 0.15.0.

## Upgrading

- MCLibs 0.11.0 or newer is needed. With the central server, version 1.3.0 or newer.
- Write your own prompts and models again with `/mclibs settings set MCAgents`, or ask the AI.
