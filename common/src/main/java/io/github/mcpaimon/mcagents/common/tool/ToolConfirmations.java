package io.github.mcpaimon.mcagents.common.tool;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.log.LogDraft;
import io.github.mcengine.mclibs.common.log.PluginLog;
import io.github.mcpaimon.mcagents.common.Workers;
import io.github.mcpaimon.mcagents.common.account.ApiKeys;
import io.github.mcpaimon.mcagents.common.client.JsonWords;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * The tool calls that wait for a person. The AI reads text that players wrote,
 * so a call that matters runs only after its caller typed the code that this
 * class showed to them. The AI never sees the code, and waits for the answer.
 */
public final class ToolConfirmations {

    /** How long a call waits. */
    private static final Duration LIFETIME = Duration.ofMinutes(2);
    private static final int MAX_PER_CALLER = 5;
    /** More than this nobody reads, and hiding a part would hide what is confirmed. */
    private static final int MAX_ARGUMENTS = 4000;
    private static final String CODE_CHARACTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;
    private static final int MAX_PURPOSE = 200;
    private static final Gson GSON = new GsonBuilder().serializeNulls().create();

    private final ConfirmationScreen screen;
    private final LongSupplier nanos;
    private final PluginLog log;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, WaitingCall> waiting = new HashMap<>();

    /**
     * A call that waits.
     *
     * @param caller    Who the AI made it for, and who alone can confirm it.
     * @param tool      The tool.
     * @param arguments The arguments that were shown.
     * @param since     When it was made, in nanoseconds.
     * @param answer    What the AI waits for.
     */
    record WaitingCall(ToolCaller caller, AgentTool tool, Map<String, Object> arguments, long since,
                       CompletableFuture<String> answer) {

        boolean isSame(ToolCaller otherCaller, AgentTool otherTool, Map<String, Object> otherArguments) {
            return this.caller.equals(otherCaller) && this.tool == otherTool && this.arguments.equals(otherArguments);
        }

        /** Lets the AI go on, on a thread of its own, and returns the text it gets. */
        String answerAi(String text) {
            Workers.POOL.execute(() -> this.answer.complete(text));
            return text;
        }

        /** The time is over. */
        void expire() {
            answerAi("Error: '" + this.tool.getName() + "' did not run. The person did not confirm it in time. Tell them so, "
                    + "and do not call the tool again.");
        }
    }

    /**
     * Creates an empty list.
     *
     * @param screen Shows each call to its caller.
     */
    public ToolConfirmations(ConfirmationScreen screen) {
        this(screen, PluginLog.to(entry -> { }));
    }

    /**
     * Creates an empty list that records what happens to each call.
     *
     * @param screen Shows each call to its caller.
     * @param log    Gets the tool name and how it ended, never the arguments.
     */
    public ToolConfirmations(ConfirmationScreen screen, PluginLog log) {
        this(screen, System::nanoTime, log);
    }

    ToolConfirmations(ConfirmationScreen screen, LongSupplier nanos) {
        this(screen, nanos, PluginLog.to(entry -> { }));
    }

    ToolConfirmations(ConfirmationScreen screen, LongSupplier nanos, PluginLog log) {
        this.screen = screen;
        this.nanos = nanos;
        this.log = log;
    }

    /** Records {@code tool.confirmation_<event>}; the result is null when there is none yet. */
    void record(String event, ToolCaller caller, AgentTool tool, String result) {
        this.log.record(LogDraft.activity("tool.confirmation_" + event).source("agent")
                .player(caller.playerUuid().orElse(null)).with("tool", tool.getName()).with("result", result));
    }

