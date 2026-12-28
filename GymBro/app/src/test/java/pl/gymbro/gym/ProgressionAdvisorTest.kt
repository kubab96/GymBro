package pl.gymbro.gym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.gymbro.data.Equipment
import pl.gymbro.data.GearItem
import pl.gymbro.data.Inventory
import pl.gymbro.data.Phase
import pl.gymbro.data.PlanItem
import pl.gymbro.data.Plate
import pl.gymbro.data.ProgressMode
import pl.gymbro.data.StoredAdvice
import pl.gymbro.data.SetEntry
import pl.gymbro.data.TrainingGoal
import pl.gymbro.data.WeightRange

/**
 * Przypadki wprost z `docs/progresja.md`, rozdział 5.
 *
 * Drabinka sztangi odtworzona z prawdziwego sprzętu: gryf 10 kg, talerze
 * 10x4, 5x8, 3.4x4, 1.15x4 - te same liczby, na których liczony był dokument.
 */
class ProgressionAdvisorTest {

    private val barbell = listOf(
        68.2, 70.0, 71.4, 72.3, 73.6, 74.6, 75.9, 76.8, 78.2, 79.1,
        80.0, 81.4, 82.3, 83.6, 84.6, 85.9, 86.8, 88.2, 89.1, 90.0
    )

    /** Te same talerze co w [barbell] - z nich liczy się zejście z ciężaru. */
    private val talerze = Inventory(
        barKg = 10.0,
        plates = listOf(
            Plate(kg = 10.0, count = 4), Plate(kg = 5.0, count = 8),
            Plate(kg = 3.4, count = 4), Plate(kg = 1.15, count = 4)
        )
    )

    private fun item(
        sets: Int = 4,
        target: Double = 80.0,
        from: Int = 8,
        to: Int = 12,
        goal: TrainingGoal? = null,
        progress: ProgressMode = ProgressMode.ALL
    ) = PlanItem(
        id = 1, planId = 1, exerciseId = 1, position = 0,
        targetKg = target, sets = sets, repsFrom = from, repsTo = to, restSec = 180,
        equipment = Equipment.BARBELL, goal = goal, progress = progress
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
        ladder: List<Double> = barbell,
        goal: TrainingGoal = TrainingGoal.MIXED,
        phase: Phase = Phase.MAINTAIN
    ) = ProgressionAdvisor.advise(item, history, ladder, talerze, goal, phase)

    // ---- Szczyt zakresu ---------------------------------------------------

    @Test
    fun `propozycja nie niesie ogona zmiennoprzecinkowego`() {
        // Suma talerzy to 81.39999999999999. Na ekranie tego nie widac, bo
        // formatowanie tnie do jednego miejsca - ale w bazie ogon zostawal
        // i wracal przy kazdym kolejnym porownaniu ciezaru.
        // Drabinka liczona tak jak liczy ja kalkulator talerzy: gryf plus
        // dwa razy suma strony. Literal 71.4 nie ma ogona, suma 20+5+3.4+1.15
        // juz tak - i wlasnie taka wartosc trafiala do bazy.
        val zOgonem = 10.0 + 2 * (20.0 + 5.0 + 3.4 + 1.15 + 1.15)
        val drabinka = listOf(70.0, zOgonem, 72.3)
        val w = ProgressionAdvisor.advise(
            item(target = 70.0), listOf(outing(70.0, 12, rir = 1)),
            drabinka, talerze, TrainingGoal.MIXED, Phase.MAINTAIN
        )?.weightKg!!
        assertEquals("propozycja ma byc zaokraglona", w, Math.round(w * 100.0) / 100.0, 0.0)
    }

    @Test
    fun `szczyt zakresu z zapasem podnosi ciezar`() {
        val a = advise(listOf(outing(80.0, 12, rir = 1)))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(81.4, a?.weightKg!!, 0.01)
        assertTrue(a.preselected)
    }

