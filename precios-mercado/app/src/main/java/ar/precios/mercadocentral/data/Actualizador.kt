package ar.precios.mercadocentral.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Lo que publica `release/version.json` en el repo de GitHub. */
data class InfoVersion(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val notas: String,
)

/**
 * Busca si hay una versión nueva publicada y baja el APK.
 * El APK y version.json los genera `publicar.cmd` en la carpeta release/
 * y se suben al repo con sync-repos.cmd + git_sync.bat.
 */
object Actualizador {
    private const val BASE =
        "https://raw.githubusercontent.com/ajpfox10/REP-PORTAFOLIO/main/precios-mercado/release/"
    const val URL_VERSION = BASE + "version.json"

    fun leerInfo(json: String): InfoVersion {
        val o = JSONObject(json)
        return InfoVersion(
            versionCode = o.getInt("versionCode"),
            versionName = o.getString("versionName"),
            apkUrl = o.optString("apk", BASE + "PreciosMercadoCentral.apk"),
            sha256 = o.optString("sha256", ""),
            notas = o.optString("notas", ""),
        )
    }

    /** Devuelve la versión publicada si es más nueva que la instalada, o null. */
    suspend fun buscar(versionActual: Int): InfoVersion? = withContext(Dispatchers.IO) {
        // "?t=" evita que el caché de GitHub devuelva un version.json viejo
        val info = leerInfo(String(bajar("$URL_VERSION?t=${System.currentTimeMillis() / 60_000}"), Charsets.UTF_8))
        info.takeIf { it.versionCode > versionActual }
    }

    /** Baja el APK a `destino` y verifica que no venga corrupto. */
    suspend fun bajarApk(info: InfoVersion, destino: File): File = withContext(Dispatchers.IO) {
        val bytes = bajar(info.apkUrl)
        if (info.sha256.isNotBlank()) {
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
                .joinToString("") { "%02x".format(it) }
            if (!hash.equals(info.sha256, ignoreCase = true)) {
                error("El APK bajado no coincide con el publicado (descarga incompleta). Probá de nuevo.")
            }
        }
        destino.parentFile?.mkdirs()
        destino.writeBytes(bytes)
        destino
    }

    private fun bajar(url: String): ByteArray {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 20_000
        con.readTimeout = 60_000
        con.setRequestProperty("User-Agent", "PreciosMercadoCentral-Android")
        try {
            val code = con.responseCode
            if (code !in 200..299) error("HTTP $code al buscar la actualización")
            return con.inputStream.use { it.readBytes() }
        } finally {
            con.disconnect()
        }
    }
}
