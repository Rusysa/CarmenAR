package mx.unacar.carmenaar

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import mx.unacar.carmenaar.ui.CarmenAppRoot
import mx.unacar.carmenaar.ui.theme.CarmenARTheme
import mx.unacar.carmenaar.ui.theme.ModoTema

/**
 * Única actividad de la app. Dibuja de borde a borde, aplica el tema elegido (guardado en
 * `SharedPreferences`) y delega toda la interfaz en [CarmenAppRoot].
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        setContent {
            var modo by remember {
                mutableStateOf(
                    runCatching { ModoTema.valueOf(prefs.getString(KEY_TEMA, null).orEmpty()) }
                        .getOrDefault(ModoTema.SISTEMA),
                )
            }
            CarmenARTheme(modo = modo) {
                CarmenAppRoot(
                    modoTema = modo,
                    onModoTemaChange = {
                        modo = it
                        prefs.edit().putString(KEY_TEMA, it.name).apply()
                    },
                )
            }
        }
    }

    private companion object {
        const val PREFS = "carmenar_prefs"
        const val KEY_TEMA = "tema"
    }
}
