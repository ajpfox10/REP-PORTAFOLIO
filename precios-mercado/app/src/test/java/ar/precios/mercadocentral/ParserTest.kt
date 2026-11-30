package ar.precios.mercadocentral

import ar.precios.mercadocentral.data.Parser
import ar.precios.mercadocentral.data.Rubro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ParserTest {

    private fun recurso(n: String) = javaClass.classLoader!!.getResourceAsStream(n)!!.readBytes()

    @Test
    fun eligeElUltimoZipDeCadaRubro() {
        val links = Parser.linksZip(String(recurso("page.html")))
        assertTrue(links.size >= 20)
        val f = Parser.ultimoZip(links, Rubro.FRUTAS)!!
        val h = Parser.ultimoZip(links, Rubro.HORTALIZAS)!!
        assertTrue(f.url, f.url.endsWith("FRUTAS_NOVIEMBRE-26_0.zip"))
        assertTrue(h.url, h.url.endsWith("HORTALIZA_NOVIEMBRE-26.zip"))
        // Todos los links deberían tener mes y año reconocidos (incluye "FRUTRAS", "SEPTIENBRE"...)
        links.forEach { assertTrue(it.url, it.mes in 1..12 && it.anio == 2026) }
    }

    @Test
    fun leeFrutasDelUltimoDia() {
        val zip = Parser.abrirZip(recurso("frutas.zip"), Rubro.FRUTAS, "frutas")
        val ultimo = zip.dias.keys.max()
        assertEquals(LocalDate.of(2026, 11, 30), ultimo)
        val p = Parser.planilla(zip.dias[ultimo]!!, ultimo)
        val anana = p.precios.first { it.especie == "ANANA" && it.procedencia == "ECUADOR" }
        assertEquals("PIÑA", anana.variedad)
        assertEquals(42000.0, anana.modBulto, 0.01)
        assertEquals(1909.09, anana.modKg, 0.01)
        assertEquals(2037.88, p.promedios["ANANA"]!!, 0.01)
        println("Frutas ${p.fecha}: ${p.precios.size} precios, ${p.promedios.size} especies")
    }

    @Test
    fun leeHortalizasDelUltimoDia() {
        val zip = Parser.abrirZip(recurso("hortalizas.zip"), Rubro.HORTALIZAS, "hort")
        val ultimo = zip.dias.keys.max()
        assertEquals(LocalDate.of(2026, 11, 30), ultimo)
        val p = Parser.planilla(zip.dias[ultimo]!!, ultimo)
        val acelga = p.precios.first { it.especie == "ACELGA" }
        assertEquals("BS. AS.", acelga.procedencia)
        assertEquals(700.0, acelga.modKg, 0.01)
        println("Hortalizas ${p.fecha}: ${p.precios.size} precios, ${p.promedios.size} especies")
        // Todos los días del ZIP se tienen que poder leer
        zip.dias.forEach { (d, b) -> assertTrue(Parser.planilla(b, d).precios.isNotEmpty()) }
    }
}
