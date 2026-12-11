package com.wangzan101.mika.fork.coding

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException

/**
 * Asks a Git host whether a clone URL points at a repository that exists.
 *
 * The check uses the Git smart-HTTP discovery endpoint (`info/refs?service=git-upload-pack`):
 * 200 means a public repository and 404/410 means it is not there. A 401/403 is ambiguous: hosts
 * such as GitHub also answer 401 for a missing repository, so the check then asks for the normal
 * web page: 200 means a private repository, 404 means it does not exist. SSH URLs (`git@host:path`)
 * and `git://` URLs cannot be probed from here, so they pass and the agent reports a failed clone
 * in the chat.
 */
object GitRepoCheck {
    sealed interface Result {
        /** The repository exists, or it exists but needs credentials. */
        data object Exists : Result

        /** The host answered that there is no repository at this URL. */
        data object NotFound : Result

        /** The check did not answer either way; [message] tells the user what to fix. */
        data class Problem(val message: String) : Result
    }

    suspend fun check(raw: String): Result = withContext(Dispatchers.IO) { checkNow(raw) }

    /** The discovery URL for an HTTP(S) clone URL; null for SSH and `git://` URLs. */
    internal fun discoveryUrl(raw: String): URL? = webUrl(raw)?.let { base ->
        runCatching { URL("${base}/info/refs?service=git-upload-pack") }.getOrNull()
    }

    /** The normal web page of the repository, without `.git`; null for SSH and `git://` URLs. */
    internal fun pageUrl(raw: String): URL? = webUrl(raw)?.let { base ->
        val page = base.removeSuffix(".git")
        runCatching { URL(page) }.getOrNull()
    }

    private fun webUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return null
        return trimmed
    }

    private fun checkNow(raw: String): Result {
        val url = discoveryUrl(raw) ?: return Result.Exists
        val code = statusOf(url) ?: return Result.Problem("Cannot check that URL. Check the spelling.")
        return when (code) {
            HttpURLConnection.HTTP_OK -> Result.Exists
            HttpURLConnection.HTTP_NOT_FOUND, HttpURLConnection.HTTP_GONE -> Result.NotFound
            HttpURLConnection.HTTP_UNAUTHORIZED, HttpURLConnection.HTTP_FORBIDDEN -> {
                // The host needs credentials. A 401 alone does not prove that the repository exists,
                // so ask for the web page too: 404 there means it is missing or private.
                when (pageUrl(raw)?.let { statusOf(it) }) {
                    HttpURLConnection.HTTP_NOT_FOUND, HttpURLConnection.HTTP_GONE -> Result.NotFound
                    HttpURLConnection.HTTP_OK -> Result.Exists
                    null -> Result.Exists
                    else -> Result.Exists
                }
            }
            else -> Result.Problem("The Git server answered HTTP $code. Check the URL.")
        }
    }

    /** HTTP status of one GET, or null when the request cannot be made at all. */
    private fun statusOf(url: URL): Int? {
        val conn = try {
            url.openConnection() as HttpURLConnection
        } catch (e: IOException) {
            return null
        } catch (e: ClassCastException) {
            return null
        }
        return try {
            conn.requestMethod = "GET"
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "git/2.0")
            conn.setRequestProperty("Accept", "*/*")
            conn.responseCode
        } catch (e: UnknownHostException) {
            null
        } catch (e: IOException) {
            null
        } catch (e: SecurityException) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private const val CONNECT_TIMEOUT_MS = 8000
    private const val READ_TIMEOUT_MS = 8000
}
