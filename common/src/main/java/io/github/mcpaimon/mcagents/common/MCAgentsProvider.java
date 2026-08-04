package io.github.mcpaimon.mcagents.common;

import io.github.mcpaimon.mcagents.api.database.IAIDatabase;
import io.github.mcpaimon.mcagents.api.model.*;
import io.github.mcpaimon.mcagents.api.provider.IAIAccountProvider;
import io.github.mcpaimon.mcagents.common.client.MCAgentsAPIClient;
import io.github.mcpaimon.mcagents.tools.AITool;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BiFunction;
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
 */
public class MCAgentsProvider {
    /**
     * The default account type used if none is specified.
     */
    private static final String DEFAULT_ACCOUNT_TYPE = "player";

    /**
     * The display name the single supported AI platform is stored under.
     */
    public static final String OPENROUTER_NAME = "openrouter";

    /**
     * The base URL of the OpenRouter API, the only endpoint MCAgents calls.
     */
    public static final String OPENROUTER_URL = "https://openrouter.ai/api/v1";

    /**
     * The answer returned when a prompt is sent without a usable token.
     */
    private static final String MISSING_TOKEN_ERROR = "Error: No API token found. Please register your token first.";

    /**
     * The stored OpenRouter platform once it has been resolved, so the row is
     * looked up (or created) once rather than on every prompt. Volatile because
     * workflow callbacks resolve it from several threads.
     */
    private volatile AIPlatform openRouterPlatform;

    /**
     * The model answering for an account that has not selected one of its own;
     * set by the platform layer from {@code openrouter.models} in the
     * configuration. Blank until then, which simply means no fallback exists.
     */
    private volatile String defaultModelId = "";

    /**
     * The maximum number of tool execution iterations allowed per prompt to prevent infinite loops.
     */
    private final int maxWorkflowIterations;
    
    /**
     * The storage backend every persistence call is delegated to.
     *
     * <p>Deliberately private: no module outside {@code common} ever holds an
     * {@link IAIDatabase}, so the concrete backends stay unreachable and this
     * class is the only way to persistence.</p>
     */
    private final IAIDatabase database;

    /**
     * The client every call to an AI platform goes through.
     *
     * <p>Owned here rather than passed in per call, so the workflow methods
     * take only the arguments that describe the request and no caller needs to
     * know which client implementation is in use.</p>
     */
    private final IAIWorkflowClient workflowClient;

    /**
     * A thread-safe map storing registered AI tools by their names.
     */
    private final Map<String, AITool> registeredTools = new ConcurrentHashMap<>();
    
    /**
     * A thread-safe map storing registered tool categories and their descriptions.
     */
    private final Map<String, String> registeredCategories = new ConcurrentHashMap<>();

    /**
     * A thread-safe map of reusable prompts (backing {@code prompts.json}), keyed by id.
     * Entries that name tools are limited to those tools when run (which also makes them
     * usable as tool-specific tests); entries without tools use the full workflow.
     */
    private final Map<String, PromptEntry> prompts = new ConcurrentHashMap<>();

    /**
     * Optional persistence backend. When set, newly registered categories and prompts are
     * written back to disk. Kept as an SPI so the pure Java layer never touches platform
     * file formats directly.
     */
    private volatile StorageBackend storageBackend;

    /**
     * The AES secret key specification used for encrypting and decrypting tokens.
     */
    private final SecretKeySpec secretKey;

    /**
     * Secure random instance for generating Initialization Vectors (IV).
     */
    private final SecureRandom secureRandom;

    /**
     * Logger for all console output. Supplied by the platform so messages carry the plugin's own
     * name prefix, instead of hand-writing {@code [MCAgents]} into each message.
     */
    private final Logger logger;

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
        this.workflowClient = Objects.requireNonNull(workflowClient, "workflowClient");
        this.secretKey = generateEncryptionKey(tokenSecret);
        this.secureRandom = new SecureRandom();
        this.maxWorkflowIterations = maxWorkflowIterations;
        this.logger = (logger != null) ? logger : Logger.getLogger("MCAgents");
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
     *                              {@code mongodb}, or {@code api}.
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
        return new MCAgentsProvider(DatabaseFactory.create(type, options), new MCAgentsAPIClient(), tokenSecret, maxWorkflowIterations, logger);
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
     * Generates a valid AES 256-bit SecretKeySpec from the provided string using SHA-256 hash.
     *
     * @param secret The secret string to generate the key from.
     * @return The generated SecretKeySpec.
     */
    private SecretKeySpec generateEncryptionKey(String secret) {
        try {
            if (secret == null || secret.isBlank()) {
                secret = "default_fallback_secret_do_not_use_in_prod";
            }
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] key = sha.digest(secret.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(key, "AES");
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate encryption key", e);
        }
    }

