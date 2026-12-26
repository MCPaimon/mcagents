/**
 * The agent roster: the kinds of agent, and
 * the control tools of a workflow: {@code spawn_slave} and {@code continue_slave} for a master,
 * {@code report_to_master} for a slave, and {@code finish_task} to end the work.
 *
 * <p>Pure Java, like the rest of this module. The workflow that runs the
 * agents lives in MCAgents' common module and supplies the
 * {@link io.github.mcpaimon.mcagents.tools.agent.SlaveSpawner}.</p>
 */
package io.github.mcpaimon.mcagents.tools.agent;
