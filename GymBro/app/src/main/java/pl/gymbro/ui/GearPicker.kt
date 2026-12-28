package pl.gymbro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.SportsGymnastics
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pl.gymbro.data.Gear
import pl.gymbro.data.GearDraft
import pl.gymbro.data.GearGroup
import pl.gymbro.data.GearItem
import pl.gymbro.data.TextSearch
import pl.gymbro.data.gearSearchText
import pl.gymbro.gym.weightsLabel

/**
 * Dział sprzętu: karta z nagłówkiem, który ją zwija.
 *
 * Pełna siłownia to ponad czterdzieści pozycji. Zwinięte działy pozwalają
 * dojść do talerzy pod spodem bez przewijania przez wszystkie maszyny.
 */
@Composable
internal fun GearGroupCard(
    group: GearGroup,
    items: List<GearItem>,
    /** Liczba obok nazwy działu. */
    count: Int = items.size,
    open: Boolean,
    onToggle: () -> Unit,
    row: @Composable (GearItem) -> Unit
) {
    SettingsGroup(Modifier.padding(vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().tap(onClick = onToggle).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                group.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (count > 0) {
                Text(
                    "$count",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            Icon(
                if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (open) "Zwiń" else "Rozwiń",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (open) items.forEach { row(it) }
    }
}

/** Znak wyboru przy wierszu. */
@Composable
internal fun PickMark(on: Boolean) {
    Icon(
        if (on) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
        contentDescription = if (on) "Zaznaczone" else null,
        tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    )
}

/**
 * Lista sprzętu z szukaniem i zwijanymi działami - jedna dla katalogu, dla
 * „Na czym robisz?" i dla zamiennika przy usuwaniu.
 *
 * Trzy osobne listy rozjechałyby się w szukaniu: w jednej „lydki" znajdowałyby
 * maszynę, w drugiej już nie.
 */
@Composable
private fun ColumnScope.GearList(
    items: List<GearItem>,
    picked: Set<Long>,
    barKg: Double,
    onTap: (GearItem) -> Unit,
    empty: String,
    /** Pozycja pokazana już w [head] - w dziale staje dopiero przy szukaniu, gdy góry nie ma. */
    skipInGroups: Long? = null,
    head: (@Composable () -> Unit)? = null,
    tail: (@Composable () -> Unit)? = null
) {
    var query by remember { mutableStateOf("") }
    var closed by remember { mutableStateOf<Set<GearGroup>>(emptySet()) }
    val teksty = remember(items) { items.associate { it.id to TextSearch.fold(gearSearchText(it)) } }
    val words = remember(query) { TextSearch.words(query) }
    val visible = items.filter { TextSearch.matches(words, teksty[it.id].orEmpty()) }
    val szukam = query.isNotBlank()

    SearchField(query, { query = it }, "Szukaj: ławka, wyciąg, łydki")
    LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
        // Zestawy i masa ciała przewijają się razem z listą. Stojąc na sztywno
        // nad polem szukania, przy otwartej klawiaturze zostawiały liście
        // miejsce na jeden wiersz.
        if (head != null && !szukam) item(key = "gora") { head() }
        GearGroup.entries.forEach { group ->
            val wGrupie = visible.filter { it.kind.group == group && (szukam || it.id != skipInGroups) }
            if (wGrupie.isEmpty()) return@forEach
            item(key = "g-" + group.name) {
                GearGroupCard(
                    group = group, items = wGrupie,
                    count = wGrupie.count { it.id in picked },
                    // Trafienie schowane w zwiniętym dziale wyglądałoby jak brak wyniku.
                    open = szukam || group !in closed,
                    onToggle = { closed = if (group in closed) closed - group else closed + group }
                ) { g ->
                    SettingsRow(title = g.name, subtitle = g.weightsLabel(barKg), onClick = { onTap(g) }) {
                        PickMark(g.id in picked)
                    }
                }
            }
        }
        if (visible.isEmpty()) {
            item(key = "pusto") {
                Text(
                    empty,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        }
        if (tail != null) item(key = "koniec") { tail() }
        item(key = "dol") { Spacer(Modifier.height(8.dp)) }
    }
}

/** Wejście do własnej pozycji - na końcu katalogu, bo sięga się po nią, gdy nic nie pasuje. */
@Composable
private fun OwnGearCard(onClick: () -> Unit) {
    AppCard(Modifier.padding(vertical = 8.dp), onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Filled.Add)
            Column(Modifier.padding(start = 12.dp)) {
                Text("Własny sprzęt", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Nie ma go na liście? Nazwij go i ustaw ciężary.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Katalog sprzętu w Profilu - cały ekran, jak „lokalizacja" w Fitbodzie.
 *
 * Gotowe zestawy na górze zaznaczają typowy komplet jednym dotknięciem,
 * a lista pod spodem pozwala go dopiąć. Zestaw dokłada pozycje, nie zastępuje
 * zaznaczonych: kto ma domową siłownię i do tego kettlebell, dotyka zestawu
 * i nie traci kettlebella.
 *
 * Każde dotknięcie idzie od razu do szkicu Profilu. Zaznaczenia trzymane tutaj
 * do „Gotowe" ginęły po cichu przy zmianie zakładki, bo Profil nie wiedział,
 * że jest o co pytać.
 */
@Composable
internal fun GearCatalogScreen(
    draft: GearDraft,
    barKg: Double,
    onChange: (GearDraft) -> Unit,
    onBack: () -> Unit,
    onOwn: () -> Unit
) {
    ScreenBackHandler(onBack = onBack)
    val items = draft.items.filter { it.kind.selectable }
    val picked = draft.owned.mapTo(mutableSetOf()) { it.id }

    Column(Modifier.fillMaxSize().aboveKeyboard().padding(horizontal = 14.dp)) {
        SubScreenHeader("Dodaj sprzęt", onBack = onBack) {
            TextButton(onClick = { onChange(draft.mark(picked, false)) }, enabled = picked.isNotEmpty()) {
                Text("Wyczyść")
            }
        }
        GearList(
            items = items, picked = picked, barKg = barKg,
            onTap = { onChange(draft.mark(setOf(it.id), !it.owned)) },
            empty = "Nic takiego na liście. Spróbuj innego słowa albo dodaj własny sprzęt.",
            head = {
                Presets(draft.ownedKinds) { kinds, on ->
                    onChange(draft.mark(items.filter { !it.isCustom && it.kind in kinds }.map { it.id }.toSet(), on))
                }
            },
            tail = { OwnGearCard(onOwn) }
        )
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            Text(
                "Gotowe · " + plural(picked.size, "pozycja", "pozycje", "pozycji"),
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
}

/**
 * Wybór jednej pozycji: „Na czym robisz?" w formularzu ćwiczenia, katalog pod
 * „+ Dodaj sprzęt" i zamiennik przy usuwaniu.
 *
 * @param onAdd „+ Dodaj sprzęt" na dole; bez niego przycisku nie ma
 * @param onOwn „Własny sprzęt" na końcu listy
 */
@Composable
internal fun GearChoiceScreen(
    title: String,
    items: List<GearItem>,
    selected: Long?,
    barKg: Double,
    modifier: Modifier = Modifier,
    note: String? = null,
    onBack: () -> Unit,
    onAdd: (() -> Unit)? = null,
    onOwn: (() -> Unit)? = null,
    onPick: (GearItem) -> Unit
) {
    ScreenBackHandler(onBack = onBack)
    // Masa ciała osobno, na samej górze: to równoprawny wybór, a w dziale
    // „Drążki, poręcze, taśmy" szukałoby się jej na końcu listy.
    val body = items.firstOrNull { it.kind == Gear.BODYWEIGHT }
    Column(modifier.fillMaxSize().aboveKeyboard()) {
        SubScreenHeader(title, onBack = onBack)
        GearList(
            items = items, picked = setOfNotNull(selected), barKg = barKg, onTap = onPick,
            empty = "Nic takiego na liście. Spróbuj innego słowa.",
            head = {
                Column {
                    if (note != null) {
                        Text(
                            note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    if (body != null) {
                        AppCard(Modifier.padding(vertical = 4.dp), onClick = { onPick(body) }) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconBadge(Icons.Filled.SportsGymnastics)
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(body.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "bez ciężaru",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                PickMark(body.id == selected)
                            }
                        }
                    }
                }
            },
            tail = onOwn?.let { { OwnGearCard(it) } },
            skipInGroups = body?.id
        )
        if (onAdd != null) {
            OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Text("+ Dodaj sprzęt")
            }
        }
    }
}

/** Ikona zestawu - po nazwie, bo zestawy to pary w [Gear.PRESETS]. */
private fun presetIcon(name: String): ImageVector = when {
    name.contains("Domowa") -> Icons.Filled.Home
    name.contains("osiedlowa") -> Icons.Filled.Apartment
    name.contains("Drążek") -> Icons.Filled.SportsGymnastics
    name.contains("Kettlebell") -> Icons.Filled.SportsMartialArts
    else -> Icons.Filled.FitnessCenter
}

/**
 * Gotowe zestawy, po dwa w rzędzie.
 *
 * Siatka z rzędów, nie przewijany pasek: przy pięciu zestawach w jednym
 * rzędzie dwa ostatnie leżały za krawędzią i nikt nie wiedział, że są.
 */
@Composable
private fun Presets(picked: Set<Gear>, onChange: (Set<Gear>, Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            "Zaznacz, co masz. Plany i ćwiczenia dobiorę do tego - bez stojaków " +
                "nie zaproponuję przysiadu ze sztangą, bez drążka podciągania.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp)
        )
        GroupLabel("Gotowe zestawy")
        Gear.PRESETS.chunked(2).forEach { rzad ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rzad.forEach { (name, gear) ->
                    val zawarty = picked.containsAll(gear)
                    AppCard(
                        Modifier.weight(1f).padding(vertical = 4.dp),
                        accent = if (zawarty) MaterialTheme.colorScheme.primary else null,
                        onClick = { onChange(gear, !zawarty) }
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBadge(presetIcon(name), size = 32)
                                Spacer(Modifier.weight(1f))
                                if (zawarty) {
                                    Icon(
                                        Icons.Filled.CheckCircle, contentDescription = "Dodany",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Text(
                                name,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            Text(
                                plural(gear.size, "pozycja", "pozycje", "pozycji"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                // Nieparzysty ostatni rząd: pusta połowa, żeby karta nie
                // rozciągała się na całą szerokość.
                if (rzad.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
