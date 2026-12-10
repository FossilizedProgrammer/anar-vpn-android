package com.nulldpi.client.core

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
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
    fun compareVersionsIdentifiesOlderVersions() {
        assertTrue(GithubUpdates.compareVersions("1.9.0", "1.10.0") < 0)
        assertTrue(GithubUpdates.compareVersions("1.99.99", "2.0.0") < 0)
        assertTrue(GithubUpdates.compareVersions("1.2.9", "1.2.10") < 0)
    }

    @Test
    fun compareVersionsRejectsInvalidVersionsOnEitherSide() {
        listOf("", "1", "1.2", "1.2.3.4", "v1.2.3", "1.2.x", "-1.2.3", "1.2.3-beta", " 1.2.3")
            .forEach { invalid ->
                expectFailure<IllegalArgumentException> {
                    GithubUpdates.compareVersions(invalid, "1.2.3")
                }
                expectFailure<IllegalArgumentException> {
                    GithubUpdates.compareVersions("1.2.3", invalid)
                }
            }
    }

    @Test
    fun compareVersionsRejectsOverflowInEveryComponent() {
        listOf("9223372036854775808.0.0", "0.9223372036854775808.0", "0.0.9223372036854775808")
            .forEach { overflow ->
                expectFailure<NumberFormatException> {
                    GithubUpdates.compareVersions(overflow, "1.2.3")
                }
                expectFailure<NumberFormatException> {
                    GithubUpdates.compareVersions("1.2.3", overflow)
                }
            }
    }

    @Test
    fun compareVersionsSupportsLongComponentsWithoutSubtractionOverflow() {
        assertTrue(GithubUpdates.compareVersions("9223372036854775807.0.0", "0.0.0") > 0)
        assertTrue(GithubUpdates.compareVersions("0.0.0", "9223372036854775807.0.0") < 0)
    }

    @Test
    fun releaseTagsWithAndWithoutVAreAccepted() {
        listOf("1.10.0" to "1.10.0", "v1.10.0" to "1.10.0").forEach { (tag, version) ->
            assertEquals(
                listOf(GithubUpdates.Release(version, tag)),
                candidates(release(tag = tag, prerelease = false))
            )
        }
    }

    @Test
    fun draftsAndPrereleasesAreIgnored() {
        assertTrue(
            candidates(
                release(tag = "v1.10.0", prerelease = false, draft = true),
                release(tag = "v1.11.0", prerelease = true),
                release(tag = "1.12.0", prerelease = true)
            ).isEmpty()
        )
    }

    @Test
    fun unrelatedTagsAreIgnored() {
        listOf(
            "nightly",
            "latest",
            "release-1.10.0",
            "V1.10.0",
            "v1.10",
            "v1.10.0.1",
            "v1.10.0-beta"
        ).forEach { tag ->
            assertTrue(tag, candidates(release(tag = tag, prerelease = false)).isEmpty())
        }
    }

    @Test
    fun everyStableReleaseIsReturned() {
        assertEquals(
            listOf(
                GithubUpdates.Release("1.11.0", "v1.11.0"),
                GithubUpdates.Release("1.10.0", "1.10.0")
            ),
            candidates(
                release(tag = "v1.11.0", prerelease = false),
                release(tag = "1.10.0", prerelease = false)
            )
        )
    }

    @Test
    fun emptyReleaseListHasNoCandidates() {
        assertTrue(candidates().isEmpty())
    }

    @Test
    fun releasePageIsBuiltFromTheProjectRepository() {
        val accepted = candidates(
            release(tag = "v1.10.0", prerelease = false)
                .put("html_url", "https://evil.example/download")
        )
        assertEquals(
            listOf(GithubUpdates.Release("1.10.0", "v1.10.0")),
            accepted
        )
        assertEquals(
            "https://github.com/FossilizedProgrammer/anar-vpn-android/releases/tag/v1.10.0",
            accepted.single().page
        )
        assertTrue(GithubUpdates.REPO_PAGE.endsWith("/FossilizedProgrammer/anar-vpn-android"))
        assertEquals("${GithubUpdates.REPO_PAGE}/releases", GithubUpdates.RELEASES_PAGE)
    }

    @Test
    fun malformedJsonThrowsInsteadOfReturningSuccessfulEmptyResult() {
        listOf("", "not JSON", "[{", "{}", "null", "[null]", "[1]").forEach { json ->
            expectFailure<JSONException> {
                GithubUpdates.candidates(json)
            }
        }
    }

    @Test
    fun missingTagNameThrows() {
        expectFailure<JSONException> {
            candidates(release().apply { remove("tag_name") })
        }
    }

    @Test
    fun overflowingReleaseVersionThrowsInsteadOfBecomingCandidate() {
        expectFailure<NumberFormatException> {
            candidates(release(tag = "v9223372036854775808.0.0", prerelease = false))
        }
    }

    private fun candidates(vararg releases: JSONObject): List<GithubUpdates.Release> =
        GithubUpdates.candidates(JSONArray(releases.toList()).toString())

    private fun release(
        tag: String = "v1.10.0",
        prerelease: Boolean = false,
        draft: Boolean = false
    ): JSONObject = JSONObject()
        .put("tag_name", tag)
        .put("prerelease", prerelease)
        .put("draft", draft)

    private inline fun <reified T : Throwable> expectFailure(block: () -> Unit) {
        try {
            block()
        } catch (failure: Throwable) {
            if (failure is T) return
            throw AssertionError("Expected ${T::class.java.name}, got ${failure.javaClass.name}", failure)
        }
        throw AssertionError("Expected ${T::class.java.name} to be thrown")
    }
}
