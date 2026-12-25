package com.nowshowing.tv.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceSelectionTest {
    private fun direct(server: String) = PlaybackCandidate(server, server, "https://$server/direct")
    private fun converted(server: String) = PlaybackCandidate(server, server, "https://$server/hls", isHls = true, isTranscode = true)
    private var now = 1_000_000L
    private val health = SourceHealth { now }

    @Test fun viewersOrderDecidesBetweenHealthyServers() {
        val ranked = rankCandidates(listOf(direct("b"), converted("a"), direct("a")), listOf("a", "b"), health)
        assertEquals(listOf(direct("a"), converted("a"), direct("b")), ranked)
    }

    @Test fun failedServerGoesLastAndReturnsAfterCooldown() {
        health.failed("a")
        val both = listOf(direct("a"), direct("b"))
        assertEquals("b", rankCandidates(both, listOf("a", "b"), health).first().providerId)
        now += 61_000
        assertEquals("a", rankCandidates(both, listOf("a", "b"), health).first().providerId)
    }

    @Test fun repeatedFailuresCoolDownLongerAndSuccessClearsThem() {
        repeat(3) { health.failed("a") }
        now += 120_000
        assertTrue(health.isCoolingDown("a"))
        health.succeeded("a", 100)
        assertFalse(health.isCoolingDown("a"))
    }

    @Test fun onlyAMuchSlowerServerLosesItsPlace() {
        health.succeeded("a", 900); health.succeeded("b", 100)
        val both = listOf(direct("a"), direct("b"))
        assertEquals("a", rankCandidates(both, listOf("a", "b"), health).first().providerId)
        repeat(10) { health.succeeded("a", 8_000) }
        assertEquals("b", rankCandidates(both, listOf("a", "b"), health).first().providerId)
    }

    @Test fun briefProblemIsRetriedThenAnotherServerIsUsed() {
        val recovery = PlaybackRecovery(listOf(direct("a"), converted("a"), direct("b")))
        assertEquals(RecoveryAction.Retry(1_000), recovery.onFailure(PlaybackProblem.UNREACHABLE))
        assertEquals(RecoveryAction.Retry(3_000), recovery.onFailure(PlaybackProblem.UNREACHABLE))
        assertEquals(RecoveryAction.Switch(direct("b")), recovery.onFailure(PlaybackProblem.UNREACHABLE))
    }

    @Test fun unsupportedFormatUsesTheSameServersConversionEvenWithoutAutoSwitch() {
        val recovery = PlaybackRecovery(listOf(direct("a"), direct("b"), converted("a")), autoSwitch = false)
        assertEquals(RecoveryAction.Switch(converted("a")), recovery.onFailure(PlaybackProblem.UNSUPPORTED))
        assertEquals(RecoveryAction.GiveUp, recovery.onFailure(PlaybackProblem.UNSUPPORTED))
    }

    @Test fun offlineWaitsWithoutUsingUpServers() {
        val recovery = PlaybackRecovery(listOf(direct("a"), direct("b")))
        assertEquals(RecoveryAction.WaitForNetwork, recovery.onFailure(PlaybackProblem.OFFLINE))
        assertEquals(direct("a"), recovery.current)
    }

    @Test fun recoveryAlwaysEnds() {
        PlaybackProblem.entries.filter { it != PlaybackProblem.OFFLINE }.forEach { problem ->
            val recovery = PlaybackRecovery(listOf(direct("a"), converted("a"), direct("b"), converted("b")))
            val steps = generateSequence { recovery.onFailure(problem) }.take(50).indexOfFirst { it == RecoveryAction.GiveUp }
            assertTrue("$problem never gave up", steps in 0..20)
        }
    }

    @Test fun steadyPlaybackRestoresRetries() {
        val recovery = PlaybackRecovery(listOf(direct("a")))
        repeat(2) { recovery.onFailure(PlaybackProblem.UNREACHABLE) }
        recovery.onStable()
        assertEquals(RecoveryAction.Retry(1_000), recovery.onFailure(PlaybackProblem.UNREACHABLE))
    }
}
