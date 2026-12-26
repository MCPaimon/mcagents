package io.github.mcpaimon.mcagents.api.database;

/**
 * An AI provider: a service that answers chat completions calls.
 *
 * @param id   The number its models and keys are stored under.
 * @param name The name people type.
 * @param url  The base address of its API, without a trailing slash.
 */
public record AiPlatform(int id, String name, String url) {

    /** The provider that is always there, and that a model without a provider name belongs to. */
    public static final String OPENROUTER = "openrouter";

    /** {@return whether this is OpenRouter} */
    public boolean isOpenRouter() {
        return OPENROUTER.equals(this.name);
    }
}
