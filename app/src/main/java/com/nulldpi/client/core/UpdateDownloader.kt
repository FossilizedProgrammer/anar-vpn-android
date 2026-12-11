package com.nulldpi.client.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object UpdateDownloader {
    sealed interface Status {
        data object Idle : Status

        data class Downloading(val received: Long, val total: Long) : Status {
            val fraction: Float?
                get() = if (total > 0) (received.toFloat() / total).coerceIn(0f, 1f) else null
        }

        /** Downloaded and waiting: the installer has not run (yet). */
        data class Ready(val file: File) : Status

        data object Failed : Status
    }

    var status: Status by mutableStateOf<Status>(Status.Idle)
        private set

    private const val CHUNK = 64 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start(context: Context, release: GithubUpdates.Release) {
        if (status is Status.Downloading) return
        if (release.url.isBlank()) {
            status = Status.Failed
            return
        }
        val app = context.applicationContext
        status = Status.Downloading(0L, release.size)
        scope.launch {
            val file = try {
                fetch(app, release)
            } catch (failure: Exception) {
                AppState.log(
                    "update download failed: ${failure.message ?: failure.javaClass.simpleName}"
                )
                withContext(Dispatchers.Main) { status = Status.Failed }
                return@launch
            }
            withContext(Dispatchers.Main) {
                // Keep the downloaded APK reachable instead of falling back to
                // Idle: hand it to the installer now when the app may install,
                // otherwise ask for that permission and leave the badge on
                // "downloaded — tap to install" so the tap retries the install,
                // not the download.
                status = Status.Ready(file)
                offerInstall(app, file)
            }
        }
    }

    private suspend fun fetch(context: Context, release: GithubUpdates.Release): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, release.file.ifBlank { "update.apk" })
        if (file.length() > 0 && (release.size <= 0 || file.length() == release.size)) {
            return file
        }
        dir.listFiles()?.forEach { if (it != file) it.delete() }
        val part = File(dir, "${file.name}.part")
        val connection = URL(release.url).openConnection(GithubUpdates.proxy()) as HttpURLConnection
        try {
            connection.connectTimeout = 20_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("User-Agent", "SarvVPN")
            connection.setRequestProperty("Accept", "application/octet-stream")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("GitHub HTTP ${connection.responseCode}")
            }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.size
            var received = 0L
            var shown = 0L
            part.outputStream().use { out ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(CHUNK)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        received += read
                        val now = SystemClock.elapsedRealtime()
                        if (now - shown >= 100L) {
                            shown = now
                            publish(Status.Downloading(received, total))
                        }
                    }
                }
            }
            publish(Status.Downloading(received, total))
        } finally {
            connection.disconnect()
        }
        if (!file.delete() && file.exists()) throw IOException("Could not replace ${file.name}")
        if (!part.renameTo(file)) throw IOException("Could not keep ${file.name}")
        return file
    }

    /**
     * Retries the install step for the APK already on disk (the badge's tap in
     * the Ready state). No download happens here: a missing install permission
     * reopens its settings page, a vanished file drops back to Idle so the next
     * tap downloads again.
     */
    fun installReady(context: Context) {
        val ready = status as? Status.Ready ?: return
        val app = context.applicationContext
        if (!ready.file.exists()) {
            status = Status.Idle
            return
        }
        offerInstall(app, ready.file)
    }

    /**
     * Hands [file] to the system installer when allowed (clearing Ready), asks
     * for the unknown-sources permission when not, and stays Ready on failure
     * so the badge can offer the install again instead of a fresh download.
     */
    private fun offerInstall(context: Context, file: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            openInstallSettings(context)
            return
        }
        if (install(context, file)) {
            status = Status.Idle
        } else {
            AppState.log("update installer did not open; badge stays on tap-to-install")
        }
    }

    private fun openInstallSettings(context: Context) {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (failure: Exception) {
            AppState.log(
                "update install settings did not open: ${failure.message ?: failure.javaClass.simpleName}"
            )
        }
    }

    private suspend fun publish(next: Status) {
        withContext(Dispatchers.Main) { status = next }
    }

    private fun install(context: Context, file: File): Boolean = try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (failure: Exception) {
        AppState.log(
            "update install failed: ${failure.message ?: failure.javaClass.simpleName}"
        )
        false
    }
}