package pl.gymbro.gym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.gymbro.data.Equipment
import pl.gymbro.data.GearItem
import pl.gymbro.data.Inventory
import pl.gymbro.data.Plate
import pl.gymbro.data.WeightRange

/**
 * Progi ciężaru z pozycji w bazie sprzętu - `.ai/specs/SPEC-009`.
 *
 * Zgłoszone po treningu B z grudnia: na wyciągu leżało 35 kg i dołożony
 * talerzyk 1,15, a plus na zegarku skakał z 35 od razu na 37,5.
 */
class GearWeightsTest {

    /** Talerze z telefonu: gryf 10, krążki 10x4, 5x8, 3,4x4, 1,15x4. */
    private val inv = Inventory(
        barKg = 10.0,
        plates = listOf(
            Plate(kg = 10.0, count = 4), Plate(kg = 5.0, count = 8),
            Plate(kg = 3.4, count = 4), Plate(kg = 1.15, count = 4)
        )
    )
    private val bezLimitu = inv.copy(unlimited = true)

    private fun wyciag(vararg zakresy: WeightRange, maly: Double? = null) =
        GearItem.of(Equipment.CABLE).copy(ranges = zakresy.toList(), smallKg = maly)

    private val co25 = GearItem.of(Equipment.CABLE)
    private val zTalerzykiem = co25.copy(smallKg = 1.15)
    private val dwaZakresy = wyciag(WeightRange(5.0, 40.0, 5.0), WeightRange(40.0, 100.0, 10.0))

    /** Kolejne progi od [from], razem z nim; urywa się, gdy ciężar stoi. */
    private fun droga(gear: GearItem, from: Double, up: Boolean, ile: Int, i: Inventory = inv): List<Double> =
        generateSequence(from) { kg -> GearWeights.next(kg, gear, i, up).takeIf { it != kg } }
            .take(ile + 1).toList()

    // ---- Nic się nie zmienia, dopóki nikt nie ruszy ustawień ----

    @Test
    fun `po przeniesieniu progi sa te same co przed`() {
        listOf(Equipment.CABLE, Equipment.MACHINE, Equipment.BODYWEIGHT, Equipment.BAND).forEach { e ->
            val g = GearItem.of(e)
            var kg = 5.0
            while (kg <= 150.0) {
                listOf(true, false).forEach { up ->
                    assertEquals("$e $kg", StepLadder.next(kg, null, up), GearWeights.next(kg, g, inv, up), 0.001)
                }
                assertEquals("$e $kg", StepLadder.rungs(kg, null, 20), GearWeights.window(kg, g, inv, 20).values)
                assertEquals("$e $kg", StepLadder.rungs(kg, null, 20), GearWeights.handy(kg, g, inv, 20))
                kg += 2.5
            }
        }
    }

    @Test
    fun `sztanga i hantle licza sie z talerzy jak dotad`() {
        listOf(Equipment.BARBELL, Equipment.DUMBBELL_PAIR, Equipment.DUMBBELL_SINGLE).forEach { e ->
            val g = GearItem.of(e)
            val m = LoadMode.of(e, inv)!!
            val progi = PlateCalculator.achievable(m, inv).map { it.totalKg }
            assertEquals(progi.filter { it <= 400.0 }, GearWeights.all(g, inv))
            progi.zipWithNext().forEach { (a, b) ->
                assertEquals(b, GearWeights.next(a, g, inv, up = true), 0.001)
                assertEquals(a, GearWeights.next(b, g, inv, up = false), 0.001)
            }
            assertEquals(60.0, GearWeights.nearest(60.0, g, bezLimitu), 0.001)
            assertEquals(62.5, GearWeights.next(60.0, g, bezLimitu, up = true), 0.001)
        }
    }

    @Test
    fun `gryf z pozycji wygrywa z gryfem z zestawu talerzy`() {
        val lamany = GearItem.of(Equipment.BARBELL).copy(barKg = 7.5)
        assertEquals(7.5, GearWeights.lightest(lamany, inv), 0.001)
        assertEquals(10.0, GearWeights.lightest(GearItem.of(Equipment.BARBELL), inv), 0.001)
    }

    // ---- Talerzyk ----

    @Test
    fun `talerzyk wchodzi miedzy progi stosu`() {
        assertEquals(listOf(35.0, 36.15, 37.5, 38.65, 40.0), droga(zTalerzykiem, 35.0, up = true, ile = 4))
        assertEquals(listOf(40.0, 38.65, 37.5, 36.15, 35.0), droga(zTalerzykiem, 40.0, up = false, ile = 4))
    }

