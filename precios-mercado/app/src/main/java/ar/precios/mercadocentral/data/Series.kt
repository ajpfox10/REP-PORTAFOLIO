package ar.precios.mercadocentral.data

import java.time.LocalDate

/** Un punto del gráfico: precios de un día. `min`/`max` son null cuando no aplican (promedios). */
data class PuntoPrecio(val fecha: LocalDate, val min: Double?, val mod: Double, val max: Double?)

/** Resumen de cómo se movió el precio en el período. */
data class Variacion(
    val primero: PuntoPrecio,
    val ultimo: PuntoPrecio,
    val masBajo: PuntoPrecio,
    val masAlto: PuntoPrecio,
) {
    /** Variación del precio modal entre el primer y el último día, en %. */
    val porcentaje: Double get() = if (primero.mod > 0) (ultimo.mod - primero.mod) / primero.mod * 100 else 0.0
}

object Series {

    /** Precios mín/modal/máx POR BULTO de un producto exacto, día por día. */
    fun producto(planillas: List<PlanillaDia>, rubro: Rubro, clave: String): List<PuntoPrecio> =
        planillas.sortedBy { it.fecha }.mapNotNull { p ->
            p.precios.firstOrNull { it.clave(rubro) == clave && it.modBulto > 0 }?.let {
                PuntoPrecio(p.fecha, it.minBulto.takeIf { v -> v > 0 }, it.modBulto, it.maxBulto.takeIf { v -> v > 0 })
            }
        }

    /** Promedio de la especie ($/kg, fila "Prom.Esp."), día por día. */
    fun especie(planillas: List<PlanillaDia>, especie: String): List<PuntoPrecio> =
        planillas.sortedBy { it.fecha }.mapNotNull { p ->
            p.promedios[especie]?.takeIf { it > 0 }?.let { PuntoPrecio(p.fecha, null, it, null) }
        }

    fun variacion(puntos: List<PuntoPrecio>): Variacion? {
        if (puntos.isEmpty()) return null
        return Variacion(
            primero = puntos.first(),
            ultimo = puntos.last(),
            masBajo = puntos.minBy { it.mod },
            masAlto = puntos.maxBy { it.mod },
        )
    }

    /**
     * Deja solo los días del mes indicado. Algunos ZIP traen planillas coladas de otro
     * mes (p. ej. el de noviembre 2026 trae RF010726, de julio).
     */
    fun soloDelMes(zip: ZipMensual, anio: Int, mes: Int): ZipMensual =
        zip.copy(dias = zip.dias.filterKeys { it.year == anio && it.monthValue == mes })

    /** Igual que [soloDelMes], tomando el mes del día más nuevo del ZIP. */
    fun soloDelMesPrincipal(zip: ZipMensual): ZipMensual {
        val ultimo = zip.dias.keys.maxOrNull() ?: return zip
        return soloDelMes(zip, ultimo.year, ultimo.monthValue)
    }
}
