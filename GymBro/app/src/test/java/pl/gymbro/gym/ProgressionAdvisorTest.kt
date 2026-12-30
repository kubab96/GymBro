package pl.gymbro.gym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.gymbro.data.Equipment
import pl.gymbro.data.Phase
import pl.gymbro.data.PlanItem
import pl.gymbro.data.ProgressMode
import pl.gymbro.data.StoredAdvice
import pl.gymbro.data.SetEntry
import pl.gymbro.data.TrainingGoal

/**
 * Przypadki wprost z `docs/progresja.md`, rozdział 5.
 *
 * Domyślny skok 2 kg przy 80 kg to 2,5% - drobny, więc wystarcza jedna dobra
 * sesja. Testy grubego skoku i przepaści podają własny.
 */
class ProgressionAdvisorTest {

    private fun item(
        sets: Int = 4,
        target: Double = 80.0,
        from: Int = 8,
        to: Int = 12,
        goal: TrainingGoal? = null,
        progress: ProgressMode = ProgressMode.ALL,
        step: Double? = 2.0
    ) = PlanItem(
        id = 1, planId = 1, exerciseId = 1, position = 0,
        targetKg = target, sets = sets, repsFrom = from, repsTo = to, restSec = 180,
        equipment = Equipment.BARBELL, goal = goal, progress = progress, stepKg = step
    )

    private fun outing(weight: Double, reps: Int, n: Int = 4, rir: Int? = null) =
        ProgressionAdvisor.Outing(
            (0 until n).map {
                SetEntry(
                    sessionId = 1, exerciseId = 1, setIndex = it,
                    weightKg = weight, reps = reps, rir = rir, doneAt = 0
                )
            }
        )

    private fun sets(weight: Double, vararg reps: Int) = ProgressionAdvisor.Outing(
        reps.mapIndexed { i, r ->
            SetEntry(
                sessionId = 1, exerciseId = 1, setIndex = i,
                weightKg = weight, reps = r, rir = null, doneAt = 0
            )
        }
    )

    private fun advise(
        history: List<ProgressionAdvisor.Outing>,
        item: PlanItem = item(),
        goal: TrainingGoal = TrainingGoal.MIXED,
        phase: Phase = Phase.MAINTAIN
    ) = ProgressionAdvisor.advise(item, history, goal, phase)

    // ---- Szczyt zakresu ---------------------------------------------------

    @Test
    fun `propozycja nie niesie ogona zmiennoprzecinkowego`() {
        // 79,1 + 2,3 w Double to 81.39999999999999. Na ekranie tego nie widac,
        // ale w bazie ogon zostawal i wracal przy kazdym porownaniu ciezaru.
        val w = advise(listOf(outing(79.1, 12, rir = 1)), item(target = 79.1, step = 2.3))?.weightKg!!
        assertEquals(81.4, w, 0.0)
    }

    @Test
    fun `szczyt zakresu z zapasem podnosi ciezar`() {
        val a = advise(listOf(outing(80.0, 12, rir = 1)))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(82.0, a?.weightKg!!, 0.01)
        assertTrue(a.preselected)
    }

