# Changelog: 10.4.2

**Released:** 2027-01-02

The AI sometimes showed a player JSON, such as the schema of a tool, when they asked it to create or delete something.

## Fixed

- Answers to players never hold JSON, a schema or a tool call. Values are written as lines, such as `Display name: Zombie Slayer`.
- A change that the AI wrote as text instead of doing it is now done, with the same permission and confirmation.
- The message that asks you to confirm says what will be done and lists the values in plain words.

## Upgrading

Stop the server, replace the jar and start it.
