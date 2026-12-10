package com.ffvpn.client.core

import com.nulldpi.client.core.GithubUpdates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GithubUpdatesTest {
    @Test
    fun compareVersionsComparesComponentsNumerically() {
        assertTrue(GithubUpdates.compareVersions("1.10.0", "1.9.0") > 0)
        assertTrue(GithubUpdates.compareVersions("2.0.0", "1.99.99") > 0)
        assertTrue(GithubUpdates.compareVersions("1.2.10", "1.2.9") > 0)
    }

    @Test
    fun compareVersionsReturnsZeroForEqualVersions() {
        assertEquals(0, GithubUpdates.compareVersions("1.10.0", "1.10.0"))
        assertEquals(0, GithubUpdates.compareVersions("0.0.0", "0.0.0"))
    }

    @Test
    fun repoPagePointsToAnar() {
        assertTrue(GithubUpdates.REPO_PAGE.endsWith("/FossilizedProgrammer/anar-vpn-android"))
        assertEquals("${GithubUpdates.REPO_PAGE}/releases", GithubUpdates.RELEASES_PAGE)
    }
}