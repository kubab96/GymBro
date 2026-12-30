package pl.gymbro.gym

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pl.gymbro.data.Equipment

/** Co musi być na formularzu ćwiczenia, żeby dało się go zapisać. */
class ExerciseFormTest {

    @Test
    fun `cwiczenia bez rodzaju nie da sie zapisac, a masa ciala jest zwyklym wyborem`() {
        assertEquals("Wybierz rodzaj, żeby zapisać", exerciseMissing("Prostowanie", null))
        assertEquals("Wpisz nazwę, żeby zapisać", exerciseMissing(" ", Equipment.CABLE))
        assertNull(exerciseMissing("Prostowanie", Equipment.CABLE))
        assertNull(exerciseMissing("Pompki", Equipment.BODYWEIGHT))
    }

    /** Baza ma niepowtarzalne nazwy - drugi taki wpis kończył się awarią aplikacji. */
    @Test
    fun `zajeta nazwa nie da sie zapisac`() {
        assertEquals("Masz już ćwiczenie o tej nazwie", exerciseMissing(" Suwnica ", Equipment.MACHINE, setOf("Suwnica")))
        assertNull(exerciseMissing("Suwnica 2", Equipment.MACHINE, setOf("Suwnica")))
    }
}
