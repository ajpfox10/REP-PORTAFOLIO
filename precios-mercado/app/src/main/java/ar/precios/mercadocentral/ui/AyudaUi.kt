package ar.precios.mercadocentral.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ar.precios.mercadocentral.BuildConfig
import ar.precios.mercadocentral.data.Codigos

/** Pantalla de ayuda: qué significa cada precio y cada dato del Excel del Mercado Central. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AyudaSheet(onCerrar: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onCerrar) {
        Column(
            Modifier.padding(horizontal = 16.dp).verticalScroll(rememberScrollState()).navigationBarsPadding()
        ) {
            Text("Ayuda", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            Seccion("Mínimo, modal y máximo")
            Parrafo("Cada día el Mercado Central informa tres precios por producto:")
            Item("Mínimo", "el precio más bajo que se pagó ese día. Suele ser la mercadería de menor calidad o la que quedó al final.")
            Item("Modal", "el precio MÁS COMÚN: el que se pagó en la mayoría de las ventas (viene de \"moda\", en estadística). Es el más representativo.")
            Item("Máximo", "el precio más alto. Suele ser lo mejor o lo primero que entró.")
            Parrafo("Ejemplo: banana de Ecuador, caja de 20 kg → mínimo \$ 38.000, modal \$ 40.000, máximo \$ 41.000. Casi todos la pagaron \$ 40.000.")
            Parrafo("El \"prom.\" que aparece al lado de cada especie es el promedio por kilo de todas sus variedades y procedencias.")

            Seccion("¿Dice en qué nave o puesto?")
            Parrafo("No. Las planillas son un relevamiento del Departamento de Estadísticas y Precios del Mercado: dan el precio general de cada producto, sin nave, puesto ni vendedor. Sirven de referencia para saber si lo que te cobran está bien.")
            Parrafo("La venta frutihortícola mayorista está en las Naves 1 a 12. En el menú ⋮ → \"Operadores (naves y puestos)\" está el listado oficial de operadores activos con sus puestos: se busca por nombre, CUIT o puesto, y se filtra por nave. El listado no dice qué vende cada uno.")
            Item("P11M24", "Nave 11, módulo 24. P01 a P12 son las 12 naves (cada una tiene 54 módulos).")
            Item("Otros códigos", "PEV, SA, TI, ESTP, PS… son otros sectores del Mercado que la web no explica; se muestran tal cual.")

            Seccion("Qué es cada dato")
            Item("Especie", "el producto: banana, tomate, papa…")
            Item("Variedad", "Cavendish, Perita, Red Globe… (a veces viene vacía).")
            Item("Procedencia", "de dónde viene: provincia o país (Bs. As., Mendoza, Ecuador…).")
            Item("Kg", "lo que pesa el bulto.")
            Item("Tamaño", "grande, mediano, chico o el calibre (por ejemplo 010/012 = cantidad de frutas por caja).")
            Parrafo("En el Excel original las columnas se llaman ESP, VAR, PROC, ENV, KG, CAL, TAM y GRADO; los precios por bulto son MA (máximo), MO (modal) y MI (mínimo) seguidos de la fecha (MO301126 = modal del 30/11/26), y MAPK, MOPK, MIPK son los mismos por kilo.")

            Seccion("Códigos (tabla oficial del Mercado Central)")
            Tabla("Calidad (CAL)", Codigos.CALIDAD)
            Tabla("Grado (GRADO)", Codigos.GRADO)
            Tabla("Envase (ENV)", Codigos.ENVASE)
            Parrafo("\"Perdido\" quiere decir envase no retornable: se lo lleva el comprador.")

            Seccion("Horarios del sector mayorista")
            Item("Venta", "lunes, miércoles y viernes de 2 a 11 h; martes y jueves de 4 a 11 h.")
            Item("Feria minorista", "lunes a viernes de 8 a 17 h; sábados, domingos y feriados de 7 a 18 h.")
            Parrafo("Fuente: página de horarios del Mercado Central (2026). Pueden cambiar en feriados.")

            Seccion("Gráfico de precios")
            Parrafo("Tocá un producto y después \"Ver cómo varió el precio\", o tocá el nombre de la especie (la franja verde) para ver su promedio. Podés ver este mes o los últimos 3 o 6 meses.")
            Item("▲ en rojo", "el precio subió en el período.")
            Item("▼ en verde", "el precio bajó.")
            Parrafo("La línea es el precio modal de cada día y la franja sombreada va del mínimo al máximo. Tocá o deslizá el dedo sobre el gráfico para ver cada día.")

            Seccion("Pedido")
            Parrafo("Tocá un producto, elegí qué precio de bulto pagás (Mín., Modal, Máx. u Otro si arreglaste otro precio) y cuántos bultos. Abajo se va sumando el total.")
            Parrafo("En Mi pedido tildás cada producto cuando lo comprás. Con \"Guardar pedido\" pasa a Mis pedidos (ícono de lista arriba), donde queda como Pendiente, En curso o Comprado.")

            Seccion("De dónde salen los datos")
            Parrafo("De la página oficial de precios mayoristas del Mercado Central de Buenos Aires (mercadocentral.gob.ar), que publica un Excel por día hábil. La app baja el más nuevo cada vez que se abre. Esta app no es oficial del Mercado Central.")

            Spacer(Modifier.height(12.dp))
            Text("Versión ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Seccion(t: String) {
    Spacer(Modifier.height(16.dp))
    HorizontalDivider()
    Spacer(Modifier.height(10.dp))
    Text(t, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun Tabla(titulo: String, codigos: Map<String, String>) {
    Text(titulo, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
    codigos.forEach { (c, nombre) ->
        Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
            Text(c, Modifier.width(56.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary)
            Text(nombre, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Parrafo(t: String) {
    Text(t, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp))
}

@Composable
private fun Item(nombre: String, texto: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text("•", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(6.dp))
        Text(
            buildString { append(nombre); append(": "); append(texto) },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
