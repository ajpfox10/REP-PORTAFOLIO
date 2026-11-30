package ar.precios.mercadocentral.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ar.precios.mercadocentral.data.PuntoPrecio
import ar.precios.mercadocentral.data.Series
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

private val AR = Locale("es", "AR")
private val DIA = DateTimeFormatter.ofPattern("d/M", AR)
private val DIA_LARGO = DateTimeFormatter.ofPattern("EEE d/M/yy", AR)
private val CORTO = NumberFormat.getNumberInstance(AR).apply { maximumFractionDigits = 0 }

/** Precio abreviado para el eje: 40.000 -> "40 mil", 1.500 -> "1.500". */
private fun eje(v: Double) = if (v >= 10_000) CORTO.format(v / 1000) + " mil" else CORTO.format(v)

private val SUBE = Color(0xFFD32F2F)   // para el que compra, que suba es malo
private val BAJA = Color(0xFF2E7D32)

/** Hoja con el gráfico de evolución de un producto o del promedio de una especie. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GraficoSheet(estado: EstadoGrafico, onMeses: (Int) -> Unit, onCerrar: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onCerrar) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding()) {
            Text(estado.titulo, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(estado.subtitulo, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1 to "Este mes", 3 to "3 meses", 6 to "6 meses").forEach { (n, t) ->
                    FilterChip(selected = estado.meses == n, onClick = { onMeses(n) }, label = { Text(t) })
                }
            }
            Spacer(Modifier.height(8.dp))
            when {
                estado.cargando -> Box(Modifier.fillMaxWidth().height(260.dp), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        if (estado.meses > 1) Text("Bajando meses anteriores…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                estado.error != null -> Text(estado.error, Modifier.padding(vertical = 24.dp),
                    color = MaterialTheme.colorScheme.error)
                estado.puntos.size < 2 -> Text(
                    "No hay suficientes días con este producto para armar el gráfico.",
                    Modifier.padding(vertical = 24.dp),
                )
                else -> Contenido(estado)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Contenido(estado: EstadoGrafico) {
    val puntos = estado.puntos
    var sel by remember(puntos) { mutableStateOf(puntos.lastIndex) }
    val v = Series.variacion(puntos)!!
    val color = if (v.porcentaje > 0.05) SUBE else if (v.porcentaje < -0.05) BAJA else MaterialTheme.colorScheme.onSurface
    val flecha = if (v.porcentaje > 0.05) "▲" else if (v.porcentaje < -0.05) "▼" else "="

    // Resumen grande: cuánto subió o bajó
    Row(verticalAlignment = Alignment.Bottom) {
        Text("$flecha ${"%+.1f".format(AR, v.porcentaje)}%", style = MaterialTheme.typography.headlineMedium,
            color = color, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text(
            "${plata(v.primero.mod)} → ${plata(v.ultimo.mod)}  (${v.primero.fecha.format(DIA)} al ${v.ultimo.fecha.format(DIA)})",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp),
        )
    }
    Text(
        "Más bajo ${plata(v.masBajo.mod)} el ${v.masBajo.fecha.format(DIA)} · " +
            "más alto ${plata(v.masAlto.mod)} el ${v.masAlto.fecha.format(DIA)}",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))

    // Detalle del día tocado
    val p = puntos[sel.coerceIn(0, puntos.lastIndex)]
    Text(
        buildString {
            append(p.fecha.format(DIA_LARGO).replaceFirstChar { it.uppercase() }).append(": ")
            append(if (p.min == null) "promedio " else "modal ").append(plata(p.mod)).append(estado.unidad)
            if (p.min != null && p.max != null) append("  (mín ${plata(p.min)} · máx ${plata(p.max)})")
        },
        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium,
    )
    Spacer(Modifier.height(4.dp))
    GraficoLineas(puntos, sel) { sel = it }
    Spacer(Modifier.height(6.dp))
    Leyenda(conRango = puntos.any { it.min != null })
    Text("Tocá o deslizá sobre el gráfico para ver cada día.", style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Leyenda(conRango: Boolean) {
    val primario = MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(18.dp, 10.dp)) {
            drawLine(primario, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 3.dp.toPx())
        }
        Text(if (conRango) " Modal (el más común)" else " Promedio de la especie",
            style = MaterialTheme.typography.labelSmall)
        if (conRango) {
            Spacer(Modifier.width(12.dp))
            Canvas(Modifier.size(18.dp, 10.dp)) { drawRect(primario.copy(alpha = 0.15f)) }
            Text(" Entre mínimo y máximo", style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Gráfico de líneas dibujado a mano (sin librerías): banda mín–máx, línea modal y puntos. */
