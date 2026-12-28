package pl.gymbro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pl.gymbro.data.Equipment
import pl.gymbro.data.GearItem
import pl.gymbro.data.GearLoad
import pl.gymbro.data.Inventory
import pl.gymbro.gym.GearForm
import pl.gymbro.gym.GearWeights
import pl.gymbro.gym.Loading
import pl.gymbro.gym.RangeText
import pl.gymbro.gym.StepChoice

/**
 * Jedna pozycja sprzętu: jak zmienia się na niej ciężar.
 *
 * To, co tu wpisane, idzie do szkicu przy każdej zmianie, a nie przy wyjściu -
 * inaczej zmiana zakładki z tego ekranu gubiłaby ją bez pytania.
 *
 * @param onChange pozycja po zmianie albo null, gdy tego, co wpisane, nie da się
 *   zapisać; powód stoi wtedy na ekranie
 */
@Composable
internal fun GearEditorScreen(
    item: GearItem,
    inventory: Inventory,
    onBack: () -> Unit,
    onChange: (GearItem?) -> Unit,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    footer: @Composable ColumnScope.() -> Unit
) {
    ScreenBackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().aboveKeyboard().padding(horizontal = 14.dp)) {
        SubScreenHeader(item.name, onBack = onBack, trailing = trailing)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            GearFields(item, inventory, onChange)
            Spacer(Modifier.height(18.dp))
            footer()
            Spacer(Modifier.height(20.dp))
        }
    }
}

/**
 * Własny sprzęt, którego nie ma w katalogu.
 *
 * Rodzaj jest potrzebny, bo z niego wynika, czy ciężar podaje się na hantel,
 * czy na całość, i które ćwiczenia pozycja odblokowuje.
 *
 * @param onTyping czy jest tu coś wpisanego, co przepadnie po wyjściu
 */
@Composable
internal fun OwnGearScreen(
    inventory: Inventory,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    onTyping: (Boolean) -> Unit = {},
    onAdd: (GearItem) -> Unit
) {
    ScreenBackHandler(onBack = onBack)
    var kind by remember { mutableStateOf(Equipment.MACHINE) }
    var name by remember { mutableStateOf("") }
    var made by remember { mutableStateOf<GearItem?>(null) }

    Column(modifier.fillMaxSize().aboveKeyboard()) {
        SubScreenHeader("Własny sprzęt", onBack = onBack)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            FieldLabel("Rodzaj")
            ChipRow(
                options = Equipment.entries.filter { it != Equipment.BODYWEIGHT }.map { it to ownKindLabel(it) },
                selected = kind,
                onSelect = {
                    kind = it ?: kind
                    made = if (name.isBlank()) null
                    else GearItem.of(kind).copy(name = name.trim(), isCustom = true)
                },
                allowNone = false
            )
            // Ciężary zaczynają się od nowa przy zmianie rodzaju, nazwa zostaje.
            key(kind) {
                val start = remember { GearItem.of(kind).copy(name = name, isCustom = true) }
                GearFields(start, inventory, onChange = { made = it; onTyping(true) }, onName = { name = it })
            }
            Spacer(Modifier.height(12.dp))
        }
        Button(
            onClick = { made?.let(onAdd) },
            enabled = made != null,
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
        ) { Text("Dodaj sprzęt") }
    }
}

private fun ownKindLabel(e: Equipment): String = if (e == Equipment.MACHINE) "Maszyna" else equipmentName(e)

