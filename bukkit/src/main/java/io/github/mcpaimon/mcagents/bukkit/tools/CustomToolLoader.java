package io.github.mcpaimon.mcagents.bukkit.tools;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import io.github.mcpaimon.mcagents.common.MCAgentsProvider;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Scans and loads custom script tools and categories from the file system.
 */
public class CustomToolLoader {

    /**
     * Prevents instantiation: this class is a holder of static tool loading helpers.
     */
    private CustomToolLoader() {
    }

    /**
     * The JSON codec used to read and write the category file, pretty printed
     * because an operator edits it by hand.
     */
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * Loads categories from a JSON file. If the file does not exist, 
     * it generates a default categories.json file.
     *
     * @param categoryFile The JSON file containing category definitions.
     * @param provider     The MCAgentsProvider instance to register categories to.
     * @param logger       The plugin logger.
     */
    public static void loadCategories(File categoryFile, MCAgentsProvider provider, Logger logger) {
        if (!categoryFile.exists()) {
            try {
                categoryFile.getParentFile().mkdirs();
                Map<String, String> defaultCategories = new HashMap<>();
                defaultCategories.put("account_management", "Tools for managing user API tokens and accounts.");
                defaultCategories.put("system_management", "Tools for managing the AI plugin system, platforms, and models.");
                defaultCategories.put("admin", "Administrative tools that require operator (OP) permissions.");
                defaultCategories.put("time", "Tools related to checking the current time and date.");
                defaultCategories.put("climate", "Tools related to checking the weather and climate conditions.");

                Files.writeString(categoryFile.toPath(), GSON.toJson(defaultCategories), StandardCharsets.UTF_8);
                logger.info("Created default categories.json in " + categoryFile.getParentFile().getName());
            } catch (IOException e) {
                logger.warning("Failed to create default categories.json: " + e.getMessage());
                return;
            }
        }

        try {
            String content = Files.readString(categoryFile.toPath(), StandardCharsets.UTF_8);
            Type type = new TypeToken<Map<String, String>>(){}.getType();
            Map<String, String> categories = GSON.fromJson(content, type);

            if (categories != null) {
                for (Map.Entry<String, String> entry : categories.entrySet()) {
                    provider.createCategory(entry.getKey(), entry.getValue());
                }
                logger.info("Successfully loaded " + categories.size() + " categories from categories.json.");
            }
        } catch (Exception e) {
            logger.severe("Failed to load categories.json: " + e.getMessage());
        }
    }

    /**
     * Recursively loads custom tools from the specified directory.
     * If the directory does not exist or is empty, it will create the directory along with default example files.
     *
     * @param dir      The root directory to scan.
     * @param provider The MCAgentsProvider instance to register tools to.
     * @param logger   The plugin logger.
     */
    public static void loadCustomTools(File dir, MCAgentsProvider provider, Logger logger) {
        boolean isNewOrEmpty = false;

        if (!dir.exists()) {
            if (dir.mkdirs()) {
                isNewOrEmpty = true;
            } else {
                logger.warning("Failed to create custom tools directory at: " + dir.getAbsolutePath());
                return;
            }
        } else {
            File[] existingFiles = dir.listFiles();
            if (existingFiles == null || existingFiles.length == 0) {
                isNewOrEmpty = true;
            }
        }

        if (isNewOrEmpty) {
            logger.info("Custom tools directory is empty or not found. Creating default examples...");
            createExamples(dir, logger);
        }

        File[] files = dir.listFiles();
        if (files == null) return;

        for (File file : files) {
            if (file.isDirectory()) {
                loadCustomTools(file, provider, logger);
            } else if (file.getName().endsWith(".md") && !file.getName().equalsIgnoreCase("README.md")) {
                loadToolFromMarkdown(file, provider, logger);
            }
        }
    }

