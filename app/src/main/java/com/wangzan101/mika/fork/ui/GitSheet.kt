package com.wangzan101.mika.fork.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.wangzan101.mika.BuildConfig
import com.wangzan101.mika.core.fork.git.GitStatus
import com.wangzan101.mika.fork.git.AndroidGit
import com.wangzan101.mika.fork.git.GitHubApi
import com.wangzan101.mika.fork.git.GitLogin
import com.wangzan101.mika.fork.git.GitLoginMethod
import com.wangzan101.mika.fork.git.GitLoginStore
import com.wangzan101.mika.ui.components.ButtonKind
import com.wangzan101.mika.ui.components.ButtonSize
import com.wangzan101.mika.ui.components.DetailNote
import com.wangzan101.mika.ui.components.MikaButton
import com.wangzan101.mika.ui.components.MikaCard
import com.wangzan101.mika.ui.components.MikaDialog
import com.wangzan101.mika.ui.components.MikaTextField
import com.wangzan101.mika.ui.components.PageIntro
import com.wangzan101.mika.ui.components.PillTone
import com.wangzan101.mika.ui.components.SegmentedControl
import com.wangzan101.mika.ui.components.SelectChip
import com.wangzan101.mika.ui.components.StatusPill
import com.wangzan101.mika.ui.theme.MikaIcons
import com.wangzan101.mika.ui.theme.MikaShapes
import com.wangzan101.mika.ui.theme.MikaTheme
import com.wangzan101.mika.ui.theme.MikaType
import kotlinx.coroutines.launch
import java.io.File

/**
 * FORK(coding): one workspace's Git panel — sign in, clone, changes, diff, commit, push, branches.
 *
 * Every action runs the real `git` through [AndroidGit]. The token stays in the app process: the
 * panel holds only the encrypted row from [GitLoginStore], and the sandbox sees the token for one
 * push or pull only (see `SandboxGitPort`).
 *
 * Login has two ways:
 * - **GitHub login** — device code. It needs `BuildConfig.GITHUB_CLIENT_ID`; without it the tab
 *   says how to set it, and the token way still works.
 * - **Token** — a fine-grained or classic token pasted by the user, checked with `/user` first.
 *
 * Only GitHub remotes get push. Another remote is shown, but the push button stays off.
 */
