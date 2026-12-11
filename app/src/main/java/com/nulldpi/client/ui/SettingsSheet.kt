package com.nulldpi.client.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.nulldpi.client.AppLocale
import com.nulldpi.client.BuildConfig
import com.nulldpi.client.R
import com.nulldpi.client.Texts
import com.nulldpi.client.WebSignInActivity
import com.nulldpi.client.core.AppState
import com.nulldpi.client.core.CoreRegistry
import com.nulldpi.client.core.DialerMode
import com.nulldpi.client.core.GithubUpdates
import com.nulldpi.client.core.NullDpiStrategies
import com.nulldpi.client.core.NullDpiTuner
import com.nulldpi.client.core.Prefs
import com.nulldpi.client.core.TorBridges
import com.nulldpi.client.core.AppState.RelayState
import com.nulldpi.client.vpn.LogLine
import com.nulldpi.client.vpn.Logs
import com.nulldpi.client.vpn.NetInfo
import com.nulldpi.client.vpn.ServerList
import com.nulldpi.client.vpn.Store
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    state: AppState.State,
    onDismiss: () -> Unit,
    onOpenTools: () -> Unit = {},
    onSignedIn: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var accounts by remember { mutableStateOf(Store.accounts(context)) }
    var language by remember { mutableStateOf(AppLocale.current(context)) }
    var shareLan by remember { mutableStateOf(Prefs.shareLan) }
    var connectSound by remember { mutableStateOf(Prefs.connectSound) }
    var autoRetry by remember { mutableStateOf(Prefs.autoRetry) }
    var torBridges by remember { mutableStateOf(Prefs.torUseBridges) }
    var psiphonConduit by remember { mutableStateOf(Prefs.psiphonConduit) }
    var dialerMode by remember { mutableStateOf(Prefs.dialerMode) }
    var nullDpiStrategy by remember {
        mutableStateOf(NullDpiStrategies.effective(Prefs.nullDpiStrategy))
    }
    var tuningStrategy by remember { mutableStateOf(false) }
    // How far the running test has got, straight from the tuner.
    var tuneDone by remember { mutableIntStateOf(0) }
    var tuneTotal by remember { mutableIntStateOf(0) }
    var tuneNow by remember { mutableStateOf("") }
    var strategyStatus by remember { mutableStateOf("") }
    var strategyScores by remember { mutableStateOf(emptyList<String>()) }
    var strategyWorking by remember { mutableStateOf(Prefs.nullDpiWorking) }
    var killSwitch by remember { mutableStateOf(Prefs.killSwitch) }
    var coreId by remember { mutableStateOf(state.coreId.ifBlank { CoreRegistry.default().id }) }
    var socksPort by remember { mutableStateOf(Prefs.socksPort.toString()) }
    var httpPort by remember { mutableStateOf(Prefs.httpPort.toString()) }
    var portsError by remember { mutableStateOf<String?>(null) }
    var excludedApps by remember { mutableStateOf(Prefs.vpnExcludedApps) }
    var splitTunnelOpen by remember { mutableStateOf(false) }
    var torStatus by remember { mutableStateOf("") }
    // The warning is only shown while Android still optimizes this app's battery.
    var batteryOptimized by remember { mutableStateOf(!ignoresBatteryOptimization(context)) }
    DisposableEffect(context) {
        val owner = context as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                batteryOptimized = !ignoresBatteryOptimization(context)
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    var torRunning by remember { mutableStateOf(false) }
    var customBridges by remember {
        mutableStateOf(TorBridges.custom(context).joinToString("\n") { it.line })
    }
    var bridgeCount by remember { mutableStateOf(TorBridges.all(context).size) }
    // Lines the last scan found reachable, so they can be pinned to the user's
    // own list — a later scan replaces its own file but never that one.
    var scannedBridges by remember { mutableStateOf(emptyList<String>()) }
    val torStop = remember { AtomicBoolean(false) }
    val running = state.running || state.connected || state.busy || state.disconnecting

    /**
     * The field is the only place a typed bridge exists until it is written
     * down, so turning the switch on, or leaving the sheet, keeps it. Without
     * this the line was silently dropped and Tor kept using the scanned list.
     */
    fun keepTypedBridges(): Boolean {
        val typed = customBridges.trim()
        if (typed.isEmpty()) return false
        if (typed == TorBridges.custom(context).joinToString("\n") { it.line }.trim()) return false
        val result = TorBridges.saveCustom(context, typed)
        torStatus = Texts.bridgesSaved(result.accepted, result.rejected)
        bridgeCount = TorBridges.all(context).size
        return result.accepted > 0
    }

    BackHandler {
        keepTypedBridges()
        onDismiss()
    }

    /**
     * Applying the assistant also decides what may stay selected: the core the
     * new path turns into a helper cannot remain the chosen tunnel, so it steps
     * aside for the first core the path still offers.
     */
    fun pickDialer(next: DialerMode) {
        dialerMode = next
        Prefs.dialerMode = next
        AppState.update { it.copy(dialer = next) }
        if (CoreRegistry.choices().none { it.id == coreId }) {
            CoreRegistry.fallback()?.let { choice ->
                coreId = choice.id
                Prefs.coreId = choice.id
                AppState.update { it.copy(coreId = choice.id) }
            }
        }
    }

    // Validates a token with the engine: it proves the session against the
    // auth server and caches it in one go (`--session-token-file`).
    fun verify(session: String, mail: String) {
        scope.launch {
            busy = true
            error = null
            var quota = ""
            var problem: String? = null
            var attempt = 0
            while (attempt < VERIFY_ATTEMPTS) {
                attempt++
                problem = withContext(Dispatchers.IO) {
                    val binary = Store.binary(context)
                    if (!binary.exists()) {
                        context.getString(R.string.error_engine_missing)
                    } else {
                        ServerList.verifyToken(
                            binary = binary,
                            workDir = Store.workDir(context),
                            token = session
                        ) { line ->
                            Regex("""Bandwidth:\s*(.+)$""")
                                .find(line)?.groupValues?.get(1)?.trim()
                                ?.let { quota = it }
                        }
                    }
                }
                if (problem == null || !looksUnconfirmed(problem.orEmpty())) break
                delay(VERIFY_RETRY_MS)
            }
            busy = false
            if (problem == null) {
                if (mail.isNotBlank()) Store.saveAccount(context, mail.trim(), session, quota)
                accounts = Store.accounts(context)
                Logs.add("account", "saved ${mail.trim()}")
                onSignedIn()
            } else {
                Logs.add("account", "verify failed: ${problem.take(160)}")
                error = context.getString(R.string.sign_in_failed) + "\n" + problem
            }
        }
    }

    val browser = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode != Activity.RESULT_OK || data == null) return@rememberLauncherForActivityResult
        val session = data.getStringExtra("token") ?: return@rememberLauncherForActivityResult
        val mail = data.getStringExtra("email")?.trim() ?: return@rememberLauncherForActivityResult
        verify(session, mail)
    }

    ModalBottomSheet(
        onDismissRequest = {
            keepTypedBridges()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        ProvideAppTextToolbar {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            Text(
                text = Texts.settings,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            if (batteryOptimized) {
                BatteryWarningCard(onOpen = {
                    requestIgnoreBatteryOptimization(context)
                })
            }

            Section(stringResource(R.string.language_title), stringResource(R.string.language_desc)) {
                AppLocale.choices.forEach { (tag, label) ->
                    ChoiceRow(
                        label = if (tag == AppLocale.SYSTEM) {
                            stringResource(R.string.language_system)
                        } else {
                            label
                        },
                        selected = language == tag
                    ) {
                        language = tag
                        AppLocale.apply(context, tag)
                    }
                }
            }

            Section(Texts.mode, Texts.modeHint) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModeOption(
                        title = Texts.modeShort(AppState.Mode.VPN),
                        subtitle = stringResource(R.string.mode_vpn_desc),
                        selected = state.mode == AppState.Mode.VPN,
                        enabled = !running,
                        modifier = Modifier.weight(1f)
                    ) {
                        Prefs.mode = AppState.Mode.VPN
                        AppState.update { it.copy(mode = AppState.Mode.VPN) }
                    }
                    ModeOption(
                        title = Texts.modeShort(AppState.Mode.PROXY),
                        subtitle = stringResource(R.string.mode_proxy_desc),
                        selected = state.mode == AppState.Mode.PROXY,
                        enabled = !running,
                        modifier = Modifier.weight(1f)
                    ) {
                        Prefs.mode = AppState.Mode.PROXY
                        AppState.update { it.copy(mode = AppState.Mode.PROXY) }
                    }
                }
            }

            Section(Texts.splitTunnel, Texts.splitTunnelHint) {
                Text(
                    text = Texts.splitTunnelCount(excludedApps.size),
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(
                    onClick = { splitTunnelOpen = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(Texts.splitTunnelChoose) }
                Text(
                    text = stringResource(R.string.settings_next_connect),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Section(Texts.ports, Texts.portsHint) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = socksPort,
                        onValueChange = { socksPort = it.filter(Char::isDigit).take(5) },
                        label = { Text(Texts.socksPortLabel) },
                        enabled = !running,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = httpPort,
                        onValueChange = { httpPort = it.filter(Char::isDigit).take(5) },
                        label = { Text(Texts.httpPortLabel) },
                        enabled = !running,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    portsError?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                    } ?: Spacer(Modifier.weight(1f))
                    TextButton(
                        enabled = !running,
                        onClick = {
                            val socks = socksPort.toIntOrNull()
                            val http = httpPort.toIntOrNull()
                            if (socks == null || http == null || socks == http ||
                                socks !in Prefs.MIN_PORT..Prefs.MAX_PORT ||
                                http !in Prefs.MIN_PORT..Prefs.MAX_PORT
                            ) {
                                portsError = Texts.portInvalid
                            } else {
                                Prefs.socksPort = socks
                                Prefs.httpPort = http
                                portsError = null
                            }
                        }
                    ) { Text(Texts.continueLabel) }
                }
            }

            Section(Texts.share, Texts.shareHint) {
                SwitchRow(Texts.shareSwitch, Texts.shareHint, shareLan) {
                    shareLan = it
                    Prefs.shareLan = it
                    AppState.update { copy -> copy.copy(shareLan = it) }
                }
                if (shareLan) {
                    val socks = NetInfo.shareAddress()
                    val http = NetInfo.shareHttpAddress()
                    Text(
                        text = if (socks != null && http != null) {
                            Texts.shareAddress(socks) + "\n" + Texts.shareHttpAddress(http) + "\n" +
                                Texts.proxyDetail(Prefs.socksAddress, Prefs.httpAddress)
                        } else {
                            stringResource(R.string.share_no_network)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                if (running) {
                    Text(
                        text = stringResource(R.string.settings_next_connect),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Section(Texts.alerts, null) {
                SwitchRow(Texts.soundSwitch, Texts.soundHint, connectSound) {
                    connectSound = it
                    Prefs.connectSound = it
                }
                SwitchRow(Texts.autoRetry, Texts.autoRetryHint, autoRetry) {
                    autoRetry = it
                    Prefs.autoRetry = it
                }
            }

            // The handshake shape belongs to NullDPI alone: it is shown while
            // that core is the chosen tunnel or the assistant every dial rides.
            if (coreId == "nulldpi" || dialerMode == DialerMode.NULLDPI) {
                Section(Texts.nullDpiStrategyTitle, Texts.nullDpiStrategyHint) {
                    NullDpiStrategies.allChoices.forEach { choice ->
                        ChoiceRow(
                            label = if (choice.id == NullDpiStrategies.DEFAULT) {
                                Texts.nullDpiStrategyDefault(choice.label)
                            } else {
                                choice.label
                            },
                            selected = nullDpiStrategy == choice.id,
                            working = choice.id in strategyWorking,
                            enabled = !running && !tuningStrategy
                        ) {
                            nullDpiStrategy = choice.id
                            Prefs.nullDpiStrategy = choice.id
                            strategyStatus = ""
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            tuningStrategy = true
                            strategyStatus = Texts.nullDpiStrategyTesting
                            tuneDone = 0
                            tuneTotal = 0
                            tuneNow = ""
                            scope.launch {
                                try {
                                    val report = withContext(Dispatchers.IO) {
                                        NullDpiTuner.run(
                                            context,
                                            onProgress = { progress ->
                                                tuneDone = progress.done
                                                tuneTotal = progress.total
                                                tuneNow = progress.strategy
                                            }
                                        )
                                    }
                                    strategyScores = report.tried.take(MAX_SCORE_LINES).map {
                                        Texts.nullDpiStrategyScore(
                                            NullDpiStrategies.label(it.strategy),
                                            it.reached,
                                            it.total
                                        )
                                    }
                                    // Every shape that opened a test site stays
                                    // green; the best one is saved as the
                                    // custom strategy so the next connection
                                    // starts from it, and the rows follow.
                                    strategyWorking = report.green.map { it.strategy }.toSet()
                                    Prefs.nullDpiWorking = strategyWorking
                                    report.best?.let { best ->
                                        Prefs.nullDpiStrategy = best
                                        nullDpiStrategy = best
                                    }
                                    if (report.green.isNotEmpty()) {
                                        strategyStatus = Texts.nullDpiStrategyGreen(
                                            report.green.joinToString {
                                                NullDpiStrategies.label(it.strategy)
                                            }
                                        )
                                        Logs.add(
                                            "nulldpi",
                                            "working strategies: " + report.green.joinToString {
                                                "${it.strategy} (${it.reached}/${it.total})"
                                            }
                                        )
                                    } else if (report.tried.any { it.reached > 0 }) {
                                        strategyStatus = Texts.nullDpiStrategyNoBothSites(
                                            NullDpiStrategies.label(report.baseline)
                                        )
                                        Logs.add(
                                            "nulldpi",
                                            "no strategy opened both YouTube and Facebook"
                                        )
                                    } else if (report.controlOpened) {
                                        strategyStatus = Texts.nullDpiStrategyBlockedAddresses(
                                            NullDpiStrategies.label(report.baseline)
                                        )
                                        Logs.add(
                                            "nulldpi",
                                            "no strategy opened the test sites; the control site did"
                                        )
                                    } else {
                                        strategyStatus = Texts.nullDpiStrategyNothing(
                                            NullDpiStrategies.label(report.baseline)
                                        )
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (t: Throwable) {
                                    strategyStatus = t.message ?: t.javaClass.simpleName
                                } finally {
                                    tuningStrategy = false
                                }
                            }
                        },
                        enabled = !running && !tuningStrategy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (tuningStrategy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.size(8.dp))
                        }
                        Text(
                            if (tuningStrategy) Texts.nullDpiStrategyTesting
                            else Texts.nullDpiStrategyTest
                        )
                    }
                    if (tuningStrategy) {
                        if (tuneTotal > 0) {
                            LinearProgressIndicator(
                                progress = { tuneDone.toFloat() / tuneTotal },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = Texts.nullDpiStrategyProgress(
                                    tuneDone,
                                    tuneTotal,
                                    NullDpiStrategies.label(tuneNow)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                    if (strategyStatus.isNotBlank()) {
                        Text(
                            text = strategyStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    strategyScores.forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (running) {
                        Text(
                            text = stringResource(R.string.settings_next_connect),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Section(Texts.killSwitch, Texts.killSwitchHint) {
                SwitchRow(
                    Texts.killSwitchSwitch,
                    Texts.killSwitchSwitchHint,
                    killSwitch
                ) {
                    killSwitch = it
                    Prefs.killSwitch = it
                }
            }

            Section(stringResource(R.string.log_title), stringResource(R.string.log_desc)) {
                val lines by Logs.lines.collectAsState()
                Text(
                    text = if (lines.isEmpty()) {
                        stringResource(R.string.log_empty)
                    } else {
                        stringResource(R.string.log_size, lines.size, logSize(lines))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            copyLog(context)
                            Toast.makeText(context, R.string.log_copied, Toast.LENGTH_SHORT).show()
                        },
                        enabled = lines.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.log_copy)) }
                    TextButton(
                        onClick = { Logs.clear() },
                        enabled = lines.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.log_clear)) }
                }
            }

            Section(stringResource(R.string.about_title), null) {
                Text(
                    text = Texts.aboutBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(
                        R.string.about_version,
                        BuildConfig.VERSION_NAME
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = Texts.aboutHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { openPage(context, GithubUpdates.REPO_PAGE) }) {
                    Text(stringResource(R.string.about_page))
                }
                UpdateCheck()
            }
            }
        }
    }
    if (splitTunnelOpen) {
        SplitTunnelPicker(
            initialSelection = excludedApps,
            onDismiss = { splitTunnelOpen = false },
            onSave = { selected ->
                Prefs.vpnExcludedApps = selected
                excludedApps = selected
                splitTunnelOpen = false
            }
        )
    }
}

@Composable
private fun UpdateCheck() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var release by remember { mutableStateOf<GithubUpdates.Release?>(null) }
    var failed by remember { mutableStateOf(false) }
    val newer = release?.let { GithubUpdates.compareVersions(it.version, BuildConfig.VERSION_NAME) > 0 } == true

    OutlinedButton(
        enabled = !checking,
        onClick = {
            scope.launch {
                checking = true
                failed = false
                release = null
                try {
                    release = GithubUpdates.check()
                    GithubUpdates.publish(release!!)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    failed = true
                } finally {
                    checking = false
                }
            }
        }
    ) {
        if (checking) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.size(8.dp))
        }
        Text(stringResource(if (checking) R.string.update_checking else R.string.update_check))
    }
    if (failed) {
        Text(stringResource(R.string.update_failed), color = MaterialTheme.colorScheme.error)
    } else if (release != null) {
        Text(
            text = if (newer) {
                stringResource(R.string.update_available, release!!.version)
            } else {
                stringResource(R.string.update_current, BuildConfig.VERSION_NAME)
            },
            style = MaterialTheme.typography.bodySmall
        )
    }
    TextButton(onClick = {
        openPage(context, if (newer) release!!.page else GithubUpdates.RELEASES_PAGE)
    }) {
        Text(stringResource(R.string.update_get))
    }
}

/** Opens a project link, or says so when the device has no browser for it. */
private fun openPage(context: Context, page: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(page)))
    } catch (_: android.content.ActivityNotFoundException) {
        Toast.makeText(context, R.string.update_failed, Toast.LENGTH_LONG).show()
    }
}

/** A titled card; every settings group sits in one. */
@Composable
private fun Section(
    title: String,
    subtitle: String?,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Sarv.card)
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                RoundedCornerShape(24.dp)
            )
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 3.dp, height = 16.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.8f))
                )
                Spacer(Modifier.size(9.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** The log's size, in the units a file size reads in. */
private fun logSize(lines: List<LogLine>): String {
    val bytes = lines.sumOf { it.toString().toByteArray().size + 1 }
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}

/** Puts the whole log on the clipboard, for pasting into a message. */
private fun copyLog(context: Context) {
    val manager = context.getSystemService(ClipboardManager::class.java) ?: return
    manager.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.log_title), Logs.text()))
}

/** One row of a settings picker; the check marks the active choice. */
@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    working: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val workingColor = Color(0xFF4CD97B)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selected) {
            Text(text = "\u2713", color = accent, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.size(6.dp))
        }
        if (working) {
            Text(text = "\u25CF", color = workingColor, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.size(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                selected -> accent
                working -> workingColor
                else -> MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * One saved account: tapping the row makes it the account the engine uses,
 * and Remove drops it from the device.
 */
@Composable
private fun AccountRow(
    email: String,
    quota: String,
    active: Boolean,
    enabled: Boolean,
    onUse: () -> Unit,
    onRemove: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (active) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (active) accent.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled && !active, onClick = onUse)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = email,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (active) accent else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (active) {
                    Text(
                        text = stringResource(R.string.account_active),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }
            if (quota.isNotBlank()) {
                Text(
                    text = stringResource(R.string.quota_label) + ": " + quota,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            Text(
                text = stringResource(R.string.account_remove),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.clickable(enabled = enabled, onClick = onRemove)
            )
        }
    }
}

/** A selectable dial-assist card; the same look as the mode cards. */
@Composable
private fun DialerOption(
    label: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    ModeOption(
        title = label,
        subtitle = subtitle,
        selected = selected,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    )
}

/** A selectable mode card; the border and wash carry the selection. */
@Composable
private fun ModeOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.secondary
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) accent.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = modifier.clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Whether the engine refused the session only because Mozilla has not confirmed
 * it yet: the sign-in page reports the session right after the password, before
 * the code or the emailed link it still asks for.
 */
private fun looksUnconfirmed(problem: String): Boolean =
    problem.contains("errno 138") ||
        problem.contains("errno 201") ||
        problem.contains("unconfirmed", ignoreCase = true) ||
        problem.contains("unverified", ignoreCase = true) ||
        problem.contains("not verified", ignoreCase = true)

/** How long a session that is waiting for confirmation is retried. */
private const val VERIFY_ATTEMPTS = 40
private const val VERIFY_RETRY_MS = 4_000L

/** The best-scoring strategies the test leaves on screen. */
private const val MAX_SCORE_LINES = 5

/** True when Android is allowed to doze the app, i.e. the setting is still on. */
private fun ignoresBatteryOptimization(context: Context): Boolean {
    val pm = context.getSystemService(PowerManager::class.java) ?: return true
    return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(true)
}

/** Opens the system "ignore battery optimization" prompt, or its settings page. */
private fun requestIgnoreBatteryOptimization(context: Context) {
    val direct = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${context.packageName}")
    )
    try {
        context.startActivity(direct)
    } catch (_: Throwable) {
        runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }
}

@Composable
private fun BatteryWarningCard(onOpen: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.10f))
            .border(
                1.dp,
                MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                RoundedCornerShape(24.dp)
            )
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.error)
            )
            Spacer(Modifier.size(9.dp))
            Text(
                text = Texts.batteryWarningTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error
            )
        }
        Text(
            text = Texts.batteryWarningHint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
            Text(Texts.batteryWarningOpen)
        }
    }
}
