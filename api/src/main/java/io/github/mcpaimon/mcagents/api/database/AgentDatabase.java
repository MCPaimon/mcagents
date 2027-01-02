package io.github.mcpaimon.mcagents.api.database;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Everything MCAgents stores. No call blocks, and a call that did not succeed
 * fails its future.
 */
public interface AgentDatabase {

    /** {@return a future that completes once every connection is closed} */
    CompletableFuture<Void> close();

    /**
     * Finds the AI platform with a name, adding it when it is missing.
     *
     * @param name The platform name.
     * @param url  The base URL a new platform is stored with.
     * @return A future holding the platform id.
     */
    CompletableFuture<Integer> platformId(String name, String url);

    /** {@return a future holding every stored platform} */
    CompletableFuture<List<AiPlatform>> platforms();

    /**
     * Adds a model unless the platform already has it.
     *
     * @param platformId The platform id.
     * @param model      The model.
     * @return A future that completes once it is stored.
     */
    CompletableFuture<Void> addModel(int platformId, String model);

    /**
     * Lists the models of a platform.
     *
     * @param platformId The platform id.
     * @return A future holding the models.
     */
    CompletableFuture<List<String>> models(int platformId);

    /**
     * Saves an account's API key, replacing the earlier one.
     *
     * @param account    The account.
     * @param platformId The platform id.
     * @param key        The encrypted key; blank removes it.
     * @return A future that completes once it is stored.
     */
    CompletableFuture<Void> saveKey(Account account, int platformId, String key);

    /**
     * Reads an account's API key.
     *
     * @param account    The account.
     * @param platformId The platform id.
     * @return A future holding the encrypted key, empty when none was ever saved.
     */
    CompletableFuture<Optional<String>> key(Account account, int platformId);

    /**
     * Chooses the model that answers an account.
     *
     * @param account    The account.
     * @param platformId The platform id.
     * @param model      The model, which the platform must already have.
     * @return A future that completes once it is stored.
     */
    CompletableFuture<Void> selectModel(Account account, int platformId, String model);

    /**
     * Reads the model an account chose.
     *
     * @param account The account.
     * @return A future holding the model, empty when the account chose none.
     */
    CompletableFuture<Optional<SelectedModel>> selectedModel(Account account);

    /**
     * Saves how often an account is asked before a tool runs.
     *
     * @param account The account.
     * @param mode    The mode.
     * @return A future that completes once it is stored.
     */
    CompletableFuture<Void> saveMode(Account account, AgentMode mode);

    /**
     * Reads how often an account is asked before a tool runs.
     *
     * @param account The account.
     * @return A future holding the mode, empty when the account chose none.
     */
    CompletableFuture<Optional<AgentMode>> mode(Account account);

    /**
     * Saves a limit of the agents that work for an account.
     *
     * @param account The account.
     * @param limit   Which limit.
     * @param amount  The amount.
     * @return A future that completes once it is stored.
     */
    CompletableFuture<Void> saveLimit(Account account, AgentLimit limit, int amount);

    /**
     * Reads the limits of the agents that work for an account.
     *
     * @param account The account.
     * @return A future holding the limits the account chose.
     */
    CompletableFuture<Map<AgentLimit, Integer>> limits(Account account);

    /**
     * Saves a finished conversation.
     *
     * @param account     The account it was held for.
     * @param platformId  The platform id.
     * @param model       The model that answered.
     * @param transcript  The conversation as text.
     * @param totalTokens The tokens it used.
     * @return A future that completes once it is stored.
     */
    CompletableFuture<Void> addLog(Account account, int platformId, String model, String transcript, int totalTokens);

    /**
     * Saves a prompt unless the account already has one with its id.
     *
     * @param account The account.
     * @param prompt  The prompt.
     * @return A future that completes once it is stored.
     */
    CompletableFuture<Void> addPrompt(Account account, SavedPrompt prompt);

    /**
     * Finds one of an account's prompts.
     *
     * @param account The account.
     * @param id      The prompt id.
     * @return A future holding the prompt, empty when there is none.
     */
    CompletableFuture<Optional<SavedPrompt>> prompt(Account account, String id);

    /**
     * Lists an account's prompts, ordered by id.
     *
     * @param account The account.
     * @return A future holding the prompts.
     */
    CompletableFuture<List<SavedPrompt>> prompts(Account account);

    /**
     * Replaces the tools a prompt is limited to.
     *
     * @param account The account.
     * @param id      The prompt id.
     * @param tools   The tool names.
     * @return A future holding whether the prompt exists.
     */
    CompletableFuture<Boolean> updatePromptTools(Account account, String id, List<String> tools);

    /**
     * Replaces the text and the tools of a prompt.
     *
     * @param account The account.
     * @param prompt  The prompt as it shall be, with the id of the one to change.
     * @return A future holding whether the prompt exists.
     */
    CompletableFuture<Boolean> updatePrompt(Account account, SavedPrompt prompt);

    /**
     * Deletes one of an account's prompts.
     *
     * @param account The account.
     * @param id      The prompt id.
     * @return A future holding whether there was one.
     */
    CompletableFuture<Boolean> deletePrompt(Account account, String id);

    /**
     * Removes a model. Who chose it has the default model again.
     *
     * @param platformId The platform id.
     * @param model      The model.
     * @return A future holding false when a saved conversation names the model, or there is none.
     */
    CompletableFuture<Boolean> removeModel(int platformId, String model);
}
