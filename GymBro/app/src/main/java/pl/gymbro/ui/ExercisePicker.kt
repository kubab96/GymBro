package pl.gymbro.ui

import android.database.sqlite.SQLiteConstraintException
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.gymbro.data.Equipment
import pl.gymbro.data.Exercise
import pl.gymbro.data.ExerciseRepository
import pl.gymbro.data.Seed
import pl.gymbro.data.TextSearch
import pl.gymbro.gym.MuscleMap
import pl.gymbro.gym.exerciseMissing

/**
 * Dodawanie ćwiczeń do jednostki - cały ekran, nie okno.
 *
 * Wzorowane na Hevy: zaznaczasz kilka ćwiczeń i dodajesz je jednym
 * przyciskiem. Okno dialogowe z poprzedniej wersji dodawało jedno ćwiczenie
 * na raz i zamykało się po każdym - sześć ćwiczeń to było sześć wejść, sześć
 * wyszukiwań i lista oglądana przez szparę na trzy wiersze.
 *
 * Kolejność zaznaczania jest kolejnością w jednostce: kto klika „przysiad,
 * potem wyciskanie", chce je w tej kolejności, a nie alfabetycznie.
 */
@Composable
internal fun ExercisePickerScreen(
    /** Ćwiczenia, które już są w jednostce - do podpisu, nie do blokady. */
    alreadyIn: Set<Long>,
    onBack: () -> Unit,
    onAdd: (List<Exercise>) -> Unit
) {
    ScreenBackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { ExerciseRepository(context) }

    var all by remember { mutableStateOf<List<Exercise>>(emptyList()) }
    var unused by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var saving by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf<List<Long>>(emptyList()) }
    // Formularz ćwiczenia: null - zamknięty; Exercise z id 0 - nowe.
    var form by remember { mutableStateOf<Exercise?>(null) }

    suspend fun reload() {
        val loaded = withContext(Dispatchers.IO) { repo.all() to repo.unusedIds() }
        // Polski porządek alfabetu, nie bajtowy z SQLite: tam „Ściąganie"
        // i „Łydki" lądowały na samym końcu, za „Zwisem".
        val collator = java.text.Collator.getInstance(java.util.Locale("pl", "PL"))
        all = loaded.first.sortedWith { a, b -> collator.compare(a.name, b.name) }
        unused = loaded.second
    }
    LaunchedEffect(Unit) { reload() }

    val editing = form
    if (editing != null) {
        ExerciseFormScreen(
            existing = editing.takeIf { it.id != 0L },
            taken = all.filter { it.id != editing.id }.mapTo(mutableSetOf()) { it.name },
            saving = saving,
            canDelete = editing.id in unused,
            onBack = { form = null },
            onSave = { saved ->
                // Drugie dotknięcie w trakcie zapisu wstawiałoby to samo jeszcze raz.
                if (!saving) scope.launch {
                    saving = true
                    val id = withContext(Dispatchers.IO) {
                        // Nazwa zajęta w międzyczasie: świeża lista powie to na
                        // formularzu, zamiast wywrócić aplikację razem z jednostką.
                        runCatching { repo.save(saved) }
                            .onFailure { if (it !is SQLiteConstraintException) throw it }
                            .getOrNull()
                    }
                    saving = false
                    reload()
                    if (id == null) return@launch
                    // Świeżo utworzone od razu zaznaczone - po to się je tworzyło.
                    if (saved.id == 0L && id > 0 && id !in picked) picked = picked + id
                    form = null
                    Refresh.bump()
                }
            },
            onDelete = {
                scope.launch {
                    withContext(Dispatchers.IO) { repo.delete(editing.id) }
                    picked = picked - editing.id
                    reload()
                    form = null
                }
            }
        )
        return
    }

    val words = remember(query) { TextSearch.words(query) }
    val visible = all.filter { e ->
        (muscle == null || e.muscleGroup.equals(muscle, ignoreCase = true)) &&
            TextSearch.matches(
                words,
                TextSearch.fold(e.name + " " + e.muscleGroup + " " + equipmentName(e.equipment))
            )
    }
    val byId = remember(all) { all.associateBy { it.id } }

    // imePadding: przy wpisywaniu klawiatura przykrywałaby dolny przycisk
    // „Dodaj" - dokładnie ten, którego się wtedy szuka.
    Column(Modifier.fillMaxSize().imePadding()) {
        StepHeader("Dodaj ćwiczenia", 0, 1, onBack)
        SearchField(
            value = query,
            onChange = { query = it },
            placeholder = "Szukaj: nazwa, partia, sprzęt"
        )
        ChipRow(
            options = MuscleMap.GROUPS.map { it to it },
            selected = muscle,
            onSelect = { muscle = it }
        )
        Text(
            plural(visible.size, "ćwiczenie", "ćwiczenia", "ćwiczeń") +
                if (picked.isNotEmpty()) " · zaznaczone: ${picked.size}" else "",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
        )

        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(visible, key = { it.id }) { e ->
                val order = picked.indexOf(e.id)
                ExerciseRow(
                    exercise = e,
                    order = order,
                    inUnit = e.id in alreadyIn,
                    onToggle = {
                        picked = if (order >= 0) picked - e.id else picked + e.id
                    },
                    onEdit = { form = e }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            }
            if (visible.isEmpty()) {
                item {
                    Text(
                        "Nic nie pasuje. Zmień szukanie albo utwórz własne ćwiczenie.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(vertical = 14.dp)
                    )
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { form = Exercise(name = "", equipment = Equipment.BARBELL, muscleGroup = "") },
                modifier = Modifier.weight(1f)
            ) { Text("+ Nowe ćwiczenie") }
            Button(
                onClick = { onAdd(picked.mapNotNull { byId[it] }) },
                enabled = picked.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) { Text(if (picked.isEmpty()) "Dodaj" else "Dodaj (${picked.size})") }
        }
    }
}