@Composable
fun GitSheet(
    projectId: String,
    workspaceName: String,
    onDismiss: () -> Unit,
    /** FORK(coding): a full screen over the chat instead of the small dialog. */
    fullScreen: Boolean = false,
    /** FORK(coding): hand a conflict to the agent of the open chat. */
    onAskAgent: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val store = remember { GitLoginStore(File(context.filesDir, "coding")) }
    val git = remember { AndroidGit(context) }
    val logins by store.logins.collectAsState()
    val login: GitLogin? = logins.firstOrNull()

    val clientId = BuildConfig.GITHUB_CLIENT_ID
    val canDevice = clientId.isNotBlank()

    var method by remember { mutableStateOf(if (canDevice) 0 else 1) }
    var token by remember { mutableStateOf("") }
    var scopePush by remember { mutableStateOf(true) }
    var scopeUser by remember { mutableStateOf(true) }
    var scopeWorkflow by remember { mutableStateOf(false) }

    var device by remember { mutableStateOf<GitHubApi.DeviceCode?>(null) }
    var deviceError by remember { mutableStateOf("") }

    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var isRepo by remember { mutableStateOf<Boolean?>(null) }
    // Why git cannot run here (sandbox not ready, this device cannot run it): show the fact, never
    // "not a repository".
    var error by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<GitStatus?>(null) }
    var remote by remember { mutableStateOf("") }
    var branches by remember { mutableStateOf<List<String>>(emptyList()) }
    var commits by remember { mutableStateOf("") }
    var diff by remember { mutableStateOf("") }
    var diffPath by remember { mutableStateOf("") }
    var commitMessage by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var cloneUrl by remember { mutableStateOf("") }
    var log by remember { mutableStateOf<List<String>>(emptyList()) }
    // FORK(coding): the GitHub screen is tabbed, so one phone shows one job at a time.
    var tab by remember { mutableIntStateOf(0) }
    var pulls by remember { mutableStateOf<List<GitHubApi.PullRow>?>(null) }
    var issues by remember { mutableStateOf<List<GitHubApi.IssueRow>?>(null) }
    var remoteError by remember { mutableStateOf("") }

    val wire = remember(projectId) { git.wireOf(projectId) }

    fun addLog(line: String) {
        val clean = line.trim().take(240)
        if (clean.isEmpty()) return
        log = (log + clean).takeLast(8)
    }

    suspend fun refresh() {
        busy = true
        try {
            val probe = git.repoProbe(wire)
            val repo = probe.ok && probe.output.trim() == "true"
            isRepo = repo
            // A folder without git is not an error; only "git could not run" is one.
            error = when {
                probe.note.isNotBlank() -> probe.note
                repo -> ""
                probe.output.contains("not a git repository", ignoreCase = true) -> ""
                probe.ok -> ""
                else -> probe.output.lineSequence().lastOrNull().orEmpty()
            }
            if (repo) {
                val (s, run) = git.status(wire)
                status = s
                if (!run.ok && run.note.isNotBlank()) message = run.note
                remote = git.remoteUrl(wire)
                branches = git.branches(wire)
                commits = git.log(wire).output.take(4000)
            } else {
                status = null
                remote = ""
                branches = emptyList()
                commits = ""
                diff = ""
                diffPath = ""
            }
        } finally {
            busy = false
        }
    }

    fun act(label: String, block: suspend () -> String?) {
        if (busy) return
        scope.launch {
            busy = true
            message = label
            try {
                message = block().orEmpty()
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                message = e.message ?: "Something went wrong."
            } finally {
                busy = false
            }
        }
    }

    fun saveToken(verified: GitHubApi.Verified) {
        val row = store.add(
            token = token,
            user = verified.user,
            method = GitLoginMethod.PAT,
            scopes = verified.scopes,
            canPush = verified.canPush,
            name = verified.name,
        )
        token = ""
        author = row.authorName.ifBlank { row.name.ifBlank { row.user } }
    }

    fun saveDeviceToken(verified: GitHubApi.Verified, plain: String) {
        val row = store.add(
            token = plain,
            user = verified.user,
            method = GitLoginMethod.DEVICE,
            scopes = verified.scopes,
            canPush = verified.canPush,
            name = verified.name,
        )
        author = row.authorName.ifBlank { row.name.ifBlank { row.user } }
        device = null
    }

    // Device code: start once, then poll until the token, the cancel or the dialog close.
    LaunchedEffect(device) {
        val code = device ?: return@LaunchedEffect
        var interval = code.intervalSec.coerceAtLeast(5)
        var left = code.expiresIn.coerceAtLeast(60)
        while (left > 0) {
            GitHubApi.wait(interval)
            left -= interval
            when (val poll = GitHubApi.pollDeviceFlow(clientId, code.code)) {
                is GitHubApi.Poll.Token -> {
                    val verified = GitHubApi.verify(poll.token)
                    if (verified.ok) {
                        saveDeviceToken(verified, poll.token)
                        message = "Signed in as ${verified.user}."
                    } else {
                        deviceError = verified.message
                        device = null
                    }
                    return@LaunchedEffect
                }
                GitHubApi.Poll.Waiting -> Unit
                is GitHubApi.Poll.Failed -> {
                    deviceError = poll.message
                    device = null
                    return@LaunchedEffect
                }
            }
            interval += 1
        }
        deviceError = "The code expired. Start again."
        device = null
    }

    LaunchedEffect(wire) { refresh() }

    // FORK(coding): pull requests and issues load only when their tab opens, and only if the
    // account and the remote allow it. A failure is shown as a line, never as an empty list.
    LaunchedEffect(tab, remote, login?.id) {
        if (remote.isBlank() || GitHubApi.cloneUrl(remote) == null || login == null) return@LaunchedEffect
        if (tab != 3 && tab != 4) return@LaunchedEffect
        remoteError = ""
        val token = login?.let { store.token(it.id) }
        if (tab == 3) {
            pulls = null
            val result = GitHubApi.listPullRequests(token, remote)
            result.onSuccess { pulls = it }.onFailure { remoteError = it.message ?: "Cannot read the pull requests." }
        } else {
            issues = null
            val result = GitHubApi.listIssues(token, remote)
            result.onSuccess { issues = it }.onFailure { remoteError = it.message ?: "Cannot read the issues." }
        }
    }

    // Fill the commit name from the saved row once, and after a new sign-in.
    LaunchedEffect(login?.id, login?.authorName) {
        val row = login ?: return@LaunchedEffect
        if (author.isBlank()) author = row.authorName.ifBlank { row.name.ifBlank { row.user } }
    }

    val requestedScope = buildList {
        if (scopePush) add("repo")
        if (scopeUser) add("read:user")
        if (scopeWorkflow) add("workflow")
    }.joinToString(",")

    val remoteIsGitHub = remember(remote) { GitHubApi.cloneUrl(remote) != null }
    val tokenNow = login?.let { store.token(it.id) }

    val titleSlot: @Composable () -> Unit = {
            Row(
                Modifier.padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GitTitleIcon(MikaIcons.Code)
                Column(Modifier.weight(1f)) {
                    Text("Git", style = MikaType.Title, color = MikaTheme.colors.ink)
                    Text(
                        workspaceName,
                        style = MikaType.Hint, color = MikaTheme.colors.ink3,
                        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                if (busy) StatusPill("working", PillTone.Accent)
            }
    }

    val bodySlot: @Composable () -> Unit = {
            Column(
                Modifier.then(if (fullScreen) Modifier.fillMaxWidth() else Modifier.heightIn(max = 470.dp))
                    .verticalScroll(rememberScrollState()).testTag("git-sheet"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (login == null) {
                    SignIn(
                        canDevice = canDevice,
                        method = if (canDevice) method else 0,
                        onMethod = { method = it; deviceError = "" },
                        scopePush = scopePush,
                        scopeUser = scopeUser,
                        scopeWorkflow = scopeWorkflow,
                        onPush = { scopePush = it },
                        onUser = { scopeUser = it },
                        onWorkflow = { scopeWorkflow = it },
                        device = device,
                        deviceError = deviceError,
                        token = token,
                        onToken = { token = it },
                        busy = busy,
                        requestedScope = requestedScope,
                        onCopyCode = { code ->
                            clipboard.setText(AnnotatedString(code))
                            message = "Code copied."
                        },
                        onStart = {
                            act("Starting the GitHub login…") {
                                deviceError = ""
                                val started = GitHubApi.startDeviceFlow(clientId, requestedScope)
                                val next = started.getOrNull()
                                if (next == null) {
                                    started.exceptionOrNull()?.message ?: "Could not start the login."
                                } else {
                                    device = next
                                    "Enter the code on GitHub."
                                }
                            }
                        },
                        onOpen = {
                            val url = device?.url ?: "https://github.com/login/device"
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            Unit
                        },
                        onCancel = { device = null; deviceError = "" },
                        onSaveToken = {
                            act("Checking the token…") {
                                val verified = GitHubApi.verify(token, git.remoteUrl(wire).ifBlank { null })
                                if (!verified.ok) verified.message
                                else {
                                    saveToken(verified)
                                    "${verified.message} (${verified.user})"
                                }
                            }
                        },
                    )
                } else {
                    GitSectionLabel("Account")
                    GitAccountCard(
                        name = login.name,
                        user = login.user,
                        canPush = login.canPush,
                        scopes = login.scopes,
                        method = if (login.method == GitLoginMethod.DEVICE) "GitHub login" else "token",
                    )

                    GitSectionLabel("Commit author")
                    MikaCard {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MikaTextField(
                                author, { author = it }, Modifier.fillMaxWidth().testTag("git-author"),
                                singleLine = true,
                                placeholder = { Text(login.name.ifBlank { login.user }) },
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MikaButton(
                                    "Save name",
                                    {
                                        act("Saving the name…") {
                                            val chosen = author.trim().ifBlank {
                                                login.name.ifBlank { login.user }
                                            }
                                            store.update(login.id) { it.copy(authorName = chosen) }
                                            if (isRepo == true) {
                                                val run = git.setCommitName(wire, chosen)
                                                if (!run.ok) run.note.ifBlank { "The name is saved for the panel only." }
                                                else "Commits use $chosen."
                                            } else "Commits use $chosen."
                                        }
                                    },
                                    Modifier.weight(1f), ButtonKind.Tonal, ButtonSize.Medium, enabled = !busy,
                                )
                                MikaButton(
                                    "Test",
                                    {
                                        act("Checking…") {
                                            val verified = GitHubApi.verify(
                                                store.token(login.id).orEmpty(),
                                                git.remoteUrl(wire).ifBlank { null },
                                            )
                                            if (verified.ok) {
                                                store.update(login.id) {
                                                    it.copy(
                                                        canPush = verified.canPush,
                                                        user = verified.user.ifBlank { it.user },
                                                        name = verified.name,
                                                    )
                                                }
                                            }
                                            verified.message
                                        }
                                    },
                                    Modifier.weight(1f), ButtonKind.Tonal, ButtonSize.Medium, enabled = !busy,
                                )
                            }
                            TextButton(
                                { store.remove(login.id); device = null; author = "" },
                                enabled = !busy,
                                modifier = Modifier.testTag("git-sign-out"),
                            ) {
                                Text("Sign out", color = MikaTheme.colors.bad, style = MikaType.Hint)
                            }
                        }
                    }
                }

                if (message.isNotBlank()) {
                    Text(
                        message, style = MikaType.Hint, color = MikaTheme.colors.ink2,
                        modifier = Modifier.fillMaxWidth()
                            .testTag("git-message")
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }

                when (isRepo) {
                    null -> GitHint("Checking the folder…")
                    false -> {
                        if (error.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PageIntro("Git cannot run here yet: $error", icon = MikaIcons.Exclaim)
                                MikaButton(
                                    "Try again", { scope.launch { refresh() } },
                                    Modifier.fillMaxWidth(), ButtonKind.Tonal, ButtonSize.Medium, enabled = !busy,
                                )
                            }
                        } else {
                            GitSectionLabel("Start a repository")
                            MikaCard {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "Clone a GitHub repository into this workspace, or start an empty one.",
                                        style = MikaType.Caption, color = MikaTheme.colors.ink2,
                                    )
                                    MikaTextField(
                                        cloneUrl, { cloneUrl = it },
                                        Modifier.fillMaxWidth().testTag("git-clone-url"), singleLine = true,
                                        placeholder = { Text("https://github.com/owner/repo") },
                                    )
                                    MikaButton(
                                        "Clone repository",
                                        {
                                            act("Cloning…") {
                                                val run = git.clone(wire, cloneUrl, login?.let { store.token(it.id) }) { addLog(it) }
                                                refresh()
                                                if (run.ok) "Cloned. Branch ${git.status(wire).first.branch}."
                                                else run.note.ifBlank {
                                                    run.output.lineSequence().lastOrNull() ?: "Clone failed."
                                                }
                                            }
                                        },
                                        Modifier.fillMaxWidth(), ButtonKind.Primary, ButtonSize.Medium,
                                        enabled = !busy && cloneUrl.isNotBlank(),
                                    )
                                    MikaButton(
                                        "Initialize an empty repository",
                                        {
                                            act("Creating the repository…") {
                                                val run = git.init(wire)
                                                refresh()
                                                if (run.ok) "Repository created on main."
                                                else run.note.ifBlank {
                                                    run.output.lineSequence().lastOrNull() ?: "git init failed."
                                                }
                                            }
                                        },
                                        Modifier.fillMaxWidth(), ButtonKind.Tonal, ButtonSize.Medium, enabled = !busy,
                                    )
                                }
                            }
                        }
                    }
                    true -> {
                        val s = status
                        val tabs = buildList {
                            add("Changes")
                            add("Branches")
                            add("History")
                            if (remoteIsGitHub) {
                                add("Pull requests")
                                add("Issues")
                            }
                        }
                        val at = tab.coerceIn(0, tabs.lastIndex)
                        GitTabBar(
                            tabs = tabs,
                            selected = at,
                            badges = mapOf(0 to changes(s).size.toString()),
                            onSelect = { tab = it },
                        )

                        if (at == 0) {
                        GitSectionLabel("Branch", if (s?.ahead == 0 && s?.behind == 0) "" else "sync")
                        MikaCard {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                GitBranchLine(
                                    branch = s?.branch.orEmpty(),
                                    ahead = s?.ahead ?: 0,
                                    behind = s?.behind ?: 0,
                                    changes = s?.changes ?: 0,
                                    detached = s?.detached == true,
                                )
                                GitHint(
                                    when {
                                        remote.isBlank() -> "No remote yet."
                                        remoteIsGitHub -> "Remote: $remote"
                                        else -> "Remote: $remote — only GitHub remotes can push from here."
                                    },
                                    bad = remote.isNotBlank() && !remoteIsGitHub,
                                )
                                if ((s?.behind ?: 0) > 0) {
                                    GitHint("The remote has ${s?.behind} new commit(s). Pull is optional; local changes are kept.")
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MikaButton(
                                        "Refresh", { scope.launch { refresh() } },
                                        Modifier.weight(1f), ButtonKind.Tonal, ButtonSize.Small, enabled = !busy,
                                    )
                                    MikaButton(
                                        "Fetch",
                                        {
                                            act("Fetching…") {
                                                val run = git.fetch(wire, tokenNow)
                                                refresh()
                                                if (run.ok) "Fetched." else run.note.ifBlank {
                                                    run.output.lineSequence().lastOrNull() ?: "Fetch failed."
                                                }
                                            }
                                        },
                                        Modifier.weight(1f), ButtonKind.Tonal, ButtonSize.Small,
                                        enabled = !busy && remote.isNotBlank(),
                                    )
                                    MikaButton(
                                        "Pull",
                                        {
                                            act("Updating…") {
                                                val run = git.pull(wire, tokenNow)
                                                refresh()
                                                if (run.ok) "Updated from the remote." else run.note.ifBlank {
                                                    run.output.lineSequence().lastOrNull() ?: "Pull failed."
                                                }
                                            }
                                        },
                                        Modifier.weight(1f), ButtonKind.Tonal, ButtonSize.Small,
                                        enabled = !busy && remote.isNotBlank(),
                                    )
                                }
                            }
                        }

                        if (s != null && s.unmerged.isNotEmpty()) {
                            ConflictCard(s.unmerged, onAskAgent) { onDismiss() }
                        }

                        GitSectionLabel("Changes", "${changes(s).size}")
                        MikaCard {
                            Column(Modifier.padding(6.dp)) {
                                val rows = changes(s)
                                if (rows.isEmpty()) {
                                    GitEmpty("Nothing to commit. The workspace matches the last commit.")
                                } else {
                                                                        rows.take(40).forEach { (kind, path) ->
                                        GitChangeRow(kind, path, path == diffPath, onClick = {
                                            if (!busy) {
                                                diffPath = path
                                                act("Loading the diff…") {
                                                    diff = git.diffFile(wire, path).output.take(8000)
                                                    if (diff.isBlank()) {
                                                        diff = "No text diff for $path. It may be a new, binary or mode-only change."
                                                    }
                                                    "Diff of $path."
                                                }
                                            }
                                        })
                                    }
                                    if (rows.size > 40) {
                                        GitHint("… and ${rows.size - 40} more", tag = "")
                                    }
                                }
                            }
                        }

                        if (diffPath.isNotBlank()) {
                            MikaCard {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            diffPath, style = MikaType.Label, color = MikaTheme.colors.ink,
                                            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton({ diffPath = ""; diff = "" }) {
                                            Text("Hide", style = MikaType.Hint, color = MikaTheme.colors.ink3)
                                        }
                                    }
                                    GitDiffView(diff, diffPath, maxHeight = 420)
                                }
                            }
                        }

                        GitSectionLabel("Commit")
                        MikaCard {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                MikaTextField(
                                    commitMessage, { commitMessage = it },
                                    Modifier.fillMaxWidth().testTag("git-commit-message"),
                                    singleLine = true, placeholder = { Text("What changed?") },
                                )
                                MikaButton(
                                    "Commit changes",
                                    {
                                        act("Committing…") {
                                            val who = author.trim().ifBlank {
                                                login?.let { l -> l.authorName.ifBlank { l.name.ifBlank { l.user } } }.orEmpty()
                                            }
                                            val run = git.commitAll(
                                                wire,
                                                commitMessage.ifBlank { "mika: work in progress" },
                                                who.ifBlank { null },
                                            )
                                            commitMessage = ""
                                            refresh()
                                            if (run.ok) "Committed." else run.note.ifBlank {
                                                run.output.lineSequence().lastOrNull() ?: "Commit failed."
                                            }
                                        }
                                    },
                                    Modifier.fillMaxWidth(), ButtonKind.Primary, ButtonSize.Medium, enabled = !busy,
                                )
                                MikaButton(
                                    "Push branch",
                                    {
                                        act("Pushing…") {
                                            val branch = status?.branch.orEmpty()
                                            val run = git.push(wire, branch, tokenNow.orEmpty())
                                            refresh()
                                            if (run.ok) "Pushed $branch."
                                            else run.note.ifBlank {
                                                run.output.lineSequence().lastOrNull() ?: "Push failed."
                                            }
                                        }
                                    },
                                    Modifier.fillMaxWidth(), ButtonKind.Secondary, ButtonSize.Medium,
                                    enabled = !busy && tokenNow != null && remoteIsGitHub && status?.branch?.isNotEmpty() == true,
                                )
                                GitHint(
                                    when {
                                        login == null -> "Sign in to push."
                                        tokenNow == null -> "The saved token cannot be read here. Sign in again."
                                        remote.isBlank() -> "Add a GitHub remote to push."
                                        !remoteIsGitHub -> "Only GitHub remotes can push from here."
                                        else -> "Push sends commits to github.com/${remote.removePrefix("https://github.com/").removeSuffix(".git")}."
                                    },
                                )
                            }
                        }

                        }

                        if (at == 1) {
                            GitSectionLabel("Branches", "${branches.size}")
                            MikaCard {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (branches.isEmpty()) {
                                        GitEmpty("This repository has no branch yet. Make the first commit.")
                                    } else {
                                        branches.forEach { branch ->
                                            val on = branch == s?.branch
                                            Row(
                                                Modifier.fillMaxWidth()
                                                    .clip(MikaShapes.Tile)
                                                    .background(if (on) MikaTheme.colors.accentSoft else MikaTheme.colors.surface)
                                                    .clickable(enabled = !busy && !on) {
                                                        act("Switching to $branch…") {
                                                            val run = git.switchBranch(wire, branch)
                                                            diffPath = ""
                                                            diff = ""
                                                            refresh()
                                                            if (run.ok) "On $branch." else run.note.ifBlank {
                                                                run.output.lineSequence().lastOrNull() ?: "Switch failed."
                                                            }
                                                        }
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 9.dp)
                                                    .testTag("git-branch-$branch"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Icon(
                                                    MikaIcons.Code, null, Modifier.size(14.dp),
                                                    tint = if (on) MikaTheme.colors.accent else MikaTheme.colors.ink3,
                                                )
                                                Text(
                                                    branch, style = MikaType.Value,
                                                    color = if (on) MikaTheme.colors.accent else MikaTheme.colors.ink,
                                                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                if (on) StatusPill("current", PillTone.Accent)
                                            }
                                        }
                                    }
                                }
                            }
                            GitHint("A switch keeps uncommitted changes when git can carry them over.")
                            MikaButton(
                                "Save a checkpoint and start a task branch",
                                {
                                    act("Starting the task branch…") {
                                        val result = git.startTaskBranch(
                                            wire, workspaceName, tokenNow.orEmpty(),
                                        ) { step -> message = step }
                                        refresh()
                                        result.message
                                    }
                                },
                                Modifier.fillMaxWidth(), ButtonKind.Tonal, ButtonSize.Medium,
                                enabled = !busy && remoteIsGitHub,
                            )
                        }

                        if (at == 2) {
                            GitSectionLabel("Latest commits")
                            MikaCard {
                                Column(Modifier.padding(8.dp)) {
                                    GitCommitList(commits)
                                }
                            }
                            if (log.isNotEmpty()) {
                                GitSectionLabel("Log")
                                MikaCard {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        log.forEach { line ->
                                            Text(line, style = MikaType.Hint, color = MikaTheme.colors.ink3)
                                        }
                                    }
                                }
                            }
                        }

                        if (at == 3) {
                            GitSectionLabel("Open pull requests", pulls?.size?.toString().orEmpty())
                            when {
                                remoteError.isNotBlank() -> GitHint(remoteError, bad = true)
                                pulls == null -> GitHint("Reading the pull requests…")
                                pulls?.isEmpty() == true -> MikaCard {
                                    Column(Modifier.padding(14.dp)) {
                                        Text("No open pull request.", style = MikaType.Caption, color = MikaTheme.colors.ink2)
                                    }
                                }
                                else -> MikaCard {
                                    Column(Modifier.padding(6.dp)) {
                                        pulls.orEmpty().forEach { GitPullRow(it) }
                                    }
                                }
                            }
                            GitHint("A tap opens the pull request on github.com, where merge and review work.")
                        }

                        if (at == 4) {
                            GitSectionLabel("Open issues", issues?.size?.toString().orEmpty())
                            when {
                                remoteError.isNotBlank() -> GitHint(remoteError, bad = true)
                                issues == null -> GitHint("Reading the issues…")
                                issues?.isEmpty() == true -> MikaCard {
                                    Column(Modifier.padding(14.dp)) {
                                        Text("No open issue.", style = MikaType.Caption, color = MikaTheme.colors.ink2)
                                    }
                                }
                                else -> MikaCard {
                                    Column(Modifier.padding(6.dp)) {
                                        issues.orEmpty().forEach { GitIssueRow(it) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
    }

    if (fullScreen) {
        CodingFullScreen(
            title = "Git",
            subtitle = workspaceName,
            onDismiss = onDismiss,
            trailing = { if (busy) StatusPill("working", PillTone.Accent) },
        ) {
            Box(Modifier.fillMaxSize().padding(horizontal = 16.dp).navigationBarsPadding()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { bodySlot() }
            }
        }
    } else {
        MikaDialog(
            onDismissRequest = onDismiss,
            title = titleSlot,
            text = bodySlot,
            confirmButton = { TextButton(onDismiss) { Text("Close") } },
            dismissButton = { TextButton({ scope.launch { refresh() } }, enabled = !busy) { Text("Reload") } },
        )
    }
}

/**
 * FORK(coding): a merge or rebase stopped on a conflict. The panel says which files, and one tap
 * hands the real work to the agent of this chat, which can read both sides and fix them.
 */
@Composable
private fun ConflictCard(paths: List<String>, onAskAgent: ((String) -> Unit)?, onDismiss: () -> Unit) {
    val c = MikaTheme.colors
    val prompt = "Git stopped on a conflict. Fix it in this workspace: open the conflicted files, " +
        "merge both sides so nothing is lost, then stage and commit. Conflicted files: " +
        paths.joinToString(", ") +
        ". Run git status first, then git diff. Do not throw away changes on either side."
    MikaCard {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("conflict", PillTone.Warn)
                Text("${paths.size} file(s) need a merge.", style = MikaType.BodyStrong, color = c.ink)
            }
            Text(
                paths.take(6).joinToString("\n") + if (paths.size > 6) "\n… and ${paths.size - 6} more" else "",
                style = MikaType.Hint, color = c.ink2,
            )
            Text(
                "${ForkBrand.NAME} can merge them for you. It reads both sides and keeps the code from both.",
                style = MikaType.Caption, color = c.ink3,
            )
            if (onAskAgent != null) {
                MikaButton(
                    "Ask ${ForkBrand.NAME} to fix the conflict",
                    { onAskAgent(prompt); onDismiss() },
                    Modifier.fillMaxWidth(), ButtonKind.Primary, ButtonSize.Medium,
                )
            } else {
                GitHint("Open a Code chat in this workspace to let ${ForkBrand.NAME} fix it.")
            }
        }
    }
}


/** The sign-in half: method, scopes, and the device or token flow. */
@Composable
private fun SignIn(
    canDevice: Boolean,
    method: Int,
    onMethod: (Int) -> Unit,
    scopePush: Boolean,
    scopeUser: Boolean,
    scopeWorkflow: Boolean,
    onPush: (Boolean) -> Unit,
    onUser: (Boolean) -> Unit,
    onWorkflow: (Boolean) -> Unit,
    device: GitHubApi.DeviceCode?,
    deviceError: String,
    token: String,
    onToken: (String) -> Unit,
    busy: Boolean,
    requestedScope: String,
    onCopyCode: (String) -> Unit,
    onStart: () -> Unit,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    onSaveToken: () -> Unit,
) {
    val c = MikaTheme.colors
    GitSectionLabel("Sign in")
    if (canDevice) {
        SegmentedControl(
            options = listOf("GitHub login", "Token"),
            selected = method,
            onSelect = onMethod,
            tags = listOf("git-login-device", "git-login-token"),
        )
    }
    GitSectionLabel("Ask for these scopes", requestedScope)
    MikaCard {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            GitScopeRow("repo", "Read and write repositories. Needed to push.", scopePush, onPush)
            GitScopeRow("read:user", "Read your profile name and login.", scopeUser, onUser)
            GitScopeRow("workflow", "Update GitHub Actions files.", scopeWorkflow, onWorkflow)
        }
    }

    if (canDevice && method == 0) {
        val code = device
        if (code == null) {
            DetailNote(
                "${ForkBrand.NAME} shows a short code. Open github.com/login/device on any device and type it. " +
                    "The token is stored encrypted on this phone and never reaches the workspace.",
                "",
            )
            MikaButton(
                "Start GitHub login", onStart, Modifier.fillMaxWidth(), ButtonKind.Primary, ButtonSize.Medium,
                enabled = !busy,
            )
        } else {
            GitDeviceCode(code.userCode) { onCopyCode(code.userCode) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MikaButton(
                    "Open github.com/login/device", onOpen, Modifier.weight(1f), ButtonKind.Primary, ButtonSize.Medium,
                )
                MikaButton("Cancel", onCancel, Modifier.weight(1f), ButtonKind.Tonal, ButtonSize.Medium)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("waiting", PillTone.Accent)
                Text("Waiting for you to finish on GitHub…", style = MikaType.Hint, color = c.ink3)
            }
        }
        if (deviceError.isNotBlank()) {
            Text(deviceError, style = MikaType.Hint, color = c.bad)
        }
        if (!canDevice) {
            GitHint(
                "The GitHub login needs a client id in the build (githubClientId in gradle.properties). " +
                    "Use a token here.",
            )
        }
    } else {
        DetailNote(
            "A fine-grained token needs Contents: read and write on this repository. " +
                "A classic token needs the repo scope. ${ForkBrand.NAME} checks the token with GitHub before saving it.",
            "",
        )
        MikaTextField(
            token, onToken, Modifier.fillMaxWidth().testTag("git-token"), singleLine = true,
            placeholder = { Text("ghp_… or github_pat_…") },
        )
        MikaButton(
            "Save and test", onSaveToken, Modifier.fillMaxWidth(), ButtonKind.Primary, ButtonSize.Medium,
            enabled = token.isNotBlank() && !busy,
        )
    }
}

/** Changed files with their kind, in the order the panel shows them. */
private fun changes(status: GitStatus?): List<Pair<String, String>> {
    if (status == null) return emptyList()
    return buildList {
        status.staged.forEach { add("Staged" to it) }
        status.unstaged.forEach { add("Changed" to it) }
        status.untracked.forEach { add("New" to it) }
        status.unmerged.forEach { add("Conflict" to it) }
    }
}
