package pl.gymbro.gym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.gymbro.data.ProgressMode
import pl.gymbro.data.SetEntry

/**
 * Testy silnika progresji.
 *
 * Ten kod decyduje, ile masz podnieść - błąd tutaj kończy się na sztandze,
 * a nie na ekranie. Stąd osobny test na każdą regułę i na każdy przypadek,
 * w którym reguły mogłyby się zderzyć.
 */
class ProgressionEngineTest {

    private fun sets(weight: Double, vararg reps: Int, rir: Int? = null) =
        reps.mapIndexed { i, r ->
            SetEntry(
                sessionId = 1, exerciseId = 1, setIndex = i + 1,
                weightKg = weight, reps = r, rir = rir, doneAt = 0
            )
        }

    private fun suggest(
        history: List<List<SetEntry>>,
        step: Double = 2.5,
        target: Double = 60.0,
        progress: ProgressMode = ProgressMode.ALL,
        raiseWeight: Boolean = progress.weight
    ) = ProgressionEngine.suggest(
        step = step,
        targetKg = target,
        repsFrom = 8,
        repsTo = 12,
        history = history,
        progress = progress,
        raiseWeight = raiseWeight
    )

    // ---- Brak historii ----

    @Test
    fun `bez historii bierzemy ciezar z planu`() {
        val s = suggest(emptyList(), target = 60.0)
        assertEquals(ProgressionEngine.Reason.FIRST_TIME, s.reason)
        assertEquals(60.0, s.weightKg, 0.001)
        assertEquals(8, s.reps)
    }

    @Test
    fun `ciezar z planu idzie bez poprawiania`() {
        assertEquals(73.6, suggest(emptyList(), target = 73.6).weightKg, 0.0)
    }

    // ---- Trzymanie ciężaru ----

    @Test
    fun `niepelny zakres powtorzen oznacza ten sam ciezar`() {
        val s = suggest(listOf(sets(60.0, 10, 9, 9)))
        assertEquals(ProgressionEngine.Reason.HOLD, s.reason)
        assertEquals(60.0, s.weightKg, 0.001)
    }

    @Test
    fun `przy trzymaniu celujemy w jedno powtorzenie wiecej`() {
        val s = suggest(listOf(sets(60.0, 10, 9, 9)))
        // najslabsza seria miala 9, wiec cel to 10
        assertEquals(10, s.reps)
    }

    @Test
    fun `cel powtorzen nie przekracza gornej granicy zakresu`() {
        val s = suggest(listOf(sets(60.0, 12, 12, 11)))
        assertEquals(ProgressionEngine.Reason.HOLD, s.reason)
        assertEquals(12, s.reps)
    }

    // ---- Podbicie ----
    //
    // Przy ciezarze w planie o ciezarze decyduje plan, bo to jego pokazuje
    // zegarek. Testy wlasnej progresji silnika (skok, przepasc)
    // ida wiec na pozycji bez ciezaru w planie - target = 0.0.

    @Test
    fun `komplet gornych powtorzen podbija ciezar o skok z planu`() {
        val s = suggest(listOf(sets(60.0, 12, 12, 12)), target = 0.0)
        assertEquals(ProgressionEngine.Reason.INCREASE, s.reason)
        assertEquals(62.5, s.weightKg, 0.001)
        assertEquals(8, s.reps)
    }

    @Test
    fun `podbicie czekajace w planie zostawia ciezar i komplet powtorzen`() {
        // Plan dalej 60 kg, bo karty z podbiciem nikt nie przyjal. Dotad
        // zegarek pokazywal 60 x 8 - cztery powtorzenia mniej niz ostatnio.
        val s = suggest(listOf(sets(60.0, 12, 12, 12)), target = 60.0)
        assertEquals(ProgressionEngine.Reason.AWAITING, s.reason)
        assertEquals(60.0, s.weightKg, 0.001)
        assertEquals(12, s.reps)
    }

    @Test
    fun `przyjete podbicie bierze ciezar z planu i cel od dolu`() {
        // Plan 65 kg, choc jeden skok od 60 to 62,5 - telefon ma
        // pokazac to samo co zegarek, czyli plan.
        val s = suggest(listOf(sets(60.0, 12, 12, 12)), target = 65.0)
        assertEquals(ProgressionEngine.Reason.INCREASE, s.reason)
        assertEquals(65.0, s.weightKg, 0.001)
        assertEquals(8, s.reps)
    }

    @Test
    fun `za lekko przy czekajacym podbiciu tez zostawia ciezar`() {
        val s = suggest(listOf(sets(60.0, 9, 9, 9, rir = 4)), target = 60.0)
        assertEquals(ProgressionEngine.Reason.AWAITING, s.reason)
        assertEquals(60.0, s.weightKg, 0.001)
        assertEquals(10, s.reps)
    }