/**
 * Wiersz ćwiczenia z kółkiem wyboru.
 *
 * Kółko pokazuje numer zaznaczenia, nie sam ptaszek: od razu widać, w jakiej
 * kolejności ćwiczenia trafią do jednostki.
 */
@Composable
private fun ExerciseRow(
    exercise: Exercise,
    order: Int,
    inUnit: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit
) {
    val selected = order >= 0
    Row(
        Modifier
            .fillMaxWidth()
            .tap(onClick = onToggle)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .then(
                    if (selected) Modifier.background(MaterialTheme.colorScheme.primary)
                    else Modifier.border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Text(
                    "${order + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(exercise.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                exercise.muscleGroup + " · " + equipmentName(exercise.equipment).lowercase() +
                    if (inUnit) " · już w tej jednostce" else "",
                style = MaterialTheme.typography.bodySmall,
                color = if (inUnit) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text("Edytuj", style = MaterialTheme.typography.labelMedium)
        }
    }
}

/**
 * Ćwiczenie w bibliotece: nowe albo poprawiane - cały ekran.
 *
 * Jeden formularz na oba przypadki, bo pola są te same, a dwa osobne
 * rozjechałyby się przy pierwszej zmianie. Poprawianie istnieje, bo literówka
 * w nazwie albo źle wybrany sprzęt wymagały dawniej skasowania - czego przy
 * ćwiczeniu z historią nie wolno zrobić.
 *
 * Kasować wolno wyłącznie to, czego nie trzyma żaden plan ani historia:
 * ćwiczenie usunięte spod zapisanych serii zostawiłoby je bez nazwy i partii.
 */
@Composable
internal fun ExerciseFormScreen(
    existing: Exercise?,
    /** Nazwy pozostałych ćwiczeń. */
    taken: Set<String>,
    saving: Boolean,
    canDelete: Boolean,
    onBack: () -> Unit,
    onSave: (Exercise) -> Unit,
    onDelete: () -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var muscle by remember { mutableStateOf(existing?.muscleGroup ?: "") }
    var equipment by remember { mutableStateOf(existing?.equipment) }
    var step by remember { mutableStateOf(existing?.stepKg) }
    var confirmDelete by remember { mutableStateOf(false) }

    /**
     * Podpowiedź skoku idzie za partią i rodzajem, dopóki nikt jej nie ruszył.
     *
     * Ruszony znaczy inny niż podpowiedź dla poprzedniego wyboru - także
     * wyczyszczony. Skok wpisany ręką nie może zniknąć przy poprawce partii.
     */
    fun pick(m: String = muscle, e: Equipment? = equipment) {
        fun podpowiedz(p: String, r: Equipment?) = r?.let { Seed.stepFor(name.trim(), it, p) }
        if (step == podpowiedz(muscle, equipment)) step = podpowiedz(m, e)
        muscle = m
        equipment = e
    }

    ScreenBackHandler(onBack = onBack)

    // Pole skoku stoi nisko: bez pustego pasa nad klawiaturą, który zostawia imePadding.
    Column(Modifier.fillMaxSize().aboveKeyboard()) {
        StepHeader(if (existing == null) "Nowe ćwiczenie" else "Popraw ćwiczenie", 0, 1, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            TextLine(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nazwa") },
                modifier = Modifier.fillMaxWidth()
            )

            FieldLabel("Partia")
            TextLine(
                value = muscle,
                onValueChange = { pick(m = it) },
                modifier = Modifier.fillMaxWidth()
            )
            ChipRow(
                options = MuscleMap.GROUPS.map { it to it },
                selected = MuscleMap.GROUPS.firstOrNull { it.equals(muscle.trim(), true) },
                onSelect = { pick(m = it ?: "") }
            )
            // Ostrzeżenie dopiero przy wpisanej, nieznanej partii - przy
            // pustym polu byłoby pouczaniem, zanim ktokolwiek coś zrobił.
            if (muscle.isNotBlank() && MuscleMap.regionsOf(muscle).isEmpty()) {
                Text(
                    "Tej partii nie ma na sylwetce - ćwiczenie się zapisze, " +
                        "ale nie zaświeci się na mapie mięśni.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            FieldLabel("Na czym robisz?")
            ChipFlow(
                options = Equipment.entries.map { it to equipmentName(it) },
                selected = equipment,
                onSelect = { pick(e = it) }
            )

            // Przy masie ciała i gumach pytanie o skok nie ma sensu.
            if (equipment?.hasOwnWeight == true) {
                FieldLabel("Skok ciężaru")
                StepField(step) { step = it }
            }

            if (existing != null && canDelete) {
                Spacer(Modifier.height(18.dp))
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Usuń z biblioteki", color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        val brak = exerciseMissing(name, equipment, taken)
        if (brak != null) {
            Text(
                brak,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        Button(
            onClick = {
                val e = equipment ?: return@Button
                onSave(
                    (existing ?: Exercise(name = "", equipment = e, muscleGroup = "", isCustom = true)).copy(
                        name = name.trim(),
                        equipment = e,
                        muscleGroup = muscle.trim().ifEmpty { "inne" },
                        stepKg = step.takeIf { e.hasOwnWeight }
                    )
                )
            },
            enabled = brak == null && !saving,
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
        ) { Text(if (existing == null) "Utwórz ćwiczenie" else "Zapisz zmiany") }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Usunąć ćwiczenie?") },
            text = {
                Text(
                    "${existing.name} zniknie z biblioteki. Nie ma go w żadnym planie " +
                        "ani w zapisanym treningu, więc nic poza tym nie ucierpi."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Usuń", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Anuluj") } }
        )
    }
}
