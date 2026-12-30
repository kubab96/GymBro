package pl.gymbro.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.gymbro.data.Equipment
import pl.gymbro.data.Exercise
import pl.gymbro.data.Plan
import pl.gymbro.data.PlanItem
import pl.gymbro.data.ProgressMode
import pl.gymbro.data.StoredAdvice

/**
 * Szkic jednostki - to, co dzieje się przed naciśnięciem Zapisz.
 * Sam zapis wymaga bazy na Androidzie, więc tu tylko reguły szkicu.
 */
class UnitDraftTest {

    private val plan = Plan(id = 7, name = "A", position = 0, programId = 1)

    private fun item(id: Long, kg: Double = 60.0, advice: StoredAdvice? = null) = PlanItem(
        id = id, planId = 7, exerciseId = id, position = id.toInt(), targetKg = kg,
        sets = 3, repsFrom = 8, repsTo = 12, restSec = 120, exerciseName = "ćw$id",
        equipment = Equipment.BARBELL, advice = advice
    )

    private fun draft(vararg items: PlanItem) = UnitDraft(plan).apply { load(items.toList(), plan) }

    @Test
    fun `swiezo wczytany szkic nie jest zmieniony`() {
        assertFalse(draft(item(1), item(2)).dirty)
    }

    @Test
    fun `zmiana serii zapala Zapisz, a porzucenie gasi`() {
        val d = draft(item(1))
        d.update(d.items[0].copy(sets = 4))
        assertTrue(d.dirty)
        d.discard()
        assertFalse(d.dirty)
        assertEquals(3, d.items[0].sets)
    }

    @Test
    fun `przestawienie zmienia kolejnosc na liscie`() {
        val d = draft(item(1), item(2), item(3))
        d.move(d.items[2], up = true)
        assertEquals(listOf(1L, 3L, 2L), d.items.map { it.id })
        // Pierwszego wyżej się nie da - nic się nie dzieje.
        d.move(d.items[0], up = true)
        assertEquals(listOf(1L, 3L, 2L), d.items.map { it.id })
    }

    @Test
    fun `przesuniecie o kilka miejsc zachowuje reszte`() {
        val d = draft(item(1), item(2), item(3), item(4))
        d.moveTo(3, 0)
        assertEquals(listOf(4L, 1L, 2L, 3L), d.items.map { it.id })
        assertTrue(d.dirty)
        d.moveTo(0, 2)
        assertEquals(listOf(1L, 2L, 4L, 3L), d.items.map { it.id })
        // Poza listą - nic się nie dzieje.
        d.moveTo(1, 7)
        assertEquals(listOf(1L, 2L, 4L, 3L), d.items.map { it.id })
    }

    @Test
    fun `zastosowana propozycja zmienia ciezar i gasnie w szkicu`() {
        val d = draft(item(1, advice = StoredAdvice(kind = "WEIGHT_UP", weightKg = 62.5)).copy(stepKg = 2.5))
        assertEquals(1, d.pendingAdvice)
        d.accept(d.items[0])
        assertEquals(62.5, d.items[0].targetKg, 0.001)
        assertNull(d.items[0].advice)
        assertEquals(0, d.pendingAdvice)
        assertTrue(d.dirty)
    }

    @Test
    fun `pominieta propozycja nie zmienia liczb`() {
        val d = draft(item(1, advice = StoredAdvice(kind = "WEIGHT_UP", weightKg = 62.5)).copy(stepKg = 2.5))
        d.skip(d.items[0])
        assertEquals(60.0, d.items[0].targetKg, 0.001)
        assertNull(d.items[0].advice)
    }

    // ---- Propozycja a ręczna zmiana (.ai/specs/SPEC-015-2026-12-30-wpisywanie-ciezaru.md) ----

    private val czeka = StoredAdvice(kind = "WEIGHT_UP", weightKg = 62.5)

