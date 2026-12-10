package com.nulldpi.client

import android.app.Application
import com.nulldpi.client.core.AppState
import com.nulldpi.client.core.CaBundle
import com.nulldpi.client.core.CoreRegistry
import com.nulldpi.client.core.CrashGuard
import com.nulldpi.client.core.GithubUpdates
import com.nulldpi.client.core.LogRetention
import com.nulldpi.client.core.NetworkMonitor
import com.nulldpi.client.core.NullDpiCore
import com.nulldpi.client.core.Prefs

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashGuard.install()
        LogRetention.sweep(filesDir)
        CaBundle.prepare(this)
        Prefs.init(this)
        com.nulldpi.client.core.XnpRunner.ensureBundledState(this)
        CoreRegistry.register(NullDpiCore())
        CoreRegistry.all().forEach { core ->
            runCatching { core.init(this) }
                .onFailure { AppState.log("core ${core.id} init failed: ${it.message ?: it.javaClass.simpleName}") }
        }
        restoreSettings()
        NetworkMonitor.start(this)
        GithubUpdates.autoCheck()
    }

    private fun restoreSettings() {
        val dialer = Prefs.dialerMode
        val stored = CoreRegistry.get(Prefs.coreId.ifBlank { null })
        val core = if (stored in CoreRegistry.choices()) {
            stored
        } else {
            CoreRegistry.fallback() ?: stored
        }
        if (Prefs.coreId != core.id) {
            Prefs.coreId = core.id
        }
        AppState.update {
            it.copy(
                mode = Prefs.mode,
                coreId = core.id,
                shareLan = Prefs.shareLan,
                dialer = dialer
            )
        }
    }
}
