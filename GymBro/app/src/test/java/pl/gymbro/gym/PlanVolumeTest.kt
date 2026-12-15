package pl.gymbro.gym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.gymbro.data.PlanItem

/**
 * Licznik serii na partię w planie - `.ai/specs/SPEC-001-2026-12-06-licznik-serii.md`.
 * Numery wymagań przy testach.
 */
class PlanVolumeTest {

    private val day = 24 * 60 * 60 * 1000L
    private val now = 100 * day

    private var nextId = 1L
    private fun item(group: String, sets: Int) = PlanItem(
        id = nextId, planId = 1, exerciseId = nextId++, position = 0, targetKg = 0.0,
        sets = sets, repsFrom = 8, repsTo = 12, restSec = 120, muscleGroup = group
    )

    private fun daysAgo(vararg d: Int) = d.map { now - it * day }

    // ---- częstotliwość (W14, W17) ----

    @Test
    fun `trzy treningi w tygodniu i dwie jednostki to poltora raza kazda`() {
        // Cztery pełne tygodnie po trzy treningi, pierwszy na początku okna.
        val starts = daysAgo(27, 25, 23, 20, 18, 16, 13, 11, 9, 6, 4, 2)
        val freq = PlanVolume.frequency(starts, now)
        assertEquals(3.0, freq.perWeek!!, 0.001)
        val plan = listOf(listOf(item("klatka", 4)), listOf(item("klatka", 4)))
        // 4 serie × 1,5 raza w każdej z dwóch jednostek.
        assertEquals(mapOf("klatka" to 12), PlanVolume.weeklySets(plan, freq))
    }

    @Test
    fun `jednostka dwa razy w kolejnosci liczy sie dwa razy`() {
        val units = mapOf(1L to listOf(item("klatka", 4)), 2L to listOf(item("plecy", 6)), 3L to listOf(item("nogi", 5)))
        // Obieg A, A, B przy trzech treningach w tygodniu: A dwa razy, B raz.
        // Jednostka 3 jest w planie, ale nie w kolejności.
        val freq = PlanVolume.frequency(daysAgo(6, 4, 1), now)
        assertEquals(
            mapOf("klatka" to 8, "plecy" to 6),
            PlanVolume.weeklySets(PlanVolume.inOrder(units, listOf(1L, 1L, 2L)), freq)
        )
    }

    @Test
    fun `trzy treningi w ostatnim tygodniu to trzy w tygodniu, nie trzy czwarte`() {
        val freq = PlanVolume.frequency(daysAgo(6, 4, 1), now)
        assertEquals(3.0, freq.perWeek!!, 0.001)
    }

    @Test
    fun `pierwszy trening trzy dni temu liczy sie jak za pelny tydzien`() {
        val freq = PlanVolume.frequency(daysAgo(3, 1), now)
        assertEquals(2.0, freq.perWeek!!, 0.001)
    }

    @Test
    fun `bez treningow z czterech tygodni kazda jednostka raz`() {
        // Trening sprzed okna się nie liczy - to już nie jest obecny rytm.
        val freq = PlanVolume.frequency(daysAgo(40), now)
        assertNull(freq.perWeek)
        val plan = listOf(listOf(item("plecy", 3)), listOf(item("plecy", 4)), listOf(item("plecy", 5)))
        assertEquals(mapOf("plecy" to 12), PlanVolume.weeklySets(plan, freq))
    }

    @Test
    fun `zaokraglenie po zsumowaniu, nie przy kazdej jednostce`() {
        // 3 serie × 1,5 = 4,5 w każdej jednostce. Zaokrąglane osobno dałyby
        // 5 + 5 = 10, czyli „w zakresie" - a naprawdę jest 9.
        val freq = PlanVolume.Frequency(perWeek = 3.0)
        val plan = listOf(listOf(item("plecy", 3)), listOf(item("plecy", 3)))
        assertEquals(mapOf("plecy" to 9), PlanVolume.weeklySets(plan, freq))
    }

    // ---- serie na partię (W3, W12, W13) ----

    private val raz = PlanVolume.Frequency(perWeek = null)

    @Test
    fun `wyciskanie liczy sie tylko do klatki`() {
        val wyciskanie = item("klatka", 4)
        assertEquals(mapOf("klatka" to 4), PlanVolume.weeklySets(listOf(listOf(wyciskanie)), raz))
    }

    @Test
    fun `inne i pusta partia nie wchodza do licznika`() {
        val plan = listOf(listOf(item("inne", 3), item("", 3), item("  Inne ", 3), item("biceps", 3)))
        assertEquals(mapOf("biceps" to 3), PlanVolume.weeklySets(plan, raz))
    }

    @Test
    fun `plan z jednym cwiczeniem ma jedna partie`() {
        assertEquals(mapOf("łydki" to 3), PlanVolume.weeklySets(listOf(listOf(item("łydki", 3))), raz))
    }

    @Test
    fun `ta sama partia inaczej zapisana to jedna partia`() {
        // Własne ćwiczenie z „Plecy" obok „plecy" z biblioteki dzieliłoby
        // jedną partię na dwie, każdą poniżej progu.
        val plan = listOf(listOf(item("plecy", 6), item(" Plecy", 6)))
        assertEquals(mapOf("plecy" to 12), PlanVolume.weeklySets(plan, raz))
    }

    // ---- ostrzeżenia (W7, W8, W9) ----

    @Test
    fun `zejscie z dwunastu na szesc ostrzega`() {
        val w = PlanVolume.warnings(mapOf("plecy" to 12), mapOf("plecy" to 6))
        assertEquals(listOf(PlanVolume.Warning("plecy", 12, 6)), w)
        assertTrue(w.single().tooFew)
    }

    @Test
    fun `usuniecie jedynego cwiczenia na partie ostrzega jak zejscie do zera`() {
        val w = PlanVolume.warnings(mapOf("plecy" to 12, "klatka" to 10), mapOf("klatka" to 10))
        assertEquals(listOf(PlanVolume.Warning("plecy", 12, 0)), w)
    }

    @Test
    fun `przejscie powyzej dwudziestu ostrzega`() {
        val w = PlanVolume.warnings(mapOf("nogi" to 18), mapOf("nogi" to 22))
        assertEquals(listOf(PlanVolume.Warning("nogi", 18, 22)), w)
        assertFalse(w.single().tooFew)
    }

    @Test
    fun `partia od zawsze ponizej progu nie ostrzega`() {
        // Łydki od zawsze na 4 - zejście na 3 nie przekracza żadnej granicy.
        assertEquals(emptyList<PlanVolume.Warning>(), PlanVolume.warnings(mapOf("łydki" to 4), mapOf("łydki" to 3)))
        // Tak samo partia od zawsze ponad 20, która rośnie dalej.
        assertEquals(emptyList<PlanVolume.Warning>(), PlanVolume.warnings(mapOf("nogi" to 24), mapOf("nogi" to 26)))
    }

    @Test
    fun `zmiana w zakresie nie ostrzega`() {
        assertEquals(emptyList<PlanVolume.Warning>(), PlanVolume.warnings(mapOf("klatka" to 16), mapOf("klatka" to 10)))
        assertEquals(emptyList<PlanVolume.Warning>(), PlanVolume.warnings(mapOf("klatka" to 10), mapOf("klatka" to 20)))
    }
}
