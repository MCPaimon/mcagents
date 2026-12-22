package io.github.mcpaimon.mcagents.common.client;

/**
 * What the AI decided or wrote, and what it cost.
 *
 * @param data  The names, tool calls or text.
 * @param usage The tokens the call used.
 * @param <T>   The type of the data.
 */
public record ModelReply<T>(T data, TokenUsage usage) {
}
