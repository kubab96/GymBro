package pl.gymbro.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sprzęt z dawnej kolumny `owned_equipment`, rozwinięty tak jak w migracji -
 * [GearCatalog] robi z [Gear.legacy] ten sam warunek w SQL-u.
 */
internal fun dawnaLista(csv: String): Set<Gear> =
    csv.split(",").toSet().let { n -> Gear.entries.filter { it.selectable && it.legacy.any(n::contains) }.toSet() }

/**
 * Lista sprzętu z Profilu - [Gear] i to, co z niej wynika w [UserProfile].
 *
 * Najważniejsze jest tu to, czego nie widać na ekranie: profil zapisany
 * jeszcze jako sześć pól wyboru ma po migracji dać to samo, a pusta
 * lista nigdy nie może schować wszystkich ćwiczeń.
 */
class GearTest {

    /** Dokładnie to leżało w bazie na telefonie w dniu zmiany. */
    private val dawnyZapis = "BARBELL,DUMBBELL_PAIR,DUMBBELL_SINGLE,CABLE,MACHINE,BODYWEIGHT"

    @Test
    fun `dawny zapis szesciu pol daje cala silownie`() {
        val mam = dawnaLista(dawnyZapis)
        assertTrue(mam.containsAll(setOf(Gear.BARBELL, Gear.DUMBBELL_PAIR, Gear.DUMBBELL_SINGLE)))
        assertTrue(mam.containsAll(Gear.entries.filter { it.group == GearGroup.CABLES || it.group == GearGroup.MACHINES }))
        // „Komplet maszyn" obejmował po cichu ławki, stojaki i drążek - bez
        // nich po rozbiciu na maszyny znikłby przysiad i wyciskanie leżąc.
        assertTrue(mam.containsAll(setOf(Gear.BENCH, Gear.ADJ_BENCH, Gear.RACK, Gear.PULL_UP_BAR, Gear.DIP_BARS)))
        assertFalse(Gear.KETTLEBELL in mam || Gear.EZ_BAR in mam || Gear.TRAP_BAR in mam)
    }

    @Test
    fun `dawne pozycje zbiorcze rozwijaja sie na swoje maszyny`() {
        assertEquals(setOf(Gear.ROW_MACHINE, Gear.PULLDOWN_MACHINE), dawnaLista("ROW_MACHINE"))
        assertEquals(setOf(Gear.LEG_EXTENSION, Gear.LEG_CURL), dawnaLista("LEG_EXT_CURL"))
        assertEquals(setOf(Gear.BICEPS_MACHINE, Gear.TRICEPS_MACHINE), dawnaLista("ARM_MACHINE"))
        assertEquals(setOf(Gear.OTHER_MACHINE), dawnaLista("BELT_SQUAT,GLUTE_MACHINE"))
        assertEquals(setOf(Gear.LEG_PRESS), dawnaLista("LEG_PRESS"))
    }

    @Test
    fun `dawny zapis daje te same rodzaje cwiczen co przedtem`() {
        val profil = UserProfile(customGear = true, ownedGear = dawnaLista(dawnyZapis))
        assertEquals(
            setOf(
                Equipment.BARBELL, Equipment.DUMBBELL_PAIR, Equipment.DUMBBELL_SINGLE,
                Equipment.CABLE, Equipment.MACHINE, Equipment.BODYWEIGHT
            ),
            profil.ownedEquipment
        )
    }

    /**
     * Kettlebell i gumy doszły później. Kto ustawił listę sprzętu wcześniej,
     * ich nie zaznaczył - więc nie ma ich też w jego filtrze ćwiczeń.
     */
    @Test
    fun `nowe rodzaje sprzetu nie wchodza do starej listy same`() {
        val profil = UserProfile(customGear = true, ownedGear = dawnaLista(dawnyZapis))
        assertFalse(profil.canDo(Equipment.KETTLEBELL))
        assertFalse(profil.canDo(Equipment.BAND))
    }

    @Test
    fun `kettlebell i gumy z listy odblokowuja swoje cwiczenia`() {
        val profil = UserProfile(customGear = true, ownedGear = setOf(Gear.KETTLEBELL, Gear.BANDS))
        assertTrue(profil.canDo(Equipment.KETTLEBELL))
        assertTrue(profil.canDo(Equipment.BAND))
        assertFalse(profil.canDo(Equipment.DUMBBELL_SINGLE))
    }

    @Test
    fun `nieznana nazwa przepada, reszta zostaje`() {
        assertEquals(setOf(Gear.LEG_PRESS), dawnaLista("LEG_PRESS,COS_Z_PRZYSZLOSCI"))
    }

    @Test
    fun `wylaczone dostosowanie znaczy pelna silownie mimo listy`() {
        val profil = UserProfile(customGear = false, ownedGear = setOf(Gear.DUMBBELL_PAIR))
        assertNull(profil.ownedEquipment)
        assertTrue(profil.canDo(Equipment.BARBELL))
    }

    /**
     * Włączenie przełącznika, zanim cokolwiek się doda, nie może schować
     * wszystkich ćwiczeń - inaczej pierwsze dotknięcie wyglądałoby na awarię.
     */
    @Test
    fun `dostosowanie bez sprzetu niczego nie ogranicza`() {
        val profil = UserProfile(customGear = true)
        assertNull(profil.ownedEquipment)
        assertTrue(profil.canDo(Equipment.MACHINE))
    }

    @Test
    fun `same hantle zamykaja sztange, ale nie mase ciala`() {
        val profil = UserProfile(customGear = true, ownedGear = setOf(Gear.DUMBBELL_PAIR))
        assertFalse(profil.canDo(Equipment.BARBELL))
        assertFalse(profil.canDo(Equipment.CABLE))
        assertTrue(profil.canDo(Equipment.DUMBBELL_PAIR))
        // Kto ma parę, ten ma i jeden.
        assertTrue(profil.canDo(Equipment.DUMBBELL_SINGLE))
        assertTrue(profil.canDo(Equipment.BODYWEIGHT))
    }

    @Test
    fun `sama lawka zostawia tylko mase ciala`() {
        val profil = UserProfile(customGear = true, ownedGear = setOf(Gear.BENCH))
        assertEquals(setOf(Equipment.BODYWEIGHT), profil.ownedEquipment)
    }

    /** Dwie pozycje o tej samej nazwie byłyby na liście nie do odróżnienia. */
    @Test
    fun `kazda pozycja ma wlasna etykiete`() {
        assertEquals(Gear.entries.size, Gear.entries.map { it.label }.toSet().size)
    }
}
