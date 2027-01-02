# Changelog: 10.5.0

**Released:** 2027-01-02

## Added

- The AI can read, change and delete a saved prompt: `read_prompt`, `edit_prompt` and `delete_prompt`. Each has its own permission, and a change asks for a confirmation.
- The AI can delete a model: `delete_model`, for operators. `/agents model remove <model>` does it by hand.
- `updatePrompt`, `deletePrompt`, `promptIds` and `removeModel` in `MCAgentsProvider` for other plugins.
- The audit log says which prompt or model was changed or deleted.

A model stays while a saved conversation names it. One that the settings name comes back at the next start.

With `database.type: central`, these need server-axum 1.16.0.

## Upgrading

Stop the server, replace the jar and start it.
