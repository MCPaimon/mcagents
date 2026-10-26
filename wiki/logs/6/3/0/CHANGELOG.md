# Changelog — 6.3.0

**Released:** 2026-10-26

MCAgents now reads the nine-modality `agents` block it has shipped since #44,
and adds a `modalities/` folder of alternative models per modality. Existing
`config.yml` files keep working: an older `agents.model` is still read as the
text model.

## Added

- `agents.text`, `image`, `video`, `speech`, `decisions`, `embeddings`,
  `rerank`, `transcription` and `audio` are read from `config.yml`. `agents.text`
  is the server default model, and every modality's model is registered on
  startup (#45).
- `plugins/MCAgents/modalities/{modality}.json`, one file per modality, written
  on first start as `{"model": "openrouter/free"}` and never overwritten. A file
  names alternative models with `"model"` or a `"models"` list, and each one is
  registered on startup (#45).
- `AbstractMCAgentsPlugin#getAgentsText()`, `#getAgentsImage()`,
  `#getAgentsVideo()`, `#getAgentsSpeech()`, `#getAgentsDecisions()`,
  `#getAgentsEmbeddings()`, `#getAgentsRerank()`, `#getAgentsTranscription()`,
  `#getAgentsAudio()`, `#getAgentsModel(String)` and
  `#getAgentsAlternatives(String)`. Plugins whose own modality is `global` read
  these by reflection (#45).

## Changed

- The server default model is `agents.text`. `agents.model` is read only when
  `text` is missing (#45).
- The `config.yml` comments and the wiki describe the modalities and the folder
  (#45).

## Deprecated

- `agents.model`: still read as the text model when `agents.text` is missing.
  `AbstractMCAgentsPlugin#getAgentsModel()` stays and answers the text model.
