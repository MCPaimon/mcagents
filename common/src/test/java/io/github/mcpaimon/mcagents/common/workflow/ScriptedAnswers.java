package io.github.mcpaimon.mcagents.common.workflow;

import io.github.mcpaimon.mcagents.common.client.ModelReply;
import io.github.mcpaimon.mcagents.common.client.TokenUsage;

import java.util.concurrent.CompletableFuture;

/** Replies of a client that asks no AI: a decision costs one token, an answer two. */
final class ScriptedAnswers {

    private ScriptedAnswers() {
    }

    static <T> CompletableFuture<ModelReply<T>> decision(T data) {
        return CompletableFuture.completedFuture(new ModelReply<>(data, new TokenUsage(1, 0, 1)));
    }

    static CompletableFuture<ModelReply<String>> answer(String text) {
        return CompletableFuture.completedFuture(new ModelReply<>(text, new TokenUsage(1, 1, 2)));
    }
}
