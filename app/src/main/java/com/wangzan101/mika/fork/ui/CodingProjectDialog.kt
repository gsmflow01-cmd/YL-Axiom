package com.wangzan101.mika.fork.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.wangzan101.mika.fork.coding.CodingWorkspaceStore
import com.wangzan101.mika.fork.coding.DeviceFolders
import com.wangzan101.mika.fork.coding.DeviceRoot
import com.wangzan101.mika.fork.coding.GitRepoCheck
import com.wangzan101.mika.fork.git.GitHubApi
import com.wangzan101.mika.ui.components.MikaDialog
import com.wangzan101.mika.ui.components.MikaTextField
import com.wangzan101.mika.ui.components.SegmentedControl
import com.wangzan101.mika.ui.theme.MikaShapes
import com.wangzan101.mika.ui.theme.MikaTheme
import com.wangzan101.mika.ui.theme.MikaType
import kotlinx.coroutines.launch

/**
 * New coding workspace form. Two tabs:
 *
 * - **Empty folder** — a name and an optional description. The workspace starts with an empty
 *   folder.
 * - **Clone from Git** — a GitHub repository URL and the project name filled from it. The name
 *   stays editable, so a long repository URL can still give a short name. On create, the phone
 *   checks the repository, makes the workspace, and clones into it before the dialog closes. A
 *   small log shows the clone as it runs, so nothing is left for the first chat message to do.
 *
 * A **sandbox** workspace ([sandbox]) is the same form without the phone-folder part: its folder is
 * Mika's own app storage, so it needs no permission and no root folder.
 *
 * Everything uses the app's own parts: [MikaDialog], [MikaTextField], [SegmentedControl] and the
 * dialog action row. [onCreate] returns an error message, or null when the workspace was created.
 */
