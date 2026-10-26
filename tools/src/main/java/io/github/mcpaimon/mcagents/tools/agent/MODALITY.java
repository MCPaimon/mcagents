package io.github.mcpaimon.mcagents.tools.agent;

import java.util.Locale;

/**
 * The nine modalities an agent can run on, matching the {@code agents.{key}}
 * models in MCAgents' {@code config.yml}.
 *
 * <p>MCAgents is chat based, so only the text-shaped modalities are
 * available. The rest are listed so a manager can name them, and answer
 * {@link #unavailableMessage()} until they are supported.</p>
 */
public enum MODALITY {

    /** Chat and text generation. */
    TEXT(true),
    /** Image generation and understanding. */
    IMAGE(false),
    /** Video generation and understanding. */
    VIDEO(false),
    /** Text to speech. */
    SPEECH(false),
    /** Short yes/no and classification decisions. */
    DECISIONS(true),
    /** Vector embeddings. */
    EMBEDDINGS(true),
    /** Reranking search results. */
    RERANK(true),
    /** Speech to text. */
    TRANSCRIPTION(false),
    /** Audio generation and understanding. */
    AUDIO(false);

    /**
     * Whether an agent can run on this modality today.
     */
    private final boolean available;

    MODALITY(boolean available) {
        this.available = available;
    }

    /**
     * Gets the key this modality is named by, which is also its key under
     * {@code agents} in {@code config.yml}.
     *
     * @return The lower-case key, such as {@code text}.
     */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Tells whether an agent can run on this modality today.
     *
     * @return True for text, decisions, embeddings and rerank.
     */
    public boolean isAvailable() {
        return this.available;
    }

    /**
     * Gets the answer given when work is asked of this modality while it is
     * not available.
     *
     * @return The message, such as {@code This image service is not available.}
     */
    public String unavailableMessage() {
        return unavailableMessage(key());
    }

    /**
     * Gets the answer given when work is asked of a modality that is not
     * available, or not known at all.
     *
     * @param modality The modality as it was asked for.
     * @return The message naming that modality.
     */
    public static String unavailableMessage(String modality) {
        return "This " + modality + " service is not available.";
    }

    /**
     * Finds a modality by key, ignoring case and surrounding spaces. The
     * singular {@code decision} is accepted for {@link #DECISIONS}.
     *
     * @param key The key, such as {@code rerank}.
     * @return The modality, or null when no modality has that key.
     */
    public static MODALITY fromKey(String key) {
        if (key == null) {
            return null;
        }
        String trimmed = key.trim();
        if (trimmed.equalsIgnoreCase("decision")) {
            return DECISIONS;
        }
        for (MODALITY modality : values()) {
            if (modality.key().equalsIgnoreCase(trimmed)) {
                return modality;
            }
        }
        return null;
    }
}