    @Test
    fun `przepasc zostawia ciezar, dopoki nie da sie jej przeskoczyc`() {
        // 40 -> 60 kg to 50%. Po 3 x 12 na 60 kg wyszloby z rownowaznosci
        // jedno-dwa powtorzenia. Po 3 x 28 - osiem, wiec skok idzie.
        val s = suggest(listOf(sets(40.0, 12, 12, 12)), step = 20.0, target = 0.0)
        assertEquals(ProgressionEngine.Reason.HOLD, s.reason)
        assertEquals(40.0, s.weightKg, 0.001)
        assertEquals(13, s.reps)
        val poDlugim = suggest(listOf(sets(40.0, 28, 28, 28)), step = 20.0, target = 0.0)
        assertEquals(ProgressionEngine.Reason.INCREASE, poDlugim.reason)
        assertEquals(60.0, poDlugim.weightKg, 0.001)
    }

    @Test
    fun `skok moze wypasc na szesc powtorzen`() {
        // 45 -> 50 kg: po 3 x 12 wychodzi na 50 kg siedem powtorzen. Ponizej
        // dolu zakresu, ale powyzej progu, od ktorego wolno zaczac.
        val s = suggest(listOf(sets(45.0, 12, 12, 12)), step = 5.0, target = 0.0)
        assertEquals(ProgressionEngine.Reason.INCREASE, s.reason)
        assertEquals(50.0, s.weightKg, 0.001)
    }

    @Test
    fun `wysokie RIR podbija ciezar mimo niepelnego zakresu`() {
        val s = suggest(listOf(sets(60.0, 9, 9, 9, rir = 4)), target = 0.0)
        assertEquals(ProgressionEngine.Reason.INCREASE_EASY, s.reason)
        assertEquals(62.5, s.weightKg, 0.001)
    }

    @Test
    fun `niskie RIR nie podbija ciezaru`() {
        val s = suggest(listOf(sets(60.0, 9, 9, 9, rir = 1)))
        assertEquals(ProgressionEngine.Reason.HOLD, s.reason)
    }

    @Test
    fun `brak RIR nie jest traktowany jak lekka seria`() {
        val s = suggest(listOf(sets(60.0, 9, 9, 9)))
        assertEquals(ProgressionEngine.Reason.HOLD, s.reason)
    }

    // ---- Cofnięcie ----

    @Test
    fun `jednorazowy spadek ponizej zakresu jeszcze nie cofa ciezaru`() {
        // Jedna slabsza sesja to szum - nie reagujemy.
        val s = suggest(listOf(sets(60.0, 6, 6, 5)))
        assertEquals(ProgressionEngine.Reason.HOLD, s.reason)
        assertEquals(60.0, s.weightKg, 0.001)
    }

    @Test
    fun `dwa treningi po siedem nie cofaja ciezaru`() {
        // Karta proponuje skok, na ktorym wyjdzie szesc-siedem powtorzen.
        // Przy granicy z dolu zakresu ekran kazal z tego ciezaru schodzic.
        listOf(sets(60.0, 7, 7, 7), sets(60.0, 9, 7, 5)).forEach { seria ->
            val s = suggest(listOf(seria, seria))
            assertEquals(ProgressionEngine.Reason.HOLD, s.reason)
            assertEquals(60.0, s.weightKg, 0.001)
        }
    }

    @Test
    fun `drugi spadek ponizej zakresu cofa ciezar`() {
        val s = suggest(
            listOf(
                sets(60.0, 6, 6, 5),
                sets(60.0, 8, 7, 7)
            )
        )
        assertEquals(ProgressionEngine.Reason.DELOAD, s.reason)
        assertTrue("cofniecie musi zmniejszyc ciezar", s.weightKg < 60.0)
        assertTrue(s.note, s.note.contains("poniżej 6 powtórzeń"))
    }

    @Test
    fun `cztery sesje bez postepu uznajemy za zastoj`() {
        val s = suggest(List(4) { sets(60.0, 10, 10, 9) })
        assertEquals(ProgressionEngine.Reason.STALLED, s.reason)
        assertTrue(s.weightKg < 60.0)
    }

    @Test
    fun `trzy sesje bez postepu to jeszcze nie zastoj`() {
        val s = suggest(List(3) { sets(60.0, 10, 10, 9) })
        assertEquals(ProgressionEngine.Reason.HOLD, s.reason)
    }

