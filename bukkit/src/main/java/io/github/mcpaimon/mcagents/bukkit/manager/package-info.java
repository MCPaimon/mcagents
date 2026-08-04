/**
 * The in-memory state behind the command and the chat listener.
 *
 * <p>Each manager owns one concern: the prompt registry
 * ({@code PromptManager}), the automated test registry
 * ({@code TesterManager}), the conversation memory that lets a chat session
 * continue across messages ({@code ChatMemoryManager}), and the one-request-at-
 * a-time guard with its countdown ({@code PendingRequestManager}). They are
 * shared between the command and the listener, so both sides of a session see
 * the same state.</p>
 */
package io.github.mcpaimon.mcagents.bukkit.manager;
