package io.github.mcpaimon.mcagents.common;

import io.github.mcengine.mclibs.api.agent.AgentCredential;
import io.github.mcengine.mclibs.api.agent.AgentReply;
import io.github.mcengine.mclibs.api.agent.AgentRequest;
import io.github.mcengine.mclibs.api.agent.AgentService;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcengine.mclibs.api.agent.PromptLibrary;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.common.account.AccountStore;
import io.github.mcpaimon.mcagents.common.account.ApiKeyResolver;
import io.github.mcpaimon.mcagents.common.central.GlobalQuestions;
import io.github.mcpaimon.mcagents.common.prompt.SavedPrompts;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import io.github.mcpaimon.mcagents.common.workflow.AgentRunner;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * The API of MCAgents, and the only place it is declared. Each function hands
 * over to the class that does the work.
 *
 * <p>MCAgents registers it with Bukkit's services manager while it is enabled,
 * as {@link AgentService} for plugins that only need the MCLibs contract and
 * under its own class for the rest.</p>
 *
 * <p>Every function may be called on any thread, a game thread included. A
 * future completes on a storage or HTTP thread, so go back through a scheduler
 * before you touch the server, and never wait for it on a game thread. A future
 * that is about a caller fails with an {@link IllegalArgumentException} when
 * the caller's identifier is not a UUID, and with the cause when the storage
 * cannot be reached.</p>
 */
public final class MCAgentsProvider implements AgentService {

    private final ProviderSettings settings;
    private final ToolRegistry tools;
    private final CategoryRegistry categories;
    private final SavedPrompts prompts;
    private final OpenRouterPlatform platform;
    private final AccountStore accounts;
    private final ApiKeyResolver keys;
    private final AgentRunner runner;
    private final GlobalQuestions globalQuestions;
    private final AgentDatabase database;

