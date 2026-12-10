package com.nulldpi.client.ui

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nulldpi.client.Texts
import com.nulldpi.client.core.XnpRunner
import com.nulldpi.client.core.XnpState
import com.nulldpi.client.core.Prefs
import com.nulldpi.client.core.XnpStateLoader
import java.io.File
import java.net.InetAddress
import java.net.URL
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun XnpScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(XnpStateLoader.load(context)) }
    var subUrl by remember { mutableStateOf("") }
    var configUrl by remember { mutableStateOf("") }
    val refreshUrl = "https://raw.githubusercontent.com/FossilizedProgrammer/anar-vpn/refs/heads/main/good.txt"
    var busy by remember { mutableStateOf(false) }
    var showGlobe by remember { mutableStateOf(false) }
    var progressDone by remember { mutableIntStateOf(0) }
    var progressTotal by remember { mutableIntStateOf(0) }

    // globe + report are used by the config test flow: the globe covers the
    // work, disappears when it ends, and then the outcome is announced.
    fun runCmds(
        cmds: List<List<String>>,
        timeoutMs: Long = 300_000L,
        globe: Boolean = false,
        report: Boolean = false
    ) {
        if (busy) return
        busy = true
        if (globe) showGlobe = true
        progressDone = 0
        progressTotal = 0
        scope.launch {
            try {
                if (report) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, Texts.refreshMayTakeAWhile, Toast.LENGTH_LONG).show()
                    }
                }
                for (args in cmds) {
                withContext(Dispatchers.IO) {
                    XnpRunner.run(context, args, timeoutMs) { line ->
                        Regex("""testing (\d+) config""").find(line)?.groupValues?.get(1)?.toIntOrNull()?.let { total ->
                            scope.launch { progressTotal = total }
                        }
                        Regex("""\[\s*(\d+)\s*/\s*(\d+)\s*\]""").find(line)?.let { m ->
                            scope.launch {
                                progressDone = m.groupValues[1].toIntOrNull() ?: progressDone
                                progressTotal = m.groupValues[2].toIntOrNull() ?: progressTotal
                            }
                        }
                    }
                }
                }
                state = XnpStateLoader.load(context)
                if (progressTotal > 0) progressDone = progressTotal
                if (report) {
                    // Hide the globe first, then announce the result.
                    showGlobe = false
                    busy = false
                    delay(400)
                    val usable = state.goodConfigs.size
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            context,
                            if (usable > 0) Texts.refreshUsableCount(usable) else Texts.xnpNoSuitable,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    // Let the message land, then go back to the home screen.
                    delay(1500)
                    onBack()
                }
            } finally {
                // Even if a command failed or timed out, the globe must go away.
                showGlobe = false
                busy = false
            }
        }
    }

    fun runCmd(args: List<String>, timeoutMs: Long = 300_000L) = runCmds(listOf(args), timeoutMs)

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(Texts.back) }
        }

        Text(Texts.xnpSubscriptions, style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = subUrl,
            onValueChange = { subUrl = it },
            label = { Text(Texts.xnpSubscriptionUrl) },
            trailingIcon = {
                IconButton(enabled = !busy && subUrl.isNotBlank(), onClick = {
                    runCmd(listOf("subs", "add", subUrl.trim()))
                }) {
                    Icon(
                        imageVector = Icons.Rounded.Done,
                        contentDescription = Texts.xnpAdd
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = configUrl,
            onValueChange = { configUrl = it },
            label = { Text(Texts.xnpConfigUrl) },
            trailingIcon = {
                IconButton(enabled = !busy && configUrl.isNotBlank(), onClick = {
                    runCmd(listOf("add", configUrl.trim()))
                }) {
                    Icon(
                        imageVector = Icons.Rounded.Done,
                        contentDescription = Texts.xnpAdd
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(enabled = !busy, onClick = {
                // 1) re-fetch the subscriptions (duplicates are merged by key),
                // 2) test: no ping -> zero delay -> zero speed are dropped,
                // 3) keep only usable ones, sorted by speed.
                runCmds(
                    listOf(
                        listOf("subs", "add", refreshUrl),
                        listOf("subs", "fetch"),
                        listOf("test")
                    ),
                    timeoutMs = 600_000L,
                    globe = true,
                    report = true
                )
            }) { Text(Texts.xnpTestConfigs) }
            Button(enabled = !busy, onClick = { runCmd(listOf("test", "--good")) }) { Text(Texts.xnpRetestUsable) }
        }
        val visibleSubs = state.subscriptions.filter { it.url != refreshUrl }
        if (visibleSubs.isNotEmpty()) {
            Text(Texts.xnpSavedSubscriptions, style = MaterialTheme.typography.labelMedium)
            visibleSubs.forEach { s ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${s.url}  (${s.count} configs)${if (s.error.isNotBlank()) "  ERR: ${s.error}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(enabled = !busy, onClick = {
                        runCmd(listOf("subs", "delete", s.url))
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = Texts.xnpDelete,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        Text("${Texts.xnpUsableConfigs}: ${state.goodConfigs.size}", style = MaterialTheme.typography.labelMedium)

        if (busy) {
            if (progressTotal > 0) {
                LinearProgressIndicator(
                    progress = { progressDone.toFloat() / progressTotal.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "$progressDone / $progressTotal (${(progressDone * 100 / progressTotal.coerceAtLeast(1))}%)",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(Texts.xnpWorking, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

        if (showGlobe) {
            SpinningGlobe(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(200.dp)
            )
        }
    }
}

private fun resolveCountry(server: String): String {
    return try {
        val ip = InetAddress.getByName(server).hostAddress ?: server
        val text = URL("http://ip-api.com/json/$ip?fields=country").readText()
        val country = Regex("\"country\"\\s*:\\s*\"([^\"]*)\"").find(text)?.groupValues?.get(1).orEmpty()
        if (country.isNotBlank()) country else "?"
    } catch (t: Throwable) {
        "?"
    }
}

private fun formatSpeed(value: Double): String =
    BigDecimal(value.toString()).setScale(1, RoundingMode.HALF_UP).toPlainString()
