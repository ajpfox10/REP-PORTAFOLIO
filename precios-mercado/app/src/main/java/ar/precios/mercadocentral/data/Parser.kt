package ar.precios.mercadocentral.data

import java.io.ByteArrayInputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream

object Parser {

    data class LinkZip(val rubro: Rubro, val url: String, val anio: Int, val mes: Int, val orden: Int)

    private val MESES = listOf(
        "ENE", "FEB", "MAR", "ABR", "MAY", "JUN", "JUL", "AGO", "SEP", "OCT", "NOV", "DIC",
    )

    /** Busca en el HTML de la página todos los ZIP de precios con su mes y año. */
    fun linksZip(html: String, base: String = "https://www.mercadocentral.gob.ar"): List<LinkZip> {
        val re = Regex("""href="([^"]*precios_mayoristas/[^"]+\.zip)"""", RegexOption.IGNORE_CASE)
        return re.findAll(html).mapIndexedNotNull { i, m ->
            val href = m.groupValues[1].replace("&amp;", "&")
            val url = if (href.startsWith("/")) base + href else href
            val nombre = java.net.URLDecoder.decode(url.substringAfterLast('/'), "UTF-8").uppercase()
            val rubro = when {
                "FRU" in nombre -> Rubro.FRUTAS
                "HORT" in nombre -> Rubro.HORTALIZAS
                else -> return@mapIndexedNotNull null
            }
            // Saco la palabra del rubro para que no confunda la búsqueda del mes.
            val resto = nombre.replace(Regex("^[A-Z]+"), " ")
            val mes = Regex("""(ENE|FEB|MAR|ABR|MAY|JUN|JUL|AGO|SEP|SET|OCT|NOV|DIC)[A-Z]*""")
                .find(resto)?.groupValues?.get(1)
                ?.let { if (it == "SET") 9 else MESES.indexOf(it) + 1 } ?: 0
            val anio = Regex("""\d+""").findAll(resto).map { it.value }
                .firstOrNull { it.length == 2 || it.length == 4 }
                ?.let { if (it.length == 2) 2000 + it.toInt() else it.toInt() } ?: 0
            LinkZip(rubro, url, anio, mes, i)
        }.toList()
    }

    /** El ZIP más nuevo de un rubro (por año y mes; si empatan, el que aparece último). */
    fun ultimoZip(links: List<LinkZip>, rubro: Rubro): LinkZip? =
        links.filter { it.rubro == rubro && it.mes > 0 && it.anio > 0 }
            .maxWithOrNull(compareBy<LinkZip>({ it.anio }, { it.mes }, { it.orden }))

    /** Los ZIP de los últimos `n` meses de un rubro, del más nuevo al más viejo (uno por mes). */
    fun ultimosZips(links: List<LinkZip>, rubro: Rubro, n: Int): List<LinkZip> =
        links.filter { it.rubro == rubro && it.mes > 0 && it.anio > 0 }
            .groupBy { it.anio * 12 + it.mes }
            .mapValues { (_, l) -> l.maxBy { it.orden } }
            .toSortedMap(compareByDescending { it })
            .values.take(n)

    private val NOMBRE_XLS = Regex("""R([FH])(\d{2})(\d{2})(\d{2})\.XLS""", RegexOption.IGNORE_CASE)

    /** Abre el ZIP y separa los .XLS del rubro por fecha (nombre RFddmmaa / RHddmmaa). */
    fun abrirZip(bytes: ByteArray, rubro: Rubro, nombre: String): ZipMensual {
        val dias = sortedMapOf<LocalDate, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                val m = NOMBRE_XLS.matchEntire(e.name.substringAfterLast('/')) ?: continue
                if (m.groupValues[1].uppercase()[0] != rubro.letra) continue
                val (_, _, dd, mm, aa) = m.groupValues
                val fecha = runCatching {
                    LocalDate.of(2000 + aa.toInt(), mm.toInt(), dd.toInt())
                }.getOrNull() ?: continue
                dias[fecha] = zip.readBytes()
            }
        }
        return ZipMensual(rubro, nombre, dias)
    }

    /** Convierte un .XLS en la lista de precios. Ubica las columnas por su encabezado. */
    fun planilla(xls: ByteArray, fecha: LocalDate): PlanillaDia {
        val filas = Biff2Reader.leer(xls)
        val iEnc = filas.indexOfFirst { f -> f.any { (it as? String)?.trim() == "ESP" } }
        require(iEnc >= 0) { "No encontré el encabezado (ESP) en la planilla" }
        val enc = filas[iEnc].map { (it as? String)?.trim()?.uppercase() ?: "" }

        fun col(pred: (String) -> Boolean) = enc.indexOfFirst(pred)
        val cEsp = col { it == "ESP" }
        val cVar = col { it == "VAR" }
        val cProc = col { it == "PROC" }
        val cEnv = col { it == "ENV" }
        val cKg = col { it == "KG" }
        val cCal = col { it == "CAL" }
        val cTam = col { it == "TAM" }
        val cGrado = col { it == "GRADO" }
        val cMaxKg = col { it == "MAPK" }
        val cModKg = col { it == "MOPK" }
        val cMinKg = col { it == "MIPK" }
        val cMax = col { it.startsWith("MA") && it != "MAPK" }
        val cMod = col { it.startsWith("MO") && it != "MOPK" }
        val cMin = col { it.startsWith("MI") && it != "MIPK" }

        val precios = ArrayList<Precio>()
        val promedios = LinkedHashMap<String, Double>()
        for (f in filas.drop(iEnc + 1)) {
            fun s(c: Int) = if (c < 0) "" else (f.getOrNull(c) as? String)?.trim() ?: ""
            fun n(c: Int) = if (c < 0) 0.0 else (f.getOrNull(c) as? Double) ?: 0.0
            val especie = s(cEsp)
            if (especie.isEmpty()) continue
            if (s(cVar).startsWith("Prom", ignoreCase = true)) {
                promedios[especie] = n(cModKg)
                continue
            }
            precios += Precio(
                especie = especie, variedad = s(cVar), procedencia = s(cProc),
                envase = s(cEnv), kg = n(cKg), calidad = s(cCal), tamano = s(cTam),
                grado = s(cGrado),
                maxBulto = n(cMax), modBulto = n(cMod), minBulto = n(cMin),
                maxKg = n(cMaxKg), modKg = n(cModKg), minKg = n(cMinKg),
            )
        }
        return PlanillaDia(fecha, precios, promedios)
    }
}
