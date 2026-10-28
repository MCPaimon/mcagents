package io.github.mcpaimon.mcagents.common.central;

import com.google.gson.JsonObject;
import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIActiveSession;
import io.github.mcpaimon.mcagents.api.model.AILog;
import io.github.mcpaimon.mcagents.api.model.AIModel;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.api.model.AIPrompt;

import java.time.Instant;
import java.time.format.DateTimeParseException;

/**
 * Maps the JSON rows the central server returns onto the {@code api} models,
 * for {@link MCAgentsAPI}.
 *
 * <p>A missing or malformed timestamp reads as now, and a missing tool list as
 * none, so a row from an older server still maps.</p>
 */
final class CentralRows {

    /**
     * Prevents instantiation: this class is a holder of static mappers.
     */
    private CentralRows() {
    }

    /**
     * Safely parses an ISO-8601 timestamp string, falling back to the current instant.
     *
     * @param value The timestamp string, possibly {@code null}.
     * @return The parsed instant.
     */
    private static Instant parseInstant(String value) {
        if (value == null || value.isBlank()) return Instant.now();
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            return Instant.now();
        }
    }

    /**
     * Reads a string property from a JSON object, returning {@code null} if absent or JSON null.
     */
    private static String str(JsonObject obj, String key) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : null;
    }

    /**
     * Maps a platform object of the server's JSON response onto the model.
     *
     * @param o The JSON object as the server returned it.
     * @return The {@link AIPlatform}.
     */
    static AIPlatform toPlatform(JsonObject o) {
        return new AIPlatform(o.get("id").getAsInt(), str(o, "display_name"), str(o, "url"),
                parseInstant(str(o, "created_at")), parseInstant(str(o, "updated_at")));
    }

    /**
     * Maps a model object of the server's JSON response onto the model.
     *
     * @param o The JSON object as the server returned it.
     * @return The {@link AIModel}.
     */
    static AIModel toModel(JsonObject o) {
        return new AIModel(o.get("platform_id").getAsInt(), str(o, "model_id"),
                parseInstant(str(o, "created_at")), parseInstant(str(o, "updated_at")));
    }

    /**
     * Maps a account object of the server's JSON response onto the model.
     *
     * @param o The JSON object as the server returned it.
     * @return The {@link AIAccount}.
     */
    static AIAccount toAccount(JsonObject o) {
        return new AIAccount(str(o, "account_type"), str(o, "account_uuid"), o.get("platform_id").getAsInt(),
                str(o, "token"), parseInstant(str(o, "created_at")), parseInstant(str(o, "updated_at")));
    }

    /**
     * Maps a active session object of the server's JSON response onto the model.
     *
     * @param o The JSON object as the server returned it.
     * @return The {@link AIActiveSession}.
     */
    static AIActiveSession toSession(JsonObject o) {
        return new AIActiveSession(str(o, "account_type"), str(o, "account_uuid"), o.get("platform_id").getAsInt(),
                str(o, "model_id"), parseInstant(str(o, "created_at")), parseInstant(str(o, "updated_at")));
    }

    /**
     * Maps a log entry object of the server's JSON response onto the model.
     *
     * @param o The JSON object as the server returned it.
     * @return The {@link AILog}.
     */
    static AILog toLog(JsonObject o) {
        return new AILog(o.get("id").getAsLong(), str(o, "account_type"), str(o, "account_uuid"),
                o.get("platform_id").getAsInt(), str(o, "model_id"), str(o, "chat_history"),
                o.get("token_total_usage").getAsInt(), parseInstant(str(o, "created_at")));
    }

    /**
     * Maps a prompt object of the server's JSON response onto the model.
     *
     * @param o The JSON object as the server returned it.
     * @return The {@link AIPrompt}.
     */
    static AIPrompt toPrompt(JsonObject o) {
        String tools = str(o, "tools");
        return new AIPrompt(str(o, "account_type"), str(o, "account_uuid"), str(o, "prompt_id"),
                str(o, "prompt"), tools == null ? "" : tools,
                parseInstant(str(o, "created_at")), parseInstant(str(o, "updated_at")));
    }
}
