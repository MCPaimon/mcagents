package io.github.mcpaimon.mcagents.bukkit;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import io.github.mcengine.mclibs.api.agent.AgentCredential;
import io.github.mcengine.mclibs.api.agent.AgentReply;
import io.github.mcengine.mclibs.api.agent.AgentRequest;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ChatTurn;
import io.github.mcengine.mclibs.api.agent.Modality;
import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.log.PluginLog;
import io.github.mcengine.mclibs.common.text.ErrorText;
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;
import io.github.mcpaimon.mcagents.common.MCAgentsProviderFactory;
import io.github.mcpaimon.mcagents.common.ProviderSettings;
import io.github.mcpaimon.mcagents.common.prompt.PromptRegistry;
import io.github.mcpaimon.mcagents.common.tool.CategoryRegistry;
import io.github.mcpaimon.mcagents.common.tool.ToolConfirmations;
import io.github.mcpaimon.mcagents.common.tool.ToolRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The provider as another plugin sees it, on a real SQLite file and a local stand-in for OpenRouter. */
class MCAgentsProviderTest {

    @TempDir
    Path folder;

    private final Logger logger = Logger.getLogger("test");
    private final ToolCaller player = ToolCaller.player(UUID.randomUUID());
    private final List<String> authorizations = new CopyOnWriteArrayList<>();
    private final List<JsonObject> requests = new CopyOnWriteArrayList<>();
    private final Map<String, SavedPrompt> serverPrompts = new ConcurrentHashMap<>();
    private final Set<ToolCaller> guarded = ConcurrentHashMap.newKeySet();
    private final Set<ToolCaller> operators = ConcurrentHashMap.newKeySet();
    private HttpServer openRouter;
    private ProviderSettings settings;
    private MCAgentsProvider provider;