@Composable
private fun GraficoLineas(puntos: List<PuntoPrecio>, seleccionado: Int, onSeleccion: (Int) -> Unit) {
    val primario = MaterialTheme.colorScheme.primary
    val grilla = MaterialTheme.colorScheme.outlineVariant
    val textoColor = MaterialTheme.colorScheme.onSurfaceVariant
    val medidor = rememberTextMeasurer()
    val estilo = TextStyle(fontSize = 10.sp, color = textoColor)

    val valores = puntos.flatMap { listOfNotNull(it.min, it.mod, it.max) }
    var yMin = valores.min()
    var yMax = valores.max()
    if (yMax - yMin < 1) { yMin -= 1; yMax += 1 }
    val margen = (yMax - yMin) * 0.08
    yMin = (yMin - margen).coerceAtLeast(0.0); yMax += margen

    // Índice más cercano a una x tocada
    fun indice(x: Float, ancho: Float, izq: Float): Int {
        if (puntos.size < 2) return 0
        val paso = (ancho - izq) / (puntos.size - 1)
        return ((x - izq) / paso).let { Math.round(it) }.coerceIn(0, puntos.lastIndex)
    }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(240.dp)
            .pointerInput(puntos) {
                detectTapGestures { onSeleccion(indice(it.x, size.width.toFloat(), 44.dp.toPx())) }
            }
            .pointerInput(puntos) {
                detectDragGestures { c, _ -> onSeleccion(indice(c.position.x, size.width.toFloat(), 44.dp.toPx())) }
            }
    ) {
        val izq = 44.dp.toPx()          // lugar para los precios del eje
        val abajo = size.height - 18.dp.toPx() // lugar para las fechas
        val arriba = 6.dp.toPx()
        val ancho = size.width - izq
        fun x(i: Int) = izq + if (puntos.size == 1) ancho / 2 else ancho * i / (puntos.size - 1)
        fun y(v: Double) = (abajo - (v - yMin) / (yMax - yMin) * (abajo - arriba)).toFloat()

        // Grilla horizontal con precios
        for (k in 0..4) {
            val v = yMin + (yMax - yMin) * k / 4
            val yy = y(v)
            drawLine(grilla, Offset(izq, yy), Offset(size.width, yy), 1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            val t = medidor.measure(eje(v), estilo)
            drawText(t, topLeft = Offset(izq - t.size.width - 4.dp.toPx(), yy - t.size.height / 2))
        }

        // Fechas: primera, del medio y última
        listOf(0, puntos.lastIndex / 2, puntos.lastIndex).distinct().forEach { i ->
            val t = medidor.measure(puntos[i].fecha.format(DIA), estilo)
            val xx = (x(i) - t.size.width / 2).coerceIn(izq, size.width - t.size.width)
            drawText(t, topLeft = Offset(xx, abajo + 3.dp.toPx()))
        }

        // Banda entre mínimo y máximo
        val conRango = puntos.filter { it.min != null && it.max != null }
        if (conRango.size >= 2) {
            val banda = Path()
            puntos.forEachIndexed { i, p ->
                val yy = y(p.max ?: p.mod)
                if (i == 0) banda.moveTo(x(i), yy) else banda.lineTo(x(i), yy)
            }
            for (i in puntos.indices.reversed()) banda.lineTo(x(i), y(puntos[i].min ?: puntos[i].mod))
            banda.close()
            drawPath(banda, primario.copy(alpha = 0.15f))
        }

        // Línea del precio modal
        val linea = Path()
        puntos.forEachIndexed { i, p -> if (i == 0) linea.moveTo(x(i), y(p.mod)) else linea.lineTo(x(i), y(p.mod)) }
        drawPath(linea, primario, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (puntos.size <= 40) {
            puntos.forEachIndexed { i, p -> drawCircle(primario, 3.dp.toPx(), Offset(x(i), y(p.mod))) }
        }

        // Día seleccionado
        val s = seleccionado.coerceIn(0, puntos.lastIndex)
        drawLine(textoColor, Offset(x(s), arriba), Offset(x(s), abajo), 1.dp.toPx())
        drawCircle(Color.White, 6.dp.toPx(), Offset(x(s), y(puntos[s].mod)))
        drawCircle(primario, 4.5.dp.toPx(), Offset(x(s), y(puntos[s].mod)))
    }
}
