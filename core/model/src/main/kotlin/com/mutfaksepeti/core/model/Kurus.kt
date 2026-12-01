package com.mutfaksepeti.core.model

/**
 * Money in Turkish kuruş (1 ₺ = 100 kuruş). Never use floating point for money.
 */
@JvmInline
value class Kurus(val value: Long) : Comparable<Kurus> {
    operator fun plus(other: Kurus) = Kurus(value + other.value)
    operator fun minus(other: Kurus) = Kurus(value - other.value)
    operator fun times(factor: Long) = Kurus(value * factor)
    override fun compareTo(other: Kurus): Int = value.compareTo(other.value)

    /**
     * Formats as tr-TR currency with the symbol after the amount, e.g. `1.842,50 ₺`.
     * Implemented without java.util.Locale so output is identical on every device/JVM.
     * @param withDecimals when false, rounds to whole lira for headlines (`1.843 ₺`).
     */
    fun format(withDecimals: Boolean = true): String {
        val negative = value < 0
        val abs = kotlin.math.abs(value)
        val body = if (withDecimals) {
            val lira = abs / 100
            val kurus = abs % 100
            "${groupThousands(lira)},${kurus.toString().padStart(2, '0')}"
        } else {
            groupThousands((abs + 50) / 100)
        }
        return (if (negative) "-" else "") + body + NBSP + "₺"
    }

    companion object {
        val ZERO = Kurus(0)
        private const val NBSP = '\u00A0'

        fun ofLira(lira: Long) = Kurus(lira * 100)

        private fun groupThousands(n: Long): String {
            val s = n.toString()
            val sb = StringBuilder()
            s.forEachIndexed { i, c ->
                if (i > 0 && (s.length - i) % 3 == 0) sb.append('.')
                sb.append(c)
            }
            return sb.toString()
        }
    }
}

fun Iterable<Kurus>.sum(): Kurus = fold(Kurus.ZERO) { acc, k -> acc + k }
