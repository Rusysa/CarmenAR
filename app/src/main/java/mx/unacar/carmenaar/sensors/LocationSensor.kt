package mx.unacar.carmenaar.sensors

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import mx.unacar.carmenaar.domain.LocationFixPolicy

/** Ultima posicion aceptada. Una posicion retenida puede estar caducada: consultar [isStale]. */
data class DeviceLocation(
    val lat: Double? = null,
    val lon: Double? = null,
    val accuracyM: Float? = null,
    val provider: String? = null,
    /** Hora civil de la muestra, solo para mostrar; nunca se usa para ordenar posiciones. */
    val timeMillis: Long? = null,
    val elapsedRealtimeNanos: Long? = null,
    /** Se actualiza cada segundo mientras la app esta visible. */
    val ageMillis: Long? = null,
    /** null si el servicio no permite consultar el estado de GPS/red. */
    val providersEnabled: Boolean? = null,
    val permissionGranted: Boolean = false,
    val isListening: Boolean = false,
    val gpsEnabled: Boolean? = null,
    val networkEnabled: Boolean? = null,
    val precisePermissionGranted: Boolean = false,
    val acquisitionTimedOut: Boolean = false,
    val acquisitionPending: Boolean = false,
) {
    val hasFix: Boolean
        get() = lat != null && lon != null && lat.isFinite() && lon.isFinite() &&
            lat in -90.0..90.0 && lon in -180.0..180.0
    val hasUsableFix: Boolean
        get() = hasFix && permissionGranted && providersEnabled != false && !isStale
    val isStale: Boolean
        get() = hasFix && (ageMillis == null || ageMillis > LocationFixPolicy.MAX_FIX_AGE_MILLIS)

    /** Una ubicación válida para el mapa no siempre permite indicar un giro en vivo. */
    val canGuideWalking: Boolean
        get() = hasUsableFix && precisePermissionGranted &&
            ageMillis != null && ageMillis <= WALKING_MAX_AGE_MILLIS &&
            accuracyM != null && accuracyM.isFinite() && accuracyM in 0f..WALKING_MAX_ACCURACY_M

    val walkingLocationNotice: String?
        get() = when {
            !hasUsableFix -> statusMessage
            !precisePermissionGranted -> "Android solo comparte ubicación aproximada. Para guiarte en vivo, activa «Usar ubicación precisa» en los permisos de CarmenAR."
            ageMillis == null || ageMillis > WALKING_MAX_AGE_MILLIS ->
                if (acquisitionPending) "Buscando una lectura nueva. Mientras tanto, la ruta es una vista previa."
                else "La última ubicación ya no es reciente. Pulsa «Actualizar GPS» o espera una nueva lectura."
            !canGuideWalking -> {
                val margen = accuracyM?.takeIf { it.isFinite() && it >= 0f }?.toInt()
                if (margen == null) "El GPS no informó la precisión. Busca cielo abierto para obtener guía en vivo."
                else "Señal débil (±$margen m). Puedes consultar el mapa; busca cielo abierto para activar la guía en vivo."
            }
            accuracyM != null && accuracyM > WALKING_GOOD_ACCURACY_M ->
                "Ubicación estimada (±${accuracyM.toInt()} m). Confirma la calle antes de seguir un giro."
            else -> null
        }

    /** Mensaje disponible para la UI; este sensor no muestra ni solicita permisos por su cuenta. */
    val statusMessage: String
        get() = when {
            !permissionGranted -> "Permite el acceso a la ubicación en los ajustes de la app."
            providersEnabled == false -> "Activa la ubicación del dispositivo (GPS o red)."
            isStale -> "La última ubicación está desactualizada; buscando una nueva señal."
            hasUsableFix && acquisitionPending -> "Se conserva la ubicación mientras se busca una lectura nueva…"
            hasUsableFix && acquisitionTimedOut -> "Se conserva la última ubicación. Todavía no llega una lectura nueva."
            hasUsableFix -> "Ubicación recibida."
            !isListening -> "Ubicación en pausa o no disponible."
            acquisitionTimedOut -> "Sin muestra nueva tras 20 s; la búsqueda continúa. Prueba al aire libre."
            else -> "Buscando ubicación GPS…"
        }
}

/**
 * Solicita GPS/red solo mientras el lifecycle anfitrion esta STARTED (visible).
 * Revalida permisos al volver de ajustes, aunque el argumento del llamador siga desactualizado.
 * No usa Google Play Services ni requiere internet de la app.
 */
