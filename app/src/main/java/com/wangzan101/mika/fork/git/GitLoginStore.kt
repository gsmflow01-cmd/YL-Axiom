package com.wangzan101.mika.fork.git

import android.util.Base64
import com.wangzan101.mika.settings.KeyCipher
import com.wangzan101.mika.settings.KeystoreKeyCipher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** 怎么登录的:设备码(GitHub OAuth)或直接贴的密钥。 */
@Serializable
enum class GitLoginMethod { DEVICE, PAT }

/**
 * 一条 GitHub 登录。令牌以密文入库([sealed]),明文只在 App 进程里出现一次:
 * 去验证、或去推一次分支。沙箱永远看不到它。
 */
@Serializable
data class GitLogin(
    val id: String,
    val host: String = "github.com",
    val user: String = "",
    /** GitHub 资料里的名字;空的时候界面用 [user]。 */
    val name: String = "",
    /** 提交里用的名字(user.name)。空就用 [name] 或 [user]。 */
    val authorName: String = "",
    val method: GitLoginMethod = GitLoginMethod.PAT,
    val scopes: String = "",
    val canPush: Boolean = false,
    val addedAt: Long = 0,
    /** KeyCipher 的输出,base64 后入库。 */
    val sealed: String = "",
)

@Serializable
private data class GitLoginFile(val version: Int = 1, val logins: List<GitLogin> = emptyList())

/**
 * 登录列表:`files/coding/git-login-v1.json`。
 *
 * 和 [com.wangzan101.mika.fork.coding.CodingWorkspaceStore] 一样:原子写、带版本号、坏文件不覆盖。
 * 令牌用 Android Keystore 里的密钥加密,清掉 App 数据或换设备后解不开,只能重新登录。
 */
class GitLoginStore(
    private val dir: File,
    private val cipher: KeyCipher = KeystoreKeyCipher("mika-fork-git"),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val file = File(dir, "git-login-v1.json")
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    private val _logins = MutableStateFlow(load())
    val logins: StateFlow<List<GitLogin>> = _logins.asStateFlow()

    fun default(): GitLogin? = _logins.value.firstOrNull()

    fun byId(id: String?): GitLogin? = id?.let { key -> _logins.value.firstOrNull { it.id == key } }

    /** 记下一条登录;同一个 host + user 覆盖旧的密文。 */
    @Synchronized
    fun add(
        token: String,
        user: String,
        method: GitLoginMethod,
        scopes: String = "",
        canPush: Boolean = false,
        host: String = "github.com",
        name: String = "",
    ): GitLogin {
        require(token.isNotBlank()) { "a token is required" }
        val row = GitLogin(
            id = "lg-" + clock().toString(36) + "-" + (0..3).joinToString("") { (('a'..'z') + ('0'..'9')).random().toString() },
            host = host,
            user = user.trim(),
            name = name.trim(),
            method = method,
            scopes = scopes,
            canPush = canPush,
            addedAt = clock(),
            sealed = Base64.encodeToString(cipher.encrypt(token.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP),
        )
        // 同一个人再登录时,保留已经写好的提交名字。
        val old = _logins.value.firstOrNull { it.host == host && it.user == row.user }
        val merged = if (old == null) row else row.copy(authorName = old.authorName)
        save(_logins.value.filterNot { it.host == host && it.user == row.user } + merged)
        return merged
    }

    @Synchronized
    fun update(id: String, change: (GitLogin) -> GitLogin): GitLogin? {
        val old = byId(id) ?: return null
        val row = change(old)
        save(_logins.value.map { if (it.id == id) row else it })
        return row
    }

    @Synchronized
    fun remove(id: String) {
        if (_logins.value.none { it.id == id }) return
        save(_logins.value.filterNot { it.id == id })
    }

    /** 明文令牌;解不开(换了设备、清了数据)时返回 null,调用方要重新登录。 */
    fun token(id: String): String? = byId(id)?.sealed?.takeIf { it.isNotEmpty() }?.let { sealed ->
        runCatching { String(cipher.decrypt(Base64.decode(sealed, Base64.NO_WRAP)), Charsets.UTF_8) }.getOrNull()
    }

    private fun load(): List<GitLogin> = runCatching {
        if (!file.isFile) return@runCatching emptyList()
        json.decodeFromString<GitLoginFile>(file.readText()).logins
    }.getOrDefault(emptyList())

    @Synchronized
    private fun save(list: List<GitLogin>) {
        _logins.value = list
        runCatching {
            dir.mkdirs()
            val tmp = File(dir, "git-login-v1.json.tmp")
            tmp.writeText(json.encodeToString(GitLoginFile(logins = list)))
            Files.move(
                tmp.toPath(), file.toPath(),
                StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE,
            )
        }
    }
}
