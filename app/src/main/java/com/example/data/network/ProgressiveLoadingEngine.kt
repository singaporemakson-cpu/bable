package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Five-stage progressive loading state:
 * Stage 1: Layout shell immediately visible
 * Stage 2: Cached content rendered immediately (if available)
 * Stage 3: Skeleton placeholders shown where data is unavailable
 * Stage 4: Asynchronous fetch with request deduplication & cancellation
 * Stage 5: Smooth replacement with fresh content or retryable error state
 */
sealed interface ProgressiveState<out T> {
    data object Idle : ProgressiveState<Nothing>
    data class Loading<T>(val cached: T? = null) : ProgressiveState<T>
    data class Ready<T>(val data: T, val isFromCache: Boolean = false) : ProgressiveState<T>
    data class Error<T>(val message: String, val cached: T? = null) : ProgressiveState<T>

    val dataOrNull: T?
        get() = when (this) {
            is Ready -> data
            is Loading -> cached
            is Error -> cached
            Idle -> null
        }

    val isLoading: Boolean get() = this is Loading
}

/**
 * Development-only network latency and failure simulation profiles.
 * Never surfaced in release builds (gated behind BuildConfig.DEBUG).
 */
enum class NetworkSimulationProfile(
    val label: String,
    val description: String,
    val latencyMs: Long,
) {
    FAST("Fast", "Snappy 90ms responses", 90L),
    NORMAL("Normal", "Realistic 380ms mobile sync", 380L),
    SLOW("Slow 3G", "1.5s latency to inspect skeletons", 1500L),
    CACHED("Cached", "Instant cache hit without network wait", 0L),
    FAIL_ONCE("Fail & Retry", "Fails first load, succeeds on Retry", 420L),
    OFFLINE("Offline", "Simulates disconnected device", 200L),
}

enum class ConnectivityBannerState {
    ONLINE,
    SLOW,
    OFFLINE,
}

/**
 * Real Android ConnectivityManager observer combined with dev-only simulation overrides,
 * request deduplication, cache tracking, and deterministic failure-retry handling.
 */
class ProgressiveLoadingEngine(context: Context) {

    private val _systemOnline = MutableStateFlow(true)
    val systemOnline: StateFlow<Boolean> = _systemOnline.asStateFlow()

    private val _devProfile = MutableStateFlow(NetworkSimulationProfile.NORMAL)
    val devProfile: StateFlow<NetworkSimulationProfile> = _devProfile.asStateFlow()

    private val inFlightKeys = ConcurrentHashMap.newKeySet<String>()
    private val visitedCacheKeys = ConcurrentHashMap.newKeySet<String>()
    private val failedOnceKeys = ConcurrentHashMap.newKeySet<String>()

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _systemOnline.value = true
        }

        override fun onLost(network: Network) {
            _systemOnline.value = checkCurrentlyConnected()
        }
    }

    init {
        _systemOnline.value = checkCurrentlyConnected()
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, networkCallback)
        }
    }

    private fun checkCurrentlyConnected(): Boolean {
        return runCatching {
            val cm = connectivityManager ?: return true
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    fun setDevProfile(profile: NetworkSimulationProfile) {
        _devProfile.value = profile
        if (profile == NetworkSimulationProfile.FAIL_ONCE) {
            failedOnceKeys.clear()
        }
    }

    fun clearCaches() {
        visitedCacheKeys.clear()
        failedOnceKeys.clear()
    }

    fun isCached(key: String): Boolean = key in visitedCacheKeys

    fun effectiveConnectivity(): ConnectivityBannerState {
        return when {
            !_systemOnline.value || _devProfile.value == NetworkSimulationProfile.OFFLINE ->
                ConnectivityBannerState.OFFLINE
            _devProfile.value == NetworkSimulationProfile.SLOW ->
                ConnectivityBannerState.SLOW
            else -> ConnectivityBannerState.ONLINE
        }
    }

    /**
     * Executes a progressive fetch with deduplication, cancellation safety, cache awareness,
     * and deterministic dev-mode simulation.
     */
    suspend fun <T> executeProgressive(
        requestKey: String,
        cachedData: T?,
        forceRefresh: Boolean = false,
        onState: (ProgressiveState<T>) -> Unit,
        loader: suspend () -> T,
    ) {
        // Avoid duplicate concurrent calls for the same resource key
        if (!inFlightKeys.add(requestKey)) return

        try {
            val profile = _devProfile.value
            val hasCache = cachedData != null && (requestKey in visitedCacheKeys || profile == NetworkSimulationProfile.CACHED)

            // Instant cache path
            if (profile == NetworkSimulationProfile.CACHED && cachedData != null && !forceRefresh) {
                visitedCacheKeys.add(requestKey)
                onState(ProgressiveState.Ready(cachedData, isFromCache = true))
                return
            }

            // Stage 2 & 3: Show cached content or skeleton immediately
            onState(ProgressiveState.Loading(cached = if (hasCache) cachedData else null))

            if (profile.latencyMs > 0L) {
                delay(profile.latencyMs)
            }

            // Offline handling: gracefully fall back to cache or show retryable offline error
            if (!_systemOnline.value || profile == NetworkSimulationProfile.OFFLINE) {
                onState(
                    ProgressiveState.Error(
                        message = "You're offline. Showing cached data when available.",
                        cached = if (hasCache) cachedData else null,
                    ),
                )
                return
            }

            // Deterministic Fail-Once-Then-Retry simulation
            if (profile == NetworkSimulationProfile.FAIL_ONCE && failedOnceKeys.add(requestKey)) {
                onState(
                    ProgressiveState.Error(
                        message = "Couldn't sync right now. Tap Retry to try again.",
                        cached = if (hasCache) cachedData else null,
                    ),
                )
                return
            }

            val fresh = loader()
            visitedCacheKeys.add(requestKey)
            onState(ProgressiveState.Ready(fresh, isFromCache = false))
        } catch (ce: CancellationException) {
            // Respect structured coroutine cancellation when navigating away
            throw ce
        } catch (t: Throwable) {
            onState(
                ProgressiveState.Error(
                    message = t.message ?: "Unable to load right now.",
                    cached = cachedData,
                ),
            )
        } finally {
            inFlightKeys.remove(requestKey)
        }
    }

    fun release() {
        runCatching {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        }
    }
}
