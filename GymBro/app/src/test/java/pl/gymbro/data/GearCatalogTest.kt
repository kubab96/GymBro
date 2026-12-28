package pl.gymbro.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Katalog sprzętu i przypisanie ćwiczeń z biblioteki - `.ai/specs/SPEC-009`. */
class GearCatalogTest {

    @Test
    fun `kazde cwiczenie z biblioteki ma sprzet swojego rodzaju`() {
        Seed.LIBRARY.forEach { (nazwa, rodzaj, _) ->
            assertEquals(nazwa, rodzaj, Seed.gearOf(nazwa, rodzaj).equipment)
        }
    }

    /** Nowe ćwiczenie na maszynie bez wpisu wpadłoby po cichu do „innej maszyny". */
    @Test
    fun `cwiczenie na maszynie ma maszyne z listy`() {
        Seed.LIBRARY.filter { it.second == Equipment.MACHINE }.forEach { (nazwa, _, _) ->
            assertNotNull(nazwa, Seed.GEAR_OF[nazwa])
        }
    }

    @Test
    fun `przypisania dotycza cwiczen z biblioteki i ich rodzaju`() {
        Seed.GEAR_OF.forEach { (nazwa, gear) ->
            assertEquals(nazwa, gear.equipment, Seed.libraryEntry(nazwa)?.second)
        }
    }

    @Test
    fun `kto ma przypisany sprzet, ten moze zrobic cwiczenie na maszynie i wyciagu`() {
        Seed.LIBRARY.filter { it.second in setOf(Equipment.MACHINE, Equipment.CABLE) }.forEach { (nazwa, rodzaj, _) ->
            val gear = Seed.gearOf(nazwa, rodzaj)
            assertTrue(nazwa, gear in (Seed.needsOf(nazwa).firstOrNull() ?: setOf(gear)))
        }
    }

    @Test
    fun `wlasne cwiczenie dostaje glowna pozycje rodzaju`() {
        assertEquals(Gear.OTHER_MACHINE, Seed.gearOf("Moje na maszynie", Equipment.MACHINE))
        assertEquals(Gear.BARBELL, Seed.gearOf("er", Equipment.BARBELL))
        // „Suwnica" przestawiona przez użytkownika na sztangę to już nie suwnica.
        assertEquals(Gear.BARBELL, Seed.gearOf("Suwnica", Equipment.BARBELL))
    }

    @Test
    fun `glowna pozycja rodzaju jest tego rodzaju`() {
        Equipment.entries.forEach { assertEquals(it, Gear.mainOf(it).equipment) }
    }

    @Test
    fun `pozycja z ciezarem ma rodzaj cwiczen, pomocnicza go nie ma`() {
        Gear.entries.filter { it.load != GearLoad.NONE }.forEach { assertNotNull(it.name, it.equipment) }
        assertTrue(Gear.entries.filter { it.group == GearGroup.OTHER }.all { it.equipment == null })
    }

    @Test
    fun `szukanie bez ogonkow znajduje maszyny`() {
        fun szukaj(q: String) = Gear.entries.filter { it.selectable }.filter { g ->
            val poz = GearItem(1, g.label, g, g.equipment, g.load)
            TextSearch.matches(TextSearch.words(q), TextSearch.fold(gearSearchText(poz)))
        }
        assertTrue(Gear.CALF_MACHINE in szukaj("lydki"))
        assertTrue(Gear.CALF_MACHINE in szukaj("łydek"))
        assertTrue(Gear.LEG_PRESS in szukaj("suwnica"))
        assertTrue(Gear.ADJ_BENCH in szukaj("lawka"))
        assertTrue(Gear.ROW_MACHINE in szukaj("wioslo"))
        assertTrue(Gear.CALF_MACHINE !in szukaj("butterfly"))
        assertTrue(szukaj("xyz").isEmpty())
    }
}
