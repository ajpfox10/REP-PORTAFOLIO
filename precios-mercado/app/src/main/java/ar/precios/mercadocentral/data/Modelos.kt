package ar.precios.mercadocentral.data

import java.time.LocalDate

enum class Rubro(val titulo: String, val letra: Char) {
    FRUTAS("Frutas", 'F'),
    HORTALIZAS("Hortalizas", 'H'),
}

/** Una fila de la planilla: un producto con sus precios del día. */
data class Precio(
    val especie: String,
    val variedad: String,
    val procedencia: String,
    val envase: String,
    val kg: Double,
    val calidad: String,
    val tamano: String,
    val grado: String,
    val maxBulto: Double,
    val modBulto: Double,
    val minBulto: Double,
    val maxKg: Double,
    val modKg: Double,
    val minKg: Double,
)

/** Los precios de un día. `promedios` = fila "Prom.Esp." de cada especie ($/kg modal). */
data class PlanillaDia(
    val fecha: LocalDate,
    val precios: List<Precio>,
    val promedios: Map<String, Double>,
)

/** Un ZIP mensual descargado, con un .XLS por cada día hábil. */
data class ZipMensual(
    val rubro: Rubro,
    val nombre: String,
    val dias: Map<LocalDate, ByteArray>,
)
