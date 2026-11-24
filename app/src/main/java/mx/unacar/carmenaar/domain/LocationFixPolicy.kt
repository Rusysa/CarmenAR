package mx.unacar.carmenaar.domain

/** Seleccion pura de muestras; todos los tiempos pertenecen al reloj monotónico del dispositivo. */
object LocationFixPolicy {
    const val MAX_FIX_AGE_MILLIS = 120_000L
    const val SIGNIFICANTLY_NEWER_MILLIS = 10_000L

    data class Fix(val elapsedRealtimeNanos: Long, val accuracyM: Float?)

    fun ageMillis(fix: Fix, nowNanos: Long): Long? {
        if (fix.elapsedRealtimeNanos <= 0L || fix.elapsedRealtimeNanos > nowNanos) return null
        return (nowNanos - fix.elapsedRealtimeNanos) / 1_000_000L
    }

    fun shouldAccept(candidate: Fix, previous: Fix?, nowNanos: Long): Boolean {
        val age = ageMillis(candidate, nowNanos) ?: return false
        if (age > MAX_FIX_AGE_MILLIS) return false
        if (previous == null) return true
        val delta = candidate.elapsedRealtimeNanos - previous.elapsedRealtimeNanos
        // Ni una precision mejor permite retroceder o repetir el tiempo de la posicion.
        if (delta <= 0L) return false
        if (delta >= SIGNIFICANTLY_NEWER_MILLIS * 1_000_000L) return true
        return accuracy(candidate.accuracyM) <= accuracy(previous.accuracyM)
    }

    private fun accuracy(value: Float?): Float =
        value?.takeIf { it.isFinite() && it >= 0f } ?: Float.POSITIVE_INFINITY
}
