package com.wangzan101.mika.fork.computer

import com.wangzan101.mika.core.net.LocalHosts
import com.wangzan101.mika.settings.McpServerConfig
import com.wangzan101.mika.settings.McpServerStore
import com.wangzan101.mika.settings.McpTestResult
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Pairs a computer as one external MCP server entry (streamable-http, token auth).
 * No second transport: it only builds the config and delegates to [McpServerStore].
 */
class PairComputerStore(val store: McpServerStore) {

    fun pair(name: String, url: String, token: String): Result<McpServerConfig> {
        val trimmedUrl = url.trim()
        val httpUrl = trimmedUrl.toHttpUrlOrNull()
        val host = httpUrl?.host
        val allowLocalHttp = httpUrl?.scheme == "http" && host != null && LocalHosts.isPrivateOrMesh(host)
        val config = McpServerConfig(
            name = name.trim().ifBlank { "computer" },
            url = trimmedUrl,
            transport = "streamable-http",
            auth = "token",
            allowLocalHttp = allowLocalHttp,
        )
        return store.add(config, token.takeIf { it.isNotBlank() })
    }

    suspend fun test(config: McpServerConfig): Result<McpTestResult> = store.test(config)

    fun remove(id: String) = store.remove(id)
}
