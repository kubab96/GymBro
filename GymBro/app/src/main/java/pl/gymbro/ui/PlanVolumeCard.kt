package pl.gymbro.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pl.gymbro.data.PlanItem
import pl.gymbro.data.PlanRepository
import pl.gymbro.data.ProgramRepository
import pl.gymbro.data.SessionRepository
import pl.gymbro.data.VolumeLandmarks
import pl.gymbro.gym.PlanVolume
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Serie tygodniowo na partię w planie - `.ai/specs/SPEC-001-2026-12-06-licznik-serii.md`.
 *
 * Jedna karta dla edytora jednostki (z ostrzeżeniami o skutku zmiany)
 * i dla listy jednostek (bez nich, W18). Wiersze to ten sam [MuscleRow]
 * co w Progresie - z tymi samymi opisami i kolorami, żeby „poniżej progu"
 * znaczyło to samo w obu miejscach (W10).
 */
@Composable
internal fun PlanVolumeCard(
    weekly: Map<String, Int>,
    freq: PlanVolume.Frequency,
    warnings: List<PlanVolume.Warning> = emptyList(),
    modifier: Modifier = Modifier
) {
    val marked = warnings.map { it.group }.toSet()
    Column(modifier) {
        GroupLabel("Serie w tygodniu na partię")
        AppCard {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                warnings.forEach { w ->
                    Text(
                        "${w.group}: ${w.before} → ${w.after} serii w tygodniu, " +
                            if (w.tooFew) "poniżej około ${VolumeLandmarks.PRODUCTIVE_FROM}"
                            else "powyżej ${VolumeLandmarks.PRODUCTIVE_TO}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(vertical = 3.dp)
                    )
                }
                if (warnings.isNotEmpty()) Spacer(Modifier.height(6.dp))
                weekly.entries.sortedByDescending { it.value }.forEach { (group, sets) ->
                    MuscleRow(group, sets, previous = 0, marked = group in marked)
                }
                Text(
                    frequencyNote(freq),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

/**
 * Skąd biorą się liczby (W15, W17). Bez tego „6 serii na plecy" przy
 * planie robionym trzy razy w tygodniu wyglądało na błąd, a nie na skutek
 * jednej sesji w ostatnim miesiącu.
 */
private fun frequencyNote(freq: PlanVolume.Frequency): String {
    val perWeek = freq.perWeek
        ?: return "Liczone po jednym razie na jednostkę - brak treningów z ostatnich " +
            "${PlanVolume.WINDOW_DAYS / 7} tygodni."
    val rounded = (perWeek * 2).roundToInt() / 2.0
    val ile = if (abs(rounded - rounded.roundToInt()) < 0.01) {
        plural(rounded.roundToInt(), "trening", "treningi", "treningów")
    } else {
        rounded.toString().replace('.', ',') + " treningu"
    }
    val okno = if (freq.weeks == 1) "z ostatniego tygodnia"
    else "z ostatnich ${plural(freq.weeks, "tygodnia", "tygodni", "tygodni")}"
    return "Liczone na $ile w tygodniu - średnia $okno."
}

/**
 * Partia z liczbą serii w tygodniu, paskiem i opisem.
 *
 * Wspólny dla Progresu i licznika w planie: opis i kolor idą z
 * [VolumeLandmarks], więc oba ekrany mówią o tej samej liczbie to samo.
 * [marked] - partia z ostrzeżeniem w edytorze.
 */
@Composable
internal fun MuscleRow(muscle: String, sets: Int, previous: Int, marked: Boolean = false) {
    val level = VolumeLandmarks.level(sets)
    val color = when (level) {
        VolumeLandmarks.Level.NONE, VolumeLandmarks.Level.LOW -> MaterialTheme.colorScheme.tertiary
        VolumeLandmarks.Level.PRODUCTIVE -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.secondary
    }
    val diff = sets - previous

    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                muscle,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (marked) FontWeight.Bold else null,
                color = if (marked) MaterialTheme.colorScheme.tertiary else Color.Unspecified
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (previous > 0 && diff != 0) {
                    Text(
                        if (diff > 0) "+$diff " else "$diff ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("$sets", style = MaterialTheme.typography.titleMedium, color = color)
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            val fraction = (sets.toFloat() / VolumeLandmarks.CHART_MAX).coerceIn(0.02f, 1f)
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
        Text(
            VolumeLandmarks.describe(sets),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
}

/**
 * Pozycje każdej jednostki planu, po numerze jednostki, i częstotliwość
 * treningów - wejście licznika. Blokujące, z wątku roboczego.
 *
 * Jedno wczytanie dla edytora i listy jednostek, żeby liczyły z tego
 * samego (W18). Jednostka bez planu (sprzed podziału na plany) nie ma
 * sąsiadów - licznik liczy wtedy ją samą.
 */
internal class PlanVolumeInput(
    val units: Map<Long, List<PlanItem>>,
    /** Kolejność planu z powtórkami, także z jednostkami z innych planów. */
    val order: List<Long>,
    val freq: PlanVolume.Frequency
) {
    /** Serie na partię; [replaced] podmienia jednostkę na stan ze szkicu. */
    fun weekly(replaced: Pair<Long, List<PlanItem>>? = null): Map<String, Int> =
        PlanVolume.weeklySets(
            PlanVolume.inOrder(if (replaced == null) units else units + replaced, order), freq
        )
}

internal fun loadPlanVolume(context: Context, programId: Long?): PlanVolumeInput {
    val planRepo = PlanRepository(context)
    val order = programId?.let { ProgramRepository(context).order(it).unitIds }.orEmpty()
    val units = order.distinct().associateWith { planRepo.items(it) }
    val now = System.currentTimeMillis()
    val starts = SessionRepository(context)
        .strengthSessionStarts(now - PlanVolume.WINDOW_DAYS * 24 * 60 * 60 * 1000L)
    return PlanVolumeInput(units, order, PlanVolume.frequency(starts, now))
}
