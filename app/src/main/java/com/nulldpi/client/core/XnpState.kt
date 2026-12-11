package com.nulldpi.client.core

import android.content.Context
import org.json.JSONObject
import java.io.File

data class XnpStrategy(
    val name: String,
    val works: Boolean,
    val reached: Int,
    val total: Int,
    val latencyMs: Long,
    val error: String = ""
)

data class XnpConfig(
    val key: String,
    val uri: String,
    val remark: String = "",
    val protocol: String = "",
    val server: String = "",
    val port: Int = 0,
    val good: Boolean = false,
    val pingMs: Long = 0,
    val delayMs: Long = 0,
    val speedMbps: Double = 0.0,
    val targets: Map<String, Boolean> = emptyMap(),
    val source: String = ""
) {
    /**
     * The one fixed yardstick the config list colours by: at or above this
     * measured download speed a config reads as fast. It is a constant, not
     * derived from whatever the current batch happened to score, so the same
     * speed means the same colour on every refresh, on every network.
     */
    val fast: Boolean
        get() = speedMbps >= FAST_SPEED_MBPS

    companion object {
        /** Mbits/sec, as measured by the speed stage of `xnp test`. */
        const val FAST_SPEED_MBPS = 5.0
    }
}

data class XnpSubscription(
    val url: String,
    val count: Int = 0,
    val error: String = ""
)

data class XnpState(
    val strategy: String = "",
    val strategies: List<XnpStrategy> = emptyList(),
    val configs: List<XnpConfig> = emptyList(),
    val subscriptions: List<XnpSubscription> = emptyList()
) {
    val workingStrategies: List<XnpStrategy>
        get() = strategies.filter { it.works }.sortedWith(
            compareByDescending<XnpStrategy> { it.reached }.thenBy { it.latencyMs }
        )
    val goodConfigs: List<XnpConfig>
        get() = configs.filter { it.good }.sortedWith(
            compareByDescending<XnpConfig> { it.speedMbps }.thenBy { it.delayMs }
        )
}

object XnpStateLoader {
    /**
     * The app's built-in feed, kept in the Go core (AppSubscriptionURL).
     * It is fetched on every refresh but must never show up as one of the
     * user's own subscriptions in the list.
     */
    const val APP_SUBSCRIPTION_URL =
        "https://raw.githubusercontent.com/FossilizedProgrammer/anar-vpn/refs/heads/main/good.txt"

    fun load(context: Context): XnpState {
        val file = XnpRunner.stateFile(context)
        if (!file.exists()) return XnpState()
        return try {
            val text = file.readText()
            val root = JSONObject(text)
            val settings = root.optJSONObject("settings")
            val strategy = settings?.optString("strategy", "") ?: ""
            val strategies = mutableListOf<XnpStrategy>()
            val sArr = root.optJSONArray("strategies")
            if (sArr != null) {
                for (i in 0 until sArr.length()) {
                    val o = sArr.getJSONObject(i)
                    strategies += XnpStrategy(
                        name = o.optString("name"),
                        works = o.optBoolean("works"),
                        reached = o.optInt("reached"),
                        total = o.optInt("total"),
                        latencyMs = o.optLong("latency_ms"),
                        error = o.optString("error", "")
                    )
                }
            }
            val configs = mutableListOf<XnpConfig>()
            val cArr = root.optJSONArray("configs")
            if (cArr != null) {
                for (i in 0 until cArr.length()) {
                    val o = cArr.getJSONObject(i)
                    val targets = mutableMapOf<String, Boolean>()
                    val tObj = o.optJSONObject("targets")
                    if (tObj != null) {
                        val keys = tObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            targets[k] = tObj.optBoolean(k)
                        }
                    }
                    configs += XnpConfig(
                        key = o.optString("key"),
                        uri = o.optString("uri"),
                        remark = o.optString("remark", ""),
                        protocol = o.optString("protocol", ""),
                        server = o.optString("server", ""),
                        port = o.optInt("port"),
                        good = o.optBoolean("good"),
                        pingMs = o.optLong("ping_ms"),
                        delayMs = o.optLong("delay_ms"),
                        speedMbps = o.optDouble("speed_mbps"),
                        targets = targets,
                        source = o.optString("source", "")
                    )
                }
            }
            val subs = mutableListOf<XnpSubscription>()
            val subArr = root.optJSONArray("subscriptions")
            if (subArr != null) {
                for (i in 0 until subArr.length()) {
                    val o = subArr.getJSONObject(i)
                    val url = o.optString("url")
                    // Hide the built-in feed: it is internal plumbing, not a
                    // subscription the user added.
                    if (url.equals(APP_SUBSCRIPTION_URL, ignoreCase = true)) continue
                    subs += XnpSubscription(
                        url = url,
                        count = o.optInt("count"),
                        error = o.optString("error", "")
                    )
                }
            }
            XnpState(strategy = strategy, strategies = strategies, configs = configs, subscriptions = subs)
        } catch (t: Throwable) {
            XnpState()
        }
    }
}
