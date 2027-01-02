package io.github.mcpaimon.mcagents.common.database;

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
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import io.github.mcpaimon.mcagents.api.database.SelectedModel;
import io.github.mcpaimon.mcagents.common.Workers;
import io.github.mcpaimon.mcagents.common.prompt.ToolNames;
import org.bson.Document;
import org.bson.conversions.Bson;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** Stores everything in MongoDB, in collections named like the SQL tables. */
public final class MongoAgentDatabase implements AgentDatabase {

    private final MongoClient client;
    private final MongoDatabase database;
    /** Completes once the indexes exist; every call waits for it. */
    private final Setup setup;

    /**
     * Connects to MongoDB.
     *
     * @param uri          The connection string.
     * @param databaseName The database name.
     */
    public MongoAgentDatabase(String uri, String databaseName) {
        this.client = MongoClients.create(uri);
        this.database = this.client.getDatabase(databaseName);
        this.setup = new Setup(this::createIndexes);
    }

    @Override
    public CompletableFuture<Void> close() {
        // Closing under the setup that still runs would cut it off halfway.
        return this.setup.ended().thenRunAsync(this.client::close, Workers.POOL);
    }

    @Override
    public CompletableFuture<Integer> platformId(String name, String url) {
        return run(() -> {
            Document existing = collection("ai_platforms").find(Filters.eq("display_name", name)).first();
            if (existing != null) {
                return existing.getInteger("id");
            }
            int id = (int) nextSequence("ai_platforms");
            Date now = new Date();
            collection("ai_platforms").insertOne(new Document("id", id).append("display_name", name).append("url", url)
                    .append("created_at", now).append("updated_at", now));
            return id;
        });
    }

    @Override
    public CompletableFuture<List<AiPlatform>> platforms() {
        return run(() -> collection("ai_platforms").find().sort(new Document("id", 1))
                .map(row -> new AiPlatform(row.getInteger("id"), row.getString("display_name"), row.getString("url")))
                .into(new ArrayList<>()));
    }

    @Override
    public CompletableFuture<Void> addModel(int platformId, String model) {
        return run(() -> insertIfAbsent("ai_models",
                Filters.and(Filters.eq("platform_id", platformId), Filters.eq("model_id", model))));
    }

    @Override
    public CompletableFuture<List<String>> models(int platformId) {
        return run(() -> collection("ai_models").find(Filters.eq("platform_id", platformId))
                .map(row -> row.getString("model_id")).into(new ArrayList<>()));
    }

    @Override
    public CompletableFuture<Void> saveKey(Account account, int platformId, String key) {
        return run(() -> {
            ensureAccount(account);
            return upsert("ai_accounts", ofAccount(account, "platform_id", platformId), Updates.set("token", key));
        });
    }

    @Override
    public CompletableFuture<Optional<String>> key(Account account, int platformId) {
        return run(() -> Optional.ofNullable(collection("ai_accounts")
                .find(ofAccount(account, "platform_id", platformId)).first()).map(row -> row.getString("token")));
    }

    @Override
    public CompletableFuture<Void> selectModel(Account account, int platformId, String model) {
        return run(() -> {
            ensureAccount(account);
            return upsert("ai_account_active_session", ofAccount(account),
                    Updates.set("platform_id", platformId), Updates.set("model_id", model));
        });
    }

    @Override
    public CompletableFuture<Optional<SelectedModel>> selectedModel(Account account) {
        return run(() -> Optional.ofNullable(collection("ai_account_active_session").find(ofAccount(account)).first())
                .map(row -> new SelectedModel(row.getInteger("platform_id"), row.getString("model_id"))));
    }

    @Override
    public CompletableFuture<Void> saveMode(Account account, AgentMode mode) {
        return run(() -> {
            ensureAccount(account);
            return upsert("ai_account_mode", ofAccount(account), Updates.set("agent_mode", mode.key()));
        });
    }

    @Override
    public CompletableFuture<Optional<AgentMode>> mode(Account account) {
        return run(() -> Optional.ofNullable(collection("ai_account_mode").find(ofAccount(account)).first())
                .flatMap(row -> AgentMode.of(row.getString("agent_mode"))));
    }

    @Override
    public CompletableFuture<Void> saveLimit(Account account, AgentLimit limit, int amount) {
        return run(() -> {
            ensureAccount(account);
            return upsert("ai_account_limits", Filters.and(ofAccount(account), Filters.eq("limit_name", limit.key())),
                    Updates.set("amount", amount));
        });
    }

    @Override
    public CompletableFuture<Map<AgentLimit, Integer>> limits(Account account) {
        return run(() -> {
            Map<AgentLimit, Integer> limits = new EnumMap<>(AgentLimit.class);
            collection("ai_account_limits").find(ofAccount(account)).forEach(row -> AgentLimit.of(row.getString("limit_name"))
                    .ifPresent(limit -> limits.put(limit, row.getInteger("amount"))));
            return limits;
        });
    }

    @Override
    public CompletableFuture<Void> addLog(Account account, int platformId, String model, String transcript, int totalTokens) {
        return run(() -> {
            ensureAccount(account);
            collection("ai_log").insertOne(new Document("id", nextSequence("ai_log"))
                    .append("account_type", account.type())
                    .append("account_uuid", account.uuid().toString())
                    .append("platform_id", platformId)
                    .append("model_id", model)
                    .append("chat_history", transcript)
                    .append("token_total_usage", totalTokens)
                    .append("created_at", new Date()));
            return null;
        });
    }

