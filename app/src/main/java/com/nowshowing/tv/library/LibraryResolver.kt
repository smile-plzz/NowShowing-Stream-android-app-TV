package com.nowshowing.tv.library

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout

data class ResolvedTitle(
    val candidates: List<PlaybackCandidate>,
    /** Providers that could not be asked, so the message can say "unavailable" instead of "not found". */
    val unreachable: List<String>
)

/** Asks every provider at once and returns what they have, best first. */
class LibraryResolver(
    private val providers: () -> List<PlaybackProvider>,
    private val health: SourceHealth = sharedHealth,
    private val elapsed: () -> Long = SystemClock::elapsedRealtime
) {
    constructor(context: Context) : this(configuredProviders(LibraryServerStore(context)))

    fun mayHave(request: TitleRequest): Boolean = providers().any { it.mayHave(request) }

    suspend fun resolve(request: TitleRequest, preferredProvider: String? = null): ResolvedTitle = coroutineScope {
        val asked = providers().filter { it.mayHave(request) }
        val answers = asked.map { provider ->
            async {
                val started = elapsed()
                try {
                    val found = withTimeout(TIMEOUT_MS) { provider.find(request) }
                    health.succeeded(provider.id, elapsed() - started)
                    found
                } catch (e: Exception) {
                    // A timeout is a CancellationException too, but it only concerns this provider.
                    if (e is CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                    health.failed(provider.id)
                    null
                }
            }
        }.awaitAll()
        ResolvedTitle(
            candidates = rankCandidates(answers.filterNotNull().flatten(), asked.map { it.id }, health, preferredProvider),
            unreachable = asked.zip(answers).filter { it.second == null }.map { it.first.name }
        )
    }

    fun reportFailure(providerId: String) = health.failed(providerId)

    companion object {
        private const val TIMEOUT_MS = 12_000L
        private val sharedHealth = SourceHealth()

        /** Read on every lookup, so a server added in Settings is used at once. */
        private fun configuredProviders(store: LibraryServerStore): () -> List<PlaybackProvider> =
            { store.servers().map { JellyfinProvider(it, store.deviceId) } + ArchiveProvider() }
    }
}
