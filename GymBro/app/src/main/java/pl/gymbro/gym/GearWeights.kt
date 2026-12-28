package pl.gymbro.gym

import pl.gymbro.data.Equipment
import pl.gymbro.data.GearItem
import pl.gymbro.data.GearLoad
import pl.gymbro.data.Inventory
import pl.gymbro.data.WeightRange
import pl.gymbro.data.roundKg
import kotlin.math.abs

/**
 * Ciężary, które da się ustawić na danej pozycji z bazy sprzętu.
 *
 * Jedno miejsce dla telefonu, zegarka i progresji. Wcześniej osiem plików
 * wybierało samo: talerze albo „ciężar plus krok" - i krok każdy brał skądinąd.
 * Silnik progresji miał na sztywno 2,5 kg, więc przy innym stosie proponował
 * liczbę, której plus na ekranie nigdy nie pokazywał.
 *
 * Trzy drogi:
 * - **talerze** - [PlateCalculator], z gryfem tej pozycji,
 * - **zakresy** - progi stosu, a między nimi stos z dołożonym małym talerzykiem,
 * - **bez niczego** (masa ciała z obciążeniem, talerze bez ograniczeń) - równy
 *   krok od bieżącego ciężaru, [StepLadder].
 */
object GearWeights {

    private const val EPS = 0.01

    /** Dokąd sięga pokrętło, gdy końca stosu nikt nie podał. */
    private const val WHEEL_MAX = 300.0

    /** Dokąd sięga pokrętło przy talerzach - dalej są tylko układy teoretyczne. */
    private const val PLATES_MAX = 400.0

    /** Tryb składania z talerzy; null, gdy na tej pozycji nie składa się z nich nic. */
    private fun mode(gear: GearItem, inv: Inventory): LoadMode? {
        val equipment = gear.equipment ?: return null
        if (gear.load != GearLoad.PLATES) return null
        // Maszyna na krążki (suwnica) ładuje się jak sztanga: po równo na dwie strony.
        return LoadMode.of(if (equipment.isPlateLoaded) equipment else Equipment.BARBELL, inv)
    }

    /** Talerze z gryfem tej pozycji. Maszyna bez podanej masy waży zero - gryf ze sztangi jej nie dotyczy. */
    private fun own(gear: GearItem, inv: Inventory): Inventory =
        (gear.barKg ?: if (gear.equipment?.isPlateLoaded == false) 0.0 else null)?.let { inv.copy(barKg = it) } ?: inv

    private fun stacked(gear: GearItem): Boolean =
        gear.load == GearLoad.RANGES && gear.ranges.isNotEmpty()

    /**
     * Same progi stosu, bez talerzyka, do [upTo] przy zakresie bez końca.
     *
     * Od początku zakresu, nie od bieżącego ciężaru: z 36,15 (35 i talerzyk)
     * następne jest 37,5, a licząc krok od 36,15 wychodziłoby 38,65.
     */
    private fun stack(ranges: List<WeightRange>, upTo: Double): List<Double> =
        ranges.flatMap { r ->
            val koniec = r.to ?: maxOf(upTo, r.from)
            val n = ((koniec - r.from + EPS) / r.step).toInt()
            // Koniec podany przez człowieka istnieje, nawet gdy krok w niego nie trafia.
            (0..n).map { roundKg(r.from + it * r.step) } + listOfNotNull(r.to)
        }.filter { it > 0.0 }.distinctBy { Math.round(it * 100) }.sorted()

    /** Progi stosu razem z talerzykiem. Zera nie ma: zero to „bez ciężaru", osobna decyzja. */
    private fun rungs(gear: GearItem, upTo: Double): List<Double> {
        val stos = stack(gear.ranges, upTo)
        val maly = gear.smallKg?.takeIf { it > 0.0 } ?: return stos
        // Talerzyk tylko tam, gdzie mieści się przed następną płytą. Na ostatniej
        // znanej już nie: „do" to najcięższe, co użytkownik chce widzieć.
        return stos.zipWithNext().flatMap { (a, b) ->
            val z = roundKg(a + maly)
            if (z < b - EPS) listOf(a, z) else listOf(a)
        } + listOfNotNull(stos.lastOrNull())
    }

    private fun List<Double>.indexNear(kg: Double) = indexOfFirst { abs(it - kg) < EPS }

    /** Odstęp obowiązujący w miejscu [kg], w stronę ruchu - na granicy zakresów są dwa. */
    private fun stepAt(kg: Double, ranges: List<WeightRange>, up: Boolean): Double =
        (ranges.lastOrNull { if (up) it.from <= kg + EPS else it.from < kg - EPS } ?: ranges.first()).step

