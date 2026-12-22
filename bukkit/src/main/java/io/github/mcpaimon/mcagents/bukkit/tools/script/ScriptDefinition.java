package io.github.mcpaimon.mcagents.bukkit.tools.script;

import io.github.mcpaimon.mcagents.common.prompt.ToolNames;
import io.github.mcpaimon.mcagents.tools.ToolAccess;

import java.util.List;
import java.util.Optional;

/**
 * The Markdown file that describes a script to the AI.
 *
 * @param name        The tool name.
 * @param description When the AI should use it.
 * @param categories  The categories it is found in.
 * @param permission  The node that gates it.
 * @param schema      The JSON schema of its arguments.
 */
record ScriptDefinition(String name, String description, List<String> categories, String permission, String schema) {

    /** Reads the tags of a definition, or returns empty when a required one is missing. */
    static Optional<ScriptDefinition> parse(String markdown) {
        String name = tag(markdown, "[NAME]");
        String description = tag(markdown, "[DESCRIPTION]");
        int schema = markdown.indexOf("[SCHEMA]:");
        if (name == null || description == null || schema < 0) {
            return Optional.empty();
        }
        String permission = tag(markdown, "[PERMISSION]");
        return Optional.of(new ScriptDefinition(name, description, ToolNames.parse(tag(markdown, "[CATEGORIES]")),
                permission == null || permission.isEmpty() ? ToolAccess.defaultPermission(name) : permission,
                markdown.substring(schema + "[SCHEMA]:".length()).trim()));
    }

    private static String tag(String markdown, String tag) {
        int start = markdown.indexOf(tag + ":");
        return start < 0 ? null : markdown.substring(start + tag.length() + 1).lines().findFirst().orElse("").trim();
    }
}
