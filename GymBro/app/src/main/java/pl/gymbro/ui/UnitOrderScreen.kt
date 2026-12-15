package pl.gymbro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.gymbro.data.OrderSlot
import pl.gymbro.data.OrderState
import pl.gymbro.data.Plan
import pl.gymbro.data.PlanRepository
import pl.gymbro.data.Program
import pl.gymbro.data.ProgramRepository
import pl.gymbro.gym.UnitOrder

/*
 * Kolejność treningów planu - `.ai/specs/SPEC-003-2026-12-15-kolejnosc-treningow.md`.
 *
 * Karta na ekranie planu pokazuje, gdzie się jest, a zmienia się ją na osobnym
 * ekranie. Pionowa lista zamiast rzędu pigułek: nazwy w rodzaju „Pośladki
 * i tył uda" w pigułkach się nie mieściły.
 */

// ---- Karta na ekranie planu ---------------------------------------------------

/** Ile wierszy widać, zanim dotknie się „Pokaż całą". */
private const val ROWS_SHOWN = 5

@Composable
internal fun OrderCard(
    order: OrderState,
    onSetNext: (position: Int) -> Unit,
    onOpenUnit: (Plan) -> Unit,
    onEdit: () -> Unit
) {
    var all by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<UnitOrder.Row?>(null) }
    val rows = remember(order) { UnitOrder.rows(order.unitIds, order.place.marks) }
    // Okno wokół następnej, nie pierwsze pięć: w długiej kolejności to, co
    // teraz najważniejsze, leżałoby pod „Pokaż całą".
    val nextRow = rows.indexOfFirst { it.mark == UnitOrder.Mark.NEXT }
    val from = (nextRow - 1).coerceIn(0, maxOf(0, rows.size - ROWS_SHOWN))
    val shown = if (all) rows else rows.drop(from).take(ROWS_SHOWN)

    AppCard(Modifier.padding(vertical = 4.dp)) {
        shown.forEachIndexed { i, row ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            OrderRow(row, order.slots[row.first]) { picked = row }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onEdit) { Text("Zmień kolejność") }
            if (rows.size > ROWS_SHOWN) TextButton(onClick = { all = !all }) {
                Text(if (all) "Zwiń" else "Pokaż całą")
            }
        }
    }

    picked?.let { row ->
        // Kolejność mogła się zmienić pod otwartym arkuszem (trening z zegarka).
        val slot = order.slots.getOrNull(row.first) ?: return@let
        val isNext = row.mark == UnitOrder.Mark.NEXT
        val close = { picked = null }
        val open = { close(); onOpenUnit(slot.plan) }
        ActionSheet(
            onDismiss = close,
            icon = Icons.Filled.FitnessCenter,
            tone = MaterialTheme.colorScheme.primary,
            title = slot.plan.name,
            text = if (isNext) "To jest następny trening."
            else "Kolejność pójdzie dalej od tego miejsca.",
            primary = if (isNext) SheetAction("Otwórz jednostkę", onClick = open)
            else SheetAction("Ustaw jako następny") { close(); onSetNext(row.first) },
            secondary = if (isNext) SheetAction("Anuluj", onClick = close)
            else SheetAction("Otwórz jednostkę", onClick = open),
            extra = if (isNext) null else SheetAction("Anuluj", onClick = close)
        )
    }
}

