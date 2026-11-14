# Agents Central Index

This is the routing hub for AI agent instructions. Always read this file first to locate the context of a new session.

## File Index
- `.agents/architecture/structure.md`: Module structure and submodule rules for this repository.
- `.agents/credentials/github.md`: Credentials and security environment variables.
- `.agents/git/commits.md`: Conventional commits specification.
- `.agents/git/workflow.md`: Git branching and PR workflow.
- `.agents/gradle/properties.md`: gradle.properties standard variables.
- `.agents/gradle/versioning.md`: Versioning and release scheme.
- `.agents/platforms/spigotmc/concurrency.md`: spigotmc specific concurrency and thread-safety rules.
- `.agents/platforms/papermc/concurrency.md`: papermc specific concurrency and thread-safety rules.
- `.agents/platforms/foliamc/concurrency.md`: foliamc specific concurrency and thread-safety rules.
- `.agents/rule/core.md`: Core directives.
- `.agents/rule/style.md`: General code style guidelines.

## Memory
- `.agents/memory/tasks/plugin-refactor.md`: Task record of the 6.8.0 command-permission audit and single-responsibility refactor.
- `.agents/memory/tasks/gradle-plugin-adoption.md`: Record of moving the root build onto the shared `io.github.mcengine.build-logic` convention plugin; closes with release 6.8.1.
- `.agents/memory/tasks/tool-permissions.md`: Record of giving every AI tool a permission node and filtering a player's tools by it; closes with release 6.9.0.
- `.agents/memory/tasks/shared-accounts.md`: Record of keying every account row to the shared `accounts` table and soft depending on MCMultiverse and MCRealm; closes with release 6.10.0.
