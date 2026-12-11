package com.nulldpi.client.core

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Finds the reshape that gets through the network this phone is on, and keeps
 * it as the default for both roles the core plays.
 *
 * Each candidate gets its own copy of the engine on a port of its own — never
 * the ports the app itself dials — and is judged by the sites in
 * [NullDpiStrategies.targets]. Every run also asks [NullDpiStrategies.control],
 * a site this link does not filter: when the control opens and the targets do
 * not, the core and its resolver are working and the link blocks the targets by
 * address, which no other handshake shape is going to change. That distinction
 * is carried in the report so the sheet can say which of the two happened
 * instead of blaming the strategies for both.
 *
 * A candidate is only worth keeping when it opens both YouTube and Facebook —
 * the two sites this whole reshaping exists for — so [green] is stricter than
 * "opened anything": every candidate is still measured and scored over all
 * six targets, but the ones that only opened WhatsApp or Reddit never turn a
 * row green on their own. A run that found no such candidate keeps whatever
 * the setting already said.
 */
object NullDpiTuner {
    data class Outcome(
        val strategy: String,
        val reached: Int,
        val total: Int,
        val millis: Long,
        val control: Boolean,
        val youtube: Boolean = false,
        val facebook: Boolean = false
    ) {
        /** The verdict that matters: this shape lets YouTube and Facebook through. */
        val opensBoth: Boolean get() = youtube && facebook
    }

    /**
     * How far a run has got: [done] of [total] candidates finished, the last
     * one being [strategy]. Posted to the main thread as each candidate ends,
     * so the sheet can show a moving bar instead of a spinner and a guess.
     */
    data class Progress(val done: Int, val total: Int, val strategy: String)

    /**
     * [green] holds every candidate that opens both YouTube and Facebook,
     * fastest first (then most of the test sites opened), and [best] is the
     * top of that list: the chain the caller saves so the next connection
     * starts from the suggestion instead of the default.
     */
    data class Report(
        val green: List<Outcome>,
        val tried: List<Outcome>,
        val baseline: String,
        val controlOpened: Boolean,
        val best: String? = green.firstOrNull()?.strategy
    )

    /**
     * [onProgress] runs on the main thread after every finished candidate;
     * [onFinished] runs there once the whole list is measured.
     */
    fun run(
        context: Context,
        onProgress: ((Progress) -> Unit)? = null,
        onFinished: ((Report) -> Unit)? = null
    ): Report {
        val app = context.applicationContext
        val baseline = NullDpiStrategies.effective(Prefs.nullDpiStrategy)
        // The chains are tested next to the shipped list: the winner is saved
        // as the custom strategy for the next run.
        val candidates = (listOf(baseline) + NullDpiStrategies.allChoices.map { it.id })
            .map { it.trim() }
            .distinct()
        val binary = NullDpiRunner.binary(app)
        val workDir = File(app.filesDir, "nulldpi").apply { mkdirs() }
        if (!binary.exists()) {
            return Report(emptyList(), emptyList(), baseline, false)
                .also { report -> onFinished?.let { Handler(Looper.getMainLooper()).post { it(report) } } }
        }

        val outcomes = Collections.synchronizedList(mutableListOf<Outcome>())
        val done = AtomicInteger(0)
        val total = candidates.size
        val pool = Executors.newFixedThreadPool(PARALLEL)
        try {
            candidates.forEachIndexed { index, strategy ->
                pool.execute {
                    runCatching { measure(binary, workDir, FIRST_PORT + index, strategy) }
                        .getOrNull()
                        ?.let { outcomes.add(it) }
                    val finished = done.incrementAndGet()
                    AppState.log("nulldpi tune: $finished/$total ($strategy)")
                    onProgress?.let { report ->
                        Handler(Looper.getMainLooper())
                            .post { report(Progress(finished, total, strategy)) }
                    }
                }
            }
            pool.shutdown()
            pool.awaitTermination(TUNE_TIMEOUT_MINUTES, TimeUnit.MINUTES)
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
        } finally {
            pool.shutdownNow()
        }

        val tried = outcomes.toList().sortedWith(
            compareByDescending<Outcome> { it.reached }.thenBy { it.millis }
        )
        val green = greenOf(tried)
        AppState.log(
            "nulldpi tune: control=" + (tried.any { it.control }) + " " +
                tried.joinToString { "${it.strategy}=${it.reached}/${it.total}" }
        )
        return Report(green, tried, baseline, tried.any { it.control })
            .also { report -> onFinished?.let { Handler(Looper.getMainLooper()).post { it(report) } } }
    }

    private fun measure(binary: File, workDir: File, port: Int, strategy: String): Outcome? {
        val process = NullDpiRunner.start(binary, workDir, port, strategy) ?: return null
        return try {
            if (!NullDpiRunner.awaitReady(port, process)) return null
            var reached = 0
            var millis = 0L
            var youtube = false
            var facebook = false
            NullDpiStrategies.targets.forEach { target ->
                val took = SocksProbe.tlsHandshake(port, target.host, target.port, TARGET_TIMEOUT_MS)
                if (took != null) {
                    reached++
                    millis += took
                    when (target.host) {
                        YOUTUBE_HOST -> youtube = true
                        FACEBOOK_HOST -> facebook = true
                    }
                }
            }
            val control = SocksProbe.tlsHandshake(
                port, NullDpiStrategies.control.host, NullDpiStrategies.control.port, TARGET_TIMEOUT_MS
            ) != null
            Outcome(strategy, reached, NullDpiStrategies.targets.size, millis, control, youtube, facebook)
        } finally {
            EngineProc.shutdown(process, { AppState.log("nulldpi tune: $it") }, "nulldpi")
        }
    }

    /**
     * The candidates worth keeping: opening YouTube alone, Facebook alone or
     * one of the other test sites is not the same as opening the pair the
     * reshaping is for, so only [Outcome.opensBoth] counts here. Fastest
     * first, then the most test sites opened, so [Report.best] is the shape
     * that proved itself quickest.
     */
    fun greenOf(tried: List<Outcome>): List<Outcome> =
        tried.filter { it.opensBoth }
            .sortedWith(compareBy<Outcome> { it.millis }.thenByDescending { it.reached })

    private const val YOUTUBE_HOST = "www.youtube.com"
    private const val FACEBOOK_HOST = "www.facebook.com"

    /**
     * Six sites, each with a real handshake on a phone link: three seconds was
     * shorter than the core's own DoH budget, so a shape that works but resolves
     * slowly was recorded as one that never opened anything.
     */
    private const val TARGET_TIMEOUT_MS = 7_000
    private const val PARALLEL = 3
    private const val FIRST_PORT = 10830
    private const val TUNE_TIMEOUT_MINUTES = 3L
}
