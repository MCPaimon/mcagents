package io.github.mcpaimon.mcagents.common.database.mongodb;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.api.model.AIAccount;
import io.github.mcpaimon.mcagents.api.model.AIActiveSession;
import io.github.mcpaimon.mcagents.api.model.AILog;
import io.github.mcpaimon.mcagents.api.model.AIModel;
import io.github.mcpaimon.mcagents.api.model.AIPlatform;
import io.github.mcpaimon.mcagents.api.model.AIPrompt;
import org.bson.Document;
import org.bson.conversions.Bson;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * MongoDB Database implementation.
 *
 * <p>Each SQL table of the JDBC backends maps to a collection with a matching
 * unique index, so documents keep the same field names as the SQL columns.
 * Because the {@link IAIDatabase} contract exposes numeric platform and log
 * ids, a small {@code counters} collection provides auto-increment sequences.</p>
 */
public class MCAgentsMongoDB implements IAIDatabase {

    /**
     * The MongoDB client owning the connection pool.
     */
    private final MongoClient client;

    /**
     * The database holding the MCAgents collections.
     */
    private final MongoDatabase database;

    /**
     * Constructs the MongoDB connection and initializes collection indexes.
     *
     * @param uri          The MongoDB connection string (e.g. {@code mongodb://localhost:27017}).
     * @param databaseName The database name to use.
     */
    public MCAgentsMongoDB(String uri, String databaseName) {
        this.client = MongoClients.create(uri);
        this.database = client.getDatabase(databaseName);
        initialize();
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> initialize() {
        return CompletableFuture.runAsync(() -> {
            // Unique indexes mirror the primary keys of the SQL backends.
            collection("ai_platforms").createIndex(Indexes.ascending("id"), new IndexOptions().unique(true));
            collection("ai_platforms").createIndex(Indexes.ascending("display_name"), new IndexOptions().unique(true));
            collection("ai_models").createIndex(Indexes.ascending("platform_id", "model_id"), new IndexOptions().unique(true));
            collection("ai_accounts").createIndex(Indexes.ascending("account_type", "account_uuid", "platform_id"), new IndexOptions().unique(true));
            collection("ai_account_active_session").createIndex(Indexes.ascending("account_type", "account_uuid"), new IndexOptions().unique(true));
            collection("ai_log").createIndex(Indexes.ascending("account_type", "account_uuid"));
            collection("ai_prompts").createIndex(Indexes.ascending("account_type", "account_uuid", "prompt_id"), new IndexOptions().unique(true));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> close() {
        return CompletableFuture.runAsync(client::close);
    }

    /**
     * @param name The collection name.
     * @return The named collection of this database.
     */
    private MongoCollection<Document> collection(String name) {
        return database.getCollection(name);
    }

    /**
     * Returns the next value of a named auto-increment sequence, creating the
     * counter document on first use.
     *
     * @param name The sequence name (one per collection needing numeric ids).
     * @return The next sequence value, starting at 1.
     */
    private long nextSequence(String name) {
        Document counter = collection("counters").findOneAndUpdate(
                Filters.eq("_id", name),
                Updates.inc("seq", 1L),
                new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER));
        return counter.getLong("seq");
    }

    /**
     * Reads a BSON date field as an {@link Instant}, falling back to now when absent.
     */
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
    private static AIPlatform toPlatform(Document d) {
        return new AIPlatform(d.getInteger("id"), d.getString("display_name"), d.getString("url"),
                instant(d, "created_at"), instant(d, "updated_at"));
    }

    /**
     * Maps a stored model document onto the model.
     *
     * @param d The document as MongoDB returned it.
     * @return The {@link AIModel}.
     */
    private static AIModel toModel(Document d) {
        return new AIModel(d.getInteger("platform_id"), d.getString("model_id"),
                instant(d, "created_at"), instant(d, "updated_at"));
    }

    /**
     * Maps a stored account document onto the model.
     *
     * @param d The document as MongoDB returned it.
     * @return The {@link AIAccount}.
     */
    private static AIAccount toAccount(Document d) {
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
    private static AIActiveSession toSession(Document d) {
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
    private static AILog toLog(Document d) {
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
    private static AIPrompt toPrompt(Document d) {
        String tools = d.getString("tools");
        return new AIPrompt(d.getString("account_type"), d.getString("account_uuid"),
                d.getString("prompt_id"), d.getString("prompt"), tools == null ? "" : tools,
                instant(d, "created_at"), instant(d, "updated_at"));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIPlatform> createPlatform(String displayName, String url) {
        return CompletableFuture.supplyAsync(() -> {
            Document existing = collection("ai_platforms").find(Filters.eq("display_name", displayName)).first();
            if (existing != null) {
                return toPlatform(existing);
            }
            Date now = new Date();
            int id = (int) nextSequence("ai_platforms");
            collection("ai_platforms").insertOne(new Document("id", id)
                    .append("display_name", displayName)
                    .append("url", url)
                    .append("created_at", now)
                    .append("updated_at", now));
            return getPlatform(id).join().orElseThrow();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIPlatform>> getPlatform(int id) {
        return CompletableFuture.supplyAsync(() -> {
            Document doc = collection("ai_platforms").find(Filters.eq("id", id)).first();
            return doc == null ? Optional.empty() : Optional.of(toPlatform(doc));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIPlatform>> getAllPlatforms() {
        return CompletableFuture.supplyAsync(() -> {
            List<AIPlatform> platforms = new ArrayList<>();
            for (Document doc : collection("ai_platforms").find().sort(Indexes.ascending("id"))) {
                platforms.add(toPlatform(doc));
            }
            return platforms;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIModel> createModel(int platformId, String modelId) {
        return CompletableFuture.supplyAsync(() -> {
            Date now = new Date();
            Bson filter = Filters.and(Filters.eq("platform_id", platformId), Filters.eq("model_id", modelId));
            collection("ai_models").updateOne(filter,
                    Updates.combine(
                            Updates.setOnInsert("created_at", now),
                            Updates.setOnInsert("updated_at", now)),
                    new UpdateOptions().upsert(true));
            return getModel(platformId, modelId).join().orElseThrow();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIModel>> getModelsByPlatform(int platformId) {
        return CompletableFuture.supplyAsync(() -> {
            List<AIModel> models = new ArrayList<>();
            for (Document doc : collection("ai_models").find(Filters.eq("platform_id", platformId))) {
                models.add(toModel(doc));
            }
            return models;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIModel>> getModel(int platformId, String modelId) {
        return CompletableFuture.supplyAsync(() -> {
            Document doc = collection("ai_models")
                    .find(Filters.and(Filters.eq("platform_id", platformId), Filters.eq("model_id", modelId)))
                    .first();
            return doc == null ? Optional.empty() : Optional.of(toModel(doc));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIAccount> createOrUpdateAccount(String accountType, String accountUuid, int platformId, String token) {
        return CompletableFuture.supplyAsync(() -> {
            Date now = new Date();
            Bson filter = Filters.and(
                    Filters.eq("account_type", accountType),
                    Filters.eq("account_uuid", accountUuid),
                    Filters.eq("platform_id", platformId));
            collection("ai_accounts").updateOne(filter,
                    Updates.combine(
                            Updates.set("token", token),
                            Updates.set("updated_at", now),
                            Updates.setOnInsert("created_at", now)),
                    new UpdateOptions().upsert(true));
            return getAccount(accountType, accountUuid, platformId).join().orElseThrow();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIAccount>> getAccount(String accountType, String accountUuid, int platformId) {
        return CompletableFuture.supplyAsync(() -> {
            Document doc = collection("ai_accounts").find(Filters.and(
                    Filters.eq("account_type", accountType),
                    Filters.eq("account_uuid", accountUuid),
                    Filters.eq("platform_id", platformId))).first();
            return doc == null ? Optional.empty() : Optional.of(toAccount(doc));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> deleteAccount(String accountType, String accountUuid) {
        return CompletableFuture.runAsync(() -> collection("ai_accounts").deleteMany(Filters.and(
                Filters.eq("account_type", accountType),
                Filters.eq("account_uuid", accountUuid))));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setActiveSession(String accountType, String accountUuid, int platformId, String modelId) {
        return CompletableFuture.runAsync(() -> {
            Date now = new Date();
            Bson filter = Filters.and(
                    Filters.eq("account_type", accountType),
                    Filters.eq("account_uuid", accountUuid));
            collection("ai_account_active_session").updateOne(filter,
                    Updates.combine(
                            Updates.set("platform_id", platformId),
                            Updates.set("model_id", modelId),
                            Updates.set("updated_at", now),
                            Updates.setOnInsert("created_at", now)),
                    new UpdateOptions().upsert(true));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIActiveSession>> getActiveSession(String accountType, String accountUuid) {
        return CompletableFuture.supplyAsync(() -> {
            Document doc = collection("ai_account_active_session").find(Filters.and(
                    Filters.eq("account_type", accountType),
                    Filters.eq("account_uuid", accountUuid))).first();
            return doc == null ? Optional.empty() : Optional.of(toSession(doc));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AILog> insertLog(String accountType, String accountUuid, int platformId, String modelId, String chatHistory, int tokenTotalUsage) {
        return CompletableFuture.supplyAsync(() -> {
            Date now = new Date();
            long id = nextSequence("ai_log");
            collection("ai_log").insertOne(new Document("id", id)
                    .append("account_type", accountType)
                    .append("account_uuid", accountUuid)
                    .append("platform_id", platformId)
                    .append("model_id", modelId)
                    .append("chat_history", chatHistory)
                    .append("token_total_usage", tokenTotalUsage)
                    .append("created_at", now));
            return new AILog(id, accountType, accountUuid, platformId, modelId, chatHistory, tokenTotalUsage, now.toInstant());
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AILog>> getLogsByAccount(String accountType, String accountUuid, int limit) {
        return CompletableFuture.supplyAsync(() -> {
            List<AILog> logs = new ArrayList<>();
            for (Document doc : collection("ai_log")
                    .find(Filters.and(
                            Filters.eq("account_type", accountType),
                            Filters.eq("account_uuid", accountUuid)))
                    .sort(Indexes.descending("created_at"))
                    .limit(limit)) {
                logs.add(toLog(doc));
            }
            return logs;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIPrompt> createPrompt(String accountType, String accountUuid, String promptId, String prompt, String tools) {
        return CompletableFuture.supplyAsync(() -> {
            Date now = new Date();
            Bson filter = Filters.and(
                    Filters.eq("account_type", accountType),
                    Filters.eq("account_uuid", accountUuid),
                    Filters.eq("prompt_id", promptId));
            // Insert-if-absent: an existing prompt id is returned unchanged.
            collection("ai_prompts").updateOne(filter,
                    Updates.combine(
                            Updates.setOnInsert("prompt", prompt),
                            Updates.setOnInsert("tools", tools == null ? "" : tools),
                            Updates.setOnInsert("created_at", now),
                            Updates.setOnInsert("updated_at", now)),
                    new UpdateOptions().upsert(true));
            return getPrompt(accountType, accountUuid, promptId).join().orElseThrow();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIPrompt>> getPrompt(String accountType, String accountUuid, String promptId) {
        return CompletableFuture.supplyAsync(() -> {
            Document doc = collection("ai_prompts").find(Filters.and(
                    Filters.eq("account_type", accountType),
                    Filters.eq("account_uuid", accountUuid),
                    Filters.eq("prompt_id", promptId))).first();
            return doc == null ? Optional.empty() : Optional.of(toPrompt(doc));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIPrompt>> getPromptsByAccount(String accountType, String accountUuid) {
        return CompletableFuture.supplyAsync(() -> {
            List<AIPrompt> prompts = new ArrayList<>();
            for (Document doc : collection("ai_prompts")
                    .find(Filters.and(
                            Filters.eq("account_type", accountType),
                            Filters.eq("account_uuid", accountUuid)))
                    .sort(Indexes.ascending("prompt_id"))) {
                prompts.add(toPrompt(doc));
            }
            return prompts;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIPrompt>> updatePromptTools(String accountType, String accountUuid, String promptId, String tools) {
        return CompletableFuture.supplyAsync(() -> {
            Bson filter = Filters.and(
                    Filters.eq("account_type", accountType),
                    Filters.eq("account_uuid", accountUuid),
                    Filters.eq("prompt_id", promptId));
            long matched = collection("ai_prompts").updateOne(filter,
                    Updates.combine(
                            Updates.set("tools", tools == null ? "" : tools),
                            Updates.set("updated_at", new Date()))).getMatchedCount();
            if (matched == 0) {
                return Optional.empty();
            }
            return getPrompt(accountType, accountUuid, promptId).join();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> deletePrompt(String accountType, String accountUuid, String promptId) {
        return CompletableFuture.runAsync(() -> collection("ai_prompts").deleteOne(Filters.and(
                Filters.eq("account_type", accountType),
                Filters.eq("account_uuid", accountUuid),
                Filters.eq("prompt_id", promptId))));
    }
}