    @Test
    fun `zapas zero nie blokuje, tylko zmniejsza skok`() {
        val zero = advise(listOf(outing(80.0, 12, rir = 0)))
        val dwa = advise(listOf(outing(80.0, 12, rir = 2)))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, zero?.kind)
        assertEquals(81.4, zero?.weightKg!!, 0.01)
        assertTrue("wiekszy zapas to wiekszy skok", dwa?.weightKg!! > zero.weightKg!!)
    }

    @Test
    fun `duzy zapas podnosi mocniej mimo niewyrobionego zakresu`() {
        val a = advise(listOf(outing(80.0, 10, rir = 3)))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertTrue(a?.weightKg!! > 82.0)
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

    // ---- Duze przekroczenie zakresu ---------------------------------------

    @Test
    fun `cztery razy dwadziescia to nie dwa progi`() {
        val a = advise(listOf(outing(80.0, 20, rir = 0)))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        // Rownowaznosc daje okolo 95 kg. Limit dziesieciu procent to 88.0,
        // a najwyzszy prog mieszczacy sie pod nim to 86.8 - limit jest limitem,
        // wiec nie przeskakujemy go zaokragleniem do najblizszego progu.
        assertEquals(86.8, a?.weightKg!!, 0.01)
    }

    @Test
    fun `przekroczenie rosnie, skok rosnie`() {
        val malo = advise(listOf(outing(80.0, 12, rir = 0)))?.weightKg!!
        val srednio = advise(listOf(outing(80.0, 15, rir = 0)))?.weightKg!!
        val duzo = advise(listOf(outing(80.0, 20, rir = 0)))?.weightKg!!
        assertTrue("$malo < $srednio", malo < srednio)
        assertTrue("$srednio <= $duzo", srednio <= duzo)
    }

    @Test
    fun `nigdy wiecej niz dziesiec procent naraz`() {
        val a = advise(listOf(outing(80.0, 30, rir = 0)))
        assertTrue(a?.weightKg!! <= 88.0)
    }

    // ---- Gruby prog ciezaru -----------------------------------------------

    @Test
    fun `gruby prog, ktory tonaz udzwignie, idzie w ciezar`() {
        // 15/12/12 na 16,8 kg: z rownowaznosci osiem powtorzen na 18,6 kg,
        // czyli w zakresie. Dotad skok ponad piec procent zawsze przegrywal
        // z wydluzaniem zakresu.
        val para = listOf(16.8, 18.6, 20.4)
        val teraz = ProgressionAdvisor.Outing(
            listOf(15, 12, 12).mapIndexed { i, r ->
                SetEntry(sessionId = 1, exerciseId = 1, setIndex = i,
                    weightKg = 16.8, reps = r, rir = 1, doneAt = 0)
            }
        )
        val a = advise(listOf(teraz), item = item(sets = 3, target = 16.8), ladder = para)
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(18.6, a?.weightKg!!, 0.01)
        assertTrue(a.preselected)
    }

    @Test
    fun `przepasc nie do przeskoczenia wydluza zakres ponad dwanascie`() {
        // Rowne 3 x 12 na granicy (zapas 0): na 20,4 kg wychodza cztery
        // powtorzenia, a zaczac wolno od szesciu. Dotad od razu szla seria,
        // a powtorzenia - jedyne, co przybliza do skoku - nie rosly wcale.
        val para = listOf(16.8, 20.4)
        val a = advise(
            listOf(outing(16.8, 12, n = 3, rir = 0)),
            item = item(sets = 3, target = 16.8),
            ladder = para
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
            item = item(sets = 3, target = 16.8),
            ladder = listOf(16.8, 18.6, 20.4)
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(18.6, a?.weightKg!!, 0.01)
    }

    @Test
    fun `przepasc 10 na 18 kg tez idzie powtorzeniami`() {
        val a = advise(
            listOf(outing(10.0, 12, n = 3, rir = 1)),
            item = item(sets = 3, target = 10.0),
            ladder = listOf(10.0, 18.0)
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
            item = item(sets = 3, target = 10.0, to = 15),
            ladder = listOf(10.0, 18.0)
        )
        assertEquals(ProgressionAdvisor.Kind.SET_UP, a?.kind)
        assertEquals(4, a?.sets)
    }

    @Test
    fun `most przez przepasc konczy sie skokiem i powrotem zakresu`() {
        // Zakres wydluzony na czas przepasci do 8-14. Przy 3 x 13 jest juz
        // osiem powtorzen na 18,6 kg - skok, choc 14 nie zostalo dobite.
        val para = listOf(16.8, 18.6, 20.4)
        val pozycja = item(sets = 3, target = 16.8, to = 14)
        val a = advise(listOf(outing(16.8, 13, n = 3, rir = 1)), item = pozycja, ladder = para)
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
            item = item(sets = 3, target = 16.8, from = 15, to = 20),
            ladder = listOf(16.8, 18.6, 20.4)
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertNull(a?.repsTo)
    }

    @Test
    fun `dla sily nie dokladamy serii`() {
        val para = listOf(16.8, 18.6, 20.4)
        val a = advise(
            listOf(outing(16.8, 12, n = 3, rir = 1)),
            item = item(sets = 3, target = 16.8),
            ladder = para,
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
            ProgressionAdvisor.advise(item(), historia, barbell, talerze, TrainingGoal.MIXED, Phase.BULK)?.kind)
        assertEquals("zapas bez zmiennosci nic nie mowi", ProgressionAdvisor.Kind.SET_UP,
            ProgressionAdvisor.advise(item(), historia, barbell, talerze, TrainingGoal.MIXED, Phase.BULK, rirUseless = true)?.kind)
    }

    @Test
    fun `zastoj ponizej dolu zakresu schodzi z ciezaru w kazdej fazie`() {
        listOf(Phase.BULK, Phase.MAINTAIN, Phase.CUT).forEach { faza ->
            val a = advise(stoi(reps = 7), phase = faza)
            assertEquals("faza $faza", ProgressionAdvisor.Kind.WEIGHT_DOWN, a?.kind)
            // 90% z 80 to 72, ale z tych talerzy złożysz 72,3 - gołe 72 stawało
            // w planie jako ciężar, którego nie ma na gryfie.
            assertEquals(72.3, a?.weightKg!!, 0.001)
            assertTrue("zejscie ma byc odznaczone", !a.preselected)
        }
    }

    @Test
    fun `zejscie na wyciagu trafia w plyte`() {
        fun zejscie(kg: Double, g: GearItem) = ProgressionAdvisor.advise(
            item(target = kg).copy(equipment = Equipment.CABLE, gear = g),
            (42 downTo 0 step 7).map { dnia(it, kg, 7) }.sortedByDescending { it.at },
            GearWeights.handy(kg, g, talerze, 20), talerze, TrainingGoal.MIXED, Phase.BULK
        )
        val stos = GearItem.of(Equipment.CABLE)
        // Bylo 31,5 - dziewiecdziesiat procent z 35, czyli miedzy plytami.
        assertEquals(32.5, zejscie(35.0, stos)?.weightKg!!, 0.001)
        assertEquals(32.5, zejscie(36.15, stos.copy(smallKg = 1.15))?.weightKg!!, 0.001)
        assertEquals(90.0, zejscie(100.0, stos)?.weightKg!!, 0.001)
        // Na najlzejszej plycie nie ma z czego zejsc, ale cisza tez nie zostaje.
        val dol = zejscie(5.0, stos.copy(ranges = listOf(WeightRange(5.0, 80.0, 5.0))))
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
        val a = ProgressionAdvisor.advise(item(), stoi(), barbell, talerze, TrainingGoal.MIXED, Phase.BULK, weightFlat = true)
        assertEquals(ProgressionAdvisor.Kind.HOLD, a?.kind)
        assertTrue(a!!.reason, a.reason.contains("250 kcal"))
        val utrzymanie = ProgressionAdvisor.advise(item(), stoi(), barbell, talerze, TrainingGoal.MIXED, Phase.MAINTAIN, weightFlat = true)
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
        // Prog jest drobny (80 -> 81,4), wiec zwykle poszedlby ciezar.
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
        assertEquals(81.4, a?.weightKg!!, 0.01)
    }

    @Test
    fun `bez dokladania powtorzen gruby prog idzie w ciezar, nie w zakres`() {
        // W trybie pelnym ten sam uklad wydluza zakres - patrz testy przepasci.
        // Prog 20,4, bo na 18,6 wychodzi siedem powtorzen i skok idzie od razu.
        val para = listOf(16.8, 20.4)
        val pozycja = item(sets = 3, target = 16.8, progress = ProgressMode.NO_REPS)

        // Skok o dwadziescia procent wymaga potwierdzenia z drugiej sesji -
        // do tego czasu karta mowi, ze czekamy, zamiast milczec.
        val raz = advise(listOf(outing(16.8, 12, n = 3, rir = 0)), item = pozycja, ladder = para)
        assertEquals("jedna sesja na szczycie to za malo na taki skok",
            ProgressionAdvisor.Kind.HOLD, raz?.kind)

        val dwa = advise(
            List(2) { outing(16.8, 12, n = 3, rir = 0) },
            item = pozycja, ladder = para
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, dwa?.kind)
        assertEquals(20.4, dwa?.weightKg!!, 0.01)
        assertTrue("skok ponad limit przychodzi odznaczony", !dwa.preselected)
    }

    @Test
    fun `bez dokladania powtorzen i bez wyzszego progu dochodzi seria`() {
        val sufit = listOf(15.0, 16.8)
        val a = advise(
            List(2) { outing(16.8, 12, n = 3, rir = 1) },
            item = item(sets = 3, target = 16.8, progress = ProgressMode.NO_REPS),
            ladder = sufit
        )
        assertEquals("nie ma ciezaru do dolozenia, a powtorzen nie wolno",
            ProgressionAdvisor.Kind.SET_UP, a?.kind)
    }

    // ---- Talerze wyczerpane -----------------------------------------------

    private val sufit = listOf(15.0, 16.8)

    @Test
    fun `koniec talerzy na szczycie zakresu wydluza zakres ponad dwanascie`() {
        // Dwanascie to granica wtedy, gdy ciezar moze rosnac. Tu nie moze.
        val a = advise(
            listOf(outing(16.8, 12, n = 3, rir = 1)),
            item = item(sets = 3, target = 16.8), ladder = sufit
        )
        assertEquals(ProgressionAdvisor.Kind.REPS_UP, a?.kind)
        assertEquals(14, a?.repsTo)
        assertTrue(a!!.preselected)
    }

    @Test
    fun `koniec talerzy i zakres do pietnastu doklada serie`() {
        val a = advise(
            listOf(outing(16.8, 15, n = 3, rir = 1)),
            item = item(sets = 3, target = 16.8, to = 15), ladder = sufit
        )
        assertEquals(ProgressionAdvisor.Kind.SET_UP, a?.kind)
        assertEquals(4, a?.sets)
    }

    @Test
    fun `koniec talerzy w srodku zakresu daje cel powtorzen`() {
        // Zapas 3+ zwykle podbija ciezar - ale nie ma czego dolozyc.
        val a = advise(
            listOf(outing(16.8, 10, n = 3, rir = 3)),
            item = item(sets = 3, target = 16.8), ladder = sufit
        )
        assertEquals(ProgressionAdvisor.Kind.REPS_GOAL, a?.kind)
        assertEquals(11, a?.repsTo)
    }

    @Test
    fun `propozycja sprzed zmiany trybu przestaje pasowac`() {
        fun czeka(rodzaj: ProgressionAdvisor.Kind, tryb: ProgressMode) =
            ProgressionAdvisor.stillFits(
                item(progress = tryb).copy(advice = StoredAdvice(kind = rodzaj.name))
            )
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

    // ---- Ciezar dowolny ---------------------------------------------------

    @Test
    fun `bez drabinki ciezar rosnie plynnie`() {
        val a = advise(listOf(outing(40.0, 12, rir = 1)), ladder = emptyList(),
            item = item(target = 40.0))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertTrue(a?.weightKg!! > 40.0)
        assertTrue("limit pieciu procent", a.weightKg!! <= 42.1)
    }
    // ---- Drabinka, jaka naprawde dostaje doradca -------------------------

    /**
     * Powyzsze testy karmia doradce **wszystkimi** osiagalnymi progami, zeby
     * sprawdzic same reguly przycinania. Aplikacja podaje mu wezszy zestaw:
     * tylko progi, ktore da sie zlozyc bez rozkladania sztangi. Ten test
     * przechodzi cala droge - kalkulator talerzy, potem doradca - i pilnuje,
     * zeby na wyjsciu nie bylo ciezaru wymagajacego przelozenia kompletu.
     */
    @Test
    fun `propozycja trzyma sie progow, ktore da sie zlozyc miedzy seriami`() {
        val sprzet = Inventory(
            barKg = 10.0,
            plates = listOf(
                Plate(kg = 10.0, count = 4),
                Plate(kg = 5.0, count = 8),
                Plate(kg = 3.4, count = 4),
                Plate(kg = 1.15, count = 4)
            )
        )
        val wygodne = PlateCalculator
            .handyLadder(80.0, LoadMode.BARBELL, sprzet)
            .map { it.totalKg }

        val a = advise(listOf(outing(80.0, 12, rir = 1)), ladder = wygodne)
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        // Nie 81,4 kg (zdjecie piatki i trzy inne krazki), a 82,3 kg:
        // jeden najmniejszy talerz dolozony z kazdej strony.
        assertEquals(82.3, a?.weightKg!!, 0.01)
    }
    // ---- Z prawdziwego treningu A z 29.10.2026 ---------------------------

    @Test
    fun `dwa komplety w tej samej jednostce potwierdzaja podwyzke`() {
        // Prog 4% - za gruby, zeby podniesc po jednym treningu.
        val drabinka = listOf(50.0, 52.0, 54.0)
        val plan = item(target = 50.0)
        val b = outing(50.0, 12, rir = 1)
        val c = outing(40.0, 15, rir = 1)
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, advise(listOf(b, b), plan, drabinka)?.kind)
        // Trening innej jednostki miedzy nimi kasowal potwierdzenie za kazdym
        // razem - historia przychodzi wiec juz bez niego.
        assertEquals(ProgressionAdvisor.Kind.HOLD, advise(listOf(b, c, b), plan, drabinka)?.kind)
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
        // zapasie 2, 2, 1, 0. Nastepny wygodny prog to 84,6 kg, czyli 3,9% -
        // powyzej progu 3%, wiec stara regula kazala czekac.
        val sprzet = Inventory(
            barKg = 10.0,
            plates = listOf(
                Plate(kg = 10.0, count = 4),
                Plate(kg = 5.0, count = 8),
                Plate(kg = 3.4, count = 4),
                Plate(kg = 1.15, count = 4)
            )
        )
        val drabinka = PlateCalculator
            .handyLadder(81.4, LoadMode.BARBELL, sprzet)
            .map { it.totalKg }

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
            item(target = 81.4), listOf(teraz, poprzednio), drabinka,
            talerze, TrainingGoal.HYPERTROPHY, Phase.BULK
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
            item(sets = 3, target = 36.8), listOf(teraz), barbell,
            talerze, TrainingGoal.HYPERTROPHY, Phase.BULK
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
            item(sets = 3, target = 72.3), listOf(teraz), barbell,
            talerze, TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertTrue("ponizej progu startu nie podciagamy",
            a?.kind != ProgressionAdvisor.Kind.WEIGHT_UP)
    }

    // ---- Z prawdziwego treningu B z 14.12.2026 (SPEC-004) ----------------

    private val hantle = listOf(25.0, 26.8, 30.0, 31.8)

    private fun skos(vararg reps: Int) = advise(
        listOf(sets(30.0, *reps)), item = item(target = 26.8), ladder = hantle, phase = Phase.BULK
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
            item = item(target = 26.8), ladder = hantle, phase = Phase.BULK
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
            item = item(target = 26.8, progress = ProgressMode.NO_WEIGHT), ladder = hantle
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
        equipment = Equipment.CABLE
    )

    @Test
    fun `prostowanie 18-13-11 przy zakresie do 12 podnosi ciezar`() {
        // Najslabsza seria 11 trzymala ten ciezar w miejscu, choc suma to 42
        // powtorzenia na 36 z pelnego zakresu.
        val a = ProgressionAdvisor.advise(
            pozycjaC(8, 12), listOf(wyciag(40.0, 18, 13, 11), wyciag(40.0, 16, 15, 12)),
            emptyList(), talerze, TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertTrue(a!!.weightKg!! > 40.0)
    }

    @Test
    fun `wyciag dostaje ciezar ze stosu, nie z procentu`() {
        // 36 kg na uginanie i 42 kg na prostowanie - liczby, ktorych na stosie
        // co 2,5 kg nie ma. Drabinka ta sama, po ktorej chodzi zegarek.
        val stos35 = StepLadder.rungs(35.0, null, 20)
        val uginanie = ProgressionAdvisor.advise(
            pozycjaC(8, 12).copy(targetKg = 35.0),
            listOf(wyciag(35.0, 15, 12, 12)), stos35,
            talerze, TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, uginanie?.kind)
        assertEquals(37.5, uginanie?.weightKg!!, 0.001)

        val stos40 = StepLadder.rungs(40.0, null, 20)
        val prostowanie = ProgressionAdvisor.advise(
            pozycjaC(8, 12), listOf(wyciag(40.0, 18, 13, 11)), stos40,
            talerze, TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, prostowanie?.kind)
        assertEquals(42.5, prostowanie?.weightKg!!, 0.001)
    }

    @Test
    fun `propozycja na wyciagu z talerzykiem`() {
        // 35 → 36,15 to trzy procent zamiast siedmiu - i pełna liczba
        // w powodzie, nie „36,2", bo takiego ciężaru nikt nie ustawi.
        val inv = Inventory(10.0, emptyList())
        val gear = GearItem.of(Equipment.CABLE)
        fun propozycja(g: GearItem) = ProgressionAdvisor.advise(
            pozycjaC(8, 12).copy(targetKg = 35.0, gear = g),
            listOf(wyciag(35.0, 12, 12, 12), wyciag(35.0, 12, 12, 12)),
            GearWeights.handy(35.0, g, inv, 20), talerze, TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        val z = propozycja(gear.copy(smallKg = 1.15))
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, z?.kind)
        assertEquals(36.15, z?.weightKg!!, 0.001)
        assertEquals(37.5, propozycja(gear)?.weightKg!!, 0.001)
    }

    @Test
    fun `na koncu stosu powod mowi o sprzecie, nie o talerzach`() {
        val g = GearItem.of(Equipment.CABLE).copy(ranges = listOf(WeightRange(5.0, 40.0, 5.0)))
        val a = ProgressionAdvisor.advise(
            pozycjaC(8, 12).copy(gear = g), listOf(wyciag(40.0, 12, 12, 12), wyciag(40.0, 12, 12, 12)),
            GearWeights.handy(40.0, g, Inventory(10.0, emptyList()), 20), talerze, TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertEquals(ProgressionAdvisor.Kind.REPS_UP, a?.kind)
        assertTrue(a!!.reason, a.reason.contains("na tym sprzęcie") && !a.reason.contains("talerz"))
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
        val stos = StepLadder.rungs(27.5, null, 20)
        val a = ProgressionAdvisor.advise(
            pozycjaC(8, 12).copy(targetKg = 27.5), listOf(wyciag(30.0, 13, 12, 10, 8)), stos,
            talerze, TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(30.0, a?.weightKg!!, 0.001)
    }

    @Test
    fun `przepasc przy ciezarze ponad planem najpierw podciaga plan`() {
        // 3 x 12 na 16,8 kg przy planie 15: na 20,4 wychodza cztery powtorzenia,
        // wiec skok za duzy - ale zakresu nie wydluzamy na ciezarze, ktorego
        // w planie nie ma.
        val para = listOf(15.0, 16.8, 20.4)
        val a = advise(
            listOf(outing(16.8, 12, n = 3, rir = 0)),
            item = item(sets = 3, target = 15.0),
            ladder = para
        )
        assertEquals(ProgressionAdvisor.Kind.WEIGHT_UP, a?.kind)
        assertEquals(16.8, a?.weightKg!!, 0.001)
        assertNull("zakres rusza dopiero przy nastepnym treningu", a.repsTo)
    }

    @Test
    fun `prostowanie 18-13-11 przy zakresie do 15 mowi o spadku tonazu`() {
        // Poprzednio 16/15/12, czyli 43 powtorzenia na 40 kg - teraz 42.
        val a = ProgressionAdvisor.advise(
            pozycjaC(10, 15), listOf(wyciag(40.0, 18, 13, 11), wyciag(40.0, 16, 15, 12)),
            emptyList(), talerze, TrainingGoal.HYPERTROPHY, Phase.BULK
        )
        assertEquals(ProgressionAdvisor.Kind.HOLD, a?.kind)
        assertTrue(a!!.reason, a.reason.contains("o 2% mniej"))
    }
}
