package ar.precios.mercadocentral.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ar.precios.mercadocentral.BuildConfig
import ar.precios.mercadocentral.data.Codigos
import ar.precios.mercadocentral.data.ItemPedido
import ar.precios.mercadocentral.data.clave
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.precios.mercadocentral.data.Precio
import ar.precios.mercadocentral.data.Rubro
import java.text.Normalizer
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

private val AR = Locale("es", "AR")
private val PESOS = NumberFormat.getNumberInstance(AR).apply { maximumFractionDigits = 0 }
private fun pesos(v: Double) = if (v <= 0) "—" else "$ " + PESOS.format(v)
private val FECHA_LARGA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM yyyy", AR)
private val FECHA_CORTA = DateTimeFormatter.ofPattern("EEE d/M", AR)

private fun normalizar(s: String) =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PreciosScreen(vm: PreciosViewModel) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val pedido by vm.pedido.collectAsStateWithLifecycle()
    var elegido by remember { mutableStateOf<Precio?>(null) }
    var verPedido by remember { mutableStateOf(false) }
    var verMisPedidos by remember { mutableStateOf(false) }
    var verAyuda by remember { mutableStateOf(false) }
    var verOperadores by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    elegido?.let { p ->
        CantidadDialog(
            precio = p,
            actual = pedido[p.clave(e.rubro)],
            onGuardar = { b, k, precio, tipo -> vm.ponerCantidad(p, e.rubro, b, k, precio, tipo) },
            onCerrar = { elegido = null },
            onGrafico = { elegido = null; vm.graficoProducto(p) },
        )
    }
    if (verPedido && pedido.isNotEmpty()) {
        PedidoSheet(
            items = pedido.values.toList(),
            onCambiar = vm::cambiarCantidad,
            onComprado = vm::marcarComprado,
            onGuardar = vm::guardarPedido,
            onVaciar = vm::vaciarPedido,
            onCerrar = { verPedido = false },
        )
    }
    val historial by vm.historial.collectAsStateWithLifecycle()
    if (verMisPedidos) {
        MisPedidosSheet(
            pedidos = historial,
            onItemComprado = vm::marcarItemGuardado,
            onTodoComprado = vm::marcarTodoGuardado,
            onRepetir = vm::repetirGuardado,
            onBorrar = vm::borrarGuardado,
            onCerrar = { verMisPedidos = false },
        )
    }
    val act by vm.actualizacion.collectAsStateWithLifecycle()
    ActualizacionDialog(act, onBajar = vm::bajarActualizacion, onCerrar = vm::cerrarActualizacion)
    val grafico by vm.grafico.collectAsStateWithLifecycle()
    grafico?.let { GraficoSheet(it, onMeses = vm::cambiarMesesGrafico, onCerrar = vm::cerrarGrafico) }
    if (verAyuda) AyudaSheet(onCerrar = { verAyuda = false })
    val ops by vm.operadores.collectAsStateWithLifecycle()
    if (verOperadores) {
        OperadoresSheet(ops, onActualizar = { vm.cargarOperadores(forzar = true) }, onCerrar = { verOperadores = false })
    }

    Scaffold(
        bottomBar = {
            if (pedido.isNotEmpty()) BarraPedido(pedido.values) { verPedido = true }
        },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Mercado Central", fontWeight = FontWeight.Bold)
                        Text(
                            e.dia?.format(FECHA_LARGA)?.replaceFirstChar { it.uppercase() }
                                ?: "Precios mayoristas",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { verMisPedidos = true }) {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Mis pedidos")
                    }
                    IconButton(onClick = vm::actualizar, enabled = !e.cargando) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualizar")
                    }
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Más opciones")
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Operadores (naves y puestos)") },
                                leadingIcon = { Icon(Icons.Default.Place, null) },
                                onClick = { menu = false; verOperadores = true; vm.cargarOperadores() },
                            )
                            DropdownMenuItem(
                                text = { Text("Compartir la app") },
                                leadingIcon = { Icon(Icons.Default.Share, null) },
                                onClick = { menu = false; compartirApp(ctx) },
                            )
                            DropdownMenuItem(
                                text = { Text("Ayuda: qué significa cada dato") },
                                leadingIcon = { Icon(Icons.Default.Info, null) },
                                onClick = { menu = false; verAyuda = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Buscar actualización") },
                                leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                onClick = { menu = false; vm.buscarActualizacion(manual = true) },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            TabRow(selectedTabIndex = e.rubro.ordinal) {
                Rubro.entries.forEach { r ->
                    Tab(
                        selected = e.rubro == r,
                        onClick = { vm.elegirRubro(r) },
                        text = { Text(r.titulo) },
                    )
                }
            }
            if (e.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())

            e.aviso?.let {
                Text(
                    it,
                    Modifier.fillMaxWidth().background(Color(0xFFFFF3E0)).padding(8.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (e.dias.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(e.dias) { d ->
                        FilterChip(
                            selected = d == e.dia,
                            onClick = { vm.elegirDia(d) },
                            label = { Text(d.format(FECHA_CORTA)) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = e.busqueda,
                onValueChange = vm::buscar,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                placeholder = { Text("Buscar (ej: tomate, banana, Mendoza)") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (e.busqueda.isNotEmpty()) {
                        IconButton(onClick = { vm.buscar("") }) { Icon(Icons.Default.Clear, "Borrar") }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )

            val p = e.planilla
            when {
                e.error != null && p == null -> PantallaError(e.error!!, vm::actualizar)
                p == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                else -> {
                    val q = normalizar(e.busqueda.trim())
                    val grupos = remember(p, q) {
                        p.precios.filter {
                            q.isEmpty() || normalizar(
                                "${it.especie} ${it.variedad} ${it.procedencia}"
                            ).contains(q)
                        }.groupBy { it.especie }
                    }
                    e.error?.let { Text(it, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error) }
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (grupos.isEmpty()) {
                            item { Text("Sin resultados", Modifier.padding(16.dp)) }
                        }
                        grupos.forEach { (especie, lista) ->
                            stickyHeader(key = "h_$especie") {
                                Encabezado(especie, p.promedios[especie]) { vm.graficoEspecie(especie) }
                            }
                            items(lista) { fila ->
                                Fila(fila, pedido[fila.clave(e.rubro)]) { elegido = fila }
                            }
                        }
                        item {
                            Text(
                                "Fuente: Mercado Central de Buenos Aires · ${e.nombreZip ?: ""}",
                                Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(
                                onClick = { vm.buscarActualizacion(manual = true) },
                                modifier = Modifier.padding(horizontal = 8.dp),
                            ) {
                                Text("Versión ${BuildConfig.VERSION_NAME} · Buscar actualización")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Encabezado(especie: String, promedio: Double?, onGrafico: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable(onClick = onGrafico)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            especie.lowercase().replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (promedio != null && promedio > 0) {
            Text("prom. ${pesos(promedio)}/kg  📈", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun Fila(p: Precio, enPedido: ItemPedido?, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (enPedido != null) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        if (enPedido != null) {
            Text(
                "✓ Llevo ${cantidadTexto(enPedido.bultos, enPedido.kilos)} = ${plata(enPedido.subtotal)}",
                Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    listOf(p.variedad, p.procedencia).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                val kg = if (p.kg > 0) " ${num(p.kg)} kg" else ""
                val det = listOfNotNull(
                    (Codigos.envase(p.envase) + kg).trim().ifBlank { null },
                    p.calidad.ifBlank { null }?.let { Codigos.calidad(it) },
                    p.tamano.ifBlank { null },
                    Codigos.grado(p.grado).ifBlank { null },
                ).joinToString(" · ")
                Text(det, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Bulto mín. ${pesos(p.minBulto)} · máx. ${pesos(p.maxBulto)}  ·  ${pesos(p.modKg)}/kg",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    pesos(p.modBulto),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text("por bulto (modal)", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun PantallaError(msg: String, reintentar: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("No se pudieron cargar los precios", style = MaterialTheme.typography.titleMedium)
        Text(msg, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall)
        Button(onClick = reintentar) { Text("Reintentar") }
    }
}

/** Página de descarga con los pasos para instalar (GitHub Pages). */
const val PAGINA_DESCARGA = "https://ajpfox10.github.io/precios-mercado/"

/** Manda por WhatsApp (o lo que elija) el link de la página de descarga. */
fun compartirApp(ctx: android.content.Context) {
    val texto = "Te paso la app Precios Mercado Central: precios mayoristas de frutas y verduras del " +
        "Mercado Central, actualizados todos los días, y para armar tu pedido.\n\n" +
        "Bajala gratis desde acá (tiene los pasos para instalarla):\n$PAGINA_DESCARGA"
    val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
        .putExtra(android.content.Intent.EXTRA_TEXT, texto)
    ctx.startActivity(android.content.Intent.createChooser(i, "Compartir la app"))
}
