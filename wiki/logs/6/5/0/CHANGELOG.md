# Changelog — 6.5.0

**Released:** 2026-10-26

Every prompt MCAgents answers is now handled by a manager agent of its own,
which hands the work to agents it spawns and writes the answer from their
reports. The workflow can loop without a limit, and a worker that runs out of
time reports a timeout instead of an answer.

## Added

- The agent roster in the `tools` module: `AGENT_TYPE` (13 agent types with
  their descriptions) and `MODALITY` (the nine modalities, of which `text`,
  `decisions`, `embeddings` and `rerank` are available) (#49).
- The `spawn_agent` tool, taking `agent-id`, `type`, `modality` and `task`,
  and the `finish_task` tool (#49). A modality that is not available answers
  `This {modality} service is not available.`
- A manager per prompt session that never works by itself: it assigns each
  piece of work with `spawn_agent`, runs agents in parallel, keeps agent ids
  unique within the session, and ends with `finish_task` (#50).
- Progress-listener overloads of `sendPrompt`, `sendPromptWithTools` and
  `continueChatWithTools`, which report when each agent is assigned, finishes
  or times out; `setModalityModel` and `INFINITE_WORKFLOW_ITERATIONS` on the
  provider (#50).
- `worker_timeout` in `config.yml` (default 120 seconds) and
  `setWorkerTimeout` on the provider: a worker that passes it sends its
  manager a timeout message in place of an answer (#51).

## Changed

- `max_workflow_iterations` accepts `infinite`, which lets the manager and its
  agents loop until they call `finish_task` (#50).
- Agents run on the model of their modality: text agents on the caller's own
  model, the others on `agents.{modality}` (#50).
