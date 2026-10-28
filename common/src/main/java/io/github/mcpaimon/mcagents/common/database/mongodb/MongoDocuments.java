package io.github.mcpaimon.mcagents.common.database.mongodb;

import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIActiveSession;
import io.github.mcpaimon.mcagents.api.model.AILog;
import io.github.mcpaimon.mcagents.api.model.AIModel;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.api.model.AIPrompt;
import org.bson.Document;

import java.time.Instant;
import java.util.Date;

/**
 * Maps the documents {@link MCAgentsMongoDB} stores onto the {@code api}
 * models. The field names are the SQL column names, so a document reads the
 * same way a row does.
 */
final class MongoDocuments {

    /**
     * Prevents instantiation: this class is a holder of static mappers.
     */
    private MongoDocuments() {
    }

    /**
     * Reads a timestamp field, falling back to now when the document predates
     * that field.
     *
     * @param doc The document to read from.
     * @param key The field name.
     * @return The stored instant, or the current instant when the field is absent.
     */
    private static Instant instant(Document doc, String key) {
        Date value = doc.getDate(key);
        return value == null ? Instant.now() : value.toInstant();
    }

    /**
     * Maps a stored platform document onto the model.
     *
     * @param d The document as MongoDB returned it.
     * @return The {@link AIPlatform}.
     */
    static AIPlatform toPlatform(Document d) {
        return new AIPlatform(d.getInteger("id"), d.getString("display_name"), d.getString("url"),
                instant(d, "created_at"), instant(d, "updated_at"));
    }

    /**
     * Maps a stored model document onto the model.
     *
     * @param d The document as MongoDB returned it.
     * @return The {@link AIModel}.
     */
    static AIModel toModel(Document d) {
        return new AIModel(d.getInteger("platform_id"), d.getString("model_id"),
                instant(d, "created_at"), instant(d, "updated_at"));
    }

    /**
     * Maps a stored account document onto the model.
     *
     * @param d The document as MongoDB returned it.
     * @return The {@link AIAccount}.
     */
    static AIAccount toAccount(Document d) {
        return new AIAccount(d.getString("account_type"), d.getString("account_uuid"),
                d.getInteger("platform_id"), d.getString("token"),
                instant(d, "created_at"), instant(d, "updated_at"));
    }

    /**
     * Maps a stored active session document onto the model.
     *
     * @param d The document as MongoDB returned it.
     * @return The {@link AIActiveSession}.
     */
    static AIActiveSession toSession(Document d) {
        return new AIActiveSession(d.getString("account_type"), d.getString("account_uuid"),
                d.getInteger("platform_id"), d.getString("model_id"),
                instant(d, "created_at"), instant(d, "updated_at"));
    }

    /**
     * Maps a stored log entry document onto the model.
     *
     * @param d The document as MongoDB returned it.
     * @return The {@link AILog}.
     */
    static AILog toLog(Document d) {
        return new AILog(d.getLong("id"), d.getString("account_type"), d.getString("account_uuid"),
                d.getInteger("platform_id"), d.getString("model_id"), d.getString("chat_history"),
                d.getInteger("token_total_usage"), instant(d, "created_at"));
    }

    /**
     * Maps a stored prompt document onto the model.
     *
     * @param d The document as MongoDB returned it.
     * @return The {@link AIPrompt}.
     */
    static AIPrompt toPrompt(Document d) {
        String tools = d.getString("tools");
        return new AIPrompt(d.getString("account_type"), d.getString("account_uuid"),
                d.getString("prompt_id"), d.getString("prompt"), tools == null ? "" : tools,
                instant(d, "created_at"), instant(d, "updated_at"));
    }
}
