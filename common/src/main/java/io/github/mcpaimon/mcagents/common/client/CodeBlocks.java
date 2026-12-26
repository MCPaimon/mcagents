package io.github.mcpaimon.mcagents.common.client;

import java.util.regex.Pattern;

/** Takes code out of an answer. A model can be talked out of a rule in its prompt, but not out of this. */
public final class CodeBlocks {

    private static final Pattern FENCED = Pattern.compile("(```|~~~).*?(\\1|\\z)", Pattern.DOTALL);

    private CodeBlocks() {
    }

    /**
     * Removes every fenced code block, also one that never ends.
     *
     * @param answer The answer of the AI.
     * @return The answer with a note in the place of each block.
     */
    public static String remove(String answer) {
        return FENCED.matcher(answer).replaceAll("[code removed]");
    }
}
