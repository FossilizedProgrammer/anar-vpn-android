package com.nulldpi.client.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nulldpi.client.BuildConfig
import com.nulldpi.client.R
import com.nulldpi.client.Texts
import com.nulldpi.client.core.AppState
import com.nulldpi.client.core.AppState.RelayState
import com.nulldpi.client.core.ConnectionMode
import com.nulldpi.client.core.CoreRegistry
import com.nulldpi.client.core.GithubUpdates
import com.nulldpi.client.core.UpdateDownloader
import com.nulldpi.client.core.DialerMode
import com.nulldpi.client.core.Prefs
import com.nulldpi.client.core.ServerChoice
import com.nulldpi.client.core.XnpRunner
import com.nulldpi.client.core.XnpState
import com.nulldpi.client.core.XnpStateLoader
import com.nulldpi.client.core.StatusText
import com.nulldpi.client.vpn.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Phase { Off, Connecting, Disconnecting, On, Error }

@Composable
fun HomeScreen(
    state: AppState.State,
    onToggle: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTools: () -> Unit = {},
    onOpenDonate: () -> Unit
) {
    val phase = phaseOf(state)


    val accent = when (phase) {
        Phase.Off -> Sarv.idle
        Phase.Connecting, Phase.Disconnecting -> MaterialTheme.colorScheme.secondary
        Phase.On -> MaterialTheme.colorScheme.primary
        Phase.Error -> MaterialTheme.colorScheme.error
    }
    val glow by animateColorAsState(accent, label = "glow")

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        SarvBackdrop(Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.95f)
                .aspectRatio(1f)
                .background(
                    Brush.radialGradient(listOf(glow.copy(alpha = 0.13f), Color.Transparent)),
                    CircleShape
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            TopBar(onOpenTools, onOpenSettings, onOpenDonate)
            Spacer(Modifier.height(20.dp))
            StatusBlock(state, phase, accent)
            Spacer(Modifier.height(12.dp))
            val showDisconnect = phase == Phase.On || phase == Phase.Connecting
            val buttonColor = Color(0xFF2A5038)
            Surface(
                shape = RoundedCornerShape(50),
                color = buttonColor,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .height(52.dp)
                    .width(160.dp)
                    .clickable(enabled = phase != Phase.Disconnecting) {
                        if (phase != Phase.Disconnecting) onToggle()
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (showDisconnect) Texts.disconnect else Texts.connect,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            ConnectionModePicker(enabled = phase == Phase.Off || phase == Phase.Error)
            Spacer(Modifier.height(12.dp))
            BuiltInConfigsSection()
            Text(
                text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)
            )
            state.update?.let { release -> UpdateBadge(release) }
        }
    }
}

