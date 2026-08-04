/**
 * The pieces {@code MCAgentsProvider} is built from.
 *
 * <p>The provider is a facade, and this is what sits behind it:
 * {@link io.github.mcpaimon.mcagents.common.utils.TokenCipher} encrypts stored
 * API tokens, {@link io.github.mcpaimon.mcagents.common.utils.AIWorkflowEngine}
 * runs the staged prompt and tool funnel that turns a prompt into an answer,
 * and {@link io.github.mcpaimon.mcagents.common.utils.ToolRegistry},
 * {@link io.github.mcpaimon.mcagents.common.utils.CategoryRegistry}, and
 * {@link io.github.mcpaimon.mcagents.common.utils.PromptRegistry} hold what has
 * been registered in memory.</p>
 *
 * <p>Each one owns a single responsibility that used to be inlined into the
 * provider, so the facade now resolves who is asking and delegates the work.</p>
 *
 * <p><strong>Internal.</strong> These types are public only because the
 * provider lives in the parent package; they are not API. No module outside
 * {@code common} may name this package, and
 * {@code ArchitectureBoundaryTest} fails the build if one does — the same rule
 * that keeps the storage backends and the workflow client out of reach.</p>
 */
package io.github.mcpaimon.mcagents.common.utils;
