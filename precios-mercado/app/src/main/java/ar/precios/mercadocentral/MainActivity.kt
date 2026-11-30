package ar.precios.mercadocentral

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import ar.precios.mercadocentral.ui.PreciosScreen
import ar.precios.mercadocentral.ui.PreciosViewModel

class MainActivity : ComponentActivity() {
    private val vm: PreciosViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val colores = if (isSystemInDarkTheme()) {
                darkColorScheme(
                    primary = Color(0xFF81C784), onPrimary = Color(0xFF003910),
                    secondaryContainer = Color(0xFF2E4A30),
                )
            } else {
                lightColorScheme(
                    primary = Color(0xFF2E7D32), onPrimary = Color.White,
                    secondaryContainer = Color(0xFFDCEDC8),
                )
            }
            MaterialTheme(colorScheme = colores) {
                PreciosScreen(vm)
            }
        }
    }
}
