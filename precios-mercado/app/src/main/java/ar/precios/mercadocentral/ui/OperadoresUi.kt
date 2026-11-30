package ar.precios.mercadocentral.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ar.precios.mercadocentral.data.Operador
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun normal(s: String) =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()

/** Buscador de operadores activos del Mercado, con su nave y módulo. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OperadoresSheet(estado: EstadoOperadores, onActualizar: () -> Unit, onCerrar: () -> Unit) {
    var texto by rememberSaveable { mutableStateOf("") }
    var nave by rememberSaveable { mutableStateOf<Int?>(null) }

    ModalBottomSheet(onDismissRequest = onCerrar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("Operadores del Mercado", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Empresas mayoristas activas y sus puestos. Buscá por nombre, CUIT o puesto (ej. P11M24).",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = texto, onValueChange = { texto = it },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Nombre, CUIT o puesto") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (texto.isNotEmpty()) IconButton(onClick = { texto = "" }) { Icon(Icons.Default.Clear, "Borrar") }
                },
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items((1..12).toList()) { n ->
                FilterChip(
                    selected = nave == n,
                    onClick = { nave = if (nave == n) null else n },
                    label = { Text("Nave $n") },
                )
            }
        }

        when {
            estado.cargando -> Box(Modifier.fillMaxWidth().height(200.dp), Alignment.Center) { CircularProgressIndicator() }
            estado.error != null && estado.operadores.isEmpty() -> Column(Modifier.padding(16.dp)) {
                Text(estado.error, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onActualizar) { Text("Reintentar") }
            }
            else -> {
                val q = normal(texto.trim())
                val qCodigo = texto.trim().uppercase().replace(" ", "")
                val lista = remember(estado.operadores, q, nave) {
                    estado.operadores.filter { o ->
                        (nave == null || nave in o.naves) && (q.isEmpty() ||
                            normal(o.razonSocial).contains(q) ||
                            o.cuit.replace("-", "").contains(q.replace("-", "")) ||
                            o.espacios.any { it.codigo.uppercase().startsWith(qCodigo) })
                    }.let { l ->
                        // Con una nave elegida, ordeno por módulo dentro de esa nave
                        val n = nave
                        if (n == null) l else l.sortedBy { o -> o.espacios.filter { it.nave == n }.minOf { it.modulo ?: 0 } }
                    }
                }
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${lista.size} operadores" + (nave?.let { " en la Nave $it" } ?: ""),
                        style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onActualizar) { Text("Actualizar") }
                }
                estado.aviso?.let {
                    Text(it, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary)
                }
                LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(lista) { o -> FilaOperador(o, nave) }
                    item {
                        Text(
                            "Fuente: Operadores activos, mercadocentral.gob.ar" +
                                (estado.actualizado?.let { " · actualizado " + SimpleDateFormat("d/M/yyyy", Locale("es", "AR")).format(Date(it)) } ?: "") +
                                ". P01 a P12 son las naves 1 a 12 (M = módulo). Los otros códigos son otros sectores del Mercado.",
                            Modifier.padding(16.dp), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilaOperador(o: Operador, nave: Int?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(o.razonSocial, fontWeight = FontWeight.Medium)
        Text(
            "Operador Nº ${o.numero} · CUIT ${o.cuit} · ${o.tipo}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            o.espacios.forEach { e ->
                val destacado = e.nave != null && (nave == null || e.nave == nave)
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (destacado) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        e.texto, Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (destacado) FontWeight.Medium else FontWeight.Normal,
                    )
                }
            }
        }
    }
    HorizontalDivider()
}