    MCAgentsProvider(ProviderSettings settings, ToolRegistry tools, CategoryRegistry categories, SavedPrompts prompts,
                     OpenRouterPlatform platform, AccountStore accounts, ApiKeyResolver keys, AgentRunner runner,
                     GlobalQuestions globalQuestions, AgentDatabase database) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.tools = Objects.requireNonNull(tools, "tools");
        this.categories = Objects.requireNonNull(categories, "categories");
        this.prompts = Objects.requireNonNull(prompts, "prompts");
        this.platform = Objects.requireNonNull(platform, "platform");
        this.accounts = Objects.requireNonNull(accounts, "accounts");
        this.keys = Objects.requireNonNull(keys, "keys");
        this.runner = Objects.requireNonNull(runner, "runner");
        this.globalQuestions = Objects.requireNonNull(globalQuestions, "globalQuestions");
        this.database = Objects.requireNonNull(database, "database");
    }

    /**
     * Gets the model {@code config.yml} names for a kind of work.
     *
     * @param modality The kind of work.
     * @return The model, blank when none is configured.
     */
    @Override
    public String model(Modality modality) {
        return this.settings.model(modality);
    }

    /**
     * Gets the server's own API key. Never show, log or store it.
     *
     * @return The key, blank when none is configured.
     */
    @Override
    public String token() {
        return this.settings.serverKey();
    }

    /**
     * Gets the address of the OpenRouter compatible API requests go to.
     *
     * @return The address, without a trailing slash.
     */
    @Override
    public String url() {
        return this.settings.url();
    }

    /**
     * Adds a tool category and saves it to {@code categories.json}. A blank or
     * taken id changes nothing.
     *
     * @param id          The category id.
     * @param description When the AI should pick it.
     */
    @Override
    public void registerCategory(String id, String description) {
        this.categories.register(id, description);
    }

    /**
     * Offers a tool to every agent until the server stops. It replaces a tool
     * of the same name. A permission node no plugin declared is declared for
     * everyone when it is the default node of the tool, and for operators when
     * the tool names a node of its own. A person confirms each call of a tool
     * whose {@code needsConfirmation} is true.
     *
     * @param tool The tool.
     */
    @Override
    public void registerTool(AgentTool tool) {
        this.tools.register(tool);
    }

    /**
     * Finds a registered tool.
     *
     * @param name The tool name.
     * @return The tool, empty when none has that name.
     */
    @Override
    public Optional<AgentTool> tool(String name) {
        return this.tools.find(name);
    }

    /**
     * Runs a tool call that waited for a person. A tool that needs a
     * confirmation does not run when the AI calls it: the caller is shown the
     * call and a code that works once, for two minutes.
     *
     * @param caller Who confirms; only the caller the AI acted for can.
     * @param code   The code they were shown.
     * @return A future holding what the tool answered, or a text starting with
     *         {@code Error}. It does not fail.
     */
    public CompletableFuture<String> confirmTool(ToolCaller caller, String code) {
        return this.tools.confirm(caller, code);
    }

    /**
     * Finds what a caller's requests run on.
     *
     * @param caller The caller.
     * @return A future holding the model the caller chose, or else the server
     *         default, and whether a key pays for it; empty when there is no model.
     */
    @Override
    public CompletableFuture<Optional<AgentCredential>> resolveCredential(ToolCaller caller) {
        return this.runner.resolveCredential(caller);
    }

    /**
     * Has an agent answer a request, which may call tools and take minutes.
     *
     * @param request The request.
     * @return A future holding the answer. It fails with a message to show when
     *         no key pays for the request or the AI could not answer. Cancel it,
     *         or give it a timeout, to stop the agents.
     */
    @Override
    public CompletableFuture<AgentReply> send(AgentRequest request) {
        return this.runner.send(request);
    }

    /**
     * Saves a finished conversation, without the API keys written in it.
     *
     * @param caller      The account it was held for.
     * @param model       The model that answered.
     * @param transcript  The conversation as text.
     * @param totalTokens The tokens it used.
     * @return A future that completes once it is stored. It fails when the
     *         model is not registered.
     */
    @Override
    public CompletableFuture<Void> log(ToolCaller caller, String model, String transcript, int totalTokens) {
        return this.accounts.log(caller, model, transcript, totalTokens);
    }

    /**
     * Gets the saved prompts to read. Change them with {@link #createPrompt}
     * and {@link #updatePromptTools}.
     *
     * @return The prompts of the server and of each account.
     */
    @Override
    public PromptLibrary prompts() {
        return this.prompts;
    }

    /**
     * Finds a saved prompt of the server or of an account.
     *
     * @param caller Whose prompt it is.
     * @param id     The prompt id.
     * @return A future holding the prompt, empty when the caller has none with the id.
     */
    public CompletableFuture<Optional<SavedPrompt>> savedPrompt(ToolCaller caller, String id) {
        return this.prompts.find(caller, id);
    }

    /**
     * Saves a new prompt. The server's go to {@code prompts.json} before this
     * returns, an account's to the database. A taken id is never overwritten.
     *
     * @param caller Whose prompt it is.
     * @param prompt The prompt, with an id that is not blank.
     * @return A future holding false when the id is taken. It fails when an
     *         account has too many prompts, or the id or text is not allowed.
     */
    public CompletableFuture<Boolean> createPrompt(ToolCaller caller, SavedPrompt prompt) {
        return this.prompts.create(caller, prompt);
    }

    /**
     * Replaces the tools a saved prompt is limited to.
     *
     * @param caller Whose prompt it is.
     * @param id     The prompt id.
     * @param tools  The tool names; empty for no limit.
     * @return A future holding false when the caller has no such prompt.
     */
    public CompletableFuture<Boolean> updatePromptTools(ToolCaller caller, String id, List<String> tools) {
        return this.prompts.updateTools(caller, id, tools);
    }

    /**
     * Asks the AI which registered tools a prompt may need besides its own, on
     * the caller's key. Nothing is changed.
     *
     * @param caller Who the prompt is for; only tools it may use are suggested.
     * @param prompt The prompt.
     * @return A future holding the tool names, empty when there are none or the
     *         AI could not be asked. It does not fail.
     */
    public CompletableFuture<List<String>> suggestTools(ToolCaller caller, SavedPrompt prompt) {
        return this.runner.suggestTools(caller, prompt);
    }

    /**
     * Stores an account's own API key, encrypted, and replaces the earlier one.
     * The server spends {@code agents.token} whatever is stored for it.
     *
     * @param caller The account.
     * @param key    The key; blank removes it.
     * @return A future that completes once it is stored. It fails when the key
     *         holds a space or a character no key has, or could not be encrypted.
     */
    public CompletableFuture<Void> saveKey(ToolCaller caller, String key) {
        return this.accounts.saveKey(caller, key);
    }

    /**
     * Tells whether a caller has an API key to spend. The key is never handed out.
     *
     * @param caller The caller.
     * @return A future holding false when there is none.
     */
    public CompletableFuture<Boolean> hasKey(ToolCaller caller) {
        return this.keys.hasKey(caller);
    }

    /**
     * Lists the models accounts can choose.
     *
     * @return A future holding the registered models.
     */
    public CompletableFuture<List<String>> models() {
        return this.platform.models();
    }

    /**
     * Registers a model for every account of the server.
     *
     * @param model The OpenRouter model id, in lower case. One that is
     *              registered already is left as it is.
     * @return A future that completes once it is stored.
     */
    public CompletableFuture<Void> addModel(String model) {
        return this.platform.addModel(model);
    }

    /**
     * Chooses the model that answers an account.
     *
     * @param caller The account.
     * @param model  A model exactly as {@link #models} lists it.
     * @return A future that completes once it is stored. It fails when the
     *         model is not registered.
     */
    public CompletableFuture<Void> selectModel(ToolCaller caller, String model) {
        return this.accounts.selectModel(caller, model);
    }

    /**
     * Tells whether the central server's own agent can be asked.
     *
     * @return True only with {@code database.type: central}.
     */
    public boolean hasGlobalAgent() {
        return this.globalQuestions.available();
    }

    /**
     * Asks the central server's own agent, which searches the knowledge of the
     * whole network and the web, on the caller's key and model.
     *
     * @param caller      Who asks and pays.
     * @param question    The complete question.
     * @param includeLogs Whether the answer may use the MCLog log of the whole
     *                    network. Only true for someone who may read that log.
     * @return A future holding the answer with its sources, or a text starting
     *         with {@code Error}. It fails with an {@link IllegalStateException}
     *         when {@link #hasGlobalAgent} is false.
     */
    public CompletableFuture<String> askGlobalAgent(ToolCaller caller, String question, boolean includeLogs) {
        return this.globalQuestions.ask(caller, question, includeLogs);
    }

    /**
     * Disconnects the storage. Only MCAgents itself calls this, when it is disabled.
     *
     * @return A future that completes when the storage is closed.
     */
    public CompletableFuture<Void> close() {
        return this.database.close();
    }
}
