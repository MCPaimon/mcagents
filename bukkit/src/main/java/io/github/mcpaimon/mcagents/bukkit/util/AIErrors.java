package io.github.mcpaimon.mcagents.bukkit.util;

import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/**
 * Helpers for turning asynchronous failures into clean, player friendly text.
 */
public final class AIErrors {

    /**
     * Prevents instantiation: this class is a holder of static error helpers.
     */
    private AIErrors() {
    }

    /**
     * Returns the message of the deepest cause of a throwable, skipping the
     * {@link CompletionException}/{@link ExecutionException} wrappers that the
     * {@code CompletableFuture} pipeline adds. Without this the AI workflow
     * surfaces noise such as "java.lang.RuntimeException:" in front of the real
     * message.
     *
     * @param throwable The failure captured by an {@code exceptionally} stage.
     * @return A concise, human readable message describing the root cause.
     */
    public static String rootMessage(Throwable throwable) {
        Throwable cause = throwable;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException)
                && cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String message = cause.getMessage();
        return (message == null || message.isBlank()) ? cause.getClass().getSimpleName() : message;
    }
}
