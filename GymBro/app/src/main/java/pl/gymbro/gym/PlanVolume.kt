package pl.gymbro.gym

import pl.gymbro.data.PlanItem
import pl.gymbro.data.VolumeLandmarks
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Serie tygodniowo na partię w planie - `.ai/specs/SPEC-001-2026-12-06-licznik-serii.md`.
 *
 * Progres liczy serie po fakcie, z historii. Tu liczymy je z planu, zanim
 * ktokolwiek zrobi trening: z jednostki A wylatuje wiosłowanie i od razu
 * widać, że plecy spadły w planie z 12 do 6 serii - a nie po miesiącu.
 *
 * Edytor jednostki i lista jednostek wołają te same funkcje, a progi biorą
 * się wyłącznie z [VolumeLandmarks] - dwa miejsca liczące „ile to dość"
 * rozjechałyby się przy pierwszej zmianie (W10, W18).
 */
object PlanVolume {

    /** Okno, z którego liczymy, ile treningów wypada w tygodniu. */
    const val WINDOW_DAYS = 28
    private const val WEEK_MS = 7 * 24 * 60 * 60 * 1000L
    private const val WINDOW_WEEKS = WINDOW_DAYS / 7

    /**
     * Ile treningów siłowych wypada w tygodniu. null - nie było żadnego
     * w oknie i każda jednostka liczy się raz (W17).
     */
    data class Frequency(
        val perWeek: Double?,
        /** Z ilu tygodni średnia - do napisu pod licznikiem (W15). */
        val weeks: Int = WINDOW_WEEKS
    )

    /** Partia, którą zmiana w szkicu przeprowadziła przez próg. */
    data class Warning(val group: String, val before: Int, val after: Int) {
        /** Zejście poniżej punktu odniesienia; inaczej - wyjście ponad górną granicę. */
        val tooFew: Boolean get() = after < VolumeLandmarks.PRODUCTIVE_FROM
    }

    /**
     * Średnia liczba treningów w tygodniu z ostatnich [WINDOW_DAYS] dni (W14).
     *
     * Dzielimy przez pełne tygodnie od pierwszego treningu w oknie, od 1 do 4,
     * nie zawsze przez 4. Dzielenie przez 4 dawało komuś, kto zaczął tydzień
     * temu i zrobił 3 treningi, 0,75 w tygodniu - licznik zaniżał wszystko
     * czterokrotnie przez cały pierwszy miesiąc i po każdej przerwie.
     * Pełne tygodnie, nie ułamek: przy zwykłym rytmie pierwszy trening
     * w oknie wypada dzień-dwa po jego początku, a ułamek 3,86 tygodnia
     * zawyżał wtedy średnią o kilka procent.
     */
    fun frequency(starts: List<Long>, now: Long): Frequency {
        val inWindow = starts.filter { it in (now - WINDOW_DAYS * 24 * 60 * 60 * 1000L)..now }
        if (inWindow.isEmpty()) return Frequency(null)
        val span = now - inWindow.min()
        val weeks = ceil(span.toDouble() / WEEK_MS).coerceIn(1.0, WINDOW_WEEKS.toDouble())
        return Frequency(inWindow.size / weeks, weeks.toInt())
    }

    /**
     * Jednostki tak, jak wypadają w obiegu kolejności - powtórzona dwa razy
     * liczy się dwa razy, a wyjęta z kolejności wcale, bo nikt jej nie robi.
     */
    fun inOrder(units: Map<Long, List<PlanItem>>, order: List<Long>): List<List<PlanItem>> =
        order.mapNotNull { units[it] }

    /**
     * Serie tygodniowo na partię dla całego planu.
     *
     * @param units pozycje jednostek w kolejności planu ([inOrder]); jednostka
     *   pusta też jest w rotacji, więc też dzieli treningi
     *
     * Ćwiczenie liczy się w całości do swojej partii (W3). Partie „inne"
     * i puste pomijamy - nie wiemy, co trenują (W12). Zaokrąglamy dopiero
     * sumę: dwie jednostki po 4,5 serii zaokrąglane osobno dawały 10,
     * czyli „w zakresie", choć naprawdę jest 9.
     */
    fun weeklySets(units: List<List<PlanItem>>, freq: Frequency): Map<String, Int> {
        if (units.isEmpty()) return emptyMap()
        val times = freq.perWeek?.let { it / units.size } ?: 1.0
        val sums = mutableMapOf<String, Double>()
        units.forEach { unit ->
            unit.forEach { item ->
                val group = groupKey(item.muscleGroup) ?: return@forEach
                if (item.sets > 0) sums[group] = (sums[group] ?: 0.0) + item.sets * times
            }
        }
        // Partia, która po zaokrągleniu ma zero, nie pojawia się (W13).
        return sums.mapValues { it.value.roundToInt() }.filterValues { it > 0 }
    }

    /**
     * Ostrzeżenia o skutku zmiany (W7, W8, W9): tylko partie, które zmiana
     * przeprowadziła przez 10 w dół albo przez 20 w górę.
     *
     * Ostrzegamy o przejściu, nie o stanie. Plan, który od zawsze ma
     * 4 serie na łydki, ostrzegałby przy każdej edycji - i po tygodniu
     * nikt by ostrzeżeń nie czytał. Partia, która zniknęła z planu, ma 0.
     */
    fun warnings(before: Map<String, Int>, after: Map<String, Int>): List<Warning> =
        (before.keys + after.keys).sorted().mapNotNull { group ->
            val b = before[group] ?: 0
            val a = after[group] ?: 0
            val down = b >= VolumeLandmarks.PRODUCTIVE_FROM && a < VolumeLandmarks.PRODUCTIVE_FROM
            val up = b <= VolumeLandmarks.PRODUCTIVE_TO && a > VolumeLandmarks.PRODUCTIVE_TO
            if (down || up) Warning(group, b, a) else null
        }

    /**
     * Partia jako klucz licznika; null - nie liczymy.
     *
     * Wielkość liter i spacje ujednolicone: własne ćwiczenie z „Plecy"
     * obok „plecy" z biblioteki dzieliło jedną partię na dwie, każdą
     * poniżej progu.
     */
    private fun groupKey(raw: String): String? {
        val g = raw.trim().lowercase()
        return if (g.isEmpty() || g == "inne") null else g
    }
}
