package io.github.mcpaimon.mcagents.api.database;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** A number a player sets for the agents that work for them. */
public enum AgentLimit {

    /** How many slaves may work at the same time. With 0 the master does the work itself. */
    SLAVES(0, 10),
    /** How many rounds of tools an agent may take for one message. */
    ITERATIONS(1, 100);

    /** The amount that stands for no limit. */
    public static final int UNLIMITED = Integer.MAX_VALUE;

    private final int least;
    private final int most;

    AgentLimit(int least, int most) {
        this.least = least;
        this.most = most;
    }

    /** {@return the name the storage keeps} */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** {@return the smallest amount} */
    public int least() {
        return this.least;
    }

    /** {@return the largest amount beside {@link #UNLIMITED}} */
    public int most() {
        return this.most;
    }

    /**
     * Tells whether a player may choose an amount.
     *
     * @param amount The amount.
     * @return True for {@link #UNLIMITED} and everything from the smallest to the largest amount.
     */
    public boolean allows(int amount) {
        return amount == UNLIMITED || amount >= this.least && amount <= this.most;
    }

    /**
     * Finds a limit by its name.
     *
     * @param key The name.
     * @return The limit, empty when there is none.
     */
    public static Optional<AgentLimit> of(String key) {
        return Arrays.stream(values()).filter(limit -> limit.key().equals(key)).findFirst();
    }
}