    @Test
    fun `reczna zmiana zdejmuje propozycje tylko tego cwiczenia`() {
        val zmiany = mapOf<String, (PlanItem) -> PlanItem>(
            "serie" to { it.copy(sets = 4) },
            "powtorzenia" to { it.withRepGoal(10) },
            "ciezar" to { it.copy(targetKg = 61.0) },
            "przerwa" to { it.copy(restSec = 90) },
            "tryb" to { it.copy(progress = ProgressMode.NO_REPS) },
            "skok" to { it.copy(stepKg = 1.15) },
            "bez skoku" to { it.copy(stepKg = null) }
        )
        zmiany.forEach { (co, zmien) ->
            val d = draft(item(1, advice = czeka).copy(stepKg = 2.5), item(2, advice = czeka))
            d.update(zmien(d.items[0]))
            assertNull(co, d.items[0].advice)
            assertEquals(co, czeka, d.items[1].advice)
            assertEquals(co, 1, d.pendingAdvice)
        }
    }

    @Test
    fun `zapisanie tej samej wartosci zostawia propozycje`() {
        val d = draft(item(1, advice = czeka))
        d.update(d.items[0].copy(sets = 3))
        assertEquals(czeka, d.items[0].advice)
        assertFalse(d.dirty)
    }

    @Test
    fun `porzucenie zmian przywraca propozycje`() {
        val d = draft(item(1, advice = czeka))
        d.update(d.items[0].copy(targetKg = 61.0))
        d.discard()
        assertEquals(czeka, d.items[0].advice)
    }

    @Test
    fun `zmiana kolejnosci zostawia propozycje`() {
        val d = draft(item(1, advice = czeka), item(2))
        d.move(d.items[0], up = false)
        assertEquals(listOf(null, czeka), d.items.map { it.advice })
    }

    @Test
    fun `nowe cwiczenia dostaja ujemne numery i domyslny cel`() {
        val d = draft(item(1))
        d.add(listOf(Exercise(id = 50, name = "Wiosłowanie", equipment = Equipment.BARBELL, muscleGroup = "Plecy")))
        val nowe = d.items.last()
        assertTrue(nowe.id < 0)
        assertEquals("12", nowe.repGoal)
        assertEquals(8, nowe.repsFrom)
        assertTrue(d.dirty)
    }

    @Test
    fun `szkic ze zmianami nie daje sie nadpisac wczytaniem z bazy`() {
        val d = draft(item(1))
        d.update(d.items[0].copy(sets = 5))
        d.load(listOf(item(1)), plan)
        assertEquals(5, d.items[0].sets)
    }

    /**
     * `.ai/specs/SPEC-001-2026-12-06-licznik-serii.md`, W6: licznik serii w edytorze liczy się ze szkicu.
     * Bez partii dodane ćwiczenie liczyłoby się dopiero po zapisie.
     */
    @Test
    fun `dodane cwiczenie niesie swoja partie`() {
        val d = draft(item(1))
        d.add(listOf(Exercise(id = 50, name = "Wiosłowanie", equipment = Equipment.BARBELL, muscleGroup = "plecy")))
        assertEquals("plecy", d.items.last().muscleGroup)
    }

    // ---- Skok ciężaru (.ai/specs/SPEC-013-2026-12-30-progresja-przy-cwiczeniu.md) ----

    @Test
    fun `skok nalezy do pozycji planu, nie do cwiczenia`() {
        // To samo ćwiczenie w dwóch jednostkach: zmiana w jednej nie rusza drugiej.
        val cw = Exercise(id = 50, name = "Prostowanie", equipment = Equipment.CABLE, muscleGroup = "triceps", stepKg = 1.25)
        val a = draft().apply { add(listOf(cw)) }
        val b = UnitDraft(plan.copy(id = 8, name = "B")).apply { load(emptyList(), plan.copy(id = 8, name = "B")); add(listOf(cw)) }
        a.update(a.items[0].copy(stepKg = 1.15))
        assertEquals(1.15, a.items[0].stepKg!!, 0.0001)
        assertEquals(1.25, b.items[0].stepKg!!, 0.0001)
        // Dodane później do trzeciej jednostki dalej dostaje skok na start.
        val c = draft().apply { add(listOf(cw)) }
        assertEquals(1.25, c.items[0].stepKg!!, 0.0001)
    }

    @Test
    fun `dodane cwiczenie bierze skok na start`() {
        val d = draft()
        d.add(
            listOf(
                Exercise(id = 1, name = "Przysiad", equipment = Equipment.BARBELL, muscleGroup = "nogi", stepKg = 5.0),
                Exercise(id = 2, name = "Pompki", equipment = Equipment.BODYWEIGHT, muscleGroup = "klatka")
            )
        )
        assertEquals(listOf(5.0, null), d.items.map { it.stepKg })
    }
}
