package pl.gymbro.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Jeden cel powtórzeń na ekranie, punkt startu schowany w regule.
 *
 * Progresja dalej potrzebuje obu liczb, więc zgubiona albo przestawiona po
 * cichu dolna nie byłaby widoczna nigdzie poza złym ciężarem na treningu.
 */
class RepGoalTest {

    private fun item(from: Int = 8, to: Int = 12) = PlanItem(
        planId = 1, exerciseId = 1, position = 0, targetKg = 80.0,
        sets = 4, repsFrom = from, repsTo = to, restSec = 120
    )

    @Test
    fun `napis pokazuje sam cel`() {
        assertEquals("12", item().repGoal)
        assertEquals("30", item(8, 30).repGoal)
        assertEquals("4 serii · 12 powt. · przerwa 2:00", item().prescription)
    }

    @Test
    fun `zmiana celu ustawia dol na dwie trzecie`() {
        val doly = listOf(12, 10, 15, 6, 5, 1).associateWith { item().withRepGoal(it).repsFrom }
        assertEquals(mapOf(12 to 8, 10 to 7, 15 to 10, 6 to 4, 5 to 3, 1 to 1), doly)
        assertEquals(10, item().withRepGoal(10).repsTo)
    }

    @Test
    fun `zatwierdzenie tego samego celu nie rusza dolu`() {
        assertEquals(item(12, 15), item(12, 15).withRepGoal(15))
    }

    @Test
    fun `cel nie wychodzi poza skale`() {
        assertEquals(1, item().withRepGoal(0).repsTo)
        assertEquals(MAX_REP_GOAL, item().withRepGoal(99).repsTo)
    }

    @Test
    fun `zmiana serii i ciezaru nie rusza dolu`() {
        val po = item(12, 15).copy(sets = 2, targetKg = 25.0)
        assertEquals(12, po.repsFrom)
        assertEquals(15, po.repsTo)
    }

    @Test
    fun `cel domyslny to dwanascie`() {
        val bez = item(0, 0)
        assertFalse(bez.hasRepRange)
        val po = bez.withRepGoal(DEFAULT_REP_GOAL)
        assertEquals(12, po.repsTo)
        assertEquals(8, po.repsFrom)
    }
}
