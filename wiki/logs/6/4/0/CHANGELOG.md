# Changelog — 6.4.0

**Released:** 2026-10-26

MCAgents drops the `openrouter.models` list from `config.yml`. Further models
are now listed per modality in the `modalities/` folder introduced in 6.3.0.

## Removed

- The `openrouter:` block (`models: []`) from every platform `config.yml`, and
  the code that read `openrouter.models` (#47). A file that still carries the
  block starts normally and the list is ignored; move its models into the
  matching `modalities/*.json`.

## Changed

- A `config.yml` with neither `agents.text` nor `agents.model` now runs on
  `openrouter/free` instead of the first entry of `openrouter.models` (#47).
