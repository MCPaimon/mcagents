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
 *
 * <p>{@link MongoDocuments} maps the stored documents onto the models and
 * {@link MongoFilters} holds the owner filters every collection shares.</p>
 *
 * <p>Accounts live in the shared {@value #ACCOUNTS} collection, the MongoDB
 * counterpart of the shared SQL {@code accounts} table: one document per
 * account with {@code _id} {@code {type}_{uuid}}, {@code account_type},
 * {@code account_uuid}, and ISO-8601 {@code created_at} and
 * {@code updated_at}, the same shape the other account-keyed plugins write.
 * MongoDB has no foreign keys, so every account-keyed write inserts the
 * account document first when it is missing.</p>
 */
public class MCAgentsMongoDB implements IAIDatabase {

    /**
     * The shared collection every account document lives in.
     */
    static final String ACCOUNTS = "accounts";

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
     * Inserts the shared account document unless it exists, so every
     * account-keyed document written after it has its account.
     *
     * @param accountType The account type.
     * @param accountUuid The account identifier.
     */
    private void ensureAccount(String accountType, String accountUuid) {
        String now = Instant.now().toString();
        collection(ACCOUNTS).updateOne(Filters.eq("_id", accountType + "_" + accountUuid),
                Updates.combine(
                        Updates.setOnInsert("account_type", accountType),
                        Updates.setOnInsert("account_uuid", accountUuid),
                        Updates.setOnInsert("created_at", now),
                        Updates.setOnInsert("updated_at", now)),
                new UpdateOptions().upsert(true));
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

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIPlatform> createPlatform(String displayName, String url) {
        return CompletableFuture.supplyAsync(() -> {
            Document existing = collection("ai_platforms").find(Filters.eq("display_name", displayName)).first();
            if (existing != null) {
                return MongoDocuments.toPlatform(existing);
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
            return doc == null ? Optional.empty() : Optional.of(MongoDocuments.toPlatform(doc));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIPlatform>> getAllPlatforms() {
        return CompletableFuture.supplyAsync(() -> {
            List<AIPlatform> platforms = new ArrayList<>();
            for (Document doc : collection("ai_platforms").find().sort(Indexes.ascending("id"))) {
                platforms.add(MongoDocuments.toPlatform(doc));
            }
            return platforms;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIModel> createModel(int platformId, String modelId) {
        return CompletableFuture.supplyAsync(() -> {
            Date now = new Date();
            Bson filter = MongoFilters.model(platformId, modelId);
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
                models.add(MongoDocuments.toModel(doc));
            }
            return models;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIModel>> getModel(int platformId, String modelId) {
        return CompletableFuture.supplyAsync(() -> {
            Document doc = collection("ai_models")
                    .find(MongoFilters.model(platformId, modelId))
                    .first();
            return doc == null ? Optional.empty() : Optional.of(MongoDocuments.toModel(doc));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIAccount> createOrUpdateAccount(String accountType, String accountUuid, int platformId, String token) {
        return CompletableFuture.supplyAsync(() -> {
            ensureAccount(accountType, accountUuid);
            Date now = new Date();
            Bson filter = MongoFilters.account(accountType, accountUuid, platformId);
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
            Document doc = collection("ai_accounts").find(MongoFilters.account(accountType, accountUuid, platformId)).first();
            return doc == null ? Optional.empty() : Optional.of(MongoDocuments.toAccount(doc));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> deleteAccount(String accountType, String accountUuid) {
        return CompletableFuture.runAsync(() -> collection("ai_accounts").deleteMany(MongoFilters.owner(accountType, accountUuid)));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setActiveSession(String accountType, String accountUuid, int platformId, String modelId) {
        return CompletableFuture.runAsync(() -> {
            ensureAccount(accountType, accountUuid);
            Date now = new Date();
            Bson filter = MongoFilters.owner(accountType, accountUuid);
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
            Document doc = collection("ai_account_active_session").find(MongoFilters.owner(accountType, accountUuid)).first();
            return doc == null ? Optional.empty() : Optional.of(MongoDocuments.toSession(doc));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AILog> insertLog(String accountType, String accountUuid, int platformId, String modelId, String chatHistory, int tokenTotalUsage) {
        return CompletableFuture.supplyAsync(() -> {
            ensureAccount(accountType, accountUuid);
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
                    .find(MongoFilters.owner(accountType, accountUuid))
                    .sort(Indexes.descending("created_at"))
                    .limit(limit)) {
                logs.add(MongoDocuments.toLog(doc));
            }
            return logs;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<AIPrompt> createPrompt(String accountType, String accountUuid, String promptId, String prompt, String tools) {
        return CompletableFuture.supplyAsync(() -> {
            ensureAccount(accountType, accountUuid);
            Date now = new Date();
            Bson filter = MongoFilters.prompt(accountType, accountUuid, promptId);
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
            Document doc = collection("ai_prompts").find(MongoFilters.prompt(accountType, accountUuid, promptId)).first();
            return doc == null ? Optional.empty() : Optional.of(MongoDocuments.toPrompt(doc));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<List<AIPrompt>> getPromptsByAccount(String accountType, String accountUuid) {
        return CompletableFuture.supplyAsync(() -> {
            List<AIPrompt> prompts = new ArrayList<>();
            for (Document doc : collection("ai_prompts")
                    .find(MongoFilters.owner(accountType, accountUuid))
                    .sort(Indexes.ascending("prompt_id"))) {
                prompts.add(MongoDocuments.toPrompt(doc));
            }
            return prompts;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<AIPrompt>> updatePromptTools(String accountType, String accountUuid, String promptId, String tools) {
        return CompletableFuture.supplyAsync(() -> {
            Bson filter = MongoFilters.prompt(accountType, accountUuid, promptId);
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
        return CompletableFuture.runAsync(() -> collection("ai_prompts").deleteOne(MongoFilters.prompt(accountType, accountUuid, promptId)));
    }
}
