---
name: add-provider-function
description: How to add one function to MCAgentsProvider, the API file of mcagents, with the class that does the work, its test and its docs. Use it when another plugin, the /agents command or a built-in tool needs something the provider does not offer.
metadata:
  tags: agents/skill area/architecture
  related: "module-structure 0008-one-api-file"
  updated: "2026-12-26"
---

# Add a Provider Function

Adds one function to the API of the plugin. The provider only declares, documents and hands over; another class does the work.

## When to Use

- A caller needs data or an action that no function of `MCAgentsProvider` offers.
- Not for a function nobody calls yet.

## Prerequisites

- The provider is `common/src/main/java/io/github/mcpaimon/mcagents/common/MCAgentsProvider.java`. It implements `AgentService` of the MCLibs plugin. That interface lives in another repository, so a new function goes into the class, not into the interface.
- `api`, `tools` and `common` are pure Java. No `org.bukkit` type may appear in them.

## Which Class Does the Work

All are below `common/src/main/java/io/github/mcpaimon/mcagents/common/`.

| Concern | Class |
|---|---|
| Key, chosen model and log of an account | `account/AccountStore` |
| Whose key and model a caller uses | `account/Spending` |
| AI providers and models | `AiPlatforms` |
| Saved prompts | `prompt/SavedPrompts` |
| Tools and categories | `tool/ToolRegistry`, `tool/CategoryRegistry` |
| Requests to the AI | `workflow/AgentRunner` |
| The central server's agent | `central/GlobalQuestions` |
| What `DefaultSettings` says | `ProviderSettings` |

If none fits, write a new class with one responsibility, create it in `MCAgentsProviderFactory` and add it to the constructor of the provider with `Objects.requireNonNull`. Work that needs the server goes behind a small interface in `common` that a class in `bukkit` implements.

## Steps

1. Write the logic in the class that owns the concern. A new query is a method of `api/src/main/java/io/github/mcpaimon/mcagents/api/database/AgentDatabase.java`, implemented in `JdbcAgentDatabase`, `MongoAgentDatabase` and `CentralAgentDatabase`.
2. Add the function to the provider. Example, forgetting the model an account chose:

   ```java
   /**
    * Forgets the model an account chose, so the server default answers it.
    *
    * @param caller The account.
    * @return A future that completes once it is stored.
    */
   public CompletableFuture<Void> clearModel(ToolCaller caller) {
       return this.accounts.clearModel(caller);
   }
   ```

   - At most one check, then one call, then the return. No loop, stream, lambda, `then...` chain, cache, lock, log, SQL, HTTP or file access.
   - Return a `CompletableFuture` when storage or the network is involved. Nothing may block.
   - Use types of MCLibs or the JDK in the signature. Never return a part such as `AccountStore`, and never a key an account stored.
   - The Javadoc says what the function does, each parameter, what the future holds and when it fails. The Javadoc of the class covers threads and invalid callers.
3. Call it from the command or tool in `bukkit` that needs it. `bukkit` never names the classes in the table above, except `ToolRegistry`, `CategoryRegistry` and `ProviderSettings`, which it creates.
4. Test it in `bukkit/src/test/java/io/github/mcpaimon/mcagents/bukkit/MCAgentsProviderTest.java`, which runs the whole provider on a temporary SQLite file and a local stand-in for OpenRouter. A new query also gets a test in `common/src/test/java/io/github/mcpaimon/mcagents/common/database/DatabaseContractTest.java`.
5. Update the docs in the same commit:
   - the skill in `skills/` whose job uses the function, or a new `skills/mcagents-{verb}-{noun}/SKILL.md` for a new job. These files are published on the website and must work without this repository, so they hold the exact signature and a class that compiles.
   - the table of functions in `wiki/architecture.md`.
6. Build with JDK 25. The build needs `GITHUB_ACTOR` and `GITHUB_TOKEN` with `read:packages` in the environment:

   ```bash
   ./gradlew build
   ```

## Verification

- The build passes. `ProviderApiFileTest` fails when the provider holds logic, and `ArchitectureBoundaryTest` when `bukkit` names a class behind it.
- `grep -rn "{functionName}" skills wiki` finds the new function.
