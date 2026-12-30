package pl.gymbro.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.gymbro.data.PlanLibrary.Level
import pl.gymbro.gym.MuscleMap

/**
 * Sprawdzenie bazy gotowych planów i biblioteki ćwiczeń.
 *
 * Jak przy zestawie produktów: to test **danych wpisanych ręcznie**, nie
 * logiki. Kilkaset wierszy z nazwą i czterema liczbami czyta się uważnie
 * raz, a literówka w nazwie ćwiczenia nie wywraca niczego - po prostu po
 * cichu gubi pozycję z planu, który ktoś właśnie dodał.
 */
class PlanLibraryTest {

    private val plany = PlanLibrary.PROGRAMS
    private val wszystkieJednostki = plany.flatMap { it.units }
    private val wszystkiePozycje = wszystkieJednostki.flatMap { it.items }

    private fun sprzet(item: PlanLibrary.Item) = Seed.libraryEntry(item.exercise)?.second

    @Test
    fun `kazde cwiczenie z gotowego planu jest w bibliotece`() {
        wszystkiePozycje.forEach { item ->
            assertNotNull("brak w bibliotece: ${item.exercise}", sprzet(item))
        }
    }

    /** Baza ma być duża - spadek poniżej znaczyłby zgubiony plik katalogu. */
    @Test
    fun `baza ma dziesiatki planow i setki cwiczen`() {
        assertTrue("planów: ${plany.size}", plany.size >= 30)
        assertTrue("jednostek: ${wszystkieJednostki.size}", wszystkieJednostki.size >= 90)
        assertTrue("ćwiczeń: ${Seed.LIBRARY.size}", Seed.LIBRARY.size >= 250)
    }

    @Test
    fun `nazwy planow sa rozne, a jednostek - rozne w obrebie planu`() {
        assertEquals(plany.size, plany.map { it.name }.toSet().size)
        plany.forEach { p ->
            val jednostki = p.units.map { it.name }
            assertEquals("plan ${p.name}", jednostki.size, jednostki.toSet().size)
        }
    }

    @Test
    fun `cwiczenie nie powtarza sie w jednej jednostce`() {
        wszystkieJednostki.forEach { u ->
            val nazwy = u.items.map { it.exercise }
            assertEquals("jednostka ${u.name}", nazwy.size, nazwy.toSet().size)
        }
    }

    /**
     * Granice z docs/progresja.md przy ciężarach: nie wyżej niż 15, bo powyżej
     * doradca nie rozszerza zakresu. Masa ciała i gumy do 25 - nie ma tam
     * czego dołożyć, więc zakres jest jedyną drogą w górę przed trudniejszym
     * wariantem.
     */
    @Test
    fun `serie, zakresy i przerwy mieszcza sie w rozsadnych granicach`() {
        wszystkiePozycje.forEach { i ->
            val bezCiezaru = sprzet(i) == Equipment.BODYWEIGHT || sprzet(i) == Equipment.BAND
            val sufit = if (bezCiezaru) 25 else 15
            val opis = "${i.exercise} ${i.sets}×${i.repsFrom}-${i.repsTo}"
            assertTrue(opis, i.sets in 2..5)
            assertTrue(opis, i.repsFrom >= 3)
            assertTrue(opis, i.repsTo in (i.repsFrom + 2)..sufit)
            assertTrue(opis, i.restSec in listOf(60, 90, 120, 180))
        }
    }

    @Test
    fun `jednostka ma od czterech do osmiu cwiczen`() {
        wszystkieJednostki.forEach { u ->
            assertTrue("jednostka ${u.name}", u.items.size in 4..8)
        }
    }

    @Test
    fun `dni w tygodniu sa od jednego do szesciu`() {
        plany.forEach { p ->
            assertTrue(p.name, p.days.isNotEmpty() && p.days.all { it in 1..6 })
        }
    }

    // ---- Pokrycie: żaden filtr nie może zwrócić pustki ----

    @Test
    fun `kazda liczba dni od dwoch do szesciu ma swoje plany`() {
        (2..6).forEach { d -> assertTrue("$d dni", PlanLibrary.search("", days = d).isNotEmpty()) }
    }

    @Test
    fun `kazdy poziom ma swoje plany`() {
        Level.entries.forEach { assertTrue(it.label, PlanLibrary.search("", level = it).isNotEmpty()) }
    }

    private fun tylkoMasaCiala(p: PlanLibrary.ProgramTemplate) =
        PlanLibrary.equipmentOf(p.units).all { it == Equipment.BODYWEIGHT }

    /** Wprost z prośby: masa ciała nie może być dodatkiem na końcu listy. */
    @Test
    fun `planow na sama mase ciala jest co najmniej osiem, na kazdym poziomie`() {
        val bw = plany.filter(::tylkoMasaCiala)
        assertTrue("planów: ${bw.size}", bw.size >= 8)
        Level.entries.forEach { lvl -> assertTrue(lvl.label, bw.any { it.level == lvl }) }
    }

    /** Aplikacja nie wie, co kto ma - karta mówi, czego plan wymaga, a widać wszystkie. */
    @Test
    fun `zadnego planu ani jednostki nie chowamy`() {
        assertEquals(plany.size, PlanLibrary.search("").size)
        assertEquals(wszystkieJednostki.size, PlanLibrary.searchUnits("").size)
    }

