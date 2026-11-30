package ar.precios.mercadocentral

import ar.precios.mercadocentral.data.Espacio
import ar.precios.mercadocentral.data.OperadoresParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OperadoresTest {
    // Datos inventados con la misma forma que la tabla del Mercado (no se suben datos reales al repo)
    private val html = """
        <table><tr><th>Razón Social</th><th>Nº de CUIT</th><th>Tipo de Empresa</th><th>Operador Nº</th><th>Espacios del Operador</th></tr>
        <tr><td>FRUTAS DEL SUR S.R.L. .</td><td>30-00000000-1</td><td>Sociedad Responsabilidad Limitada</td><td>0000001234</td><td>P11M24, P02M03, SA6M15</td></tr>
        <tr><td>PEREZ &amp; HIJOS</td><td>20-00000000-2</td><td>Entidad Unipersonal</td><td>0000000077</td><td>PEV3FF0028</td></tr>
        </table>
    """

    @Test
    fun leeLaTabla() {
        val l = OperadoresParser.leer(html)
        assertEquals(2, l.size)
        val a = l[0]
        assertEquals("FRUTAS DEL SUR S.R.L", a.razonSocial)
        assertEquals("1234", a.numero)
        // Ordenados por nave y módulo; los códigos desconocidos al final
        assertEquals(listOf("P02M03", "P11M24", "SA6M15"), a.espacios.map { it.codigo })
        assertEquals(setOf(2, 11), a.naves)
        assertEquals("PEREZ & HIJOS", l[1].razonSocial)
    }

    /** Con OPERADORES_HTML=<archivo bajado de la web> prueba el listado real (no se sube al repo). */
    @Test
    fun listadoReal() {
        val ruta = System.getenv("OPERADORES_HTML")
        org.junit.Assume.assumeTrue(ruta != null)
        val l = OperadoresParser.leer(java.io.File(ruta!!).readText())
        println("Operadores reales: ${l.size}, con nave 1-12: ${l.count { it.naves.isNotEmpty() }}")
        org.junit.Assert.assertTrue(l.size > 1000)
        assertEquals((1..12).toSet(), l.flatMap { it.naves }.toSet())
    }

    @Test
    fun interpretaNaveYModulo() {
        val e = Espacio("P11M24")
        assertEquals(11, e.nave); assertEquals(24, e.modulo)
        assertEquals("Nave 11 · módulo 24", e.texto)
        assertNull(Espacio("PEV3FF0028").nave)
        assertEquals("SA6M15", Espacio("SA6M15").texto)
        assertNull(Espacio("P13M01").nave) // solo hay 12 naves
    }
}
