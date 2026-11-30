package ar.precios.mercadocentral

import ar.precios.mercadocentral.data.ItemPedido
import ar.precios.mercadocentral.data.PedidoGuardado
import ar.precios.mercadocentral.data.PedidoJson
import ar.precios.mercadocentral.data.Rubro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PedidoTest {
    private fun item(clave: String, comprado: Boolean = false) = ItemPedido(
        clave = clave, rubro = Rubro.FRUTAS, especie = "BANANA", descripcion = "ECUADOR",
        envase = "CA", kgBulto = 20.0, precioBulto = 40000.0, precioKg = 2000.0,
        bultos = 2, kilos = 0.0, tipoPrecio = "Máx.", comprado = comprado,
    )

    @Test
    fun quedaCompradoSoloCuandoEstaTodoTildado() {
        var p = PedidoGuardado(1, "Lunes", 1, listOf(item("a"), item("b")))
        assertFalse(p.estaComprado)
        p = p.conItems(listOf(item("a", true), item("b")), ahora = 100)
        assertFalse(p.estaComprado)
        assertEquals(1, p.cantComprados)
        assertEquals(80000.0, p.totalComprado, 0.01)
        p = p.conItems(listOf(item("a", true), item("b", true)), ahora = 200)
        assertEquals(200L, p.compradoEl)
        // Destildar uno lo vuelve a pendiente
        p = p.conItems(listOf(item("a", true), item("b", false)), ahora = 300)
        assertNull(p.compradoEl)
    }

    @Test
    fun historialIdaYVuelta() {
        val lista = listOf(
            PedidoGuardado(1, "Lunes", 10, listOf(item("a", true)), compradoEl = 20),
            PedidoGuardado(2, "Martes", 30, listOf(item("b"))),
        )
        val vuelta = PedidoJson.historial(PedidoJson.historial(lista))
        assertEquals(lista, vuelta)
        assertTrue(vuelta[0].items[0].comprado)
        assertEquals("Máx.", vuelta[1].items[0].tipoPrecio)
    }
}
