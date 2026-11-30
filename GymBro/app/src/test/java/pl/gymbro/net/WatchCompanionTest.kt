package pl.gymbro.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wybór zegarka do powiązania spośród urządzeń sparowanych z telefonem.
 *
 * Nazwy jak na prawdziwym telefonie (`dumpsys bluetooth_manager`, 30.11):
 * słuchawki, głośnik, dwa telefony i zegarek. Adresy zmyślone. Pomyłka
 * znaczyłaby, że system budzi pilota, gdy łączą się słuchawki, a nie zegarek.
 */
class WatchCompanionTest {

    private fun d(name: String, n: Int) =
        WatchCompanion.Device(name, "00:11:22:33:44:%02X".format(n))

    private val telefon = listOf(
        d("ROCK B300", 1),
        d("Galaxy S6", 2),
        d("S-09A", 3),
        d("Amazfit Balance-C548", 4),
        d("Baseus Eli Sport 1", 5),
        d("realme 14 5G", 6)
    )

    @Test
    fun `zegarek wsrod sluchawek i telefonow jest wybierany bez pytania`() {
        assertEquals("Amazfit Balance-C548", WatchCompanion.pick(telefon)?.name)
    }

    @Test
    fun `bez zegarka nie ma czego wybrac`() {
        val bez = telefon.filterNot { it.name.startsWith("Amazfit") }
        assertNull(WatchCompanion.pick(bez))
        assertTrue(WatchCompanion.watches(bez).isEmpty())
    }

    @Test
    fun `dwa zegarki to pytanie, nie zgadywanie`() {
        val dwa = telefon + d("Amazfit GTR 4", 7)
        assertNull(WatchCompanion.pick(dwa))
        assertEquals(2, WatchCompanion.watches(dwa).size)
    }

    @Test
    fun `ten sam zegarek dwa razy to jeden zegarek`() {
        // Adres raz wielkimi, raz małymi literami - system potrafi zwrócić oba.
        val zegarek = telefon.first { it.name.startsWith("Amazfit") }
        val powtorka = telefon + zegarek.copy(address = zegarek.address.lowercase())
        assertEquals(zegarek.address, WatchCompanion.pick(powtorka)?.address)
    }

    @Test
    fun `nazwa malymi literami tez pasuje`() {
        assertEquals("amazfit bip", WatchCompanion.pick(listOf(d("amazfit bip", 8)))?.name)
    }
}
