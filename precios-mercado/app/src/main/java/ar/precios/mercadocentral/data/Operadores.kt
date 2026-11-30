package ar.precios.mercadocentral.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Un espacio (puesto) del operador, tal como lo publica el Mercado (ej. "P11M24").
 * Los códigos P01..P12 + M## son las 12 naves del área frutihortícola (54 módulos cada una):
 * P11M24 = Nave 11, módulo 24. Los otros prefijos (PEV, SA, TI, ESTP…) son otros sectores
 * que el Mercado no explica, y se muestran tal cual.
 */
data class Espacio(val codigo: String) {
    private val m = Regex("""P(\d{1,2})M(\d+)""").matchEntire(codigo.uppercase())
    val nave: Int? = m?.groupValues?.get(1)?.toInt()?.takeIf { it in 1..12 }
    val modulo: Int? = if (nave != null) m?.groupValues?.get(2)?.toInt() else null
    val texto: String = if (nave != null) "Nave $nave · módulo $modulo" else codigo
}

data class Operador(
    val razonSocial: String,
    val cuit: String,
    val tipo: String,
    val numero: String,
    val espacios: List<Espacio>,
) {
    val naves: Set<Int> get() = espacios.mapNotNull { it.nave }.toSet()
}

object OperadoresParser {
    private val FILA = Regex("""(?is)<tr[^>]*>(.*?)</tr>""")
    private val CELDA = Regex("""(?is)<t[hd][^>]*>(.*?)</t[hd]>""")
    private val TAG = Regex("""<[^>]+>""")
    private val ESPACIOS = Regex("""\s+""")

    private fun limpiar(s: String) = ESPACIOS.replace(
        TAG.replace(s, "").replace("&nbsp;", " ").replace("&amp;", "&")
            .replace("&quot;", "\"").replace("&#039;", "'").replace("&lt;", "<").replace("&gt;", ">"),
        " ",
    ).trim()

    /** Lee la tabla de "Operadores activos": Razón Social, CUIT, Tipo, Nº de operador, Espacios. */
    fun leer(html: String): List<Operador> = FILA.findAll(html).mapNotNull { fila ->
        val c = CELDA.findAll(fila.groupValues[1]).map { limpiar(it.groupValues[1]) }.toList()
        if (c.size < 5 || c[0].startsWith("Raz", ignoreCase = true) || c[0].isBlank()) return@mapNotNull null
        Operador(
            razonSocial = c[0].trimEnd('.', ' '),
            cuit = c[1], tipo = c[2], numero = c[3].trimStart('0'),
            espacios = c[4].split(',').map { it.trim() }.filter { it.isNotEmpty() }.map(::Espacio)
                .sortedWith(compareBy({ it.nave ?: 99 }, { it.modulo ?: 0 }, { it.codigo })),
        )
    }.toList()
}

/** Baja el listado de operadores y lo guarda una semana en el teléfono. */
class RepositorioOperadores(private val dir: File) {
    companion object {
        const val URL_OPERADORES = "https://www.mercadocentral.gob.ar/x40price/clientesactivos.php"
        private const val UNA_SEMANA = 7L * 24 * 3600 * 1000
    }

    data class Resultado(val operadores: List<Operador>, val actualizado: Long, val aviso: String?)

    private val cache get() = File(dir, "operadores.html")

    suspend fun cargar(forzar: Boolean): Resultado = withContext(Dispatchers.IO) {
        val f = cache
        val fresco = f.exists() && System.currentTimeMillis() - f.lastModified() < UNA_SEMANA
        if (fresco && !forzar) return@withContext Resultado(OperadoresParser.leer(f.readText()), f.lastModified(), null)
        try {
            val html = bajar(URL_OPERADORES)
            val lista = OperadoresParser.leer(html)
            if (lista.isEmpty()) error("La página de operadores no trajo datos")
            f.writeText(html)
            Resultado(lista, f.lastModified(), null)
        } catch (e: Exception) {
            if (!f.exists()) throw e
            Resultado(OperadoresParser.leer(f.readText()), f.lastModified(), "Sin conexión: mostrando el listado guardado")
        }
    }

    private fun bajar(url: String): String {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 20_000
        con.readTimeout = 60_000
        con.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) PreciosMercadoCentral")
        try {
            if (con.responseCode !in 200..299) error("HTTP ${con.responseCode} al bajar los operadores")
            return con.inputStream.use { String(it.readBytes(), Charsets.UTF_8) }
        } finally {
            con.disconnect()
        }
    }
}
