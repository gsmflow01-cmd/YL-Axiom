package com.wangzan101.mika.fork.git

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException

/**
 * 和 GitHub 说话的那三件事:验证一个令牌、开一次设备码登录、开一个 PR。
 *
 * 只用 HttpURLConnection,和 [com.wangzan101.mika.fork.coding.GitRepoCheck] 一样不引第三方库。
 * 令牌只在请求头里出现,不写日志、不进异常消息。
 */
object GitHubApi {
    const val HOST = "github.com"
    const val API = "https://api.github.com"
    private const val UA = "Mika-Git/1.0"
    private val json = Json { ignoreUnknownKeys = true }
    private const val CONNECT_MS = 10_000
    private const val READ_MS = 15_000

    /**
     * 一次验证的结果;失败也带着能读的原因。[name] 是资料里的名字(可能为空,界面就用 [user]),
     * [scopes] 是 GitHub 在应答头里回的权限(经典令牌才有;细粒度令牌留空)。
     */
    data class Verified(
        val ok: Boolean,
        val user: String = "",
        val name: String = "",
        val canPush: Boolean = false,
        val scopes: String = "",
        val message: String = "",
    )

    /** 查 `/user`,有仓库时再查它的 `permissions.push`。 */
    suspend fun verify(token: String, repo: String? = null): Verified = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext Verified(false, message = "Enter a token first.")
        val me = get("$API/user", token)?.body
            ?: return@withContext Verified(false, message = "No answer from GitHub. Check the connection.")
        val login = me["login"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (login.isEmpty()) return@withContext Verified(false, message = unauthorized(me))
        val name = me["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val scopes = get("$API/user", token)?.scopes.orEmpty()
        val repoName = repo?.trim()?.takeIf { it.isNotEmpty() }?.let(::repoPath)
        if (repoName == null) {
            return@withContext Verified(true, login, name, canPush = true, scopes = scopes, message = "Signed in.")
        }
        val detail = get("$API/repos/$repoName", token)?.body
        if (detail == null) {
            return@withContext Verified(true, login, name, canPush = false, scopes = scopes, message = "Signed in, but this repository could not be read.")
        }
        val push = detail["permissions"]?.jsonObject?.get("push")?.jsonPrimitive?.contentOrNull == "true"
        Verified(
            true, login, name, canPush = push, scopes = scopes,
            message = if (push) "Signed in, can push." else "Signed in, read only on this repository.",
        )
    }

    /**
     * 仓库地址只认 GitHub:`me/repo` 和 `https://github.com/me/repo(.git)` 都变成
     * `https://github.com/me/repo.git`;别的托管站给出 null(面板只用 GitHub)。
     */
    fun cloneUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if ("://" in trimmed) {
            val host = trimmed.substringAfter("://").substringBefore('/').substringAfter('@').lowercase()
            if (host != HOST && host != "www.$HOST") return null
        } else if (!trimmed.startsWith("git@$HOST:") && !trimmed.startsWith("$HOST/")) {
            if (trimmed.count { it == '/' } < 1) return null
        }
        val path = repoPath(trimmed) ?: return null
        return "https://$HOST/$path.git"
    }

    /** 开一个 PR;成功返回网页地址。 */
    suspend fun openPullRequest(token: String, repo: String, head: String, base: String, title: String, body: String): Result<String> =
        withContext(Dispatchers.IO) {
            val path = repoPath(repo) ?: return@withContext Result.failure(IllegalArgumentException("Use owner/repo."))
            val payload = buildString {
                append("{\"title\":").append(quote(title))
                append(",\"head\":").append(quote(head))
                append(",\"base\":").append(quote(base))
                append(",\"body\":").append(quote(body)).append('}')
            }
            val answer = post("$API/repos/$path/pulls", token, payload)
                ?: return@withContext Result.failure(IOException("No answer from GitHub."))
            val url = answer["html_url"]?.jsonPrimitive?.contentOrNull
            if (url != null) Result.success(url) else Result.failure(IOException(messageOf(answer, "Could not open the pull request.")))
        }