    /**
     * Registers one script tool from its Markdown definition.
     *
     * <p>The definition names the tool, describes it, lists its categories,
     * and carries its argument schema. A file missing any of those is
     * reported and skipped, so one broken definition never stops the
     * others from loading.</p>
     *
     * @param mdFile   The Markdown definition to read.
     * @param provider The provider the tool is registered with.
     * @param logger   The plugin logger used to report a broken definition.
     */
    private static void loadToolFromMarkdown(File mdFile, MCAgentsProvider provider, Logger logger) {
        try {
            String content = Files.readString(mdFile.toPath(), StandardCharsets.UTF_8);
            String name = extractTag(content, "[NAME]");
            String description = extractTag(content, "[DESCRIPTION]");
            String categoriesStr = extractTag(content, "[CATEGORIES]");
            String schema = extractSchema(content);
            String permission = extractTag(content, "[PERMISSION]");

            if (name == null || description == null || schema == null) {
                logger.warning("Failed to parse required metadata ([NAME], [DESCRIPTION], [SCHEMA]) from " + mdFile.getName());
                return;
            }

            List<String> categories = new ArrayList<>();
            if (categoriesStr != null && !categoriesStr.isBlank()) {
                categories.addAll(Arrays.asList(categoriesStr.split(",")));
                categories.replaceAll(String::trim);
            }

            String baseName = mdFile.getName().replace(".md", "");
            File pyFile = new File(mdFile.getParentFile(), baseName + ".py");
            File shFile = new File(mdFile.getParentFile(), baseName + ".sh");
            File batFile = new File(mdFile.getParentFile(), baseName + ".bat");

            File scriptFile = null;
            if (pyFile.exists()) {
                scriptFile = pyFile;
            } else if (batFile.exists()) {
                scriptFile = batFile;
            } else if (shFile.exists()) {
                scriptFile = shFile;
            }

            if (scriptFile != null) {
                // Ensure scripts are executable if they are .sh
                if (!scriptFile.canExecute() && scriptFile.getName().endsWith(".sh")) {
                    scriptFile.setExecutable(true);
                }

                ScriptAITool tool = new ScriptAITool(name, description, schema, categories, scriptFile, permission);
                provider.registerTool(tool);
                logger.info("Successfully loaded custom tool: " + name + " -> [" + scriptFile.getName() + "]");
            } else {
                logger.warning("No executable script (.py, .sh, .bat) found for tool definition: " + mdFile.getName());
            }

        } catch (Exception e) {
            logger.severe("Error reading markdown tool definition " + mdFile.getName() + ": " + e.getMessage());
        }
    }

    /**
     * Reads the single-line value of a tag from a tool definition.
     *
     * @param content The definition's text.
     * @param tag     The tag to read, for example {@code [NAME]}.
     * @return The value, or null when the tag is absent.
     */
    private static String extractTag(String content, String tag) {
        String searchTag = tag + ":";
        int index = content.indexOf(searchTag);
        if (index == -1) return null;
        int start = index + searchTag.length();
        int end = content.indexOf('\n', start);
        if (end == -1) end = content.length();
        return content.substring(start, end).trim();
    }

    /**
     * Reads the argument schema, which runs from the {@code [SCHEMA]} tag to
     * the end of the definition because JSON spans many lines.
     *
     * @param content The definition's text.
     * @return The schema, or null when the tag is absent.
     */
    private static String extractSchema(String content) {
        int start = content.indexOf("[SCHEMA]:");
        if (start == -1) return null;
        start += "[SCHEMA]:".length();
        return content.substring(start).trim();
    }

