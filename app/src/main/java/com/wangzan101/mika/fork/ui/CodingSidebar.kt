package com.wangzan101.mika.fork.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.wangzan101.mika.chat.ConversationSummary
import com.wangzan101.mika.chat.Project
import com.wangzan101.mika.fork.coding.CodingFilePicker
import com.wangzan101.mika.fork.coding.CodingKind
import com.wangzan101.mika.fork.coding.DeviceFolders
import com.wangzan101.mika.fork.coding.CodingWorkspace
import com.wangzan101.mika.fork.coding.DeviceRoot
import com.wangzan101.mika.settings.McpServerConfig
import com.wangzan101.mika.ui.theme.MikaIcons
import com.wangzan101.mika.ui.theme.MikaShapes
import com.wangzan101.mika.ui.theme.MikaTheme
import com.wangzan101.mika.ui.theme.MikaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Code side of the sidebar. It is not a separate page: the chat screen stays the same and only
 * the list changes. Three groups, top to bottom:
 *
 * - **Device default** — the shared workspace on this phone. It always exists; a new chat here
 *   works in the conversation's own folder. No project, no computer.
 * - **Device workspaces** — chat projects created from this tab. Each one has its own folder in the
 *   phone sandbox, so coding works with no paired computer.
 * - **Remote** — one block per paired computer, with the workspaces created for it. Those chats use
 *   the `pc_*` tools of that computer.
 *
 * Every group folds, every workspace folds into its own session list, and each group has its own
 * "+" button that opens the empty / clone-from-git form. Type sizes match the chat drawer: group
 * and workspace names use the body size, sessions use the conversation title size.
 */
