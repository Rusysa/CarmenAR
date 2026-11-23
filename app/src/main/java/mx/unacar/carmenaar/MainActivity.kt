package mx.unacar.carmenaar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import mx.unacar.carmenaar.ui.CarmenAppRoot
import mx.unacar.carmenaar.ui.theme.CarmenARTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CarmenARTheme {
                CarmenAppRoot()
            }
        }
    }
}