    /** Z zapasem ponad [kg], żeby następny próg i okno zawsze się zmieściły. */
    private fun reach(kg: Double, gear: GearItem, span: Int): Double =
        maxOf(kg, gear.ranges.last().from) + (span + 2) * gear.ranges.last().step

    /** Sąsiedni próg na stosie albo null, gdy dalej nic nie ma. */
    private fun neighbour(from: Double, gear: GearItem, up: Boolean): Double? {
        val progi = rungs(gear, reach(from, gear, 1))
        if (progi.isEmpty()) return null
        val i = progi.indexNear(from)
        if (i >= 0) return progi.getOrNull(if (up) i + 1 else i - 1)
        if (from < progi.first()) return if (up) progi.first() else null
        val koniec = gear.ranges.last().to
        if (koniec != null && from > koniec) return if (up) null else koniec
        // Ciężar spoza siatki (stos w funtach, inna siłownia) zaczyna własną -
        // dociągnięty do progów przestałby się dać zapisać.
        val krok = stepAt(from, gear.ranges, up)
        val nowy = roundKg(if (up) from + krok else from - krok)
        return nowy.coerceIn(progi.first(), koniec ?: Double.MAX_VALUE)
    }

    /** Następny ciężar w górę albo w dół; na końcu sprzętu zostaje ten sam. */
    fun next(from: Double, gear: GearItem, inv: Inventory, up: Boolean): Double {
        val m = mode(gear, inv)
        if (m != null) {
            val i = own(gear, inv)
            val r = if (up) PlateCalculator.nextUp(from, m, i) else PlateCalculator.nextDown(from, m, i)
            return r?.totalKg ?: from
        }
        if (stacked(gear)) return neighbour(from, gear, up) ?: from
        return StepLadder.next(from, null, up)
    }

    /**
     * Ciężar z planu albo z zegarka sprowadzony do tego, co da się złożyć.
     *
     * Tylko przy talerzach. Na stosie wpisana liczba zostaje, bo stos bywa inny
     * niż jego opis, a zapis mówi, co naprawdę poszło.
     */
    fun nearest(target: Double, gear: GearItem, inv: Inventory): Double =
        loading(target, gear, inv)?.totalKg ?: target

    /** Układ talerzy najbliższy [kg]; null, gdy na tej pozycji talerzy się nie składa. */
    fun loading(kg: Double, gear: GearItem, inv: Inventory): Loading? =
        mode(gear, inv)?.let { PlateCalculator.nearest(kg, it, own(gear, inv)) }

    /** Wszystko, co da się wybrać pokrętłem. */
    fun all(gear: GearItem, inv: Inventory): List<Double> {
        mode(gear, inv)?.let { m ->
            val z = PlateCalculator.achievable(m, own(gear, inv)).map { it.totalKg }.filter { it <= PLATES_MAX }
            if (z.isNotEmpty()) return z
        }
        if (stacked(gear)) return rungs(gear, WHEEL_MAX)
        return listOf(0.0) + StepLadder.rungs(0.0, null, (WHEEL_MAX / StepLadder.next(0.0, null, true)).toInt())
    }

    /**
     * Kilka kolejnych ciężarów do pokazania na ekranie sprzętu („35 → 36,15 → 37,5").
     *
     * Od okolic trzydziestu pięciu kilo, nie od pierwszej płyty: przy kilku
     * zakresach tam zwykle widać przejście, a na dole stosu nikt nie trenuje.
     */
    fun preview(gear: GearItem, inv: Inventory, count: Int = 4): List<Double> {
        val progi = all(gear, inv).filter { it > 0.0 }
        val od = progi.indexOfLast { it <= 35.0 + EPS }.coerceIn(0, (progi.size - count).coerceAtLeast(0))
        return progi.drop(od).take(count)
    }

    /** Najlżejszy ciężar na początek: sam gryf, najmniejsza para hantli, pierwsza płyta. */
    fun lightest(gear: GearItem, inv: Inventory): Double = next(0.0, gear, inv, up = true)

