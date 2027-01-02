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
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.api.database.AiPlatform;
import io.github.mcpaimon.mcagents.common.account.AccountStore;
import io.github.mcpaimon.mcagents.common.account.ModelChoice;
import io.github.mcpaimon.mcagents.common.account.ServerAccess;
import io.github.mcpaimon.mcagents.common.central.GlobalQuestions;
import io.github.mcpaimon.mcagents.common.prompt.SavedPrompts;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import io.github.mcpaimon.mcagents.common.workflow.AgentRunner;

import java.util.List;
import java.util.Map;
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
    private final AiPlatforms platforms;
    private final AccountStore accounts;
    private final ModelChoice choice;
    private final ServerAccess server;
    private final AgentRunner runner;
    private final GlobalQuestions globalQuestions;
    private final AgentDatabase database;

    MCAgentsProvider(ProviderSettings settings, ToolRegistry tools, CategoryRegistry categories, SavedPrompts prompts,
                     AiPlatforms platforms, AccountStore accounts, ModelChoice choice, ServerAccess server,
                     AgentRunner runner, GlobalQuestions globalQuestions, AgentDatabase database) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.tools = Objects.requireNonNull(tools, "tools");
        this.categories = Objects.requireNonNull(categories, "categories");
        this.prompts = Objects.requireNonNull(prompts, "prompts");
        this.platforms = Objects.requireNonNull(platforms, "platforms");
        this.accounts = Objects.requireNonNull(accounts, "accounts");
        this.choice = Objects.requireNonNull(choice, "choice");
        this.server = Objects.requireNonNull(server, "server");
        this.runner = Objects.requireNonNull(runner, "runner");
        this.globalQuestions = Objects.requireNonNull(globalQuestions, "globalQuestions");
        this.database = Objects.requireNonNull(database, "database");
    }

    /**
     * Gets the OpenRouter model of the server for a kind of work: for text the one chosen with
     * {@code /agents server model set}, else the one the settings name.
     *
     * @param modality The kind of work.
     * @return The model, blank when none is configured.
     */
    @Override
    public String model(Modality modality) {
        return modality == Modality.TEXT && !this.server.model().isBlank() ? this.server.model() : this.settings.model(modality);
    }

    /**
     * Gets the server's own API key for OpenRouter. Never show, log or store it, and ask again for each
     * request: another server may have changed it.
     *
     * @return The key, blank when none is configured.
     */
    @Override
    public String token() {
        return this.server.key();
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
     * Adds a tool category and saves it to the settings. A blank or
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
     * the tool names a node of its own. The {@link #mode} of the caller decides
     * whether a person confirms a call; by default that is a tool whose
     * {@code needsConfirmation} is true.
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
     * Lists the registered tools of one category, as they registered: a plugin that runs one with
     * {@link AgentTool#execute} asks nobody to confirm it, so it checks the right to do so itself.
     *
     * @param category The category id.
     * @return The tools.
     */
    @Override
    public List<AgentTool> tools(String category) {
        return this.tools.ofCategory(category);
    }

    /**
     * Gets how often a caller is asked before the AI uses a tool. Every request
     * a plugin sends follows it, so a plugin needs no setting of its own.
     *
     * @param caller The caller.
     * @return A future holding the mode the player or the console chose; {@link AgentMode#FILTER}
     *         for one who chose none and for every other caller.
     */
    public CompletableFuture<AgentMode> mode(ToolCaller caller) {
        return this.accounts.mode(caller);
    }

    /**
     * Chooses how often a person is asked before the AI uses a tool. It counts
     * from the next request. An AI tool that calls this needs a confirmation, or the AI could lift its own check.
     *
     * @param caller The player, or the server for its console.
     * @param mode   The mode.
     * @return A future that completes once it is stored. It fails for any other caller.
     */
    public CompletableFuture<Void> selectMode(ToolCaller caller, AgentMode mode) {
        return this.accounts.saveMode(caller, mode);
    }

    /**
     * Gets the limits of the agents that work for a caller. Every request a plugin sends follows them.
     *
     * @param caller The caller.
     * @return A future holding every limit: what the player chose, else no slaves and the
     *         {@code max_workflow_iterations} of the settings. {@link AgentLimit#UNLIMITED} means no limit.
     */
    public CompletableFuture<Map<AgentLimit, Integer>> limits(ToolCaller caller) {
        return this.accounts.limits(caller);
    }

    /**
     * Chooses a limit of the agents that work for a player. It counts from the next request. An AI tool that
     * calls this needs a confirmation, because more agents spend more tokens of the player.
     *
     * @param caller The player.
     * @param limit  Which limit.
     * @param amount The amount, or {@link AgentLimit#UNLIMITED}.
     * @return A future that completes once it is stored. It fails for a caller that is no player, and for an
     *         amount the limit does not allow.
     */
    public CompletableFuture<Void> selectLimit(ToolCaller caller, AgentLimit limit, int amount) {
        return this.accounts.saveLimit(caller, limit, amount);
    }

    /**
     * Refuses a tool call that waits for a person. The AI is told and goes on without it.
     *
     * @param caller Who refuses; only the caller the AI acted for can.
     * @param code   The code they were shown.
     * @return False when no call of the caller waits under the code.
     */
    public boolean refuseTool(ToolCaller caller, String code) {
        return this.tools.refuse(caller, code);
    }

    /**
     * Runs a tool call that waited for a person. The AI waits for it, for two
     * minutes: the caller is shown the call and a code that works once, and the
     * AI goes on with the result.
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
     * Has an agent answer a request, which may call tools and take minutes. Messages offered to the
     * follow-ups of the request meanwhile are part of the same answer. For a caller that is not trusted
     * the guard prompt counts, and code blocks are taken out of the answer.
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
     * Saves a new prompt. The server's go to the settings, an account's
     * to the database. A taken id is never overwritten.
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
     * Replaces the text and the tools of a saved prompt.
     *
     * @param caller Whose prompt it is.
     * @param prompt The prompt as it shall be, with the id of the one to change.
     * @return A future holding false when the caller has no prompt of that id.
     *         It fails when the text of an account's prompt is too long.
     */
    public CompletableFuture<Boolean> updatePrompt(ToolCaller caller, SavedPrompt prompt) {
        return this.prompts.update(caller, prompt);
    }

    /**
     * Deletes a saved prompt.
     *
     * @param caller Whose prompt it is.
     * @param id     The prompt id.
     * @return A future holding false when the caller has no such prompt.
     */
    public CompletableFuture<Boolean> deletePrompt(ToolCaller caller, String id) {
        return this.prompts.delete(caller, id);
    }

    /**
     * Names the saved prompts of the server or of an account.
     *
     * @param caller Whose prompts they are.
     * @return A future holding the ids in order.
     */
    public CompletableFuture<List<String>> promptIds(ToolCaller caller) {
        return this.prompts.ids(caller);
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
     * Stores an account's own API key for a provider, encrypted, and replaces the
     * earlier one. On OpenRouter the server spends {@code agents.token} whatever
     * is stored for it.
     *
     * @param caller   The account.
     * @param provider The name of the provider; blank for OpenRouter.
     * @param key      The key; blank removes it.
     * @return A future that completes once it is stored. It fails when there is no
     *         such provider, the key holds a space or a character no key has, or it
     *         could not be encrypted.
     */
    public CompletableFuture<Void> saveKey(ToolCaller caller, String provider, String key) {
        return this.accounts.saveKey(caller, provider, key);
    }

    /**
     * Tells whether a caller has an API key to spend. The key is never handed out.
     *
     * @param caller   The caller.
     * @param provider The name of the provider; blank for OpenRouter.
     * @return A future holding false when there is none. It fails when there is no
     *         such provider.
     */
    public CompletableFuture<Boolean> hasKey(ToolCaller caller, String provider) {
        return this.runner.hasKey(caller, provider);
    }

    /**
     * Lists the AI providers.
     *
     * @return A future holding them, OpenRouter always among them.
     */
    public CompletableFuture<List<AiPlatform>> providers() {
        return this.platforms.all();
    }

    /**
     * Adds an AI provider for every account. Keys people store for it are sent to
     * its address, so let only an administrator call this. An existing provider
     * is never changed.
     *
     * @param name The name, of {@code a-z}, {@code 0-9} and {@code -}.
     * @param url  The base address of an API that speaks chat completions, such as
     *             {@code https://api.openai.com/v1}.
     * @return A future that completes once it is stored. It fails when the name is
     *         taken or not allowed, or the address is not https; http is allowed to
     *         this machine only.
     */
    public CompletableFuture<Void> addProvider(String name, String url) {
        return this.platforms.add(name, url);
    }

    /**
     * Lists the models to suggest: those of the settings and every one somebody
     * chose. An account can choose any other text model too.
     *
     * @return A future holding the registered models, those of another provider
     *         than OpenRouter as {@code {provider}:{model}}.
     */
    public CompletableFuture<List<String>> models() {
        return this.platforms.models();
    }

    /**
     * Adds a model to the ones that are suggested. Nothing checks it.
     *
     * @param model The OpenRouter model id, in lower case, or
     *              {@code {provider}:{model}} for a model of another provider. One
     *              that is registered already is left as it is.
     * @return A future that completes once it is stored.
     */
    public CompletableFuture<Void> addModel(String model) {
        return this.platforms.addModel(model);
    }

    /**
     * Chooses the model that answers an account.
     *
     * @param caller The account.
     * @param model  Any text model, as {@link #addModel} reads it. OpenRouter is
     *               asked what it makes; a model of another provider has to answer
     *               a short message on the caller's own key.
     * @return A future holding the name as it is stored. It fails, with a reason
     *         for the person, when the model does not exist or does not write
     *         text, and the earlier choice stays.
     */
    public CompletableFuture<String> selectModel(ToolCaller caller, String model) {
        return this.choice.choose(caller, model);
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
