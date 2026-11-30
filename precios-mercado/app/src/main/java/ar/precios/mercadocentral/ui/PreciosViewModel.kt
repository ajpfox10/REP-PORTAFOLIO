package ar.precios.mercadocentral.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ar.precios.mercadocentral.BuildConfig
import ar.precios.mercadocentral.data.Actualizador
import ar.precios.mercadocentral.data.AlmacenPedido
import ar.precios.mercadocentral.data.InfoVersion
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
import java.io.File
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
    fun ponerCantidad(
        p: Precio, rubro: Rubro, bultos: Int, kilos: Double, precioBulto: Double, tipoPrecio: String,
    ) {
        val k = p.clave(rubro)
        // El kilo suelto se cobra proporcional al precio de bulto elegido.
        val precioKg = if (p.kg > 0) precioBulto / p.kg else p.modKg
        val item = ItemPedido(
            clave = k, rubro = rubro, especie = p.especie, descripcion = p.descripcion(),
            envase = p.envase, kgBulto = p.kg, precioBulto = precioBulto, precioKg = precioKg,
            bultos = bultos.coerceAtLeast(0), kilos = kilos.coerceAtLeast(0.0), tipoPrecio = tipoPrecio,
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

    // ---- Actualización automática de la app ----

    private val _actualizacion = MutableStateFlow(EstadoActualizacion())
    val actualizacion: StateFlow<EstadoActualizacion> = _actualizacion

    init {
        buscarActualizacion(manual = false)
    }

    /** Se fija en GitHub si hay una versión más nueva. `manual` = lo pidió el usuario. */
    fun buscarActualizacion(manual: Boolean) {
        viewModelScope.launch {
            if (manual) _actualizacion.value = EstadoActualizacion(buscando = true)
            try {
                val info = Actualizador.buscar(BuildConfig.VERSION_CODE)
                _actualizacion.value = EstadoActualizacion(info = info, alDia = manual && info == null)
            } catch (e: Exception) {
                // En el chequeo automático no molesto con errores (p. ej. sin internet)
                _actualizacion.value =
                    if (manual) EstadoActualizacion(error = "No pude buscar actualizaciones: ${e.message}")
                    else EstadoActualizacion()
            }
        }
    }

    fun bajarActualizacion() {
        val info = _actualizacion.value.info ?: return
        viewModelScope.launch {
            _actualizacion.update { it.copy(bajando = true, error = null) }
            try {
                val destino = File(getApplication<Application>().cacheDir, "actualizacion/PreciosMercadoCentral.apk")
                val f = Actualizador.bajarApk(info, destino)
                _actualizacion.update { it.copy(bajando = false, apk = f) }
            } catch (e: Exception) {
                _actualizacion.update { it.copy(bajando = false, error = e.message ?: e.toString()) }
            }
        }
    }

    fun cerrarActualizacion() {
        _actualizacion.value = EstadoActualizacion()
    }
}

data class EstadoActualizacion(
    val info: InfoVersion? = null,
    val buscando: Boolean = false,
    val bajando: Boolean = false,
    val apk: File? = null,
    val alDia: Boolean = false,
    val error: String? = null,
)
