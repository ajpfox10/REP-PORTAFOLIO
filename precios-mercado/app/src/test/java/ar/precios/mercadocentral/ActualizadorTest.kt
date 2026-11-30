package ar.precios.mercadocentral

import ar.precios.mercadocentral.data.Actualizador
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActualizadorTest {
    @Test
    fun leeVersionJson() {
        val info = Actualizador.leerInfo(
            """{"versionCode":3,"versionName":"0.3","sha256":"abc","notas":"Hola"}"""
        )
        assertEquals(3, info.versionCode)
        assertEquals("0.3", info.versionName)
        assertEquals("Hola", info.notas)
        // Si no trae "apk", usa el del repo
        assertTrue(info.apkUrl.endsWith("/precios-mercado/release/PreciosMercadoCentral.apk"))
    }
}
