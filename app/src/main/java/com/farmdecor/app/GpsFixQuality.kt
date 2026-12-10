package com.farmdecor.app

/** Shared quality rules for location fixes used to start or extend a GPS boundary. */
object GpsFixQuality {
    const val MAX_FIX_AGE_MILLIS = 15_000L
    const val MAX_BOUNDARY_ACCURACY_METRES = 15f

    fun isFresh(locationTimeMillis: Long, nowMillis: Long): Boolean {
        val age = nowMillis - locationTimeMillis
        return age in 0..MAX_FIX_AGE_MILLIS
    }

    fun isFreshElapsedRealtime(elapsedRealtimeNanos: Long, nowElapsedRealtimeNanos: Long): Boolean {
        val ageNanos = nowElapsedRealtimeNanos - elapsedRealtimeNanos
        return ageNanos in 0..(MAX_FIX_AGE_MILLIS * 1_000_000L)
    }

    fun isUsable(accuracyMetres: Float, locationTimeMillis: Long, nowMillis: Long): Boolean {
        return accuracyMetres.isFinite() &&
            accuracyMetres > 0f &&
            accuracyMetres <= MAX_BOUNDARY_ACCURACY_METRES &&
            isFresh(locationTimeMillis, nowMillis)
    }
}
