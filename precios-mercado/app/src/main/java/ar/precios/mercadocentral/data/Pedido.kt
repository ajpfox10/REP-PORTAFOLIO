package ar.precios.mercadocentral.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Un producto anotado en el pedido, con los precios del día en que se agregó. */
data class ItemPedido(
    val clave: String,
    val rubro: Rubro,
    val especie: String,
    val descripcion: String,
    val envase: String,
    val kgBulto: Double,
    val precioBulto: Double,
    val precioKg: Double,
    val bultos: Int,
    val kilos: Double,
    /** Qué precio de bulto se eligió: "Mín.", "Modal", "Máx." u "Otro" (escrito a mano). */
    val tipoPrecio: String = "Modal",
) {
    val subtotal: Double get() = bultos * precioBulto + kilos * precioKg
    /** Kilos totales: los sueltos más los que vienen en los bultos. */
    val kilosTotales: Double get() = kilos + bultos * kgBulto
}

fun Precio.clave(rubro: Rubro) =
    listOf(rubro.name, especie, variedad, procedencia, envase, kg, calidad, tamano, grado).joinToString("|")

fun Precio.descripcion() =
    listOf(variedad, procedencia, calidad.ifBlank { null }?.let { "cal. $it" }, tamano, grado)
        .filter { !it.isNullOrBlank() }.joinToString(" · ")

/** Guarda el pedido en el teléfono para que no se pierda al cerrar la app. */
class AlmacenPedido(context: Context) {
    private val prefs = context.getSharedPreferences("pedido", Context.MODE_PRIVATE)

    fun leer(): Map<String, ItemPedido> {
        val json = prefs.getString("items", null) ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ItemPedido(
                    clave = o.getString("clave"),
                    rubro = Rubro.valueOf(o.getString("rubro")),
                    especie = o.getString("especie"),
                    descripcion = o.getString("descripcion"),
                    envase = o.getString("envase"),
                    kgBulto = o.getDouble("kgBulto"),
                    precioBulto = o.getDouble("precioBulto"),
                    precioKg = o.getDouble("precioKg"),
                    bultos = o.getInt("bultos"),
                    kilos = o.getDouble("kilos"),
                    tipoPrecio = o.optString("tipoPrecio", "Modal"),
                )
            }.associateBy { it.clave }
        }.getOrDefault(emptyMap())
    }

    fun guardar(items: Collection<ItemPedido>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject()
                    .put("clave", it.clave).put("rubro", it.rubro.name).put("especie", it.especie)
                    .put("descripcion", it.descripcion).put("envase", it.envase)
                    .put("kgBulto", it.kgBulto).put("precioBulto", it.precioBulto)
                    .put("precioKg", it.precioKg).put("bultos", it.bultos).put("kilos", it.kilos)
                    .put("tipoPrecio", it.tipoPrecio)
            )
        }
        prefs.edit().putString("items", arr.toString()).apply()
    }
}
