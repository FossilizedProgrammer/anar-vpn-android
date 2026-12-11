package com.nulldpi.client.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The tuner's green mark has to mean "opens YouTube AND Facebook" — the pair
 * the reshaping exists for — not merely "opened something". These are pure
 * checks over [NullDpiTuner.greenOf] classification on synthetic outcomes.
 */
class NullDpiTunerGreenTest {

    private fun outcome(
        strategy: String,
        reached: Int = 6,
        millis: Long = 100L,
        youtube: Boolean = false,
        facebook: Boolean = false
    ) = NullDpiTuner.Outcome(
        strategy = strategy,
        reached = reached,
        total = 6,
        millis = millis,
        control = true,
        youtube = youtube,
        facebook = facebook
    )

    @Test
    fun onlyThePairCountsAsGreen() {
        val both = outcome("both", reached = 2, youtube = true, facebook = true)
        val youtubeOnly = outcome("yt-only", reached = 6, millis = 10L, youtube = true, facebook = false)
        val facebookOnly = outcome("fb-only", reached = 5, millis = 10L, youtube = false, facebook = true)
        val otherSites = outcome("others", reached = 4, millis = 10L, youtube = false, facebook = false)

        assertEquals(listOf(both), NullDpiTuner.greenOf(listOf(youtubeOnly, otherSites, facebookOnly, both)))
    }

    @Test
    fun fastestOfThePairComesFirst() {
        val slow = outcome("slow", reached = 4, millis = 900L, youtube = true, facebook = true)
        val fast = outcome("fast", reached = 2, millis = 100L, youtube = true, facebook = true)

        assertEquals(listOf("fast", "slow"),
            NullDpiTuner.greenOf(listOf(slow, fast)).map { it.strategy })
    }

    @Test
    fun noPairMeansNoGreen() {
        val tried = listOf(
            outcome("a", reached = 3, youtube = true, facebook = false),
            outcome("b", reached = 3, youtube = false, facebook = true)
        )

        assertTrue(NullDpiTuner.greenOf(tried).isEmpty())
    }

    @Test
    fun outcomesWithoutSiteFlagsNeverOpenBoth() {
        // The two-argument constructor back-compat path defaults both flags off,
        // and is not green on its own.
        val legacy = NullDpiTuner.Outcome("legacy", reached = 6, total = 6, millis = 10L, control = true)

        assertEquals(false, legacy.opensBoth)
    }
}
