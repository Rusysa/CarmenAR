package mx.unacar.carmenaar.sensors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Ultima posicion conocida del dispositivo (GPS o red, sin internet de la app). */
data class DeviceLocation(
    val lat: Double? = null,
    val lon: Double? = null,
    val accuracyM: Float? = null,
    val provider: String? = null,
) {
    val hasFix: Boolean get() = lat != null && lon != null
}

/**
 * Solicita actualizaciones de ubicacion mientras la app esta visible.
 * No usa Google Play Services: solo el `LocationManager` del sistema, lo que
 * mantiene la app funcionando sin datos moviles y sin dependencias extra.
 */
@Composable
fun rememberDeviceLocation(enabled: Boolean, permissionGranted: Boolean): DeviceLocation {
    val context = LocalContext.current.applicationContext
    var location by remember { mutableStateOf(DeviceLocation()) }

    DisposableEffect(enabled, permissionGranted) {
        if (!enabled || !permissionGranted) return@DisposableEffect onDispose { }

        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@DisposableEffect onDispose { }

        fun publicar(candidate: Location?) {
            if (candidate == null) return
            val previous = location
            val candidateAccuracy = if (candidate.hasAccuracy()) candidate.accuracy else Float.MAX_VALUE
            val previousAccuracy = previous.accuracyM ?: Float.MAX_VALUE
            if (!previous.hasFix || candidateAccuracy <= previousAccuracy) {
                location = DeviceLocation(
                    lat = candidate.latitude,
                    lon = candidate.longitude,
                    accuracyM = if (candidate.hasAccuracy()) candidate.accuracy else null,
                    provider = candidate.provider,
                )
            }
        }

        val listener = LocationListener { publicar(it) }

        try {
            listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
            ).forEach { provider ->
                if (manager.isProviderEnabled(provider)) {
                    publicar(manager.getLastKnownLocation(provider))
                }
            }

            if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                manager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    2_000L,
                    1f,
                    listener,
                    Looper.getMainLooper(),
                )
            }
            if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                manager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    5_000L,
                    5f,
                    listener,
                    Looper.getMainLooper(),
                )
            }
        } catch (security: SecurityException) {
            // El permiso pudo revocarse en ajustes mientras la app estaba abierta.
        }

        onDispose {
            runCatching { manager.removeUpdates(listener) }
        }
    }

    return location
}

fun hasLocationPermission(context: Context): Boolean {
    val fine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
    val coarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
    return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
}
