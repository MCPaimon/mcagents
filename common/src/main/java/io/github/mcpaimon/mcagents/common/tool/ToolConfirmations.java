package io.github.mcpaimon.mcagents.common.tool;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcpaimon.mcagents.common.account.ApiKeys;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * The tool calls that wait for a person. The AI reads text that players wrote,
 * so a call that matters runs only after its caller typed the code that this
 * class showed to them. The AI never sees the code.
 */
public final class ToolConfirmations {

    /** How long a call waits. */
    private static final Duration LIFETIME = Duration.ofMinutes(2);
    private static final int MAX_PER_CALLER = 5;
    /** More than this nobody reads, and hiding a part would hide what is confirmed. */
    private static final int MAX_ARGUMENTS = 4000;
    private static final String CODE_CHARACTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();

    private final ConfirmationScreen screen;
    private final LongSupplier nanos;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, WaitingCall> waiting = new HashMap<>();

    /**
     * A call that waits.
     *
     * @param caller    Who the AI made it for, and who alone can confirm it.
     * @param tool      The tool.
     * @param arguments The arguments that were shown.
     * @param since     When it was made, in nanoseconds.
     */
    record WaitingCall(ToolCaller caller, AgentTool tool, Map<String, Object> arguments, long since) {

        boolean isSame(ToolCaller otherCaller, AgentTool otherTool, Map<String, Object> otherArguments) {
            return this.caller.equals(otherCaller) && this.tool == otherTool && this.arguments.equals(otherArguments);
        }
    }

    /**
     * Creates an empty list.
     *
     * @param screen Shows each call to its caller.
     */
    public ToolConfirmations(ConfirmationScreen screen) {
        this(screen, System::nanoTime);
    }

    ToolConfirmations(ConfirmationScreen screen, LongSupplier nanos) {
        this.screen = screen;
        this.nanos = nanos;
    }

    /**
     * Keeps a call and shows it to its caller.
     *
     * @param caller    Who the AI acts for.
     * @param tool      The tool.
     * @param arguments The arguments the AI chose.
     * @return What the AI is told. It never holds the code.
     */
    synchronized String request(ToolCaller caller, AgentTool tool, Map<String, Object> arguments) {
        dropExpired();
        String told = "Waiting: '" + tool.getName() + "' did not run. The person was shown the call and has to confirm it"
                + " in the game or the console. Tell them so, and do not call the tool again.";
        if (this.waiting.values().stream().anyMatch(call -> call.isSame(caller, tool, arguments))) {
            return told;
        }
        if (this.waiting.values().stream().filter(call -> call.caller().equals(caller)).count() >= MAX_PER_CALLER) {
            return "Error: '" + tool.getName() + "' did not run. Too many calls already wait for this person to confirm them.";
        }
        List<String> lines = describe(tool, arguments);
        if (lines.stream().mapToInt(String::length).sum() > MAX_ARGUMENTS) {
            return "Error: '" + tool.getName() + "' did not run. Its arguments are too long to be shown for a confirmation.";
        }
        String code = newCode();
        this.waiting.put(code, new WaitingCall(caller, tool, arguments, this.nanos.getAsLong()));
        if (!this.screen.show(caller, code, lines)) {
            this.waiting.remove(code);
            return "Error: '" + tool.getName() + "' did not run. A person has to confirm it, and nobody is there.";
        }
        return told;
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

    private void dropExpired() {
        long now = this.nanos.getAsLong();
        this.waiting.values().removeIf(call -> now - call.since() >= LIFETIME.toNanos());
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
        lines.add("Tool: " + printable(tool.getName()));
        arguments.forEach((name, value) ->
                lines.add("  " + printable(name) + ": " + printable(ApiKeys.mask(GSON.toJson(value)))));
        return lines;
    }

    /** Writes colors, line breaks and invisible characters out, so an argument cannot look like something else. */
    private static String printable(String text) {
        StringBuilder safe = new StringBuilder();
        text.codePoints().forEach(point -> {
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