@Composable
private fun OrderRow(row: UnitOrder.Row, slot: OrderSlot, onClick: () -> Unit) {
    val next = row.mark == UnitOrder.Mark.NEXT
    val scheme = MaterialTheme.colorScheme
    val faded = row.mark == UnitOrder.Mark.DONE || row.mark == UnitOrder.Mark.SKIPPED
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (next) Modifier.background(scheme.primaryContainer) else Modifier)
            .tap(RoundedCornerShape(0.dp), onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val (icon, tint) = when (row.mark) {
            UnitOrder.Mark.DONE -> Icons.Filled.Check to scheme.primary
            UnitOrder.Mark.SKIPPED -> Icons.Filled.Remove to scheme.onSurfaceVariant
            UnitOrder.Mark.NEXT -> Icons.Filled.PlayArrow to scheme.primary
            UnitOrder.Mark.AHEAD -> null to scheme.onSurfaceVariant
        }
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            } else Box(Modifier.size(7.dp).clip(CircleShape).background(scheme.outline))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                slot.plan.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (next) FontWeight.Bold else null,
                color = if (faded) scheme.onSurfaceVariant else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sub = listOfNotNull(
                "następny trening".takeIf { next },
                "pominięte".takeIf { row.mark == UnitOrder.Mark.SKIPPED },
                "${row.count} razy z rzędu".takeIf { row.count > 1 },
                "zrobione ${row.done}".takeIf { row.count > 1 && row.done in 1 until row.count },
                slot.fromProgram?.let { "z planu $it" }
            ).joinToString(" · ")
            if (sub.isNotEmpty()) Text(
                sub,
                style = MaterialTheme.typography.bodySmall,
                color = if (next) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant)
    }
}

// ---- Zmiana kolejności --------------------------------------------------------

/**
 * Szkic kolejności, zapisywany przyciskiem - jak jednostka i Profil.
 *
 * Nowe pozycje mają ujemne numery: klucz listy musi być stały, a prawdziwy
 * numer nada baza przy zapisie.
 */
internal class OrderDraft(val program: Program, private val original: List<OrderSlot>, next: OrderSlot?) {
    var slots by mutableStateOf(original)
        private set

    /** Numer pozycji, która jest teraz następna - zostaje nią po przestawieniu. */
    val nextId: Long? = next?.id

    private var temp = -1L

    val dirty: Boolean get() = slots.map { it.id } != original.map { it.id }

    fun move(from: Int, to: Int) {
        slots = slots.moved(from, to)
    }

    /** Ostatniej pozycji nie da się usunąć - plan bez kolejności nie ma „następnego". */
    fun remove(slot: OrderSlot) {
        if (slots.size > 1) slots = slots.filterNot { it.id == slot.id }
    }

    fun add(chosen: List<OrderSlot>) {
        slots = slots + chosen.map { it.copy(id = temp--) }
    }
}

@Composable
internal fun OrderEditorScreen(draft: OrderDraft, onBack: () -> Unit, onSave: () -> Unit) {
    var adding by remember(draft) { mutableStateOf(false) }
    if (adding) {
        AddToOrderScreen(
            program = draft.program,
            onBack = { adding = false },
            onAdd = { draft.add(it); adding = false }
        )
        return
    }

    val list = rememberLazyListState()
    val reorder = rememberReorder(list) { from, to ->
        draft.move(draft.slots.indexOfFirst { it.id == from }, draft.slots.indexOfFirst { it.id == to })
    }

    Column(Modifier.fillMaxSize()) {
        SubScreenHeader(
            title = "Kolejność treningów",
            subtitle = if (draft.dirty) "Niezapisane zmiany" else draft.program.name,
            onBack = onBack
        ) { Button(onClick = onSave, enabled = draft.dirty) { Text("Zapisz") } }
        Text(
            "Przytrzymaj i przesuń albo użyj strzałek.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 6.dp)
        )
        LazyColumn(Modifier.fillMaxWidth().weight(1f), state = list) {
            itemsIndexed(draft.slots, key = { _, s -> s.id }) { i, slot ->
                ReorderItem(reorder, slot.id) {
                    SlotCard(
                        slot = slot,
                        number = i + 1,
                        next = slot.id == draft.nextId,
                        first = i == 0,
                        last = i == draft.slots.lastIndex,
                        only = draft.slots.size == 1,
                        modifier = Modifier.reorderHandle(reorder, slot.id),
                        onMove = { up -> draft.move(i, if (up) i - 1 else i + 1) },
                        onRemove = { draft.remove(slot) }
                    )
                }
            }
        }
        OutlinedButton(
            onClick = { adding = true },
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Text("Dodaj jednostkę", modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp))
        }
    }
}

