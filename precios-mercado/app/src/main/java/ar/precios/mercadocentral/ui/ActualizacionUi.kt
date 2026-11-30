package ar.precios.mercadocentral.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import ar.precios.mercadocentral.BuildConfig
import java.io.File

/**
 * Le pasa el APK al instalador de Android. Como la versión nueva tiene el mismo
 * nombre de paquete y la misma firma, Android la instala ENCIMA de la actual
 * (reemplaza la anterior y conserva los datos, p. ej. el pedido).
 * Devuelve false si primero hay que habilitar "instalar apps de esta fuente".
 */
fun instalarApk(ctx: Context, apk: File): Boolean {
    if (!ctx.packageManager.canRequestPackageInstalls()) {
        ctx.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return false
    }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.archivos", apk)
    ctx.startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    return true
}

/** Muestra el aviso de versión nueva / descarga / "ya tenés la última". */
@Composable
fun ActualizacionDialog(
    estado: EstadoActualizacion,
    onBajar: () -> Unit,
    onCerrar: () -> Unit,
) {
    val ctx = LocalContext.current
    var faltaPermiso by remember { mutableStateOf(false) }
    val info = estado.info

    when {
        estado.buscando -> AlertDialog(
            onDismissRequest = onCerrar,
            title = { Text("Buscando actualización…") },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) },
            confirmButton = {},
        )

        estado.alDia -> AlertDialog(
            onDismissRequest = onCerrar,
            title = { Text("Estás al día") },
            text = { Text("Tenés la última versión (${BuildConfig.VERSION_NAME}).") },
            confirmButton = { TextButton(onClick = onCerrar) { Text("OK") } },
        )

        info == null && estado.error != null -> AlertDialog(
            onDismissRequest = onCerrar,
            title = { Text("Actualización") },
            text = { Text(estado.error) },
            confirmButton = { TextButton(onClick = onCerrar) { Text("OK") } },
        )

        info != null -> AlertDialog(
            onDismissRequest = { if (!estado.bajando) onCerrar() },
            title = { Text("Nueva versión ${info.versionName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Tenés la ${BuildConfig.VERSION_NAME}. Se instala encima: " +
                            "reemplaza la anterior y no se pierde tu pedido.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (info.notas.isNotBlank()) Text(info.notas)
                    if (estado.bajando) {
                        Text("Bajando…", style = MaterialTheme.typography.labelMedium)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    if (faltaPermiso) {
                        Text(
                            "Activá \"Permitir de esta fuente\" para Precios Mercado Central, " +
                                "volvé y tocá Instalar otra vez.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    estado.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                val apk = estado.apk
                if (apk != null) {
                    Button(onClick = { faltaPermiso = !instalarApk(ctx, apk) }) { Text("Instalar") }
                } else {
                    Button(onClick = onBajar, enabled = !estado.bajando) { Text("Actualizar") }
                }
            },
            dismissButton = {
                if (!estado.bajando) TextButton(onClick = onCerrar) { Text("Después") }
            },
        )
    }
}