@Composable
private fun GearFields(
    item: GearItem,
    inventory: Inventory,
    onChange: (GearItem?) -> Unit,
    onName: (String) -> Unit = {}
) {
    // Pola z tego, co było przy wejściu. Odświeżane po każdej zmianie szkicu
    // przepisywałyby „5," na „5" w połowie wpisywania.
    var name by remember(item.id) { mutableStateOf(item.name) }
    var form by remember(item.id) { mutableStateOf(GearForm.of(item, inventory)) }

    fun problem(): String? = if (name.isBlank()) "Wpisz nazwę, żeby zapisać" else form.problem(item)
    fun push() = onChange(if (problem() == null) form.applyTo(item.copy(name = name.trim())) else null)
    fun set(f: GearForm) { form = f; push() }

    Column(Modifier.fillMaxWidth()) {
        // Pozycja z katalogu ma stałą nazwę - po niej i po rodzaju dobierają się ćwiczenia.
        if (item.isCustom) {
            FieldLabel("Nazwa")
            TextLine(
                value = name,
                onValueChange = { name = it; onName(it); push() },
                placeholder = { Text("np. Suwnica przy oknie") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (item.load != GearLoad.NONE) WeightFields(item, form, ::set)

        val zle = problem()
        if (zle != null) {
            Text(
                zle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 14.dp, start = 2.dp)
            )
        } else if (item.load != GearLoad.NONE) {
            val kroki = GearWeights.preview(form.applyTo(item), inventory)
            FieldLabel("Tak pójdzie plus")
            Text(
                kroki.joinToString(" → ") { Loading.fmt(it) } + " ${item.equipment?.weightUnitLabel ?: "kg"}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun WeightFields(item: GearItem, form: GearForm, onForm: (GearForm) -> Unit) {
    GroupLabel("Jak zmienia się ciężar?")
    SettingsGroup {
        StepChoice.entries.forEachIndexed { i, w ->
            SettingsRow(title = w.label, first = i == 0, onClick = { onForm(form.copy(choice = w)) }) {
                PickMark(form.choice == w)
            }
        }
    }

    when (form.choice) {
        StepChoice.CUSTOM -> {
            Spacer(Modifier.height(10.dp))
            form.rows.forEachIndexed { i, r ->
                fun put(nowy: RangeText) = onForm(form.copy(rows = form.rows.toMutableList().also { it[i] = nowy }))
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KgField(r.from, "od", Modifier.weight(1f)) { put(r.copy(from = it)) }
                    KgField(r.to, "do", Modifier.weight(1f)) { put(r.copy(to = it)) }
                    KgField(r.step, "co", Modifier.weight(1f)) { put(r.copy(step = it)) }
                    // Jedyny zakres zostaje - pozycja bez zakresów nie miałaby ciężarów.
                    if (form.rows.size > 1) {
                        IconButton(onClick = { onForm(form.copy(rows = form.rows.filterIndexed { j, _ -> j != i })) }) {
                            Icon(
                                Icons.Filled.Close, contentDescription = "Usuń zakres",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (form.rows.lastOrNull()?.to.isNullOrBlank()) "Puste „do” - bez górnej granicy" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(start = 2.dp)
                )
                TextButton(onClick = { onForm(form.withNextRange()) }) { Text("+ Dodaj zakres") }
            }
        }

        StepChoice.PLATES -> when (item.equipment) {
            Equipment.DUMBBELL_PAIR, Equipment.DUMBBELL_SINGLE -> Unit
            else -> {
                val gryf = item.equipment == Equipment.BARBELL
                Spacer(Modifier.height(10.dp))
                SettingsGroup {
                    SettingsRow(
                        title = if (gryf) "Gryf" else "Bez talerzy waży",
                        subtitle = if (gryf) "masa samego gryfu" else "puste, gdy nie wiesz",
                        first = true
                    ) { KgField(form.bar, null, Modifier.width(110.dp)) { onForm(form.copy(bar = it)) } }
                }
            }
        }

        else -> Unit
    }

    if (form.choice != StepChoice.PLATES) {
        Spacer(Modifier.height(10.dp))
        SettingsGroup {
            SettingsRow(
                title = "Dokładam mały talerzyk", first = true,
                onClick = { onForm(form.copy(smallOn = !form.smallOn)) }
            ) { Switch(checked = form.smallOn, onCheckedChange = { onForm(form.copy(smallOn = it)) }) }
            if (form.smallOn) {
                SettingsRow(title = "Ile waży") {
                    KgField(form.small, null, Modifier.width(110.dp)) { onForm(form.copy(small = it)) }
                }
            }
        }
    }
}

@Composable
private fun KgField(value: String, label: String?, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = label?.let { { Text(it) } },
        // Trzy pola zakresu w jednym rzędzie: „kg" w każdym zjadało miejsce na liczbę.
        suffix = if (label == null) { { Text("kg") } } else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    )
}