    @Test
    fun `z 36,15 nastepny prog to 37,5`() {
        assertEquals(37.5, GearWeights.next(36.15, zTalerzykiem, inv, up = true), 0.001)
        // Bez talerzyka w ustawieniach 36,15 nie leży na stosie i zaczyna własną siatkę.
        assertEquals(38.65, GearWeights.next(36.15, co25, inv, up = true), 0.001)
    }

    @Test
    fun `talerzyk ciezszy od plyty nic nie doklada`() {
        val g = co25.copy(smallKg = 2.5)
        assertEquals(listOf(35.0, 37.5, 40.0), droga(g, 35.0, up = true, ile = 2))
    }

    // ---- Zakresy i końce ----

    @Test
    fun `najlzejszy i najciezszy zatrzymuja`() {
        val g = wyciag(WeightRange(5.0, 80.0, 5.0))
        assertEquals(80.0, GearWeights.next(80.0, g, inv, up = true), 0.001)
        assertEquals(5.0, GearWeights.next(5.0, g, inv, up = false), 0.001)
        assertEquals(80.0, GearWeights.next(92.0, g, inv, up = false), 0.001)
        assertEquals(92.0, GearWeights.next(92.0, g, inv, up = true), 0.001)
        assertEquals(5.0, GearWeights.next(3.0, g, inv, up = true), 0.001)
        assertEquals(80.0, GearWeights.next(78.0, g, inv, up = true), 0.001)
        val okno = GearWeights.window(40.0, g, inv, 20)
        assertTrue(okno.atMin && okno.atMax)
        assertEquals(5.0, okno.values.first(), 0.001)
        assertEquals(80.0, okno.values.last(), 0.001)
    }

    @Test
    fun `przejscie miedzy zakresami w gore i w dol`() {
        assertEquals(listOf(35.0, 40.0, 50.0, 60.0), droga(dwaZakresy, 35.0, up = true, ile = 3))
        assertEquals(100.0, GearWeights.next(100.0, dwaZakresy, inv, up = true), 0.001)
        assertEquals(listOf(50.0, 40.0, 35.0), droga(dwaZakresy, 50.0, up = false, ile = 2))
    }

    @Test
    fun `wspolny ciezar zakresow liczy sie raz`() {
        assertEquals(1, GearWeights.all(dwaZakresy, inv).count { it == 40.0 })
        assertEquals(8 + 6, GearWeights.all(dwaZakresy, inv).size)
    }

    @Test
    fun `koniec, w ktory krok nie trafia, i tak istnieje`() {
        assertEquals(listOf(5.0, 10.0, 12.0), GearWeights.all(wyciag(WeightRange(5.0, 12.0, 5.0)), inv))
    }

    // ---- Lista dla zegarka ----

    /**
     * Za miękkim końcem listy zegarek idzie odstępem dwóch ostatnich progów.
     * Ma wylądować na prawdziwej płycie, a nie półtora kilo obok.
     */
    @Test
    fun `lista konczy sie samym stosem`() {
        listOf(co25, zTalerzykiem, wyciag(WeightRange(5.0, 40.0, 5.0), WeightRange(40.0, null, 10.0), maly = 1.15))
            .forEach { g ->
                val progi = GearWeights.all(g, inv)
                progi.filter { it <= 90.0 }.forEach { od ->
                    listOf(4, 20).forEach { span ->
                        val w = GearWeights.window(od, g, inv, span)
                        assertTrue("$od w ${w.values}", w.values.any { it == od } || span == 4)
                        assertFalse(w.atMax)
                        val v = w.values
                        val dalej = v.last() + (v.last() - v[v.size - 2])
                        assertTrue("z $od: $dalej", progi.any { kotlin.math.abs(it - dalej) < 0.01 })
                        if (!w.atMin) {
                            val nizej = v[0] - (v[1] - v[0])
                            assertTrue("z $od w dol: $nizej", progi.any { kotlin.math.abs(it - nizej) < 0.01 })
                        }
                    }
                }
            }
    }

    /**
     * Plus i minus na zegarku: przepisane `krokCiezaru` z
     * `gymbro-watch/page/index.js`. Tylko idąc jego drogą widać, dokąd zegarek
     * dochodzi za końcem listy - sama lista wyglądała dobrze, a kończył na 85 kg
     * przy stosie do 80.
     */
    private fun zegarek(w: GearWeights.Window, waga: Double, dir: Int): Double? {
        val v = w.values
        fun odstep(d: Int) =
            if (v.size < 2) 2.5 else if (d < 0) v[1] - v[0] else v[v.size - 1] - v[v.size - 2]
        fun zaokr(x: Double) = Math.round(x * 100) / 100.0
        val dol = v.first()
        val gora = v.last()
        if (waga < dol - 0.01 || waga > gora + 0.01) {
            val ponizej = waga < dol
            if (if (ponizej) dir < 0 && w.atMin else dir > 0 && w.atMax) return null
            var n = waga + dir * odstep(if (ponizej) -1 else 1)
            if (ponizej && dir > 0 && n > dol) n = dol
            if (!ponizej && dir < 0 && n < gora) n = gora
            return if (n <= 0) null else zaokr(n)
        }
        var i = v.indices.minBy { kotlin.math.abs(v[it] - waga) }
        if (kotlin.math.abs(v[i] - waga) < 0.01) i += dir
        else if (dir > 0 && v[i] < waga) i += 1
        else if (dir < 0 && v[i] > waga) i -= 1
        if (i in v.indices) return v[i]
        if (if (i < 0) w.atMin else w.atMax) return null
        val n = waga + dir * odstep(dir)
        return if (n <= 0) null else zaokr(n)
    }

