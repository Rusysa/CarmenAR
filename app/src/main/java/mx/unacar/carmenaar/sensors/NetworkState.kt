package mx.unacar.carmenaar.sensors

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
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
    return capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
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
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                online = hayInternet(manager)
            }

            override fun onLost(network: Network) {
                online = false
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }
        }
        val registrado = runCatching { manager?.registerDefaultNetworkCallback(callback) }.isSuccess
        onDispose {
            if (registrado) runCatching { manager?.unregisterNetworkCallback(callback) }
        }
    }
    return online
}
