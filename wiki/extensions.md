# Extending MCAgents

MCAgents is designed to be extended by other plugins. An extension is an
ordinary server plugin: it runs on its own, picks MCAgents up at startup, and
registers its own AI tools, categories, and prompts through
`MCAgentsProvider`.

An extension never needs a route of its own on the central API server — it only
adds tools to this plugin, and the plugin's own backend stores everything.

## What an extension registers

| Through the provider | Adds |
|---|---|
| `provider.registerCategory(id, description)` | A tool category the workflow can select. |
| `provider.registerPrompt(id, prompt, tools)` | A reusable server prompt. |
| The `AITool` contract in the `tools` module | One AI tool, with its name, description, and JSON schema. |

Read [`TOOL_CREATOR.md`](../TOOL_CREATOR.md) for the tool contract and its
universal template, and [`TESTER_CREATOR.md`](../TESTER_CREATOR.md) for
registering the extension's regression tests in `tester.json`.

## Migration notes

> **As of 5.0.0 extensions must import `io.github.mcpaimon.mcagents.*`** and use
> the platform-free provider API — `setupAccount`, `fetchAccount`,
> `setActiveSession`, `registerModel`, `insertLog`, `sendPrompt`,
> `sendPromptWithTools`, `continueChat`, and `continueChatWithTools` no longer
> take a platform id.

> **As of 4.0.0 the MCExtension loader is gone.** The plugin no longer bundles
> `MCEngine/mcextension`, so it does not load extension jars itself and the
> `/mcaiextension` command no longer exists. An extension that was loaded that
> way needs to run as an ordinary plugin and register its tools through the
> provider.
