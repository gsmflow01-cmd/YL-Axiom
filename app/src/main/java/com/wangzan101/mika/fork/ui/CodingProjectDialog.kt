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
 * - **Clone from Git** — the repository URL and the project name filled from it. The name stays
 *   editable, so a long repository URL can still give a short name. On create, the phone asks the
 *   Git host whether the repository exists; a missing repository stops the create with a message.
 *
 * Everything uses the app's own parts: [MikaDialog], [MikaTextField], [SegmentedControl] and the
 * dialog action row. [onCreate] returns an error message, or null when the workspace was created.
 */
@Composable
fun CodingProjectDialog(
    targetLabel: String,
    remote: Boolean,
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String, gitUrl: String) -> String?,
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

    fun submit() {
        if (checking) return
        val trimmed = name.trim()
        val url = gitUrl.trim()
        error = when {
            trimmed.isEmpty() -> "Name is required"
            trimmed.length > 80 -> "Name is too long"
            tab == 1 && url.isEmpty() -> "Git URL is required"
            tab == 1 && !CodingWorkspaceStore.isValidGitUrl(url) -> "Use a full Git URL, for example https://github.com/you/repo.git"
            else -> null
        }
        if (error != null) return
        if (!remote && !granted) {
            error = "Turn on All files access first, so the workspace folder stays on the phone."
            return
        }
        if (tab == 0) {
            error = onCreate(trimmed, description, "")
            return
        }
        // Clone tab: ask the host first, so a typo does not create an empty workspace.
        checking = true
        error = null
        scope.launch {
            val result = GitRepoCheck.check(url)
            checking = false
            when (result) {
                GitRepoCheck.Result.Exists -> error = onCreate(trimmed, description, url)
                GitRepoCheck.Result.NotFound ->
                    error = "No repository found at this URL. Check the spelling, and make sure the repository is public."
                is GitRepoCheck.Result.Problem -> error = result.message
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
                if (!remote) {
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
                            "This folder is on shared storage, so it stays when you uninstall Mika.",
                            style = MikaType.Hint, color = c.ink3,
                        )
                        if (!granted) {
                            Text(
                                "All files access is off. Mika cannot make or open this folder without it.",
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
                        tab == 1 -> if (remote) {
                            "The phone checks the repository first. The chat then asks the agent to create the workspace on the computer and to run git clone there."
                        } else {
                            "The phone checks the repository first. The chat then starts empty and the agent runs git clone in the workspace (git is in the sandbox)."
                        }
                        remote -> "The chat asks the agent to create this workspace on the paired computer."
                        else -> "The workspace gets its own folder on this phone. No computer is needed."
                    },
                    style = MikaType.Caption, color = c.ink3,
                )
                error?.let { Text(it, style = MikaType.Caption, color = c.bad) }
            }
        },
        confirmButton = {
            TextButton({ submit() }, Modifier.testTag("coding-project-create"), enabled = !checking) {
                Text(if (checking) "Checking repository…" else "Create")
            }
        },
        dismissButton = { TextButton(onDismiss, enabled = !checking) { Text("Cancel") } },
    )
}