    @Test
    fun `zapas zero nie blokuje podbicia`() {
        val zero = advise(listOf(outing(80.0, 12, rir = 0)))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, zero?.kind)
        assertEquals(82.0, zero?.weightKg!!, 0.01)
    }

    @Test
    fun `duzy zapas podnosi ciezar mimo niewyrobionego zakresu`() {
        val a = advise(listOf(outing(80.0, 10, rir = 3)))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(82.0, a?.weightKg!!, 0.01)
    }

    @Test
    fun `niedobity zakres daje cel powtorzen, nie cisze`() {
        // Dotad tu byla cisza i podwojna progresja dzialala po cichu - nikt
        // nie mowil, ze nastepnym razem trzeba celowac w jedenascie.
        val a = advise(listOf(outing(80.0, 10, rir = 1)))
        assertEquals(ProgressionAdvisor.Kind.REPS_GOAL, a?.kind)
        assertEquals(11, a?.repsTo)
        assertTrue(a!!.preselected)
    }

    @Test
    fun `cel powtorzen ze sredniej, nie z najslabszej serii`() {
        val teraz = sets(80.0, 12, 11, 8, 9)
        val a = advise(listOf(teraz))
        assertEquals(ProgressionAdvisor.Kind.REPS_GOAL, a?.kind)
        assertEquals("srednia 10 plus jedno", 11, a?.repsTo)
    }

    @Test
    fun `spadek tonazu ponizej szczytu mowi bez zmian z liczbami`() {
        val a = advise(listOf(outing(80.0, 10), outing(80.0, 11)))
        assertEquals(ProgressionAdvisor.Kind.HOLD, a?.kind)
        assertTrue("powod ma niesc procent spadku: ${a?.reason}", a!!.reason.contains("o 9% mniej"))
        assertTrue("bez slow z podrecznika: ${a.reason}", !a.reason.contains("tonaż"))
        assertTrue(!a.preselected)
    }

    @Test
    fun `wzrost tonazu ponizej szczytu daje cel powtorzen`() {
        val a = advise(listOf(outing(80.0, 11), outing(80.0, 10)))
        assertEquals(ProgressionAdvisor.Kind.REPS_GOAL, a?.kind)
        assertEquals(12, a?.repsTo)
        assertTrue(a!!.reason, a.reason.contains("o 10% więcej"))
    }

    @Test
    fun `zakres liczymy z sumy powtorzen, nie z najslabszej serii`() {
        // 13/12/12/11 to 48 powtorzen przy 4 x 12 - zakres wyczerpany, choc
        // jedna seria wyszla jedenascie.
        val a = advise(listOf(sets(80.0, 13, 12, 12, 11)))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
    }

    @Test
    fun `slaba ostatnia seria nie blokuje podbicia, gdy suma wystarcza`() {
        // Liczy sie calosc: 48 powtorzen to pelne 4 x 12, piatka na koncu
        // niczego nie przekresla. Brakujace jedno powtorzenie juz tak.
        val pelna = advise(listOf(sets(80.0, 20, 16, 7, 5)))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, pelna?.kind)
        val brakuje = advise(listOf(sets(80.0, 20, 15, 7, 5)))
        assertTrue("$brakuje", brakuje?.kind != ProgressionAdvisor.Kind.WEIGHT_UP)
    }

    // ---- O ile w gore ------------------------------------------------------

    /** Zapas i nadmiar powtorzen mowia, czy podniesc - o ile, mowi tylko plan. */
    @Test
    fun `propozycja to jeden skok z planu`() {
        listOf(12, 15, 20, 30).forEach { powt ->
            listOf(0, 1, 2, 4).forEach { zapas ->
                val a = advise(listOf(outing(80.0, powt, rir = zapas)))
                assertEquals("$powt/$zapas", ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
                assertEquals("$powt/$zapas", 82.0, a?.weightKg!!, 0.0)
            }
        }
        val talerzyk = advise(listOf(outing(35.0, 13, rir = 1), outing(35.0, 12, rir = 1)), item(target = 35.0, step = 1.15))
        assertEquals(36.15, talerzyk?.weightKg!!, 0.0)
        val hantle = advise(List(2) { outing(20.0, 12, rir = 1) }, item(target = 20.0, step = 2.5))
        assertEquals(22.5, hantle?.weightKg!!, 0.0)
    }

    // ---- Gruby prog ciezaru -----------------------------------------------

    @Test
    fun `gruby prog, ktory tonaz udzwignie, idzie w ciezar`() {
        // 15/12/12 na 16,8 kg: z rownowaznosci osiem powtorzen na 18,6 kg,
        // czyli w zakresie. Dotad skok ponad piec procent zawsze przegrywal
        // z wydluzaniem zakresu.
        val teraz = ProgressionAdvisor.Outing(
            listOf(15, 12, 12).mapIndexed { i, r ->
                SetEntry(sessionId = 1, exerciseId = 1, setIndex = i,
                    weightKg = 16.8, reps = r, rir = 1, doneAt = 0)
            }
        )
        val a = advise(listOf(teraz), item = item(sets = 3, target = 16.8, step = 1.8))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(18.6, a?.weightKg!!, 0.01)
        assertTrue(a.preselected)
    }

    @Test
    fun `przepasc nie do przeskoczenia wydluza zakres ponad dwanascie`() {
        // Rowne 3 x 12 na granicy (zapas 0): na 20,4 kg wychodza cztery
        // powtorzenia, a zaczac wolno od szesciu. Dotad od razu szla seria,
        // a powtorzenia - jedyne, co przybliza do skoku - nie rosly wcale.
        val a = advise(
            listOf(outing(16.8, 12, n = 3, rir = 0)),
            item = item(sets = 3, target = 16.8, step = 3.6)
        )
        assertEquals(ProgressionAdvisor.Kind.REPS_UP, a?.kind)
        assertEquals(14, a?.repsTo)
        assertTrue(a!!.reason, a.reason.contains("duży skok") && a.reason.contains("około 4 powtórzenia"))
    }

    @Test
    fun `skok moze wypasc na szesc powtorzen`() {
        // Na 18,6 kg wychodzi siedem - ponizej dolu zakresu, ale na wiekszym
        // ciezarze wolno zaczynac od szesciu.
        val a = advise(
            listOf(outing(16.8, 12, n = 3, rir = 0)),
            item = item(sets = 3, target = 16.8, step = 1.8)
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(18.6, a?.weightKg!!, 0.01)
    }

    @Test
    fun `przepasc 10 na 18 kg tez idzie powtorzeniami`() {
        val a = advise(
            listOf(outing(10.0, 12, n = 3, rir = 1)),
            item = item(sets = 3, target = 10.0, step = 8.0)
        )
        assertEquals(ProgressionAdvisor.Kind.REPS_UP, a?.kind)
        assertEquals(14, a?.repsTo)
    }

    @Test
    fun `przepasc i zakres do pietnastu doklada serie`() {
        // 3 x 15 na 10 kg to z rownowaznosci okolo 15 kg na jedno powtorzenie -
        // do 18 dalej daleko. Powtorzenia wyczerpane, dochodzi seria.
        val a = advise(
            listOf(outing(10.0, 15, n = 3, rir = 1)),
            item = item(sets = 3, target = 10.0, to = 15, step = 8.0)
        )
        assertEquals(ProgressionAdvisor.Kind.SET_UP, a?.kind)
        assertEquals(4, a?.sets)
    }

    @Test
    fun `most przez przepasc konczy sie skokiem i powrotem zakresu`() {
        // Zakres wydluzony na czas przepasci do 8-14. Przy 3 x 13 jest juz
        // osiem powtorzen na 18,6 kg - skok, choc 14 nie zostalo dobite.
        val pozycja = item(sets = 3, target = 16.8, to = 14, step = 1.8)
        val a = advise(listOf(outing(16.8, 13, n = 3, rir = 1)), item = pozycja)
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(18.6, a?.weightKg!!, 0.01)
        assertEquals("zakres wraca do dwunastu", 12, a.repsTo)

        val poPrzyjeciu = ProgressionAdvisor.applyTo(
            pozycja.copy(advice = StoredAdvice(kind = a.kind.name, weightKg = a.weightKg, repsTo = a.repsTo))
        )
        assertEquals(18.6, poPrzyjeciu.targetKg, 0.01)
        assertEquals(12, poPrzyjeciu.repsTo)
        assertEquals(8, poPrzyjeciu.repsFrom)
    }

    @Test
    fun `zakres z dolem od dwunastu nie jest mostem i zostaje po skoku`() {
        // Lydki 15-20: wydluzony zakres jest wyborem, nie przejsciem.
        val a = advise(
            listOf(outing(16.8, 20, n = 3, rir = 1)),
            item = item(sets = 3, target = 16.8, from = 15, to = 20, step = 1.8)
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertNull(a?.repsTo)
    }

    @Test
    fun `dla sily nie dokladamy serii`() {
        val a = advise(
            listOf(outing(16.8, 12, n = 3, rir = 1)),
            item = item(sets = 3, target = 16.8, step = 1.8),
            goal = TrainingGoal.STRENGTH
        )
        assertTrue(a?.kind != ProgressionAdvisor.Kind.SET_UP)
    }

    // ---- Zastoj i spadek (praktyka trenera, progresja.md krok 6) ---------

    private val dzien = 24L * 60 * 60 * 1000

    /** Sesja z data: [d] dni od poczatku historii. Zastoj liczy sie w tygodniach. */
    private fun dnia(d: Int, weight: Double, reps: Int, n: Int = 4, rir: Int? = null) =
        ProgressionAdvisor.Outing(
            (0 until n).map {
                SetEntry(
                    sessionId = d.toLong(), exerciseId = 1, setIndex = it,
                    weightKg = weight, reps = reps, rir = rir, doneAt = d * dzien + it
                )
            }
        )

    /** Raz w tygodniu przez szesc tygodni to samo 4 x 10 na 80 kg, od najnowszej. */
    private fun stoi(reps: Int = 10, n: Int = 4) = (42 downTo 0 step 7).map { dnia(it, 80.0, reps, n) }

    @Test
    fun `cztery tygodnie bez poprawy na masie dokladaja serie`() {
        val a = advise(stoi(), phase = Phase.BULK)
        assertEquals(ProgressionAdvisor.Kind.SET_UP, a?.kind)
        assertEquals(5, a?.sets)
        assertTrue(a!!.reason, a.reason.contains("4 tygodni"))
        assertTrue(a.preselected)
    }

    @Test
    fun `utrzymanie wagi zachowuje sie jak masa`() {
        assertEquals(ProgressionAdvisor.Kind.SET_UP, advise(stoi(), phase = Phase.MAINTAIN)?.kind)
    }

    @Test
    fun `na redukcji utrzymanie wyniku to sukces, nie zejscie`() {
        val a = advise(stoi(), phase = Phase.CUT)
        assertEquals(ProgressionAdvisor.Kind.HOLD, a?.kind)
        assertTrue(a!!.reason, a.reason.contains("sukces"))
        assertNull("bez zmian w planie", a.sets)
    }

    @Test
    fun `trzy sesje bez poprawy w jednym tygodniu to jeszcze nie zastoj`() {
        // Dotad trzy sesje wystarczaly - przy treningu trzy razy w tygodniu
        // to byl tydzien, a karta mowila o zastoju i proponowala zejscie.
        val a = advise(listOf(dnia(6, 80.0, 10, rir = 0), dnia(3, 80.0, 10, rir = 0), dnia(0, 80.0, 10, rir = 0)))
        assertTrue("$a", a?.kind != ProgressionAdvisor.Kind.WEIGHT_DOWN && a?.kind != ProgressionAdvisor.Kind.SET_UP)
    }

    @Test
    fun `jedno powtorzenie wiecej w oknie to postep, nie zastoj`() {
        val historia = stoi().toMutableList()
        historia[2] = dnia(28, 80.0, 10).let { ProgressionAdvisor.Outing(it.sets.mapIndexed { i, s -> if (i == 0) s.copy(reps = 11) else s }) }
        val a = advise(historia, phase = Phase.BULK)
        assertTrue("$a", a?.kind != ProgressionAdvisor.Kind.SET_UP)
    }

    @Test
    fun `wiekszy ciezar w oknie to postep, choc powtorzen mniej`() {
        val historia = listOf(
            dnia(42, 80.0, 10), dnia(35, 80.0, 10), dnia(28, 81.4, 8),
            dnia(21, 80.0, 10), dnia(14, 80.0, 10), dnia(7, 80.0, 10), dnia(0, 80.0, 10)
        )
        val a = advise(historia, phase = Phase.BULK)
        assertTrue("$a", a?.kind != ProgressionAdvisor.Kind.SET_UP)
    }

    @Test
    fun `lzej przy tym samym wyniku to postep, gdy zapasowi mozna wierzyc`() {
        val z = { d: Int, rir: Int -> dnia(d, 80.0, 10, rir = rir) }
        val historia = listOf(z(42, 2), z(35, 2), z(28, 1), z(21, 1), z(14, 0), z(7, 0), z(0, 0))
        assertEquals("zapas rosl - bylo coraz lzej", ProgressionAdvisor.Kind.REPS_GOAL,
            ProgressionAdvisor.advise(item(), historia, TrainingGoal.MIXED, Phase.BULK)?.kind)
        assertEquals("zapas bez zmiennosci nic nie mowi", ProgressionAdvisor.Kind.SET_UP,
            ProgressionAdvisor.advise(item(), historia, TrainingGoal.MIXED, Phase.BULK, rirUseless = true)?.kind)
    }

    @Test
    fun `zastoj ponizej dolu zakresu schodzi z ciezaru w kazdej fazie`() {
        listOf(Phase.BULK, Phase.MAINTAIN, Phase.CUT).forEach { faza ->
            val a = advise(stoi(reps = 7), phase = faza)
            assertEquals("faza $faza", ProgressionAdvisor.Kind.WEIGHT_DOWN, a?.kind)
            assertEquals(72.0, a?.weightKg!!, 0.001)
            assertTrue("zejscie ma byc odznaczone", !a.preselected)
        }
    }

    @Test
    fun `zejscie idzie calymi skokami`() {
        fun zejscie(kg: Double, skok: Double) = advise(
            (42 downTo 0 step 7).map { dnia(it, kg, 7) }, item(target = kg, step = skok), phase = Phase.BULK
        )
        // Gole 90% z 35 to 31,5 - ciezar, ktorego na stosie nie ma.
        assertEquals(32.5, zejscie(35.0, 2.5)?.weightKg!!, 0.001)
        assertEquals(32.7, zejscie(36.15, 1.15)?.weightKg!!, 0.001)
        assertEquals(90.0, zejscie(100.0, 2.5)?.weightKg!!, 0.001)
        // Ponizej jednego skoku nie ma z czego zejsc, ale cisza tez nie zostaje.
        val dol = zejscie(5.0, 5.0)
        assertNotNull(dol)
        assertTrue("$dol", dol?.kind != ProgressionAdvisor.Kind.WEIGHT_DOWN)
    }

    @Test
    fun `zastoj z jedna slabsza seria doklada serie`() {
        // 11/9/8/7 to 35 powtorzen na 32 z dolu zakresu. Siodemka na koncu
        // dawala dotad zejscie z ciezaru, choc trening miesci sie w zakresie.
        val powt = listOf(11, 9, 8, 7)
        val historia = stoi().map { o ->
            ProgressionAdvisor.Outing(o.sets.mapIndexed { i, s -> s.copy(reps = powt[i]) })
        }
        assertEquals(ProgressionAdvisor.Kind.SET_UP, advise(historia, phase = Phase.BULK)?.kind)
    }

    @Test
    fun `zastoj na sile i przy komplecie serii schodzi z ciezaru`() {
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_DOWN,
            advise(stoi(), goal = TrainingGoal.STRENGTH, phase = Phase.BULK)?.kind)
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_DOWN,
            advise(stoi(n = 6), item = item(sets = 6), phase = Phase.BULK)?.kind)
    }

    @Test
    fun `na masie przy wadze, ktora nie rosnie, najpierw jedzenie`() {
        val a = ProgressionAdvisor.advise(item(), stoi(), TrainingGoal.MIXED, Phase.BULK, weightFlat = true)
        assertEquals(ProgressionAdvisor.Kind.HOLD, a?.kind)
        assertTrue(a!!.reason, a.reason.contains("250 kcal"))
        val utrzymanie = ProgressionAdvisor.advise(item(), stoi(), TrainingGoal.MIXED, Phase.MAINTAIN, weightFlat = true)
        assertEquals("przy utrzymaniu waga ma stac", ProgressionAdvisor.Kind.SET_UP, utrzymanie?.kind)
    }

    @Test
    fun `rosnace powtorzenia to nie zastoj`() {
        val a = advise(
            listOf(outing(80.0, 11, rir = 0), outing(80.0, 10, rir = 0), outing(80.0, 9, rir = 0))
        )
        assertEquals("tonaz rosl - to postep", ProgressionAdvisor.Kind.REPS_GOAL, a?.kind)
    }

    /** Dwa ostatnie treningi wyraznie slabsze od tych sprzed nich. */
    private fun spada(sets: Int = 4) = listOf(
        dnia(21, 80.0, 8, sets), dnia(14, 80.0, 8, sets), dnia(7, 80.0, 10, sets), dnia(0, 80.0, 10, sets)
    )

    @Test
    fun `spadek wynikow na masie odejmuje serie na chwile`() {
        val a = advise(spada(), phase = Phase.BULK)
        assertEquals(ProgressionAdvisor.Kind.SET_DOWN, a?.kind)
        assertEquals(3, a?.sets)
        assertTrue(a!!.reason, a.reason.contains("wrócimy do 4"))
        assertTrue("krok w tyl przychodzi odznaczony", !a.preselected)
    }

    @Test
    fun `spadek na redukcji odejmuje serie, nie ciezar`() {
        val a = advise(spada(), phase = Phase.CUT)
        assertEquals(ProgressionAdvisor.Kind.SET_DOWN, a?.kind)
        assertTrue(a!!.reason, a.reason.contains("ciężar zostaje"))
    }

    @Test
    fun `jeden slaby trening to nie spadek`() {
        val historia = listOf(dnia(14, 80.0, 8), dnia(7, 80.0, 10), dnia(0, 80.0, 10))
        assertTrue(advise(historia, phase = Phase.BULK)?.kind != ProgressionAdvisor.Kind.SET_DOWN)
    }

    @Test
    fun `mniej powtorzen po podbiciu ciezaru to nie spadek`() {
        // 12 na 80 i 9 na 81,4 wychodzilo z rownowaznosci jako piec procent mniej.
        val historia = listOf(dnia(14, 81.4, 9), dnia(7, 81.4, 9), dnia(0, 80.0, 12))
        assertTrue(advise(historia, item = item(target = 81.4), phase = Phase.BULK)?.kind != ProgressionAdvisor.Kind.SET_DOWN)
    }

    @Test
    fun `spadek przy dwoch seriach schodzi z ciezaru`() {
        val a = advise(spada(sets = 2), item = item(sets = 2), phase = Phase.BULK)
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_DOWN, a?.kind)
    }

    @Test
    fun `seria wraca, gdy wyniki sie odbily`() {
        // Trzy serie po odjeciu, wynik lepszy niz w ostatnim slabym treningu.
        val historia = listOf(dnia(28, 80.0, 10, 3)) + spada()
        val a = advise(historia, item = item(sets = 3), phase = Phase.BULK)
        assertEquals(ProgressionAdvisor.Kind.SET_UP, a?.kind)
        assertEquals(4, a?.sets)
        assertTrue(a!!.preselected)
    }

    @Test
    fun `seria nie wraca po jednym treningu bez odbicia i nie odejmuje kolejnej`() {
        val historia = listOf(dnia(28, 80.0, 8, 3)) + spada()
        val a = advise(historia, item = item(sets = 3), phase = Phase.BULK)
        assertEquals(ProgressionAdvisor.Kind.HOLD, a?.kind)
        assertNull(a?.sets)
    }

    @Test
    fun `na masie seria wraca po dwoch treningach, na redukcji tylko po odbiciu`() {
        val historia = listOf(dnia(35, 80.0, 8, 3), dnia(28, 80.0, 8, 3)) + spada()
        assertEquals(ProgressionAdvisor.Kind.SET_UP,
            advise(historia, item = item(sets = 3), phase = Phase.BULK)?.kind)
        assertTrue(advise(historia, item = item(sets = 3), phase = Phase.CUT)?.kind != ProgressionAdvisor.Kind.SET_UP)
    }

    @Test
    fun `serie zmniejszone recznie, bez spadku, nie wracaja same`() {
        val historia = listOf(dnia(21, 80.0, 10, 3), dnia(14, 80.0, 10, 4), dnia(7, 80.0, 10, 4))
        assertTrue(advise(historia, item = item(sets = 3), phase = Phase.BULK)?.kind != ProgressionAdvisor.Kind.SET_UP)
    }

    @Test
    fun `seria mniej po przyjeciu zmienia plan`() {
        val po = ProgressionAdvisor.applyTo(item().copy(advice = StoredAdvice(kind = "SET_DOWN", sets = 3)))
        assertEquals(3, po.sets)
        assertTrue(ProgressionAdvisor.stillFits(item(progress = ProgressMode.NO_WEIGHT).copy(advice = StoredAdvice(kind = "SET_DOWN", sets = 3))))
    }

    // ---- Kiedy milczymy ---------------------------------------------------

    @Test
    fun `wyciszone cwiczenie nie odzywa sie wcale`() {
        assertNull(advise(listOf(outing(80.0, 12, rir = 3)), item = item(progress = ProgressMode.OFF)))
    }

    // ---- Progresja wylaczona czesciowo ------------------------------------

    @Test
    fun `bez dokladania ciezaru szczyt zakresu wydluza zakres`() {
        // Prog jest drobny (80 -> 82), wiec zwykle poszedlby ciezar.
        val a = advise(
            listOf(outing(80.0, 10, rir = 1)),
            item = item(to = 10, progress = ProgressMode.NO_WEIGHT)
        )
        assertEquals(ProgressionAdvisor.Kind.REPS_UP, a?.kind)
        assertEquals(12, a?.repsTo)
    }

    @Test
    fun `bez dokladania ciezaru zakres do dwunastu doklada serie`() {
        val a = advise(
            listOf(outing(80.0, 12, rir = 1)),
            item = item(progress = ProgressMode.NO_WEIGHT)
        )
        assertEquals(ProgressionAdvisor.Kind.SET_UP, a?.kind)
        assertEquals(5, a?.sets)
    }

    @Test
    fun `bez dokladania ciezaru duzy zapas przy niedobitym zakresie to cisza`() {
        // W trybie pelnym to samo daje podbicie ciezaru - patrz wyzej.
        val a = advise(
            listOf(outing(80.0, 10, rir = 3)),
            item = item(progress = ProgressMode.NO_WEIGHT)
        )
        assertNull("w zakresie jest jeszcze miejsce na powtorzenia", a)
    }

    @Test
    fun `bez dokladania ciezaru plan nie goni ciezszego treningu`() {
        val teraz = ProgressionAdvisor.Outing(
            listOf(12, 9, 8).mapIndexed { i, reps ->
                SetEntry(
                    sessionId = 53, exerciseId = 4, setIndex = i,
                    weightKg = 39.1, reps = reps, rir = 0, doneAt = 0
                )
            }
        )
        val a = advise(
            listOf(teraz),
            item = item(sets = 3, target = 36.8, progress = ProgressMode.NO_WEIGHT)
        )
        assertTrue("podciagniecie planu to tez dolozenie ciezaru",
            a?.kind != ProgressionAdvisor.Kind.WEIGHT_UP)
    }

    @Test
    fun `bez dokladania ciezaru dlugi zakres doklada serie`() {
        val a = advise(
            listOf(outing(80.0, 16, rir = 1)),
            item = item(to = 16, progress = ProgressMode.NO_WEIGHT)
        )
        assertEquals(ProgressionAdvisor.Kind.SET_UP, a?.kind)
        assertEquals(5, a?.sets)
    }

    @Test
    fun `blokada dokladania nie blokuje zejscia po zastoju`() {
        val zastoj = stoi(reps = 7)
        listOf(ProgressMode.NO_WEIGHT, ProgressMode.NO_REPS).forEach { tryb ->
            val a = advise(zastoj, item = item(progress = tryb))
            assertEquals("tryb $tryb", ProgressionAdvisor.Kind.WEIGHT_DOWN, a?.kind)
        }
    }

    @Test
    fun `bez dokladania powtorzen drobny prog dziala jak zwykle`() {
        val a = advise(
            listOf(outing(80.0, 12, rir = 1)),
            item = item(progress = ProgressMode.NO_REPS)
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(82.0, a?.weightKg!!, 0.01)
    }

    @Test
    fun `bez dokladania powtorzen gruby prog idzie w ciezar, nie w zakres`() {
        // W trybie pelnym ten sam uklad wydluza zakres - patrz testy przepasci.
        // Prog 20,4, bo na 18,6 wychodzi siedem powtorzen i skok idzie od razu.
        val pozycja = item(sets = 3, target = 16.8, progress = ProgressMode.NO_REPS, step = 3.6)

        // Skok o dwadziescia procent wymaga potwierdzenia z drugiej sesji -
        // do tego czasu karta mowi, ze czekamy, zamiast milczec.
        val raz = advise(listOf(outing(16.8, 12, n = 3, rir = 0)), item = pozycja)
        assertEquals("jedna sesja na szczycie to za malo na taki skok",
            ProgressionAdvisor.Kind.HOLD, raz?.kind)

        val dwa = advise(
            List(2) { outing(16.8, 12, n = 3, rir = 0) },
            item = pozycja
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, dwa?.kind)
        assertEquals(20.4, dwa?.weightKg!!, 0.01)
        assertTrue("skok ponad limit przychodzi odznaczony", !dwa.preselected)
    }

    /** Przykład z docs/progresja.md, krok 3 - razem z nim się zmienia. */
    @Test
    fun `przy sile gruby skok przechodzi dopiero po duzym przekroczeniu celu`() {
        fun po(reps: Int, cel: Int = 10) = advise(
            List(2) { outing(40.0, reps, n = 3, rir = 1) },
            item(sets = 3, target = 40.0, to = cel, step = 2.5),
            goal = TrainingGoal.STRENGTH
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, po(14)?.kind)
        assertEquals(42.5, po(14)?.weightKg!!, 0.01)
        assertEquals(ProgressionAdvisor.Kind.REPS_UP, po(10)?.kind)
        assertEquals(12, po(10)?.repsTo)
        assertEquals("od dwunastu nie ma czego wydluzac", null, po(12, cel = 12))
    }

    // ---- Bez skoku --------------------------------------------------------

    private fun bezSkoku(to: Int = 12, tryb: ProgressMode = ProgressMode.ALL) =
        item(sets = 3, target = 16.8, to = to, progress = tryb, step = null)

    @Test
    fun `bez skoku rosna powtorzenia, nie ciezar`() {
        // Dwanascie to granica wtedy, gdy ciezar moze rosnac. Tu nie moze.
        val a = advise(List(2) { outing(16.8, 12, n = 3, rir = 3) }, bezSkoku())
        assertEquals(ProgressionAdvisor.Kind.REPS_UP, a?.kind)
        assertEquals(14, a?.repsTo)
        assertTrue(a!!.reason, a.reason.contains("nie ma ustawionego skoku"))
    }

    @Test
    fun `bez skoku i bez wpisanego ciezaru tez rosna powtorzenia`() {
        val a = advise(List(2) { outing(40.0, 12, n = 3, rir = 1) }, item(sets = 3, target = 0.0, step = null))
        assertEquals(ProgressionAdvisor.Kind.REPS_UP, a?.kind)
        assertEquals(14, a?.repsTo)
    }

    @Test
    fun `bez skoku i przy zakresie do pietnastu dochodzi seria`() {
        val a = advise(listOf(outing(16.8, 15, n = 3, rir = 1)), bezSkoku(to = 15))
        assertEquals(ProgressionAdvisor.Kind.SET_UP, a?.kind)
        assertEquals(4, a?.sets)
        val bezPowtorzen = advise(List(2) { outing(16.8, 12, n = 3, rir = 1) }, bezSkoku(tryb = ProgressMode.NO_REPS))
        assertEquals("ciezar bez skoku, a powtorzen nie wolno", ProgressionAdvisor.Kind.SET_UP, bezPowtorzen?.kind)
    }

    @Test
    fun `bez skoku duzy zapas daje cel powtorzen, a nie obietnice ciezaru`() {
        val a = advise(listOf(outing(16.8, 10, n = 3, rir = 3)), bezSkoku())
        assertEquals(ProgressionAdvisor.Kind.REPS_GOAL, a?.kind)
        assertEquals(11, a?.repsTo)
        assertTrue(a!!.reason, !a.reason.contains("Ciężar pójdzie"))
    }

    @Test
    fun `propozycja sprzed zmiany trybu przestaje pasowac`() {
        fun czeka(rodzaj: ProgressionAdvisor.Kind, tryb: ProgressMode) =
            ProgressionAdvisor.stillFits(
                item(progress = tryb).copy(advice = StoredAdvice(kind = rodzaj.name))
            )
        assertTrue("bez skoku nie ma juz o ile podniesc", !ProgressionAdvisor.stillFits(
            item(step = null).copy(advice = StoredAdvice(kind = ProgressionAdvisor.Kind.WEIGHT_UP.name))
        ))
        assertTrue(!czeka(ProgressionAdvisor.Kind.WEIGHT_UP, ProgressMode.NO_WEIGHT))
        assertTrue(czeka(ProgressionAdvisor.Kind.WEIGHT_UP, ProgressMode.NO_REPS))
        assertTrue(!czeka(ProgressionAdvisor.Kind.REPS_UP, ProgressMode.NO_REPS))
        assertTrue(czeka(ProgressionAdvisor.Kind.REPS_UP, ProgressMode.NO_WEIGHT))
        assertTrue(czeka(ProgressionAdvisor.Kind.WEIGHT_DOWN, ProgressMode.NO_WEIGHT))
        assertTrue(!czeka(ProgressionAdvisor.Kind.WEIGHT_DOWN, ProgressMode.OFF))
        assertTrue("bez propozycji nie ma czego kasowac",
            ProgressionAdvisor.stillFits(item(progress = ProgressMode.OFF)))
    }

    @Test
    fun `kod trybu w bazie nie zmienia znaczenia starych wartosci`() {
        // Kolumna trzymala dotad flage: 0 - proponuj, 1 - wycisz.
        assertEquals(ProgressMode.ALL, ProgressMode.fromCode(0))
        assertEquals(ProgressMode.OFF, ProgressMode.fromCode(1))
        assertEquals(ProgressMode.NO_WEIGHT, ProgressMode.fromCode(2))
        assertEquals(ProgressMode.NO_REPS, ProgressMode.fromCode(3))
        assertEquals("nieznany kod to pelna progresja", ProgressMode.ALL, ProgressMode.fromCode(9))
        assertEquals(ProgressMode.entries.size, ProgressMode.entries.map { it.code }.toSet().size)
    }

    @Test
    fun `mniej serii niz w planie to nie podstawa`() {
        assertNull(advise(listOf(outing(80.0, 12, n = 2, rir = 1))))
    }

    @Test
    fun `szczyt zakresu podnosi ciezar nawet po slabszym dniu`() {
        // Dawniej spadek z 14 na 12 wstrzymywal wszystko. Ale 4 x 12 przy
        // zakresie 8-12 to wyczerpany zakres, niezaleznie od tego, co bylo
        // tydzien temu - tonaz porownujemy tylko ponizej szczytu.
        val a = advise(listOf(outing(80.0, 12, rir = 0), outing(80.0, 14, rir = 0)))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
    }

    @Test
    fun `ciezar ponizej planu nie jest podstawa do podnoszenia`() {
        assertNull(advise(listOf(outing(72.3, 12, rir = 1))))
    }

    // ---- Wiarygodnosc zapasu ----------------------------------------------

    @Test
    fun `zapas bez zmiennosci jest ignorowany`() {
        val same = (1..8).map {
            SetEntry(sessionId = 1, exerciseId = 1, setIndex = it, weightKg = 80.0,
                reps = 10, rir = 0, doneAt = 0)
        }
        assertTrue(ProgressionAdvisor.rirIsUseless(same))

        val mixed = same.mapIndexed { i, s -> s.copy(rir = i % 3) }
        assertTrue(!ProgressionAdvisor.rirIsUseless(mixed))
    }

    @Test
    fun `bez zapasu dzialamy na samych powtorzeniach`() {
        val a = advise(listOf(outing(80.0, 12, rir = null)))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
    }

    // ---- Z prawdziwego treningu A z 29.10.2026 ---------------------------

    @Test
    fun `dwa komplety w tej samej jednostce potwierdzaja podwyzke`() {
        // Prog 4% - za gruby, zeby podniesc po jednym treningu.
        val plan = item(target = 50.0, step = 2.0)
        val b = outing(50.0, 12, rir = 1)
        val c = outing(40.0, 15, rir = 1)
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, advise(listOf(b, b), plan)?.kind)
        // Trening innej jednostki miedzy nimi kasowal potwierdzenie za kazdym
        // razem - historia przychodzi wiec juz bez niego.
        assertEquals(ProgressionAdvisor.Kind.HOLD, advise(listOf(b, c, b), plan)?.kind)
    }

    /**
     * Dwadziescia powtorzen przy zakresie 8-12 to nie przypadek graniczny.
     *
     * Regula 2-for-2 Petersona kaze poczekac na potwierdzenie z drugiej sesji,
     * zanim podniesiemy ciezar - ale ona mowi o dobiciu GORY zakresu, czyli
     * o sytuacji na styk. Przy przekroczeniu o polowe nie ma czego
     * potwierdzac i czekanie wyglada jak brak reakcji.
     */
    @Test
    fun `duze przekroczenie zakresu nie czeka na potwierdzenie`() {
        // Przysiad: plan 81,4 kg, 4 x 8-12. Zrobione 20, 18, 18, 18 przy
        // zapasie 2, 2, 1, 0. Skok 3,2 kg to 3,9% - powyzej progu 3%,
        // wiec stara regula kazala czekac.
        val teraz = ProgressionAdvisor.Outing(
            listOf(20 to 2, 18 to 2, 18 to 1, 18 to 0).mapIndexed { i, (reps, rir) ->
                SetEntry(
                    sessionId = 53, exerciseId = 1, setIndex = i,
                    weightKg = 81.4, reps = reps, rir = rir, doneAt = 0
                )
            }
        )
        // Poprzedni raz: ten sam ciezar, ale bez dobicia gory zakresu -
        // czyli dokladnie to, czego stara regula wymagala, a czego nie bylo.
        val poprzednio = outing(81.4, 10)

        val a = ProgressionAdvisor.advise(
            item(target = 81.4, step = 3.2), listOf(teraz, poprzednio),
            TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertNotNull("przy 20 powtorzeniach na 12 musi byc propozycja", a)
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a!!.kind)
        assertTrue("ciezar ma isc w gore", a.weightKg!! > 81.4)
    }

    /**
     * Trening ciezszy niz plan: plan ma za tym nadazyc.
     *
     * OHP z tamtego treningu: plan 36,8 kg, a zrobione 39,1 kg po 12, 9 i 8
     * powtorzen - czyli w zakresie. Dotad nie dzialo sie nic, bo gora zakresu
     * nie zostala dobita, i plan zostawal na 36,8 w nieskonczonosc.
     */
    @Test
    fun `ciezszy trening niz plan podciaga plan`() {
        val teraz = ProgressionAdvisor.Outing(
            listOf(12, 9, 8).mapIndexed { i, reps ->
                SetEntry(
                    sessionId = 53, exerciseId = 4, setIndex = i,
                    weightKg = 39.1, reps = reps, rir = 0, doneAt = 0
                )
            }
        )
        val a = ProgressionAdvisor.advise(
            item(sets = 3, target = 36.8), listOf(teraz),
            TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertNotNull("trenowanie ciezej niz plan musi cos dac", a)
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a!!.kind)
        assertEquals("plan ma dogonic to, co faktycznie robisz",
            39.1, a.weightKg!!, 0.01)
    }

    @Test
    fun `ciezszy trening ze srednia ponizej szesciu nie podciaga planu`() {
        // 17 powtorzen w trzech seriach to srednio ponizej szesciu - ciezar
        // jest za duzy, zeby budowac na nim powtorzenia.
        val teraz = ProgressionAdvisor.Outing(
            listOf(7, 5, 5).mapIndexed { i, reps ->
                SetEntry(
                    sessionId = 53, exerciseId = 2, setIndex = i,
                    weightKg = 80.0, reps = reps, rir = 0, doneAt = 0
                )
            }
        )
        val a = ProgressionAdvisor.advise(
            item(sets = 3, target = 72.3), listOf(teraz),
            TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertTrue("ponizej progu startu nie podciagamy",
            a?.kind != ProgressionAdvisor.Kind.WEIGHT_UP)
    }

    // ---- Z prawdziwego treningu B z 14.12.2026 (SPEC-004) ----------------

    private fun skos(vararg reps: Int) = advise(
        listOf(sets(30.0, *reps)), item = item(target = 26.8, step = 1.8), phase = Phase.BULK
    )

    @Test
    fun `skos 11-9-8-7 na 30 kg podciaga plan`() {
        // 35 powtorzen na 30 kg, a karta milczala o ciezarze, bo ostatnia
        // seria wyszla siedem.
        val a = skos(11, 9, 8, 7)
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(30.0, a?.weightKg!!, 0.001)
    }

    @Test
    fun `srednio szesc powtorzen podciaga plan`() {
        listOf(intArrayOf(9, 8, 7, 7), intArrayOf(9, 8, 7, 5), intArrayOf(6, 6, 6, 6)).forEach {
            val a = skos(*it)
            assertEquals(it.joinToString("/"), ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
            assertEquals(30.0, a?.weightKg!!, 0.001)
        }
    }

    @Test
    fun `suma ponizej progu startu nie podciaga planu`() {
        assertEquals(ProgressionAdvisor.Kind.REPS_GOAL, skos(7, 6, 5, 5)?.kind)
    }

    @Test
    fun `niepelny komplet na ciezszym nie podciaga planu`() {
        // Dwie proby na 30 kg i dwie serie na 26,8 to jeszcze nie trenowanie na 30.
        val a = advise(
            listOf(ProgressionAdvisor.Outing(sets(30.0, 8, 8).sets + sets(26.8, 8, 8).sets)),
            item = item(target = 26.8, step = 1.8), phase = Phase.BULK
        )
        assertTrue("$a", a?.kind != ProgressionAdvisor.Kind.WEIGHT_UP)
    }

    @Test
    fun `cel powtorzen niesie ciezar z treningu`() {
        // Cel policzony z serii na 30 kg stal na karcie „przy 26,8 kg".
        val a = skos(7, 6, 5, 5)
        assertEquals(8, a?.repsTo)
        assertEquals(30.0, a?.weightKg!!, 0.001)
        assertEquals(
            "30 kg wejdzie do planu, gdy w 4 seriach zrobisz razem co najmniej 24 powtórzenia.",
            a.reason
        )
    }

    @Test
    fun `bez dokladania ciezaru cel nie obiecuje zmiany planu`() {
        val a = advise(
            listOf(sets(30.0, 7, 6, 5, 5)),
            item = item(target = 26.8, progress = ProgressMode.NO_WEIGHT)
        )
        assertEquals(ProgressionAdvisor.Kind.REPS_GOAL, a?.kind)
        assertTrue(a!!.reason, !a.reason.contains("wejdzie do planu"))
    }

    // ---- Z prawdziwego treningu C z 21.11.2026 ---------------------------

    private fun wyciag(weight: Double, vararg reps: Int) = ProgressionAdvisor.Outing(
        reps.mapIndexed { i, r ->
            SetEntry(sessionId = 68, exerciseId = 18, setIndex = i,
                weightKg = weight, reps = r, rir = 1, doneAt = 0)
        }
    )

    private fun pozycjaC(from: Int, to: Int) = PlanItem(
        id = 18, planId = 3, exerciseId = 18, position = 4,
        targetKg = 40.0, sets = 3, repsFrom = from, repsTo = to, restSec = 120,
        equipment = Equipment.CABLE, stepKg = 2.5
    )

    @Test
    fun `prostowanie 18-13-11 przy zakresie do 12 podnosi ciezar`() {
        // Najslabsza seria 11 trzymala ten ciezar w miejscu, choc suma to 42
        // powtorzenia na 36 z pelnego zakresu.
        val a = ProgressionAdvisor.advise(
            pozycjaC(8, 12), listOf(wyciag(40.0, 18, 13, 11), wyciag(40.0, 16, 15, 12)),
            TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertTrue(a!!.weightKg!! > 40.0)
    }

    @Test
    fun `wyciag dostaje ciezar o skok wyzszy, nie z procentu`() {
        // Bylo 36 kg na uginanie i 42 kg na prostowanie - liczby, ktorych na
        // stosie co 2,5 kg nie ma.
        fun propozycja(kg: Double, skok: Double, vararg powt: Int) = ProgressionAdvisor.advise(
            pozycjaC(8, 12).copy(targetKg = kg, stepKg = skok), List(2) { wyciag(kg, *powt) },
            TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertEquals(37.5, propozycja(35.0, 2.5, 15, 12, 12)?.weightKg!!, 0.001)
        assertEquals(42.5, propozycja(40.0, 2.5, 18, 13, 11)?.weightKg!!, 0.001)
        // I pelna liczba w powodzie, nie „36,2", bo takiego ciezaru nikt nie ustawi.
        assertEquals(36.15, propozycja(35.0, 1.15, 12, 12, 12)?.weightKg!!, 0.001)
    }

    // ---- Z prawdziwego treningu B z 28.11.2026 ---------------------------

    @Test
    fun `seria ponad plan nie dobija zakresu`() {
        // 13/12/10/8 przy planie 3 x 8-12: suma czterech serii to 43 na 36,
        // ale z trzech serii planu tylko 35.
        val serie = wyciag(30.0, 13, 12, 10, 8).topSets
        assertTrue(!ProgressionAdvisor.rangeDone(serie, 12, plannedSets = 3))
        assertTrue(ProgressionAdvisor.rangeDone(wyciag(30.0, 12, 12, 12, 6).topSets, 12, 3))
    }

    @Test
    fun `prostowanie na 30 kg przy planie 27,5 podciaga plan, nie mowi o skoku`() {
        // Karta mowila "duzy skok 30 → 32,5 kg - rosna powtorzenia" i zostawiala
        // w planie 27,5. Na 30 kg poszlo w zakresie, wiec plan ma stanac na 30.
        val a = ProgressionAdvisor.advise(
            pozycjaC(8, 12).copy(targetKg = 27.5), listOf(wyciag(30.0, 13, 12, 10, 8)),
            TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(30.0, a?.weightKg!!, 0.001)
    }

    @Test
    fun `przepasc przy ciezarze ponad planem najpierw podciaga plan`() {
        // 3 x 12 na 16,8 kg przy planie 15: na 20,4 wychodza cztery powtorzenia,
        // wiec skok za duzy - ale zakresu nie wydluzamy na ciezarze, ktorego
        // w planie nie ma.
        val a = advise(
            listOf(outing(16.8, 12, n = 3, rir = 0)),
            item = item(sets = 3, target = 15.0, step = 3.6)
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(16.8, a?.weightKg!!, 0.001)
        assertNull("zakres rusza dopiero przy nastepnym treningu", a.repsTo)
    }

    @Test
    fun `prostowanie 18-13-11 przy zakresie do 15 mowi o spadku tonazu`() {
        // Poprzednio 16/15/12, czyli 43 powtorzenia na 40 kg - teraz 42.
        val a = ProgressionAdvisor.advise(
            // Skok 2 kg to rowne 5%, czyli jeszcze nie przepasc, przy ktorej
            // ciezar sprawdza sie juz od dwunastu powtorzen.
            pozycjaC(10, 15).copy(stepKg = 2.0), listOf(wyciag(40.0, 18, 13, 11), wyciag(40.0, 16, 15, 12)),
            TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertEquals(ProgressionAdvisor.Kind.HOLD, a?.kind)
        assertTrue(a!!.reason, a.reason.contains("o 2% mniej"))
    }
}