    @Override
    public CompletableFuture<Void> addPrompt(Account account, SavedPrompt prompt) {
        return run(() -> {
            ensureAccount(account);
            return insertIfAbsent("ai_prompts", ofAccount(account, "prompt_id", prompt.id()),
                    Updates.setOnInsert("prompt", prompt.prompt()),
                    Updates.setOnInsert("tools", ToolNames.join(prompt.tools())));
        });
    }

    @Override
    public CompletableFuture<Optional<SavedPrompt>> prompt(Account account, String id) {
        return run(() -> Optional.ofNullable(collection("ai_prompts").find(ofAccount(account, "prompt_id", id)).first())
                .map(MongoAgentDatabase::prompt));
    }

    @Override
    public CompletableFuture<List<SavedPrompt>> prompts(Account account) {
        return run(() -> collection("ai_prompts").find(ofAccount(account)).sort(Indexes.ascending("prompt_id"))
                .map(MongoAgentDatabase::prompt).into(new ArrayList<>()));
    }

    @Override
    public CompletableFuture<Boolean> updatePromptTools(Account account, String id, List<String> tools) {
        return run(() -> collection("ai_prompts").updateOne(ofAccount(account, "prompt_id", id), Updates.combine(
                Updates.set("tools", ToolNames.join(tools)), Updates.set("updated_at", new Date()))).getMatchedCount() > 0);
    }

    @Override
    public CompletableFuture<Boolean> updatePrompt(Account account, SavedPrompt prompt) {
        return run(() -> collection("ai_prompts").updateOne(ofAccount(account, "prompt_id", prompt.id()), Updates.combine(
                Updates.set("prompt", prompt.prompt()), Updates.set("tools", ToolNames.join(prompt.tools())),
                Updates.set("updated_at", new Date()))).getMatchedCount() > 0);
    }

    @Override
    public CompletableFuture<Boolean> deletePrompt(Account account, String id) {
        return run(() -> collection("ai_prompts").deleteOne(ofAccount(account, "prompt_id", id)).getDeletedCount() > 0);
    }

    @Override
    public CompletableFuture<Boolean> removeModel(int platformId, String model) {
        return run(() -> {
            Bson named = Filters.and(Filters.eq("platform_id", platformId), Filters.eq("model_id", model));
            if (collection("ai_log").find(named).first() != null) {
                return false;
            }
            collection("ai_account_active_session").deleteMany(named);
            return collection("ai_models").deleteOne(named).getDeletedCount() > 0;
        });
    }

    /** Unique indexes stand in for the primary keys of the SQL tables. */
    private void createIndexes() {
        uniqueIndex("ai_platforms", "id");
        uniqueIndex("ai_platforms", "display_name");
        uniqueIndex("ai_models", "platform_id", "model_id");
        uniqueIndex("ai_accounts", "account_type", "account_uuid", "platform_id");
        uniqueIndex("ai_account_active_session", "account_type", "account_uuid");
        uniqueIndex("ai_account_mode", "account_type", "account_uuid");
        uniqueIndex("ai_account_limits", "account_type", "account_uuid", "limit_name");
        collection("ai_log").createIndex(Indexes.ascending("account_type", "account_uuid"));
        uniqueIndex("ai_prompts", "account_type", "account_uuid", "prompt_id");
    }

    private void uniqueIndex(String collection, String... fields) {
        collection(collection).createIndex(Indexes.ascending(fields), new IndexOptions().unique(true));
    }

    /** Adds the account's document unless a plugin already did, in the shape all of them share. */
    private void ensureAccount(Account account) {
        String now = Instant.now().toString();
        collection("accounts").updateOne(Filters.eq("_id", account.type() + "_" + account.uuid()),
                Updates.combine(
                        Updates.setOnInsert("account_type", account.type()),
                        Updates.setOnInsert("account_uuid", account.uuid().toString()),
                        Updates.setOnInsert("created_at", now),
                        Updates.setOnInsert("updated_at", now)),
                new UpdateOptions().upsert(true));
    }

    private Void insertIfAbsent(String collection, Bson key, Bson... fields) {
        List<Bson> updates = new ArrayList<>(List.of(fields));
        Date now = new Date();
        updates.add(Updates.setOnInsert("created_at", now));
        updates.add(Updates.setOnInsert("updated_at", now));
        collection(collection).updateOne(key, Updates.combine(updates), new UpdateOptions().upsert(true));
        return null;
    }

    private Void upsert(String collection, Bson key, Bson... fields) {
        List<Bson> updates = new ArrayList<>(List.of(fields));
        Date now = new Date();
        updates.add(Updates.set("updated_at", now));
        updates.add(Updates.setOnInsert("created_at", now));
        collection(collection).updateOne(key, Updates.combine(updates), new UpdateOptions().upsert(true));
        return null;
    }

    private long nextSequence(String name) {
        return collection("counters").findOneAndUpdate(Filters.eq("_id", name), Updates.inc("seq", 1L),
                new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER)).getLong("seq");
    }

    private MongoCollection<Document> collection(String name) {
        return this.database.getCollection(name);
    }

    private <T> CompletableFuture<T> run(Supplier<T> work) {
        return this.setup.done().thenApplyAsync(done -> work.get(), Workers.POOL);
    }

    private static SavedPrompt prompt(Document row) {
        return new SavedPrompt(row.getString("prompt_id"), row.getString("prompt"), ToolNames.parse(row.getString("tools")));
    }

    private static Bson ofAccount(Account account) {
        return Filters.and(Filters.eq("account_type", account.type()), Filters.eq("account_uuid", account.uuid().toString()));
    }

    private static Bson ofAccount(Account account, String field, Object value) {
        return Filters.and(ofAccount(account), Filters.eq(field, value));
    }
}