    private val stosy = listOf(
        co25, zTalerzykiem, dwaZakresy, dwaZakresy.copy(smallKg = 1.15),
        wyciag(WeightRange(5.0, 80.0, 5.0)), wyciag(WeightRange(5.0, 80.0, 5.0), maly = 1.15),
        wyciag(WeightRange(5.0, 100.0, 2.5)), wyciag(WeightRange(5.0, 100.0, 2.5), maly = 1.15),
        wyciag(WeightRange(5.0, null, 2.5)), wyciag(WeightRange(10.0, null, 2.5), maly = 1.15),
        wyciag(WeightRange(5.0, 40.0, 5.0), WeightRange(40.0, null, 10.0), maly = 1.15)
    )

    @Test
    fun `zegarek nie wychodzi poza sprzet ani z siatki`() {
        stosy.forEach { g ->
            val progi = GearWeights.all(g, inv)
            val najlzejszy = progi.first()
            // Także spoza siatki: lżej niż pierwsza płyta, między płytami i ponad końcem.
            (progi.filter { it <= 100.0 } + listOf(0.5, 92.0, 120.0)).forEach { od ->
                listOf(4, 20).forEach { span ->
                    val w = GearWeights.window(od, g, inv, span)
                    val koniec = g.ranges.last().to
                    listOf(1, -1).forEach { dir ->
                        val droga = generateSequence(od) { zegarek(w, it, dir) }.take(90).toList()
                        val telefon = droga(g, od, up = dir > 0, ile = span)
                        // Ostatnie progi listy to celowo same płyty, stąd zapas trzech.
                        assertEquals("$g z $od", telefon.take(span - 3), droga.take(span - 3))
                        // Ciężar z tej siatki albo wejście na nią - dalej już tylko progi.
                        val poWejsciu = droga.dropWhile { kg -> progi.none { kotlin.math.abs(it - kg) < 0.01 } }
                        poWejsciu.filter { it <= 250.0 }.forEach { kg ->
                            assertTrue("$kg z $od, okno $span, ${g.ranges} ${g.smallKg}",
                                progi.any { kotlin.math.abs(it - kg) < 0.01 })
                        }
                        if (koniec != null && dir > 0) assertEquals(maxOf(koniec, od), droga.last(), 0.001)
                        if (dir < 0) assertEquals("${g.ranges} z $od", minOf(najlzejszy, od), droga.last(), 0.001)
                    }
                }
            }
        }
    }

    @Test
    fun `zegarek ze znanym koncem dochodzi do niego i staje`() {
        fun koniec(g: GearItem, od: Double, dir: Int): Double {
            val w = GearWeights.window(od, g, inv, 20)
            return generateSequence(od) { zegarek(w, it, dir) }.take(200).last()
        }
        val z = wyciag(WeightRange(5.0, 80.0, 5.0), maly = 1.15)
        assertEquals("bylo 85", 80.0, koniec(z, 5.0, 1), 0.001)
        assertEquals("bylo 102,5", 100.0, koniec(wyciag(WeightRange(5.0, 100.0, 2.5)), 5.0, 1), 0.001)
        assertEquals("bylo 2,5", 5.0, koniec(wyciag(WeightRange(5.0, 100.0, 2.5)), 57.5, -1), 0.001)
        assertEquals("bylo 110", 100.0, koniec(dwaZakresy.copy(smallKg = 1.15), 5.0, 1), 0.001)
    }

    @Test
    fun `zera nie ma na liscie`() {
        stosy.forEach { g ->
            val w = GearWeights.window(0.0, g, inv, 20)
            assertTrue("${w.values}", w.values.all { it > 0.0 })
            assertEquals(GearWeights.lightest(g, inv), w.values.first(), 0.001)
        }
    }

