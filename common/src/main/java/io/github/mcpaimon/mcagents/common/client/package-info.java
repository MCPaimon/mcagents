/**
 * The HTTP client that talks to AI platforms.
 *
 * <p>Holds {@link io.github.mcpaimon.mcagents.common.client.MCAgentsAPIClient}, the
 * implementation of {@code MCAgentsProvider.IAIWorkflowClient} that speaks the
 * OpenAI compatible chat completions protocol every supported platform
 * exposes. It carries each stage of the tool funnel — category selection, tool
 * shortlisting, tool calls, the continued chat, and the final summary — and
 * uses prompt caching where the platform supports it.</p>
 *
 * <p><strong>Internal.</strong> The provider constructs and owns the client, so
 * nothing outside this module references it; the boundary is enforced by
 * {@code ArchitectureBoundaryTest}.</p>
 */
package io.github.mcpaimon.mcagents.common.client;
