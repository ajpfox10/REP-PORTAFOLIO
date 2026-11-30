package ar.precios.mercadocentral.data

/**
 * Códigos que usan las planillas, según la "tabla de referencias" oficial publicada
 * en la página de precios mayoristas del Mercado Central (img/Precios-referentes.jpg).
 */
object Codigos {
    val CALIDAD = linkedMapOf(
        "1A" to "Primera", "2A" to "Segunda", "3A" to "Tercera",
        "SP" to "Superior", "EL" to "Elegido", "CL" to "Comercial", "CN" to "Común", "EC" to "Económico",
    )
    val GRADO = linkedMapOf(
        "INV" to "Invernáculo", "TRA" to "Tratado", "CEP" to "Cepillado", "LAV" to "Lavado",
        "ATM" to "Atmósfera controlada", "PRE" to "Preenfriado", "MAD" to "Maduro",
        "SF" to "Smart Fresh", "CAM" to "Cámara de frío",
    )
    val ENVASE = linkedMapOf(
        "AP" to "Argen-Pool", "AT" to "Atado", "BA" to "Bandeja", "BO" to "Bolsa", "CA" to "Caja",
        "CJ" to "Cajón", "CT" to "Caja telescópica", "GR" to "Granel", "IF" to "IFCO", "JA" to "Jaula",
        "MA" to "Mark 4", "PE" to "Perdido (no retornable)", "PL" to "Plafom", "PQ" to "Paquete",
        "RT" to "Ristra 100", "SM" to "San Martín", "ST" to "Standard", "SU" to "Sudafricano",
        "TO" to "Toro", "TT" to "Torito",
    )

    /** Devuelve el nombre si el código es conocido; si no, el código tal cual. */
    private fun buscar(tabla: Map<String, String>, codigo: String): String {
        val c = codigo.trim()
        if (c.isEmpty()) return ""
        val normal = c.uppercase().replace("ª", "A").replace("º", "A")
        return tabla[normal] ?: c
    }

    fun calidad(c: String) = buscar(CALIDAD, c)
    fun grado(c: String) = buscar(GRADO, c)
    fun envase(c: String) = buscar(ENVASE, c)
}
