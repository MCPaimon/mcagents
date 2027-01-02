---
name: Changes Run Once
description: Release 10.4.1, a change that worked is never run again for the same request.
tags:
  - agents/history
date: 2027-01-02
---

# Changes Run Once

- The AI is asked again after each round and sometimes asked for the same change once more. Only the third equal round was stopped, so a player got two of each.
- `DoneChanges` keeps the changes of one agent that worked. The same call in a later round gets the earlier result and is not run. Equal calls of one round all run, failed ones may be tried again, and reading tools are not limited.
- A change is a tool whose `needsConfirmation()` is true. Each slave has its own `DoneChanges`.
- The results the AI reads name the arguments of each call, and the prompt says that they are done.
- A change with other arguments cannot be recognised as a repeat.