@Composable
fun rememberDeviceLocation(
    enabled: Boolean,
    permissionGranted: Boolean,
    refreshRequest: Int = 0,
): DeviceLocation {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var location by remember { mutableStateOf(DeviceLocation()) }

    DisposableEffect(context, lifecycle, enabled, permissionGranted, refreshRequest) {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val handler = Handler(Looper.getMainLooper())
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= 31) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        var active = false
        var continuousListening = false
        var receiverRegistered = false
        var generation = 0L
        var acquisitionStartedNanos = 0L
        val currentRequests = mutableListOf<CancellationSignal>()
        val currentTimeout = Runnable {
            currentRequests.forEach { it.cancel() }
            currentRequests.clear()
            if (active) {
                location = location.copy(
                    acquisitionTimedOut = (location.elapsedRealtimeNanos ?: 0L) < acquisitionStartedNanos,
                    acquisitionPending = false,
                    isListening = continuousListening,
                )
            }
        }

        fun updateAge() {
            val fix = location.elapsedRealtimeNanos?.let { LocationFixPolicy.Fix(it, location.accuracyM) }
            location = location.copy(
                ageMillis = fix?.let { LocationFixPolicy.ageMillis(it, SystemClock.elapsedRealtimeNanos()) },
            )
        }

        fun publish(candidate: Location) {
            if (!active || !hasLocationPermission(context)) return
            if (!candidate.latitude.isFinite() || candidate.latitude !in -90.0..90.0 ||
                !candidate.longitude.isFinite() || candidate.longitude !in -180.0..180.0
            ) return
            val accuracy = candidate.accuracy.takeIf { candidate.hasAccuracy() && it.isFinite() && it >= 0f }
            val candidateElapsedNanos = if (candidate.elapsedRealtimeNanos > 0L) {
                candidate.elapsedRealtimeNanos
            } else {
                val nowNanos = SystemClock.elapsedRealtimeNanos()
                val deltaMillis = (System.currentTimeMillis() - candidate.time).coerceAtLeast(0L)
                (nowNanos - deltaMillis * 1_000_000L).coerceAtLeast(1L)
            }
            val fix = LocationFixPolicy.Fix(candidateElapsedNanos, accuracy)
            val previous = location.elapsedRealtimeNanos?.let { LocationFixPolicy.Fix(it, location.accuracyM) }
            val now = SystemClock.elapsedRealtimeNanos()
            if (!LocationFixPolicy.shouldAccept(fix, previous, now)) return
            location = location.copy(
                lat = candidate.latitude,
                lon = candidate.longitude,
                accuracyM = accuracy,
                provider = candidate.provider,
                timeMillis = candidate.time,
                elapsedRealtimeNanos = candidateElapsedNanos,
                ageMillis = LocationFixPolicy.ageMillis(fix, now),
                acquisitionPending = location.acquisitionPending &&
                    candidateElapsedNanos < acquisitionStartedNanos,
                acquisitionTimedOut = location.acquisitionTimedOut &&
                    candidateElapsedNanos < acquisitionStartedNanos,
            )
        }

        // Antes de API 30 estos callbacks son abstractos; los cambios de proveedor los atiende el receiver.
        val listener = object : LocationListener {
            override fun onLocationChanged(value: Location) = publish(value)
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
            @Deprecated("Callback necesario en API 26-29")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }

        fun stopUpdates() {
            active = false
            continuousListening = false
            generation++
            handler.removeCallbacks(currentTimeout)
            currentRequests.forEach { it.cancel() }
            currentRequests.clear()
            try {
                manager?.removeUpdates(listener)
            } catch (_: SecurityException) {
                // Puede revocarse el permiso entre la comprobacion y la baja.
            }
            location = location.copy(isListening = false, acquisitionTimedOut = false, acquisitionPending = false)
        }

        fun refresh() {
            stopUpdates()
            updateAge()
            val allowed = hasLocationPermission(context)
            val precise = hasPreciseLocationPermission(context)
            if (allowed != location.permissionGranted || precise != location.precisePermissionGranted) {
                // No reutilizar una muestra obtenida con un nivel de permiso anterior.
                location = DeviceLocation()
            }
            val states = providers.associateWith { provider ->
                try {
                    manager?.isProviderEnabled(provider)
                } catch (_: SecurityException) {
                    null
                } catch (_: IllegalArgumentException) {
                    false // Proveedor no instalado en este dispositivo.
                }
            }
            location = location.copy(
                permissionGranted = allowed,
                precisePermissionGranted = precise,
                gpsEnabled = states[LocationManager.GPS_PROVIDER],
                networkEnabled = states[LocationManager.NETWORK_PROVIDER],
                providersEnabled = when {
                    manager != null && Build.VERSION.SDK_INT >= 28 -> manager.isLocationEnabled
                    states.any { (provider, state) -> provider != LocationManager.PASSIVE_PROVIDER && state == true } -> true
                    states.any { (provider, state) -> provider != LocationManager.PASSIVE_PROVIDER && state == null } -> null
                    else -> false
                },
            )
            if (!enabled || !allowed || manager == null || location.providersEnabled == false ||
                !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            ) return
            active = true
            acquisitionStartedNanos = SystemClock.elapsedRealtimeNanos()
            val requestGeneration = generation
            providers.forEach { provider ->
                if (states[provider] != true) return@forEach
                // La lectura de cache y la suscripcion fallan de forma independiente, tambien entre proveedores.
                try {
                    manager.getLastKnownLocation(provider)?.let(::publish)
                } catch (_: SecurityException) {
                    // GPS puede requerir permiso preciso aunque red siga disponible con aproximado.
                } catch (_: IllegalArgumentException) {
                    // El proveedor pudo desaparecer o cambiar de configuracion.
                }
                try {
                    manager.requestLocationUpdates(
                        provider,
                        if (provider == LocationManager.GPS_PROVIDER) 2_000L else 5_000L,
                        0f,
                        listener,
                        Looper.getMainLooper(),
                    )
                    continuousListening = true
                    location = location.copy(isListening = true)
                } catch (_: SecurityException) {
                    // Un fallo de GPS no debe impedir intentar la red.
                } catch (_: IllegalArgumentException) {
                    // Continuar con el siguiente proveedor si este no esta disponible.
                }
                if (Build.VERSION.SDK_INT >= 30) {
                    val cancellation = CancellationSignal()
                    currentRequests += cancellation
                    try {
                        manager.getCurrentLocation(provider, cancellation, context.mainExecutor) { value ->
                            // Cancelar no garantiza que un resultado ya encolado deje de llegar.
                            if (active && generation == requestGeneration && !cancellation.isCanceled) {
                                value?.let(::publish)
                            }
                        }
                        location = location.copy(isListening = true)
                    } catch (_: SecurityException) {
                        // Con permiso aproximado puede funcionar red aunque GPS no este permitido.
                    } catch (_: IllegalArgumentException) {
                        // Las actualizaciones continuas siguen siendo el fallback.
                    }
                }
            }
            if (location.isListening && (location.elapsedRealtimeNanos ?: 0L) < acquisitionStartedNanos) {
                location = location.copy(acquisitionPending = true)
                handler.postDelayed(currentTimeout, CURRENT_FIX_TIMEOUT_MILLIS)
            }
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = refresh()
        }
        val ticker = object : Runnable {
            override fun run() {
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
                if (hasLocationPermission(context) != location.permissionGranted ||
                    hasPreciseLocationPermission(context) != location.precisePermissionGranted
                ) refresh() else updateAge()
                handler.postDelayed(this, 1_000L)
            }
        }

        fun startForeground() {
            if (!receiverRegistered && enabled) {
                val filter = IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION)
                if (Build.VERSION.SDK_INT >= 33) {
                    context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    context.registerReceiver(receiver, filter)
                }
                receiverRegistered = true
            }
            refresh()
            handler.removeCallbacks(ticker)
            handler.postDelayed(ticker, 1_000L)
        }

        fun stopForeground() {
            handler.removeCallbacks(ticker)
            if (receiverRegistered) {
                context.unregisterReceiver(receiver)
                receiverRegistered = false
            }
            stopUpdates()
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> startForeground()
                Lifecycle.Event.ON_RESUME -> {
                    if (hasLocationPermission(context) != location.permissionGranted ||
                        hasPreciseLocationPermission(context) != location.precisePermissionGranted
                    ) refresh()
                }
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> stopForeground()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) startForeground() else refresh()

        onDispose {
            lifecycle.removeObserver(observer)
            stopForeground()
        }
    }

    return location
}

internal const val CURRENT_FIX_TIMEOUT_MILLIS = 20_000L
private const val WALKING_MAX_AGE_MILLIS = 30_000L
private const val WALKING_MAX_ACCURACY_M = 60f
private const val WALKING_GOOD_ACCURACY_M = 35f

internal fun hasPreciseLocationPermission(context: Context): Boolean =
    context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

fun hasLocationPermission(context: Context): Boolean {
    val fine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
    val coarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
    return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
}
