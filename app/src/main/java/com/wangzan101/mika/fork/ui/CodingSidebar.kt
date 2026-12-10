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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wangzan101.mika.chat.ConversationSummary
import com.wangzan101.mika.chat.Project
import com.wangzan101.mika.fork.coding.CodingKind
import com.wangzan101.mika.fork.coding.CodingPrompt
import com.wangzan101.mika.fork.coding.CodingWorkspace
import com.wangzan101.mika.settings.McpServerConfig
import com.wangzan101.mika.ui.theme.MikaIcons
import com.wangzan101.mika.ui.theme.MikaTheme
import com.wangzan101.mika.ui.theme.MikaType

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
 * Every block folds, every workspace folds into its own session list, and every group has its own
 * "New project" button that opens the empty / clone-from-git form.
 */
@Composable
fun CodingSidebar(
    workspaces: List<CodingWorkspace>,
    projects: List<Project>,
    sessions: List<ConversationSummary>,
    computers: List<McpServerConfig>,
    onOpenSession: (String) -> Unit,
    onNewSession: (projectId: String?, hint: String) -> Unit,
    onCreate: (name: String, kind: CodingKind, computerId: String, description: String, gitUrl: String) -> String?,
    modifier: Modifier = Modifier,
) {
    val c = MikaTheme.colors
    val projectById = remember(projects) { projects.associateBy { it.id } }
    val active = remember(sessions) { sessions.filter { it.archivedAt == null } }
    val ungrouped = remember(active) {
        active.filter { it.projectId == null }.sortedByDescending { it.updatedAt }
    }
    val openBlocks = remember { mutableStateOf(listOf(DEFAULT_BLOCK, DEVICE_BLOCK, REMOTE_BLOCK)) }
    val openWorkspaces = remember { mutableStateOf(emptyList<String>()) }
    var creating by remember { mutableStateOf<CreateTarget?>(null) }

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
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onOpenSession(session.id) }
                .padding(start = 34.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(5.dp).background(c.ink3.copy(alpha = 0.5f), CircleShape))
            Text(session.title, Modifier.weight(1f), style = MikaType.Caption, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

    @Composable
    fun BlockHeader(title: String, subtitle: String, open: Boolean, onToggle: () -> Unit, addLabel: String? = null, onAdd: (() -> Unit)? = null) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(MikaIcons.Chevron, null, Modifier.size(14.dp).rotate(if (open) 90f else 0f), tint = c.ink3)
            Column(Modifier.weight(1f)) {
                Text(title, style = MikaType.Label, color = c.ink)
                Text(subtitle, style = MikaType.Hint, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onAdd != null && addLabel != null) SmallAddButton(addLabel, onAdd)
        }
    }

    @Composable
    fun WorkspaceRow(workspace: CodingWorkspace, subtitle: String, open: Boolean) {
        val project = projectById[workspace.projectId]
        Row(
            Modifier.fillMaxWidth().clickable { toggleWorkspace(workspace.projectId) }
                .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(MikaIcons.Folder, null, Modifier.size(15.dp), tint = c.ink2)
            Column(Modifier.weight(1f)) {
                Text(project?.name ?: workspace.name, style = MikaType.Body, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MikaType.Hint, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            SmallAddButton("New chat in ${project?.name ?: workspace.name}") {
                if (workspace.kind == CodingKind.REMOTE) {
                    onNewSession(null, CodingPrompt.remoteHint(computerName(computers, workspace.computerId), workspace.name, workspace.description, workspace.gitUrl))
                } else {
                    onNewSession(workspace.projectId, CodingPrompt.deviceHint(workspace.name, workspace.description, workspace.gitUrl))
                }
            }
        }
    }

    LazyColumn(modifier.fillMaxWidth().testTag("coding-sidebar")) {
        item("block:default") {
            BlockHeader(
                "Device default", "Shared workspace on this phone", DEFAULT_BLOCK in openBlocks.value,
                { toggleBlock(DEFAULT_BLOCK) },
            )
        }
        if (DEFAULT_BLOCK in openBlocks.value) {
            item("default:new") {
                NewSessionRow("New chat in the default workspace") {
                    onNewSession(null, CodingPrompt.defaultHint())
                }
            }
            if (ungrouped.isEmpty()) {
                item("default:empty") { Note("No chat yet in the default workspace.") }
            }
            items(ungrouped.size, key = { "default:${ungrouped[it].id}" }) { index -> SessionRow(ungrouped[index]) }
        }

        item("block:device") {
            BlockHeader(
                "Device workspaces", "Folders in the phone sandbox", DEVICE_BLOCK in openBlocks.value,
                { toggleBlock(DEVICE_BLOCK) },
                addLabel = "New device workspace",
                onAdd = { creating = CreateTarget(CodingKind.DEVICE, "", "Device workspace") },
            )
        }
        if (DEVICE_BLOCK in openBlocks.value) {
            val device = workspaces.filter { it.kind == CodingKind.DEVICE }.filter { projectById[it.projectId] != null }
            if (device.isEmpty()) item("device:empty") { Note("No device workspace yet. Tap + to create one.") }
            device.forEach { workspace ->
                val open = workspace.projectId in openWorkspaces.value
                item("device:${workspace.projectId}") {
                    WorkspaceRow(workspace, workspace.description.ifBlank { "On this phone" }, open)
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
                "Remote", if (computers.isEmpty()) "No paired computer" else "Paired computers", REMOTE_BLOCK in openBlocks.value,
                { toggleBlock(REMOTE_BLOCK) },
            )
        }
        if (REMOTE_BLOCK in openBlocks.value) {
            if (computers.isEmpty()) {
                item("remote:none") { Note("Pair a computer in Settings > Computers. Device workspaces work without one.") }
            }
            computers.forEach { server ->
                item("remote:${server.id}:head") {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(server.name, style = MikaType.Body, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(server.url, style = MikaType.Hint, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        SmallAddButton("New workspace on ${server.name}") {
                            creating = CreateTarget(CodingKind.REMOTE, server.id, server.name)
                        }
                    }
                }
                val rows = workspaces.filter { it.kind == CodingKind.REMOTE && it.computerId == server.id }
                    .filter { projectById[it.projectId] != null }
                if (rows.isEmpty()) item("remote:empty:${server.id}") { Note("No workspace yet on this computer.") }
                rows.forEach { workspace ->
                    val open = workspace.projectId in openWorkspaces.value
                    item("remote:${server.id}:${workspace.projectId}") {
                        WorkspaceRow(workspace, workspace.description.ifBlank { server.name }, open)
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

    creating?.let { target ->
        CodingProjectDialog(
            targetLabel = target.label,
            remote = target.kind == CodingKind.REMOTE,
            onDismiss = { creating = null },
            onCreate = { name, description, gitUrl ->
                val error = onCreate(name, target.kind, target.computerId, description, gitUrl)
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

private data class CreateTarget(val kind: CodingKind, val computerId: String, val label: String)

private fun computerName(computers: List<McpServerConfig>, id: String): String =
    computers.firstOrNull { it.id == id }?.name ?: "computer"

@Composable
private fun SmallAddButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(28.dp).clip(CircleShape).clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(MikaIcons.Plus, label, Modifier.size(16.dp), tint = MikaTheme.colors.accent)
    }
}

@Composable
private fun NewSessionRow(text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 34.dp, end = 12.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(MikaIcons.Plus, null, Modifier.size(13.dp), tint = MikaTheme.colors.accent)
        Text(text, style = MikaType.Caption, color = MikaTheme.colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(start = 34.dp, end = 14.dp, top = 4.dp, bottom = 8.dp),
        style = MikaType.Hint, color = MikaTheme.colors.ink3,
    )
}