    /** `https://github.com/me/repo.git` 和 `me/repo` 都给出 `me/repo`;看不懂时为 null。 */
    fun repoPath(url: String): String? {
        val cleaned = url.trim().removeSuffix(".git").trimEnd('/')
        val afterHost = if (cleaned.contains("github.com/")) cleaned.substringAfter("github.com/") else cleaned
        val parts = afterHost.split('/').filter { it.isNotEmpty() }
        return if (parts.size >= 2) parts.take(2).joinToString("/") else null
    }

    /** One open pull request, as the GitHub screen shows it. */
    data class PullRow(
        val number: Int,
        val title: String,
        val user: String,
        val head: String,
        val base: String,
        val draft: Boolean,
        val url: String,
    )

    /** One open issue, with its first labels. */
    data class IssueRow(
        val number: Int,
        val title: String,
        val user: String,
        val labels: List<String>,
        val url: String,
    )

    /**
     * FORK(coding): the open pull requests of a repository. The screen is read-only here; a tap
     * opens the real page on github.com, where merge and review already work well.
     */
    suspend fun listPullRequests(token: String?, repo: String): Result<List<PullRow>> = withContext(Dispatchers.IO) {
        val path = repoPath(repo) ?: return@withContext Result.failure(IllegalArgumentException("Use owner/repo."))
        val items = getList("$API/repos/$path/pulls?state=open&per_page=20", token)
            ?: return@withContext Result.failure(IOException("No answer from GitHub. Sign in first."))
        Result.success(
            items.mapNotNull { item ->
                val number = item["number"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: return@mapNotNull null
                PullRow(
                    number = number,
                    title = item["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    user = item["user"]?.jsonObject?.get("login")?.jsonPrimitive?.contentOrNull.orEmpty(),
                    head = item["head"]?.jsonObject?.get("ref")?.jsonPrimitive?.contentOrNull.orEmpty(),
                    base = item["base"]?.jsonObject?.get("ref")?.jsonPrimitive?.contentOrNull.orEmpty(),
                    draft = item["draft"]?.jsonPrimitive?.contentOrNull == "true",
                    url = item["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                )
            },
        )
    }

    /** FORK(coding): the open issues. Entries that are really pull requests are left out. */
    suspend fun listIssues(token: String?, repo: String): Result<List<IssueRow>> = withContext(Dispatchers.IO) {
        val path = repoPath(repo) ?: return@withContext Result.failure(IllegalArgumentException("Use owner/repo."))
        val items = getList("$API/repos/$path/issues?state=open&per_page=20", token)
            ?: return@withContext Result.failure(IOException("No answer from GitHub. Sign in first."))
        Result.success(
            items.filter { it["pull_request"] == null }.mapNotNull { item ->
                val number = item["number"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: return@mapNotNull null
                IssueRow(
                    number = number,
                    title = item["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    user = item["user"]?.jsonObject?.get("login")?.jsonPrimitive?.contentOrNull.orEmpty(),
                    labels = runCatching {
                        json.parseToJsonElement(item["labels"].toString()).jsonArray.mapNotNull {
                            it.jsonObject["name"]?.jsonPrimitive?.contentOrNull
                        }
                    }.getOrDefault(emptyList()),
                    url = item["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                )
            },
        )
    }

    /**
     * 设备码登录的一步。[device] 拿到用户要输入的短码;[poll] 返回令牌或"还在等"。
     * 客户端编号由构建提供(`BuildConfig.GITHUB_CLIENT_ID`),没有就不提供这一条路。
     */
    data class DeviceCode(val code: String, val userCode: String, val url: String, val intervalSec: Int, val expiresIn: Int)

    suspend fun startDeviceFlow(clientId: String, scope: String = "repo"): Result<DeviceCode> = withContext(Dispatchers.IO) {
        val body = "client_id=" + URLEncoder.encode(clientId, "UTF-8") + "&scope=" + URLEncoder.encode(scope, "UTF-8")
        val answer = form("https://github.com/login/device/code", body)
            ?: return@withContext Result.failure(IOException("No answer from GitHub."))
        val code = answer["device_code"]?.jsonPrimitive?.contentOrNull
        val userCode = answer["user_code"]?.jsonPrimitive?.contentOrNull
        if (code == null || userCode == null) {
            return@withContext Result.failure(IOException(messageOf(answer, "Could not start the device login.")))
        }
        Result.success(
            DeviceCode(
                code = code,
                userCode = userCode,
                url = answer["verification_uri"]?.jsonPrimitive?.contentOrNull ?: "https://github.com/login/device",
                intervalSec = answer["interval"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 5,
                expiresIn = answer["expires_in"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 900,
            ),
        )
    }

    sealed interface Poll {
        data class Token(val token: String) : Poll
        data object Waiting : Poll
        data class Failed(val message: String) : Poll
    }

    /** 轮询一次;`slow_down` 由调用方把间隔加 5 秒。 */
    suspend fun pollDeviceFlow(clientId: String, deviceCode: String): Poll = withContext(Dispatchers.IO) {
        val body = "client_id=" + URLEncoder.encode(clientId, "UTF-8") +
            "&device_code=" + URLEncoder.encode(deviceCode, "UTF-8") +
            "&grant_type=urn:ietf:params:oauth:grant-type:device_code"
        val answer = form("https://github.com/login/oauth/access_token", body)
            ?: return@withContext Poll.Failed("No answer from GitHub.")
        val token = answer["access_token"]?.jsonPrimitive?.contentOrNull
        if (!token.isNullOrBlank()) return@withContext Poll.Token(token)
        when (answer["error"]?.jsonPrimitive?.contentOrNull) {
            "authorization_pending" -> Poll.Waiting
            "slow_down" -> Poll.Waiting
            "expired_token" -> Poll.Failed("The code expired. Start again.")
            "access_denied" -> Poll.Failed("The sign-in was cancelled.")
            else -> Poll.Failed(messageOf(answer, "Could not finish the login."))
        }
    }

    /** 设备码轮询的等待;测试里换成立即返回。 */
    suspend fun wait(seconds: Int) = delay(seconds.coerceAtLeast(1) * 1000L)

    private fun quote(s: String): String = buildString {
        append('"')
        for (ch in s) when (ch) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
        }
        append('"')
    }

    private fun unauthorized(body: JsonObject): String =
        if (body["message"]?.jsonPrimitive?.contentOrNull?.contains("Bad credentials") == true) "That token was not accepted."
        else messageOf(body, "That token was not accepted.")

    private fun messageOf(body: JsonObject, fallback: String): String =
        body["message"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: fallback

    /** 一次应答:内容,加 GitHub 在头部回的权限列表(经典令牌才有)。 */
    private data class Reply(val body: JsonObject?, val scopes: String = "", val text: String = "")

    private fun get(url: String, token: String): Reply? = call("GET", url, token, null, "application/json")

    /** FORK(coding): a JSON list answer, for the pull request and issue lists. */
    private fun getList(url: String, token: String?): List<JsonObject>? {
        val reply = call("GET", url, token, null, "application/json") ?: return null
        val text = reply.text.trim()
        if (text.isEmpty()) return null
        return runCatching {
            json.parseToJsonElement(text).jsonArray.mapNotNull { it as? JsonObject }
        }.getOrNull()
    }
    private fun post(url: String, token: String, body: String): JsonObject? = call("POST", url, token, body, "application/json")?.body

    private fun form(url: String, body: String): JsonObject? = call("POST", url, null, body, "application/x-www-form-urlencoded")?.body

    private fun call(method: String, url: String, token: String?, body: String?, accept: String): Reply? {
        val conn = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (e: IOException) {
            return null
        } catch (e: ClassCastException) {
            return null
        }
        return try {
            conn.requestMethod = method
            conn.connectTimeout = CONNECT_MS
            conn.readTimeout = READ_MS
            conn.setRequestProperty("Accept", accept)
            conn.setRequestProperty("User-Agent", UA)
            if (token != null) conn.setRequestProperty("Authorization", "token $token")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", if (accept.contains("json")) "application/json" else accept)
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val scopes = conn.getHeaderField("X-OAuth-Scopes").orEmpty()
            Reply(
                body = if (text.isBlank()) JsonObject(emptyMap())
                else runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull(),
                scopes = scopes,
                text = text,
            )
        } catch (e: UnknownHostException) {
            null
        } catch (e: IOException) {
            null
        } finally {
            conn.disconnect()
        }
    }
}
