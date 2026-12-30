package pl.gymbro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.gymbro.data.DEFAULT_STEP_KG
import pl.gymbro.gym.Loading

/**
 * Wybór jednej wartości z przycisków, które się zawijają.
 *
 * Nie [ChipRow]: tamten przewija się w bok i ostatnie przyciski chowają się za
 * krawędzią bez śladu, że tam są. Przy sprzęcie i skoku właśnie na końcu stoją
 * „Masa ciała" i „bez skoku".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChipFlow(options: List<Pair<T, String>>, selected: T?, onSelect: (T) -> Unit) {
    val pad = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
    FlowRow(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { (value, label) ->
            if (value == selected) {
                Button(onClick = {}, contentPadding = pad) { Text(label, style = MaterialTheme.typography.labelLarge) }
            } else {
                OutlinedButton(onClick = { onSelect(value) }, contentPadding = pad) {
                    Text(label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** Najczęstsze skoki; reszta przez „wpisz...". */
private val COMMON_STEPS = listOf(1.25, 2.5, 5.0)

private const val NO_STEP = 0.0
private const val TYPE_STEP = -1.0

/**
 * O ile rośnie ciężar - ten sam wybór w planie i w formularzu ćwiczenia.
 *
 * @param title nagłówek arkusza, gdy skok się wpisuje
 * @param step null - bez skoku
 */
@Composable
internal fun StepPicker(title: String, step: Double?, onPick: (Double?) -> Unit) {
    var typing by remember { mutableStateOf(false) }
    if (typing) {
        NumberEntrySheet(
            title = title, initial = step ?: DEFAULT_STEP_KG,
            kind = NumberKind.WEIGHT, unit = "kg", max = 50.0,
            onDismiss = { typing = false },
            onPick = { onPick(it); typing = false }
        )
    }
    val kroki = (COMMON_STEPS + listOfNotNull(step)).distinct().sorted()
    ChipFlow(
        options = kroki.map { it to Loading.fmt(it) } + listOf(TYPE_STEP to "wpisz...", NO_STEP to "bez skoku"),
        selected = step ?: NO_STEP,
        onSelect = {
            when (it) {
                TYPE_STEP -> typing = true
                NO_STEP -> onPick(null)
                else -> onPick(it)
            }
        }
    )
    Text(
        if (step != null) "Tyle dodaje plus na telefonie i zegarku, i o tyle rośnie propozycja po treningu."
        else "Bez skoku aplikacja nie zaproponuje większego ciężaru, tylko więcej powtórzeń.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp)
    )
}
