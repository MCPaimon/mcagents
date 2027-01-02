---
name: Player Model
description: Release 11.0.0, every player chooses any text model, and nobody has to add it first.
tags:
  - agents/history
date: 2027-01-02
---

# Player Model

- `ModelChoice` checks and stores a choice, `TextModels` tells whether a model writes text. OpenRouter is asked with `GET /model/{author}/{slug}`, whose `architecture.output_modalities` says what a model makes. Another provider does not say it, so the model answers one short message on the key of the person.
- A model that makes something beside text is refused too, except the routers named `openrouter/...`.
- Gone: `/agents model add` and `remove`, `create_model`, `delete_model`, `CreateModelEvent`, `removeModel`, `mcpaimon.mcagents.admin.model`. The setting `modalities` is now `suggested_models`.
- `find_player` is for operators, and tells the first and the last visit.
- The answers of OpenRouter were read with real requests. The plugin itself was not tried on a live server.