    /**
     * Creates default example files and directories when the tools folder is initialized.
     *
     * @param dir    The root tools directory.
     * @param logger The plugin logger.
     */
    private static void createExamples(File dir, Logger logger) {
        try {
            boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");

            // Create README.md
            File readme = new File(dir, "README.md");
            String readmeText = "# Central Index for External Tools\n\n" +
                    "This folder contains external scripts (`.py`, `.sh`, `.bat`) that act as tools for the AI agents.\n" +
                    "Each script MUST be accompanied by an identically named `.md` file that provides the necessary context and JSON schemas for the LLM to understand how to use it.\n\n" +
                    "## Setting Categories\n" +
                    "To assign a tool to a specific category, you must ensure the category is defined in the `categories.json` file located in the parent directory.\n" +
                    "Then, reference its exact key in your `.md` file using the `[CATEGORIES]:` tag.\n\n" +
                    "Example:\n" +
                    "`[CATEGORIES]: time, climate`\n";
            Files.writeString(readme.toPath(), readmeText, StandardCharsets.UTF_8);

            // Create climate directory and files
            File climateDir = new File(dir, "climate");
            climateDir.mkdirs();

            File getWeatherMd = new File(climateDir, "get_weather.md");
            String getWeatherMdText = "[NAME]: get_weather\n" +
                    "[DESCRIPTION]: Fetches the real-time weather information for a specified location.\n" +
                    "[CATEGORIES]: climate\n" +
                    "[SCHEMA]:\n" +
                    "{\n" +
                    "  \"type\": \"object\",\n" +
                    "  \"properties\": {\n" +
                    "    \"location\": {\n" +
                    "      \"type\": \"string\",\n" +
                    "      \"description\": \"The city and country to check the weather for (e.g., Bangkok, TH)\"\n" +
                    "    }\n" +
                    "  },\n" +
                    "  \"required\": [\"location\"]\n" +
                    "}";
            Files.writeString(getWeatherMd.toPath(), getWeatherMdText, StandardCharsets.UTF_8);

            File getWeatherPy = new File(climateDir, "get_weather.py");
            String getWeatherPyText = "import sys\n" +
                    "import json\n" +
                    "import urllib.request\n" +
                    "import urllib.parse\n\n" +
                    "def main():\n" +
                    "    if len(sys.argv) < 2:\n" +
                    "        print(\"Error: Missing JSON argument payload.\")\n" +
                    "        return\n\n" +
                    "    try:\n" +
                    "        # The Java plugin passes the AI's arguments as a JSON string in argv[1]\n" +
                    "        args = json.loads(sys.argv[1])\n" +
                    "        location = args.get(\"location\", \"Bangkok\")\n\n" +
                    "        # Encode location for URL safely (e.g., converting spaces to %20)\n" +
                    "        safe_location = urllib.parse.quote(location)\n" +
                    "        \n" +
                    "        # We use wttr.in with '?format=j1' to get a rich JSON response back\n" +
                    "        url = f\"https://wttr.in/{safe_location}?format=j1\"\n" +
                    "        \n" +
                    "        # Send a real-time HTTP Request via Python's built-in urllib\n" +
                    "        req = urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0'})\n" +
                    "        with urllib.request.urlopen(req, timeout=10) as response:\n" +
                    "            data = json.loads(response.read().decode())\n" +
                    "            \n" +
                    "            # Extract real-time weather information from the JSON data\n" +
                    "            current_condition = data['current_condition'][0]\n" +
                    "            temp_c = current_condition['temp_C']\n" +
                    "            weather_desc = current_condition['weatherDesc'][0]['value']\n" +
                    "            humidity = current_condition['humidity']\n" +
                    "            wind_speed = current_condition['windspeedKmph']\n\n" +
                    "            # Print the formatted result back to the Java plugin/AI agent\n" +
                    "            print(f\"Real-time weather for {location}: {temp_c}°C, {weather_desc}. Humidity: {humidity}%, Wind Speed: {wind_speed} km/h.\")\n" +
                    "        \n" +
                    "    except urllib.error.URLError as e:\n" +
                    "        print(f\"API Error: Unable to fetch weather data from service ({e.reason}).\")\n" +
                    "    except KeyError:\n" +
                    "        print(\"Error: Received unexpected JSON structure from weather API.\")\n" +
                    "    except json.JSONDecodeError:\n" +
                    "        print(\"Error: Invalid JSON payload received from Java plugin.\")\n" +
                    "    except Exception as e:\n" +
                    "        print(f\"Error executing real-time python weather tool: {str(e)}\")\n\n" +
                    "if __name__ == \"__main__\":\n" +
                    "    main()\n";
            Files.writeString(getWeatherPy.toPath(), getWeatherPyText, StandardCharsets.UTF_8);

            // Create time directory and files
            File timeDir = new File(dir, "time");
            timeDir.mkdirs();

            File getLocalTimeMd = new File(timeDir, "get_local_time.md");
            String getLocalTimeMdText = "[NAME]: get_local_time\n" +
                    "[DESCRIPTION]: Returns the current local date and time of the host server.\n" +
                    "[CATEGORIES]: time\n" +
                    "[SCHEMA]:\n" +
                    "{\n" +
                    "  \"type\": \"object\",\n" +
                    "  \"properties\": {},\n" +
                    "  \"required\": []\n" +
                    "}";
            Files.writeString(getLocalTimeMd.toPath(), getLocalTimeMdText, StandardCharsets.UTF_8);

            if (isWindows) {
                File getLocalTimeBat = new File(timeDir, "get_local_time.bat");
                String getLocalTimeBatText = "@echo off\n" +
                        "powershell -NoProfile -Command \"Write-Output ('Current server local time: ' + (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'))\"\n";
                Files.writeString(getLocalTimeBat.toPath(), getLocalTimeBatText, StandardCharsets.UTF_8);
            } else {
                File getLocalTimeSh = new File(timeDir, "get_local_time.sh");
                String getLocalTimeShText = "#!/bin/bash\n\n" +
                        "# Arguments are passed as a JSON string in $1, but we don't need them for this tool.\n" +
                        "# Print the current date and time\n" +
                        "date +\"Current server local time: %Y-%m-%d %H:%M:%S %Z\"\n";
                Files.writeString(getLocalTimeSh.toPath(), getLocalTimeShText, StandardCharsets.UTF_8);
                getLocalTimeSh.setExecutable(true);
            }

            logger.info("Successfully created default tool examples in " + dir.getName());

        } catch (IOException e) {
            logger.warning("Failed to create example files for custom tools folder: " + e.getMessage());
        }
    }
}
