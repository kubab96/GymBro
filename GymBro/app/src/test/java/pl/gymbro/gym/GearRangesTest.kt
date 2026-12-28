package pl.gymbro.gym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import pl.gymbro.data.Equipment
import pl.gymbro.data.Gear
import pl.gymbro.data.GearItem
import pl.gymbro.data.GearLoad
import pl.gymbro.data.Inventory
import pl.gymbro.data.Plate
import pl.gymbro.data.WeightRange

/** Wpisywanie ciężarów pozycji sprzętu - `.ai/specs/SPEC-010`. */
class GearRangesTest {

    private val wyciag = GearItem.of(Equipment.CABLE)
    private val suwnica = GearItem.of(Equipment.MACHINE).copy(name = "Suwnica", kind = Gear.LEG_PRESS)
    private val inv = Inventory(10.0, listOf(Plate(1, 10.0, 4), Plate(2, 1.15, 4)))

    private fun zakresy(vararg z: RangeText) = GearForm(StepChoice.CUSTOM, z.toList())

    @Test
    fun `nachodzace zakresy odrzucone`() {
        assertEquals(
            "Zakresy nachodzą na siebie",
            zakresy(RangeText("5", "40", "5"), RangeText("30", "60", "10")).problem(wyciag)
        )
        // Kolejność wpisywania nie ma znaczenia.
        assertEquals(
            "Zakresy nachodzą na siebie",
            zakresy(RangeText("30", "60", "10"), RangeText("5", "40", "5")).problem(wyciag)
        )
        // Styk to nie nakładanie: 40 kończy jeden zakres i zaczyna drugi.
        assertNull(zakresy(RangeText("5", "40", "5"), RangeText("40", "100", "10")).problem(wyciag))
    }

    @Test
    fun `zakres bez sensu mowi, co poprawic`() {
        assertEquals("„Do” musi być większe niż „od”", zakresy(RangeText("40", "5", "5")).problem(wyciag))
        assertEquals("Podaj, co ile kilogramów zmienia się ciężar", zakresy(RangeText("5", "40", "0")).problem(wyciag))
        assertEquals("Podaj, od ilu kilogramów zaczyna się zakres", zakresy(RangeText("", "40", "5")).problem(wyciag))
        assertEquals("Popraw, do ilu kilogramów sięga zakres", zakresy(RangeText("5", "abc", "5")).problem(wyciag))
        assertEquals(
            "Tylko ostatni zakres może nie mieć górnej granicy",
            zakresy(RangeText("5", "", "5"), RangeText("40", "60", "10")).problem(wyciag)
        )
        assertEquals("Za dużo ciężarów - wpisz większy krok", zakresy(RangeText("1", "", "0,1")).problem(wyciag))
    }

    @Test
    fun `wpisane zakresy ida w plus tak, jak na stosie`() {
        val g = zakresy(RangeText("5", "40", "5"), RangeText("40", "100", "10")).applyTo(wyciag)
        assertEquals(listOf(WeightRange(5.0, 40.0, 5.0), WeightRange(40.0, 100.0, 10.0)), g.ranges)
        assertEquals(listOf(35.0, 40.0, 50.0, 60.0), GearWeights.preview(g, inv))
    }

    @Test
    fun `nowy zakres zaczyna sie tam, gdzie skonczyl poprzedni`() {
        assertEquals(RangeText("40", "", "5"), zakresy(RangeText("5", "40", "5")).withNextRange().rows.last())
    }

    @Test
    fun `talerzyk przy wyciagu`() {
        val f = GearForm.of(wyciag, inv)
        // Podpowiada najmniejszy krążek, który leży na siłowni, ale sam się nie włącza.
        assertEquals("1,15", f.small)
        assertEquals(StepChoice.KG_2_5, f.choice)
        assertNull(f.applyTo(wyciag).smallKg)
        val g = f.copy(smallOn = true).applyTo(wyciag)
        assertEquals(listOf(35.0, 36.15, 37.5, 38.65), GearWeights.preview(g, inv))
        assertEquals("co 2,5 kg · dokładam 1,15 kg", g.weightsLabel(20.0))
        assertNotNull(f.copy(smallOn = true, small = "2,5").problem(wyciag))
        assertNotNull(f.copy(smallOn = true, small = "").problem(wyciag))
    }

    /** Samo otwarcie i powrót nie może wyglądać na niezapisaną zmianę. */
    @Test
    fun `formularz oddaje to, co dostal`() {
        val wzory = listOf(
            wyciag, wyciag.copy(smallKg = 1.15), GearItem.of(Equipment.CABLE, 5.0), GearItem.of(Equipment.CABLE, 5.67),
            GearItem.of(Equipment.KETTLEBELL), GearItem.of(Equipment.BARBELL).copy(barKg = 10.0),
            GearItem.of(Equipment.DUMBBELL_PAIR), GearItem.of(Equipment.BODYWEIGHT),
            wyciag.copy(ranges = listOf(WeightRange(5.0, 40.0, 5.0), WeightRange(40.0, null, 10.0)))
        )
        wzory.forEach {
            val f = GearForm.of(it, inv)
            assertNull(it.name, f.problem(it))
            assertEquals(it, f.applyTo(it))
        }
    }

    @Test
    fun `suwnica na krazki sklada sie jak sztanga, z wlasna masa`() {
        val f = GearForm.of(suwnica, inv).copy(choice = StepChoice.PLATES)
        val g = f.applyTo(suwnica)
        assertEquals(GearLoad.PLATES, g.load)
        assertEquals(2.3, GearWeights.next(0.0, g, inv, up = true), 0.001)
        assertEquals("talerze", g.weightsLabel(20.0))
        val z = f.copy(bar = "20").applyTo(suwnica)
        assertEquals(22.3, GearWeights.next(20.0, z, inv, up = true), 0.001)
        assertEquals("20 kg + talerze", z.weightsLabel(10.0))
    }

    @Test
    fun `podpis mowi, jakie sa ciezary`() {
        assertEquals("co 2,5 kg", wyciag.weightsLabel(20.0))
        assertEquals("gryf 10 kg + talerze", GearItem.of(Equipment.BARBELL).weightsLabel(10.0))
        assertEquals("składane z talerzy", GearItem.of(Equipment.DUMBBELL_PAIR).weightsLabel(10.0))
        assertEquals("bez ciężaru", GearItem.of(Equipment.BODYWEIGHT).weightsLabel(10.0))
        assertEquals(
            "5-40 co 5, od 40 co 10 kg",
            wyciag.copy(ranges = listOf(WeightRange(5.0, 40.0, 5.0), WeightRange(40.0, null, 10.0))).weightsLabel(10.0)
        )
        assertNull(GearItem(1, "Ławka", Gear.BENCH, null, GearLoad.NONE).weightsLabel(10.0))
    }

    @Test
    fun `sztanga bez masy gryfu nie da sie zapisac`() {
        val b = GearItem.of(Equipment.BARBELL)
        assertEquals("Podaj, ile waży sam gryf", GearForm.of(b, inv).copy(bar = "").problem(b))
    }
}
