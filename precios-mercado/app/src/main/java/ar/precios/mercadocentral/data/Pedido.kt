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
    /** Ya lo compré (se tilda mientras se recorre el mercado). */
    val comprado: Boolean = false,
) {
    val subtotal: Double get() = bultos * precioBulto + kilos * precioKg
    /** Kilos totales: los sueltos más los que vienen en los bultos. */
    val kilosTotales: Double get() = kilos + bultos * kgBulto
}

/** Un pedido guardado en "Mis pedidos". */
data class PedidoGuardado(
    val id: Long,
    val nombre: String,
    val creado: Long,
    val items: List<ItemPedido>,
    /** Cuándo quedó todo comprado; null = pendiente. */
    val compradoEl: Long? = null,
) {
    val total: Double get() = items.sumOf { it.subtotal }
    val totalComprado: Double get() = items.filter { it.comprado }.sumOf { it.subtotal }
    val cantComprados: Int get() = items.count { it.comprado }
    val estaComprado: Boolean get() = compradoEl != null

    /** Recalcula el estado: queda "comprado" cuando todos los ítems están tildados. */
    fun conItems(nuevos: List<ItemPedido>, ahora: Long): PedidoGuardado {
        val todos = nuevos.isNotEmpty() && nuevos.all { it.comprado }
        return copy(items = nuevos, compradoEl = if (todos) compradoEl ?: ahora else null)
    }
}

fun Precio.clave(rubro: Rubro) =
    listOf(rubro.name, especie, variedad, procedencia, envase, kg, calidad, tamano, grado).joinToString("|")

fun Precio.descripcion() =
    listOf(
        variedad, procedencia,
        calidad.ifBlank { null }?.let { Codigos.calidad(it) },
        tamano, Codigos.grado(grado),
    ).filter { !it.isNullOrBlank() }.joinToString(" · ")

/** Pasa pedidos a JSON y de vuelta (separado para poder testearlo). */
object PedidoJson {
    fun item(o: JSONObject) = ItemPedido(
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
        comprado = o.optBoolean("comprado", false),
    )

    fun item(it: ItemPedido): JSONObject = JSONObject()
        .put("clave", it.clave).put("rubro", it.rubro.name).put("especie", it.especie)
        .put("descripcion", it.descripcion).put("envase", it.envase)
        .put("kgBulto", it.kgBulto).put("precioBulto", it.precioBulto)
        .put("precioKg", it.precioKg).put("bultos", it.bultos).put("kilos", it.kilos)
        .put("tipoPrecio", it.tipoPrecio).put("comprado", it.comprado)

    fun items(arr: JSONArray) = (0 until arr.length()).map { item(arr.getJSONObject(it)) }
    fun items(lista: Collection<ItemPedido>) = JSONArray().apply { lista.forEach { put(item(it)) } }

    fun historial(json: String): List<PedidoGuardado> {
        val arr = JSONArray(json)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            PedidoGuardado(
                id = o.getLong("id"),
                nombre = o.getString("nombre"),
                creado = o.getLong("creado"),
                items = items(o.getJSONArray("items")),
                compradoEl = if (o.isNull("compradoEl")) null else o.getLong("compradoEl"),
            )
        }
    }

    fun historial(lista: List<PedidoGuardado>): String = JSONArray().apply {
        lista.forEach {
            put(
                JSONObject().put("id", it.id).put("nombre", it.nombre).put("creado", it.creado)
                    .put("items", items(it.items)).put("compradoEl", it.compradoEl ?: JSONObject.NULL)
            )
        }
    }.toString()
}

/** Guarda en el teléfono el pedido actual y "Mis pedidos", para que no se pierdan al cerrar la app. */
class AlmacenPedido(context: Context) {
    private val prefs = context.getSharedPreferences("pedido", Context.MODE_PRIVATE)

    fun leer(): Map<String, ItemPedido> {
        val json = prefs.getString("items", null) ?: return emptyMap()
        return runCatching { PedidoJson.items(JSONArray(json)).associateBy { it.clave } }
            .getOrDefault(emptyMap())
    }

    fun guardar(items: Collection<ItemPedido>) {
        prefs.edit().putString("items", PedidoJson.items(items).toString()).apply()
    }

    fun leerHistorial(): List<PedidoGuardado> {
        val json = prefs.getString("historial", null) ?: return emptyList()
        return runCatching { PedidoJson.historial(json) }.getOrDefault(emptyList())
    }

    fun guardarHistorial(lista: List<PedidoGuardado>) {
        prefs.edit().putString("historial", PedidoJson.historial(lista)).apply()
    }
}
