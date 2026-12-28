package pl.gymbro.data

/**
 * Zakres ciężarów na stosie: od, do i co ile.
 *
 * Stosy bywają nierówne - co 5 kg do czterdziestu, a dalej co 10 - więc jeden
 * krok na całą maszynę nie wystarcza, a wypisywanie każdej płyty z osobna jest
 * nie do zniesienia. [to] równe null znaczy, że końca stosu nikt nie podał.
 */
data class WeightRange(val from: Double, val to: Double?, val step: Double) {
    companion object {
        /** Zapis do kolumny `ranges`: „5:40:5;40:100:10", otwarty „2.5::2.5". */
        fun join(ranges: List<WeightRange>): String =
            ranges.joinToString(";") { "${it.from}:${it.to ?: ""}:${it.step}" }

        /**
         * Odczyt z kolumny `ranges`. Zakres bez sensu przepada - krok zerowy
         * zawiesiłby liczenie progów, a nie tylko je popsuł.
         */
        fun parse(text: String?): List<WeightRange> =
            text.orEmpty().split(";").mapNotNull { zapis ->
                val p = zapis.split(":")
                if (p.size != 3) return@mapNotNull null
                val od = p[0].toDoubleOrNull() ?: return@mapNotNull null
                val co = p[2].toDoubleOrNull()?.takeIf { it > 0.0 } ?: return@mapNotNull null
                val doKg = p[1].toDoubleOrNull()
                if (od < 0.0 || (doKg != null && doKg < od)) null else WeightRange(od, doKg, co)
            }.sortedBy { it.from }
    }
}

/**
 * Pozycja w bazie sprzętu - to z niej wynika ciężar ćwiczenia.
 *
 * Wcześniej wiedza o sprzęcie leżała w czterech miejscach: lista w Profilu nie
 * znała ciężarów, gryf był jeden na wszystko, krok siedział przy ćwiczeniu,
 * a rodzaj sprzętu nie mówił, o którą maszynę chodzi. Dlatego na wyciągu nie
 * dawało się zapisać 36,15 kg: nikt nie wiedział, że da się tam dołożyć
 * talerzyk. Progi z tej pozycji liczy wyłącznie [pl.gymbro.gym.GearWeights].
 */
data class GearItem(
    val id: Long = 0,
    val name: String,
    val kind: Gear,
    /** Rodzaj ćwiczeń na tej pozycji; null przy ławce i stojakach. */
    val equipment: Equipment?,
    val load: GearLoad,
    /** Masa gryfu; null = ta z zestawu talerzy ([Inventory.barKg]). */
    val barKg: Double? = null,
    val ranges: List<WeightRange> = emptyList(),
    /** Mały talerz dokładany na stos, np. 1,15 kg; null = nie dokładasz. */
    val smallKg: Double? = null,
    val owned: Boolean = false,
    val isCustom: Boolean = false
) {
    /** Krok jedynego zakresu bez granicy - tyle umie pokazać pole „Krok ciężaru". */
    val singleStep: Double? get() = ranges.singleOrNull()?.takeIf { it.to == null }?.step

    companion object {
        /** Kettlebelle rosną co 4 kg: 8, 12, 16, 20, 24. */
        const val KETTLEBELL_STEP_KG = 4.0

        /** Krok, z którym pozycja tego rodzaju wchodzi do katalogu. */
        fun startStep(equipment: Equipment?): Double =
            if (equipment == Equipment.KETTLEBELL) KETTLEBELL_STEP_KG else DEFAULT_STEP_KG

        /** Zakres na start: bez górnej granicy, bo końca stosu nie znamy. */
        fun openRange(step: Double) = WeightRange(step, null, step)

        /**
         * Pozycja z ustawieniami na start dla rodzaju sprzętu, opcjonalnie
         * z własnym krokiem. Jeszcze niezapisana: [id] ma zero.
         */
        fun of(equipment: Equipment, stepKg: Double? = null): GearItem {
            val kind = Gear.mainOf(equipment)
            val krok = stepKg?.takeIf { it > 0.0 }
            val load = if (kind.load == GearLoad.NONE && krok != null) GearLoad.RANGES else kind.load
            return GearItem(
                name = kind.label, kind = kind, equipment = equipment, load = load,
                ranges = if (load == GearLoad.RANGES) listOf(openRange(krok ?: startStep(equipment)))
                else emptyList()
            )
        }
    }
}
