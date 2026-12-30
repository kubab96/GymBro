package pl.gymbro.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.gymbro.gym.MuscleMap

/** Skok ciężaru: tabela na start i to, co dzieje się bez skoku - `docs/progresja.md`. */
class WeightStepTest {

    private fun item(stepKg: Double?, equipment: Equipment = Equipment.CABLE, kg: Double = 28.4) = PlanItem(
        planId = 1, exerciseId = 1, position = 0, targetKg = kg, sets = 3,
        repsFrom = 8, repsTo = 12, restSec = 120, equipment = equipment, stepKg = stepKg
    )

    private fun start(nazwa: String): Double? {
        val (_, sprzet, partia) = Seed.LIBRARY.single { it.first == nazwa }
        return Seed.stepFor(nazwa, sprzet, partia)
    }

    @Test
    fun `skok na start zalezy od partii i sprzetu`() {
        assertEquals(5.0, start("Przysiad ze sztangą"))
        assertEquals(2.5, start("Wyciskanie sztangi leżąc"))
        assertEquals(1.0, start("Unoszenie hantli bokiem"))
        assertEquals(1.25, Seed.stepFor("Prostowanie na wyciągu", Equipment.CABLE, "triceps"))
        assertEquals(4.0, Seed.stepFor("Swing", Equipment.KETTLEBELL, "nogi"))
        assertEquals(5.0, start("Suwnica"))
        // Jeden staw, mały ruch - sama partia „nogi" dałaby pięć.
        assertEquals(2.5, start("Wyprosty nóg na maszynie"))
        // Partia wpisana ręką też działa, z wielką literą i spacją.
        assertEquals(1.0, Seed.stepFor("Moje", Equipment.DUMBBELL_PAIR, " Biceps "))
        assertEquals(2.5, Seed.stepFor("Moje", Equipment.CABLE, "coś innego"))
    }

    @Test
    fun `kazde cwiczenie z ciezarem ma skok`() {
        Seed.LIBRARY.forEach { (nazwa, sprzet, partia) ->
            val skok = Seed.stepFor(nazwa, sprzet, partia)
            if (sprzet.hasOwnWeight) assertTrue("$nazwa: $skok", skok != null && skok in 1.0..5.0)
            else assertNull(nazwa, skok)
        }
    }

    /** Migracja wpisuje skoki samym SQL-em, więc literówka w nazwie partii przeszłaby po cichu. */
    @Test
    fun `instrukcje migracji obejmuja kazda partie i kazdy sprzet z ciezarem`() {
        val sql = Seed.stepStatements()
        Equipment.entries.filter { it.hasOwnWeight }.forEach { e ->
            val dla = sql.filter { "'${e.name}'" in it }
            MuscleMap.GROUPS.forEach { g -> assertTrue("$e $g", dla.any { "'$g'" in it }) }
        }
        assertTrue(sql.all { "weight_step IS NULL" in it })
        listOf(Equipment.BODYWEIGHT, Equipment.BAND).forEach { e -> assertTrue(sql.none { "'${e.name}'" in it }) }
    }

    @Test
    fun `bez skoku plus chodzi o konwencje, ale ciezar nie rosnie sam`() {
        assertEquals(DEFAULT_STEP_KG, item(null).plusStep, 0.0)
        assertEquals(KETTLEBELL_STEP_KG, item(null, Equipment.KETTLEBELL).plusStep, 0.0)
        assertFalse(item(null).raisesWeight)
        assertTrue(item(1.15).raisesWeight)
        assertEquals(1.15, item(1.15).plusStep, 0.0)
    }

    /** Świeżo dodane ćwiczenie nie ma ciężaru - „bez skoku" ma znaczyć to samo od razu. */
    @Test
    fun `bez skoku ciezar nie rosnie takze wtedy, gdy nie jest wpisany`() {
        Equipment.entries.filter { it.hasOwnWeight }.forEach { e ->
            assertFalse("$e", item(null, e).copy(targetKg = 0.0).raisesWeight)
            assertTrue("$e", item(2.5, e).copy(targetKg = 0.0).raisesWeight)
        }
        // Podciąganie bez pasa: nie ma czego podnosić, więc i czego blokować.
        assertTrue(item(null, Equipment.BODYWEIGHT).copy(targetKg = 0.0).raisesWeight)
        assertFalse(item(null, Equipment.BODYWEIGHT).copy(targetKg = 10.0).raisesWeight)
    }

    /** Krok zerowy zatrzymałby plus i minus - przycisk, który nic nie robi, czyta się jak zacięcie. */
    @Test
    fun `krok bez sensu nie unieruchamia przyciskow`() {
        assertEquals(DEFAULT_STEP_KG, stepOrDefault(0.0, Equipment.CABLE), 0.0)
        assertEquals(DEFAULT_STEP_KG, stepOrDefault(-5.0, Equipment.CABLE), 0.0)
    }
}
