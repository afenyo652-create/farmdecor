package com.farmdecor.app

import kotlin.math.*

/** Filters noisy Android location updates before they become saved plot boundary points. */
class GpsBoundaryRecorder(
    private val maxAccuracyMetres: Float = 15f,
    private val minDistanceMetres: Double = 2.5,
    private val minIntervalMillis: Long = 3_000L,
    private val maxWalkingSpeedMetresPerSecond: Double = 6.0
) {
    private var lastAccepted: GeoPoint? = null
    private var lastAcceptedAt: Long = 0L
    private var lastAcceptedElapsedRealtimeNanos: Long? = null

    sealed interface Decision {
        data object Accepted : Decision
        data object PoorAccuracy : Decision
        data object TooSoonOrTooClose : Decision
        data object SuspiciousJump : Decision
        data object Invalid : Decision
    }

    fun reset() { lastAccepted = null; lastAcceptedAt = 0L; lastAcceptedElapsedRealtimeNanos = null }

    fun consider(
        point: GeoPoint,
        nowMillis: Long = point.timestamp ?: System.currentTimeMillis(),
        elapsedRealtimeNanos: Long? = null
    ): Decision {
        if (!point.latitude.isFinite() || point.latitude !in -90.0..90.0 ||
            !point.longitude.isFinite() || point.longitude !in -180.0..180.0 ||
            point.accuracyMetres == null || !point.accuracyMetres.isFinite() || point.accuracyMetres < 0.0) {
            return Decision.Invalid
        }
        if (point.accuracyMetres > maxAccuracyMetres) return Decision.PoorAccuracy
        val previous = lastAccepted
        if (previous != null) {
            val previousElapsedNanos = lastAcceptedElapsedRealtimeNanos
            val elapsed = if (elapsedRealtimeNanos != null && previousElapsedNanos != null) {
                val deltaNanos = elapsedRealtimeNanos - previousElapsedNanos
                if (deltaNanos <= 0L) return Decision.Invalid
                deltaNanos / 1_000_000L
            } else {
                nowMillis - lastAcceptedAt
            }
            if (elapsed <= 0L) return Decision.Invalid
            val distance = distanceMetres(previous, point)
            val uncertaintyAllowance = (previous.accuracyMetres ?: 0.0) + (point.accuracyMetres ?: 0.0)
            if (distance > max(25.0, elapsed / 1000.0 * maxWalkingSpeedMetresPerSecond + uncertaintyAllowance)) {
                return Decision.SuspiciousJump
            }
            if (distance < minDistanceMetres || (elapsed < minIntervalMillis && distance < minDistanceMetres * 2.0)) {
                return Decision.TooSoonOrTooClose
            }
        }
        lastAccepted = point
        lastAcceptedAt = nowMillis
        lastAcceptedElapsedRealtimeNanos = elapsedRealtimeNanos
        return Decision.Accepted
    }

    private fun distanceMetres(a: GeoPoint, b: GeoPoint): Double {
        val radius = 6_371_008.8
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2.0 * radius * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }
}
