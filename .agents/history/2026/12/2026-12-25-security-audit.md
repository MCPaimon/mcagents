---
name: Security Audit
description: The findings of the security audit of 2026-12-25 and how each was fixed.
tags:
  - agents/history
date: 2026-12-25
---

# Security Audit

- Any player could read the log of the whole network through `ask_global`. It now sends `include_logs`, true only for the server and holders of `mcvassago.mclog.search`.
- Text written by players could make the AI change keys and models. Such tools now wait for `/agents confirm`, and tool results travel as marked data beside the prompt ([[0010-a-person-confirms-tool-calls]]).
- An AI call had no time limit and held a thread of the common pool. It now holds no thread and ends after 120 seconds; storage and scripts have threads of their own; a session has at most 10 agents.
- An agent that timed out kept working. It now stops, and so do all agents of a request that was given up.
- Script arguments were put on the command line, where `cmd.exe` ran a part of them. They now go to standard input, and a script ends after 30 seconds.
- `/agents token set <key>` left the key in the server log. MCAgents now asks for it in a cancelled chat message. Transcripts, provider errors and header errors no longer show a key.
- Stored keys used AES-CBC with one SHA-256 of the secret. They now use AES-256-GCM bound to the account, and PBKDF2. Keys stored before have to be set again.
- A tool that named an undeclared node was open to everyone. It is now for operators.
- MySQL ran without TLS. Both SQL servers are encrypted when they can, and `ssl: true` checks the certificate.
- A database that was down at the start stayed unusable until a restart, and looked like a missing key. The setup now runs again.
- An account could store prompts without end. It now has 50, with limits for id and text. `chat_history` on MySQL holds 16 MB instead of 64 KB.
- MCLibs is 0.8.0: an issued central key signs each request, and `http` is refused except to this machine.
- Checked: `./gradlew build` passes. MySQL, PostgreSQL, MongoDB and Windows scripts were not run.
- The MCLibs libraries are named `mclibs-*` from 0.8.0 on, because the owner renames the repository to `mclibs`.
