# Central Index for External Tools

This folder contains external scripts (`.py`, `.sh`, `.bat`) that act as tools for the AI agents.
Each script MUST be accompanied by an identically named `.md` file that provides the necessary context and JSON schemas for the LLM to understand how to use it.

## Setting Categories
To assign a tool to a specific category, you must ensure the category is defined in the `categories.json` file located in the parent directory.
Then, reference its exact key in your `.md` file using the `[CATEGORIES]:` tag.

Example:
`[CATEGORIES]: time, climate`
