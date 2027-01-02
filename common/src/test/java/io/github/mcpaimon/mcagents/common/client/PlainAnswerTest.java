package io.github.mcpaimon.mcagents.common.client;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A player reads words, and a call that a model wrote as text still runs. */
class PlainAnswerTest {

    private static final String SCHEMA = "{\"name\":\"create_title\",\"description\":\"x\",\"parameters\":{\"type\":\"object\","
            + "\"properties\":{\"name\":{\"type\":\"string\"}},\"required\":[\"name\"]}}";

    @Test
    void anAnswerWithoutJsonStaysAsItIs() {
        for (String answer : List.of("Created the title [Zombie Slayer].", "Use {player} here.", "```\ncode\n```", "")) {
            assertEquals(answer, PlainAnswer.of(answer));
        }
    }

    @Test
    void valuesAreWrittenAsLines() {
        assertEquals("The title:\nDisplay name: Zombie \"Z\" {Slayer}\nHolders: 2\nActive: yes\nEnds: none\nTags:\n  - a\n  - b\nThat is all.",
                PlainAnswer.of("The title:\n{\"display_name\":\"Zombie \\\"Z\\\" {Slayer}\",\"holders\":2.0,\"active\":true,"
                        + "\"ends\":null,\"tags\":[\"a\",\"b\"]}\nThat is all."));
    }

    @Test
    void callsAndSchemasAreTakenOut() {
        assertEquals("I will create it.", PlainAnswer.of("I will create it.\n```json\n" + SCHEMA + "\n```"));
        assertEquals("Done.", PlainAnswer.of("<tool_call>{\"name\":\"create_title\",\"arguments\":{\"name\":\"a\"}}</tool_call>Done."));
        assertEquals(PlainAnswer.NOTHING_LEFT, PlainAnswer.of("[" + SCHEMA + "]"));
        assertEquals(PlainAnswer.NOTHING_LEFT, PlainAnswer.of("{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\"}}}"));
    }

    @Test
    void onlyAWrittenCallOfAnOfferedToolCounts() {
        List<ToolCall> wanted = List.of(new ToolCall("create_title", Map.of("name", "a")));
        for (String text : List.of("{\"name\":\"create_title\",\"arguments\":{\"name\":\"a\"}}",
                "Sure: [{\"tool\":\"create_title\",\"parameters\":{\"name\":\"a\"}}]",
                "{\"tool_calls\":[{\"function\":{\"name\":\"create_title\",\"arguments\":{\"name\":\"a\"}}}]}")) {
            assertEquals(wanted, toolCalls(text, "create_title"));
            assertEquals(List.of(), toolCalls(text, "delete_title"));
        }
        assertEquals(List.of(), toolCalls(SCHEMA, "create_title"));
        assertEquals(List.of(), toolCalls("No tool is needed.", "create_title"));
    }

    private static List<ToolCall> toolCalls(String content, String offered) {
        String message = new Gson().toJson(Map.of("choices", List.of(Map.of("message", Map.of("content", content)))));
        return new ChatResponse(JsonParser.parseString(message).getAsJsonObject()).toolCalls(Set.of(offered));
    }
}