@Composable
private fun BuiltInConfigsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var xnpState by remember { mutableStateOf(XnpStateLoader.load(context)) }
    var selectedKey by remember { mutableStateOf<String?>(Prefs.xnpSelectedConfigKey.ifBlank { null }) }
    var busy by remember { mutableStateOf(false) }
    fun refresh() {
        if (busy) return
        if (Prefs.connectionMode == ConnectionMode.NULLDPI_ONLY) {
            Toast.makeText(context, Texts.configsNeedXrayMode, Toast.LENGTH_LONG).show()
            return
        }
        // Nothing to fetch without a saved subscription: the list tests
        // whatever the user has added in the XNP screen.
        if (xnpState.subscriptions.isEmpty()) {
            Toast.makeText(context, Texts.xnpNoOutput, Toast.LENGTH_LONG).show()
            return
        }
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, Texts.refreshMayTakeAWhile, Toast.LENGTH_LONG).show()
                }
                var received = 0
                val fetched = withContext(Dispatchers.IO) {
                    runCatching {
                        XnpRunner.run(context, listOf("subs", "fetch"))
                        val loaded = XnpStateLoader.load(context)
                        received = loaded.configs.size
                        // Test the fetched configs: ping -> delay -> speed -> targets,
                        // keeping only the usable ones, sorted by speed afterwards.
                        XnpRunner.run(context, XnpRunner.testArgs(), 600_000L)
                    }
                }
                val newState = XnpStateLoader.load(context)
                val totalReceived = when {
                    !fetched.isSuccess -> 0
                    received > 0 -> received
                    else -> newState.configs.size
                }
                val usable = newState.goodConfigs.size

                // Hide the globe first, then report the outcome.
                xnpState = newState
                busy = false
                delay(400)
                withContext(Dispatchers.Main) {
                    if (usable > 0) {
                        Toast.makeText(context, Texts.refreshUsableCount(usable), Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(context, Texts.refreshNoneSuitable(totalReceived), Toast.LENGTH_LONG).show()
                    }
                }
            } finally {
                // Whatever happens (download error, timeout, cancellation), the
                // globe must disappear once the work is over.
                busy = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = Texts.xnpConfigs,
                style = MaterialTheme.typography.titleMedium
            )
            IconButton(onClick = { refresh() }, enabled = !busy) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh configs",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (xnpState.goodConfigs.isEmpty()) {
                    Text(
                        text = Texts.xnpNoOutput,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                xnpState.goodConfigs.forEachIndexed { i, c ->
            // Speed colouring: fast configs (fixed threshold, see XnpConfig.fast)
            // read in a clear green, slow ones stay muted. The selected row keeps
            // the theme's primary colour so the pick is visible at a glance.
            val selected = selectedKey == c.key
            val speedColor = if (selected) {
                MaterialTheme.colorScheme.primary
            } else if (c.fast) {
                Color(0xFF2E9E4F)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .clickable(enabled = !busy) {
                        selectedKey = c.key
                        Prefs.xnpSelectedConfigKey = c.key
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${i + 1}. ${c.protocol} ${c.server}:${c.port}",
                    style = MaterialTheme.typography.bodySmall,
                    color = speedColor,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.weight(1f).padding(start = 12.dp)
                )
                IconButton(enabled = !busy, onClick = {
                    if (selectedKey == c.key) {
                        selectedKey = null
                        Prefs.xnpSelectedConfigKey = ""
                    }
                    busy = true
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            XnpRunner.run(context, listOf("delete", "--key", c.key))
                        }
                        xnpState = XnpStateLoader.load(context)
                        busy = false
                    }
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
            if (busy) {
                SpinningGlobe(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(300.dp)
                )
            }
        }
    }
}

