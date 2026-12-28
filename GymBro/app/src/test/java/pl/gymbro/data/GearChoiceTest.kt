package pl.gymbro.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.gymbro.gym.asksForWeight
import pl.gymbro.gym.exerciseMissing

/** Wybór sprzętu przy ćwiczeniu i szkic bazy sprzętu w Profilu - `.ai/specs/SPEC-010`. */
class GearChoiceTest {

    private fun poz(id: Long, kind: Gear, owned: Boolean = true, custom: Boolean = false, name: String = kind.label) =
        GearItem(id, name, kind, kind.equipment, kind.load, owned = owned, isCustom = custom)

    private val masa = poz(1, Gear.BODYWEIGHT)
    private val wyciag = poz(2, Gear.CABLE)
    private val brama = poz(3, Gear.CABLE_CROSSOVER, owned = false)
    private val lawka = poz(4, Gear.BENCH)
    private val moja = poz(5, Gear.OTHER_MACHINE, custom = true, name = "Suwnica przy oknie")
    private val baza = GearDraft(listOf(masa, wyciag, brama, lawka, moja))
    private val uzycie = mapOf(2L to listOf("Prostowanie"), 5L to listOf("Suwnica", "Łydki"))

    @Test
    fun `cwiczenia bez sprzetu nie da sie zapisac`() {
        assertEquals("Wybierz sprzęt, żeby zapisać", exerciseMissing("Prostowanie", null))
        assertEquals("Wpisz nazwę, żeby zapisać", exerciseMissing(" ", wyciag))
        // Na samej ławce nie ma czego zapisać - nie wiadomo, skąd wziąć ciężar.
        assertNotNull(exerciseMissing("Prostowanie", lawka))
        assertNull(exerciseMissing("Prostowanie", wyciag))
        assertNull(exerciseMissing("Pompki", masa))
    }

    /** Baza ma niepowtarzalne nazwy - drugi taki wpis kończył się awarią aplikacji. */
    @Test
    fun `zajeta nazwa nie da sie zapisac`() {
        assertEquals("Masz już ćwiczenie o tej nazwie", exerciseMissing(" Suwnica ", moja, setOf("Suwnica")))
        assertNull(exerciseMissing("Suwnica 2", moja, setOf("Suwnica")))
    }

    /** Przełącznik ma filtrować jak dotąd: atlas i suwnica też są maszynami. */
    @Test
    fun `wlasne cwiczenie widac, gdy jest jakikolwiek sprzet jego rodzaju`() {
        val p = UserProfile(customGear = true, ownedGear = setOf(Gear.LEG_PRESS, Gear.CABLE_CROSSOVER))
        val maszyna = Exercise(1, "Moje", Equipment.MACHINE, "nogi", true, poz(9, Gear.OTHER_MACHINE, owned = false))
        val naWyciagu = Exercise(2, "Moje 2", Equipment.CABLE, "plecy", true, poz(2, Gear.CABLE, owned = false))
        val sztanga = Exercise(3, "Moje 3", Equipment.BARBELL, "plecy", true, poz(7, Gear.BARBELL, owned = false))
        assertTrue(p.canDo(maszyna))
        assertTrue(p.canDo(naWyciagu))
        assertFalse(p.canDo(sztanga))
    }

    @Test
    fun `masa ciala nie pyta o ciezar`() {
        assertFalse(masa.asksForWeight)
        assertTrue(wyciag.asksForWeight)
        assertTrue(moja.asksForWeight)
    }

    @Test
    fun `na liscie sprzetu stoi tylko to, co ma ciezar`() {
        val bezCiezaru = setOf(Gear.BENCH, Gear.ADJ_BENCH, Gear.RACK, Gear.BOX, Gear.PREACHER, Gear.PULL_UP_BAR, Gear.DIP_BARS)
        val zCiezarem = setOf(Gear.BARBELL, Gear.DUMBBELL_PAIR, Gear.CABLE, Gear.LEG_PRESS, Gear.ROMAN_CHAIR)
        val szkic = GearDraft((bezCiezaru + zCiezarem).mapIndexed { i, g -> poz(i + 1L, g) } + masa + brama)
        assertEquals(zCiezarem, szkic.withWeights.map { it.kind }.toSet())
        // Zaznaczenie zostaje - z niego żyje filtr ćwiczeń.
        assertEquals(bezCiezaru + zCiezarem, szkic.ownedKinds)
    }

    /** Usuwa się ją tylko z tej listy, więc nie może z niej zniknąć. */
    @Test
    fun `wlasna pozycja bez ciezaru zostaje na liscie`() {
        val guma = poz(6, Gear.BANDS, custom = true, name = "Guma czerwona")
        assertEquals(listOf(guma), GearDraft(listOf(masa, lawka, guma)).withWeights)
    }