    private record StubTool(String getName, List<ToolCaller> callers) implements AgentTool {
        @Override public String getDescription() { return "A stub."; }
        @Override public String getParametersJsonSchema() { return "{\"type\":\"object\"}"; }
        @Override public List<String> getCategories() { return List.of("stubs"); }
        @Override public String getPermission() { return "example." + this.getName; }
        @Override public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
            this.callers.add(caller);
            return CompletableFuture.completedFuture(this.getName + " got " + arguments.get("x"));
        }
    }

    @BeforeEach
    void start() throws IOException {
        this.openRouter = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        this.openRouter.createContext("/v1/chat/completions", exchange -> {
            JsonObject request = JsonParser.parseString(
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            String authorization = exchange.getRequestHeaders().getFirst("Authorization");
            this.requests.add(request);
            this.authorizations.add(authorization);
            boolean refused = authorization.equals("Bearer bad-key");
            byte[] body = (refused ? "{\"error\":{\"message\":\"No such key\"}}" : answer(request).toString())
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(refused ? 401 : 200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        this.openRouter.start();

        this.settings = new ProviderSettings("http://127.0.0.1:" + this.openRouter.getAddress().getPort() + "/v1/",
                Map.of(Modality.TEXT, "a/default", Modality.EMBEDDINGS, "a/embed"), 3, 30);
        this.provider = open(this.settings);
        this.provider.saveKey(ToolCaller.SERVER, "", "server-key").join();
    }

    private MCAgentsProvider open(ProviderSettings settings) {
        return MCAgentsProviderFactory.create("sqlite", Map.of("file", this.folder.resolve("agents.db").toString()),
                "a secret", settings, new ToolRegistry(this.logger, (caller, tool) -> true, tool -> { },
                        new ToolConfirmations((asked, code, lines) -> false)),
                new CategoryRegistry(this.logger, (id, description) -> { }),
                new PromptRegistry(this.logger, () -> Optional.of(List.copyOf(this.serverPrompts.values())),
                        prompt -> this.serverPrompts.put(prompt.id(), prompt), this.serverPrompts::remove),
                caller -> this.guarded.contains(caller) ? "Never write code." : "", this.operators::contains, this.logger, PluginLog.to(entry -> { }));
    }

    @AfterEach
    void stop() {
        this.provider.close().join();
        this.openRouter.stop(0);
    }

    /** Plays a model that calls every tool it is offered once and answers with what it was told. */
    private static JsonObject answer(JsonObject request) {
        JsonArray messages = request.getAsJsonArray("messages");
        String user = messages.get(1).getAsJsonObject().get("content").getAsString();
        JsonObject message = new JsonObject();
        message.addProperty("content", user);
        JsonArray calls = new JsonArray();
        List<String> offered = toolNames(request);
        boolean master = offered.contains("spawn_slave");
        if (offered.contains("select_categories")) {
            calls.add(call("select_categories", "{\"categories\":[\"stubs\"]}"));
        } else if (offered.contains("select_tools")) {
            calls.add(call("select_tools", "{\"tools\":[\"stub\"]}"));
        } else if (!master && !user.contains("Context from previous tool actions")) {
            offered.stream().filter(name -> !name.equals("finish_task") && !name.equals("report_to_master")).forEach(name -> calls.add(call(name, "{\"x\":\"1\"}")));
        }
        message.add("tool_calls", calls);
        JsonObject choice = new JsonObject();
        choice.add("message", message);
        JsonArray choices = new JsonArray();
        choices.add(choice);
        JsonObject usage = new JsonObject();
        usage.addProperty("prompt_tokens", 2);
        usage.addProperty("completion_tokens", 1);
        usage.addProperty("total_tokens", 3);
        JsonObject reply = new JsonObject();
        reply.add("choices", choices);
        reply.add("usage", usage);
        return reply;
    }

    private static List<String> toolNames(JsonObject request) {
        return !request.has("tools") ? List.of() : request.getAsJsonArray("tools").asList().stream()
                .map(tool -> tool.getAsJsonObject().getAsJsonObject("function").get("name").getAsString()).toList();
    }

    private static JsonObject call(String name, String arguments) {
        JsonObject function = new JsonObject();
        function.addProperty("name", name);
        function.addProperty("arguments", arguments);
        JsonObject call = new JsonObject();
        call.add("function", function);
        return call;
    }

    private String failure(AgentRequest request) {
        return ErrorText.of(assertThrows(CompletionException.class, () -> this.provider.send(request).join()));
    }

    @Test
    void namesWhatTheServerIsConfiguredWith() {
        assertEquals("a/default", this.provider.model(Modality.TEXT));
        assertEquals("a/embed", this.provider.model(Modality.EMBEDDINGS));
        assertEquals("", this.provider.model(Modality.VIDEO));
        assertEquals("server-key", this.provider.token());
        assertTrue(this.provider.url().endsWith("/v1"));
    }

    @Test
    void resolvesModelAndKeyOfEachCaller() {
        assertEquals(Optional.of(new AgentCredential("a/default", false)), this.provider.resolveCredential(this.player).join());
        assertEquals(Optional.of(new AgentCredential("a/default", true)), this.provider.resolveCredential(ToolCaller.SERVER).join());

        this.provider.addModel("b/chosen").join();
        this.provider.saveKey(this.player, "", "player-key").join();
        this.provider.selectModel(this.player, "b/chosen").join();
        assertEquals(Optional.of(new AgentCredential("b/chosen", true)), this.provider.resolveCredential(this.player).join());
    }

    @Test
    void aPromptIsAnsweredWithARegisteredToolOnTheCallersOwnKey() {
        List<ToolCaller> callers = new CopyOnWriteArrayList<>();
        StubTool stub = new StubTool("stub", callers);
        this.provider.registerCategory("stubs", "Stubs");
        this.provider.registerTool(stub);
        assertEquals(Optional.of(stub), this.provider.tool("stub"));
        assertTrue(this.provider.tool("other").isEmpty());
        this.provider.saveKey(this.player, "", "player-key").join();
        List<String> progress = new CopyOnWriteArrayList<>();

        AgentReply reply = this.provider.send(AgentRequest.of(this.player, "m/one", "Use the stub")
                .withProgress(progress::add)).join();

        assertTrue(reply.content().contains("Tool 'stub' called with {x=1} Result:\nstub got 1"), reply.content());
        assertEquals(List.of(this.player), callers);
        assertEquals(List.of(), progress, "the master works alone until the player wants slaves");
        assertTrue(this.authorizations.stream().allMatch("Bearer player-key"::equals), this.authorizations.toString());
        assertTrue(this.requests.stream().allMatch(request -> request.get("model").getAsString().equals("m/one")));
        assertEquals(3 * this.requests.size(), reply.totalTokens());
        assertEquals(2 * this.requests.size(), reply.promptTokens());
        assertEquals(this.requests.size(), reply.completionTokens());
    }

    @Test
    void aPlayerWithSlavesGetsAMaster() {
        this.provider.selectLimit(this.player, AgentLimit.SLAVES, 1).join();
        assertEquals(1, this.provider.limits(this.player).join().get(AgentLimit.SLAVES));
        List<String> progress = new CopyOnWriteArrayList<>();

        this.provider.send(AgentRequest.of(this.player, "m", "Hi").withToken("k").withProgress(progress::add)).join();

        assertEquals(List.of("Assigned executor-1 (executor, text): Hi", "executor-1 finished its task."), progress);
        assertTrue(toolNames(this.requests.getFirst()).contains("spawn_slave"));
    }

    @Test
    void theGuardIsInEveryCallOfAGuardedPlayerAndTheirAnswerHoldsNoCode() {
        this.guarded.add(this.player);
        this.provider.selectLimit(this.player, AgentLimit.SLAVES, 1).join();

        String answer = this.provider.send(AgentRequest.of(this.player, "m", "Say ```java\nrm()``` now").withToken("k")).join().content();

        assertFalse(answer.contains("rm()"), answer);
        assertTrue(answer.contains("[code removed]"));
        assertTrue(this.requests.stream().map(MCAgentsProviderTest::system).allMatch(text -> text.startsWith("Never write code.")));

        this.requests.clear();
        assertTrue(this.provider.send(AgentRequest.of(ToolCaller.SERVER, "m", "Say ```java\nrm()``` now")).join().content().contains("rm()"));
        assertTrue(this.requests.stream().map(MCAgentsProviderTest::system).noneMatch(text -> text.contains("Never write code.")));
    }

    private static String system(JsonObject request) {
        return request.getAsJsonArray("messages").get(0).getAsJsonObject().get("content").getAsString();
    }

    @Test
    void aRequestThatNamesToolsOffersExactlyThose() {
        this.provider.registerCategory("stubs", "Stubs");
        this.provider.registerTool(new StubTool("stub", new CopyOnWriteArrayList<>()));

        AgentReply reply = this.provider.send(AgentRequest.of(ToolCaller.SERVER, "m", "Go")
                .withTools(List.of(new StubTool("unregistered", new CopyOnWriteArrayList<>())))).join();

        assertTrue(reply.content().contains("unregistered got 1"), reply.content());
        assertTrue(this.requests.stream().noneMatch(request -> toolNames(request).contains("stub")));
        assertTrue(this.requests.stream().noneMatch(request -> toolNames(request).contains("select_categories")));
    }

    @Test
    void aKeyInTheRequestIsSpentInsteadOfTheCallers() {
        this.provider.send(AgentRequest.of(this.player, "m", "Hi").withToken("plugin-key")).join();
        assertTrue(this.authorizations.stream().allMatch("Bearer plugin-key"::equals), this.authorizations.toString());
    }

    @Test
    void aModelOfAnotherProviderSpendsTheKeyOfThatProviderOnly() {
        this.provider.saveKey(this.player, "", "player-key").join();
        this.provider.addProvider("local", "http://127.0.0.1:" + this.openRouter.getAddress().getPort() + "/v1").join();

        String refused = failure(AgentRequest.of(this.player, "local:Tiny", "Hi"));
        assertTrue(refused.contains("local"), refused);
        failure(AgentRequest.of(ToolCaller.SERVER, "local:Tiny", "Hi"));
        assertTrue(this.requests.isEmpty(), "no key of OpenRouter was sent there");

        this.provider.saveKey(this.player, "local", "local-key").join();
        this.provider.send(AgentRequest.of(this.player, "local:Tiny", "Hi")).join();
        assertTrue(this.authorizations.stream().allMatch("Bearer local-key"::equals), this.authorizations.toString());
        assertTrue(this.requests.stream().allMatch(request -> request.get("model").getAsString().equals("Tiny")));
    }

    @Test
    void theServerSpendsTheConfiguredKey() {
        this.provider.send(AgentRequest.of(ToolCaller.SERVER, "m", "Hi")).join();
        assertTrue(this.authorizations.stream().allMatch("Bearer server-key"::equals), this.authorizations.toString());
    }

    @Test
    void theConsoleHasAModeOfItsOwn() {
        assertEquals(AgentMode.FILTER, this.provider.mode(ToolCaller.SERVER).join());
        this.provider.selectMode(ToolCaller.SERVER, AgentMode.MANUAL).join();
        assertEquals(AgentMode.MANUAL, this.provider.mode(ToolCaller.SERVER).join());
        assertEquals(AgentMode.FILTER, this.provider.mode(this.player).join());
        assertEquals(AgentMode.FILTER, this.provider.mode(new ToolCaller("town", this.player.accountUuid())).join());
        assertThrows(CompletionException.class, () -> this.provider.selectMode(new ToolCaller("town", this.player.accountUuid()), AgentMode.AGENTIC).join());
    }

    @Test
    void anOperatorUsesTheKeyAndTheModelOfTheServer() {
        this.provider.addModel("b/server").join();
        this.provider.selectModel(ToolCaller.SERVER, "b/server").join();
        this.provider.saveKey(this.player, "", "player-key").join();
        assertEquals("b/server", this.provider.model(Modality.TEXT));
        assertEquals(Optional.of(new AgentCredential("a/default", true)), this.provider.resolveCredential(this.player).join());

        this.operators.add(this.player);
        assertEquals(Optional.of(new AgentCredential("b/server", true)), this.provider.resolveCredential(this.player).join());
        this.provider.send(AgentRequest.of(this.player, "b/server", "Hi")).join();
        assertTrue(this.authorizations.stream().allMatch("Bearer server-key"::equals), this.authorizations.toString());

        this.provider.saveKey(ToolCaller.SERVER, "", "").join();
        this.authorizations.clear();
        assertEquals(Optional.of(new AgentCredential("a/default", true)), this.provider.resolveCredential(this.player).join());
        this.provider.send(AgentRequest.of(this.player, "a/default", "Hi")).join();
        assertTrue(this.authorizations.stream().allMatch("Bearer player-key"::equals), this.authorizations.toString());
    }

    @Test
    void aRefusedKeyIsReadAgain() {
        this.provider.saveKey(ToolCaller.SERVER, "", "bad-key").join();
        // Another server changes the key: the plugin that sends the request still holds the old one.
        MCAgentsProvider other = open(this.settings);
        other.saveKey(ToolCaller.SERVER, "", "new-key").join();
        other.close().join();
        assertEquals("bad-key", this.provider.token());

        this.provider.send(AgentRequest.of(ToolCaller.SERVER, "m", "Hi").withToken(this.provider.token())).join();
        assertEquals("Bearer bad-key", this.authorizations.getFirst());
        assertEquals("Bearer new-key", this.authorizations.get(1));
    }

    @Test
    void aContinuedChatCarriesTheEarlierTurns() {
        this.provider.send(AgentRequest.of(ToolCaller.SERVER, "m", "And now?")
                .withHistory(List.of(new ChatTurn("user", "Hello"), new ChatTurn("assistant", "Hi there")))).join();
        String first = this.requests.getFirst().toString();
        assertTrue(first.contains("User: Hello\\nAI: Hi there\\n\\nLatest user message:\\nAnd now?"), first);
    }

    @Test
    void aRequestThatCannotBeAnsweredFails() {
        assertEquals("No API key for openrouter found. Store one with /agents token set.", failure(AgentRequest.of(this.player, "m", "Hi")));
        assertTrue(this.requests.isEmpty());

        String refused = failure(AgentRequest.of(this.player, "m", "Hi").withToken("bad-key"));
        assertTrue(refused.contains("Authentication failed (HTTP 401)") && refused.contains("No such key"), refused);
        assertFalse(refused.contains("bad-key"));
        assertEquals(1, this.requests.size());

        String unusable = failure(AgentRequest.of(this.player, "m", "Hi").withToken("sk-or-\u200Bkey"));
        assertTrue(unusable.contains("The API key holds"), unusable);
        assertFalse(unusable.contains("sk-or"));
        assertEquals(1, this.requests.size());
    }

    @Test
    void aConversationIsLogged() {
        this.provider.addModel("m").join();
        this.provider.saveKey(this.player, "", "player-key").join();
        this.provider.log(this.player, "m", "User: hi", 7).join();
    }

    @Test
    void readsTheServersAndTheAccountsPrompts() {
        this.serverPrompts.put("daily", new SavedPrompt("daily", "Good morning", List.of("get_token")));
        assertTrue(this.provider.prompts().reload());
        assertEquals(List.of("daily"), this.provider.prompts().serverPromptIds());
        assertEquals(List.of("get_token"), this.provider.prompts().serverPrompt("daily").orElseThrow().tools());

        SavedPrompt own = new SavedPrompt("mine", "Text", List.of("stub"));
        assertTrue(this.provider.createPrompt(this.player, own).join());
        assertEquals(List.of(own), this.provider.prompts().accountPrompts(this.player).join());
        assertEquals(Optional.of(own), this.provider.prompts().accountPrompt(this.player, "mine").join());
        assertTrue(this.provider.prompts().accountPrompt(ToolCaller.SERVER, "mine").join().isEmpty());
    }

    @Test
    void savesPromptsForTheServerAndForAnAccount() {
        this.provider.prompts().reload();
        for (ToolCaller owner : List.of(ToolCaller.SERVER, this.player)) {
            assertTrue(this.provider.createPrompt(owner, new SavedPrompt("mine", "Text", List.of())).join());
            assertFalse(this.provider.createPrompt(owner, new SavedPrompt("mine", "Other", List.of())).join());
            assertTrue(this.provider.updatePromptTools(owner, "mine", List.of("stub")).join());
            assertFalse(this.provider.updatePromptTools(owner, "none", List.of("stub")).join());
            assertEquals(Optional.of(new SavedPrompt("mine", "Text", List.of("stub"))),
                    this.provider.savedPrompt(owner, "mine").join());

            assertTrue(this.provider.updatePrompt(owner, new SavedPrompt("mine", "Better", List.of())).join());
            assertFalse(this.provider.updatePrompt(owner, new SavedPrompt("none", "Better", List.of())).join());
            assertEquals("Better", this.provider.savedPrompt(owner, "mine").join().orElseThrow().prompt());
            assertTrue(this.provider.createPrompt(owner, new SavedPrompt("gone", "Text", List.of())).join());
            assertEquals(List.of("gone", "mine"), this.provider.promptIds(owner).join());
            assertTrue(this.provider.deletePrompt(owner, "gone").join());
            assertFalse(this.provider.deletePrompt(owner, "gone").join());
            assertTrue(this.provider.updatePromptTools(owner, "mine", List.of("stub")).join());
        }
        assertTrue(this.provider.prompts().reload());
        assertEquals(List.of("stub"), this.provider.prompts().serverPrompt("mine").orElseThrow().tools());
        assertTrue(this.provider.prompts().serverPrompt("gone").isEmpty());
    }

    @Test
    void anAccountCannotStorePromptsWithoutEnd() {
        for (SavedPrompt refused : List.of(new SavedPrompt("Not An Id", "Text", List.of()),
                new SavedPrompt("long", "x".repeat(4001), List.of()))) {
            assertThrows(CompletionException.class, () -> this.provider.createPrompt(this.player, refused).join());
        }
        for (int i = 0; i < 50; i++) {
            assertTrue(this.provider.createPrompt(this.player, new SavedPrompt("p" + i, "Text", List.of())).join());
        }
        assertThrows(CompletionException.class,
                () -> this.provider.createPrompt(this.player, new SavedPrompt("more", "Text", List.of())).join());
    }

    @Test
    void suggestsOnlyToolsThePromptDoesNotHave() {
        this.provider.registerTool(new StubTool("stub", new CopyOnWriteArrayList<>()));
        assertEquals(List.of("stub"),
                this.provider.suggestTools(ToolCaller.SERVER, new SavedPrompt("p", "Text", List.of())).join());
        assertEquals(List.of(),
                this.provider.suggestTools(ToolCaller.SERVER, new SavedPrompt("p", "Text", List.of("stub"))).join());
    }

    @Test
    void theGlobalAgentNeedsTheCentralServer() {
        assertFalse(this.provider.hasGlobalAgent());
        assertThrows(CompletionException.class, () -> this.provider.askGlobalAgent(ToolCaller.SERVER, "Hi?", true).join());
    }
}
