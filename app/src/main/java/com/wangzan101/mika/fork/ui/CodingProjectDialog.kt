package com.wangzan101.mika.fork.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.wangzan101.mika.fork.coding.CodingWorkspaceStore
import com.wangzan101.mika.ui.components.MikaButton
import com.wangzan101.mika.ui.components.MikaDialog
import com.wangzan101.mika.ui.components.SegmentedControl
import com.wangzan101.mika.ui.theme.MikaTheme
import com.wangzan101.mika.ui.theme.MikaType

/**
 * New coding workspace form. Two tabs:
 *
 * - **Empty** — a name and an optional description. The workspace starts with an empty folder.
 * - **Clone from Git** — the repository URL, and the project name filled from it. The name stays
 *   editable, so a long repository URL can still give a short name.
 *
 * [onCreate] returns an error message, or null when the workspace was created.
 */
@Composable
fun CodingProjectDialog(
    targetLabel: String,
    remote: Boolean,
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String, gitUrl: String) -> String?,
) {
    val c = MikaTheme.colors
    var tab by remember { mutableStateOf(0) }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var gitUrl by remember { mutableStateOf("") }
    var nameEdited by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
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
        error = onCreate(trimmed, description, if (tab == 1) url else "")
    }

    MikaDialog(
        onDismissRequest = onDismiss,
        title = { Text("New project · $targetLabel") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).testTag("coding-project-dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SegmentedControl(
                    options = listOf("Empty", "Clone from Git"),
                    selected = tab,
                    onSelect = { tab = it; error = null },
                    tags = listOf("coding-project-tab-empty", "coding-project-tab-git"),
                )
                if (tab == 1) {
                    OutlinedTextField(
                        value = gitUrl,
                        onValueChange = { url ->
                            gitUrl = url
                            if (!nameEdited) name = CodingWorkspaceStore.nameFromGitUrl(url)
                            error = null
                        },
                        label = { Text("Git URL") },
                        placeholder = { Text("https://github.com/you/repo.git") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth().testTag("coding-project-url"),
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { nameEdited = true; name = it; error = null },
                    label = { Text("Project name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    modifier = Modifier.fillMaxWidth().testTag("coding-project-name"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(500) },
                    label = { Text("Description (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("coding-project-description"),
                )
                Text(
                    when {
                        tab == 1 -> if (remote) {
                            "The chat asks the agent to create this workspace on the computer, then to run git clone there."
                        } else {
                            "The chat starts empty and the agent runs git clone in the workspace (git is installed in the sandbox)."
                        }
                        remote -> "The chat asks the agent to create this workspace on the paired computer."
                        else -> "The workspace gets its own folder on this phone. No computer is needed."
                    },
                    style = MikaType.Hint, color = c.ink3,
                )
                error?.let { Text(it, style = MikaType.Hint, color = c.bad) }
            }
        },
        confirmButton = {
            TextButton({ submit() }, Modifier.testTag("coding-project-create")) { Text("Create") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
