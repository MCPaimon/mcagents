package io.github.mcpaimon.mcagents.common;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Keeps {@link MCAgentsProvider} an API file: it hands over, and other classes do the work. */
class ProviderApiFileTest {

    private static final Pattern LOGIC = Pattern.compile(
            "\\bfor \\(|\\bwhile \\(|\\.stream\\(\\)|\\bsynchronized\\b|new Thread|static .*\\binstance\\b|\\.then|->");

    @Test
    void theProviderHoldsNoLogic() throws IOException {
        Path source = Path.of("src/main/java/io/github/mcpaimon/mcagents/common/MCAgentsProvider.java");
        String code = Files.readString(source).replaceAll("(?s)/\\*.*?\\*/", "");
        assertEquals(List.of(), code.lines().filter(line -> LOGIC.matcher(line).find()).toList());
    }
}
