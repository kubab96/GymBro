package pl.gymbro.gym

import kotlin.math.abs

/**
 * Ciężar jako napis - jeden dla wszystkich ekranów.
 *
 * Do dwóch miejsc po przecinku, bo 36,15 to 35 z talerzykiem, a „36,2" jest
 * ciężarem, którego nikt nie ustawi.
 */
object Loading {
    fun fmt(v: Double): String =
        if (abs(v - Math.round(v)) < 0.001) Math.round(v).toString()
        else "%.2f".format(v).trimEnd('0').trimEnd('.', ',')
}
