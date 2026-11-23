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
            heading.value = smoothed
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

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else if (accelerometer != null && magnetometer != null) {
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magnetometer, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sensorManager.unregisterListener(listener)
            heading.value = null
        }
    }

    return heading
}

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

private fun suavizarVector(previous: FloatArray?, current: FloatArray): FloatArray {
    val factor = 0.15f
    if (previous == null || previous.size != current.size) return current.copyOf()
    return FloatArray(current.size) { i -> previous[i] + (current[i] - previous[i]) * factor }
}

/** Interpolacion circular para evitar saltos entre 359 y 0 grados. */
private fun suavizarAngulo(previous: Float, current: Float): Float {
    var delta = ((current - previous + 540f) % 360f) - 180f
    delta *= 0.18f
    return (previous + delta + 360f) % 360f
}
