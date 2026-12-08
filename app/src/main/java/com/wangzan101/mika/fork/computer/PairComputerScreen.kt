package com.wangzan101.mika.fork.computer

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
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

/** 设置 › 电脑:配对一台电脑 (PC bridge, fork). */
@Composable
fun PairComputerScreen(
    pairStore: PairComputerStore,
    onSaved: () -> Unit,
    onBack: () -> Unit,
) {
    val store = pairStore.store
    val savedTokenIds by store.savedTokenIds.collectAsState()
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var allowLocal by remember { mutableStateOf(true) }
    var feedback by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var testing by remember { mutableStateOf(false) }
    var savedId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val c = MikaTheme.colors
    val busy = testing

    fun config(): McpServerConfig? {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return null
        val id = savedId ?: java.util.UUID.randomUUID().toString()
        return McpServerConfig(
            id = id,
            name = name.trim().ifBlank { "computer" },
            url = trimmed,
            transport = "streamable-http",
            auth = "token",
            allowLocalHttp = allowLocal,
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
                        androidx.compose.material3.OutlinedTextField(
                            value = name, onValueChange = { name = it; feedback = null },
                            label = { Text("Name") }, modifier = Modifier.fillMaxWidth(), enabled = !busy,
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = url, onValueChange = { url = it; feedback = null },
                            label = { Text("URL") }, modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), enabled = !busy,
                        )
                        androidx.compose.material3.OutlinedTextField(
                            value = token, onValueChange = { token = it; feedback = null },
                            label = { Text("Token") }, modifier = Modifier.fillMaxWidth(), enabled = !busy,
                        )
                        Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text("Allow local HTTP", modifier = Modifier.weight(1f))
                            MikaSwitch(allowLocal, { allowLocal = it }, enabled = !busy)
                        }
                    }
                }
                feedback?.let { (text, isError) ->
                    Text(text, style = MikaType.Caption, color = if (isError) c.bad else c.ok,
                        modifier = Modifier.padding(top = 8.dp))
                }
                Spacer(Modifier.height(MikaSpace.S12))
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MikaButton(
                        text = if (testing) "Testing…" else "Save & test",
                        onClick = {
                            val cfg = config() ?: run { feedback = ("URL is required" to true); return@MikaButton }
                            testing = true
                            scope.launch {
                                try {
                                    val result = pairStore.pair(name, url, token)
                                    result.fold(
                                        onSuccess = { saved ->
                                            savedId = saved.id
                                            if (token.isNotBlank()) store.setToken(saved.id, token)
                                            val testResult = pairStore.test(saved)
                                            testResult.fold(
                                                onSuccess = { r ->
                                                    val ok = "Connected: ${r.tools.size} tools"
                                                    feedback = (ok to false)
                                                },
                                                onFailure = { err -> feedback = ((err.message ?: err.javaClass.simpleName) to true) },
                                            )
                                        },
                                        onFailure = { err -> feedback = ((err.message ?: err.javaClass.simpleName) to true) },
                                    )
                                } finally {
                                    testing = false
                                }
                            }
                        },
                        modifier = Modifier.weight(1f), kind = ButtonKind.Secondary, size = ButtonSize.Medium, enabled = !busy,
                    )
                    MikaButton(
                        text = "Save",
                        onClick = {
                            val cfg = config() ?: run { feedback = ("URL is required" to true); return@MikaButton }
                            val result = pairStore.pair(name, url, token)
                            result.fold(
                                onSuccess = { saved ->
                                    savedId = saved.id
                                    if (token.isNotBlank()) store.setToken(saved.id, token)
                                    onSaved()
                                },
                                onFailure = { err -> feedback = ((err.message ?: err.javaClass.simpleName) to true) },
                            )
                        },
                        modifier = Modifier.weight(1f), size = ButtonSize.Medium, enabled = !busy,
                    )
                }
            }
        }
    }
}
