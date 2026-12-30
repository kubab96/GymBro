package pl.gymbro.gym

import pl.gymbro.data.roundKg

/** Najmniejsza liczba, jaką da się wpisać. Zero to nie ciężar ani skok. Konwencja. */
const val MIN_TYPED_KG = 0.05

/**
 * To, co stoi w polu na kilogramy.
 *
 * Trzy stany, nie dwa: puste pole przy skoku jest decyzją („bez skoku"),
 * a literówka nie - z samego nulla ekran nie odróżniłby jednego od drugiego
 * i pomyłka po cichu kasowałaby skok.
 */
data class WeightInput(val kg: Double?, val ok: Boolean) {
    companion object {
        // Własny wzór, bo toDouble przyjmuje też „1e3" i „5f".
        private val LICZBA = Regex("""\d*[.,]?\d*""")

        fun of(text: String, max: Double): WeightInput {
            val t = text.trim()
            if (t.isEmpty()) return WeightInput(null, ok = true)
            val kg = t.takeIf { LICZBA.matches(it) }?.replace(',', '.')?.toDoubleOrNull()?.let(::roundKg)
            return if (kg != null && kg in MIN_TYPED_KG..max) WeightInput(kg, ok = true)
            else WeightInput(null, ok = false)
        }

        /**
         * Skok po kolejnym znaku w polu; przy błędzie wraca [before], czyli ten
         * sprzed edycji.
         *
         * Nie ostatni poprawny: „125" zamiast „1,25" przechodzi przez 1 i 12,
         * więc pod czerwonym polem zostawało 12 kg i szło do planu.
         */
        fun step(text: String, before: Double?, max: Double): Double? =
            of(text, max).let { if (it.ok) it.kg else before }

        /** Setne kilograma ponad pełne - łuk ich nie rusza. */
        fun cents(kg: Double): Int = (Math.round(kg * 100) % 100).toInt()

        /** Pełne kilogramy z łuku razem z końcówką, która była wpisana. */
        fun join(whole: Double, cents: Int): Double = roundKg(whole + cents / 100.0)
    }
}
