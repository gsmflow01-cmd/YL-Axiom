package com.wangzan101.mika.fork.computer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.wangzan101.mika.fork.computer.PairComputerStore
import com.wangzan101.mika.settings.McpServerConfig
import com.wangzan101.mika.ui.components.ButtonKind
import com.wangzan101.mika.ui.components.ButtonSize
import com.wangzan101.mika.ui.components.GroupCard
import com.wangzan101.mika.ui.components.MikaButton
import com.wangzan101.mika.ui.components.MikaSwitch
import com.wangzan101.mika.ui.components.PageBackground
import com.wangzan101.mika.ui.components.TopBar
import com.wangzan101.mika.ui.theme.MikaSpace
import com.wangzan101.mika.ui.theme.MikaTheme
import com.wangzan101.mika.ui.theme.MikaType
import kotlinx.coroutines.launch

/**
 * 设置 › 电脑:配对一台电脑 (PC bridge, fork).
 * Strings stay English on purpose: the screen is dark by default and not yet in `i18n/`.
 *
 * Saved computers are listed on the same screen, so "Save" has a visible result: the entry appears
 * below, and tapping it loads the fields again. Before this, saving closed the screen and the
 * fields came back empty, which looked like the entry was lost.
 */
@Composable
fun PairComputerScreen(
    pairStore: PairComputerStore,
    onBack: () -> Unit,
) {
    val saved by pairStore.store.servers.collectAsState()
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var allowLocal by remember { mutableStateOf(true) }
    var feedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var testing by remember { mutableStateOf(false) }
    var savedId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val c = MikaTheme.colors
    val busy = testing

    // One source of truth for the entry, so "Save" and "Save & test" cannot disagree.
    fun entry(): McpServerConfig? =
        if (url.trim().isBlank()) null else pairStore.config(savedId, name, url, allowLocal)

    fun load(config: McpServerConfig) {
        savedId = config.id
        name = config.name
        url = config.url
        allowLocal = config.allowLocalHttp
        token = ""
        feedback = null
    }

    fun saveAndTest() {
        val cfg = entry() ?: run { feedback = ("URL is required" to true); return }
        testing = true
        scope.launch {
            try {
                pairStore.save(cfg, token).fold(
                    onSuccess = { savedConfig ->
                        savedId = savedConfig.id
                        url = savedConfig.url
                        pairStore.test(savedConfig).fold(
                            onSuccess = { r -> feedback = ("Connected: ${r.tools.size} tools" to false) },
                            onFailure = { e -> feedback = ((e.message ?: e.javaClass.simpleName) to true) },
                        )
                    },
                    onFailure = { e -> feedback = ((e.message ?: e.javaClass.simpleName) to true) },
                )
            } finally {
                testing = false
            }
        }
    }

    fun save() {
        val cfg = entry() ?: run { feedback = ("URL is required" to true); return }
        pairStore.save(cfg, token).fold(
            onSuccess = { savedConfig ->
                savedId = savedConfig.id
                url = savedConfig.url
                token = ""
                feedback = ("Saved ${savedConfig.name}" to false)
            },
            onFailure = { e -> feedback = ((e.message ?: e.javaClass.simpleName) to true) },
        )
    }

    PageBackground {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars).imePadding()) {
            TopBar("Pair computer", com.wangzan101.mika.ui.theme.MikaIcons.Back, onBack, "Back")
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = MikaSpace.Page),
            ) {
                Spacer(Modifier.height(MikaSpace.S4))
                GroupCard {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = name, onValueChange = { name = it; feedback = null },
                            label = { Text("Name") }, modifier = Modifier.fillMaxWidth(), enabled = !busy,
                        )
                        OutlinedTextField(
                            value = url, onValueChange = { url = it; feedback = null },
                            label = { Text("URL") }, modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), enabled = !busy,
                            placeholder = { Text("http://192.168.1.20:8766/mcp") },
                            supportingText = { Text("Just the host and port also works: /mcp is added.") },
                        )
                        OutlinedTextField(
                            value = token, onValueChange = { token = it; feedback = null },
                            label = { Text("Token") }, modifier = Modifier.fillMaxWidth(), enabled = !busy,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            visualTransformation = PasswordVisualTransformation(),
                            supportingText = {
                                Text(if (savedId != null && pairStore.store.hasToken(savedId!!)) "A token is saved. Type a new one to replace it." else "From the PC: the access-token file.")
                            },
                        )
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Allow local HTTP", modifier = Modifier.weight(1f))
                            MikaSwitch(allowLocal, { allowLocal = it }, enabled = !busy)
                        }
                    }
                }
                feedback?.let { (text, isError) ->
                    Text(text, style = MikaType.Caption, color = if (isError) c.bad else c.ok,
                        modifier = Modifier.padding(top = 8.dp))
                }
                if (saved.isNotEmpty()) {
                    Text("Paired computers", style = MikaType.Caption,
                        modifier = Modifier.padding(top = MikaSpace.S8, start = 4.dp))
                    Spacer(Modifier.height(6.dp))
                    GroupCard {
                        Column(Modifier.fillMaxWidth()) {
                            saved.forEach { config ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clickable(enabled = !busy) { load(config) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(config.name)
                                        Text(config.url, style = MikaType.Caption, color = c.ink3)
                                    }
                                    Text("Edit", style = MikaType.Caption, color = c.accent, modifier = Modifier.padding(start = 8.dp))
                                }
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    MikaButton(
                                        text = "Test",
                                        onClick = {
                                            scope.launch {
                                                feedback = null
                                                pairStore.test(config).fold(
                                                    onSuccess = { r -> feedback = ("Connected: ${r.tools.size} tools" to false) },
                                                    onFailure = { e -> feedback = ((e.message ?: e.javaClass.simpleName) to true) },
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f), kind = ButtonKind.Secondary,
                                        size = ButtonSize.Small, enabled = !busy,
                                    )
                                    MikaButton(
                                        text = "Delete",
                                        onClick = {
                                            pairStore.remove(config.id)
                                            if (savedId == config.id) { savedId = null; name = ""; url = ""; token = "" }
                                            feedback = ("Removed ${config.name}" to false)
                                        },
                                        modifier = Modifier.weight(1f), kind = ButtonKind.Secondary,
                                        size = ButtonSize.Small, enabled = !busy,
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(MikaSpace.S12))
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MikaButton(
                        text = if (testing) "Testing…" else "Save & test",
                        onClick = { saveAndTest() },
                        modifier = Modifier.weight(1f), kind = ButtonKind.Secondary, size = ButtonSize.Medium, enabled = !busy,
                    )
                    MikaButton(
                        text = "Save",
                        onClick = { save() },
                        modifier = Modifier.weight(1f), size = ButtonSize.Medium, enabled = !busy,
                    )
                }
            }
        }
    }
}