    /**
     * Progi do PROPONOWANIA, wokół ciężaru z planu.
     *
     * Przy talerzach tylko te wygodne: „80 → 81,4 kg" jest poprawne
     * arytmetycznie, a w praktyce znaczy zdjęcie całego kompletu. Gdy w górę
     * wygodnego nie ma, a cięższy układ istnieje, dokładamy najbliższy - inaczej
     * doradca uznawał talerze za wyczerpane i przechodził na powtórzenia.
     */
    fun handy(target: Double, gear: GearItem, inv: Inventory, span: Int): List<Double> {
        val m = mode(gear, inv)
        if (m != null) {
            val i = own(gear, inv)
            val wygodne = PlateCalculator.handyLadder(target, m, i).map { it.totalKg }
            if (wygodne.any { it > target + EPS }) return wygodne
            val wyzej = PlateCalculator.nextUp(target, m, i)?.totalKg ?: return wygodne
            return (wygodne + wyzej).sorted()
        }
        if (!stacked(gear)) return StepLadder.rungs(target, null, span)
        return around(target, gear, span)
    }

    /**
     * Lżejszy ciężar przy cofnięciu: przy talerzach najbliższy [factor] obecnego,
     * na stosie o cały krok.
     *
     * Nigdy wyżej niż teraz - przy ubogim zestawie najbliższy próg do 90%
     * potrafi wypaść nad obecnym i „cofnięcie" dokładałoby ciężaru.
     */
    fun lighter(current: Double, factor: Double, gear: GearItem, inv: Inventory): Double {
        val m = mode(gear, inv) ?: return stepBack(current, gear)
        val i = own(gear, inv)
        return (PlateCalculator.nearest(current * factor, m, i)?.takeIf { it.totalKg < current - EPS }
            ?: PlateCalculator.nextDown(current, m, i))?.totalKg
            ?: StepLadder.next(current, null, up = false)
    }

    /**
     * O cały krok w dół, na sam stos. Zdjęcie samego talerzyka (36,15 → 35)
     * to trzy procent - za mało, żeby cokolwiek ruszyło.
     */
    private fun stepBack(current: Double, gear: GearItem): Double {
        if (!stacked(gear)) return StepLadder.next(current, null, up = false)
        val cel = current - stepAt(current, gear.ranges, up = false)
        val naSiatce = rungs(gear, reach(current, gear, 1)).indexNear(current) >= 0
        val stos = stack(gear.ranges, current)
        // Ponad końcem stosu własnej siatki nie ma - krok w dół dawał tam 87 kg
        // na sprzęcie, który kończy się na 80.
        val zaKoncem = gear.ranges.last().to?.let { current > it + EPS } ?: false
        if (!naSiatce && !zaKoncem && cel >= stos.first()) return roundKg(cel)
        return stos.lastOrNull { it <= cel + EPS } ?: minOf(stos.first(), current)
    }

    /**
     * Zejście z ciężaru do planu: ustawialny ciężar najbliższy [factor]
     * obecnego, ale co najmniej o płytę. null, gdy lżej już się nie da.
     *
     * Gołe 90% dawało na wyciągu 31,5 kg z 35 - ciężar, którego nie ma,
     * a plus szedł potem z niego przez 34 i 36,5. Sama płyta ([lighter]) to za
     * mało przy dużych ciężarach: ze 100 kg zdejmowałaby dwa i pół procent.
     */
    fun backOff(current: Double, factor: Double, gear: GearItem, inv: Inventory): Double? {
        val m = mode(gear, inv)
        // Na samym gryfie [lighter] odejmuje krok i tak - do planu to się nie nadaje.
        if (m != null && PlateCalculator.nextDown(current, m, own(gear, inv)) == null) return null
        val oProg = lighter(current, factor, gear, inv).takeIf { it > 0.0 && it < current - EPS } ?: return null
        if (m != null) return oProg
        val nizsze = if (stacked(gear)) stack(gear.ranges, current)
        else StepLadder.rungs(current, null, (current / StepLadder.next(0.0, null, up = true)).toInt() + 1)
        val cel = current * factor
        return (nizsze.filter { it < oProg - EPS } + oProg).minBy { abs(it - cel) }
    }

    /** Progi od [from] po [span] w każdą stronę, z nim samym. */
    private fun around(from: Double, gear: GearItem, span: Int): List<Double> {
        val progi = rungs(gear, reach(from, gear, span))
        val i = progi.indexNear(from)
        if (i >= 0) return progi.subList((i - span).coerceAtLeast(0), (i + span + 1).coerceAtMost(progi.size))
        fun ku(up: Boolean) = generateSequence(from) { kg -> neighbour(kg, gear, up)?.takeIf { it != kg } }
            .drop(1).take(span).toList()
        return ku(false).reversed() + from + ku(true)
    }

    /**
     * Lista progów dla zegarka.
     *
     * @property atMin czy pierwszy próg to naprawdę koniec sprzętu. Bez tego
     *   zegarek nie odróżniał „dalej nie ma czego zdjąć" od „skończyła mi się
     *   lista" i stawał kilkanaście kilogramów pod ciężarem roboczym.
     */
    data class Window(val values: List<Double>, val atMin: Boolean, val atMax: Boolean)

