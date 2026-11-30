package ar.precios.mercadocentral.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import ar.precios.mercadocentral.data.Codigos
import ar.precios.mercadocentral.data.ItemPedido
import ar.precios.mercadocentral.data.Precio
import ar.precios.mercadocentral.data.descripcion
import java.text.NumberFormat
import java.util.Locale

private val AR = Locale("es", "AR")
private val NUM = NumberFormat.getNumberInstance(AR).apply { maximumFractionDigits = 2 }
private val PESOS = NumberFormat.getNumberInstance(AR).apply { maximumFractionDigits = 0 }
internal fun plata(v: Double) = "$ " + PESOS.format(v)
internal fun num(v: Double): String = NUM.format(v)
private fun leerNumero(s: String) = s.replace(',', '.').toDoubleOrNull()

/** Texto corto de la cantidad: "2 bultos + 5 kg". */
internal fun cantidadTexto(bultos: Int, kilos: Double) = listOfNotNull(
    if (bultos > 0) "$bultos ${if (bultos == 1) "bulto" else "bultos"}" else null,
    if (kilos > 0) "${num(kilos)} kg" else null,
).joinToString(" + ")

/** Selector +/− con el número en el medio (se puede escribir). */
@Composable
private fun Contador(
    etiqueta: String,
    texto: String,
    onTexto: (String) -> Unit,
    menos: () -> Unit,
    mas: () -> Unit,
    decimal: Boolean,
) {
    Column {
        Text(etiqueta, style = MaterialTheme.typography.labelMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = menos, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(44.dp)) {
                Text("−", style = MaterialTheme.typography.titleLarge)
            }
            OutlinedTextField(
                value = texto,
                onValueChange = onTexto,
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
                ),
                modifier = Modifier.width(96.dp).padding(horizontal = 6.dp),
            )
            FilledTonalButton(onClick = mas, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(44.dp)) {
                Text("+", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

/** Diálogo para elegir el precio del bulto y cuántos bultos (y kilos sueltos) llevo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CantidadDialog(
    precio: Precio,
    actual: ItemPedido?,
    onGuardar: (bultos: Int, kilos: Double, precioBulto: Double, tipoPrecio: String) -> Unit,
    onCerrar: () -> Unit,
    onGrafico: () -> Unit = {},
) {
    // Precios de bulto que publica el Mercado Central para este producto.
    val opciones = listOf(
        "Mín." to precio.minBulto, "Modal" to precio.modBulto, "Máx." to precio.maxBulto,
    ).filter { it.second > 0 }
    var tipo by remember {
        mutableStateOf(actual?.tipoPrecio ?: if (precio.modBulto > 0) "Modal" else opciones.firstOrNull()?.first ?: "Otro")
    }
    var otro by remember {
        mutableStateOf(if (actual?.tipoPrecio == "Otro") actual.precioBulto.toLong().toString() else "")
    }
    var bultos by remember { mutableStateOf((actual?.bultos ?: 1).toString()) }
    var kilos by remember { mutableStateOf(actual?.kilos?.takeIf { it > 0 }?.let(::num) ?: "0") }
    var verKilos by remember { mutableStateOf((actual?.kilos ?: 0.0) > 0) }

    val precioBulto = if (tipo == "Otro") {
        leerNumero(otro.replace(".", ""))?.coerceAtLeast(0.0) ?: 0.0
    } else {
        opciones.firstOrNull { it.first == tipo }?.second ?: 0.0
    }
    val precioKg = if (precio.kg > 0) precioBulto / precio.kg else precio.modKg
    val b = bultos.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val k = if (verKilos) leerNumero(kilos)?.coerceAtLeast(0.0) ?: 0.0 else 0.0
    val subtotal = b * precioBulto + k * precioKg

    AlertDialog(
        onDismissRequest = onCerrar,
        title = {
            Column {
                Text(precio.especie.lowercase().replaceFirstChar { it.uppercase() })
                Text(precio.descripcion(), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onGrafico, contentPadding = PaddingValues(0.dp)) {
                    Text("📈 Ver cómo varió el precio")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val kgBulto = if (precio.kg > 0) " de ${num(precio.kg)} kg" else ""
                Text("Precio del bulto (${Codigos.envase(precio.envase)}$kgBulto)", style = MaterialTheme.typography.labelMedium)
                // Elegir cuál de los precios del bulto se paga
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (opciones.map { it.first } + "Otro").forEach { t ->
                        FilterChip(
                            selected = tipo == t,
                            onClick = { tipo = t },
                            label = { Text(t, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                if (tipo == "Otro") {
                    OutlinedTextField(
                        value = otro,
                        onValueChange = { otro = it.filter(Char::isDigit) },
                        label = { Text("Precio por bulto que pagás") },
                        prefix = { Text("$ ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                } else {
                    Text(
                        opciones.joinToString("   ") { "${it.first} ${plata(it.second)}" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Contador(
                    "Bultos", bultos, { bultos = it.filter(Char::isDigit) },
                    menos = { bultos = (b - 1).coerceAtLeast(0).toString() },
                    mas = { bultos = (b + 1).toString() },
                    decimal = false,
                )
                if (verKilos) {
                    Contador(
                        "Kilos sueltos (${plata(precioKg)}/kg)", kilos,
                        { kilos = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                        menos = { kilos = num((k - 1).coerceAtLeast(0.0)) },
                        mas = { kilos = num(k + 1) },
                        decimal = true,
                    )
                } else {
                    TextButton(onClick = { verKilos = true }, contentPadding = PaddingValues(0.dp)) {
                        Text("+ Agregar kilos sueltos")
                    }
                }
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Subtotal", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text(plata(subtotal), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                if (b > 0 && precio.kg > 0) {
                    Text(
                        "Total: ${num(k + b * precio.kg)} kg",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onGuardar(b, k, precioBulto, tipo); onCerrar() },
                enabled = precioBulto > 0 || (b == 0 && k == 0.0),
            ) {
                Text(if (actual == null) "Agregar" else "Guardar")
            }
        },
        dismissButton = {
            Row {
                if (actual != null) {
                    TextButton(onClick = { onGuardar(0, 0.0, precioBulto, tipo); onCerrar() }) { Text("Quitar") }
                }
                TextButton(onClick = onCerrar) { Text("Cancelar") }
            }
        },
    )
}

/** Barra de abajo con el resumen del pedido. */
@Composable
fun BarraPedido(items: Collection<ItemPedido>, onAbrir: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, tonalElevation = 3.dp, onClick = onAbrir) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.ShoppingCart, null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Mi pedido · ${items.size} ${if (items.size == 1) "producto" else "productos"}",
                    fontWeight = FontWeight.Medium)
                Text("${items.sumOf { it.bultos }} bultos · ${num(items.sumOf { it.kilosTotales })} kg",
                    style = MaterialTheme.typography.bodySmall)
            }
            Text(plata(items.sumOf { it.subtotal }), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
        }
    }
}