    @Test
    fun `kalistenika wymaga wylacznie masy ciala`() {
        plany.filter { it.name.startsWith("Kalistenika") }.forEach {
            assertTrue(it.name, tylkoMasaCiala(it))
        }
    }

    @Test
    fun `opis sprzetu laczy hantle w jedno slowo`() {
        val dom = plany.single { it.name == "Hantle w domu" }
        assertEquals("hantle, masa ciała", PlanLibrary.gearSummary(dom.units))
    }

    // ---- Wyszukiwanie ----

    @Test
    fun `szukanie bez polskich znakow znajduje plany z nimi`() {
        val wynik = PlanLibrary.search("posladki").map { it.name }
        assertTrue(wynik.toString(), "Pośladki i nogi - 3 dni" in wynik)
    }

    @Test
    fun `szukanie obejmuje cwiczenia w planie, nie tylko nazwe`() {
        val wynik = PlanLibrary.search("wyjscie silowe").map { it.name }
        assertTrue(wynik.toString(), "Kalistenika - zaawansowany" in wynik)
        assertTrue(wynik.toString(), "FBW - 3 dni" !in wynik)
    }

    @Test
    fun `szukanie po sprzecie i bez sprzetu`() {
        val kb = PlanLibrary.search("kettlebell")
        assertTrue(kb.isNotEmpty())
        assertTrue(kb.all { Equipment.KETTLEBELL in PlanLibrary.equipmentOf(it.units) })
        val bez = PlanLibrary.search("bez sprzetu")
        assertTrue(bez.size >= plany.count(::tylkoMasaCiala))
    }

    @Test
    fun `jednostki znajduja sie po cwiczeniu i niosa swoj plan`() {
        val wynik = PlanLibrary.searchUnits("pistolet")
        assertTrue(wynik.isNotEmpty())
        assertTrue(wynik.all { (_, u) -> u.items.any { it.exercise == "Przysiad pistolet" } })
    }

    // ---- Kreator: poluzowanie zamiast pustego ekranu ----

    @Test
    fun `kreator niczego nie luzuje, gdy cos pasuje`() {
        val m = PlanLibrary.match(3, Level.BEGINNER)
        assertTrue(m.plans.isNotEmpty())
        assertTrue(!m.droppedLevel && !m.droppedDays)
        assertTrue(m.plans.all { 3 in it.days && it.level == Level.BEGINNER })
    }

    @Test
    fun `odpowiedzi obojetne nie sa poluzowaniem`() {
        val m = PlanLibrary.match(null, null)
        assertEquals(plany.size, m.plans.size)
        assertTrue(!m.droppedLevel && !m.droppedDays)
    }

    /**
     * Pięć dni to w bazie same plany dla zaawansowanych. Liczba dni mówi, jak
     * ułożyć tydzień, i liczy się bardziej niż poziom - więc schodzi poziom.
     */
    @Test
    fun `piec dni dla poczatkujacych zdejmuje poziom, nie dni`() {
        val m = PlanLibrary.match(5, Level.BEGINNER)
        assertTrue(m.plans.isNotEmpty())
        assertTrue(m.droppedLevel && !m.droppedDays)
        assertTrue(m.plans.all { 5 in it.days })
    }

    // ---- Nazwa bez powtórki ----

    @Test
    fun `wolna nazwa zostaje bez zmian`() {
        assertEquals("PPL", PlanLibrary.uniqueName("PPL", listOf("FBW")))
    }

    @Test
    fun `zajeta nazwa dostaje numer od dwojki`() {
        assertEquals("PPL 2", PlanLibrary.uniqueName("PPL", listOf("FBW", "PPL")))
        assertEquals("PPL 3", PlanLibrary.uniqueName("PPL", listOf("PPL", "PPL 2")))
    }

    @Test
    fun `wielkosc liter i spacje nie robia z tej samej nazwy dwoch`() {
        assertEquals("PPL 2", PlanLibrary.uniqueName("PPL", listOf(" ppl ")))
    }

    // ---- Biblioteka ćwiczeń ----

    /** Nazwa ma w bazie indeks unikalny - powtórka wpadałaby cicho w CONFLICT_IGNORE. */
    @Test
    fun `nazwy w bibliotece cwiczen sa rozne`() {
        val nazwy = Seed.LIBRARY.map { it.first }
        assertEquals(
            nazwy.groupBy { it }.filter { it.value.size > 1 }.keys.toString(),
            nazwy.size, nazwy.toSet().size
        )
    }

    @Test
    fun `kazde cwiczenie z biblioteki ma partie, ktora swieci na sylwetce`() {
        Seed.LIBRARY.forEach { (nazwa, _, partia) ->
            assertTrue("$nazwa: $partia", partia in MuscleMap.GROUPS)
        }
    }

    @Test
    fun `kazdy rodzaj sprzetu ma cwiczenia w bibliotece`() {
        val sprzety = Seed.LIBRARY.map { it.second }.toSet()
        assertEquals(Equipment.entries.toSet(), sprzety)
    }

    @Test
    fun `masy ciala jest w bibliotece najwiecej`() {
        val ile = Seed.LIBRARY.groupingBy { it.second }.eachCount()
        assertEquals(Equipment.BODYWEIGHT, ile.maxByOrNull { it.value }?.key)
    }
}
