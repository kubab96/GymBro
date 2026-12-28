package pl.gymbro.gym

import pl.gymbro.data.Equipment
import pl.gymbro.data.Gear
import pl.gymbro.data.GearItem
import pl.gymbro.data.GearLoad
import pl.gymbro.data.Inventory
import pl.gymbro.data.WeightRange
import pl.gymbro.data.roundKg

/** Odpowiedź na „Jak zmienia się ciężar?". */
enum class StepChoice(val label: String) {
    KG_2_5("Co 2,5 kg"),
    KG_5("Co 5 kg"),
    CUSTOM("Niestandardowe"),
    PLATES("Składam z talerzy")
}

/** Zakres tak, jak się go wpisuje - puste i niedokończone pola też muszą gdzieś leżeć. */
data class RangeText(val from: String = "", val to: String = "", val step: String = "")

/**
 * Ciężary jednej pozycji sprzętu w trakcie wpisywania.
 *
 * Osobno od [GearItem], bo pole w połowie wpisane nie jest jeszcze liczbą, a do
 * bazy ma trafić tylko to, z czego [GearWeights] potrafi policzyć progi. Zakres
 * bez sensu przepadał dotąd po cichu przy odczycie - tu ma powiedzieć dlaczego.
 */
data class GearForm(
    val choice: StepChoice,
    val rows: List<RangeText> = listOf(RangeText()),
    val smallOn: Boolean = false,
    val small: String = "",
    val bar: String = ""
) {
    private val zakresy: List<WeightRange?> = rows.map { r ->
        val od = kg(r.from)
        val co = kg(r.step)
        val doKg = kg(r.to)
        if (od == null || co == null || (r.to.isNotBlank() && doKg == null)) null else WeightRange(od, doKg, co)
    }

    private val ranges: List<WeightRange>
        get() = when (choice) {
            StepChoice.KG_2_5 -> listOf(GearItem.openRange(2.5))
            StepChoice.KG_5 -> listOf(GearItem.openRange(5.0))
            StepChoice.CUSTOM -> zakresy.filterNotNull().sortedBy { it.from }
            StepChoice.PLATES -> emptyList()
        }

    /** Dlaczego nie da się zapisać; null, gdy wszystko gra. */
    fun problem(gear: GearItem): String? {
        if (gear.load == GearLoad.NONE) return null
        if (choice == StepChoice.PLATES) {
            if (gear.equipment?.hasHandle == true) return null
            val masa = kg(bar)
            return when {
                gear.equipment == Equipment.BARBELL && (masa == null || masa <= 0.0) -> "Podaj, ile waży sam gryf"
                bar.isNotBlank() && masa == null -> "Podaj, ile waży maszyna bez talerzy"
                (masa ?: 0.0) > MAX_KG -> "Tyle nie waży żaden sprzęt"
                else -> null
            }
        }
        if (choice == StepChoice.CUSTOM) rangesProblem()?.let { return it }
        if (smallOn) {
            val t = kg(small)
            if (t == null || t <= 0.0) return "Podaj, ile waży mały talerzyk"
            // Talerzyk nie lżejszy od płyty niczego nie dokłada - plus chodziłby
            // jak przedtem, a włączony przełącznik mówiłby co innego.
            if (ranges.none { t < it.step - EPS }) return "Mały talerzyk musi być lżejszy niż jeden krok"
        }
        return null
    }

    private fun rangesProblem(): String? {
        if (rows.isEmpty()) return "Dodaj zakres ciężarów"
        rows.forEachIndexed { i, r ->
            if (kg(r.from) == null) return "Podaj, od ilu kilogramów zaczyna się zakres"
            if (r.to.isNotBlank() && kg(r.to) == null) return "Popraw, do ilu kilogramów sięga zakres"
            val co = kg(r.step)
            if (co == null || co <= 0.0) return "Podaj, co ile kilogramów zmienia się ciężar"
            val z = zakresy[i] ?: return "Popraw zakres"
            if (z.to != null && z.to <= z.from) return "„Do” musi być większe niż „od”"
            if (z.from > MAX_KG || (z.to ?: 0.0) > MAX_KG) return "Tyle nie waży żaden stos"
        }
        val wKolejnosci = ranges
        wKolejnosci.zipWithNext().forEach { (a, b) ->
            if (a.to == null) return "Tylko ostatni zakres może nie mieć górnej granicy"
            if (b.from < a.to - EPS) return "Zakresy nachodzą na siebie"
        }
        // Krok 0,1 kg przez trzysta kilo to trzy tysiące progów liczonych przy
        // każdym naciśnięciu i wysyłanych na zegarek.
        val progow = wKolejnosci.sumOf { ((it.to ?: maxOf(it.from, OPEN_TO)) - it.from) / it.step }
        return if (progow > MAX_RUNGS) "Za dużo ciężarów - wpisz większy krok" else null
    }

    /** Pozycja z tymi ciężarami. Wołać, gdy [problem] milczy. */
    fun applyTo(gear: GearItem): GearItem = when {
        gear.load == GearLoad.NONE -> gear
        choice == StepChoice.PLATES -> gear.copy(
            load = GearLoad.PLATES, ranges = emptyList(), smallKg = null,
            barKg = if (gear.equipment?.hasHandle == true) null
            else kg(bar) ?: if (gear.equipment == Equipment.BARBELL) null else 0.0
        )
        else -> gear.copy(
            load = GearLoad.RANGES, ranges = ranges, barKg = null,
            smallKg = if (smallOn) kg(small) else null
        )
    }

    /** Nowy zakres zaczyna się tam, gdzie skończył poprzedni, i idzie tym samym krokiem. */
    fun withNextRange(): GearForm =
        copy(rows = rows + (rows.lastOrNull()?.let { RangeText(from = it.to, step = it.step) } ?: RangeText()))

    companion object {
        private const val EPS = 0.01
        private const val MAX_KG = 1000.0
        private const val OPEN_TO = 300.0
        private const val MAX_RUNGS = 400.0

        fun kg(text: String): Double? =
            text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }?.let(::roundKg)

        /**
         * Formularz z tym, co pozycja ma teraz.
         *
         * @param inv z zestawu talerzy bierze się gryf, gdy pozycja nie ma własnego,
         *   i podpowiedź talerzyka - najmniejszy krążek, który leży na siłowni
         */
        fun of(gear: GearItem, inv: Inventory): GearForm {
            val wybor = when {
                gear.load == GearLoad.PLATES -> StepChoice.PLATES
                gear.ranges == listOf(GearItem.openRange(2.5)) -> StepChoice.KG_2_5
                gear.ranges == listOf(GearItem.openRange(5.0)) -> StepChoice.KG_5
                else -> StepChoice.CUSTOM
            }
            val talerzyk = gear.smallKg ?: inv.plates.minOfOrNull { it.kg }?.takeIf { it < 2.5 } ?: 1.25
            return GearForm(
                choice = wybor,
                rows = gear.ranges.ifEmpty { listOf(GearItem.openRange(2.5)) }.map {
                    RangeText(Loading.fmt(it.from), it.to?.let(Loading::fmt) ?: "", Loading.fmt(it.step))
                },
                smallOn = gear.smallKg != null,
                small = Loading.fmt(talerzyk),
                bar = (gear.barKg ?: inv.barKg.takeIf { gear.equipment == Equipment.BARBELL })
                    ?.let(Loading::fmt) ?: ""
            )
        }
    }
}

