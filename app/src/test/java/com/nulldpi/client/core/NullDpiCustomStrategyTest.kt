package com.nulldpi.client.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The tuner measures a set of chains the picker does not ship. A chain the
 * engine's parser rejects would be silently dropped at tune time and the user
 * would never see why, so every generated id is checked against the same
 * validator the app uses for a typed strategy.
 */
class NullDpiCustomStrategyTest {
    @Test
    fun everyGeneratedChainIsOneTheEngineAccepts() {
        assertTrue("no chains generated", NullDpiStrategies.custom.isNotEmpty())
        NullDpiStrategies.custom.forEach { choice ->
            assertNull("${choice.id} does not parse", NullDpiStrategies.problemWith(choice.id))
            assertFalse("${choice.id} is already in the picker", choice.id in NullDpiStrategies.choices.map { it.id })
            assertFalse("${choice.id} needs raw packets", choice.id.startsWith("fake"))
        }
    }

    @Test
    fun allChoicesAndLabelsCoverTheChains() {
        val all = NullDpiStrategies.allChoices.map { it.id }.toSet()
        NullDpiStrategies.custom.forEach { assertTrue("${it.id} missing", it.id in all) }
        assertEquals("OOB + TLS record split", NullDpiStrategies.label("oob:+sni/tlsrec:+sni"))
        assertEquals("unknown-chain", NullDpiStrategies.label("unknown-chain"))
    }
}
