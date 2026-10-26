package io.github.mcpaimon.mcagents.bukkit.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * The {@code modalities/} folder: one JSON file per modality naming the
 * alternative models that can be used for it.
 *
 * <pre>
 * plugins/MCAgents/modalities/text.json
 * {
 *   "model": "openrouter/free"
 * }
 * </pre>
 *
 * <p>The nine files — {@code text.json}, {@code image.json}, {@code video.json},
 * {@code speech.json}, {@code decisions.json}, {@code embeddings.json},
 * {@code rerank.json}, {@code transcription.json} and {@code audio.json} — are
 * written on enable when missing, each with {@value AgentsConfig#DEFAULT_MODEL},
 * and never overwritten. A file may name one model with {@code "model"}, or
 * several with a {@code "models"} array. Every model named is registered on
 * startup, so it can be selected, and is listed for plugins built on MCAgents
 * through {@code AbstractMCAgentsPlugin#getAgentsAlternatives(String)}.</p>
 */
public final class ModalityFiles {

    /**
     * The folder's name, inside the plugin's data folder.
     */
    public static final String FOLDER = "modalities";

    /**
     * The body a missing file is written with.
     */
    static final String DEFAULT_BODY = "{\n  \"model\": \"" + AgentsConfig.DEFAULT_MODEL + "\"\n}\n";

    /**
     * Prevents instantiation: this class is a holder of static helpers.
     */
    private ModalityFiles() {
    }

    /**
     * Writes every missing modality file, and reads them all.
     *
     * @param dataFolder The plugin's data folder.
     * @param logger     The plugin logger, for files that cannot be written or read.
     * @return The alternative models of each modality, lower-cased, without
     *         duplicates; an unreadable file contributes none.
     */
    public static Map<AgentsConfig.Modality, List<String>> load(Path dataFolder, Logger logger) {
        Path folder = dataFolder.resolve(FOLDER);
        Map<AgentsConfig.Modality, List<String>> alternatives = new EnumMap<>(AgentsConfig.Modality.class);
        for (AgentsConfig.Modality modality : AgentsConfig.Modality.values()) {
            Path file = folder.resolve(modality.key() + ".json");
            try {
                if (Files.notExists(file)) {
                    Files.createDirectories(folder);
                    Files.writeString(file, DEFAULT_BODY, StandardCharsets.UTF_8);
                }
                alternatives.put(modality, parse(Files.readString(file, StandardCharsets.UTF_8)));
            } catch (IOException | JsonParseException | IllegalStateException e) {
                logger.warning("Could not read " + FOLDER + "/" + file.getFileName() + ": " + e.getMessage()
                        + ". Its alternative models are ignored until it is fixed.");
                alternatives.put(modality, List.of());
            }
        }
        return Collections.unmodifiableMap(alternatives);
    }

    /**
     * Reads the models named in one file's body.
     *
     * @param body The JSON body.
     * @return The models, lower-cased, in order, without duplicates or blanks.
     * @throws JsonParseException    When the body is not JSON.
     * @throws IllegalStateException When the body is not a JSON object.
     */
    static List<String> parse(String body) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        List<String> models = new ArrayList<>();
        add(models, root.get("model"));
        JsonElement list = root.get("models");
        if (list != null && list.isJsonArray()) {
            for (JsonElement entry : list.getAsJsonArray()) {
                add(models, entry);
            }
        }
        return List.copyOf(models);
    }

    /**
     * Adds one model entry when it is a non-blank string not yet listed.
     *
     * @param models The list.
     * @param entry  The entry; may be null.
     */
    private static void add(List<String> models, JsonElement entry) {
        if (entry == null || !entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) {
            return;
        }
        String model = AgentsConfig.normalizeModel(entry.getAsString());
        if (!model.isEmpty() && !models.contains(model)) {
            models.add(model);
        }
    }
}
