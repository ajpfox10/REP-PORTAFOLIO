package ar.precios.mercadocentral.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ar.precios.mercadocentral.data.AlmacenPedido
import ar.precios.mercadocentral.data.ItemPedido
import ar.precios.mercadocentral.data.Parser
import ar.precios.mercadocentral.data.Precio
import ar.precios.mercadocentral.data.clave
import ar.precios.mercadocentral.data.descripcion
import ar.precios.mercadocentral.data.PlanillaDia
import ar.precios.mercadocentral.data.Repositorio
import ar.precios.mercadocentral.data.Rubro
import ar.precios.mercadocentral.data.ZipMensual
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class EstadoUi(
    val rubro: Rubro = Rubro.FRUTAS,
    val cargando: Boolean = false,
    val error: String? = null,
    val aviso: String? = null,
    val nombreZip: String? = null,
    val dias: List<LocalDate> = emptyList(),
    val dia: LocalDate? = null,
    val planilla: PlanillaDia? = null,
    val busqueda: String = "",
)

class PreciosViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Repositorio(app.filesDir)
    private val zips = HashMap<Rubro, ZipMensual>()
    private val avisos = HashMap<Rubro, String?>()

    private val _estado = MutableStateFlow(EstadoUi())
    val estado: StateFlow<EstadoUi> = _estado

    init {
        elegirRubro(Rubro.FRUTAS)
    }

    fun elegirRubro(r: Rubro) {
        _estado.update { it.copy(rubro = r, error = null) }
        val zip = zips[r]
        if (zip != null) mostrar(zip, zip.dias.keys.max(), avisos[r]) else actualizar()
    }

    fun actualizar() {
        val r = _estado.value.rubro
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            try {
                val res = repo.cargar(r)
                zips[r] = res.zip
                avisos[r] = res.errorRed?.let { "Sin conexión: mostrando lo último guardado" }
                if (_estado.value.rubro == r) mostrar(res.zip, res.zip.dias.keys.max(), avisos[r])
            } catch (e: Exception) {
                if (_estado.value.rubro == r) {
                    _estado.update { it.copy(cargando = false, error = e.message ?: e.toString()) }
                }
            }
        }
    }

    fun elegirDia(d: LocalDate) {
        zips[_estado.value.rubro]?.let { mostrar(it, d, avisos[it.rubro]) }
    }

    fun buscar(texto: String) = _estado.update { it.copy(busqueda = texto) }

    // ---- Pedido: cuántos bultos / kilos llevo de cada producto ----

    private val almacen = AlmacenPedido(app)
    private val _pedido = MutableStateFlow(almacen.leer())
    val pedido: StateFlow<Map<String, ItemPedido>> = _pedido

    /** Anota (o borra, si ambas cantidades son 0) un producto con los precios del día elegido. */
    fun ponerCantidad(p: Precio, rubro: Rubro, bultos: Int, kilos: Double) {
        val k = p.clave(rubro)
        val item = ItemPedido(
            clave = k, rubro = rubro, especie = p.especie, descripcion = p.descripcion(),
            envase = p.envase, kgBulto = p.kg, precioBulto = p.modBulto, precioKg = p.modKg,
            bultos = bultos.coerceAtLeast(0), kilos = kilos.coerceAtLeast(0.0),
        )
        guardarItem(k, item)
    }

    fun cambiarCantidad(clave: String, bultos: Int, kilos: Double) {
        val actual = _pedido.value[clave] ?: return
        guardarItem(clave, actual.copy(bultos = bultos.coerceAtLeast(0), kilos = kilos.coerceAtLeast(0.0)))
    }

    fun vaciarPedido() {
        _pedido.value = emptyMap()
        almacen.guardar(emptyList())
    }

    private fun guardarItem(clave: String, item: ItemPedido) {
        _pedido.update { m ->
            m.toMutableMap().apply {
                if (item.bultos == 0 && item.kilos == 0.0) remove(clave) else put(clave, item)
            }
        }
        almacen.guardar(_pedido.value.values)
    }

    private fun mostrar(zip: ZipMensual, dia: LocalDate, aviso: String?) {
        viewModelScope.launch {
            _estado.update { it.copy(cargando = true) }
            try {
                val p = withContext(Dispatchers.Default) { Parser.planilla(zip.dias.getValue(dia), dia) }
                _estado.update {
                    it.copy(
                        cargando = false, error = null, aviso = aviso, nombreZip = zip.nombre,
                        dias = zip.dias.keys.sortedDescending(), dia = dia, planilla = p,
                    )
                }
            } catch (e: Exception) {
                _estado.update { it.copy(cargando = false, error = "No pude leer la planilla: ${e.message}") }
            }
        }
    }
}