@Composable
private fun SlotCard(
    slot: OrderSlot,
    number: Int,
    next: Boolean,
    first: Boolean,
    last: Boolean,
    only: Boolean,
    modifier: Modifier,
    onMove: (up: Boolean) -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (next) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "$number",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp)
            )
            // Nazwa w całości, choćby w trzech liniach - tu się ją rozpoznaje.
            Column(Modifier.weight(1f)) {
                Text(slot.plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                val sub = listOfNotNull(
                    "następny trening".takeIf { next },
                    slot.fromProgram?.let { "z planu $it" }
                ).joinToString(" · ")
                if (sub.isNotEmpty()) Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (next) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MoveArrows(first, last, onMove)
            IconButton(onClick = onRemove, enabled = !only) {
                Icon(Icons.Filled.Close, contentDescription = "Zdejmij z kolejności")
            }
        }
    }
}

// ---- Dodawanie ----------------------------------------------------------------

/**
 * Jednostki z plusem i liczbą powtórek, najpierw z tego planu.
 *
 * Wybór zostaje przy przejściu do innych planów i z powrotem - dodaje się
 * go jednym przyciskiem, w kolejności pierwszego dotknięcia.
 */
@Composable
private fun AddToOrderScreen(program: Program, onBack: () -> Unit, onAdd: (List<OrderSlot>) -> Unit) {
    val context = LocalContext.current
    var plans by remember { mutableStateOf<List<Pair<Program, List<Plan>>>>(emptyList()) }
    var others by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<List<Pair<OrderSlot, Int>>>(emptyList()) }

    LaunchedEffect(program.id) {
        plans = withContext(Dispatchers.IO) {
            val planRepo = PlanRepository(context)
            ProgramRepository(context).all().map { it to planRepo.plansOf(it.id) }
        }
    }
    val back = { if (others) others = false else onBack() }
    ScreenBackHandler { back() }

    fun set(slot: OrderSlot, count: Int) {
        val id = slot.plan.id
        chosen = when {
            count <= 0 -> chosen.filterNot { it.first.plan.id == id }
            chosen.any { it.first.plan.id == id } ->
                chosen.map { if (it.first.plan.id == id) it.first to count else it }
            else -> chosen + (slot to count)
        }
    }

    val groups = plans.filter { (p, units) -> (p.id != program.id) == others && units.isNotEmpty() }
    val hasOthers = plans.any { (p, units) -> p.id != program.id && units.isNotEmpty() }
    val total = chosen.sumOf { it.second }

    Column(Modifier.fillMaxSize()) {
        SubScreenHeader(
            title = if (others) "Z innego planu" else "Dodaj do kolejności",
            subtitle = program.name,
            onBack = back
        )
        // Osobne przewijanie dla każdej z dwóch list - wspólne otwierało
        // drugą w połowie.
        val scroll = key(others) { rememberScrollState() }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll)) {
            if (others) Text(
                "To ta sama jednostka, nie kopia - zmiana ćwiczeń będzie widoczna w obu planach.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )
            groups.forEach { (p, units) ->
                if (others) GroupLabel(p.name) else Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    units.forEach { unit ->
                        val slot = OrderSlot(plan = unit, fromProgram = p.name.takeIf { p.id != program.id })
                        val count = chosen.firstOrNull { it.first.plan.id == unit.id }?.second ?: 0
                        PickRow(unit.name, count) { set(slot, it) }
                    }
                }
            }
            if (!others && hasOthers) {
                Spacer(Modifier.height(14.dp))
                ChoiceCard(
                    "Z innego planu", "Jednostka będzie wspólna dla obu planów",
                    selected = false
                ) { others = true }
            }
            Spacer(Modifier.height(16.dp))
        }
        Button(
            onClick = { onAdd(chosen.flatMap { (slot, n) -> List(n) { slot } }) },
            enabled = total > 0,
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
        ) {
            Text(
                if (total == 0) "Dodaj" else "Dodaj " + plural(total, "trening", "treningi", "treningów"),
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun PickRow(name: String, count: Int, onCount: (Int) -> Unit) {
    val chosen = count > 0
    AppCard(accent = if (chosen) MaterialTheme.colorScheme.primary else null) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (chosen) MiniStepper(
                value = "$count",
                onMinus = { onCount(count - 1) },
                onPlus = { if (count < 9) onCount(count + 1) }
            ) else IconButton(onClick = { onCount(1) }) {
                Icon(
                    Icons.Filled.Add, contentDescription = "Dodaj $name",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
