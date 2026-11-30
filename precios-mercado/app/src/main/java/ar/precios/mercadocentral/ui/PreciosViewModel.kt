package ar.precios.mercadocentral.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ar.precios.mercadocentral.BuildConfig
import ar.precios.mercadocentral.data.Actualizador
import ar.precios.mercadocentral.data.AlmacenPedido
import ar.precios.mercadocentral.data.Codigos
import ar.precios.mercadocentral.data.InfoVersion
import ar.precios.mercadocentral.data.ItemPedido
import ar.precios.mercadocentral.data.Operador
import ar.precios.mercadocentral.data.Parser
import ar.precios.mercadocentral.data.PedidoGuardado
import ar.precios.mercadocentral.data.Precio
import ar.precios.mercadocentral.data.clave
import ar.precios.mercadocentral.data.descripcion
import ar.precios.mercadocentral.data.PlanillaDia
import ar.precios.mercadocentral.data.PuntoPrecio
import ar.precios.mercadocentral.data.Series
import ar.precios.mercadocentral.data.Repositorio
import ar.precios.mercadocentral.data.RepositorioOperadores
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

    /** Tilda / destilda un producto del pedido actual como comprado. */
    fun marcarComprado(clave: String, comprado: Boolean) {
        val actual = _pedido.value[clave] ?: return
        guardarItem(clave, actual.copy(comprado = comprado))
    }

    // ---- Mis pedidos (historial) ----

    private val _historial = MutableStateFlow(almacen.leerHistorial())
    val historial: StateFlow<List<PedidoGuardado>> = _historial

    /** Pasa el pedido actual a "Mis pedidos" y deja el actual vacío para empezar otro. */
    fun guardarPedido(nombre: String) {
        val items = _pedido.value.values.toList()
        if (items.isEmpty()) return
        val ahora = System.currentTimeMillis()
        val nuevo = PedidoGuardado(ahora, nombre.ifBlank { "Pedido" }, ahora, emptyList()).conItems(items, ahora)
        cambiarHistorial { listOf(nuevo) + it }
        vaciarPedido()
    }

    fun marcarItemGuardado(id: Long, clave: String, comprado: Boolean) = cambiarGuardado(id) { p ->
        p.items.map { if (it.clave == clave) it.copy(comprado = comprado) else it }
    }

    /** Marca (o desmarca) todo el pedido como comprado. */
    fun marcarTodoGuardado(id: Long, comprado: Boolean) = cambiarGuardado(id) { p ->
        p.items.map { it.copy(comprado = comprado) }
    }

    fun borrarGuardado(id: Long) = cambiarHistorial { l -> l.filterNot { it.id == id } }

    /** Copia los productos de un pedido guardado al pedido actual (sin tildar). */
    fun repetirGuardado(id: Long) {
        val p = _historial.value.firstOrNull { it.id == id } ?: return
        _pedido.update { m -> m + p.items.associate { it.clave to it.copy(comprado = false) } }
        almacen.guardar(_pedido.value.values)
    }

    private fun cambiarGuardado(id: Long, f: (PedidoGuardado) -> List<ItemPedido>) {
        val ahora = System.currentTimeMillis()
        cambiarHistorial { l -> l.map { if (it.id == id) it.conItems(f(it), ahora) else it } }
    }

    private fun cambiarHistorial(f: (List<PedidoGuardado>) -> List<PedidoGuardado>) {
        _historial.update(f)
        almacen.guardarHistorial(_historial.value)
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

    // ---- Gráfico de evolución de precios ----

    private val _grafico = MutableStateFlow<EstadoGrafico?>(null)
    val grafico: StateFlow<EstadoGrafico?> = _grafico
    /** Planillas ya leídas, para no volver a leer el mismo Excel al cambiar de gráfico. */
    private val planillasLeidas = java.util.concurrent.ConcurrentHashMap<Pair<Rubro, LocalDate>, PlanillaDia>()
    private var trabajoGrafico: kotlinx.coroutines.Job? = null

    /** Gráfico de un producto exacto (precio por bulto). */
    fun graficoProducto(p: Precio) {
        val r = _estado.value.rubro
        val titulo = p.especie.lowercase().replaceFirstChar { it.uppercase() }
        val kg = if (p.kg > 0) " de ${p.kg.toString().removeSuffix(".0")} kg" else ""
        abrirGrafico(
            EstadoGrafico(
                titulo = titulo, subtitulo = "${p.descripcion()} · ${Codigos.envase(p.envase)}$kg · precio por bulto",
                unidad = " por bulto", rubro = r, clave = p.clave(r), especie = p.especie,
            )
        )
    }

    /** Gráfico del promedio de toda la especie ($/kg). */
    fun graficoEspecie(especie: String) {
        val r = _estado.value.rubro
        abrirGrafico(
            EstadoGrafico(
                titulo = especie.lowercase().replaceFirstChar { it.uppercase() },
                subtitulo = "Promedio de todas las variedades y procedencias · por kilo",
                unidad = "/kg", rubro = r, clave = null, especie = especie,
            )
        )
    }

    fun cambiarMesesGrafico(meses: Int) {
        _grafico.value?.let { abrirGrafico(it.copy(meses = meses)) }
    }

    fun cerrarGrafico() {
        trabajoGrafico?.cancel()
        _grafico.value = null
    }

    private fun abrirGrafico(base: EstadoGrafico) {
        trabajoGrafico?.cancel()
        _grafico.value = base.copy(cargando = true, error = null, puntos = emptyList())
        trabajoGrafico = viewModelScope.launch {
            try {
                val actual = zips[base.rubro]
                val meses = if (base.meses <= 1) {
                    listOfNotNull(actual?.let { Series.soloDelMesPrincipal(it) })
                } else {
                    repo.historico(base.rubro, base.meses, actual)
                }
                val puntos = withContext(Dispatchers.Default) {
                    val planillas = meses.flatMap { z -> z.dias.entries }.map { (d, b) ->
                        planillasLeidas.getOrPut(base.rubro to d) { Parser.planilla(b, d) }
                    }
                    if (base.clave != null) Series.producto(planillas, base.rubro, base.clave)
                    else Series.especie(planillas, base.especie)
                }
                _grafico.value = base.copy(cargando = false, puntos = puntos)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _grafico.value = base.copy(cargando = false, error = "No pude armar el gráfico: ${e.message}")
            }
        }
    }

    // ---- Operadores (naves y puestos) ----

    private val repoOperadores = RepositorioOperadores(app.filesDir)
    private val _operadores = MutableStateFlow(EstadoOperadores())
    val operadores: StateFlow<EstadoOperadores> = _operadores

    /** Carga el listado (de lo guardado si tiene menos de una semana). `forzar` = volver a bajarlo. */
    fun cargarOperadores(forzar: Boolean = false) {
        if (_operadores.value.cargando) return
        if (!forzar && _operadores.value.operadores.isNotEmpty()) return
        _operadores.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            try {
                val r = repoOperadores.cargar(forzar)
                _operadores.value = EstadoOperadores(operadores = r.operadores, actualizado = r.actualizado, aviso = r.aviso)
            } catch (e: Exception) {
                _operadores.update { it.copy(cargando = false, error = "No pude bajar el listado de operadores: ${e.message}") }
            }
        }
    }
}

data class EstadoOperadores(
    val cargando: Boolean = false,
    val operadores: List<Operador> = emptyList(),
    val actualizado: Long? = null,
    val aviso: String? = null,
    val error: String? = null,
)

data class EstadoGrafico(
    val titulo: String,
    val subtitulo: String,
    val unidad: String,
    val rubro: Rubro,
    /** Clave del producto; null = promedio de la especie. */
    val clave: String?,
    val especie: String,
    val meses: Int = 1,
    val cargando: Boolean = false,
    val error: String? = null,
    val puntos: List<PuntoPrecio> = emptyList(),
)

data class EstadoActualizacion(
    val info: InfoVersion? = null,
    val buscando: Boolean = false,
    val bajando: Boolean = false,
    val apk: File? = null,
    val alDia: Boolean = false,
    val error: String? = null,
)