@Composable
fun CodingSidebar(
    workspaces: List<CodingWorkspace>,
    projects: List<Project>,
    sessions: List<ConversationSummary>,
    computers: List<McpServerConfig>,
    onOpenSession: (String) -> Unit,
    onNewSession: (projectId: String?) -> Unit,
    onCreate: suspend (name: String, kind: CodingKind, computerId: String, description: String, gitUrl: String, onLog: (String) -> Unit) -> String?,
    modifier: Modifier = Modifier,
) {
    val c = MikaTheme.colors
    val projectById = remember(projects) { projects.associateBy { it.id } }
    val active = remember(sessions) { sessions.filter { it.archivedAt == null } }
    val ungrouped = remember(active) {
        active.filter { it.projectId == null }.sortedByDescending { it.updatedAt }
    }
    val deviceWorkspaces = remember(workspaces, projectById) {
        workspaces.filter { it.kind == CodingKind.DEVICE }.filter { projectById[it.projectId] != null }
    }
    // Folded groups and workspaces survive a rotation: they are UI state, not page state.
    val openBlocks = rememberSaveable(
        saver = listSaver<androidx.compose.runtime.MutableState<List<String>>, String>(
            save = { it.value }, restore = { mutableStateOf(it) },
        ),
    ) { mutableStateOf(listOf(DEFAULT_BLOCK, DEVICE_BLOCK, REMOTE_BLOCK)) }
    val openWorkspaces = rememberSaveable(
        saver = listSaver<androidx.compose.runtime.MutableState<List<String>>, String>(
            save = { it.value }, restore = { mutableStateOf(it) },
        ),
    ) { mutableStateOf(emptyList<String>()) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf<CreateTarget?>(null) }
    // Root folder of the device workspaces. No root means the first "+" asks for one.
    var rootPath by remember { mutableStateOf(DeviceRoot.folder(context)?.path) }
    var askingRoot by remember { mutableStateOf(false) }
    // 打开中面板的工作区项目编号;null 时面板不显示。
    var gitFor by remember { mutableStateOf<String?>(null) }

    val rootPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val folder = DeviceRoot.fromTreeUri(context, uri)
        if (folder == null) {
            Toast.makeText(context, "Choose a folder on this phone's shared storage.", Toast.LENGTH_LONG).show()
            return@rememberLauncherForActivityResult
        }
        DeviceRoot.set(context, folder.path)
        rootPath = folder.path
        Toast.makeText(context, "Root set to ${folder.path}", Toast.LENGTH_LONG).show()
        creating = CreateTarget(CodingKind.DEVICE, "", "Device workspace")
    }

    fun startDeviceCreate() {
        if (rootPath.isNullOrBlank()) askingRoot = true
        else creating = CreateTarget(CodingKind.DEVICE, "", "Device workspace")
    }

    // "Add files": pick files from the phone and put them straight into the workspace folder, so
    // the agent reads them with its normal tools and no message is needed.
    var pickingFor by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val projectId = pickingFor
        pickingFor = null
        if (projectId == null || uris.isEmpty()) return@rememberLauncherForActivityResult
        val folder = DeviceFolders.root(projectId)
        if (folder == null) {
            Toast.makeText(context, "This workspace has no phone folder.", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { CodingFilePicker.copy(context.contentResolver, folder, uris) }.getOrNull()
            }
            val message = when {
                result == null -> "Could not add the files."
                result.added.isEmpty() -> "Could not copy ${result.failed} file(s)."
                result.failed == 0 -> "Added ${result.added.size} file(s) to ${folder.name}."
                else -> "Added ${result.added.size} file(s), ${result.failed} failed."
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    fun toggleBlock(key: String) {
        openBlocks.value = if (key in openBlocks.value) openBlocks.value - key else openBlocks.value + key
    }

    fun toggleWorkspace(key: String) {
        openWorkspaces.value = if (key in openWorkspaces.value) openWorkspaces.value - key else openWorkspaces.value + key
    }

    fun sessionsOf(projectId: String) =
        active.filter { it.projectId == projectId }.sortedByDescending { it.updatedAt }.take(MAX_SESSIONS)

    @Composable
    fun SessionRow(session: ConversationSummary) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp)
                .clip(MikaShapes.Chip).clickable { onOpenSession(session.id) }
                .padding(start = 34.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(5.dp).background(c.ink3.copy(alpha = 0.5f), CircleShape))
            Text(session.title, Modifier.weight(1f), style = SessionTitle, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

    /**
     * Group header: the title text alone. No folder icon and no box, so the group never reads as a
     * workspace folder. The whole row folds the group, and the "+" sits at the end.
     */
    @Composable
    fun BlockHeader(
        title: String,
        subtitle: String,
        open: Boolean,
        onToggle: () -> Unit,
        addLabel: String? = null,
        onAdd: (() -> Unit)? = null,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 6.dp, end = 10.dp, top = 10.dp, bottom = 2.dp)
                .clip(MikaShapes.Chip).clickable(onClick = onToggle)
                .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = GroupTitle, color = c.ink2)
                Text(subtitle, style = MikaType.Hint, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onAdd != null && addLabel != null) AddButton(addLabel, onAdd)
            Icon(
                MikaIcons.Chevron, null,
                Modifier.size(12.dp).rotate(if (open) 90f else 0f), tint = c.ink3,
            )
        }
    }

    @Composable
    fun WorkspaceRow(workspace: CodingWorkspace, subtitle: String) {
        val project = projectById[workspace.projectId]
        val name = project?.name ?: workspace.name
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp).clip(MikaShapes.Chip)
                .clickable { toggleWorkspace(workspace.projectId) }
                .padding(start = 10.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                if (workspace.kind == CodingKind.REMOTE) MikaIcons.Desktop else MikaIcons.Folder,
                null, Modifier.size(16.dp), tint = c.ink3,
            )
            Column(Modifier.weight(1f)) {
                Text(name, style = WorkspaceTitle, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MikaType.Hint, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (workspace.kind == CodingKind.DEVICE) {
                // FORK(git): the Git panel entry for a device workspace (S17); a chip, not bare text,
                // so it reads as a button.
                Row(
                    Modifier.clip(MikaShapes.Pill).background(c.fill)
                        .clickable { gitFor = workspace.projectId }
                        .padding(start = 8.dp, end = 9.dp, top = 3.dp, bottom = 3.dp)
                        .testTag("coding-git-open"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(MikaIcons.Code, null, Modifier.size(11.dp), tint = c.ink2)
                    Text("Git", style = MikaType.Hint, color = c.ink2)
                }
            }
            if (workspace.kind == CodingKind.DEVICE && workspace.folder.isNotBlank()) {
                IconAction(MikaIcons.Paperclip, "Add files to $name") {
                    pickingFor = workspace.projectId
                    picker.launch(arrayOf("*/*"))
                }
            }
            AddButton("New chat in $name") { onNewSession(workspace.projectId) }
        }
    }

    @Composable
    fun ComputerHeader(server: McpServerConfig) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(MikaIcons.Desktop, null, Modifier.size(15.dp), tint = c.ink3)
            Column(Modifier.weight(1f)) {
                Text(server.name, style = WorkspaceTitle, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(server.url, style = MikaType.Hint, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            AddButton("New workspace on ${server.name}") {
                creating = CreateTarget(CodingKind.REMOTE, server.id, server.name)
            }
        }
    }

    gitFor?.let { id ->
        GitSheet(id, projectById[id]?.name ?: "workspace", onDismiss = { gitFor = null })
    }

    LazyColumn(modifier.fillMaxWidth().testTag("coding-sidebar")) {
        item("block:default") {
            BlockHeader(
                "Device default", "Shared workspace on this phone",
                DEFAULT_BLOCK in openBlocks.value, { toggleBlock(DEFAULT_BLOCK) },
            )
        }
        if (DEFAULT_BLOCK in openBlocks.value) {
            item("default:new") {
                NewSessionRow("New chat in the default workspace") { onNewSession(null) }
            }
            if (ungrouped.isEmpty()) {
                item("default:empty") { Note("No chat yet in the default workspace.") }
            }
            items(ungrouped.size, key = { "default:${ungrouped[it].id}" }) { index -> SessionRow(ungrouped[index]) }
        }

        item("block:device") {
            BlockHeader(
                "Device workspaces",
                rootPath ?: "No root folder yet",
                DEVICE_BLOCK in openBlocks.value, { toggleBlock(DEVICE_BLOCK) },
                addLabel = "New device workspace",
                onAdd = { startDeviceCreate() },
            )
        }
        if (DEVICE_BLOCK in openBlocks.value) {
            if (rootPath.isNullOrBlank()) {
                item("device:root") { NewSessionRow("Set root folder for device workspaces") { askingRoot = true } }
            }
            if (deviceWorkspaces.isEmpty()) item("device:empty") { Note("No device workspace yet. Tap + to create one.") }
            deviceWorkspaces.forEach { workspace ->
                val open = workspace.projectId in openWorkspaces.value
                item("device:${workspace.projectId}") {
                    WorkspaceRow(workspace, workspace.folder.ifBlank {
                        workspace.description.ifBlank { "Phone sandbox" }
                    })
                }
                if (open) {
                    val rows = sessionsOf(workspace.projectId)
                    if (rows.isEmpty()) item("device:empty:${workspace.projectId}") { Note("No chat yet in this workspace.") }
                    items(rows.size, key = { "ds:${workspace.projectId}:${rows[it].id}" }) { index -> SessionRow(rows[index]) }
                }
            }
        }

        item("block:remote") {
            BlockHeader(
                "Remote computers",
                if (computers.isEmpty()) "No paired computer" else "${computers.size} paired",
                REMOTE_BLOCK in openBlocks.value, { toggleBlock(REMOTE_BLOCK) },
            )
        }
        if (REMOTE_BLOCK in openBlocks.value) {
            if (computers.isEmpty()) {
                item("remote:none") { Note("Pair a computer in Settings > Computers. Device workspaces work without one.") }
            }
            computers.forEach { server ->
                item("remote:${server.id}:head") { ComputerHeader(server) }
                val rows = workspaces.filter { it.kind == CodingKind.REMOTE && it.computerId == server.id }
                    .filter { projectById[it.projectId] != null }
                if (rows.isEmpty()) item("remote:empty:${server.id}") { Note("No workspace yet on this computer.") }
                rows.forEach { workspace ->
                    val open = workspace.projectId in openWorkspaces.value
                    item("remote:${server.id}:${workspace.projectId}") {
                        WorkspaceRow(workspace, workspace.description.ifBlank { server.name })
                    }
                    if (open) {
                        val list = sessionsOf(workspace.projectId)
                        if (list.isEmpty()) item("remote:empty:${server.id}:${workspace.projectId}") { Note("No chat yet in this workspace.") }
                        items(list.size, key = { "rs:${workspace.projectId}:${list[it].id}" }) { index -> SessionRow(list[index]) }
                    }
                }
            }
        }
        item("coding:end") { Spacer(Modifier.height(24.dp)) }
    }

    if (askingRoot) {
        CodingRootDialog(
            current = rootPath,
            onDismiss = { askingRoot = false },
            onChoose = { askingRoot = false; rootPicker.launch(null) },
        )
    }

    creating?.let { target ->
        CodingProjectDialog(
            targetLabel = target.label,
            remote = target.kind == CodingKind.REMOTE,
            onDismiss = { creating = null },
            onCreate = { name, description, gitUrl, onLog ->
                val error = onCreate(name, target.kind, target.computerId, description, gitUrl, onLog)
                if (error == null) creating = null
                error
            },
        )
    }
}

private const val DEFAULT_BLOCK = "default"
private const val DEVICE_BLOCK = "device"
private const val REMOTE_BLOCK = "remote"
private const val MAX_SESSIONS = 30

/**
 * Group name: a small caps label, so a group reads as a section and not as a workspace folder row.
 */
private val GroupTitle = MikaType.Caption.copy(
    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp,
)

/** Workspace name: the same size as a chat project name in the upstream drawer. */
private val WorkspaceTitle = MikaType.Body.copy(fontSize = 15.sp, letterSpacing = 0.1.sp, fontWeight = FontWeight.Medium)

/** Session title: the same size as a conversation title in the upstream drawer. */
private val SessionTitle = MikaType.Body.copy(fontSize = 15.sp, letterSpacing = 0.1.sp)

private data class CreateTarget(val kind: CodingKind, val computerId: String, val label: String)

@Composable
private fun AddButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(30.dp).clip(CircleShape).background(MikaTheme.colors.accentSoft)
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(MikaIcons.Plus, label, Modifier.size(16.dp), tint = MikaTheme.colors.accent)
    }
}

@Composable
private fun IconAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(30.dp).clip(CircleShape).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(16.dp), tint = MikaTheme.colors.ink3)
    }
}

@Composable
private fun NewSessionRow(text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp).clip(MikaShapes.Chip).clickable(onClick = onClick)
            .padding(start = 34.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(MikaIcons.Plus, null, Modifier.size(14.dp), tint = MikaTheme.colors.accent)
        Text(text, style = SessionTitle, color = MikaTheme.colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(start = 34.dp, end = 14.dp, top = 4.dp, bottom = 10.dp),
        style = MikaType.Caption, color = MikaTheme.colors.ink3,
    )
}
