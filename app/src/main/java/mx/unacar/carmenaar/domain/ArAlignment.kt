package mx.unacar.carmenaar.domain

import kotlin.math.atan2
import kotlin.math.hypot

/** Conversion entre norte geografico y ejes del mundo local de ARCore (-Z adelante). */
object ArAlignment {
    fun cameraBearing(zAxisX: Float, zAxisZ: Float): Float =
        normalize(Math.toDegrees(atan2(-zAxisX, zAxisZ).toDouble()).toFloat())

    /** Evita calibrar mirando verticalmente al suelo/cielo: el azimut es indeterminado. */
    fun canCalibrate(zAxisX: Float, zAxisZ: Float): Boolean =
        hypot(zAxisX, zAxisZ) >= 0.5f

    fun northOffset(cameraBearing: Float, geographicHeading: Float): Float =
        normalize(cameraBearing - geographicHeading)

    /**
     * Rumbo geográfico de la cámara derivado solo de la pose de ARCore tras calibrar.
     * Al no depender del magnetómetro, coincide cuadro a cuadro con la flecha 3D
     * aunque el teléfono se mueva rápido.
     */
    fun geographicHeading(cameraBearing: Float, northOffset: Float): Float =
        normalize(cameraBearing - northOffset)

    /** Rotacion Euler Y de una flecha que apunta por defecto hacia -Z. */
    fun targetRotation(northOffset: Float, geographicBearing: Double): Float =
        -normalize(northOffset + geographicBearing.toFloat())

    private fun normalize(angle: Float): Float = ((angle % 360f) + 360f) % 360f
}

/** Espera a que cámara y brújula suavizada se estabilicen antes de fijar el norte. */
class ArHeadingCalibration {
    private var startNanos: Long? = null
    private var initialCamera = 0f
    private var initialHeading = 0f

    fun reset() { startNanos = null }

    fun sample(cameraBearing: Float, heading: Float, timestampNanos: Long): Float? {
        val start = startNanos
        if (start == null || timestampNanos < start ||
            distance(cameraBearing, initialCamera) > 3f || distance(heading, initialHeading) > 3f
        ) {
            startNanos = timestampNanos
            initialCamera = cameraBearing
            initialHeading = heading
            return null
        }
        return if (timestampNanos - start >= 1_200_000_000L) {
            ArAlignment.northOffset(cameraBearing, heading)
        } else null
    }

    private fun distance(a: Float, b: Float): Float =
        kotlin.math.abs(((a - b + 540f) % 360f) - 180f)
}
