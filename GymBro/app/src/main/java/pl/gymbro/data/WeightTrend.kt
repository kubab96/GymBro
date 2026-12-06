package pl.gymbro.data

import kotlin.math.exp

/**
 * Trend masy ciała i tempo jego zmiany - czyste funkcje, bez bazy.
 *
 * Trend to masa po odfiltrowaniu dziennych wahań (woda, sól, treść jelit),
 * czyli odpowiedź na pytanie „czy naprawdę przybywa, czy ubywa".
 *
 * **Wygładzanie liczy się po dniach, nie po pomiarach.** Pierwsza wersja
 * przesuwała trend o stałe 10% różnicy przy każdym ważeniu, co przy
 * codziennym ważeniu daje średnią z ok. 10 dni. Przy ważeniu co 3-7 dni ta
 * sama reguła uśredniała dwa miesiące: w listopadzie 2026 pomiary stały na
 * 81,8-82,35 kg od trzech tygodni, a linia dalej pokazywała 80,9 kg i rosła
 * nawet po spadku. Teraz waga pomiaru zależy od przerwy przed nim - pomiar po
 * tygodniu przerwy przesuwa trend mocniej niż pomiar z następnego dnia.
 */
object WeightTrend {

    /**
     * Stała czasowa wygładzania w dniach. Konwencja, nie wynik badania:
     * dziesięć dni gasi wahania z dnia na dzień, a prawdziwą zmianę pokazuje
     * po około tygodniu - tyle, ile trwa od jednego ważenia do drugiego.
     */
    const val TAU_DAYS = 10.0

    /**
     * Okno, z którego liczy się tempo na tydzień. To samo co przy wydatku
     * z bilansu energii (`kalorie.md`, rozdział 3): przy kilku ważeniach
     * w miesiącu nachylenie z krótszego okna ma niepewność rzędu pół
     * kilograma na tydzień, czyli więcej niż samo tempo.
     */
    const val RATE_WINDOW_DAYS = 56

    private const val DAY_MS = 86_400_000.0

    /**
     * Masa wygładzona średnią wykładniczą ważoną czasem.
     *
     * @param points pary (czas w ms, masa), od najstarszej.
     * @return pary (czas, trend) w tej samej kolejności.
     */
    fun smooth(points: List<Pair<Long, Double>>, tauDays: Double = TAU_DAYS): List<Pair<Long, Double>> {
        if (points.isEmpty()) return emptyList()
        var ema = points.first().second
        var prevT = points.first().first
        return points.map { (t, w) ->
            // Dwa pomiary z tej samej chwili (albo wpisane wstecz w złej
            // kolejności) mają przerwę zero - wtedy nowy nic nie waży, więc
            // ujemną przerwę też traktujemy jako zero, a nie jako cofanie trendu.
            val days = ((t - prevT) / DAY_MS).coerceAtLeast(0.0)
            val alpha = 1 - exp(-days / tauDays)
            ema += alpha * (w - ema)
            prevT = t
            t to ema
        }
    }

    /**
     * Tempo zmiany masy w kg na tydzień: nachylenie prostej dopasowanej do
     * surowych pomiarów z ostatnich [windowDays] dni.
     *
     * Z pomiarów, nie z trendu: trend jest z definicji opóźniony, więc różnica
     * trendu między końcami okna zaniżała tempo na początku każdej zmiany.
     *
     * @param points pary (czas w ms, masa), od najstarszej.
     * @return null, gdy w oknie są mniej niż trzy pomiary albo obejmują mniej
     *   niż tydzień - z dwóch punktów prosta przechodzi przez szum.
     */
    fun weeklyRate(points: List<Pair<Long, Double>>, windowDays: Int = RATE_WINDOW_DAYS): Double? {
        val last = points.lastOrNull()?.first ?: return null
        val from = last - windowDays * DAY_MS.toLong()
        val window = points.filter { it.first >= from }
        if (window.size < 3) return null
        val xs = window.map { (it.first - window.first().first) / DAY_MS }
        if (xs.last() < 7.0) return null
        val ys = window.map { it.second }
        val mx = xs.average()
        val my = ys.average()
        val sxx = xs.sumOf { (it - mx) * (it - mx) }
        if (sxx <= 0.0) return null
        val sxy = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) }
        return sxy / sxx * 7.0
    }

    /**
     * Czy masa wiarygodnie nie rośnie - dla doradcy progresji na masie.
     *
     * Progi wejścia te same co przy wydatku z bilansu energii
     * (`kalorie.md`, rozdział 3, [pl.gymbro.nutrition.Tdee]): okno ośmiu
     * tygodni od dziś, co najmniej cztery dni z ważeniem, rozpiętość co
     * najmniej czterech tygodni, podłoga odchylenia ważenia 0,6 kg. Kto się
     * waży rzadziej albo przestał się ważyć, dostaje false - brak danych nie
     * jest dowodem, że masa stoi.
     *
     * „Nie rośnie" to tempo poniżej [GAIN_MIN_PERCENT] masy na tydzień, przy
     * niepewności nachylenia nie większej niż [RATE_SD_MAX_PERCENT] - inaczej
     * prosta z czterech ważeń nie odróżnia zera od zwykłego tempa masy
     * (0,35%). Obie liczby to konwencje.
     *
     * @param points pary (czas w ms, masa), w dowolnej kolejności.
     * @param now chwila oceny w ms - okno liczy się od niej, nie od ostatniego
     *   ważenia, bo ważenia sprzed trzech miesięcy nic nie mówią o dzisiaj.
     */
    fun notGaining(points: List<Pair<Long, Double>>, now: Long): Boolean {
        val today = Math.floorDiv(now, DAY_MS.toLong())
        val from = today - RATE_WINDOW_DAYS + 1
        // Kilka odczytów jednego dnia to jedno ważenie - waga rozgłasza
        // wynik wielokrotnie.
        val days = points
            .filter { it.second > 0.0 }
            .groupBy { Math.floorDiv(it.first, DAY_MS.toLong()) }
            .filterKeys { it in from..today }
            .map { (day, group) -> day.toDouble() to group.sumOf { it.second } / group.size }
            .sortedBy { it.first }
        if (days.size < pl.gymbro.nutrition.Tdee.MIN_WEIGH_INS) return false
        if (days.last().first - days.first().first < pl.gymbro.nutrition.Tdee.MIN_SPAN_DAYS) return false

        val n = days.size
        val mx = days.sumOf { it.first } / n
        val my = days.sumOf { it.second } / n
        val sxx = days.sumOf { (it.first - mx) * (it.first - mx) }
        if (sxx <= 0.0) return false
        val slope = days.sumOf { (it.first - mx) * (it.second - my) } / sxx
        val resid = kotlin.math.sqrt(
            days.sumOf { val r = it.second - (my + slope * (it.first - mx)); r * r } / (n - 2)
        )
        val slopeSd = maxOf(resid, pl.gymbro.nutrition.Tdee.WEIGH_SD_FLOOR) / kotlin.math.sqrt(sxx)

        val perWeek = slope * 7.0
        val sdPerWeek = slopeSd * 7.0
        if (sdPerWeek > my * RATE_SD_MAX_PERCENT / 100.0) return false
        return perWeek < my * GAIN_MIN_PERCENT / 100.0
    }

    /** Tempo, poniżej którego na masie mówimy „waga nie rośnie". Konwencja. */
    const val GAIN_MIN_PERCENT = 0.1

    /** Największa niepewność tempa, przy której jeszcze mu wierzymy. Konwencja. */
    const val RATE_SD_MAX_PERCENT = 0.25
}
