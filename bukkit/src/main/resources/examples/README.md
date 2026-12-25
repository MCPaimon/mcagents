# Central Index for External Tools

This folder contains external scripts (`.py`, `.sh`, `.bat`) that act as tools for the AI agents.
Each script MUST be accompanied by an identically named `.md` file that provides the necessary context and JSON schemas for the LLM to understand how to use it.

## Reading the Arguments
MCAgents writes the arguments the AI chose to the standard input of the script, as one JSON object. They are text an AI wrote, often after a player asked for it: read them with a JSON parser and never put them into a shell command. What the script prints is the answer. A script is stopped after 30 seconds.

## Who May Use a Tool
Without a `[PERMISSION]:` tag every player may have the AI use the tool. With one, only operators and players who hold the node may.

## Setting Categories
To assign a tool to a specific category, you must ensure the category is defined in the `categories.json` file located in the parent directory.
Then, reference its exact key in your `.md` file using the `[CATEGORIES]:` tag.

Example:
`[CATEGORIES]: time, climate`
