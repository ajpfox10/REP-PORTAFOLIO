package ar.precios.mercadocentral.data

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Lector mínimo de planillas Excel viejas (BIFF2, Excel 2.1; también BIFF3/4).
 * El Mercado Central publica sus .XLS en ese formato, que las librerías
 * modernas (Apache POI, etc.) no abren. Solo se leen textos y números,
 * que es todo lo que traen estos archivos.
 */
object Biff2Reader {

    class FormatoNoSoportado(msg: String) : Exception(msg)

    /** Devuelve la hoja como filas de celdas (String, Double o null). */
    fun leer(bytes: ByteArray): List<List<Any?>> {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (bytes.size < 4) throw FormatoNoSoportado("Archivo vacío")
        val bof = u16(buf, 0)
        if (bof !in setOf(0x0009, 0x0209, 0x0409)) {
            throw FormatoNoSoportado("No es un Excel BIFF2/3/4 (BOF=0x%04X)".format(bof))
        }

        val celdas = HashMap<Int, HashMap<Int, Any>>()
        var maxFila = -1
        var maxCol = -1
        fun poner(f: Int, c: Int, v: Any) {
            celdas.getOrPut(f) { HashMap() }[c] = v
            if (f > maxFila) maxFila = f
            if (c > maxCol) maxCol = c
        }

        var pos = 0
        while (pos + 4 <= bytes.size) {
            val tipo = u16(buf, pos)
            val largo = u16(buf, pos + 2)
            val d = pos + 4
            if (d + largo > bytes.size) break
            when (tipo) {
                // BIFF2: fila(2) col(2) atributos(3) valor
                0x0002 -> poner(u16(buf, d), u16(buf, d + 2), u16(buf, d + 7).toDouble())
                0x0003 -> poner(u16(buf, d), u16(buf, d + 2), buf.getDouble(d + 7))
                0x0004 -> {
                    val n = bytes[d + 7].toInt() and 0xFF
                    poner(u16(buf, d), u16(buf, d + 2), Cp850.decodificar(bytes, d + 8, n))
                }
                // BIFF3/4: fila(2) col(2) xf(2) valor
                0x0203 -> poner(u16(buf, d), u16(buf, d + 2), buf.getDouble(d + 6))
                0x0204 -> {
                    val n = u16(buf, d + 6)
                    poner(u16(buf, d), u16(buf, d + 2), Cp850.decodificar(bytes, d + 8, n))
                }
                0x027E -> poner(u16(buf, d), u16(buf, d + 2), rk(buf.getInt(d + 6)))
                0x000A -> break // EOF
            }
            pos = d + largo
        }

        return (0..maxFila).map { f ->
            val fila = celdas[f]
            (0..maxCol).map { c -> fila?.get(c) }
        }
    }

    private fun u16(buf: ByteBuffer, i: Int) = buf.getShort(i).toInt() and 0xFFFF

    private fun rk(v: Int): Double {
        val n = if (v and 2 != 0) {
            (v shr 2).toDouble()
        } else {
            java.lang.Double.longBitsToDouble((v.toLong() and 0xFFFFFFFCL) shl 32)
        }
        return if (v and 1 != 0) n / 100 else n
    }
}

/** Página de códigos 850 (DOS Latin-1), la que usan estos archivos (Ñ = 0xA5). */
object Cp850 {
    private const val ALTA =
        "ÇüéâäàåçêëèïîìÄÅ" +
        "ÉæÆôöòûùÿÖÜø£Ø×ƒ" +
        "áíóúñÑªº¿®¬½¼¡«»" +
        "░▒▓│┤ÁÂÀ©╣║╗╝¢¥┐" +
        "└┴┬├─┼ãÃ╚╔╩╦╠═╬¤" +
        "ðÐÊËÈıÍÎÏ┘┌█▄¦Ì▀" +
        "ÓßÔÒõÕµþÞÚÛÙýÝ¯´" +
        "­±‗¾¶§÷¸°¨·¹³²■ "

    fun decodificar(b: ByteArray, desde: Int, n: Int): String {
        val sb = StringBuilder(n)
        val hasta = minOf(desde + n, b.size)
        for (i in desde until hasta) {
            val x = b[i].toInt() and 0xFF
            sb.append(if (x < 0x80) x.toChar() else ALTA[x - 0x80])
        }
        return sb.toString()
    }
}
