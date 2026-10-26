/**
 * The agent roster: the kinds of agent and the modalities they run on, and
 * the two control tools a workflow's agents use — {@code spawn_agent} to hand
 * work to another agent, and {@code finish_task} to end the workflow.
 *
 * <p>Pure Java, like the rest of this module. The workflow that runs the
 * agents lives in MCAgents' common module and supplies the
 * {@link io.github.mcpaimon.mcagents.tools.agent.AgentSpawner}.</p>
 */
package io.github.mcpaimon.mcagents.tools.agent;
