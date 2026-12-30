package pl.gymbro.gym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Plus, minus i zejście z ciężaru - [StepLadder].
 *
 * Te same liczby widać na telefonie, w propozycji po treningu i - po wysłanym
 * skoku - na zegarku, więc sprawdzamy je raz, tutaj.
 */
class StepLadderTest {

    @Test
    fun `plus i minus ida o skok z planu`() {
        assertEquals(36.15, StepLadder.next(35.0, 1.15, up = true), 0.0)
        assertEquals(35.0, StepLadder.next(36.15, 1.15, up = false), 0.0)
        assertEquals(37.5, StepLadder.next(35.0, 2.5, up = true), 0.0)
    }

    /** Od bieżącego ciężaru, nie od siatki od zera - 73,6 to prawdziwy ciężar na sztandze. */
    @Test
    fun `z 73,6 plus daje 76,1`() {
        assertEquals(76.1, StepLadder.next(73.6, 2.5, up = true), 0.0)
        assertEquals(71.1, StepLadder.next(73.6, 2.5, up = false), 0.0)
    }

    @Test
    fun `dziesiec plusow i dziesiec minusow wraca w to samo miejsce`() {
        var kg = 35.0
        repeat(10) { kg = StepLadder.next(kg, 1.15, up = true) }
        assertEquals(46.5, kg, 0.0)
        repeat(10) { kg = StepLadder.next(kg, 1.15, up = false) }
        assertEquals(35.0, kg, 0.0)
    }

    /** Zero znaczy „bez ciężaru" i jest osobną decyzją, a nie najlżejszym ciężarem. */
    @Test
    fun `minus nie schodzi do zera ani nizej`() {
        assertEquals(2.0, StepLadder.next(2.0, 2.5, up = false), 0.0)
        assertEquals(2.5, StepLadder.next(2.5, 2.5, up = false), 0.0)
    }

    @Test
    fun `zejscie to wielokrotnosc skoku najblizsza dziewiecdziesieciu procent`() {
        assertEquals(32.5, StepLadder.backOff(35.0, 2.5, 0.9)!!, 0.0)
        assertEquals(90.0, StepLadder.backOff(100.0, 2.5, 0.9)!!, 0.0)
        assertEquals(32.7, StepLadder.backOff(36.15, 1.15, 0.9)!!, 0.0)
        // Przy dużym skoku co najmniej jeden cały, choć to więcej niż dziesięć procent.
        assertEquals(15.0, StepLadder.backOff(20.0, 5.0, 0.9)!!, 0.0)
        assertNull("lżej się nie da", StepLadder.backOff(5.0, 5.0, 0.9))
    }
}
