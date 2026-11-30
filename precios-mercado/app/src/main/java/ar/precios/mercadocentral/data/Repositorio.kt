package ar.precios.mercadocentral.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Baja la página de precios mayoristas, elige el ZIP más nuevo de cada rubro
 * y lo guarda en el teléfono para poder verlo sin conexión.
 */
class Repositorio(private val dirCache: File) {

    companion object {
        const val PAGINA = "https://www.mercadocentral.gob.ar/informaci%C3%B3n/precios-mayoristas"
    }

    data class Resultado(val zip: ZipMensual, val desdeCache: Boolean, val errorRed: String?)

    suspend fun cargar(rubro: Rubro): Resultado = withContext(Dispatchers.IO) {
        try {
            val html = String(bajar(PAGINA), Charsets.UTF_8)
            val link = Parser.ultimoZip(Parser.linksZip(html), rubro)
                ?: error("No encontré ningún ZIP de ${rubro.titulo} en la página")
            val bytes = bajar(link.url)
            val nombre = java.net.URLDecoder.decode(link.url.substringAfterLast('/'), "UTF-8")
            val zip = Parser.abrirZip(bytes, rubro, nombre)
            if (zip.dias.isEmpty()) error("El ZIP $nombre no trae planillas de ${rubro.titulo}")
            archivo(rubro).writeBytes(bytes)
            archivoNombre(rubro).writeText(nombre)
            Resultado(zip, desdeCache = false, errorRed = null)
        } catch (e: Exception) {
            val cache = archivo(rubro)
            if (!cache.exists()) throw e
            val nombre = archivoNombre(rubro).takeIf { it.exists() }?.readText() ?: "guardado"
            Resultado(Parser.abrirZip(cache.readBytes(), rubro, nombre), true, e.message ?: e.toString())
        }
    }

    private fun archivo(r: Rubro) = File(dirCache, "${r.name.lowercase()}.zip")
    private fun archivoNombre(r: Rubro) = File(dirCache, "${r.name.lowercase()}.txt")

    private fun bajar(url: String): ByteArray {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 20_000
        con.readTimeout = 60_000
        con.instanceFollowRedirects = true
        con.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) PreciosMercadoCentral")
        try {
            val code = con.responseCode
            if (code !in 200..299) error("HTTP $code al bajar $url")
            return con.inputStream.use { it.readBytes() }
        } finally {
            con.disconnect()
        }
    }
}
