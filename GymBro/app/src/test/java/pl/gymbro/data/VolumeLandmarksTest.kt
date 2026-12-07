package pl.gymbro.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Progi tygodniowej objętości na partię - `.ai/specs/SPEC-001-2026-12-06-licznik-serii.md`, W10 i W16.
 *
 * Te same progi czyta Progres i licznik w planie. Dolny stał kiedyś na 6
 * bez opisanego źródła, a plan miał ostrzegać od 10 - Progres mówił
 * „w zakresie" o partii, przy której edytor właśnie ostrzegał.
 */
class VolumeLandmarksTest {

    @Test
    fun `dziewiec serii jest ponizej progu, dziesiec w zakresie`() {
        assertEquals(VolumeLandmarks.Level.LOW, VolumeLandmarks.level(9))
        assertEquals(VolumeLandmarks.Level.PRODUCTIVE, VolumeLandmarks.level(10))
        assertEquals(VolumeLandmarks.Level.LOW, VolumeLandmarks.level(1))
        assertEquals(VolumeLandmarks.Level.NONE, VolumeLandmarks.level(0))
    }

    @Test
    fun `dwadziescia w zakresie, dwadziescia jeden juz nie`() {
        assertEquals(VolumeLandmarks.Level.PRODUCTIVE, VolumeLandmarks.level(20))
        assertEquals(VolumeLandmarks.Level.HIGH, VolumeLandmarks.level(21))
    }
}
