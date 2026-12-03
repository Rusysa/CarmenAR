package mx.unacar.carmenaar.domain

/**
 * Decide qué lecturas de ubicación se aceptan. Es lógica pura (sin Android), por eso se prueba
 * en la JVM. Todos los tiempos usan el reloj monotónico del dispositivo (`elapsedRealtimeNanos`),
 * que no cambia si la persona ajusta la hora del teléfono.
 */
object LocationFixPolicy {
    /** Una lectura más vieja que esto ya no representa dónde está la persona. */
    const val MAX_FIX_AGE_MILLIS = 120_000L

    /** Una lectura al menos así de más nueva se acepta aunque sea menos precisa. */
    const val SIGNIFICANTLY_NEWER_MILLIS = 10_000L

    /** Lo mínimo de una lectura que hace falta para compararla: cuándo se tomó y su precisión. */
    data class Fix(val elapsedRealtimeNanos: Long, val accuracyM: Float?)

    /** Edad en milisegundos, o `null` si la marca de tiempo es inválida o está en el futuro. */
    fun ageMillis(fix: Fix, nowNanos: Long): Long? {
        if (fix.elapsedRealtimeNanos <= 0L || fix.elapsedRealtimeNanos > nowNanos) return null
        return (nowNanos - fix.elapsedRealtimeNanos) / 1_000_000L
    }

    /**
     * Reglas, en orden:
     * 1. Rechaza lecturas sin edad válida o de más de [MAX_FIX_AGE_MILLIS].
     * 2. Sin lectura previa, acepta.
     * 3. Rechaza si no es posterior a la previa (nunca retroceder en el tiempo).
     * 4. Acepta si es al menos [SIGNIFICANTLY_NEWER_MILLIS] más nueva: la persona pudo moverse.
     * 5. Si son casi igual de nuevas, acepta solo si es igual o más precisa.
     */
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