    @Test
    fun `zmiana ciezaru przerywa liczenie zastoju`() {
        // Trzy sesje na 60 kg, ale wczesniej byl inny ciezar - seria sie nie sumuje.
        val s = suggest(
            listOf(
                sets(60.0, 10, 10, 9),
                sets(60.0, 10, 9, 9),
                sets(60.0, 9, 9, 9),
                sets(57.5, 12, 12, 12)
            )
        )
        assertEquals(ProgressionEngine.Reason.HOLD, s.reason)
    }

    @Test
    fun `cofniecie nigdy nie podnosi ciezaru`() {
        // Przy skoku wiekszym niz dziesiec procent zejscie i tak jest w dol.
        val s = suggest(List(4) { sets(60.0, 10, 10, 9) }, step = 20.0)
        assertTrue("deload nie moze zwiekszyc obciazenia", s.weightKg < 60.0)
    }

    // ---- Serie dojściowe ----

    @Test
    fun `serie rozgrzewkowe nie wplywaja na decyzje`() {
        val warmup = SetEntry(
            sessionId = 1, exerciseId = 1, setIndex = 1,
            weightKg = 100.0, reps = 5, isWarmup = true, doneAt = 0
        )
        val s = suggest(listOf(listOf(warmup) + sets(60.0, 12, 12, 12)), target = 0.0)
        assertEquals(ProgressionEngine.Reason.INCREASE, s.reason)
        // Gdyby rozgrzewka weszla do rachunku, ciezarem roboczym byloby 100 kg.
        assertEquals(62.5, s.weightKg, 0.001)
    }

    @Test
    fun `lzejsze serie dojsciowe nie obnizaja ciezaru roboczego`() {
        val s = suggest(listOf(sets(40.0, 10) + sets(60.0, 12, 12, 12)), target = 0.0)
        assertEquals(ProgressionEngine.Reason.INCREASE, s.reason)
        assertEquals(62.5, s.weightKg, 0.001)
    }

    // ---- Skok z planu ----

    @Test
    fun `podbicie idzie o skok ustawiony przy cwiczeniu`() {
        listOf(2.5 to 37.5, 1.15 to 36.15).forEach { (skok, wynik) ->
            val s = suggest(listOf(sets(35.0, 12, 12, 12)), step = skok, target = 0.0)
            assertEquals(ProgressionEngine.Reason.INCREASE, s.reason)
            assertEquals(wynik, s.weightKg, 0.001)
        }
    }

    @Test
    fun `bez skoku ciezar nie rosnie, a powtorzenia tak`() {
        val komplet = suggest(listOf(sets(35.0, 12, 12, 12)), target = 35.0, raiseWeight = false)
        assertEquals(35.0, komplet.weightKg, 0.001)
        val wDrodze = suggest(listOf(sets(35.0, 10, 9, 9, rir = 4)), target = 35.0, raiseWeight = false)
        assertEquals(35.0, wDrodze.weightKg, 0.001)
        assertEquals(10, wDrodze.reps)
        assertTrue(wDrodze.note, !wDrodze.note.contains("w górę"))
    }

    @Test
    fun `przepasc na lekkim wyciagu zostawia ciezar i doklada powtorzen`() {
        // 10 -> 12,5 kg to 25%: z rownowaznosci trzy powtorzenia na 12,5.
        // Zegarek ma podpowiedziec 13 na 10 kg, nie 8 na ciezarze z przepasci.
        val s = suggest(listOf(sets(10.0, 12, 12, 12)), target = 0.0)
        assertEquals(ProgressionEngine.Reason.HOLD, s.reason)
        assertEquals(10.0, s.weightKg, 0.001)
        assertEquals(13, s.reps)
    }

    @Test
    fun `cofniecie idzie calymi skokami`() {
        val s = suggest(List(4) { sets(35.0, 10, 10, 9) })
        assertEquals(ProgressionEngine.Reason.STALLED, s.reason)
        assertEquals(32.5, s.weightKg, 0.001)
    }

    @Test
    fun `gdy lzej sie nie da, ciezar zostaje i notatka to mowi`() {
        val s = suggest(List(4) { sets(5.0, 10, 10, 9) }, step = 5.0, target = 5.0)
        assertEquals(5.0, s.weightKg, 0.001)
        assertTrue(s.note, s.note.contains("Lżej się już nie da"))
    }

    // ---- Progresja wyłączona w całości albo w części ----

    @Test
    fun `wylaczona progresja powtarza ostatni trening`() {
        val s = suggest(listOf(sets(60.0, 10, 9, 9)), progress = ProgressMode.OFF)
        assertEquals(ProgressionEngine.Reason.KEEP, s.reason)
        assertEquals(60.0, s.weightKg, 0.001)
        // W trybie pelnym celem byloby 10 - patrz "celujemy w jedno wiecej".
        assertEquals(9, s.reps)
    }

