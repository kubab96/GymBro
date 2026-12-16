package pl.gymbro.gym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import pl.gymbro.data.PlanItem
import pl.gymbro.data.SetEntry

/**
 * Numer nowej serii i stan ćwiczenia po usunięciu serii.
 *
 * Serie czyta się z bazy po numerze, a z ostatniej bierze się ciężar na
 * następną - seria z numerem, który już był, psuła więc oba naraz.
 */
class LiveSessionTest {

    private fun seria(nr: Int, kg: Double = 25.0, reps: Int = 12) = SetEntry(
        sessionId = 1, exerciseId = 16, setIndex = nr, weightKg = kg, reps = reps, doneAt = 1_000L * nr
    )

    private fun stan(sets: List<SetEntry>, planned: Int = 3) = LiveSession.ExerciseState(
        item = PlanItem(
            planId = 3, exerciseId = 16, position = 0, targetKg = 25.0,
            sets = planned, repsFrom = 12, repsTo = 15, restSec = 90
        ),
        // Ta sama kolejność, w jakiej oddaje je zapytanie.
        doneSets = sets.sortedBy { it.setIndex },
        lastTime = emptyList(),
        bestWeight = null,
        suggestion = ProgressionEngine.Suggestion(25.0, 12, ProgressionEngine.Reason.HOLD, "")
    )

    @Test
    fun `seria po usunieciu dwoch pierwszych staje na koncu`() {
        val zostaly = listOf(seria(2), seria(3))
        assertEquals(4, LiveSession.nextSetIndex(zostaly))

        val nowa = seria(LiveSession.nextSetIndex(zostaly), kg = 22.5, reps = 10)
        val po = stan(zostaly + nowa)
        assertEquals(nowa, po.doneSets.last())
        assertEquals(22.5, po.nextWeight, 0.001)
        assertEquals(10, po.nextReps)
    }

    @Test
    fun `pierwsza seria ma numer jeden`() {
        assertEquals(1, LiveSession.nextSetIndex(emptyList()))
    }

    @Test
    fun `trening z numerami od zera liczy dalej`() {
        assertEquals(2, LiveSession.nextSetIndex(listOf(seria(0), seria(1))))
    }

    @Test
    fun `usunieta seria nie skraca cwiczenia`() {
        val po = stan(listOf(seria(2)))
        assertEquals(3, po.item.sets)
        assertEquals(1, po.doneSets.size)
        assertFalse(po.complete)
    }
}