/** Hoja con el detalle del pedido: tildar comprados, cambiar cantidades, guardar, compartir o vaciar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PedidoSheet(
    items: List<ItemPedido>,
    onCambiar: (clave: String, bultos: Int, kilos: Double) -> Unit,
    onComprado: (clave: String, comprado: Boolean) -> Unit,
    onGuardar: (nombre: String) -> Unit,
    onVaciar: () -> Unit,
    onCerrar: () -> Unit,
) {
    val ctx = LocalContext.current
    var confirmarVaciar by remember { mutableStateOf(false) }
    var pedirNombre by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onCerrar) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("Mi pedido", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Tildá cada producto cuando lo compres",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
        }
        LazyColumn(Modifier.weight(1f, fill = false)) {
            items(items, key = { it.clave }) { it ->
                FilaItemPedido(it, onComprado = { c -> onComprado(it.clave, c) }) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        MiniContador("bultos", it.bultos.toString(),
                            { onCambiar(it.clave, it.bultos - 1, it.kilos) },
                            { onCambiar(it.clave, it.bultos + 1, it.kilos) })
                        if (it.kilos > 0) {
                            Spacer(Modifier.width(8.dp))
                            MiniContador("kg", num(it.kilos),
                                { onCambiar(it.clave, it.bultos, (it.kilos - 1).coerceAtLeast(0.0)) },
                                { onCambiar(it.clave, it.bultos, it.kilos + 1) })
                        }
                    }
                }
                HorizontalDivider()
            }
        }
        Column(Modifier.padding(16.dp).navigationBarsPadding()) {
            Totales(items)
            Spacer(Modifier.height(12.dp))
            Button(onClick = { pedirNombre = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Guardar pedido en Mis pedidos")
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { compartirPedido(ctx, "Pedido", items) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Share, null); Spacer(Modifier.width(6.dp)); Text("Compartir")
                }
                OutlinedButton(onClick = { confirmarVaciar = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Delete, null); Spacer(Modifier.width(6.dp)); Text("Vaciar")
                }
            }
        }
    }

    if (pedirNombre) {
        var nombre by remember {
            mutableStateOf("Pedido " + java.text.SimpleDateFormat("EEE d/M HH:mm", AR).format(java.util.Date()))
        }
        AlertDialog(
            onDismissRequest = { pedirNombre = false },
            title = { Text("Guardar pedido") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pasa a Mis pedidos (ahí lo marcás como comprado) y el pedido actual queda vacío.",
                        style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = nombre, onValueChange = { nombre = it },
                        label = { Text("Nombre") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { pedirNombre = false; onGuardar(nombre.trim()); onCerrar() }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { pedirNombre = false }) { Text("Cancelar") } },
        )
    }

    if (confirmarVaciar) {
        AlertDialog(
            onDismissRequest = { confirmarVaciar = false },
            title = { Text("¿Vaciar el pedido?") },
            text = { Text("Se borran los ${items.size} productos anotados.") },
            confirmButton = {
                TextButton(onClick = { confirmarVaciar = false; onVaciar(); onCerrar() }) { Text("Vaciar") }
            },
            dismissButton = { TextButton(onClick = { confirmarVaciar = false }) { Text("Cancelar") } },
        )
    }
}

/** Una fila de producto con su casilla de "comprado". `extra` = controles debajo (contadores). */
@Composable
internal fun FilaItemPedido(
    it: ItemPedido,
    onComprado: (Boolean) -> Unit,
    extra: @Composable () -> Unit = {},
) {
    val tenue = if (it.comprado) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Row(Modifier.padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)) {
        Checkbox(checked = it.comprado, onCheckedChange = onComprado)
        Column(Modifier.weight(1f).padding(top = 6.dp)) {
            Row {
                Column(Modifier.weight(1f)) {
                    Text(it.especie.lowercase().replaceFirstChar { c -> c.uppercase() },
                        fontWeight = FontWeight.Medium, color = tenue,
                        textDecoration = if (it.comprado) TextDecoration.LineThrough else null)
                    Text(it.descripcion, style = MaterialTheme.typography.bodySmall, color = tenue)
                    Text("${cantidadTexto(it.bultos, it.kilos)} · ${it.tipoPrecio} ${plata(it.precioBulto)}/bulto",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                Text(plata(it.subtotal), fontWeight = FontWeight.Bold, color = tenue)
            }
            extra()
        }
    }
}

/** Total, lo ya comprado y lo que falta. */
@Composable
internal fun Totales(items: List<ItemPedido>) {
    val comprados = items.filter { it.comprado }
    Row {
        Text("Total", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        Text(plata(items.sumOf { it.subtotal }), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
    Text("${items.sumOf { it.bultos }} bultos · ${num(items.sumOf { it.kilosTotales })} kg",
        style = MaterialTheme.typography.bodySmall)
    if (comprados.isNotEmpty()) {
        Text(
            "Comprado ${comprados.size} de ${items.size}: ${plata(comprados.sumOf { it.subtotal })}" +
                " · falta ${plata(items.filterNot { it.comprado }.sumOf { it.subtotal })}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun MiniContador(unidad: String, valor: String, menos: () -> Unit, mas: () -> Unit) {
    OutlinedButton(onClick = menos, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) { Text("−") }
    Text("$valor $unidad", Modifier.widthIn(min = 64.dp), textAlign = TextAlign.Center)
    OutlinedButton(onClick = mas, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(36.dp)) { Text("+") }
}

internal fun compartirPedido(ctx: Context, titulo: String, items: List<ItemPedido>) {
    val texto = buildString {
        appendLine("$titulo – Mercado Central")
        items.forEach {
            val marca = if (it.comprado) "✓" else "•"
            appendLine("$marca ${it.especie} ${it.descripcion}: ${cantidadTexto(it.bultos, it.kilos)} = ${plata(it.subtotal)}")
        }
        appendLine("Total: ${plata(items.sumOf { it.subtotal })}")
    }
    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
    ctx.startActivity(Intent.createChooser(i, "Compartir pedido"))
}
