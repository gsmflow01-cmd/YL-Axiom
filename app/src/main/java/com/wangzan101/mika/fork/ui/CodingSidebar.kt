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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import com.wangzan101.mika.fork.coding.CodingKind
import com.wangzan101.mika.fork.coding.DeviceFolders
import com.wangzan101.mika.fork.coding.DeviceRoot
import com.wangzan101.mika.fork.coding.CodingWorkspace
import com.wangzan101.mika.settings.McpServerConfig
import com.wangzan101.mika.ui.theme.MikaIcons
import com.wangzan101.mika.ui.theme.MikaShapes
import com.wangzan101.mika.ui.theme.MikaTheme
import com.wangzan101.mika.ui.theme.MikaType

/**
 * The Code side of the sidebar. It is not a separate page: the chat screen stays the same and only
 * the list changes. Three groups, top to bottom, and every group works the same way — a "+" that
 * opens the empty / clone-from-git form, workspace rows, and one new-chat button per workspace:
 *
 * - **Sandbox** — workspaces whose folder is the app's own sandbox. They always work, need no
 *   permission and no computer. This is the first group, so a new user can code at once.
 * - **Device workspaces** — workspaces with a folder on this phone's shared storage, under the root
 *   folder the user picked. The code stays after an uninstall.
 * - **Remote** — one block per paired computer, with the workspaces created for it. Those chats use
 *   the `pc_*` tools of that computer.
 *
 * The fold state of the groups and of each workspace is saved ([CodingSidebarState]), so it comes
 * back after the app restarts. Type sizes match the chat drawer: group and workspace names use the
 * body size, sessions use the conversation title size.
 */
