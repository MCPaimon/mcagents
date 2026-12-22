package io.github.mcpaimon.mcagents.bukkit.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.logging.Logger;

/** A JSON object in a file that the server owner may edit: one entry per id. */
final class JsonMapFile {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private final Logger logger;

    JsonMapFile(Path file, Logger logger) {
        this.file = file;
        this.logger = logger;
    }

    /** Reads the file, writing it first when it is missing. Empty when it cannot be read. */
    synchronized Optional<JsonObject> load(JsonObject defaults) {
        if (Files.notExists(this.file)) {
            write(defaults);
            this.logger.info("Created default " + this.file.getFileName() + ".");
        }
        return read();
    }

    synchronized void put(String id, JsonElement value) {
        // Writing over a file that cannot be read would lose every entry in it.
        read().ifPresentOrElse(entries -> {
            entries.add(id, value);
            write(entries);
        }, () -> this.logger.warning("'" + id + "' was not saved. Fix " + this.file.getFileName() + " first."));
    }

    private Optional<JsonObject> read() {
        if (Files.notExists(this.file)) {
            return Optional.of(new JsonObject());
        }
        try {
            return Optional.of(JsonParser.parseString(Files.readString(this.file)).getAsJsonObject());
        } catch (IOException | JsonParseException | IllegalStateException e) {
            this.logger.warning("Failed to read " + this.file.getFileName() + ": " + e.getMessage());
            return Optional.empty();
        }
    }

    private void write(JsonObject entries) {
        try {
            Files.createDirectories(this.file.getParent());
            Files.writeString(this.file, GSON.toJson(entries), StandardCharsets.UTF_8);
        } catch (IOException e) {
            this.logger.warning("Failed to write " + this.file.getFileName() + ": " + e.getMessage());
        }
    }
}
