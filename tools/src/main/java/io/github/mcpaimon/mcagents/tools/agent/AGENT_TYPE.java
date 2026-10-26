package io.github.mcpaimon.mcagents.tools.agent;

import java.util.Locale;

/**
 * The kinds of agent a manager may spawn with {@code spawn_agent}.
 *
 * <p>Each type carries the description the manager reads when it decides
 * which agent fits a piece of work. New types are added here, and the
 * {@code spawn_agent} schema picks them up on its own.</p>
 */
public enum AGENT_TYPE {

    // Management & Control

    /** Manages workflows, oversees operations, and delegates tasks to other specialized agents. */
    ORCHESTRATOR("Manages workflows, oversees operations, and delegates tasks to other specialized agents."),
    /** Breaks down large, complex tasks into smaller, manageable sub-tasks before delegation. */
    PLANNER("Breaks down large, complex tasks into smaller, manageable sub-tasks before delegation."),
    /** Analyzes the task requirements and routes the job to the agent with the most appropriate modality. */
    ROUTER("Analyzes the task requirements and routes the job to the agent with the most appropriate modality."),

    // Execution & Processing

    /** Executes commands and directly processes the assigned tasks. */
    EXECUTOR("Executes commands and directly processes the assigned tasks."),
    /** Creates new content based on prompts, such as text, images, video, or speech. */
    GENERATOR("Creates new content based on prompts, such as text, images, video, or speech."),
    /** Performs deep data analysis, evaluates embeddings, and handles reranking or logical decisions. */
    ANALYZER("Performs deep data analysis, evaluates embeddings, and handles reranking or logical decisions."),
    /** Extracts key information, structured data, or features from raw inputs. */
    EXTRACTOR("Extracts key information, structured data, or features from raw inputs (e.g., audio transcription)."),
    /** Condenses large volumes of data into concise, relevant, and focused summaries. */
    SUMMARIZER("Condenses large volumes of data into concise, relevant, and focused summaries."),
    /** Translates languages or converts data structures from one format or modality to another. */
    TRANSLATOR("Translates languages or converts data structures from one format or modality to another."),

    // Validation & Monitoring

    /** Observes and tracks the real-time operational status, progress, and health of agents in the system. */
    MONITOR("Observes and tracks the real-time operational status, progress, and health of agents in the system."),
    /** Reviews outputs for factual accuracy, security standards, and strict compliance with system rules. */
    AUDITOR("Reviews outputs for factual accuracy, security standards, and strict compliance with system rules."),
    /** Evaluates whether the final generated output strictly meets the original conditions and task requirements. */
    VALIDATOR("Evaluates whether the final generated output strictly meets the original conditions and task requirements."),
    /** Identifies flaws or weaknesses in outputs and provides constructive feedback for further refinement. */
    CRITIC("Identifies flaws or weaknesses in outputs and provides constructive feedback for further refinement.");

    /**
     * What this type of agent does, as the manager reads it.
     */
    private final String description;

    AGENT_TYPE(String description) {
        this.description = description;
    }

    /**
     * Gets the key this type is named by in a tool call.
     *
     * @return The lower-case key, such as {@code planner}.
     */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Gets what this type of agent does.
     *
     * @return The description.
     */
    public String description() {
        return this.description;
    }

    /**
     * Finds a type by key, ignoring case and surrounding spaces.
     *
     * @param key The key, such as {@code executor}.
     * @return The type, or null when no type has that key.
     */
    public static AGENT_TYPE fromKey(String key) {
        if (key == null) {
            return null;
        }
        for (AGENT_TYPE type : values()) {
            if (type.key().equalsIgnoreCase(key.trim())) {
                return type;
            }
        }
        return null;
    }
}
