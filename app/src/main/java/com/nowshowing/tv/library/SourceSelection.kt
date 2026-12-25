package com.nowshowing.tv.library

/** What is remembered about a provider between attempts. */
data class ProviderHealth(val failures: Int = 0, val lastFailureAt: Long = 0, val responseMs: Long? = null)

/**
 * Remembers how providers behaved in this session. A provider that fails is moved to the back for a while,
 * longer after repeated failures, and is never removed: it may be the only one that has the title.
 */
class SourceHealth(private val clock: () -> Long = System::currentTimeMillis) {
    private val health = HashMap<String, ProviderHealth>()

    @Synchronized fun succeeded(providerId: String, responseMs: Long) {
        val previous = health[providerId]?.responseMs
        // Smoothed, so one slow answer does not reorder the viewer's servers.
        val smoothed = if (previous == null) responseMs else (previous * 3 + responseMs) / 4
        health[providerId] = ProviderHealth(responseMs = smoothed)
    }

    @Synchronized fun failed(providerId: String) {
        val previous = health[providerId] ?: ProviderHealth()
        health[providerId] = previous.copy(failures = previous.failures + 1, lastFailureAt = clock())
    }

    @Synchronized fun isCoolingDown(providerId: String): Boolean {
        val state = health[providerId] ?: return false
        if (state.failures == 0) return false
        val wait = COOLDOWN_MS * minOf(state.failures, MAX_COOLDOWN_STEPS)
        return clock() - state.lastFailureAt < wait
    }

    @Synchronized fun responseMs(providerId: String): Long? = health[providerId]?.responseMs

    private companion object {
        const val COOLDOWN_MS = 60_000L
        const val MAX_COOLDOWN_STEPS = 10
    }
}

/**
 * Working providers first, then the viewer's own order, then the faster answer. Speed only separates
 * providers by a wide margin, so results do not shuffle between visits.
 */
fun rankCandidates(
    candidates: List<PlaybackCandidate>,
    providerOrder: List<String>,
    health: SourceHealth,
    preferredProvider: String? = null
): List<PlaybackCandidate> = candidates.sortedWith(
    compareBy<PlaybackCandidate> { it.providerId != preferredProvider }
        .thenBy { health.isCoolingDown(it.providerId) }
        .thenBy { (health.responseMs(it.providerId) ?: 0L) / SPEED_STEP_MS }
        .thenBy { providerOrder.indexOf(it.providerId).let { index -> if (index < 0) Int.MAX_VALUE else index } }
        .thenBy { it.isTranscode }
)

private const val SPEED_STEP_MS = 1_500L

sealed interface RecoveryAction {
    data class Retry(val delayMs: Long) : RecoveryAction
    data class Switch(val candidate: PlaybackCandidate) : RecoveryAction
    data object WaitForNetwork : RecoveryAction
    data object GiveUp : RecoveryAction
}

/**
 * Decides what happens after a failure. Brief problems are retried with growing delays, permanent ones move
 * on at once, and every candidate is tried at most once, so nothing loops.
 */
class PlaybackRecovery(
    candidates: List<PlaybackCandidate>,
    private val autoSwitch: Boolean = true,
    private val delaysMs: List<Long> = listOf(1_000, 3_000)
) {
    private val remaining = candidates.toMutableList()
    private var retries = 0

    var current: PlaybackCandidate? = remaining.removeFirstOrNull()
        private set

    /** Playback has been steady, so a later hiccup gets the full set of retries again. */
    fun onStable() { retries = 0 }

    fun onFailure(problem: PlaybackProblem): RecoveryAction {
        if (problem == PlaybackProblem.OFFLINE) return RecoveryAction.WaitForNetwork
        val allowed = when (problem) {
            PlaybackProblem.UNREACHABLE -> delaysMs.size
            PlaybackProblem.TIMEOUT -> 1 // Already cost the viewer a long wait.
            else -> 0
        }
        if (retries < allowed) return RecoveryAction.Retry(delaysMs[retries++])
        val failed = current ?: return RecoveryAction.GiveUp
        val sameProvider = remaining.firstOrNull { it.providerId == failed.providerId }
        val next = if (problem == PlaybackProblem.UNSUPPORTED && sameProvider != null) {
            sameProvider // Only the format was wrong; that server's transcode is the closest match.
        } else {
            // The server itself is in trouble, so its other addresses are not worth trying.
            if (problem != PlaybackProblem.UNSUPPORTED) remaining.removeAll { it.providerId == failed.providerId }
            remaining.firstOrNull().takeIf { autoSwitch }
        } ?: return RecoveryAction.GiveUp
        remaining.remove(next)
        current = next
        retries = 0
        return RecoveryAction.Switch(next)
    }
}
