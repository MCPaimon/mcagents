# SpigotMC Concurrency & Standards

- Use the standard Bukkit scheduler (`BukkitScheduler`) for task management and scheduling.
- Ensure all heavy computations, API calls, and database interactions run asynchronously off the main server thread using `runTaskAsynchronously`.
- Synchronize back to the main thread with `runTask` only when interacting with thread-unsafe Bukkit API methods.
- SpigotMC does not bundle the Adventure API; send player messages using the legacy Bukkit messaging APIs.
