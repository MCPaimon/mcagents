/**
 * The plugin's on-disk registries.
 *
 * <p>Holds {@link io.github.mcpaimon.mcagents.bukkit.storage.FileStorageBackend}, the
 * implementation of the provider's storage SPI that reads and writes
 * {@code categories.json} and {@code prompts.json} under the plugin's data
 * folder, creating each with sensible defaults on first run. Keeping the file
 * format here is what lets the pure Java layer stay free of it.</p>
 */
package io.github.mcpaimon.mcagents.bukkit.storage;
