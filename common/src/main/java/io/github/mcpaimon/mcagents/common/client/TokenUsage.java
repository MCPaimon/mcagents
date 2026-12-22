package io.github.mcpaimon.mcagents.common.client;

/**
 * The tokens AI calls used.
 *
 * @param prompt     The tokens sent.
 * @param completion The tokens answered.
 * @param total      Both together, as the API counted them.
 */
public record TokenUsage(int prompt, int completion, int total) {

    /** No tokens. */
    public static final TokenUsage NONE = new TokenUsage(0, 0, 0);

    /**
     * Adds the tokens of another call.
     *
     * @param other The other call's tokens.
     * @return The sum.
     */
    public TokenUsage plus(TokenUsage other) {
        return new TokenUsage(this.prompt + other.prompt, this.completion + other.completion, this.total + other.total);
    }
}
