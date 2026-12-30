package pl.gymbro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pl.gymbro.gym.Loading
import pl.gymbro.gym.WeightInput

/**
 * Wybór jednej wartości z przycisków, które się zawijają.
 *
 * Nie [ChipRow]: tamten przewija się w bok i ostatnie przyciski chowają się za
 * krawędzią bez śladu, że tam są. Przy sprzęcie na końcu stoją „Kettlebell"
 * i „Gumy".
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

/** Większego skoku nikt nie robi, a 125 zamiast 1,25 to zgubiony przecinek. */
private const val MAX_STEP_KG = 50.0

/**
 * O ile rośnie ciężar - to samo pole w planie i w formularzu ćwiczenia.
 *
 * Był tu rząd przycisków z najczęstszymi skokami; zagracał kartę, a skok
 * i tak każdy ma swój. Puste pole znaczy „bez skoku".
 *
 * @param step null - bez skoku
 */
@Composable
internal fun StepField(step: Double?, onPick: (Double?) -> Unit) {
    fun napis(v: Double?) = v?.let { Loading.fmt(it) }.orEmpty()
    var text by remember { mutableStateOf(napis(step)) }
    // Skok zmieniony spoza pola (podpowiedź po wyborze partii) wchodzi do niego,
    // ale własny nie: „1," w połowie pisania zamieniłoby się w „1".
    var known by remember { mutableStateOf(step) }
    // Skok z chwili wejścia w pole - do niego wraca błędny wpis.
    var before by remember { mutableStateOf(step) }
    if (step != known) {
        known = step
        before = step
        text = napis(step)
    }
    val wpis = WeightInput.of(text, MAX_STEP_KG)
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            val nowy = WeightInput.step(it, before, MAX_STEP_KG)
            if (nowy != known) {
                known = nowy
                onPick(nowy)
            }
        },
        placeholder = { Text("bez skoku") },
        suffix = { Text("kg") },
        isError = !wpis.ok,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) before = known }
    )
    Text(
        when {
            !wpis.ok -> "Wpisz liczbę od 0,05 do 50"
            wpis.kg != null -> "Tyle dodaje plus na telefonie i zegarku, i o tyle rośnie propozycja po treningu."
            else -> "Puste pole: ciężar nie rośnie z propozycji, rosną powtórzenia."
        },
        style = MaterialTheme.typography.bodySmall,
        color = if (wpis.ok) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(top = 4.dp)
    )
}