    @Test
    fun `wylaczona progresja nie podbija nawet po komplecie`() {
        val s = suggest(listOf(sets(60.0, 12, 12, 12, rir = 4)), progress = ProgressMode.OFF)
        assertEquals(ProgressionEngine.Reason.KEEP, s.reason)
        assertEquals(60.0, s.weightKg, 0.001)
        assertEquals(12, s.reps)
    }

    @Test
    fun `bez dokladania ciezaru komplet powtorzen zostaje na tym samym ciezarze`() {
        val s = suggest(listOf(sets(60.0, 12, 12, 12)), progress = ProgressMode.NO_WEIGHT)
        assertEquals(ProgressionEngine.Reason.KEEP, s.reason)
        assertEquals(60.0, s.weightKg, 0.001)
        assertEquals(12, s.reps)
    }

    @Test
    fun `bez dokladania ciezaru powtorzenia dalej rosna`() {
        val s = suggest(listOf(sets(60.0, 10, 9, 9)), progress = ProgressMode.NO_WEIGHT)
        assertEquals(ProgressionEngine.Reason.HOLD, s.reason)
        assertEquals(10, s.reps)
    }

    @Test
    fun `bez dokladania ciezaru wysokie RIR go nie podbija`() {
        val s = suggest(listOf(sets(60.0, 9, 9, 9, rir = 4)), progress = ProgressMode.NO_WEIGHT)
        assertEquals(ProgressionEngine.Reason.HOLD, s.reason)
        assertEquals(60.0, s.weightKg, 0.001)
        assertEquals(10, s.reps)
    }

    @Test
    fun `bez dokladania ciezaru stanie na ciezarze to nie zastoj`() {
        // W trybie pelnym cztery takie sesje koncza sie cofnieciem.
        val wZakresie = suggest(List(4) { sets(60.0, 10, 10, 9) }, progress = ProgressMode.NO_WEIGHT)
        assertEquals(ProgressionEngine.Reason.HOLD, wZakresie.reason)
        assertEquals(60.0, wZakresie.weightKg, 0.001)

        val naSzczycie = suggest(List(4) { sets(60.0, 12, 12, 12) }, progress = ProgressMode.NO_WEIGHT)
        assertEquals(ProgressionEngine.Reason.KEEP, naSzczycie.reason)
        assertEquals(60.0, naSzczycie.weightKg, 0.001)
    }

    @Test
    fun `blokada dokladania nie blokuje cofniecia po spadku ponizej zakresu`() {
        val spadek = listOf(sets(60.0, 6, 6, 5), sets(60.0, 8, 7, 7))
        listOf(ProgressMode.NO_WEIGHT, ProgressMode.NO_REPS).forEach { tryb ->
            val s = suggest(spadek, progress = tryb)
            assertEquals("tryb $tryb", ProgressionEngine.Reason.DELOAD, s.reason)
            assertTrue(s.weightKg < 60.0)
        }
    }

    @Test
    fun `bez dokladania powtorzen cel zostaje tam, gdzie byl`() {
        val s = suggest(listOf(sets(60.0, 10, 9, 9)), progress = ProgressMode.NO_REPS)
        assertEquals(ProgressionEngine.Reason.KEEP, s.reason)
        assertEquals(60.0, s.weightKg, 0.001)
        assertEquals(9, s.reps)
    }

    @Test
    fun `bez dokladania powtorzen komplet dalej podbija ciezar`() {
        val s = suggest(listOf(sets(60.0, 12, 12, 12)), target = 0.0, progress = ProgressMode.NO_REPS)
        assertEquals(ProgressionEngine.Reason.INCREASE, s.reason)
        assertEquals(62.5, s.weightKg, 0.001)
    }

    // ---- To samo ćwiczenie w dwóch jednostkach ----

    @Test
    fun `cel w jednostce liczy sie z jej wlasnego treningu`() {
        // Unoszenie bokiem: B 8-12 na 62,5, w C lzej i do pietnastu.
        val b = sets(62.5, 10, 10, 9, 9)
        val c = sets(50.0, 15, 15, 15, 15)
        val osobno = suggest(listOf(b), target = 62.5)
        assertEquals(62.5, osobno.weightKg, 0.001)
        assertEquals(10, osobno.reps)
        // Wspolna historia konczyla sie tu osmioma - dlatego zapytanie bierze
        // treningi jednej jednostki, a nie wszystkie z tym cwiczeniem.
        assertEquals(8, suggest(listOf(c, b), target = 62.5).reps)
    }
}