    /**
     * Keeps a call and shows it to its caller.
     *
     * @param caller    Who the AI acts for.
     * @param tool      The tool.
     * @param arguments The arguments the AI chose.
     * @return A future holding what the AI is told: the result once the caller confirmed, or a text starting with
     *         {@code Error}. It never holds the code.
     */
    synchronized CompletableFuture<String> request(ToolCaller caller, AgentTool tool, Map<String, Object> arguments) {
        dropExpired();
        Optional<WaitingCall> same = this.waiting.values().stream().filter(call -> call.isSame(caller, tool, arguments)).findFirst();
        if (same.isPresent()) {
            return same.get().answer();
        }
        if (this.waiting.values().stream().filter(call -> call.caller().equals(caller)).count() >= MAX_PER_CALLER) {
            return refused(tool, "Too many calls already wait for this person to confirm them.");
        }
        List<String> lines = describe(tool, arguments);
        if (lines.stream().mapToInt(String::length).sum() > MAX_ARGUMENTS) {
            return refused(tool, "Its arguments are too long to be shown for a confirmation.");
        }
        String code = newCode();
        WaitingCall call = new WaitingCall(caller, tool, arguments, this.nanos.getAsLong(), new CompletableFuture<>());
        this.waiting.put(code, call);
        if (!this.screen.show(caller, code, lines)) {
            this.waiting.remove(code);
            return refused(tool, "A person has to confirm it, and nobody is there.");
        }
        record("requested", caller, tool, null);
        CompletableFuture.delayedExecutor(LIFETIME.toSeconds(), TimeUnit.SECONDS, Workers.POOL).execute(this::dropExpired);
        return call.answer();
    }

    private static CompletableFuture<String> refused(AgentTool tool, String reason) {
        return CompletableFuture.completedFuture("Error: '" + tool.getName() + "' did not run. " + reason);
    }

    /**
     * Takes a call out of the list, so a code works once.
     *
     * @param caller Who typed the code.
     * @param code   The code.
     * @return The call, empty when this caller has none with the code.
     */
    synchronized Optional<WaitingCall> take(ToolCaller caller, String code) {
        dropExpired();
        String key = code.trim().toUpperCase(Locale.ROOT);
        WaitingCall call = this.waiting.get(key);
        if (call == null || !call.caller().equals(caller)) {
            return Optional.empty();
        }
        return Optional.of(this.waiting.remove(key));
    }

    private synchronized void dropExpired() {
        long now = this.nanos.getAsLong();
        List<WaitingCall> expired = this.waiting.values().stream().filter(call -> now - call.since() >= LIFETIME.toNanos()).toList();
        this.waiting.values().removeAll(expired);
        expired.forEach(call -> {
            record("expired", call.caller(), call.tool(), null);
            call.expire();
        });
    }

    private String newCode() {
        String code;
        do {
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < CODE_LENGTH; i++) {
                text.append(CODE_CHARACTERS.charAt(this.random.nextInt(CODE_CHARACTERS.length())));
            }
            code = text.toString();
        } while (this.waiting.containsKey(code));
        return code;
    }

    private static List<String> describe(AgentTool tool, Map<String, Object> arguments) {
        List<String> lines = new ArrayList<>();
        lines.add(printable(purpose(tool)));
        JsonWords.lines(GSON.toJsonTree(arguments)).forEach(line -> lines.add("  " + printable(ApiKeys.mask(line))));
        return lines;
    }

    /** {@return the first sentence of the description, or the name as words when there is none} */
    private static String purpose(AgentTool tool) {
        String text = tool.getDescription() == null ? "" : tool.getDescription().strip();
        int end = text.indexOf(". ");
        String sentence = end < 0 ? text : text.substring(0, end + 1);
        return sentence.isEmpty() || sentence.length() > MAX_PURPOSE ? JsonWords.label(tool.getName()) : sentence;
    }

    /** Keeps a value on its line, and writes colors and invisible characters out, so an argument cannot look like something else. */
    private static String printable(String text) {
        StringBuilder safe = new StringBuilder();
        text.replaceAll("[\\n\\r\\t]+", " ").codePoints().forEach(point -> {
            boolean hidden = point == '§' || Character.isISOControl(point) || switch (Character.getType(point)) {
                case Character.FORMAT, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR, Character.SURROGATE,
                     Character.PRIVATE_USE, Character.UNASSIGNED -> true;
                default -> false;
            };
            if (hidden) {
                safe.append(String.format("\\u%04x", point));
            } else {
                safe.appendCodePoint(point);
            }
        });
        return safe.toString();
    }
}
