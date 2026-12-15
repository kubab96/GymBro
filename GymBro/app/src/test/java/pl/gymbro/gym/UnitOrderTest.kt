package pl.gymbro.gym

import org.junit.Assert.assertEquals
import org.junit.Test
import pl.gymbro.gym.UnitOrder.Done
import pl.gymbro.gym.UnitOrder.Mark

/** Kolejność treningów - `.ai/specs/SPEC-003-2026-12-15-kolejnosc-treningow.md`. */
class UnitOrderTest {

    private val a = 1L
    private val b = 2L
    private val c = 3L
    private val obca = 9L

    /** Treningi po kolei, godziny 1, 2, 3... */
    private fun done(vararg ids: Long) = ids.mapIndexed { i, id -> Done(id, i + 1L) }

    private fun next(order: List<Long>, vararg ids: Long) =
        UnitOrder.place(order, 0, 0, done(*ids)).next

    @Test
    fun `powtorki ida po kolei i wracaja na poczatek`() {
        val order = listOf(a, a, b, c, c, a)
        val zrobione = mutableListOf<Long>()
        repeat(13) { i ->
            val n = next(order, *zrobione.toLongArray())
            assertEquals("trening $i", i % 6, n)
            zrobione += order[n]
        }
    }

    @Test
    fun `przeskoczona jednostka przepada`() {
        val p = UnitOrder.place(listOf(a, b, c), 0, 0, done(a, c))
        assertEquals(0, p.next)
        assertEquals(listOf(Mark.NEXT, Mark.SKIPPED, Mark.DONE), p.marks)
        // Dalej zwykłym rytmem: A, potem B. Kreska znika z nowym obiegiem.
        val dalej = UnitOrder.place(listOf(a, b, c), 0, 0, done(a, c, a))
        assertEquals(listOf(Mark.DONE, Mark.NEXT, Mark.AHEAD), dalej.marks)
    }

    @Test
    fun `przeskok przez koniec listy zaczyna nowy obieg`() {
        // Kolej na C, zrobione B: C przepada jeszcze w starym obiegu, A już w nowym.
        val p = UnitOrder.place(listOf(a, b, c), 0, 0, done(a, b, b))
        assertEquals(listOf(Mark.SKIPPED, Mark.DONE, Mark.NEXT), p.marks)
    }

    @Test
    fun `trening spoza kolejnosci niczego nie przesuwa`() {
        assertEquals(1, next(listOf(a, b, c), a, obca, obca))
    }

    @Test
    fun `usuniety trening cofa miejsce`() {
        assertEquals(2, next(listOf(a, b, c), a, b))
        assertEquals(1, next(listOf(a, b, c), a))
    }

    @Test
    fun `dosłany trening liczy sie wedlug swojej godziny`() {
        val order = listOf(a, b, c)
        // B z godziny drugiej doszło po C z trzeciej.
        val p = UnitOrder.place(order, 0, 0, listOf(Done(a, 1), Done(c, 3), Done(b, 2)))
        assertEquals(0, p.next)
        // C jeszcze stoi z ptaszkiem, B też - nic nie przepadło.
        assertEquals(listOf(Mark.NEXT, Mark.DONE, Mark.DONE), p.marks)
    }

    @Test
    fun `reczne ustawienie zaczyna od wskazanej pozycji`() {
        val order = listOf(a, a, b, c, c, a)
        val historia = done(a, a, b)
        assertEquals(4, UnitOrder.place(order, 4, 100, historia).next)
        assertEquals(5, UnitOrder.place(order, 4, 100, historia + Done(c, 101)).next)
    }

    @Test
    fun `zmiana kolejnosci w trakcie treningu go nie gubi`() {
        val from = UnitOrder.fromAfterEdit(from = 10, runningSince = 50, now = 80)
        assertEquals(1, UnitOrder.place(listOf(a, b, c), 0, from, listOf(Done(a, 50))).next)
        // Bez trwającego treningu liczymy od teraz.
        assertEquals(80, UnitOrder.fromAfterEdit(from = 10, runningSince = null, now = 80))
    }

    @Test
    fun `reczne ustawienie w trakcie treningu zostaje`() {
        // Trening A od 50, o 60 ustawione C, o 70 jeszcze zmiana kolejności.
        assertEquals(2, UnitOrder.place(listOf(a, b, c), 2, 60, listOf(Done(a, 50))).next)
        val from = UnitOrder.fromAfterEdit(from = 60, runningSince = 50, now = 70)
        assertEquals(2, UnitOrder.place(listOf(a, b, c), 2, from, listOf(Done(a, 50))).next)
    }

    @Test
    fun `usunieta nastepna przechodzi na najblizsza`() {
        val przed = listOf(11L, 12L, 13L, 14L)
        assertEquals(1, UnitOrder.startAfterEdit(przed, 1, listOf(11L, 13L, 14L)))
        // Ostatnia usunięta - najbliższa jest pierwsza.
        assertEquals(0, UnitOrder.startAfterEdit(przed, 3, listOf(11L, 12L, 13L)))
        // Przestawiona zostaje następną na nowym miejscu.
        assertEquals(2, UnitOrder.startAfterEdit(przed, 0, listOf(12L, 13L, 11L, 14L)))
        assertEquals(0, UnitOrder.startAfterEdit(emptyList(), -1, listOf(11L)))
    }

    @Test
    fun `powtorki pod rzad skladaja sie w jeden wiersz`() {
        val order = listOf(a, a, b, c, c, a)
        val p = UnitOrder.place(order, 0, 0, done(a))
        val rows = UnitOrder.rows(order, p.marks)
        assertEquals(listOf(2, 1, 2, 1), rows.map { it.count })
        assertEquals(listOf(0, 2, 3, 5), rows.map { it.first })
        assertEquals(Mark.NEXT, rows[0].mark)
        assertEquals(1, rows[0].done)
    }

    @Test
    fun `potem i lista na zegarek`() {
        val order = listOf(a, a, b, c, c, a)
        assertEquals(listOf(a, b, c), UnitOrder.after(order, 0, 3))
        assertEquals(listOf(c, a, b), UnitOrder.distinctFrom(order, 3))
        // Jedna jednostka w kolejności - po niej nie ma „potem".
        assertEquals(emptyList<Long>(), UnitOrder.after(listOf(a), 0, 3))
    }

    @Test
    fun `pusta kolejnosc nie ma nastepnej`() {
        assertEquals(-1, UnitOrder.place(emptyList(), 0, 0, done(a)).next)
        assertEquals(emptyList<Long>(), UnitOrder.distinctFrom(emptyList(), -1))
    }
}
