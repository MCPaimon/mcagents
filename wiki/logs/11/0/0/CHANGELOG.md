# Changelog: 11.0.0

**Released:** 2027-01-02

## Added

- **Your own model.** Every player chooses any text model with `/agents model set <model>` or through the AI. An operator does not have to add it first.
- **Check of the model.** A model that does not exist, or makes pictures, videos or sound, is refused, and your earlier choice stays. A model of another provider than OpenRouter answers one short message on your key first.
- The AI tool `find_player` tells when a player joined first and was last here.

## Changed

- `find_player` is for operators: `mcpaimon.mcagents.tool.find_player` is `op` by default.
- The setting `modalities` is now `suggested_models`, a list of models to suggest.
- For plugins: `selectModel` checks the model and answers with the name it stored.

## Removed

- `/agents model add` and `/agents model remove`, the AI tools `create_model` and `delete_model`, `CreateModelEvent`, `removeModel` and the permission `mcpaimon.mcagents.admin.model`. Nobody needs them any more.

Without a choice, a player runs on `openrouter/free` as before. See [Your model](../../../../commands.md#your-model).

## Upgrading

Stop the server, replace the jar and start it.
