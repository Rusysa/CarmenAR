package mx.unacar.carmenaar.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Declinacion magnetica aproximada para Ciudad del Carmen, Campeche (2026).
 * Se aplica para pasar de norte magnetico a norte geografico.
 */
private const val DECLINACION_MAGNETICA = -1.0f

/**
 * Encabezado de la camara trasera en grados (0 = norte, 90 = este).
 * Devuelve `null` mientras el sensor no entrega datos o si no existe.
 */
@Composable
fun rememberCompassHeading(): State<Float?> {
    val context = LocalContext.current.applicationContext
    val heading = remember { mutableStateOf<Float?>(null) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) {
            return@DisposableEffect onDispose { }
        }

        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        var gravity: FloatArray? = null
        var geomagnetic: FloatArray? = null
        var smoothed = Float.NaN

        fun publish(degrees: Float) {
            val normalized = (degrees + DECLINACION_MAGNETICA + 360f) % 360f
            smoothed = if (smoothed.isNaN()) normalized else suavizarAngulo(smoothed, normalized)
            // Evita recomponer toda la app por variaciones imperceptibles a 50 Hz.
            val anterior = heading.value
            if (anterior == null || kotlin.math.abs(((smoothed - anterior + 540f) % 360f) - 180f) >= 0.3f) {
                heading.value = smoothed
            }
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        // En vertical, remapear X/Z entrega la direccion de la camara trasera.
                        SensorManager.remapCoordinateSystem(
                            rotationMatrix,
                            SensorManager.AXIS_X,
                            SensorManager.AXIS_Z,
                            remappedMatrix,
                        )
                        SensorManager.getOrientation(remappedMatrix, orientation)
                        publish(Math.toDegrees(orientation[0].toDouble()).toFloat())
                    }

                    Sensor.TYPE_ACCELEROMETER -> {
                        gravity = suavizarVector(gravity, event.values)
                        calcularConFiltroCompass(gravity, geomagnetic, rotationMatrix, remappedMatrix, orientation)
                            ?.let(::publish)
                    }

                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        geomagnetic = suavizarVector(geomagnetic, event.values)
                        calcularConFiltroCompass(gravity, geomagnetic, rotationMatrix, remappedMatrix, orientation)
                            ?.let(::publish)
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        // SENSOR_DELAY_GAME (~50 Hz) evita que la brújula se quede atrás al girar rápido.
        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_GAME)
        } else if (accelerometer != null && magnetometer != null) {
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
            sensorManager.registerListener(listener, magnetometer, SensorManager.SENSOR_DELAY_GAME)
        }

        onDispose {
            sensorManager.unregisterListener(listener)
            heading.value = null
        }
    }

    return heading
}

/**
 * Respaldo para teléfonos sin sensor de vector de rotación: calcula el azimut de la cámara
 * trasera a partir de gravedad (acelerómetro) y campo magnético. Devuelve `null` mientras
 * falte alguno de los dos o si el teléfono está en caída libre.
 */
private fun calcularConFiltroCompass(
    gravity: FloatArray?,
    geomagnetic: FloatArray?,
    rotationMatrix: FloatArray,
    remappedMatrix: FloatArray,
    orientation: FloatArray,
): Float? {
    if (gravity == null || geomagnetic == null) return null
    if (!SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) return null
    SensorManager.remapCoordinateSystem(
        rotationMatrix,
        SensorManager.AXIS_X,
        SensorManager.AXIS_Z,
        remappedMatrix,
    )
    SensorManager.getOrientation(remappedMatrix, orientation)
    return Math.toDegrees(orientation[0].toDouble()).toFloat()
}

/** Filtro paso bajo (15 % del valor nuevo) para quitar el temblor del acelerómetro y el magnetómetro. */
private fun suavizarVector(previous: FloatArray?, current: FloatArray): FloatArray {
    val factor = 0.15f
    if (previous == null || previous.size != current.size) return current.copyOf()
    return FloatArray(current.size) { i -> previous[i] + (current[i] - previous[i]) * factor }
}

/**
 * Interpolacion circular adaptativa, sin saltos entre 359 y 0 grados.
 * Con giros pequeños (ruido) suaviza mucho; con giros rápidos sigue casi al instante
 * para que la brújula no se desincronice del movimiento real del teléfono.
 */
internal fun suavizarAngulo(previous: Float, current: Float): Float {
    val delta = ((current - previous + 540f) % 360f) - 180f
    val factor = (kotlin.math.abs(delta) / 25f).coerceIn(0.12f, 0.9f)
    return (previous + delta * factor + 360f) % 360f
}
