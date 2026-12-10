package com.nulldpi.client.core

object CoreRegistry {
    private val cores = LinkedHashMap<String, VpnCore>()

    fun register(core: VpnCore) {
        cores[core.id] = core
    }

    fun all(): List<VpnCore> = cores.values.toList()

    /** Every registered core. Sarvl ships with NullDPI as its only tunnel. */
    fun choices(): List<VpnCore> = all()

    /** The first registered core, for an empty saved selection. */
    fun fallback(): VpnCore? = all().firstOrNull()

    fun get(id: String?): VpnCore = cores[id] ?: cores.values.firstOrNull()
        ?: error("no core registered")

    fun default(): VpnCore = get(null)
}
