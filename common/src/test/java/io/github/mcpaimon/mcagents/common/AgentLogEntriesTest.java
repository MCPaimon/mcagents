package io.github.mcpaimon.mcagents.common;

import io.github.mcengine.mclibs.api.agent.SavedPrompt;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.log.LogEntry;
import io.github.mcengine.mclibs.common.log.PluginLog;
import io.github.mcpaimon.mcagents.api.database.AgentDatabase;
import io.github.mcpaimon.mcagents.api.database.AgentLimit;
import io.github.mcpaimon.mcagents.api.database.AgentMode;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Checks which changes reach the log, and that nothing secret does. */
class AgentLogEntriesTest {

    private static final UUID PLAYER = new UUID(0, 1);
    private static final Account OWNER = Account.player(PLAYER);

    private final List<String> written = new ArrayList<>();
    private final AgentDatabase storage = PluginLog.to(this::write).observe(AgentDatabase.class, fake(), AgentLogEntries::describe);
    private Object answer;

    @Test
    void changesAreWrittenAndReadsAreNot() {
        storage.addModel(1, "text-large");
        storage.saveKey(OWNER, 1, "SECRET");
        storage.saveKey(OWNER, 1, "");
        storage.selectModel(OWNER, 1, "text-large");
        storage.saveMode(OWNER, AgentMode.values()[0]);
        storage.saveLimit(OWNER, AgentLimit.values()[0], 3);
        storage.addLog(OWNER, 1, "text-large", "SECRET", 42);
        answer = false;
        storage.updatePromptTools(OWNER, "p1", List.of("one", "two"));
        storage.removeModel(1, "text-large");
        answer = true;
        storage.updatePrompt(OWNER, new SavedPrompt("p1", "SECRET", List.of("one")));
        storage.deletePrompt(OWNER, "p1");
        answer = Optional.of("SECRET");
        storage.key(OWNER, 1);

        assertEquals(String.join("\n",
            "model.added {model=text-large, result=done}",
            "key.saved player {result=done}",
            "key.removed player {result=done}",
            "model.selected player {model=text-large, result=done}",
            "mode.changed player {mode=agentic, result=done}",
            "limit.changed player {limit=slaves, amount=3, result=done}",
            "conversation.saved player {model=text-large, tokens=42, result=done}",
            "prompt.tools_changed player {prompt=p1, tools=one, two, result=refused}",
            "model.removed {model=text-large, result=refused}",
            "prompt.changed player {prompt=p1, tools=one, result=done}",
            "prompt.deleted player {prompt=p1, result=done}"), String.join("\n", written));
    }

    /** A storage that answers every call with {@link #answer}. */
    private AgentDatabase fake() {
        return (AgentDatabase) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{AgentDatabase.class},
            (proxy, method, arguments) -> method.getReturnType() == CompletableFuture.class
                ? CompletableFuture.completedFuture(answer) : answer);
    }

    private void write(LogEntry entry) {
        String player = PLAYER.equals(entry.playerId()) ? " player" : "";
        written.add(entry.type() + player + " " + entry.attributes());
    }
}
