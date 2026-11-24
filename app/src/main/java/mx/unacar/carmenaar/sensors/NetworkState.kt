package mx.unacar.carmenaar.sensors

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

private fun hayInternet(manager: ConnectivityManager?): Boolean {
    val red = manager?.activeNetwork ?: return false
    val capacidades = manager.getNetworkCapabilities(red) ?: return false
    return capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

/** `true` mientras el dispositivo tenga una red con acceso a internet. */
@Composable
fun rememberOnline(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }
    var online by remember { mutableStateOf(hayInternet(manager)) }

    DisposableEffect(manager) {
        val handler = Handler(Looper.getMainLooper())
        var disposed = false
        val refresh = Runnable {
            if (!disposed) online = hayInternet(manager)
        }
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { handler.post(refresh) }
            // Al cambiar Wi-Fi/datos, perder la red anterior no implica perder la nueva.
            override fun onLost(network: Network) { handler.post(refresh) }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                handler.post(refresh)
            }
        }
        val registrado = manager != null &&
            runCatching { manager.registerDefaultNetworkCallback(callback) }.isSuccess
        handler.post(refresh)
        onDispose {
            disposed = true
            if (registrado) runCatching { manager.unregisterNetworkCallback(callback) }
            handler.removeCallbacks(refresh)
        }
    }
    return online
}