    @Test
    fun `lawka i stojaki dalej decyduja o cwiczeniach`() {
        val szkic = GearDraft(listOf(masa, poz(2, Gear.BARBELL), lawka, poz(6, Gear.RACK, owned = false)))
        fun moge(s: GearDraft) = UserProfile(customGear = true, ownedGear = s.ownedKinds)
            .canDoExercise("Wyciskanie sztangi leżąc", Equipment.BARBELL)
        assertFalse(moge(szkic))
        assertTrue(moge(szkic.mark(setOf(6), true)))
    }

    @Test
    fun `do wyboru jest moj sprzet i masa ciala, bez lawek`() {
        assertEquals(listOf(masa, wyciag, moja), baza.choices)
        // Nic nie zaznaczone znaczy „mam wszystko" - sama masa ciała nic by nie dała.
        val pusta = baza.mark(setOf(2, 3, 4, 5), false)
        assertEquals(listOf(1L, 2L, 3L, 5L), pusta.choices.map { it.id })
    }

    @Test
    fun `usuwanie wymaga zamiennika`() {
        assertNull(baza.remove(5, null, uzycie))
        assertNull("zamiennikiem nie jest ona sama", baza.remove(5, 5, uzycie))
        assertNull("ani ławka", baza.remove(5, 4, uzycie))
        val po = baza.remove(5, 2, uzycie)!!
        assertNull(po.byId(5))
        assertEquals(mapOf(5L to 2L), po.moved)
        assertEquals(listOf("Prostowanie", "Suwnica", "Łydki"), po.usersOf(2, uzycie))
    }

    @Test
    fun `nieuzywana pozycja znika bez pytania`() {
        val po = baza.remove(5, null, emptyMap())!!
        assertNull(po.byId(5))
        assertTrue(po.moved.isEmpty())
    }

    @Test
    fun `pozycji z katalogu sie nie usuwa, tylko odznacza`() {
        assertNull(baza.remove(2, 5, uzycie))
        val po = baza.mark(setOf(2), false)
        assertEquals(listOf("Prostowanie"), po.usersOf(2, uzycie))
        assertFalse(Gear.CABLE in po.ownedKinds)
    }

    /** Ćwiczenia przeniesione na pozycję, którą potem też usunięto, nie mogą zostać w powietrzu. */
    @Test
    fun `lancuch usuniec konczy sie na istniejacej pozycji`() {
        val zNowa = baza.put(poz(0, Gear.OTHER_MACHINE, custom = true, name = "Nowa"))
        val nowa = zNowa.items.last().id
        assertTrue(nowa < 0)
        val raz = zNowa.remove(5, nowa, uzycie)!!
        assertNull("na nowej stoją już ćwiczenia", raz.remove(nowa, null, uzycie))
        val dwa = raz.remove(nowa, 2, uzycie)!!
        assertEquals(mapOf(5L to 2L), dwa.moved)
        assertEquals(listOf(1L, 2L, 3L, 4L), dwa.items.map { it.id })
    }

    @Test
    fun `nowe pozycje maja rozne numery tymczasowe`() {
        val dwie = baza.put(moja.copy(id = 0)).put(moja.copy(id = 0))
        assertEquals(listOf(-1L, -2L), dwie.items.map { it.id }.filter { it < 0 })
    }

    /** Suwnica z biblioteki przepięta na własną maszynę zostaje widoczna bez suwnicy z katalogu. */
    @Test
    fun `filtr patrzy na sprzet cwiczenia, nie tylko na nazwe`() {
        val p = UserProfile(customGear = true, ownedGear = setOf(Gear.OTHER_MACHINE, Gear.BARBELL))
        val zwykla = Exercise(1, "Suwnica", Equipment.MACHINE, "nogi", gear = poz(9, Gear.LEG_PRESS, owned = false))
        assertFalse(p.canDo(zwykla))
        assertTrue(p.canDo(zwykla.copy(gear = moja)))
        assertFalse(p.canDo(zwykla.copy(gear = moja.copy(owned = false))))
        // Własna sztanga nie zastępuje stojaków.
        val przysiad = Exercise(
            2, "Przysiad ze sztangą", Equipment.BARBELL, "nogi",
            gear = poz(10, Gear.BARBELL, custom = true, name = "Moja sztanga")
        )
        assertFalse(p.canDo(przysiad))
        assertTrue(p.copy(ownedGear = p.ownedGear + Gear.RACK).canDo(przysiad))
    }
}
