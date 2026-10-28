/**
 * The HTTP client that talks to OpenRouter.
 *
 * <p>Holds {@link io.github.mcpaimon.mcagents.common.client.MCAgentsAPIClient}, the
 * implementation of {@code MCAgentsProvider.IAIWorkflowClient} that speaks the
 * OpenAI compatible chat completions protocol OpenRouter exposes. It carries
 * each stage of the tool funnel — category selection, tool shortlisting, tool
 * calls, the continued chat, and the final summary — and uses prompt caching
 * where the model behind OpenRouter supports it.</p>
 *
 * <p>The client says only what each stage asks for. The package-private
 * {@code ChatRequests} shapes request bodies, {@code OpenRouterTransport} sends
 * them with retries and turns provider errors into actionable messages, and
 * {@code ChatResponses} reads usage, content, and tool calls back out.</p>
 *
 * <p><strong>Internal.</strong> The provider constructs and owns the client, so
 * nothing outside this module references it; the boundary is enforced by
 * {@code ArchitectureBoundaryTest}.</p>
 */
package io.github.mcpaimon.mcagents.common.client;
