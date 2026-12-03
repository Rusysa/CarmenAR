package mx.unacar.carmenaar.domain

import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Conversion entre norte geografico y ejes del mundo local de ARCore (-Z adelante).
 *
 * ARCore sabe cómo se mueve el teléfono, pero no dónde está el norte: su mundo tiene ejes
 * arbitrarios. Se calibra una vez con la brújula ([northOffset]) y desde entonces el rumbo se
 * obtiene solo de la pose de ARCore ([geographicHeading]), que es estable y sin retraso.
 */
object ArAlignment {
    /**
     * Rumbo horizontal de la cámara dentro del mundo AR, en grados [0, 360).
     * Recibe las componentes X y Z del eje Z de la pose; la cámara mira hacia -Z.
     */
    fun cameraBearing(zAxisX: Float, zAxisZ: Float): Float =
        normalize(Math.toDegrees(atan2(-zAxisX, zAxisZ).toDouble()).toFloat())

    /** Evita calibrar mirando verticalmente al suelo/cielo: el azimut es indeterminado. */
    fun canCalibrate(zAxisX: Float, zAxisZ: Float): Boolean =
        hypot(zAxisX, zAxisZ) >= 0.5f

    /** Desfase entre el "adelante" de ARCore y el norte real: `rumbo AR − rumbo de la brújula`. */
    fun northOffset(cameraBearing: Float, geographicHeading: Float): Float =
        normalize(cameraBearing - geographicHeading)

    /**
     * Rumbo geográfico de la cámara derivado solo de la pose de ARCore tras calibrar.
     * Al no depender del magnetómetro, coincide cuadro a cuadro con la flecha 3D
     * aunque el teléfono se mueva rápido.
     */
    fun geographicHeading(cameraBearing: Float, northOffset: Float): Float =
        normalize(cameraBearing - northOffset)

    /**
     * Rotacion Euler Y de una flecha que apunta por defecto hacia -Z.
     * Convierte un rumbo geográfico (0° = norte) al giro equivalente en el mundo AR.
     */
    fun targetRotation(northOffset: Float, geographicBearing: Double): Float =
        -normalize(northOffset + geographicBearing.toFloat())

    private fun normalize(angle: Float): Float = ((angle % 360f) + 360f) % 360f
}

/** Espera a que cámara y brújula suavizada se estabilicen antes de fijar el norte. */
class ArHeadingCalibration {
    private var startNanos: Long? = null
    private var initialCamera = 0f
    private var initialHeading = 0f

    /** Descarta las muestras acumuladas; la próxima [sample] empieza a contar de nuevo. */
    fun reset() { startNanos = null }

    /**
     * Se llama en cada cuadro AR. Devuelve el `northOffset` cuando cámara y brújula llevan
     * 1,2 s sin moverse más de 3°; mientras tanto devuelve `null`. Si cualquiera de las dos se
     * mueve, la cuenta se reinicia.
     */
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