/** A quiet notice that a newer release exists; tapping it opens that release. */
@Composable
private fun UpdateBadge(release: GithubUpdates.Release) {
    val context = LocalContext.current
    val status = UpdateDownloader.status
    val downloading = status as? UpdateDownloader.Status.Downloading
    val ready = status is UpdateDownloader.Status.Ready
    val failed = status is UpdateDownloader.Status.Failed
    val accent = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
    val fraction = downloading?.fraction
    Surface(
        shape = RoundedCornerShape(if (downloading == null) 50.dp else 18.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .padding(bottom = 8.dp)
            .clickable(enabled = downloading == null) {
                // Ready: the APK is already downloaded, the tap runs the
                // installer (or asks for its permission) — no new download.
                if (ready) UpdateDownloader.installReady(context)
                else UpdateDownloader.start(context, release)
            }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when {
                        downloading != null -> stringResource(
                            R.string.update_downloading,
                            release.version,
                            ((fraction ?: 0f) * 100).toInt()
                        )
                        failed -> stringResource(R.string.update_download_failed)
                        ready -> stringResource(R.string.update_ready, release.version)
                        else -> stringResource(R.string.update_available, release.version)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
            }
            if (downloading != null) {
                if (fraction == null) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = accent,
                        strokeCap = StrokeCap.Round
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = accent,
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

private fun phaseOf(state: AppState.State): Phase = when {
    state.disconnecting -> Phase.Disconnecting
    state.connected -> Phase.On
    state.busy || state.running -> Phase.Connecting
    state.statusCode >= 2000 && state.statusCode != StatusText.STOPPED -> Phase.Error
    else -> Phase.Off
}

@Composable
private fun TopBar(
    onOpenTools: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenDonate: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandMark()
        Spacer(Modifier.width(12.dp))
        Text(
            text = Texts.appName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        // Open the XNP (Xray + nulldpi) tools screen.
        IconButton(onClick = onOpenTools) {
            Icon(
                imageVector = Icons.Rounded.Widgets,
                contentDescription = "XNP",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        // The little diamond: tapping it opens the support page.
        IconButton(
            onClick = onOpenDonate,
            modifier = Modifier
                .size(42.dp)
                .semantics { contentDescription = Texts.donate }
        ) {
            DiamondIcon(width = 34.dp)
        }
        IconButton(onClick = onOpenSettings) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = stringResource(R.string.cd_settings),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BrandMark() {
    // The app icon (transparent.png) on its own, with no plate behind it,
    // enlarged so the shape reads clearly instead of being boxed in.
    Image(
        painter = painterResource(R.drawable.transparent),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.size(64.dp)
    )
}

/**
 * The three hop combinations on the home screen. Picking Nulldpi-only first
 * explains its reach in a dialog and only applies on confirmation, so an
 * accidental tap never lands the user in the narrow mode.
 */
@Composable
private fun ConnectionModePicker(enabled: Boolean) {
    var mode by remember { mutableStateOf(Prefs.connectionMode) }
    var showWarning by remember { mutableStateOf(false) }

    fun apply(next: ConnectionMode) {
        mode = next
        Prefs.connectionMode = next
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = Texts.connectionModeTitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ConnectionMode.entries.forEach { entry ->
                val selected = entry == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            else Color.Transparent
                        )
                        .clickable(enabled = enabled) {
                            if (entry == ConnectionMode.NULLDPI_ONLY && mode != entry) {
                                showWarning = true
                            } else {
                                apply(entry)
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = Texts.connectionModeLabel(entry),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
            }
        }
    }

    if (showWarning) {
        AlertDialog(
            onDismissRequest = { showWarning = false },
            title = { Text(Texts.nullDpiOnlyWarningTitle) },
            text = { Text(Texts.nullDpiOnlyWarningBody) },
            confirmButton = {
                TextButton(onClick = {
                    apply(ConnectionMode.NULLDPI_ONLY)
                    showWarning = false
                }) { Text(Texts.ok) }
            },
            dismissButton = {
                TextButton(onClick = { showWarning = false }) { Text(Texts.cancel) }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CorePicker(state: AppState.State, enabled: Boolean) {
    val cores = CoreRegistry.choices()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        cores.forEach { core ->
            val selected = core.id == state.coreId
            Surface(
                shape = RoundedCornerShape(50),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                },
                border = BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                ),
                modifier = Modifier.clickable(enabled = enabled) {
                    Prefs.coreId = core.id
                    AppState.update { it.copy(coreId = core.id) }
                }
            ) {
                Text(
                    text = Texts.coreName(core.id),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun Orb(phase: Phase, accent: Color, onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "orb")
    val ringMillis = if (phase == Phase.Connecting || phase == Phase.Disconnecting) 2_600 else 11_000
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween(ringMillis, easing = LinearEasing)
        ),
        label = "spin"
    )
    // The inner arc counter-rotates 1.6x faster on its own 0..360 cycle. Scaling
    // the outer angle by a fraction instead leaves a gap where the cycle wraps,
    // which reads as a jump once per revolution.
    val counterSpin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween((ringMillis / 1.6f).toInt(), easing = LinearEasing)
        ),
        label = "counterSpin"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            tween(1_900, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val idle = phase == Phase.Off || phase == Phase.Error

    Box(
        modifier = Modifier
            .size(276.dp)
            .graphicsLayer {
                val press = if (pressed) 0.965f else 1f
                val breath = if (phase == Phase.On) pulse else 1f
                scaleX = press * breath
                scaleY = press * breath
            }
            .clickable(
                enabled = phase != Phase.Disconnecting,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val alpha = if (idle) 0.5f else 0.95f

            if (phase != Phase.On) {
                rotate(spin) {
                    drawArc(
                        color = accent.copy(alpha = alpha),
                        startAngle = -90f,
                        sweepAngle = 108f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                rotate(-counterSpin) {
                    drawArc(
                        color = accent.copy(alpha = alpha * 0.55f),
                        startAngle = 40f,
                        sweepAngle = 62f,
                        useCenter = false,
                        topLeft = Offset(center.x - radius * 0.86f, center.y - radius * 0.86f),
                        size = Size(radius * 1.72f, radius * 1.72f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // A thin sweep of light around the glass, then a wide, soft halo,
            // so the orb reads as a lit object rather than a flat button.
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(
                        accent.copy(alpha = 0.05f),
                        accent.copy(alpha = if (idle) 0.35f else 0.8f),
                        accent.copy(alpha = 0.05f)
                    ),
                    center = center
                ),
                radius = radius * 0.88f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.22f),
                        Color(0xFFFFFDF8),
                        Color(0xFFEFE6D5)
                    ),
                    center = Offset(center.x, center.y - radius * 0.38f),
                    radius = radius * 1.05f
                ),
                radius = radius * 0.72f,
                center = center
            )
            drawCircle(
                brush = Brush.verticalGradient(
                                            listOf(Color.White.copy(alpha = 0.60f), Color.Transparent),
                    startY = center.y - radius * 0.72f,
                    endY = center.y
                ),
                radius = radius * 0.70f,
                center = center
            )
            drawCircle(
                color = accent.copy(alpha = 0.38f),
                radius = radius * 0.72f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Icon(
            imageVector = Icons.Rounded.PowerSettingsNew,
            contentDescription = stringResource(R.string.cd_power),
            tint = accent,
            modifier = Modifier.size(56.dp)
        )
    }
}

@Composable
private fun StatusBlock(state: AppState.State, phase: Phase, accent: Color) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(state.connectedAt) {
        while (state.connectedAt > 0L) {
            now = SystemClock.elapsedRealtime()
            delay(1_000)
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = when (phase) {
                Phase.Off -> Texts.ready
                Phase.Connecting -> Texts.connecting
                Phase.Disconnecting -> Texts.disconnecting
                Phase.On -> Texts.connected
                Phase.Error -> Texts.failed
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.2.sp,
            color = accent
        )
        Spacer(Modifier.height(6.dp))
        if (phase == Phase.Error) {
            val detail = StatusText.describe(state.statusCode, state.statusDetail) +
                if (state.diagnosis.isNotBlank()) " · ${state.diagnosis}" else ""
            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
                Spacer(Modifier.height(8.dp))
            }
        }
        if (phase == Phase.On) {
            val endpoint = listOf(state.exitIp, state.exitPlace)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (endpoint.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = endpoint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            val session = buildList {
                if (state.connectMillis > 0L) {
                    add(Texts.connectTook(Texts.duration(state.connectMillis)))
                }
                if (state.connectedAt > 0L) {
                    add(
                        Texts.sessionUptime(
                            Texts.duration((now - state.connectedAt).coerceAtLeast(0L))
                        )
                    )
                }
            }
            if (session.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = session.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
        }
    }
}

/** A quiet line under the picker, for a core that has to explain its reach. */
@Composable
private fun CoreNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 18.dp)
    )
}

/** The Aether relay's state, as a small pill: a dot and where it stands. */
@Composable
private fun RelayChip(relay: AppState.RelayState) {
    // The connecting dot breathes; the other two states are still on purpose.
    val transition = rememberInfiniteTransition(label = "relay")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(900, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "relayPulse"
    )
    val accent = when (relay) {
        RelayState.CONNECTED -> MaterialTheme.colorScheme.primary
        RelayState.STARTING -> MaterialTheme.colorScheme.secondary
        RelayState.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (relay == RelayState.STARTING) pulse else 0.9f))
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = when (relay) {
                    RelayState.CONNECTED -> Texts.relayConnected
                    RelayState.STARTING -> Texts.relayStarting
                    RelayState.OFF -> Texts.relayOff
                },
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
}

@Composable
private fun AccountChip(onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = stringResource(R.string.account_title) + " · " + stringResource(R.string.action_sign_in),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }
}