/** Hantle: masy uchwytu nie liczymy, więc nie ma o co pytać. */
private val Equipment.hasHandle: Boolean
    get() = this == Equipment.DUMBBELL_PAIR || this == Equipment.DUMBBELL_SINGLE

/** Rzecz pomocnicza (ławka, stojaki, drążek) nie ma ciężarów ani podpisu. */
fun GearItem.weightsLabel(defaultBarKg: Double): String? {
    val e = equipment ?: return null
    return when (load) {
        GearLoad.NONE -> "bez ciężaru"
        GearLoad.PLATES -> when {
            e.hasHandle -> "składane z talerzy"
            e == Equipment.BARBELL -> "gryf ${Loading.fmt(barKg ?: defaultBarKg)} kg + talerze"
            (barKg ?: 0.0) > 0.0 -> "${Loading.fmt(barKg!!)} kg + talerze"
            else -> "talerze"
        }
        GearLoad.RANGES -> {
            val jeden = ranges.singleOrNull()
            val zakresy = when {
                jeden != null && jeden.to == null && jeden.from == jeden.step -> "co ${Loading.fmt(jeden.step)} kg"
                else -> ranges.joinToString(", ") { r ->
                    (if (r.to == null) "od ${Loading.fmt(r.from)}" else "${Loading.fmt(r.from)}-${Loading.fmt(r.to)}") +
                        " co ${Loading.fmt(r.step)}"
                } + " kg"
            }
            zakresy + (smallKg?.let { " · dokładam ${Loading.fmt(it)} kg" } ?: "")
        }
    }
}

/**
 * Czego brakuje, żeby zapisać ćwiczenie; null, gdy jest komplet.
 *
 * @param taken nazwy innych ćwiczeń. Baza nie przyjmie dwóch takich samych,
 *   a filtr sprzętu potrafi ukryć na liście to, które już jest.
 */
fun exerciseMissing(name: String, gear: GearItem?, taken: Set<String> = emptySet()): String? = when {
    name.isBlank() -> "Wpisz nazwę, żeby zapisać"
    name.trim() in taken -> "Masz już ćwiczenie o tej nazwie"
    gear?.equipment == null -> "Wybierz sprzęt, żeby zapisać"
    else -> null
}

/** Na masie ciała zadany ciężar jest wyjątkiem (pas, kamizelka), a nie czymś, o co się pyta. */
val GearItem.asksForWeight: Boolean get() = kind != Gear.BODYWEIGHT
