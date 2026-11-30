package ar.precios.mercadocentral

import ar.precios.mercadocentral.data.Parser
import ar.precios.mercadocentral.data.Rubro
import ar.precios.mercadocentral.data.Series
import ar.precios.mercadocentral.data.clave
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SeriesTest {
    private fun recurso(n: String) = javaClass.classLoader!!.getResourceAsStream(n)!!.readBytes()

    @Test
    fun ultimosZipsUnoPorMesDelMasNuevoAlMasViejo() {
        val links = Parser.linksZip(String(recurso("page.html")))
        val ult = Parser.ultimosZips(links, Rubro.FRUTAS, 3)
        assertEquals(listOf(11, 10, 9), ult.map { it.mes })
        assertTrue(ult[2].url, ult[2].url.contains("SEPTIEMBRE"))
    }

    @Test
    fun serieDeUnProductoEnElMes() {
        val zip = Series.soloDelMesPrincipal(Parser.abrirZip(recurso("frutas.zip"), Rubro.FRUTAS, "f"))
        // Saca la planilla colada de julio (RF010726)
        assertTrue(zip.dias.keys.all { it.monthValue == 11 })
        val planillas = zip.dias.map { (d, b) -> Parser.planilla(b, d) }
        val hoy = planillas.first { it.fecha == LocalDate.of(2026, 11, 30) }
        val banana = hoy.precios.first { it.especie == "BANANA" && it.procedencia == "ECUADOR" && it.tamano == "GRANDE" }

        val serie = Series.producto(planillas, Rubro.FRUTAS, banana.clave(Rubro.FRUTAS))
        assertTrue("puntos: ${serie.size}", serie.size >= 10)
        assertEquals(serie.sortedBy { it.fecha }, serie)
        assertEquals(41000.0, serie.last().max!!, 0.01)
        assertEquals(40000.0, serie.last().mod, 0.01)

        val prom = Series.especie(planillas, "BANANA")
        assertEquals(planillas.size, prom.size)
        val v = Series.variacion(serie)!!
        println("Banana Ecuador grande: ${serie.first().fecha} ${serie.first().mod} -> ${serie.last().mod} (${"%.1f".format(v.porcentaje)}%)")
    }
}