    /**
     * Okno progów wokół [from] - wszystkich, nie tylko wygodnych, bo to lista
     * do ustawiania ciężaru.
     *
     * Za miękkim końcem listy zegarek idzie odstępem dwóch ostatnich progów,
     * więc te dwa muszą być samym stosem: z talerzykiem na końcu schodziłby
     * z siatki co krok.
     */
    fun window(from: Double, gear: GearItem, inv: Inventory, span: Int): Window {
        val m = mode(gear, inv)
        if (m != null) {
            val progi = PlateCalculator.achievable(m, own(gear, inv)).map { it.totalKg }
            if (progi.isEmpty()) return Window(emptyList(), atMin = true, atMax = true)
            val srodek = progi.indexOfFirst { it >= from - EPS }.let { if (it < 0) progi.lastIndex else it }
            val lo = (srodek - span).coerceAtLeast(0)
            val hi = (srodek + span).coerceAtMost(progi.lastIndex)
            return Window(progi.subList(lo, hi + 1), lo == 0, hi == progi.lastIndex)
        }
        if (!stacked(gear)) return Window(StepLadder.rungs(from, null, span), atMin = false, atMax = false)

        return stackWindow(from, gear, span)
    }

    /**
     * Okno na stosie, ułożone tą samą drogą, którą plus i minus chodzą po
     * telefonie ([neighbour]) - inaczej z ciężaru spoza siatki zegarek szedłby
     * gdzie indziej.
     *
     * Znany koniec stosu zawsze jest na liście. Ucięta na dwudziestym progu
     * miała miękki koniec i przy stosie do 80 kg zegarek dochodził do 85.
     * Poza [span] idą już same płyty, żeby długi stos z talerzykiem nie robił
     * z odpowiedzi kilobajta.
     */
    private fun stackWindow(from: Double, gear: GearItem, span: Int): Window {
        val ostatni = gear.ranges.last()
        fun droga(up: Boolean, dosc: (Int, Double) -> Boolean): List<Double> {
            val out = mutableListOf<Double>()
            var kg = from
            while (!dosc(out.size, kg)) kg = neighbour(kg, gear, up)?.takeIf { it != kg }?.also { out += it } ?: break
            return out
        }

        // Kilka zakresów to kilka odstępów, a zegarek za końcem listy zna jeden,
        // więc bez końca stosu lista sięga co najmniej dwóch płyt ostatniego.
        val wGore = droga(up = true) { n, kg ->
            ostatni.to == null && n >= span && kg >= ostatni.from + ostatni.step - EPS
        }
        // W dół lista może się urwać tylko tam, gdzie zegarek krokiem i tak
        // trafi na najlżejszą płytę: ciężar na siatce, a pod tą płytą już zero.
        val dolSamSieZgadza = gear.ranges.size == 1 && ostatni.from <= ostatni.step + EPS &&
            rungs(gear, reach(from, gear, 1)).indexNear(from) >= 0
        val wDol = droga(up = false) { n, _ -> dolSamSieZgadza && n >= span }

        val atMin = neighbour(wDol.lastOrNull() ?: from, gear, up = false) == null
        val atMax = neighbour(wGore.lastOrNull() ?: from, gear, up = true) == null

        val stos = stack(gear.ranges, reach(wGore.lastOrNull() ?: from, gear, 1))
        val zTalerzykiem = rungs(gear, reach(wGore.lastOrNull() ?: from, gear, 1))
            .filter { stos.indexNear(it) < 0 }
        fun talerzyk(kg: Double) = zTalerzykiem.indexNear(kg) >= 0
        fun dalekoSamePlyty(progi: List<Double>) = progi.filterIndexed { i, kg -> i < span || !talerzyk(kg) }

        val lista = (dalekoSamePlyty(wDol).reversed() + from + dalekoSamePlyty(wGore))
            .filter { it > 0.0 }.toMutableList()
        if (!atMax) {
            while (lista.size > 1 && talerzyk(lista.last())) lista.removeAt(lista.lastIndex)
            while (lista.size > 2 && talerzyk(lista[lista.lastIndex - 1])) lista.removeAt(lista.lastIndex - 1)
        }
        if (!atMin) {
            while (lista.size > 1 && talerzyk(lista.first())) lista.removeAt(0)
            while (lista.size > 2 && talerzyk(lista[1])) lista.removeAt(1)
        }
        return Window(lista, atMin, atMax)
    }
}
