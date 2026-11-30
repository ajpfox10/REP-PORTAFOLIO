package ar.precios.mercadocentral.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ar.precios.mercadocentral.data.PedidoGuardado
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FECHA = SimpleDateFormat("EEE d/M/yyyy HH:mm", Locale("es", "AR"))

/** "Mis pedidos": lista de pedidos guardados y el detalle de cada uno. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MisPedidosSheet(
    pedidos: List<PedidoGuardado>,
    onItemComprado: (id: Long, clave: String, comprado: Boolean) -> Unit,
    onTodoComprado: (id: Long, comprado: Boolean) -> Unit,
    onRepetir: (id: Long) -> Unit,
    onBorrar: (id: Long) -> Unit,
    onCerrar: () -> Unit,
) {
    var abiertoId by remember { mutableStateOf<Long?>(null) }
    val abierto = pedidos.firstOrNull { it.id == abiertoId }

    ModalBottomSheet(onDismissRequest = onCerrar) {
        if (abierto == null) {
            Lista(pedidos) { abiertoId = it }
        } else {
            Detalle(
                abierto,
                onVolver = { abiertoId = null },
                onItemComprado = { clave, c -> onItemComprado(abierto.id, clave, c) },
                onTodoComprado = { c -> onTodoComprado(abierto.id, c) },
                onRepetir = { onRepetir(abierto.id); onCerrar() },
                onBorrar = { onBorrar(abierto.id); abiertoId = null },
            )
        }
    }
}

@Composable
private fun Lista(pedidos: List<PedidoGuardado>, onAbrir: (Long) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text("Mis pedidos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        if (pedidos.isEmpty()) {
            Text(
                "Todavía no guardaste pedidos. Armá uno y tocá \"Guardar pedido\".",
                Modifier.padding(vertical = 24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    LazyColumn(Modifier.navigationBarsPadding()) {
        items(pedidos, key = { it.id }) { p ->
            Row(
                Modifier.fillMaxWidth().clickable { onAbrir(p.id) }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(p.nombre, fontWeight = FontWeight.Medium)
                    Text(
                        "${FECHA.format(Date(p.creado))} · ${p.items.size} productos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Estado(p)
                }
                Text(plata(p.total), fontWeight = FontWeight.Bold)
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun Estado(p: PedidoGuardado) {
    val (texto, color) = when {
        p.estaComprado -> "✓ Comprado ${FECHA.format(Date(p.compradoEl!!))}" to MaterialTheme.colorScheme.primary
        p.cantComprados > 0 -> "En curso: ${p.cantComprados} de ${p.items.size} comprados" to MaterialTheme.colorScheme.tertiary
        else -> "Pendiente" to MaterialTheme.colorScheme.error
    }
    Text(texto, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Medium)
}

@Composable
private fun ColumnScope.Detalle(
    p: PedidoGuardado,
    onVolver: () -> Unit,
    onItemComprado: (clave: String, comprado: Boolean) -> Unit,
    onTodoComprado: (Boolean) -> Unit,
    onRepetir: () -> Unit,
    onBorrar: () -> Unit,
) {
    val ctx = LocalContext.current
    var confirmarBorrar by remember { mutableStateOf(false) }

    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
        Column(Modifier.weight(1f)) {
            Text(p.nombre, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Estado(p)
        }
    }
    LazyColumn(Modifier.weight(1f, fill = false)) {
        items(p.items, key = { it.clave }) { item ->
            FilaItemPedido(item, onComprado = { c -> onItemComprado(item.clave, c) })
            HorizontalDivider()
        }
    }
    Column(Modifier.padding(16.dp).navigationBarsPadding()) {
        Totales(p.items)
        Spacer(Modifier.height(12.dp))
        if (p.estaComprado) {
            OutlinedButton(onClick = { onTodoComprado(false) }, modifier = Modifier.fillMaxWidth()) {
                Text("Volver a pendiente")
            }
        } else {
            Button(onClick = { onTodoComprado(true) }, modifier = Modifier.fillMaxWidth()) {
                Text("Marcar todo como comprado")
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = onRepetir, label = { Text("Volver a pedir") })
            AssistChip(onClick = { compartirPedido(ctx, p.nombre, p.items) }, label = { Text("Compartir") })
            AssistChip(onClick = { confirmarBorrar = true }, label = { Text("Borrar") })
        }
    }

    if (confirmarBorrar) {
        AlertDialog(
            onDismissRequest = { confirmarBorrar = false },
            title = { Text("¿Borrar \"${p.nombre}\"?") },
            text = { Text("Se borra de Mis pedidos y no se puede recuperar.") },
            confirmButton = {
                TextButton(onClick = { confirmarBorrar = false; onBorrar() }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { confirmarBorrar = false }) { Text("Cancelar") } },
        )
    }
}
