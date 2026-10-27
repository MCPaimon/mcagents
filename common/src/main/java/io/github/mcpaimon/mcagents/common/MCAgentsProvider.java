package io.github.mcpaimon.mcagents.common;

import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.api.model.*;
import io.github.mcpaimon.mcagents.api.provider.IAIAccountProvider;
import io.github.mcpaimon.mcagents.common.central.CentralBrainClient;
import io.github.mcpaimon.mcagents.common.client.MCAgentsAPIClient;
import io.github.mcpaimon.mcagents.common.utils.AIWorkflowEngine;
import io.github.mcpaimon.mcagents.common.utils.AccountManager;
import io.github.mcpaimon.mcagents.common.utils.ApiKeyResolver;
import io.github.mcpaimon.mcagents.common.utils.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.utils.ConversationComposer;
import io.github.mcpaimon.mcagents.common.utils.PlatformResolver;
import io.github.mcpaimon.mcagents.common.utils.PromptRegistry;
import io.github.mcpaimon.mcagents.common.utils.TokenCipher;
import io.github.mcpaimon.mcagents.common.utils.ToolListParser;
import io.github.mcpaimon.mcagents.common.utils.ToolRegistry;
import io.github.mcpaimon.mcagents.tools.AITool;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * The single entry point to everything MCAgents can do.
 *
 * <p>This class is the whole public surface of the {@code common} module: it
 * owns the storage backend and the AI workflow client, keeps both private, and
 * exposes the operations built on top of them — registering models, managing
 * accounts, tokens and active sessions, holding the tool and category
 * registries, running the prompt and tool workflow, and writing logs.</p>
 *
 * <p>MCAgents talks to exactly one AI provider: OpenRouter. It is registered
 * on first use by {@link #getOpenRouterPlatform()} and every account, session,
 * and log hangs off it, so nothing above this class ever selects a platform.
 * Models stay configurable, because OpenRouter serves many of them behind the
 * one endpoint.</p>
 *
 * <p>Nothing outside this module ever holds an {@link IAIDatabase} or a
 * workflow client. Callers build a provider with
 * {@link #create(String, Map, String, int, Logger)}, which selects the backend
 * named by {@code database.type} and wires the default client, and then talk to
 * this class only. That keeps the concrete backends and the HTTP client
 * unreachable from the platform layer and leaves exactly one way to reach the
 * AI.</p>
 *
 * <p>API tokens are encrypted with AES before they are stored and decrypted on
 * read, so a backend never sees a token in plain text.</p>
 *
 * <p>The work behind that surface is delegated, not held here: {@link
 * TokenCipher} encrypts, {@link PlatformResolver} finds the one platform every
 * row hangs off, {@link AccountManager} owns accounts, sessions, logs, and
 * credential resolution, {@link AIWorkflowEngine} runs the prompt and tool
 * funnel, {@link ToolRegistry}, {@link CategoryRegistry}, and {@link
 * PromptRegistry} hold what has been registered, and {@link ToolListParser} and
 * {@link ConversationComposer} shape the text those paths pass around. They
 * live in {@code common.utils}, which no module outside {@code common} may
 * name, so decomposing this class changed nothing a caller can see and left no
 * new way past the facade.</p>
 */
public class MCAgentsProvider {
    /**
     * The display name the single supported AI platform is stored under.
     */
    public static final String OPENROUTER_NAME = PlatformResolver.OPENROUTER_NAME;

    /**
     * The default base URL of the OpenRouter API, used when
     * {@code openrouter.url} is not set.
     */
    public static final String OPENROUTER_URL = PlatformResolver.OPENROUTER_URL;

    /**
     * The caller type of a single player, who spends the key they stored
     * themselves.
     */
    public static final String CALLER_TYPE_PLAYER = ApiKeyResolver.PLAYER;

    /**
     * The caller type of a guild, which spends the key stored for the guild.
     */
    public static final String CALLER_TYPE_GUILD = ApiKeyResolver.GUILD;

    /**
     * The caller type of the server itself — the console, operator and
     * administrative actions, and anything else acting for the server — which
     * spends the configured server key.
     */
    public static final String CALLER_TYPE_SERVER = ApiKeyResolver.SERVER;

    /**
     * The iteration limit meaning "no limit": a manager and its agents loop
     * until they call {@code finish_task}. {@code max_workflow_iterations:
     * infinite} in {@code config.yml} maps to this.
     */
    public static final int INFINITE_WORKFLOW_ITERATIONS = Integer.MAX_VALUE;

    /**
     * The answer returned when a prompt is sent without a usable token.
     */
    private static final String MISSING_TOKEN_ERROR = "Error: No API token found. Please register your token first.";

    /**
     * The resolver that finds, and remembers, the one platform every account,
     * session, model, and log hangs off.
     */
    private final PlatformResolver platforms;

    /**
     * Accounts, their active session, and the credential a prompt runs with.
     */
    private final AccountManager accounts;

    /**
     * The resolver deciding whose API key a request spends, from the caller's
     * type. Every path that needs a key goes through it, so the rule is stated
     * in exactly one place.
     */
    private final ApiKeyResolver apiKeys;


    /**
     * The storage backend every persistence call is delegated to.
     *
     * <p>Deliberately private: no module outside {@code common} ever holds an
     * {@link IAIDatabase}, so the concrete backends stay unreachable and this
     * class is the only way to persistence.</p>
     */
    private final IAIDatabase database;

    /**
     * The staged prompt and tool funnel every answer is produced by. It owns the
     * workflow client, so this class never issues an AI call itself.
     */
    private final AIWorkflowEngine workflow;

    /**
     * The registry of AI tools, and the one place a tool is run from.
     */
    private final ToolRegistry toolRegistry;

    /**
     * The registry of tool categories the funnel selects from.
     */
    private final CategoryRegistry categoryRegistry;

    /**
     * The registry of reusable server prompts, backing {@code prompts.json}.
     */
    private final PromptRegistry promptRegistry;


    /**
     * Logger for all console output. Supplied by the platform so messages carry the plugin's own
     * name prefix, instead of hand-writing {@code [MCAgents]} into each message.
     */
    private final Logger logger;

    /**
     * The client for the central server's own agent, or {@code null} unless
     * {@code database.type} is {@code central}.
     */
    private CentralBrainClient centralBrain;

    /**
     * Constructs a provider around a backend and a workflow client.
     *
     * <p>Package-private on purpose. A backend is built by
     * {@link DatabaseFactory} and never handed out, so the only way in from
     * outside this module is {@link #create(String, Map, String, int, Logger)}
     * — which is what keeps this class the single source of truth. Tests inside
     * this package use this constructor to inject a stub backend or client.</p>
     *
     * @param database              The storage backend to delegate persistence to.
     * @param workflowClient        The client to reach AI platforms through.
     * @param tokenSecret           The secret string API tokens are encrypted with.
     * @param maxWorkflowIterations The maximum number of tool iterations per prompt,
     *                              which stops a tool loop from running forever.
     * @param logger                The plugin logger used for all console output. When
     *                              {@code null} a logger named {@code MCAgents} is used.
     */
    MCAgentsProvider(IAIDatabase database, IAIWorkflowClient workflowClient, String tokenSecret, int maxWorkflowIterations, Logger logger) {
        this.database = Objects.requireNonNull(database, "database");
        Objects.requireNonNull(workflowClient, "workflowClient");
        this.logger = (logger != null) ? logger : Logger.getLogger("MCAgents");
        this.platforms = new PlatformResolver(database);
        this.accounts = new AccountManager(database, new TokenCipher(tokenSecret, this.logger), this.platforms);
        // Owner keys come from storage; the server key is installed later from
        // config.yml, and a plugin may take over a caller type of its own.
        this.apiKeys = new ApiKeyResolver(this.accounts::storedKey);
        this.toolRegistry = new ToolRegistry(this.logger);
        this.categoryRegistry = new CategoryRegistry(this.logger);
        this.promptRegistry = new PromptRegistry(this.logger);
        this.workflow = new AIWorkflowEngine(workflowClient, this.toolRegistry, this.categoryRegistry, maxWorkflowIterations);
    }

    /**
     * Builds the storage backend named by {@code database.type}, wires the
     * default AI workflow client, and returns the provider around both.
     *
     * <p>This is the sanctioned way to bring MCAgents up: neither the backend
     * nor the client is ever handed out, so no caller can hold one and bypass
     * this class. The returned provider is ready to use — a local backend
     * creates its schema while it connects, and the central API server owns its
     * own schema.</p>
     *
     * @param type                  The configured database type — {@code sqlite} (the
     *                              default), {@code mysql}, {@code postgresql},
     *                              {@code mongodb}, or {@code central} ({@code api} is its
     *                              old name).
     * @param options               The connection settings of that type's configuration
     *                              section; see {@link DatabaseFactory} for the keys each
     *                              type reads. The SQLite {@code file} option must already
     *                              be a resolved path, because this module never guesses a
     *                              plugin data folder.
     * @param tokenSecret           The secret string API tokens are encrypted with.
     * @param maxWorkflowIterations The maximum number of tool iterations per prompt.
     * @param logger                The plugin logger used for all console output.
     * @return The provider, ready for use.
     * @throws IllegalArgumentException When the database type is unknown.
     */
    public static MCAgentsProvider create(String type, Map<String, Object> options, String tokenSecret, int maxWorkflowIterations, Logger logger) {
        MCAgentsProvider provider = new MCAgentsProvider(DatabaseFactory.create(type, options), new MCAgentsAPIClient(), tokenSecret, maxWorkflowIterations, logger);
        provider.centralBrain = DatabaseFactory.brain(type, options);
        return provider;
    }

    /**
     * Reports whether the central server's own agent can be asked, which is
     * what {@code ask_global} needs.
     *
     * <p>True only when {@code database.type} is {@code central}.</p>
     *
     * @return True when {@link #askGlobal(String, AIAccount)} reaches the central agent.
     */
    public boolean isGlobalAgentAvailable() {
        return this.centralBrain != null;
    }

    /**
     * Hands a question to the central server's own agent — the second brain —
     * which can search the network's knowledge store and the web.
     *
     * <p>The caller's own key travels with the question, so the central agent
     * spends the same key the caller's prompt is spending; the central server
     * never stores it. The model is the caller's selected model, or the
     * server default when the caller has selected none. When
     * {@code openrouter.url} points somewhere other than OpenRouter, that URL
     * goes too, so the central agent spends the key where it is valid.</p>
     *
     * @param question The question, in plain language.
     * @param account  The account the calling prompt runs as, carrying its plain text key.
     * @return The central agent's answer with its sources, or a line starting with {@code Error:}.
     */
    public CompletableFuture<String> askGlobal(String question, AIAccount account) {
        CentralBrainClient brain = this.centralBrain;
        if (brain == null) {
            return CompletableFuture.completedFuture("Error: ask_global needs database.type: central.");
        }
        if (question == null || question.isBlank()) {
            return CompletableFuture.completedFuture("Error: Provide a 'question'.");
        }
        if (account == null || account.token() == null || account.token().isBlank()) {
            return CompletableFuture.completedFuture(MISSING_TOKEN_ERROR);
        }
        return getActiveSession(account.accountType(), account.accountUuid())
                .exceptionally(e -> Optional.empty())
                .thenCompose(session -> brain.ask(
                        question.trim(),
                        account.token(),
                        session.map(AIActiveSession::modelId).orElseGet(this::getDefaultModel),
                        this.platforms.isCustomUrl() ? this.platforms.getUrl() : null));
    }

    /**
     * Reports whether storage lives behind the MCAgents central API server
     * rather than in a database this process reaches directly.
     *
     * <p>Lets the platform layer treat a remote store differently — waiting for
     * it, or warning about it — without naming or importing a concrete
     * backend.</p>
     *
     * @return True when the central API server backs this provider.
     */
    public boolean isRemoteStorage() {
        return DatabaseFactory.isRemote(this.database);
    }

    /**
     * Resolves the single AI platform MCAgents talks to, registering it on
     * first use.
     *
     * <p>OpenRouter is the only supported provider, so nothing above this class
     * chooses a platform: every account, session, model, and log hangs off the
     * row returned here. The result is cached, so the lookup happens once per
     * server start rather than once per prompt.</p>
     *
     * @return A future completing with the stored OpenRouter platform.
     */
    public CompletableFuture<AIPlatform> getOpenRouterPlatform() {
        return this.platforms.openRouter();
    }

    /**
     * Sets the model used by an account that has not selected one of its own.
     *
     * <p>Supplied by the platform layer from the configured OpenRouter models,
     * so a caller with no active session (the tool suggestion pass, for
     * instance) still has a model to run on.</p>
     *
     * @param modelId The fallback model identifier; blank disables the fallback.
     */
    public void setDefaultModel(String modelId) {
        this.accounts.setDefaultModel(modelId);
    }

    /**
     * Sets the model the agents of one modality run on.
     *
     * <p>Supplied by the platform layer from {@code agents.{modality}}. Text
     * agents always run on the caller's own model, so this matters for the
     * other available modalities: decisions, embeddings and rerank.</p>
     *
     * @param modality The modality key, such as {@code rerank}.
     * @param modelId  The model; blank falls back to the caller's model.
     */
    public void setModalityModel(String modality, String modelId) {
        this.workflow.setModalityModel(modality, modelId);
    }

    /**
     * Sets how long one agent may work on its task. When it runs out of time
     * the manager receives a timeout report in place of its answer, so a
     * final answer can combine real answers with timeouts.
     *
     * <p>Supplied by the platform layer from {@code worker_timeout}.</p>
     *
     * @param seconds The timeout in seconds; zero or less waits for ever.
     */
    public void setWorkerTimeout(int seconds) {
        this.workflow.setWorkerTimeout(seconds);
    }

    /**
     * Points every AI request at an OpenRouter-compatible API: {@code openrouter.url}.
     *
     * <p>The stored platform row keeps the URL it was created with; this one is
     * laid over it whenever the platform is resolved, so the setting takes
     * effect on the next request without touching storage.</p>
     *
     * @param url The base URL, such as {@code https://openrouter.ai/api/v1};
     *            {@code null} or blank restores {@link #OPENROUTER_URL}.
     */
    public void setOpenRouterUrl(String url) {
        this.platforms.setUrl(url);
    }

    /**
     * Gets the base URL every AI request goes to.
     *
     * @return The configured {@code openrouter.url}, without a trailing slash.
     */
    public String getOpenRouterUrl() {
        return this.platforms.getUrl();
    }

    /**
     * Gets the model used by an account that has not selected one of its own.
     *
     * @return The fallback model identifier, blank when none is configured.
     */
    public String getDefaultModel() {
        return this.accounts.getDefaultModel();
    }

    /**
     * Sets the API key everything running as the server spends.
     *
     * <p>Supplied by the platform layer from {@code agents.token}
     * in {@code config.yml} on every enable and reload, so the file stays the
     * single source of truth and no server key is ever written to storage.</p>
     *
     * @param apiKey The configured server key; blank leaves the server without one.
     */
    public void setServerApiKey(String apiKey) {
        this.apiKeys.setServerApiKey(apiKey);
    }

    /**
     * Gets the API key everything running as the server spends.
     *
     * @return The configured server key, blank when none is configured.
     */
    public String getServerApiKey() {
        return this.apiKeys.getServerApiKey();
    }

    /**
     * Resolves the OpenRouter API key a caller's request runs on.
     *
     * <p>The caller's type decides, not the caller's identity:
     * {@value #CALLER_TYPE_PLAYER} spends the key that player stored,
     * {@value #CALLER_TYPE_GUILD} the key stored for that guild, and
     * {@value #CALLER_TYPE_SERVER} — the console, an operator command acting
     * for the server, an administrative action, anything automated — spends the
     * configured server key. A type nobody registered reads the key stored
     * under its own type and identifier, which is what makes a new kind of
     * owner work without a change here.</p>
     *
     * <p>Never fails: a caller with no key resolves to a blank string rather
     * than to an exceptional future.</p>
     *
     * @param callerType The type of the caller; blank is treated as {@value #CALLER_TYPE_PLAYER}.
     * @param callerId   The caller's identifier within that type.
     * @return A future completing with the key, blank when the caller has none.
     */
    public CompletableFuture<String> resolveApiKey(String callerType, String callerId) {
        return this.apiKeys.resolve(callerType, callerId);
    }

    /**
     * Registers where one caller type's API keys come from, so a plugin can add
     * a kind of owner MCAgents does not know about.
     *
     * <p>Only needed when the key does not live in MCAgents storage: an
     * unregistered type already reads the key stored under its own type and
     * identifier. Supplying one of the built-in types replaces it.</p>
     *
     * @param callerType The caller type this source answers for, matched case insensitively.
     * @param source     The source resolving that type's key.
     * @return True when the type was new, false when an existing source was replaced.
     */
    public boolean registerCallerType(String callerType, ApiKeySource source) {
        return this.apiKeys.register(callerType, source);
    }

    /**
     * Registers a model offered by OpenRouter.
     *
     * @param modelId The identifier of the AI model, as OpenRouter names it.
     * @return A CompletableFuture containing the newly created AIModel object.
     */
    public CompletableFuture<AIModel> registerModel(String modelId) {
        return this.platforms.openRouter().thenCompose(platform -> this.database.createModel(platform.id(), modelId));
    }

    /**
     * Creates or updates an AI account, encrypting the token before storage.
     *
     * @param accountType The type of the account (e.g., "player").
     * @param accountUuid The unique identifier of the account owner.
     * @param token       The OpenRouter API token.
     * @return A CompletableFuture containing the updated or created AIAccount object.
     */
    public CompletableFuture<AIAccount> setupAccount(String accountType, String accountUuid, String token) {
        return this.accounts.setup(accountType, accountUuid, token);
    }

    /**
     * Fetches an existing AI account from the database and decrypts its token.
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @return A CompletableFuture containing an Optional AIAccount.
     */
    public CompletableFuture<Optional<AIAccount>> fetchAccount(String accountType, String accountUuid) {
        return this.accounts.fetch(accountType, accountUuid);
    }

    /**
     * Sets the model an account is currently talking to.
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @param modelId     The identifier of the model to be used.
     * @return A CompletableFuture representing the completion of the operation.
     */
    public CompletableFuture<Void> setActiveSession(String accountType, String accountUuid, String modelId) {
        return this.accounts.setActiveSession(accountType, accountUuid, modelId);
    }

    /**
     * Retrieves the current active AI session for an account.
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @return A CompletableFuture containing an Optional AIActiveSession.
     */
    public CompletableFuture<Optional<AIActiveSession>> getActiveSession(String accountType, String accountUuid) {
        return this.accounts.getActiveSession(accountType, accountUuid);
    }

    /**
     * Creates and registers a new tool category. 
     * Prevents duplicate registration and prints a warning message if it already exists.
     *
     * @param categoryId  The unique identifier of the category.
     * @param description A brief description of the category.
     */
    public void createCategory(String categoryId, String description) {
        this.categoryRegistry.create(categoryId, description);
    }

    /**
     * Retrieves all registered tool categories.
     *
     * @return A copy of the map containing all category IDs and their descriptions.
     */
    public Map<String, String> getAllCategories() {
        return this.categoryRegistry.all();
    }

    /**
     * Sets the persistence backend used to write categories and prompts back to disk.
     * When left unset the provider keeps everything in memory only.
     *
     * @param storageBackend The backend implementation, or {@code null} to disable persistence.
     */
    public void setStorageBackend(StorageBackend storageBackend) {
        this.categoryRegistry.setStorageBackend(storageBackend);
        this.promptRegistry.setStorageBackend(storageBackend);
    }

    /**
     * Registers a new tool category and persists it to {@code categories.json}.
     * If the category id already exists the call is skipped so callers never overwrite an
     * existing definition. Intended to be called from other plugins that ship their own tools.
     *
     * @param categoryId  The unique identifier of the category.
     * @param description A brief description of the category.
     * @return {@code true} if the category was newly added, {@code false} if it already existed.
     */
    public boolean registerCategory(String categoryId, String description) {
        return this.categoryRegistry.register(categoryId, description);
    }

    /**
     * Registers a prompt in memory only, without persisting it. Used when loading
     * {@code prompts.json} from disk so re-reading the file does not rewrite it.
     *
     * @param entry The prompt entry to load.
     * @return {@code true} if the prompt was newly added, {@code false} if the id already existed.
     */
    public boolean loadPrompt(PromptEntry entry) {
        return this.promptRegistry.load(entry);
    }

    /**
     * Registers a prompt (backing {@code prompts.json}) and persists it.
     * Skips registration when the id already exists so callers never clobber an entry.
     * Intended to also be called from other plugins that ship their own prompts.
     *
     * <p>Entries that name tools are limited to exactly those tools when run, which makes
     * them usable as tool-specific tests; entries without tools use the full workflow.</p>
     *
     * @param id     The unique prompt id.
     * @param prompt The prompt text.
     * @param tools  The tool names this prompt should be limited to; empty to use the full workflow.
     * @return {@code true} if newly added, {@code false} if the id already existed.
     */
    public boolean registerPrompt(String id, String prompt, List<String> tools) {
        return this.promptRegistry.register(id, prompt, tools);
    }

    /**
     * Clears the in-memory prompt registry so it can be reloaded from disk.
     */
    public void clearPrompts() {
        this.promptRegistry.clear();
    }

    /**
     * Looks a registered prompt up by its id.
     *
     * @param id The prompt id.
     * @return The prompt registered under that id, or {@code null} when none is.
     */
    public PromptEntry getPrompt(String id) {
        return this.promptRegistry.get(id);
    }

    /**
     * Lists the ids of every registered prompt.
     *
     * @return A snapshot of the ids, unaffected by later registrations.
     */
    public List<String> getPromptIds() {
        return this.promptRegistry.ids();
    }

    /**
     * Lists every registered prompt.
     *
     * @return A snapshot of the entries, unaffected by later registrations.
     */
    public List<PromptEntry> getPromptEntries() {
        return this.promptRegistry.entries();
    }

    /**
     * Splits a comma-separated tool list into trimmed, non-empty tool names.
     *
     * @param raw The raw comma-separated tool names, possibly {@code null} or blank.
     * @return The parsed tool names; empty when none are given.
     */
    public static List<String> parseToolList(String raw) {
        return ToolListParser.parse(raw);
    }

    /**
     * Saves a personal prompt for an account in the database. Unlike the file backed
     * registry above (which serves the console), account prompts belong to a single
     * account and are stored in the configured database backend. Existing prompt ids
     * are never overwritten: the stored entry is returned unchanged when the id exists.
     *
     * @param accountType The type of the owning account (e.g. "player").
     * @param accountUuid The unique identifier of the owning account.
     * @param promptId    The unique prompt id within the account.
     * @param prompt      The prompt text.
     * @param tools       Comma-separated tool names the prompt is limited to; empty for the full workflow.
     * @return A CompletableFuture containing the stored AIPrompt.
     */
    public CompletableFuture<AIPrompt> createAccountPrompt(String accountType, String accountUuid, String promptId, String prompt, String tools) {
        return this.database.createPrompt(accountType, accountUuid, promptId, prompt, tools);
    }

    /**
     * Fetches a single personal prompt owned by an account.
     *
     * @param accountType The type of the owning account.
     * @param accountUuid The unique identifier of the owning account.
     * @param promptId    The prompt id to fetch.
     * @return A CompletableFuture containing an Optional AIPrompt.
     */
    public CompletableFuture<Optional<AIPrompt>> getAccountPrompt(String accountType, String accountUuid, String promptId) {
        return this.database.getPrompt(accountType, accountUuid, promptId);
    }

    /**
     * Fetches every personal prompt owned by an account.
     *
     * @param accountType The type of the owning account.
     * @param accountUuid The unique identifier of the owning account.
     * @return A CompletableFuture containing the account's prompts.
     */
    public CompletableFuture<List<AIPrompt>> getAccountPrompts(String accountType, String accountUuid) {
        return this.database.getPromptsByAccount(accountType, accountUuid);
    }

    /**
     * Replaces the tool list of a file backed prompt (the console registry) and
     * persists the change to {@code prompts.json}. The prompt text is left untouched.
     *
     * @param id    The prompt id in the file registry.
     * @param tools The new tool list; empty for the full workflow.
     * @return {@code true} when the prompt existed and was updated.
     */
    public boolean updatePromptTools(String id, List<String> tools) {
        return this.promptRegistry.updateTools(id, tools);
    }

    /**
     * Replaces the tool list of a personal prompt owned by an account.
     *
     * @param accountType The type of the owning account.
     * @param accountUuid The unique identifier of the owning account.
     * @param promptId    The prompt id to update.
     * @param tools       The new comma-separated tool list; empty for the full workflow.
     * @return A CompletableFuture containing the updated prompt, or empty when the id does not exist.
     */
    public CompletableFuture<Optional<AIPrompt>> updateAccountPromptTools(String accountType, String accountUuid, String promptId, String tools) {
        return this.database.updatePromptTools(accountType, accountUuid, promptId, tools);
    }

    /**
     * Deletes a personal prompt owned by an account.
     *
     * @param accountType The type of the owning account.
     * @param accountUuid The unique identifier of the owning account.
     * @param promptId    The prompt id to delete.
     * @return A CompletableFuture representing the completion of the operation.
     */
    public CompletableFuture<Void> deleteAccountPrompt(String accountType, String accountUuid, String promptId) {
        return this.database.deletePrompt(accountType, accountUuid, promptId);
    }

    /**
     * Registers a new AI tool.
     * Prevents duplicate registration and prints a warning message if the tool name already exists.
     *
     * @param tool The AITool instance to be registered.
     */
    public void registerTool(AITool tool) {
        this.toolRegistry.register(tool);
    }

    /**
     * Retrieves all registered AI tools.
     *
     * @return A list of all registered AITool instances.
     */
    public List<AITool> getAllRegisteredTools() { return this.toolRegistry.all(); }

    /**
     * Retrieves a registered AI tool by its name.
     *
     * @param toolName The name of the tool.
     * @return The registered tool, or {@code null} if no tool with that name is registered.
     */
    public AITool getRegisteredTool(String toolName) { return this.toolRegistry.get(toolName); }
    
    /**
     * Executes a specific AI tool by its name with the provided arguments.
     *
     * @param toolName  The name of the tool to execute.
     * @param arguments The arguments to pass to the tool.
     * @param account   The account initiating the tool execution.
     * @return A CompletableFuture containing the string result of the execution.
     */
    public CompletableFuture<String> executeToolCall(String toolName, Map<String, Object> arguments, AIAccount account) {
        return this.toolRegistry.execute(toolName, arguments, account);
    }

    /**
     * Inserts a new AI chat log into the database.
     *
     * @param accountType     The type of the account.
     * @param accountUuid     The unique identifier of the account owner.
     * @param modelId         The identifier of the AI model.
     * @param chatHistory     The accumulated chat history string.
     * @param tokenTotalUsage The total token usage for the session.
     * @return A CompletableFuture containing the saved AILog object.
     */
    public CompletableFuture<AILog> insertLog(String accountType, String accountUuid, String modelId, String chatHistory, int tokenTotalUsage) {
        return this.accounts.insertLog(accountType, accountUuid, modelId, chatHistory, tokenTotalUsage);
    }

    /**
     * Resolves the credential a caller's prompts run with: the API key its type
     * resolves to and the model its active session selected.
     *
     * <p>Works for every caller type, because the key comes from
     * {@link #resolveApiKey(String, String)} rather than from storage directly:
     * a player spends their own key, a guild the guild's, and anything running
     * as the server spends {@code agents.token}.</p>
     *
     * <p>A caller that has not selected a model runs on the configured default,
     * so resolving to empty means there is no model at all: none selected and
     * none configured. A missing key still resolves, carrying a blank token, so
     * the caller can tell "no model" apart from "no key".</p>
     *
     * @param accountType The type of the caller.
     * @param accountUuid The unique identifier of the caller.
     * @return A future completing with the credential, or empty when no model can be resolved.
     */
    public CompletableFuture<Optional<AICredential>> resolveCredential(String accountType, String accountUuid) {
        String type = AccountManager.normalize(accountType);
        return this.accounts.resolveModel(type, accountUuid).thenCompose(modelId -> {
            if (modelId == null || modelId.isBlank()) {
                return CompletableFuture.completedFuture(Optional.<AICredential>empty());
            }
            return resolveApiKey(type, accountUuid)
                    .thenApply(token -> Optional.of(new AICredential(type, accountUuid, modelId, token)));
        });
    }

    /**
     * Sends a prompt to the AI using a dynamic account provider.
     * This is highly recommended for cross-plugin compatibility (e.g., Clan plugins, Discord bots).
     *
     * @param provider The dynamic account provider instance.
     * @param modelId  The ID of the AI model.
     * @param prompt   The user's input prompt.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPrompt(IAIAccountProvider provider, String modelId, String prompt) {
        return sendPrompt(provider.getAccountType(), provider.getAccountUuid(), modelId, prompt, (BiFunction<AIAccount, String, String>) null);
    }

    /**
     * Sends a prompt to the AI, processes any tool calls required, and returns the final response.
     *
     * @param accountType The type of account.
     * @param accountUuid The UUID of the account.
     * @param modelId     The ID of the AI model.
     * @param prompt      The user's input prompt.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPrompt(String accountType, String accountUuid, String modelId, String prompt) {
        return sendPrompt(accountType, accountUuid, modelId, prompt, (BiFunction<AIAccount, String, String>) null);
    }

    /**
     * Sends a prompt like {@link #sendPrompt(String, String, String, String)}, and passes the
     * manager's progress reports to a listener as its agents are assigned and report back.
     *
     * @param accountType The type of account.
     * @param accountUuid The UUID of the account.
     * @param modelId     The ID of the AI model.
     * @param prompt      The user's input prompt.
     * @param progress    Receives each progress report; may be null.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPrompt(String accountType, String accountUuid, String modelId, String prompt, Consumer<String> progress) {
        String type = AccountManager.normalize(accountType);
        return resolveApiKey(type, accountUuid).thenCompose(token ->
            sendPrompt(new AICredential(type, accountUuid, modelId, token), prompt, null, progress));
    }

    /**
     * Sends a prompt on behalf of an account whose token is stored, processing any tool calls
     * required and returning the final response.
     *
     * @param accountType           The type of account.
     * @param accountUuid           The UUID of the account.
     * @param modelId               The ID of the AI model.
     * @param prompt                The user's input prompt.
     * @param preSummaryInterceptor A function to intercept and modify tool results before sending to the AI.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPrompt(String accountType, String accountUuid, String modelId, String prompt, BiFunction<AIAccount, String, String> preSummaryInterceptor) {
        String type = AccountManager.normalize(accountType);
        return resolveApiKey(type, accountUuid).thenCompose(token ->
            sendPrompt(new AICredential(type, accountUuid, modelId, token), prompt, preSummaryInterceptor));
    }

    /**
     * Sends a prompt with a caller-resolved credential, processes any tool calls required, and
     * returns the final response.
     *
     * <p>This is the path the console takes: its model and token come from {@code config.yml}
     * on every prompt, so no console credential is ever read from or written to storage.</p>
     *
     * @param credential            The identity, model, and token the prompt runs with.
     * @param prompt                The user's input prompt.
     * @param preSummaryInterceptor A function to intercept and modify tool results before sending to the AI.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPrompt(AICredential credential, String prompt, BiFunction<AIAccount, String, String> preSummaryInterceptor) {
        return sendPrompt(credential, prompt, preSummaryInterceptor, null);
    }

    /**
     * Sends a prompt with a caller-resolved credential, and passes the manager's progress
     * reports to a listener as its agents are assigned and report back.
     *
     * <p>Every prompt runs in a session of its own: a manager that hands the work to agents
     * and writes the answer from their reports. No two prompts share a manager.</p>
     *
     * @param credential            The identity, model, and token the prompt runs with.
     * @param prompt                The user's input prompt.
     * @param preSummaryInterceptor A function to intercept and modify tool results before sending to the AI.
     * @param progress              Receives each progress report; may be null.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPrompt(AICredential credential, String prompt, BiFunction<AIAccount, String, String> preSummaryInterceptor, Consumer<String> progress) {
        if (credential == null || credential.token() == null || credential.token().isBlank()) {
            return CompletableFuture.completedFuture(new AIResponse(MISSING_TOKEN_ERROR, 0, 0, 0));
        }
        return this.platforms.openRouter().thenCompose(platform ->
            this.workflow.run(platform, credential.modelId(), AccountManager.toAccount(credential, platform.id()), prompt, preSummaryInterceptor, progress));
    }

    /**
     * Continues a multi-turn AI conversation, sending the prior turns alongside the new message
     * so the AI answers with full context. Unlike {@link #sendPrompt} this performs a single
     * conversational call without the tool workflow, which keeps the message list a stable,
     * growing prefix that OpenRouter's prompt cache can reuse on every turn.
     *
     * @param accountType The type of account (for example {@code player} or {@code console}).
     * @param accountUuid The UUID of the account.
     * @param platformId  The ID of the AI platform.
     * @param modelId     The ID of the AI model.
     * @param history     The prior conversation turns, oldest first; may be empty for a new chat.
     * @param message     The new user message continuing the conversation.
     * @return A CompletableFuture containing the AI's reply.
     */
    public CompletableFuture<AIResponse> continueChat(String accountType, String accountUuid, String modelId, List<ChatMessage> history, String message) {
        String type = AccountManager.normalize(accountType);
        return resolveApiKey(type, accountUuid).thenCompose(token ->
            continueChat(new AICredential(type, accountUuid, modelId, token), history, message));
    }

    /**
     * Continues a multi-turn AI conversation with a caller-resolved credential, which is how the
     * console talks to the AI: its model and token come from {@code config.yml} on every message.
     *
     * @param credential The identity, model, and token the conversation runs with.
     * @param history    The prior conversation turns, oldest first; may be empty for a new chat.
     * @param message    The new user message continuing the conversation.
     * @return A CompletableFuture containing the AI's reply.
     */
    public CompletableFuture<AIResponse> continueChat(AICredential credential, List<ChatMessage> history, String message) {
        if (credential == null || credential.token() == null || credential.token().isBlank()) {
            return CompletableFuture.completedFuture(new AIResponse(MISSING_TOKEN_ERROR, 0, 0, 0));
        }
        List<ChatMessage> priorTurns = (history == null) ? Collections.emptyList() : List.copyOf(history);
        return this.platforms.openRouter().thenCompose(platform ->
            this.workflow.continueChat(platform, credential.modelId(), AccountManager.toAccount(credential, platform.id()), priorTurns, message));
    }

    /**
     * Continues a multi-turn conversation like {@link #continueChat}, but runs the full tool
     * workflow so the AI can call tools while answering. The prior turns and the new message are
     * folded into a single prompt that is sent through {@link #sendPrompt}, so category selection,
     * tool selection, tool execution and the final summary all see the conversation context. The
     * caller keeps its own conversation memory (recording the new message and the reply), exactly
     * as with {@link #continueChat}; the only difference is that tools are now available.
     *
     * @param accountType The type of account (for example {@code player} or {@code console}).
     * @param accountUuid The UUID of the account.
     * @param modelId     The ID of the AI model.
     * @param history     The prior conversation turns, oldest first; may be empty for a new chat.
     * @param message     The new user message continuing the conversation.
     * @return A CompletableFuture containing the AI's reply.
     */
    public CompletableFuture<AIResponse> continueChatWithTools(String accountType, String accountUuid, String modelId, List<ChatMessage> history, String message) {
        return sendPrompt(accountType, accountUuid, modelId, ConversationComposer.compose(history, message));
    }

    /**
     * Continues a conversation with tools like
     * {@link #continueChatWithTools(String, String, String, List, String)}, and passes the
     * manager's progress reports to a listener.
     *
     * @param accountType The type of account.
     * @param accountUuid The UUID of the account.
     * @param modelId     The ID of the AI model.
     * @param history     The prior conversation turns, oldest first; may be empty for a new chat.
     * @param message     The new user message continuing the conversation.
     * @param progress    Receives each progress report; may be null.
     * @return A CompletableFuture containing the AI's reply.
     */
    public CompletableFuture<AIResponse> continueChatWithTools(String accountType, String accountUuid, String modelId, List<ChatMessage> history, String message, Consumer<String> progress) {
        return sendPrompt(accountType, accountUuid, modelId, ConversationComposer.compose(history, message), progress);
    }

    /**
     * Continues a multi-turn conversation with tools using a caller-resolved credential, the
     * console's path into chat mode.
     *
     * @param credential The identity, model, and token the conversation runs with.
     * @param history    The prior conversation turns, oldest first; may be empty for a new chat.
     * @param message    The new user message continuing the conversation.
     * @return A CompletableFuture containing the AI's reply.
     */
    public CompletableFuture<AIResponse> continueChatWithTools(AICredential credential, List<ChatMessage> history, String message) {
        return sendPrompt(credential, ConversationComposer.compose(history, message), null, null);
    }

    /**
     * Continues a conversation with tools using a caller-resolved credential, and passes the
     * manager's progress reports to a listener.
     *
     * @param credential The identity, model, and token the conversation runs with.
     * @param history    The prior conversation turns, oldest first; may be empty for a new chat.
     * @param message    The new user message continuing the conversation.
     * @param progress   Receives each progress report; may be null.
     * @return A CompletableFuture containing the AI's reply.
     */
    public CompletableFuture<AIResponse> continueChatWithTools(AICredential credential, List<ChatMessage> history, String message, Consumer<String> progress) {
        return sendPrompt(credential, ConversationComposer.compose(history, message), null, progress);
    }

    /**
     * Asks the AI which of the candidate tools fit a prompt, in one cheap call.
     *
     * <p>Only the candidates' names and descriptions are sent, never their JSON
     * schemas, so the whole suggestion costs a single request no matter how
     * many tools are offered. The account answers with its own token, on the
     * model its active session selected, falling back to the configured
     * default model when it has no session of its own — which is the case for
     * the console, whose credential lives in {@code config.yml}.</p>
     *
     * <p>This is advisory and never changes anything: the caller decides what
     * to do with the names. It is also best effort — no model, no token, or any
     * failure resolves to an empty list rather than an exceptional future, so a
     * suggestion can never break the operation it was offered alongside.</p>
     *
     * @param account    The account whose token authorizes the call.
     * @param prompt     The prompt the candidates are matched against.
     * @param candidates The tools to consider; an empty list resolves to an empty result.
     * @return A future resolving to the names of the fitting tools, in candidate order.
     */
    public CompletableFuture<List<String>> suggestTools(AIAccount account, String prompt, List<AITool> candidates) {
        List<AITool> offered = (candidates == null) ? Collections.emptyList() : List.copyOf(candidates);
        if (account == null || offered.isEmpty() || account.token() == null || account.token().isBlank()) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }

        return this.accounts.resolveModel(account.accountType(), account.accountUuid()).thenCompose(modelId -> {
            if (modelId == null || modelId.isBlank()) {
                return CompletableFuture.completedFuture(Collections.<String>emptyList());
            }

            return this.platforms.openRouter().thenCompose(platform ->
                    this.workflow.suggestTools(platform, modelId, account, prompt, offered));
        }).exceptionally(e -> Collections.emptyList());
    }

    /**
     * Sends a prompt to the AI restricted to a specific set of tools, using a dynamic account provider.
     * This is a convenience overload that delegates to the full implementation without an interceptor.
     *
     * @param provider The dynamic account provider instance.
     * @param modelId  The ID of the AI model.
     * @param prompt   The user's input prompt.
     * @param tools    The explicit set of tools the AI is allowed to use.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPromptWithTools(IAIAccountProvider provider, String modelId, String prompt, List<AITool> tools) {
        return sendPromptWithTools(provider.getAccountType(), provider.getAccountUuid(), modelId, prompt, tools, (BiFunction<AIAccount, String, String>) null);
    }

    /**
     * Sends a prompt to the AI restricted to a specific set of tools.
     * This is a convenience overload that delegates to the full implementation without an interceptor.
     *
     * @param accountType The type of account.
     * @param accountUuid The UUID of the account.
     * @param modelId     The ID of the AI model.
     * @param prompt      The user's input prompt.
     * @param tools       The explicit set of tools the AI is allowed to use.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPromptWithTools(String accountType, String accountUuid, String modelId, String prompt, List<AITool> tools) {
        return sendPromptWithTools(accountType, accountUuid, modelId, prompt, tools, (BiFunction<AIAccount, String, String>) null);
    }

    /**
     * Sends a tool-restricted prompt like
     * {@link #sendPromptWithTools(String, String, String, String, List)}, and passes the
     * manager's progress reports to a listener.
     *
     * @param accountType The type of account.
     * @param accountUuid The UUID of the account.
     * @param modelId     The ID of the AI model.
     * @param prompt      The user's input prompt.
     * @param tools       The explicit set of tools the agents are allowed to use.
     * @param progress    Receives each progress report; may be null.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPromptWithTools(String accountType, String accountUuid, String modelId, String prompt, List<AITool> tools, Consumer<String> progress) {
        String type = AccountManager.normalize(accountType);
        return resolveApiKey(type, accountUuid).thenCompose(token ->
            sendPromptWithTools(new AICredential(type, accountUuid, modelId, token), prompt, tools, null, progress));
    }

    /**
     * Sends a prompt to the AI restricted to a specific, caller-provided set of tools.
     * <p>
     * Unlike {@link #sendPrompt}, this method bypasses the automatic category selection step,
     * so the AI never decides which tool set to use. Instead, the AI may only choose from the
     * exact tools supplied here. The provided tools do not need to be registered beforehand,
     * which makes this ideal for isolating and testing the tools of another plugin.
     *
     * @param accountType           The type of account.
     * @param accountUuid           The UUID of the account.
     * @param modelId               The ID of the AI model.
     * @param prompt                The user's input prompt.
     * @param tools                 The explicit set of tools the AI is allowed to use.
     * @param preSummaryInterceptor A function to intercept and modify tool results before sending to the AI.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPromptWithTools(String accountType, String accountUuid, String modelId, String prompt, List<AITool> tools, BiFunction<AIAccount, String, String> preSummaryInterceptor) {
        String type = AccountManager.normalize(accountType);
        return resolveApiKey(type, accountUuid).thenCompose(token ->
            sendPromptWithTools(new AICredential(type, accountUuid, modelId, token), prompt, tools, preSummaryInterceptor));
    }

    /**
     * Sends a tool-restricted prompt with a caller-resolved credential, the path taken by the
     * console and by the automated tester, whose model and token both come from {@code config.yml}.
     *
     * @param credential            The identity, model, and token the prompt runs with.
     * @param prompt                The user's input prompt.
     * @param tools                 The explicit set of tools the AI is allowed to use.
     * @param preSummaryInterceptor A function to intercept and modify tool results before sending to the AI.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPromptWithTools(AICredential credential, String prompt, List<AITool> tools, BiFunction<AIAccount, String, String> preSummaryInterceptor) {
        return sendPromptWithTools(credential, prompt, tools, preSummaryInterceptor, null);
    }

    /**
     * Sends a tool-restricted prompt with a caller-resolved credential, and passes the
     * manager's progress reports to a listener.
     *
     * @param credential            The identity, model, and token the prompt runs with.
     * @param prompt                The user's input prompt.
     * @param tools                 The explicit set of tools the agents are allowed to use.
     * @param preSummaryInterceptor A function to intercept and modify tool results before sending to the AI.
     * @param progress              Receives each progress report; may be null.
     * @return A CompletableFuture containing the final AIResponse.
     */
    public CompletableFuture<AIResponse> sendPromptWithTools(AICredential credential, String prompt, List<AITool> tools, BiFunction<AIAccount, String, String> preSummaryInterceptor, Consumer<String> progress) {
        if (credential == null || credential.token() == null || credential.token().isBlank()) {
            return CompletableFuture.completedFuture(new AIResponse(MISSING_TOKEN_ERROR, 0, 0, 0));
        }
        List<AITool> providedTools = (tools == null) ? Collections.emptyList() : new ArrayList<>(tools);
        return this.platforms.openRouter().thenCompose(platform ->
            this.workflow.runWithTools(platform, credential.modelId(), AccountManager.toAccount(credential, platform.id()), prompt, providedTools, preSummaryInterceptor, progress));
    }

    /**
     * Retrieves every model registered under OpenRouter.
     *
     * @return A CompletableFuture containing a list of models.
     */
    public CompletableFuture<List<AIModel>> getModels() {
        return this.platforms.openRouter().thenCompose(platform -> this.database.getModelsByPlatform(platform.id()));
    }

    /**
     * Shuts down the database connection securely.
     *
     * @return A CompletableFuture representing the shutdown task.
     */
    public CompletableFuture<Void> shutdown() { 
        return this.database.close(); 
    }

    /**
     * One tool call the AI decided to make.
     *
     * @param toolName  The name of the tool to run.
     * @param arguments The arguments the AI supplied, keyed by parameter name.
     */
    public record ToolCall(String toolName, Map<String, Object> arguments) {}
    
    /**
     * The answer an interaction produced, with what it cost.
     *
     * @param content          The answer text shown to the account.
     * @param promptTokens     The tokens the request consumed.
     * @param completionTokens The tokens the answer consumed.
     * @param totalTokens      The two added together, as the platform reported them.
     */
    public record AIResponse(String content, int promptTokens, int completionTokens, int totalTokens) {}

    /**
     * Who a prompt runs as, on which model, and with which key.
     *
     * <p>Which key that is was decided by the caller's type before the
     * credential was built — see {@link #resolveApiKey(String, String)} — so
     * one workflow serves every kind of caller: a player spends their own key,
     * a guild the guild's, and anything running as the server spends
     * {@code agents.token}, which is read from {@code config.yml}
     * on every use and never touches storage.</p>
     *
     * @param accountType The caller type, for example {@value #CALLER_TYPE_PLAYER} or {@value #CALLER_TYPE_SERVER}.
     * @param accountUuid The caller's unique identifier within that type.
     * @param modelId     The OpenRouter model answering the prompt.
     * @param token       The plain text OpenRouter API key authorizing the call.
     */
    public record AICredential(String accountType, String accountUuid, String modelId, String token) {}

    /**
     * Where one caller type's OpenRouter API keys come from.
     *
     * <p>Implemented by a plugin that owns a kind of caller MCAgents does not
     * know about and keeps its keys somewhere else, then handed to
     * {@link #registerCallerType(String, ApiKeySource)}. A type nobody
     * registers needs none of this: it already reads the key stored under its
     * own type and identifier.</p>
     *
     * <p>Must not throw and must not block: return a future, and resolve a
     * caller with no key to a blank string rather than to a failure.</p>
     */
    public interface ApiKeySource {

        /**
         * Resolves the API key one caller's request runs on.
         *
         * @param callerType The caller type this source was registered for.
         * @param callerId   The caller's identifier within that type.
         * @return A future completing with the key, blank when the caller has none.
         */
        CompletableFuture<String> resolve(String callerType, String callerId);
    }

    /**
     * A single turn of an ongoing conversation.
     *
     * @param role    Who spoke: {@code user} for the account's message,
     *                {@code assistant} for the AI's reply.
     * @param content What was said.
     */
    public record ChatMessage(String role, String content) {}

    /**
     * The result of one workflow step, carrying its own token cost so the whole
     * prompt can be accounted for across every step it took.
     *
     * @param <T>              The kind of decision this step produced.
     * @param data             The decision itself.
     * @param promptTokens     The tokens the step's request consumed.
     * @param completionTokens The tokens the step's answer consumed.
     * @param totalTokens      The two added together, as the platform reported them.
     */
    public record AIWorkflowResult<T>(T data, int promptTokens, int completionTokens, int totalTokens) {}

    /**
     * Record representing a registered prompt: an id, the prompt text, and the tool names it
     * should be limited to. An empty tool list means the full auto-selection workflow is used;
     * a non-empty list restricts the AI to those tools, which also makes the entry a
     * tool-specific test.
     *
     * @param id     The prompt id, unique within the registry.
     * @param prompt The prompt text.
     * @param tools  The tool names the prompt is limited to; empty runs the full workflow.
     */
    public record PromptEntry(String id, String prompt, List<String> tools) {
        /**
         * Normalizes the tool list so an entry always carries an immutable
         * list, whether it was built with null, a mutable list, or none.
         */
        public PromptEntry {
            tools = (tools == null) ? List.of() : List.copyOf(tools);
        }
    }

    /**
     * Persistence backend for categories and prompts. Implemented by the platform layer
     * (which owns the concrete file formats), keeping this pure Java module format agnostic.
     */
    public interface StorageBackend {
        /**
         * Persists a newly registered category.
         *
         * @param categoryId  The category id.
         * @param description The description the AI selects the category by.
         */
        void persistCategory(String categoryId, String description);

        /**
         * Persists a newly registered prompt.
         *
         * @param entry The prompt to write.
         */
        void persistPrompt(PromptEntry entry);
    }

    /**
     * Client interface for managing the AI workflow calls and generating summaries.
     */
    public interface IAIWorkflowClient {

        /**
         * Asks the AI which tool categories are relevant to a prompt, in one
         * call, so only those categories' tools are considered afterwards.
         *
         * @param platform   The AI platform to call.
         * @param modelId    The model to call.
         * @param account    The account whose token authorizes the call.
         * @param prompt     The prompt being answered.
         * @param categories The registered categories, keyed by id, with the
         *                   descriptions the AI decides from.
         * @return A future resolving to the selected category ids and the call's token cost.
         */
        CompletableFuture<AIWorkflowResult<List<String>>> decideCategories(AIPlatform platform, String modelId, AIAccount account, String prompt, Map<String, String> categories);

        /**
         * Sends the shortlisted tools with their full bodies and asks the AI
         * which to call and with what arguments.
         *
         * @param platform The AI platform to call.
         * @param modelId  The model to call.
         * @param account  The account whose token authorizes the call.
         * @param prompt   The prompt being answered.
         * @param tools    The shortlisted tools, sent with name, description, and schema.
         * @return A future resolving to the calls the AI wants made — empty when
         *         it has enough to answer — and the call's token cost.
         */
        CompletableFuture<AIWorkflowResult<List<ToolCall>>> decideTools(AIPlatform platform, String modelId, AIAccount account, String prompt, List<AITool> tools);

        /**
         * Asks the AI to turn the accumulated tool results into the answer the
         * account actually sees.
         *
         * @param platform       The AI platform to call.
         * @param modelId        The model to call.
         * @param account        The account whose token authorizes the call.
         * @param originalPrompt The prompt that started the workflow.
         * @param toolResults    Everything the tools returned, as text.
         * @return A future resolving to the final answer and its token cost.
         */
        CompletableFuture<AIResponse> generateFinalSummary(AIPlatform platform, String modelId, AIAccount account, String originalPrompt, String toolResults);

        /**
         * Narrows a candidate tool set down to the ones relevant to the prompt, sending only each
         * tool's name and description (never its JSON schema). This keeps the expensive full tool
         * bodies out of the request until the finalists are known, cutting token usage.
         *
         * <p>The default implementation performs no narrowing (returns every candidate name), so
         * existing clients keep working; {@code MCAgentsAPIClient} overrides it with the real call.</p>
         *
         * @param platform The AI platform.
         * @param modelId  The AI model id.
         * @param account  The account making the request.
         * @param prompt   The user prompt (with any accumulated tool context).
         * @param tools    The candidate tools drawn from the selected categories.
         * @return The names of the tools the AI considers relevant.
         */
        default CompletableFuture<AIWorkflowResult<List<String>>> selectTools(AIPlatform platform, String modelId, AIAccount account, String prompt, List<AITool> tools) {
            List<String> names = new ArrayList<>();
            for (AITool tool : tools) {
                names.add(tool.getName());
            }
            return CompletableFuture.completedFuture(new AIWorkflowResult<>(names, 0, 0, 0));
        }

        /**
         * Continues a multi-turn conversation with the AI, answering the new message in the
         * context of the prior turns.
         *
         * <p>The default implementation folds the prior turns into a plain transcript and reuses
         * {@link #generateFinalSummary}, so existing custom clients keep working;
         * {@code MCAgentsAPIClient} overrides it with a real multi-turn message list carrying
         * OpenRouter prompt-cache breakpoints.</p>
         *
         * @param platform The AI platform.
         * @param modelId  The AI model id.
         * @param account  The account making the request.
         * @param history  The prior conversation turns, oldest first; may be empty.
         * @param message  The new user message continuing the conversation.
         * @return The AI's reply with token usage.
         */
        default CompletableFuture<AIResponse> continueChat(AIPlatform platform, String modelId, AIAccount account, List<ChatMessage> history, String message) {
            StringBuilder transcript = new StringBuilder();
            if (history != null) {
                for (ChatMessage turn : history) {
                    transcript.append("assistant".equalsIgnoreCase(turn.role()) ? "AI: " : "User: ")
                            .append(turn.content()).append("\n");
                }
            }
            String context = transcript.isEmpty()
                    ? "This is the start of the conversation."
                    : "Previous conversation:\n" + transcript;
            return generateFinalSummary(platform, modelId, account, message, context);
        }
    }
}