    /**
     * Encrypts the provided string using AES/CBC/PKCS5Padding with a random IV.
     * The result is a Base64 string containing both the IV and the ciphertext.
     *
     * @param strToEncrypt The plain text token to encrypt.
     * @return The Base64 encoded encrypted token with IV.
     */
    private String encrypt(String strToEncrypt) {
        if (strToEncrypt == null || strToEncrypt.isBlank()) return strToEncrypt;
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            byte[] iv = new byte[16];
            secureRandom.nextBytes(iv);
            IvParameterSpec ivParameterSpec = new IvParameterSpec(iv);
            
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, ivParameterSpec);
            byte[] encrypted = cipher.doFinal(strToEncrypt.getBytes(StandardCharsets.UTF_8));
            
            // Combine IV and encrypted data
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            
            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            this.logger.warning("Error while encrypting token: " + e.getMessage());
            return strToEncrypt;
        }
    }

    /**
     * Decrypts the provided string using AES/CBC/PKCS5Padding.
     * Extracts the IV from the first 16 bytes of the decoded Base64 string.
     *
     * @param strToDecrypt The encrypted Base64 string.
     * @return The decrypted plain text token.
     */
    private String decrypt(String strToDecrypt) {
        if (strToDecrypt == null || strToDecrypt.isBlank()) return strToDecrypt;
        try {
            byte[] decoded = Base64.getDecoder().decode(strToDecrypt);
            
            if (decoded.length < 16) {
                return strToDecrypt; // Not long enough to contain an IV, likely a plaintext fallback
            }
            
            byte[] iv = new byte[16];
            System.arraycopy(decoded, 0, iv, 0, 16);
            IvParameterSpec ivParameterSpec = new IvParameterSpec(iv);
            
            byte[] encrypted = new byte[decoded.length - 16];
            System.arraycopy(decoded, 16, encrypted, 0, encrypted.length);
            
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey, ivParameterSpec);
            
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception e) {
            // Failsafe: return original string if decryption fails (e.g., legacy plain text token)
            return strToDecrypt;
        }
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
        AIPlatform cached = this.openRouterPlatform;
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }
        return this.database.getAllPlatforms().thenCompose(platforms -> {
            Optional<AIPlatform> existing = platforms.stream()
                    .filter(p -> OPENROUTER_NAME.equalsIgnoreCase(p.displayName()))
                    .findFirst();
            if (existing.isPresent()) {
                this.openRouterPlatform = existing.get();
                return CompletableFuture.completedFuture(existing.get());
            }
            return this.database.createPlatform(OPENROUTER_NAME, OPENROUTER_URL).thenApply(created -> {
                this.openRouterPlatform = created;
                return created;
            });
        });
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
        this.defaultModelId = (modelId == null) ? "" : modelId;
    }

    /**
     * Gets the model used by an account that has not selected one of its own.
     *
     * @return The fallback model identifier, blank when none is configured.
     */
    public String getDefaultModel() {
        return this.defaultModelId;
    }

    /**
     * Registers a model offered by OpenRouter.
     *
     * @param modelId The identifier of the AI model, as OpenRouter names it.
     * @return A CompletableFuture containing the newly created AIModel object.
     */
    public CompletableFuture<AIModel> registerModel(String modelId) {
        return getOpenRouterPlatform().thenCompose(platform -> this.database.createModel(platform.id(), modelId));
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
        String encryptedToken = encrypt(token);
        return getOpenRouterPlatform().thenCompose(platform ->
            this.database.createOrUpdateAccount(accountType, accountUuid, platform.id(), encryptedToken)
                .thenApply(acc -> new AIAccount(
                    acc.accountType(),
                    acc.accountUuid(),
                    acc.platformId(),
                    decrypt(acc.token()),
                    acc.createdAt(),
                    acc.updatedAt()
                )));
    }

    /**
     * Fetches an existing AI account from the database and decrypts its token.
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @return A CompletableFuture containing an Optional AIAccount.
     */
    public CompletableFuture<Optional<AIAccount>> fetchAccount(String accountType, String accountUuid) {
        return getOpenRouterPlatform().thenCompose(platform ->
            this.database.getAccount(accountType, accountUuid, platform.id()).thenApply(opt -> {
                if (opt.isPresent()) {
                    AIAccount acc = opt.get();
                    return Optional.of(new AIAccount(
                        acc.accountType(),
                        acc.accountUuid(),
                        acc.platformId(),
                        decrypt(acc.token()),
                        acc.createdAt(),
                        acc.updatedAt()
                    ));
                }
                return opt;
            }));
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
        return getOpenRouterPlatform().thenCompose(platform ->
            this.database.setActiveSession(accountType, accountUuid, platform.id(), modelId));
    }

    /**
     * Retrieves the current active AI session for an account.
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @return A CompletableFuture containing an Optional AIActiveSession.
     */
    public CompletableFuture<Optional<AIActiveSession>> getActiveSession(String accountType, String accountUuid) {
        return this.database.getActiveSession(accountType, accountUuid);
    }

    /**
     * Creates and registers a new tool category. 
     * Prevents duplicate registration and prints a warning message if it already exists.
     *
     * @param categoryId  The unique identifier of the category.
     * @param description A brief description of the category.
     */
    public void createCategory(String categoryId, String description) {
        if (this.registeredCategories.containsKey(categoryId)) {
            this.logger.info("Category '" + categoryId + "' is already registered.");
            return;
        }
        this.registeredCategories.put(categoryId, description);
    }

    /**
     * Retrieves all registered tool categories.
     *
     * @return A copy of the map containing all category IDs and their descriptions.
     */
    public Map<String, String> getAllCategories() {
        return new HashMap<>(this.registeredCategories);
    }

    /**
     * Sets the persistence backend used to write categories and prompts back to disk.
     * When left unset the provider keeps everything in memory only.
     *
     * @param storageBackend The backend implementation, or {@code null} to disable persistence.
     */
    public void setStorageBackend(StorageBackend storageBackend) {
        this.storageBackend = storageBackend;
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
        if (categoryId == null || categoryId.isBlank()) {
            return false;
        }
        if (this.registeredCategories.putIfAbsent(categoryId, description) != null) {
            this.logger.info("Category '" + categoryId + "' already exists; registration skipped.");
            return false;
        }
        StorageBackend backend = this.storageBackend;
        if (backend != null) {
            backend.persistCategory(categoryId, description);
        }
        return true;
    }

    /**
     * Registers a prompt in memory only, without persisting it. Used when loading
     * {@code prompts.json} from disk so re-reading the file does not rewrite it.
     *
     * @param entry The prompt entry to load.
     * @return {@code true} if the prompt was newly added, {@code false} if the id already existed.
     */
    public boolean loadPrompt(PromptEntry entry) {
        return entry != null && this.prompts.putIfAbsent(entry.id(), entry) == null;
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
        if (id == null || id.isBlank()) {
            return false;
        }
        PromptEntry entry = new PromptEntry(id, prompt, tools == null ? List.of() : List.copyOf(tools));
        if (this.prompts.putIfAbsent(id, entry) != null) {
            this.logger.info("Prompt '" + id + "' already exists; registration skipped.");
            return false;
        }
        StorageBackend backend = this.storageBackend;
        if (backend != null) {
            backend.persistPrompt(entry);
        }
        return true;
    }

    /**
     * Clears the in-memory prompt registry so it can be reloaded from disk.
     */
    public void clearPrompts() {
        this.prompts.clear();
    }

    /**
     * Looks a registered prompt up by its id.
     *
     * @param id The prompt id.
     * @return The prompt registered under that id, or {@code null} when none is.
     */
    public PromptEntry getPrompt(String id) {
        return this.prompts.get(id);
    }

    /**
     * Lists the ids of every registered prompt.
     *
     * @return A snapshot of the ids, unaffected by later registrations.
     */
    public List<String> getPromptIds() {
        return new ArrayList<>(this.prompts.keySet());
    }

    /**
     * Lists every registered prompt.
     *
     * @return A snapshot of the entries, unaffected by later registrations.
     */
    public List<PromptEntry> getPromptEntries() {
        return new ArrayList<>(this.prompts.values());
    }

    /**
     * Splits a comma-separated tool list into trimmed, non-empty tool names.
     *
     * @param raw The raw comma-separated tool names, possibly {@code null} or blank.
     * @return The parsed tool names; empty when none are given.
     */
    public static List<String> parseToolList(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> tools = new ArrayList<>(Arrays.asList(raw.split(",")));
        tools.replaceAll(String::trim);
        tools.removeIf(String::isBlank);
        return tools;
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
        PromptEntry existing = this.prompts.get(id);
        if (existing == null) {
            return false;
        }
        PromptEntry updated = new PromptEntry(id, existing.prompt(), tools);
        this.prompts.put(id, updated);
        StorageBackend backend = this.storageBackend;
        if (backend != null) {
            backend.persistPrompt(updated);
        }
        return true;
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
        String toolName = tool.getName();
        
        if (this.registeredTools.containsKey(toolName)) {
            this.logger.warning("Registration skipped: tool '" + toolName + "' is already registered.");
            return;
        }
        
        this.registeredTools.put(toolName, tool); 
    }

    /**
     * Retrieves all registered AI tools.
     *
     * @return A list of all registered AITool instances.
     */
    public List<AITool> getAllRegisteredTools() { return new ArrayList<>(this.registeredTools.values()); }

    /**
     * Retrieves a registered AI tool by its name.
     *
     * @param toolName The name of the tool.
     * @return The registered tool, or {@code null} if no tool with that name is registered.
     */
    public AITool getRegisteredTool(String toolName) { return this.registeredTools.get(toolName); }
    
    /**
     * Executes a specific AI tool by its name with the provided arguments.
     *
     * @param toolName  The name of the tool to execute.
     * @param arguments The arguments to pass to the tool.
     * @param account   The account initiating the tool execution.
     * @return A CompletableFuture containing the string result of the execution.
     */
    public CompletableFuture<String> executeToolCall(String toolName, Map<String, Object> arguments, AIAccount account) {
        AITool tool = registeredTools.get(toolName);
        if (tool == null) {
            return CompletableFuture.completedFuture("Error: Unknown Tool '" + toolName + "'");
        }
        return tool.execute(arguments, account);
    }

    /**
     * Executes a specific AI tool by its name, resolving it from a caller-provided lookup first
     * and falling back to the globally registered tools if not found.
     * This allows executing tools that have not been registered (e.g. when testing another plugin).
     *
     * @param toolName   The name of the tool to execute.
     * @param arguments  The arguments to pass to the tool.
     * @param account    The account initiating the tool execution.
     * @param toolLookup A lookup of explicitly provided tools, keyed by name.
     * @return A CompletableFuture containing the string result of the execution.
     */
    private CompletableFuture<String> executeToolCall(String toolName, Map<String, Object> arguments, AIAccount account, Map<String, AITool> toolLookup) {
        AITool tool = toolLookup.get(toolName);
        if (tool == null) {
            tool = registeredTools.get(toolName);
        }
        if (tool == null) {
            return CompletableFuture.completedFuture("Error: Unknown Tool '" + toolName + "'");
        }
        return tool.execute(arguments, account);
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
        return getOpenRouterPlatform().thenCompose(platform ->
            this.database.insertLog(accountType, accountUuid, platform.id(), modelId, chatHistory, tokenTotalUsage));
    }

    /**
     * Resolves the credential an account's own prompts run with: the token it
     * stored and the model its active session selected.
     *
     * <p>Used for accounts whose credential lives in storage — players and any
     * third party owner. The console does not go through here: its model and
     * token are read from the plugin configuration and passed in as a
     * credential built by the caller.</p>
     *
     * <p>An account that has not selected a model runs on the configured
     * default, so resolving to empty means there is no model at all: none
     * selected and none configured. A missing token still resolves, carrying a
     * blank token, so the caller can tell "no model" apart from "no token".</p>
     *
     * @param accountType The type of the account.
     * @param accountUuid The unique identifier of the account owner.
     * @return A future completing with the credential, or empty when no model can be resolved.
     */
    public CompletableFuture<Optional<AICredential>> resolveCredential(String accountType, String accountUuid) {
        String type = (accountType == null || accountType.isBlank()) ? DEFAULT_ACCOUNT_TYPE : accountType;
        return getActiveSession(type, accountUuid).thenCompose(sessionOpt -> {
            String modelId = sessionOpt.map(AIActiveSession::modelId).orElse(this.defaultModelId);
            if (modelId == null || modelId.isBlank()) {
                return CompletableFuture.completedFuture(Optional.<AICredential>empty());
            }
            return fetchAccount(type, accountUuid).thenApply(accountOpt -> Optional.of(new AICredential(
                    type,
                    accountUuid,
                    modelId,
                    accountOpt.map(AIAccount::token).orElse(""))));
        });
    }

    /**
     * Builds the account object a workflow hands to its tools from a resolved
     * credential.
     *
     * <p>The token is carried in memory only: a credential the caller resolved
     * itself (the console's, read from the configuration) is never written
     * back to storage by this path.</p>
     */
    private static AIAccount toAccount(AICredential credential, int platformId) {
        Instant now = Instant.now();
        return new AIAccount(credential.accountType(), credential.accountUuid(), platformId, credential.token(), now, now);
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
        return sendPrompt(provider.getAccountType(), provider.getAccountUuid(), modelId, prompt, null);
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
        return sendPrompt(accountType, accountUuid, modelId, prompt, null);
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
        String type = (accountType == null || accountType.isBlank()) ? DEFAULT_ACCOUNT_TYPE : accountType;
        return this.fetchAccount(type, accountUuid).thenCompose(accountOpt ->
            sendPrompt(new AICredential(type, accountUuid, modelId, accountOpt.map(AIAccount::token).orElse("")), prompt, preSummaryInterceptor));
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
        if (credential == null || credential.token() == null || credential.token().isBlank()) {
            return CompletableFuture.completedFuture(new AIResponse(MISSING_TOKEN_ERROR, 0, 0, 0));
        }
        return getOpenRouterPlatform().thenCompose(platform ->
            executeWorkflowLoop(platform, credential.modelId(), toAccount(credential, platform.id()), prompt, "", 0, preSummaryInterceptor, 0, 0, 0));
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
        String type = (accountType == null || accountType.isBlank()) ? DEFAULT_ACCOUNT_TYPE : accountType;
        return this.fetchAccount(type, accountUuid).thenCompose(accountOpt ->
            continueChat(new AICredential(type, accountUuid, modelId, accountOpt.map(AIAccount::token).orElse("")), history, message));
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
        return getOpenRouterPlatform().thenCompose(platform ->
            this.workflowClient.continueChat(platform, credential.modelId(), toAccount(credential, platform.id()), priorTurns, message));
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
        return sendPrompt(accountType, accountUuid, modelId, composeConversation(history, message));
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
        return sendPrompt(credential, composeConversation(history, message), null);
    }

    /**
     * Folds prior conversation turns and the new message into a single prompt for the tool
     * workflow. Turns are rendered with the same {@code User:} / {@code AI:} convention the chat
     * log uses. With no history the message is returned unchanged, so a fresh chat behaves like a
     * plain ask.
     *
     * @param history The prior conversation turns, oldest first; may be null or empty.
     * @param message The new user message.
     * @return The composed prompt carrying the conversation context.
     */
    private static String composeConversation(List<ChatMessage> history, String message) {
        if (history == null || history.isEmpty()) {
            return message;
        }
        StringBuilder conversation = new StringBuilder(
                "Continue this conversation. Use tools when they help answer the latest user message.\n\nConversation so far:\n");
        for (ChatMessage turn : history) {
            String speaker = "assistant".equals(turn.role()) ? "AI" : "User";
            conversation.append(speaker).append(": ").append(turn.content()).append('\n');
        }
        conversation.append("\nLatest user message:\n").append(message);
        return conversation.toString();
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

        return getActiveSession(account.accountType(), account.accountUuid()).thenCompose(sessionOpt -> {
            String modelId = sessionOpt.map(AIActiveSession::modelId).orElse(this.defaultModelId);
            if (modelId == null || modelId.isBlank()) {
                return CompletableFuture.completedFuture(Collections.<String>emptyList());
            }

            return getOpenRouterPlatform().thenCompose(platform -> this.workflowClient
                    .selectTools(platform, modelId, account, prompt, offered)
                    .thenApply(result -> {
                        List<String> selected = result.data();
                        if (selected == null || selected.isEmpty()) {
                            return Collections.<String>emptyList();
                        }
                        // Keep candidate order and drop anything the AI invented.
                        List<String> fitting = new ArrayList<>();
                        for (AITool candidate : offered) {
                            if (selected.contains(candidate.getName())) {
                                fitting.add(candidate.getName());
                            }
                        }
                        return fitting;
                    }));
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
        return sendPromptWithTools(provider.getAccountType(), provider.getAccountUuid(), modelId, prompt, tools, null);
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
        return sendPromptWithTools(accountType, accountUuid, modelId, prompt, tools, null);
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
        String type = (accountType == null || accountType.isBlank()) ? DEFAULT_ACCOUNT_TYPE : accountType;
        return this.fetchAccount(type, accountUuid).thenCompose(accountOpt ->
            sendPromptWithTools(new AICredential(type, accountUuid, modelId, accountOpt.map(AIAccount::token).orElse("")), prompt, tools, preSummaryInterceptor));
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
        if (credential == null || credential.token() == null || credential.token().isBlank()) {
            return CompletableFuture.completedFuture(new AIResponse(MISSING_TOKEN_ERROR, 0, 0, 0));
        }
        List<AITool> providedTools = (tools == null) ? Collections.emptyList() : new ArrayList<>(tools);
        return getOpenRouterPlatform().thenCompose(platform ->
            executeWorkflowLoopWithTools(platform, credential.modelId(), toAccount(credential, platform.id()), prompt, providedTools, "", 0, preSummaryInterceptor, 0, 0, 0));
    }

    /**
     * Recursively handles the multi-step workflow allowing the AI to autonomously decide when to stop calling tools.
     */
    private CompletableFuture<AIResponse> executeWorkflowLoop(
            AIPlatform platform, String modelId, AIAccount account, String originalPrompt, 
            String accumulatedToolResults, int currentIteration, 
            BiFunction<AIAccount, String, String> preSummaryInterceptor, 
            int accumulatedPromptTokens, int accumulatedCompletionTokens, int accumulatedTotalTokens) {

        // Force termination if the iteration limit is reached to prevent infinite loops
        if (currentIteration >= this.maxWorkflowIterations) {
            return finalizeWorkflow(platform, modelId, account, originalPrompt, accumulatedToolResults, preSummaryInterceptor, accumulatedPromptTokens, accumulatedCompletionTokens, accumulatedTotalTokens);
        }

        // Provide context to the AI so it knows what has already been executed
        String decisionPrompt = originalPrompt;
        if (!accumulatedToolResults.isEmpty()) {
            decisionPrompt = originalPrompt + "\n\n--- Context from previous tool actions ---\n" + accumulatedToolResults + "\n-----------------------------------\nBased on the results above, do you need to execute more tools to fully answer the original prompt? If the information is sufficient, return an empty tool call list.";
        }
        
        final String finalDecisionPrompt = decisionPrompt;
        
        // Step 1: AI selects, in a single call, every category relevant to the prompt.
        return this.workflowClient.decideCategories(platform, modelId, account, finalDecisionPrompt, this.getAllCategories()).thenCompose(categoryResult -> {
            List<AITool> categoryTools = new ArrayList<>();
            List<String> selectedCategories = categoryResult.data();

            if (selectedCategories != null && !selectedCategories.isEmpty()) {
                for (AITool tool : this.getAllRegisteredTools()) {
                    boolean hasMatchingCategory = tool.getCategories().stream().anyMatch(selectedCategories::contains);
                    if (hasMatchingCategory) {
                        categoryTools.add(tool);
                    }
                }
            }

            int afterCategoryPromptTokens = accumulatedPromptTokens + categoryResult.promptTokens();
            int afterCategoryCompletionTokens = accumulatedCompletionTokens + categoryResult.completionTokens();
            int afterCategoryTotalTokens = accumulatedTotalTokens + categoryResult.totalTokens();

            // No category matched any tool: nothing to run, so answer directly.
            if (categoryTools.isEmpty()) {
                String finalResults = accumulatedToolResults.isEmpty() ? "No tools were used." : accumulatedToolResults;
                return finalizeWorkflow(platform, modelId, account, originalPrompt, finalResults, preSummaryInterceptor, afterCategoryPromptTokens, afterCategoryCompletionTokens, afterCategoryTotalTokens);
            }

            // Step 2: Narrow the candidate tools using only their names and descriptions (no JSON
            // schema), so the expensive full tool bodies are only sent for the finalists.
            return this.workflowClient.selectTools(platform, modelId, account, finalDecisionPrompt, categoryTools).thenCompose(nameResult -> {
                List<String> selectedNames = nameResult.data();
                List<AITool> selectedTools = new ArrayList<>();
                if (selectedNames != null && !selectedNames.isEmpty()) {
                    for (AITool tool : categoryTools) {
                        if (selectedNames.contains(tool.getName())) {
                            selectedTools.add(tool);
                        }
                    }
                }

                int afterSelectPromptTokens = afterCategoryPromptTokens + nameResult.promptTokens();
                int afterSelectCompletionTokens = afterCategoryCompletionTokens + nameResult.completionTokens();
                int afterSelectTotalTokens = afterCategoryTotalTokens + nameResult.totalTokens();

                // The narrowing found nothing relevant: answer directly instead of sending full bodies.
                if (selectedTools.isEmpty()) {
                    String finalResults = accumulatedToolResults.isEmpty() ? "No tools were used." : accumulatedToolResults;
                    return finalizeWorkflow(platform, modelId, account, originalPrompt, finalResults, preSummaryInterceptor, afterSelectPromptTokens, afterSelectCompletionTokens, afterSelectTotalTokens);
                }

                // Step 3 (final selection): send the full bodies (name, description, JSON schema) of
                // only the selected tools so the AI can produce concrete tool calls with arguments.
                return this.workflowClient.decideTools(platform, modelId, account, finalDecisionPrompt, selectedTools).thenCompose(toolResult -> {
                    List<ToolCall> toolCalls = toolResult.data();

                    int newPromptTokens = afterSelectPromptTokens + toolResult.promptTokens();
                    int newCompletionTokens = afterSelectCompletionTokens + toolResult.completionTokens();
                    int newTotalTokens = afterSelectTotalTokens + toolResult.totalTokens();

                    // Trigger condition: AI decides to stop by not calling any tools
                    if (toolCalls == null || toolCalls.isEmpty()) {
                        String finalResults = accumulatedToolResults.isEmpty() ? "No tools were used." : accumulatedToolResults;
                        return finalizeWorkflow(platform, modelId, account, originalPrompt, finalResults, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens);
                    }

                    // Execute the chosen tools
                    List<CompletableFuture<String>> executionFutures = new ArrayList<>();
                    for (ToolCall call : toolCalls) {
                        CompletableFuture<String> execution = this.executeToolCall(call.toolName(), call.arguments(), account)
                                .thenApply(result -> "Step " + (currentIteration + 1) + " - Tool '" + call.toolName() + "' Result:\n" + result + "\n");
                        executionFutures.add(execution);
                    }

                    // Step 4: Wait for all tools to finish, accumulate results, and loop so the AI can
                    // decide whether it still needs more categories or tools.
                    return CompletableFuture.allOf(executionFutures.toArray(new CompletableFuture[0])).thenCompose(v -> {
                        StringBuilder newResults = new StringBuilder(accumulatedToolResults);
                        for (CompletableFuture<String> f : executionFutures) {
                            newResults.append(f.join());
                        }

                        // Recursive call for the next iteration
                        return executeWorkflowLoop(platform, modelId, account, originalPrompt, newResults.toString(), currentIteration + 1, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens);
                    });
                });
            });
        });
    }

    /**
     * Recursively handles the multi-step workflow using only an explicit, caller-provided set of tools.
     * This mirrors {@link #executeWorkflowLoop} but skips the category selection step entirely,
     * exposing the AI to exactly the tools supplied by the caller.
     */
    private CompletableFuture<AIResponse> executeWorkflowLoopWithTools(
            AIPlatform platform, String modelId, AIAccount account, String originalPrompt,
            List<AITool> providedTools, String accumulatedToolResults, int currentIteration,
            BiFunction<AIAccount, String, String> preSummaryInterceptor,
            int accumulatedPromptTokens, int accumulatedCompletionTokens, int accumulatedTotalTokens) {

        // Force termination if the iteration limit is reached to prevent infinite loops
        if (currentIteration >= this.maxWorkflowIterations) {
            return finalizeWorkflow(platform, modelId, account, originalPrompt, accumulatedToolResults, preSummaryInterceptor, accumulatedPromptTokens, accumulatedCompletionTokens, accumulatedTotalTokens);
        }

        // Provide context to the AI so it knows what has already been executed
        String decisionPrompt = originalPrompt;
        if (!accumulatedToolResults.isEmpty()) {
            decisionPrompt = originalPrompt + "\n\n--- Context from previous tool actions ---\n" + accumulatedToolResults + "\n-----------------------------------\nBased on the results above, do you need to execute more tools to fully answer the original prompt? If the information is sufficient, return an empty tool call list.";
        }

        final String finalDecisionPrompt = decisionPrompt;

        // Build a lookup of the provided tools so they can be executed without prior registration
        Map<String, AITool> toolLookup = new HashMap<>();
        for (AITool tool : providedTools) {
            toolLookup.put(tool.getName(), tool);
        }

        // Skip category selection: let the AI choose only from the explicitly provided tools
        return this.workflowClient.decideTools(platform, modelId, account, finalDecisionPrompt, providedTools).thenCompose(toolResult -> {
            List<ToolCall> toolCalls = toolResult.data();

            int newPromptTokens = accumulatedPromptTokens + toolResult.promptTokens();
            int newCompletionTokens = accumulatedCompletionTokens + toolResult.completionTokens();
            int newTotalTokens = accumulatedTotalTokens + toolResult.totalTokens();

            // Trigger condition: AI decides to stop by not calling any tools
            if (toolCalls == null || toolCalls.isEmpty()) {
                String finalResults = accumulatedToolResults.isEmpty() ? "No tools were used." : accumulatedToolResults;
                return finalizeWorkflow(platform, modelId, account, originalPrompt, finalResults, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens);
            }

            // Execute the chosen tools, resolving them from the provided set
            List<CompletableFuture<String>> executionFutures = new ArrayList<>();
            for (ToolCall call : toolCalls) {
                CompletableFuture<String> execution = this.executeToolCall(call.toolName(), call.arguments(), account, toolLookup)
                        .thenApply(result -> "Step " + (currentIteration + 1) + " - Tool '" + call.toolName() + "' Result:\n" + result + "\n");
                executionFutures.add(execution);
            }

            // Wait for all tools to finish, accumulate results, and loop
            return CompletableFuture.allOf(executionFutures.toArray(new CompletableFuture[0])).thenCompose(v -> {
                StringBuilder newResults = new StringBuilder(accumulatedToolResults);
                for (CompletableFuture<String> f : executionFutures) {
                    newResults.append(f.join());
                }

                // Recursive call for the next iteration
                return executeWorkflowLoopWithTools(platform, modelId, account, originalPrompt, providedTools, newResults.toString(), currentIteration + 1, preSummaryInterceptor, newPromptTokens, newCompletionTokens, newTotalTokens);
            });
        });
    }

    /**
     * Handles the final summary generation process once the workflow loop completes.
     */
    private CompletableFuture<AIResponse> finalizeWorkflow(
            AIPlatform platform, String modelId, AIAccount account, String originalPrompt, 
            String toolResults, BiFunction<AIAccount, String, String> preSummaryInterceptor,
            int promptTokens, int completionTokens, int totalTokens) {
        
        String finalToolResults = toolResults;
        if (preSummaryInterceptor != null) {
            finalToolResults = preSummaryInterceptor.apply(account, finalToolResults);
        }
        
        return this.workflowClient.generateFinalSummary(platform, modelId, account, originalPrompt, finalToolResults).thenApply(finalResponse -> 
            new AIResponse(
                finalResponse.content(),
                promptTokens + finalResponse.promptTokens(),
                completionTokens + finalResponse.completionTokens(),
                totalTokens + finalResponse.totalTokens()
            )
        );
    }

    /**
     * Retrieves every model registered under OpenRouter.
     *
     * @return A CompletableFuture containing a list of models.
     */
    public CompletableFuture<List<AIModel>> getModels() {
        return getOpenRouterPlatform().thenCompose(platform -> this.database.getModelsByPlatform(platform.id()));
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
     * Who a prompt runs as, on which model, and with which token.
     *
     * <p>Where the token comes from is the caller's business, which is what
     * lets one workflow serve both kinds of account: a player's is stored and
     * read back through {@link #resolveCredential(String, String)}, while the
     * console's and the tester's are read from {@code config.yml} on every use
     * and never touch storage.</p>
     *
     * @param accountType The account type, for example {@code player} or {@code console}.
     * @param accountUuid The account's unique identifier within that type.
     * @param modelId     The OpenRouter model answering the prompt.
     * @param token       The plain text OpenRouter token authorizing the call.
     */
    public record AICredential(String accountType, String accountUuid, String modelId, String token) {}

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
