package com.nulldpi.client.core

import android.content.Context
import java.io.File
import java.util.concurrent.TimeUnit

object XnpRunner {
    fun workDir(context: Context): File =
        File(context.filesDir, "xnp").apply { mkdirs() }

    fun binary(context: Context): File =
        File(context.applicationInfo.nativeLibraryDir, "libxnp.so")

    fun stateFile(context: Context): File {
        val dir = File(workDir(context), "config/xray-nulldpi").apply { mkdirs() }
        return File(dir, "state.json")
    }

    fun goodFile(context: Context): File {
        val dir = File(workDir(context), "config/xray-nulldpi").apply { mkdirs() }
        return File(dir, "good.txt")
    }

    /**
     * The `xnp test` arguments for the connection mode the user picked on
     * the home screen, so fetching the configs there is judged by the same
     * hops the connection itself will use: Xray-only tests run with no
     * NullDPI hop, Nulldpi + Xray tests run through the chosen strategy.
     * In Nulldpi-only mode there is nothing to test with Xray, and the
     * callers block the fetch/test before they ever get here.
     */
    fun testArgs(): List<String> = when (Prefs.connectionMode) {
        ConnectionMode.XRAY_ONLY -> listOf("test", "--no-nulldpi")
        ConnectionMode.NULLDPI_ONLY -> listOf("test", "--no-nulldpi")
        ConnectionMode.DEFAULT -> listOf(
            "test",
            "--strategy",
            NullDpiStrategies.effective(Prefs.nullDpiStrategy)
        )
    }

    fun run(
        context: Context,
        args: List<String>,
        timeoutMs: Long = 300_000L,
        onLine: (String) -> Unit = {}
    ): Pair<Int, String> {
        val bin = binary(context)
        if (!bin.exists()) {
            return -1 to "libxnp.so not found at ${bin.absolutePath}"
        }
        val wd = workDir(context).apply { mkdirs() }
        val cfg = File(wd, "config").apply { mkdirs() }
        val state = File(wd, "state").apply { mkdirs() }
        val tmp = File(wd, "tmp").apply { mkdirs() }
        val nativeDir = context.applicationInfo.nativeLibraryDir
        val pb = ProcessBuilder(listOf(bin.absolutePath) + args)
            .directory(wd)
            .apply {
                environment()["HOME"] = wd.absolutePath
                environment()["XDG_CONFIG_HOME"] = cfg.absolutePath
                environment()["XDG_STATE_HOME"] = state.absolutePath
                environment()["TMPDIR"] = tmp.absolutePath
                environment()["XNP_XRAY_BIN"] = File(nativeDir, "libxray.so").absolutePath
                environment()["XNP_NULLDPI_BIN"] = File(nativeDir, "libnulldpi.so").absolutePath
            }
            .redirectErrorStream(true)

        return try {
            val proc = pb.start()
            val out = StringBuilder()
            val pump = Thread {
                proc.inputStream.bufferedReader().use { r ->
                    while (true) {
                        val line = r.readLine() ?: break
                        out.append(line).append('\n')
                        onLine(line)
                    }
                }
            }
            pump.isDaemon = true
            pump.start()
            val finished = proc.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                proc.destroyForcibly()
                pump.interrupt()
                return -1 to (out.toString() + "\n[timed out]")
            }
            pump.join(2_000)
            proc.exitValue() to out.toString()
        } catch (t: Throwable) {
            -1 to (t.message ?: t.javaClass.simpleName)
        }
    }

    fun runText(context: Context, args: List<String>, timeoutMs: Long = 300_000L): String =
        run(context, args, timeoutMs).second
}
