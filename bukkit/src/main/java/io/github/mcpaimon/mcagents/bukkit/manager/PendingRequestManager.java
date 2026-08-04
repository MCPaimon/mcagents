package io.github.mcpaimon.mcagents.bukkit.manager;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks the in-flight AI request of each player so normal players cannot send
 * another prompt (or quit chat mode) while the AI has not answered yet.
 *
 * <p>Every pending request carries a countdown: once {@code timeoutSeconds} have
 * passed without a response the request counts as abandoned and the player may
 * send again, so a hung request can never lock a player out permanently. The
 * console and operators are never tracked here — callers only guard normal
 * players.</p>
 */
public class PendingRequestManager {

    /**
     * Start timestamps (epoch millis) of the pending request per player UUID.
     */
    private final ConcurrentHashMap<UUID, Long> pending = new ConcurrentHashMap<>();

    /**
     * How long a request may stay pending before its countdown expires.
     */
    private final long timeoutMillis;

    /**
     * Constructs the guard.
     *
     * @param timeoutSeconds Seconds a request stays pending before the countdown
     *                       expires and the player may send again.
     */
    public PendingRequestManager(long timeoutSeconds) {
        this.timeoutMillis = Math.max(1, timeoutSeconds) * 1000L;
    }

    /**
     * Marks a request as started unless one is already pending for the player.
     * An expired pending request counts as abandoned and is replaced.
     *
     * @param playerUuid The player's UUID.
     * @return {@code true} when the request may start, {@code false} while a
     *         previous request is still within its countdown.
     */
    public boolean tryBegin(UUID playerUuid) {
        long now = System.currentTimeMillis();
        boolean[] began = new boolean[1];
        pending.compute(playerUuid, (uuid, startedAt) -> {
            if (startedAt == null || now - startedAt >= timeoutMillis) {
                began[0] = true;
                return now;
            }
            return startedAt;
        });
        return began[0];
    }

    /**
     * Reports whether a player is still waiting on the AI.
     *
     * @param playerUuid The player's UUID.
     * @return {@code true} while the player has a request within its countdown.
     */
    public boolean isPending(UUID playerUuid) {
        Long startedAt = pending.get(playerUuid);
        return startedAt != null && System.currentTimeMillis() - startedAt < timeoutMillis;
    }

    /**
     * Reports how long a waiting player still has to wait, for the message
     * shown when they send too soon.
     *
     * @param playerUuid The player's UUID.
     * @return Seconds left on the countdown before the player may send again,
     *         rounded up; {@code 0} when nothing is pending.
     */
    public long remainingSeconds(UUID playerUuid) {
        Long startedAt = pending.get(playerUuid);
        if (startedAt == null) {
            return 0;
        }
        long remaining = timeoutMillis - (System.currentTimeMillis() - startedAt);
        return remaining <= 0 ? 0 : (remaining + 999) / 1000;
    }

    /**
     * Releases the player's pending request, e.g. when the AI responded, the
     * request failed, or the player disconnected.
     *
     * @param playerUuid The player's UUID.
     */
    public void finish(UUID playerUuid) {
        pending.remove(playerUuid);
    }
}