@Composable
fun CodingProjectDialog(
    targetLabel: String,
    remote: Boolean,
    sandbox: Boolean = false,
    onDismiss: () -> Unit,
    onCreate: suspend (name: String, description: String, gitUrl: String, onLog: (String) -> Unit) -> String?,
) {
    val c = MikaTheme.colors
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // All files access is a system switch, so check it again when the user comes back.
    var granted by remember { mutableStateOf(DeviceFolders.granted(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = DeviceFolders.granted(context) }
    var tab by remember { mutableStateOf(0) }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var gitUrl by remember { mutableStateOf("") }
    var nameEdited by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    // Mini log of the clone, so the user sees it work and sees where it stopped.
    var logs by remember { mutableStateOf<List<String>>(emptyList()) }

    fun submit() {
        if (checking) return
        val trimmed = name.trim()
        val url = gitUrl.trim()
        error = when {
            trimmed.isEmpty() -> "Name is required"
            trimmed.length > 80 -> "Name is too long"
            tab == 1 && url.isEmpty() -> "Git URL is required"
            tab == 1 && !CodingWorkspaceStore.isValidGitUrl(url) -> "Use a full Git URL, for example https://github.com/you/repo.git"
            tab == 1 && GitHubApi.cloneUrl(url) == null -> "Use a GitHub repository, for example https://github.com/you/repo"
            else -> null
        }
        if (error != null) return
        if (!remote && !sandbox && !granted) {
            error = "Turn on All files access first, so the workspace folder stays on the phone."
            return
        }
        checking = true
        error = null
        logs = emptyList()
        scope.launch {
            try {
                if (tab == 1) {
                    // Ask the host first, so a typo does not create an empty workspace.
                    logs = listOf("Checking the repository…")
                    when (val result = GitRepoCheck.check(url)) {
                        GitRepoCheck.Result.Exists -> Unit
                        GitRepoCheck.Result.NotFound -> {
                            error = "No repository found at this URL. Check the spelling, and make sure the repository is public."
                            return@launch
                        }
                        is GitRepoCheck.Result.Problem -> {
                            error = result.message
                            return@launch
                        }
                    }
                }
                error = onCreate(trimmed, description, if (tab == 1) url else "") { line ->
                    logs = (logs + line.trim()).takeLast(6)
                }
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                error = e.message ?: "Could not create the workspace."
            } finally {
                checking = false
            }
        }
    }

    MikaDialog(
        onDismissRequest = { if (!checking) onDismiss() },
        title = { Text("New workspace") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).testTag("coding-project-dialog"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Creating in $targetLabel", style = MikaType.Caption, color = c.ink3)
                SegmentedControl(
                    options = listOf("Empty folder", "Clone from Git"),
                    selected = tab,
                    onSelect = { tab = it; error = null },
                    tags = listOf("coding-project-tab-empty", "coding-project-tab-git"),
                )
                if (tab == 1) {
                    MikaTextField(
                        value = gitUrl,
                        onValueChange = { url ->
                            gitUrl = url
                            if (!nameEdited) name = CodingWorkspaceStore.nameFromGitUrl(url)
                            error = null
                        },
                        label = { Text("Git URL") },
                        placeholder = { Text("https://github.com/you/repo.git") },
                        singleLine = true,
                        enabled = !checking,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth().testTag("coding-project-url"),
                    )
                }
                MikaTextField(
                    value = name,
                    onValueChange = { nameEdited = true; name = it; error = null },
                    label = { Text("Name") },
                    singleLine = true,
                    enabled = !checking,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.fillMaxWidth().testTag("coding-project-name"),
                )
                MikaTextField(
                    value = description,
                    onValueChange = { description = it.take(500) },
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !checking,
                    modifier = Modifier.fillMaxWidth().testTag("coding-project-description"),
                )
                if (!remote && !sandbox) {
                    Column(
                        Modifier.fillMaxWidth().clip(MikaShapes.Chip).background(c.fill).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("Phone folder", style = MikaType.Caption, color = c.ink2)
                        Text(
                            DeviceFolders.previewPath(name, DeviceRoot.folder(context)),
                            style = MikaType.Hint, color = c.ink3,
                        )
                        Text(
                            "This folder is on shared storage, so it stays when you uninstall ${ForkBrand.NAME}.",
                            style = MikaType.Hint, color = c.ink3,
                        )
                        if (!granted) {
                            Text(
                                "All files access is off. ${ForkBrand.NAME} cannot make or open this folder without it.",
                                style = MikaType.Hint, color = c.bad,
                            )
                            TextButton(
                                { context.startActivity(DeviceFolders.grantIntent(context)) },
                                Modifier.testTag("coding-project-grant"),
                            ) { Text("Allow access") }
                        }
                    }
                }
                Text(
                    when {
                        tab == 1 -> when {
                            remote -> "Only GitHub repositories. The phone checks the repository first. The chat then asks the agent to create the workspace on the computer and to run git clone there."
                            sandbox -> "Only GitHub repositories. The phone checks the repository and clones it into ${ForkBrand.NAME}'s app storage before the dialog closes."
                            else -> "Only GitHub repositories. The phone checks the repository, makes the workspace and clones into it before the dialog closes."
                        }
                        remote -> "The chat asks the agent to create this workspace on the paired computer."
                        sandbox -> "The workspace gets its own folder in ${ForkBrand.NAME}'s app storage. No permission and no computer are needed."
                        else -> "The workspace gets its own folder on this phone. No computer is needed."
                    },
                    style = MikaType.Caption, color = c.ink3,
                )
                if (logs.isNotEmpty()) {
                    Text(logs.joinToString("\n"), style = MikaType.Hint, color = c.ink3, modifier = Modifier.testTag("coding-clone-log"))
                }
                error?.let { Text(it, style = MikaType.Caption, color = c.bad) }
            }
        },
        confirmButton = {
            TextButton({ submit() }, Modifier.testTag("coding-project-create"), enabled = !checking) {
                Text(
                    when {
                        !checking -> "Create"
                        tab == 1 -> "Cloning…"
                        else -> "Creating…"
                    },
                )
            }
        },
        dismissButton = { TextButton(onDismiss, enabled = !checking) { Text("Cancel") } },
    )
}