@Composable
fun CodingSidebar(
    workspaces: List<CodingWorkspace>,
    projects: List<Project>,
    sessions: List<ConversationSummary>,
    computers: List<McpServerConfig>,
    onOpenSession: (String) -> Unit,
    onNewSession: (projectId: String?) -> Unit,
    onCreate: suspend (name: String, kind: CodingKind, computerId: String, sandbox: Boolean, description: String, gitUrl: String, onLog: (String) -> Unit) -> String?,
    modifier: Modifier = Modifier,
) {
    val c = MikaTheme.colors
    val context = LocalContext.current
    val projectById = remember(projects) { projects.associateBy { it.id } }
    val active = remember(sessions) { sessions.filter { it.archivedAt == null } }
    val ungrouped = remember(active) {
        active.filter { it.projectId == null }.sortedByDescending { it.updatedAt }
    }
    // A workspace row without its project is not shown: the project is what the chat opens into.
    val known = remember(workspaces, projectById) { workspaces.filter { projectById[it.projectId] != null } }
    // Sandbox workspaces keep the project's own app-storage folder (empty `folder`); device
    // workspaces have a real folder on shared storage.
    val sandboxWorkspaces = remember(known) {
        known.filter { it.kind == CodingKind.DEVICE && it.folder.isBlank() }
    }
    val deviceWorkspaces = remember(known) {
        known.filter { it.kind == CodingKind.DEVICE && it.folder.isNotBlank() }
    }
    // Folded groups and workspaces are saved, so they survive an app restart as well as a rotation.
    var openBlocks by remember { mutableStateOf(CodingSidebarState.blocks(context, DEFAULT_BLOCKS)) }
    var openWorkspaces by remember { mutableStateOf(CodingSidebarState.workspaces(context)) }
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

    fun toggleBlock(key: String) {
        openBlocks = if (key in openBlocks) openBlocks - key else openBlocks + key
        CodingSidebarState.setBlocks(context, openBlocks)
    }

    fun toggleWorkspace(key: String) {
        openWorkspaces = if (key in openWorkspaces) openWorkspaces - key else openWorkspaces + key
        CodingSidebarState.setWorkspaces(context, openWorkspaces)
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

    /** A workspace row plus its session list when it is unfolded. */
    fun LazyListScope.WorkspaceBlock(workspace: CodingWorkspace, subtitle: String, keyPrefix: String) {
        val open = workspace.projectId in openWorkspaces
        item("$keyPrefix:${workspace.projectId}") { WorkspaceRow(workspace, subtitle) }
        if (open) {
            val rows = sessionsOf(workspace.projectId)
            if (rows.isEmpty()) item("$keyPrefix:empty:${workspace.projectId}") { Note("No chat yet in this workspace.") }
            items(rows.size, key = { "$keyPrefix:${workspace.projectId}:${rows[it].id}" }) { index ->
                SessionRow(rows[index])
            }
        }
    }

    gitFor?.let { id ->
        GitSheet(id, projectById[id]?.name ?: "workspace", onDismiss = { gitFor = null })
    }

    LazyColumn(modifier.fillMaxWidth().testTag("coding-sidebar")) {
        item("block:sandbox") {
            BlockHeader(
                "Sandbox", "Workspaces in Mika's own storage",
                SANDBOX_BLOCK in openBlocks, { toggleBlock(SANDBOX_BLOCK) },
                addLabel = "New sandbox workspace",
                onAdd = { creating = CreateTarget(CodingKind.DEVICE, "", "Sandbox", sandbox = true) },
            )
        }
        if (SANDBOX_BLOCK in openBlocks) {
            if (sandboxWorkspaces.isEmpty()) item("sandbox:empty") { Note("No sandbox workspace yet. Tap + to create one.") }
            sandboxWorkspaces.forEach { workspace ->
                WorkspaceBlock(workspace, "Mika app storage", "sandbox")
            }
            // A plain Code chat with no project still works: it uses the shared sandbox folder.
            item("default:new") {
                NewSessionRow("New chat without a workspace") { onNewSession(null) }
            }
            if (ungrouped.isEmpty()) {
                item("sandbox:none") { Note("No chat yet outside a workspace.") }
            }
            items(ungrouped.size, key = { "sandbox:${ungrouped[it].id}" }) { index -> SessionRow(ungrouped[index]) }
        }

        item("block:device") {
            BlockHeader(
                "Device workspaces",
                rootPath ?: "No root folder yet",
                DEVICE_BLOCK in openBlocks, { toggleBlock(DEVICE_BLOCK) },
                addLabel = "New device workspace",
                onAdd = { startDeviceCreate() },
            )
        }
        if (DEVICE_BLOCK in openBlocks) {
            if (rootPath.isNullOrBlank()) {
                item("device:root") { NewSessionRow("Set root folder for device workspaces") { askingRoot = true } }
            }
            if (deviceWorkspaces.isEmpty()) item("device:empty") { Note("No device workspace yet. Tap + to create one.") }
            deviceWorkspaces.forEach { workspace ->
                WorkspaceBlock(workspace, workspace.folder.ifBlank { workspace.description.ifBlank { "Phone storage" } }, "device")
            }
        }

        item("block:remote") {
            BlockHeader(
                "Remote computers",
                if (computers.isEmpty()) "No paired computer" else "${computers.size} paired",
                REMOTE_BLOCK in openBlocks, { toggleBlock(REMOTE_BLOCK) },
            )
        }
        if (REMOTE_BLOCK in openBlocks) {
            if (computers.isEmpty()) {
                item("remote:none") { Note("Pair a computer in Settings > Computers. Sandbox workspaces work without one.") }
            }
            computers.forEach { server ->
                item("remote:${server.id}:head") { ComputerHeader(server) }
                val rows = workspaces.filter { it.kind == CodingKind.REMOTE && it.computerId == server.id }
                    .filter { projectById[it.projectId] != null }
                if (rows.isEmpty()) item("remote:empty:${server.id}") { Note("No workspace yet on this computer.") }
                rows.forEach { workspace ->
                    WorkspaceBlock(workspace, workspace.description.ifBlank { server.name }, "remote:${server.id}")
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
            sandbox = target.sandbox,
            onDismiss = { creating = null },
            onCreate = { name, description, gitUrl, onLog ->
                val error = onCreate(name, target.kind, target.computerId, target.sandbox, description, gitUrl, onLog)
                if (error == null) creating = null
                error
            },
        )
    }
}

private const val SANDBOX_BLOCK = "sandbox"
private const val DEVICE_BLOCK = "device"
private const val REMOTE_BLOCK = "remote"
private val DEFAULT_BLOCKS = listOf(SANDBOX_BLOCK, DEVICE_BLOCK, REMOTE_BLOCK)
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

/** FORK(coding): [sandbox] is a workspace whose folder is Mika's app storage, not shared storage. */
private data class CreateTarget(
    val kind: CodingKind,
    val computerId: String,
    val label: String,
    val sandbox: Boolean = false,
)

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
