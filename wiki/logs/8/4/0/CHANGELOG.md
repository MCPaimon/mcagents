# Changelog: 8.4.0

**Released:** 2026-12-25

Fixes from a security check of the plugin. The AI asks before it changes something, and keys stay out of the log.

## Added

- `/agents confirm <code>`: when the AI wants to use a tool that changes something, you see the tool and all its values first. It runs only after you type this, once, within 2 minutes.

## Fixed

- A text of a player could make the AI change keys, models or prompts.
- Every player could read the log of the whole network through `ask_global`. Now only the server and holders of `mcvassago.mclog.search` can.
- Stored API keys use strong encryption now (AES-256-GCM), and a key works only for the account it belongs to.
- `/agents token set` takes no key any more. It asks for it in chat, where only you see it, because a server writes every command to its log.
- An AI call ends after 120 seconds. One request starts at most 10 agents, and an agent that ran out of time stops spending.
- On Windows, a value could run as a command in a script tool.
- A tool whose permission node nobody declared was open to everyone. It is now for operators only.
- A database that was down at the start is tried again.
- A player has at most 50 saved prompts of 4000 characters.

## Changed

- MySQL and PostgreSQL connections are encrypted when the database can do it. The new key `ssl: true` also checks the certificate.
- The central server must have an `https` address, unless it runs on the same machine. An issued key (`mcc_...`) signs each request and is never sent.
- Script tools read their values as JSON from standard input. They have 30 seconds.
- For other plugins: `askGlobalAgent` has a third value, whether the log may be read.

## Upgrading

Needs MCLibs 0.8.0 or newer. Update MCLibs first, then replace the jar and restart. Every player must store their API key again. Change your own script tools to read standard input.