    @Test
    fun `dlugi stos z talerzykiem daje krotka liste`() {
        // Pelny stan leci z ta lista dla kazdego cwiczenia, a zegarek rozklada go
        // w watku palca.
        val g = wyciag(WeightRange(2.5, 200.0, 2.5), maly = 1.15)
        assertTrue(GearWeights.window(100.0, g, inv, 20).values.size <= 110)
    }

    // ---- Cofnięcie ----

    @Test
    fun `cofniecie znad konca stosu laduje na stosie`() {
        val g = wyciag(WeightRange(5.0, 80.0, 5.0))
        assertEquals(80.0, GearWeights.lighter(92.0, 0.9, g, inv), 0.001)
        assertEquals(75.0, GearWeights.lighter(84.0, 0.9, g, inv), 0.001)
    }

    @Test
    fun `zejscie do planu to plyta najblizsza dziesieciu procentom`() {
        fun zejscie(kg: Double, g: GearItem, i: Inventory = inv) = GearWeights.backOff(kg, 0.9, g, i)
        assertEquals(32.5, zejscie(35.0, co25)!!, 0.001)
        assertEquals(32.5, zejscie(36.15, zTalerzykiem)!!, 0.001)
        assertEquals(90.0, zejscie(100.0, co25)!!, 0.001)
        assertEquals(40.0, zejscie(50.0, dwaZakresy)!!, 0.001)
        assertEquals(72.3, zejscie(80.0, GearItem.of(Equipment.BARBELL))!!, 0.001)
        assertEquals(90.0, zejscie(100.0, GearItem.of(Equipment.BARBELL), bezLimitu)!!, 0.001)
        // Lżej się nie da: pierwsza płyta, sam gryf, sama masa ciała.
        assertNull(zejscie(5.0, dwaZakresy))
        assertNull(zejscie(10.0, GearItem.of(Equipment.BARBELL)))
        assertNull(zejscie(0.0, GearItem.of(Equipment.BODYWEIGHT)))
    }

    @Test
    fun `cofniecie zdejmuje cala plyte, nie sam talerzyk`() {
        assertEquals(32.5, GearWeights.lighter(36.15, 0.9, zTalerzykiem, inv), 0.001)
        assertEquals(32.5, GearWeights.lighter(35.0, 0.9, co25, inv), 0.001)
        assertEquals(40.0, GearWeights.lighter(50.0, 0.9, dwaZakresy, inv), 0.001)
    }

    @Test
    fun `cofniecie nigdy nie podnosi ciezaru`() {
        assertEquals(5.0, GearWeights.lighter(5.0, 0.9, dwaZakresy, inv), 0.001)
        assertEquals(3.0, GearWeights.lighter(3.0, 0.9, dwaZakresy, inv), 0.001)
    }

    // ---- Zapis ----

    @Test
    fun `zakresy wracaja z zapisu takie same`() {
        val z = listOf(WeightRange(5.0, 40.0, 5.0), WeightRange(40.0, null, 7.5))
        assertEquals(z, WeightRange.parse(WeightRange.join(z)))
    }

    @Test
    fun `zakres bez sensu przepada, zamiast zawiesic liczenie`() {
        assertTrue(WeightRange.parse("5:40:0;x;40:5:5;-5:10:1").isEmpty())
        assertTrue(WeightRange.parse(null).isEmpty())
    }

    @Test
    fun `uklad talerzy tylko tam, gdzie sklada sie z talerzy`() {
        assertNotNull(GearWeights.loading(30.0, GearItem.of(Equipment.BARBELL), inv))
        assertNull(GearWeights.loading(30.0, co25, inv))
    }

    /** „Co 5 kg" na suwnicy dotyczy sprzętu, więc nie da się go ustawić w jednej jednostce, a w drugiej nie. */
    @Test
    fun `krok pozycji obowiazuje kazde jej cwiczenie`() {
        val suwnica = GearItem.of(Equipment.MACHINE)
        val co5 = GearForm.of(suwnica, inv).copy(choice = StepChoice.KG_5).applyTo(suwnica)
        listOf("Suwnica" to 1L, "Suwnica jednonóż" to 2L, "Wspięcia na palce na suwnicy" to 3L).forEach { (nazwa, plan) ->
            val pozycja = pl.gymbro.data.PlanItem(
                planId = plan, exerciseId = plan, position = 0, targetKg = 100.0, sets = 3,
                repsFrom = 8, repsTo = 12, restSec = 120, exerciseName = nazwa,
                equipment = Equipment.MACHINE, gear = co5
            )
            assertEquals(nazwa, 105.0, GearWeights.next(pozycja.targetKg, pozycja.gear, inv, up = true), 0.001)
            assertEquals(nazwa, 95.0, GearWeights.next(pozycja.targetKg, pozycja.gear, inv, up = false), 0.001)
        }
    }
}
