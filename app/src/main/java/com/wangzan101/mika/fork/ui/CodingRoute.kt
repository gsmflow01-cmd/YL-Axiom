package com.wangzan101.mika.fork.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.wangzan101.mika.MikaApp
import com.wangzan101.mika.browser.ui.findActivity
import com.wangzan101.mika.cap.sandbox.WorkspaceKey
import com.wangzan101.mika.chat.Project
import com.wangzan101.mika.chat.ui.ChatViewModel
import com.wangzan101.mika.fork.coding.CodingPrompt
import com.wangzan101.mika.fork.computer.PairComputerStore
import com.wangzan101.mika.ui.components.ButtonKind
import com.wangzan101.mika.ui.components.ButtonSize
import com.wangzan101.mika.ui.components.GroupCard
import com.wangzan101.mika.ui.components.GroupLabel
import com.wangzan101.mika.ui.components.MikaButton
import com.wangzan101.mika.ui.components.PageBackground
import com.wangzan101.mika.ui.components.TopBar
import com.wangzan101.mika.ui.theme.MikaIcons
import com.wangzan101.mika.ui.theme.MikaSpace
import com.wangzan101.mika.ui.theme.MikaTheme
import com.wangzan101.mika.ui.theme.MikaType
import com.wangzan101.mika.ui.terminal.TerminalLauncher

/**
 * Fork-only coding surface. It is the entry point to coding work, not a separate editor:
 *
 * - **Local** workspaces are chat projects (`p-<id>` sandbox folder). "Chat" opens a fresh
 *   conversation bound to that project, so the agent's sandbox tools work inside it; "Terminal"
 *   opens the project workspace terminal.
 * - **Remote** workspaces live on a paired computer. "Code here" starts a conversation that is told
 *   to use the `pc_*` tools of that computer, so the same agent edits files and runs commands there.
 * - **Shared** workspaces are remote ones shared by a paired computer; they are reached through the
 *   same `pc_*` tools.
 *
 * Strings stay English on purpose: the screen is dark by default and not yet in `i18n/`.
 */
@Composable
fun CodingRoute(vm: ChatViewModel, onBack: () -> Unit, onOpenChat: () -> Unit = {}) {
    val context = LocalContext.current
    val app = context.applicationContext as MikaApp
    val pairStore: PairComputerStore = remember(app) { app.pairComputers }
    val paired by pairStore.store.servers.collectAsState()
    val projects by vm.projects.collectAsState()
    var newName by remember { mutableStateOf("") }
    var createError by remember { mutableStateOf<String?>(null) }
    val c = MikaTheme.colors

    /** Open a chat in a local workspace with the coding hint in the input box. */
    fun openLocal(project: Project) {
        vm.newConversation(project.id)
        vm.input(CodingPrompt.localHint(project.name))
        onOpenChat()
    }

    /** Open a chat that works on a paired computer through its `pc_*` tools. */
    fun openRemote(computerName: String) {
        vm.newConversation()
        vm.input(CodingPrompt.remoteHint(computerName))
        onOpenChat()
    }

    fun createLocal(rawName: String) {
        val name = rawName.trim()
        if (name.isBlank()) {
            createError = "Name is required"
            return
        }
        val created = vm.createProject(name)?.getOrNull()
        if (created == null) {
            createError = "Could not create the workspace"
            return
        }
        createError = null
        newName = ""
        openLocal(created)
    }

    PageBackground {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars).imePadding()) {
            TopBar("Coding", MikaIcons.Back, onBack, "Back")
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = MikaSpace.Page),
            ) {
                Spacer(Modifier.height(MikaSpace.S4))
                Text(
                    "Work in a local workspace on this phone, or on a paired computer. The agent " +
                        "codes in a normal chat: it uses the sandbox tools locally and the pc_* tools " +
                        "(pc_workspace_list, pc_workspace_create, pc_list_files, pc_read_file, " +
                        "pc_write_file, pc_shell_run) on a paired computer.",
                    style = MikaType.Caption,
                    color = c.ink3,
                    modifier = Modifier.padding(bottom = MikaSpace.S12),
                )

                GroupLabel("Local workspaces")
                GroupCard(note = createError) {
                    if (projects.isEmpty()) {
                        Text(
                            "No local workspace yet. Create one below.",
                            style = MikaType.Caption,
                            color = c.ink3,
                            modifier = Modifier.padding(MikaSpace.Page),
                        )
                    }
                    projects.forEach { project ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = MikaSpace.Page, vertical = MikaSpace.S8),
                            horizontalArrangement = Arrangement.spacedBy(MikaSpace.S8),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                project.name,
                                style = MikaType.Body,
                                color = c.ink,
                                modifier = Modifier.weight(1f),
                            )
                            MikaButton("Chat", { openLocal(project) }, kind = ButtonKind.Tonal, size = ButtonSize.Small)
                            MikaButton("Terminal", {
                                val host = context.findActivity() ?: context
                                TerminalLauncher.openWorkspace(host, WorkspaceKey.Project(project.id), project.name)
                            }, kind = ButtonKind.Tonal, size = ButtonSize.Small)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(MikaSpace.Page),
                        horizontalArrangement = Arrangement.spacedBy(MikaSpace.S8),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it; createError = null },
                            label = { Text("New workspace name") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            modifier = Modifier.weight(1f),
                        )
                        MikaButton("Create", { createLocal(newName) }, size = ButtonSize.Medium)
                    }
                }

                GroupLabel("Remote computers")
                GroupCard(note = "The chat asks the agent to list or create a workspace on that computer first, then to edit files and run commands there.") {
                    if (paired.isEmpty()) {
                        Text(
                            "No paired computer yet. Pair one from Settings > Computers.",
                            style = MikaType.Caption,
                            color = c.ink3,
                            modifier = Modifier.padding(MikaSpace.Page),
                        )
                    }
                    paired.forEach { server ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = MikaSpace.Page, vertical = MikaSpace.S8),
                            horizontalArrangement = Arrangement.spacedBy(MikaSpace.S8),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(server.name, style = MikaType.Body, color = c.ink)
                                Text(server.url, style = MikaType.Hint, color = c.ink3)
                            }
                            MikaButton("Code here", { openRemote(server.name) }, kind = ButtonKind.Tonal, size = ButtonSize.Small)
                        }
                    }
                }

                GroupLabel("Shared")
                GroupCard(note = "A workspace another computer shares is reached through the pc_* tools of that computer. It appears in the tool results, not as a local folder.") {
                    Text(
                        "Nothing shared yet.",
                        style = MikaType.Caption,
                        color = c.ink3,
                        modifier = Modifier.padding(MikaSpace.Page),
                    )
                }
                Spacer(Modifier.height(MikaSpace.S24))
            }
        }
    }
}
