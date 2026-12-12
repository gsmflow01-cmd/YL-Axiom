package com.wangzan101.mika.fork.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.wangzan101.mika.ui.components.MikaDialog
import com.wangzan101.mika.ui.theme.MikaTheme
import com.wangzan101.mika.ui.theme.MikaType

/**
 * FORK(coding): first "+" in the Device workspaces group. No root folder is set yet, so explain the
 * step once and open the phone file browser. The picked folder becomes the parent of every device
 * workspace, so new projects and clones are children of it.
 */
@Composable
fun CodingRootDialog(
    current: String?,
    onDismiss: () -> Unit,
    onChoose: () -> Unit,
) {
    val c = MikaTheme.colors
    MikaDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set root folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Device workspaces need one root folder on this phone. Tap Choose folder and pick it in the file browser.",
                    style = MikaType.Body, color = c.ink2,
                )
                Text(
                    "Each workspace you add after this becomes a child folder of the root.",
                    style = MikaType.Caption, color = c.ink3,
                )
                if (!current.isNullOrBlank()) {
                    Text(current, style = MikaType.Hint, color = c.ink3)
                }
            }
        },
        confirmButton = {
            TextButton(onChoose, Modifier.testTag("coding-root-choose")) { Text("Choose folder") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
