package com.wangzan101.mika.fork.computer

import com.wangzan101.mika.settings.McpServerConfig
import com.wangzan101.mika.settings.McpServerStore
import com.wangzan101.mika.settings.McpTestResult
import java.util.UUID

/**
 * Pairs a computer as one external MCP server entry (streamable-http, token auth).
 * No second transport: it only builds the config and delegates to [McpServerStore].
 *
 * [save] is idempotent: with the same [McpServerConfig.id] it updates the existing entry, so a
 * second "Save" never leaves a duplicate row.
 */
class PairComputerStore(val store: McpServerStore) {

    /** One entry from the screen's fields. A null [id] means "new pairing". */
    fun config(id: String?, name: String, url: String, allowLocalHttp: Boolean): McpServerConfig =
        McpServerConfig(
            id = id ?: UUID.randomUUID().toString(),
            name = name.trim().ifBlank { "computer" },
            url = normalizeUrl(url),
            transport = "streamable-http",
            auth = "token",
            allowLocalHttp = allowLocalHttp,
        )

    /** Add or update the entry, then store the token encrypted. A blank token keeps the saved one. */
    fun save(config: McpServerConfig, token: String): Result<McpServerConfig> {
        val exists = store.servers.value.any { it.id == config.id }
        val saved = if (exists) store.update(config) else store.add(config)
        if (saved.isSuccess && token.isNotBlank()) store.setToken(config.id, token)
        return saved
    }

    suspend fun test(config: McpServerConfig): Result<McpTestResult> = store.test(config)

    fun remove(id: String) = store.remove(id)

    companion object {
        /**
         * The endpoint path of an MCP server is `/mcp`; people copy the host and port only, which
         * then answers HTTP 404 on every request. Add the path when the URL has none, and drop a
         * trailing slash so `http://host:8766/` and `http://host:8766` give the same entry.
         */
        fun normalizeUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty() || "://" !in trimmed) return trimmed
            val afterScheme = trimmed.indexOf("://") + 3
            val hasPath = trimmed.indexOf('/', afterScheme) >= 0
            return if (hasPath) trimmed else "$trimmed/mcp"
        }
    }
}
