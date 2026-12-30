package pl.gymbro.gym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeightInputTest {

    private fun kg(t: String, max: Double = 50.0) = WeightInput.of(t, max)

    @Test
    fun `przecinek i kropka daja to samo`() {
        assertEquals(1.15, kg("1,15").kg!!, 0.0)
        assertEquals(1.15, kg("1.15").kg!!, 0.0)
        assertEquals(0.5, kg(",5").kg!!, 0.0)
        // W połowie pisania pole nie może czerwienieć.
        assertEquals(1.0, kg("1,").kg!!, 0.0)
        assertEquals("setne wystarcza", 1.16, kg("1,157").kg!!, 0.0)
    }

    @Test
    fun `puste pole to brak skoku`() {
        assertTrue(kg("").ok)
        assertTrue(kg("  ").ok)
        assertNull(kg("").kg)
    }

    @Test
    fun `zero litery i za duza liczba to blad`() {
        listOf("0", "0,0", "0,01", "abc", "1,1,1", "-2", "1e1", "5f", ",", "50,05").forEach {
            assertFalse(it, kg(it).ok)
            assertNull(it, kg(it).kg)
        }
        assertTrue(kg("50").ok)
        assertTrue(kg("50,05", max = 300.0).ok)
    }

    @Test
    fun `bledny wpis oddaje skok sprzed edycji, nie jego poczatek`() {
        fun wpisuj(vararg znaki: String) = znaki.map { WeightInput.step(it, before = 2.5, max = 50.0) }
        assertEquals(listOf(null, 1.0, 12.0, 2.5), wpisuj("", "1", "12", "125"))
        assertEquals(listOf(null, 2.5), wpisuj("", "0"))
        // Zero bywa też początkiem poprawnej liczby.
        assertEquals(listOf(null, 2.5, 2.5, 0.5), wpisuj("", "0", "0,", "0,5"))
        assertNull("bez skoku zostaje bez skoku", WeightInput.step("125", before = null, max = 50.0))
    }

    @Test
    fun `luk zmienia kilogramy i zostawia koncowke`() {
        assertEquals(15, WeightInput.cents(36.15))
        assertEquals(37.15, WeightInput.join(37.0, WeightInput.cents(36.15)), 0.0)
        assertEquals(0, WeightInput.cents(40.0))
        // 81,4 w Double to raz 81.39999999999999 - końcówka dalej 40.
        assertEquals(40, WeightInput.cents(81.39999999999999))
    }
}
