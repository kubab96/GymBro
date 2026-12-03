package pl.gymbro.ui

import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.IconButton
import androidx.compose.runtime.saveable.rememberSaveable
import pl.gymbro.data.TextSearch
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Remove
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.gymbro.data.Food
import pl.gymbro.data.FoodScope
import pl.gymbro.data.Recipe
import pl.gymbro.data.RecipeItem
import pl.gymbro.nutrition.NutritionRepos
import pl.gymbro.nutrition.Recipes

/**
 * Własne dania - całe posiłki złożone z produktów.
 *
 * Projekt: `docs/kalorie.md`, rozdział 7.
 *
 * Danie złożone z kilku produktów wpisuje się raz, a potem jada tygodniami.
 * Bez tego owsianka z pięcioma dodatkami to pięć wpisów przy każdym
 * śniadaniu - i to jest ta liczba dotknięć, przy której dziennik się
 * porzuca.
 *
 * Zapisane danie **nie jest osobnym bytem w dzienniku**: trafia do
 * katalogu jako zwykły wiersz (`FoodSource.RECIPE`) i stamtąd wchodzi do
 * dziennika tą samą drogą, co jogurt z kodem kreskowym. Dzięki temu nie ma
 * drugiej ścieżki do utrzymania - patrz [Recipes.asFood].
 */
@Composable
internal fun MyMealsView(
    repos: NutritionRepos,
    onEdit: (Recipe?) -> Unit,
    onBack: () -> Unit
) {
    var lista by remember { mutableStateOf<List<Recipe>>(emptyList()) }
    var szukaj by rememberSaveable { mutableStateOf("") }
    val widoczne = remember(lista, szukaj) {
        val slowa = TextSearch.words(szukaj)
        // Ta sama reguła co szukanie produktów (`FoodRepository.search`):
        // fragment w dowolnym miejscu nazwy - „erni" znajduje sernik - ale
        // trafienie od początku wyrazu stoi wyżej. Sam `TextSearch.matches`
        // łapał tylko początki wyrazów i danie nie znajdowało się tak jak
        // produkt. W obrębie każdej grupy zostaje kolejność od najnowszego.
        if (slowa.isEmpty()) lista else lista
            .map { it to TextSearch.fold(it.name) }
            .filter { (_, nazwa) -> slowa.all { nazwa.contains(it) } }
            .sortedBy { (_, nazwa) -> if (TextSearch.matches(slowa, nazwa)) 0 else 1 }
            .map { it.first }
    }

    // Skladniki dociagane tutaj, razem z lista, a nie przy rysowaniu
    // wiersza. Przepisow jest kilkanascie, nie tysiace, wiec jedno wejscie
    // na watek bazy wystarcza - a odczyt w remember() wewnatrz wiersza
    // robilby go na watku rysujacym.
    LaunchedEffect(Unit) {
        lista = withContext(Dispatchers.IO) {
            repos.recipes.all().map { it.copy(items = repos.recipes.items(it.id)) }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        // Nowe danie w nagłówku, nie wielkim przyciskiem nad listą: zajmował
        // miejsce dwóch dań, a sięga się po niego raz na tydzień.
        SubScreenHeader(
            "Moje dania",
            if (lista.isEmpty()) "Złożone z produktów" else plural(lista.size, "danie", "dania", "dań"),
            onBack,
            trailing = {
                Button(onClick = { onEdit(null) }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Nowe")
                }
            }
        )

        if (lista.isEmpty()) {
            AppCard(Modifier.padding(top = 12.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IconBadge(Icons.Filled.RestaurantMenu, MaterialTheme.colorScheme.secondary, size = 48)
                    Text(
                        "Złóż pierwsze danie",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    Text(
                        "Owsianka z pięcioma dodatkami albo obiad na cztery dni - " +
                            "wpisujesz raz, potem dopisujesz jednym dotknięciem.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                    )
                    Button(onClick = { onEdit(null) }) { Text("Nowe danie") }
                }
            }
            return@Column
        }

        // Szukanie po nazwie tą samą regułą co produkty: bez ogonków, od
        // początku wyrazu. Klawiatura nie wstaje sama - zwykle wchodzi się
        // tu przewinąć do dania, nie pisać.
        TextLine(
            value = szukaj,
            onValueChange = { szukaj = it },
            placeholder = { Text("Szukaj dania") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = if (szukaj.isEmpty()) null else {
                {
                    IconButton(onClick = { szukaj = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Wyczyść")
                    }
                }
            },
            shape = RoundedCornerShape(12.dp),
            sentences = false,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)
        )

        if (widoczne.isEmpty()) {
            Text(
                "Żadne danie nie pasuje do „${szukaj.trim()}\"",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp, start = 4.dp)
            )
        }

        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(widoczne, key = { "posilek-${it.id}" }) { recipe ->
                MealRow(recipe) { onEdit(recipe) }
            }
        }
    }
}

/**
 * Danie jako karta: nazwa, skład, kalorie na porcję i pasek makro.
 *
 * Kalorie na porcję, nie na sto gramów - danie się nakłada, nie waży.
 * Danie bez podziału pokazuje całość. Skład to nazwy składników w jednej
 * linijce: „4 składniki" nie mówiło, która to owsianka.
 */
@Composable
private fun MealRow(recipe: Recipe, onClick: () -> Unit) {
    val porcje = recipe.portions?.takeIf { it > 1 }
    val calosc = Recipes.totals(recipe.items)
    val porcja = if (porcje != null) calosc.scaled(1.0 / porcje) else calosc
    AppCard(onClick = onClick) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        recipe.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        recipe.items.joinToString(" · ") { it.foodName },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Column(Modifier.padding(start = 12.dp), horizontalAlignment = Alignment.End) {
                    Text(
                        "%.0f".format(porcja.kcal),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (porcje != null) "kcal / porcja" else "kcal / całość",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            MacroBar(porcja, Modifier.padding(top = 12.dp, bottom = 8.dp))
            MacroLegend(
                porcja,
                trailing = if (porcje != null) plural(porcje, "porcja", "porcje", "porcji")
                else "%.0f g".format(Recipes.effectiveWeight(recipe))
            )
        }
    }
}

/**
 * Składanie dania.
 *
 * Waga po ugotowaniu jest tu polem osobnym i **celowo pustym domyślnie**.
 * Sałatka ani koktajl nie zmieniają wagi, więc wymuszanie tam ważenia
 * gotowego dania byłoby uprzykrzaniem; ryż i makaron bez tej liczby kłamią
 * o połowę, bo 100 g suchego ryżu to około 250 g ugotowanego. Puste pole
 * znaczy „suma składników" - patrz [Recipes.effectiveWeight].
 */
@Composable
internal fun MealEditorView(
    repos: NutritionRepos,
    startFrom: Recipe?,
    status: String?,
    favorites: Set<Long>,
    onScan: suspend () -> Food?,
    /** Formularz nowego produktu; zapisany wraca jako wybrany składnik. */
    onNewProduct: suspend () -> Food?,
    onFavorite: (Food) -> Unit,
    onSave: (Recipe) -> Unit,
    onDelete: (Long) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var nazwa by remember { mutableStateOf(startFrom?.name.orEmpty()) }
    // Porcje jako liczba z plusem i minusem, nie pole tekstowe. Jedna porcja
    // to całe danie - tak samo jak brak podziału, więc zapisuje się jako brak.
    val porcjeStart = startFrom?.portions?.takeIf { it > 0 } ?: 1
    var porcje by remember { mutableStateOf(porcjeStart) }
    val skladniki = remember { startFrom?.items.orEmpty().toMutableStateList() }
    var szukanie by remember { mutableStateOf(false) }
    // Produkty składników z porcjami - po to, żeby ilość brzmiała „2 × sztuka",
    // a nie „100 g", i żeby poprawka ilości miała te same jednostki.
    var produkty by remember { mutableStateOf<Map<Long, Food>>(emptyMap()) }
    var poprawiany by remember { mutableStateOf<Pair<Int, Food>?>(null) }
    var pokretloPorcji by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val ids = startFrom?.items.orEmpty().map { it.foodId }.distinct()
        if (ids.isNotEmpty()) {
            produkty = withContext(Dispatchers.IO) {
                ids.mapNotNull { id -> repos.foods.byId(id)?.let { id to it } }.toMap()
            }
        }
    }

    val podglad = Recipe(
        id = startFrom?.id ?: 0,
        name = nazwa,
        cookedG = startFrom?.cookedG,
        portions = porcje.takeIf { it > 1 },
        foodId = startFrom?.foodId,
        items = skladniki.toList()
    )
    val calosc = Recipes.totals(skladniki.toList())
    val porcja = if (porcje > 1) calosc.scaled(1.0 / porcje) else calosc
    // Zapis zablokowany bez nazwy i bez skladnikow, bo jedno i drugie
    // daje wiersz, ktorego nie da sie potem znalezc ani policzyc.
    val mozna = nazwa.isNotBlank() && skladniki.isNotEmpty()

    // Szkic rozni sie od tego, z czym edytor wystartowal. Porownanie, nie
    // flaga "cos dotknieto": dodany i usuniety skladnik to brak zmian.
    val zmienione = nazwa != startFrom?.name.orEmpty() ||
        porcje != porcjeStart ||
        skladniki.toList() != startFrom?.items.orEmpty()
    // Przejscie, ktore czeka na odpowiedz "zapisac czy nie".
    var wychodzenie by remember { mutableStateOf<(() -> Unit)?>(null) }
    // Odpowiedz juz padla. Przejscie na inna zakladke zwija jeszcze Kalorie
    // (licznik reselect opuszczanej zakladki), a FoodScreen pyta wtedy przez
    // ten sam guard - bez tego pytanie wracalo drugi raz, nad Waga.
    var zalatwione by remember { mutableStateOf(false) }
    val pytaj = zmienione && !zalatwione

    /** Wyjscie z dania: od razu, chyba ze szkic ma niezapisane zmiany. */
    fun wyjdz(dalej: () -> Unit) {
        if (pytaj) wychodzenie = dalej else dalej()
    }

    // Wyjscie bez pytania gubilo cale danie: wstecz albo zakladka w polowie
    // skladania i piec wybranych produktow przepadalo po cichu. Pytamy tak
    // samo jak Profil i edytor jednostki - przy strzalce w naglowku, przy
    // systemowym wstecz, przy przejsciu na inna zakladke (LeaveGuard)
    // i przy ponownym dotknieciu Kalorii (FoodScreen idzie przez ten sam guard).
    val guard = LocalLeaveGuard.current
    val pytajTeraz by rememberUpdatedState(pytaj)
    DisposableEffect(guard) {
        guard.ask = { dalej ->
            if (pytajTeraz) {
                wychodzenie = dalej
                true
            } else false
        }
        onDispose { guard.ask = null }
    }
    // Przy wyborze skladnika wstecz obsluguje SkladnikiSearch - wraca do
    // dania, nie wyrzuca z niego.
    ScreenBackHandler(enabled = !szukanie) { wyjdz(onBack) }

    wychodzenie?.let { dalej ->
        UnsavedChangesDialog(
            canSave = mozna,
            onStay = { wychodzenie = null },
            onSave = {
                wychodzenie = null
                zalatwione = true
                onSave(podglad.copy(name = nazwa.trim()))
                dalej()
            },
            onDiscard = {
                wychodzenie = null
                zalatwione = true
                dalej()
            }
        )
    }

    // Wybieranie skladnika zajmuje CALY ekran - nazwa i porcje dania znikaja
    // na ten czas. Pod polami lista produktow miescila dwie pozycje: klawiatura
    // zabiera okolo 1150 pikseli z 2400, a pola dania jeszcze 800.
    if (szukanie) {
        SkladnikiSearch(
            repos = repos,
            dish = nazwa.trim(),
            status = status,
            favorites = favorites,
            onFavorite = onFavorite,
            onScan = onScan,
            onNewProduct = onNewProduct,
            onAdd = { wybrane ->
                wybrane.forEach { p ->
                    skladniki += RecipeItem(
                        foodId = p.food.id,
                        grams = p.grams,
                        foodName = p.food.name,
                        per100 = p.food.per100
                    )
                }
                produkty = produkty + wybrane.associate { it.food.id to it.food }
                szukanie = false
            },
            onBack = { szukanie = false }
        )
        return
    }

    // aboveKeyboard, bo klawiatura podnosi sie tu przy nazwie.
    //
    // Dziala, bo MainActivity wola enableEdgeToEdge() - bez tego okno samo
    // przesuwa zawartosc i te wstawki sa zerowe.
    Column(Modifier.fillMaxSize().aboveKeyboard().padding(horizontal = 14.dp)) {
        // Zapisz w naglowku, jak w Profilu i w edytorze jednostki.
        //
        // Stal na dole, pod lista i podsumowaniem, i przy podniesionej
        // klawiaturze dostawal to, co zostalo z wysokosci ekranu - Zapisz
        // i Usun kurczyly sie do paska wysokiego na palec. Naglowek nie
        // przewija sie i nie dzieli miejsca z niczym.
        SubScreenHeader(
            if (startFrom == null) "Nowe danie" else "Danie",
            null,
            { wyjdz(onBack) },
            trailing = {
                Button(
                    onClick = { onSave(podglad.copy(name = nazwa.trim())) },
                    enabled = mozna
                ) { Text("Zapisz") }
            }
        )

        // Cala reszta w jednej przewijanej liscie, razem z polami.
        //
        // Pola staly nad lista, podsumowanie i przyciski pod nia, a lista
        // brala to, co zostalo. Z klawiatura nie zostawalo nic i to, co
        // stalo pod lista, sciskalo sie zamiast schowac.
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 8.dp, bottom = 16.dp)
        ) {
            // Wynik na samej gorze, nie pod lista skladnikow: to po niego sie
            // tu przychodzi, a przy dziesieciu skladnikach lezal pod ekranem.
            item(key = "wynik") {
                AppCard {
                    Column(Modifier.padding(14.dp)) {
                        if (skladniki.isEmpty()) {
                            Text(
                                "Dodaj składniki - kalorie i makro policzą się same.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    "%.0f".format(porcja.kcal),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (porcje > 1) " kcal / porcja" else " kcal",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 4.dp).weight(1f)
                                )
                                if (porcje > 1) {
                                    Text(
                                        "całe: %.0f kcal".format(calosc.kcal),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }
                            }
                            MacroBar(porcja, Modifier.padding(top = 10.dp, bottom = 8.dp))
                            // Porcja to waga dania podzielona przez liczbe porcji -
                            // patrz [Recipes.portionWeight].
                            MacroLegend(
                                porcja,
                                trailing = Recipes.portionWeight(podglad)
                                    ?.let { "porcja %.0f g".format(it) }
                                    ?: "%.0f g".format(Recipes.effectiveWeight(podglad))
                            )
                        }
                    }
                }
            }

            item(key = "nazwa") {
                TextLine(
                    value = nazwa,
                    onValueChange = { nazwa = it },
                    label = { Text("Nazwa") },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp)
                )
            }

            // "Na ile porcji", nie "waga po ugotowaniu".
            //
            // Pytanie o wage gotowego dania brzmi sensownie, dopoki nie stanie
            // sie nad garnkiem: trzeba go zwazyc, odjac wage garnka i zrobic to
            // przed nalozeniem. "Wychodza z tego cztery obiady" wie sie od razu.
            item(key = "porcje") {
                AppCard {
                    Row(
                        Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Na ile porcji", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (porcje > 1) "Tyle razy to zjesz" else "Całe danie na raz",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        RoundIconButton(
                            Icons.Filled.Remove, "Mniej porcji",
                            onClick = { porcje = (porcje - 1).coerceAtLeast(1) },
                            enabled = porcje > 1
                        )
                        Text(
                            porcje.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier
                                .tap { pokretloPorcji = true }
                                .widthIn(min = 40.dp)
                                .padding(vertical = 8.dp)
                        )
                        RoundIconButton(
                            Icons.Filled.Add, "Więcej porcji",
                            onClick = { porcje = (porcje + 1).coerceAtMost(50) }
                        )
                    }
                }
            }

            item(key = "naglowek") {
                GroupLabel(if (skladniki.isEmpty()) "Składniki" else "Składniki · ${skladniki.size}")
            }

            // Skladniki w jednej karcie, wiersz pod wierszem. Dotkniecie
            // poprawia ilosc - wczesniej dalo sie tylko usunac i dodac od nowa.
            item(key = "skladniki") {
                AppCard {
                    skladniki.forEachIndexed { i, item ->
                        if (i > 0) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val produkt = produkty[item.foodId]
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .tap(RoundedCornerShape(0.dp)) {
                                    scope.launch {
                                        val f = produkt ?: withContext(Dispatchers.IO) { repos.foods.byId(item.foodId) }
                                        if (f != null) {
                                            produkty = produkty + (f.id to f)
                                            poprawiany = i to f
                                        }
                                    }
                                }
                                .padding(start = 14.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                                Text(
                                    item.foodName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    produkt?.let { amountLabel(amountUnits(it), item.grams) }
                                        ?: "%.0f g".format(item.grams),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "%.0f kcal".format(item.per100.scaled(item.grams / 100.0).kcal),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                            androidx.compose.material3.IconButton(onClick = { skladniki.removeAt(i) }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Usuń ${item.foodName}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    if (skladniki.isNotEmpty()) {
                        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .tap(RoundedCornerShape(0.dp)) { szukanie = true }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            "Dodaj składniki",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 10.dp)
                        )
                    }
                }
            }

            // Usun na samym koncu listy, nie obok Zapisz: to rzadka i
            // nieodwracalna czynnosc, a para przyciskow obok siebie zachecala
            // do trafienia w zly.
            if (startFrom != null && startFrom.id > 0) {
                item(key = "usun") {
                    TextButton(
                        onClick = { onDelete(startFrom.id) },
                        modifier = Modifier.fillMaxWidth().padding(top = 20.dp).height(48.dp)
                    ) { Text("Usuń danie", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }

    poprawiany?.let { (i, food) ->
        val item = skladniki.getOrNull(i)
        if (item == null) {
            poprawiany = null
        } else {
            PortionSheet(
                food = food,
                meal = null,
                lastGrams = null,
                startGrams = item.grams,
                confirmLabel = "Zapisz ilość",
                onAdd = { gramy ->
                    skladniki[i] = item.copy(grams = gramy)
                    poprawiany = null
                },
                onDismiss = { poprawiany = null }
            )
        }
    }

    if (pokretloPorcji) {
        NumberEntrySheet(
            title = "Na ile porcji",
            initial = porcje.toDouble(),
            kind = NumberKind.COUNT,
            max = 50.0,
            onDismiss = { pokretloPorcji = false },
            onPick = { porcje = it.toInt().coerceAtLeast(1); pokretloPorcji = false }
        )
    }
}

/**
 * Wybór składników - ten sam ekran, co dodawanie do posiłku ([FoodSearchView]).
 *
 * Była tu osobna, mniejsza wyszukiwarka: dwa filtry, bez ostatnio jedzonych,
 * bez porcji i po jednym produkcie na wejście. Owsianka z pięcioma dodatkami
 * to było pięć wejść i pięć razy szukanie od nowa, a dwa jajka trzeba było
 * przeliczać na gramy w głowie. Teraz działa tak samo jak przy śniadaniu:
 * dotknięcie otwiera okienko porcji, pole z prawej zaznacza z domyślną
 * ilością, a przycisk nad listą dopisuje wszystkie zaznaczone naraz.
 *
 * Domyślna ilość to pierwsza porcja produktu (sztuka, kromka), a nie ostatnia
 * gramatura z dziennika: ta mówi, ile się zjadło na raz, a nie ile idzie do
 * garnka.
 */
@Composable
private fun SkladnikiSearch(
    repos: NutritionRepos,
    dish: String,
    status: String?,
    favorites: Set<Long>,
    onFavorite: (Food) -> Unit,
    onScan: suspend () -> Food?,
    onNewProduct: suspend () -> Food?,
    onAdd: (List<Picked>) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var filtr by remember { mutableStateOf(FoodScope.ALL) }
    var zaznaczone by remember { mutableStateOf<Map<Long, Picked>>(emptyMap()) }
    // Produkt w okienku porcji i to, czy okienko ustawia ilosc w zaznaczeniu.
    var okienko by remember { mutableStateOf<Food?>(null) }
    var doZaznaczenia by remember { mutableStateOf(false) }

    // Wstecz wraca do dania - nie wyrzuca z niego razem ze skladnikami.
    ScreenBackHandler(onBack = onBack)

    // Porcje dociagane dopiero przy wyborze, tak jak przy posilku - lista
    // wynikow ich nie niesie.
    suspend fun pelny(food: Food): Food =
        withContext(Dispatchers.IO) { repos.foods.byId(food.id) } ?: food

    fun otworz(food: Food) {
        scope.launch {
            doZaznaczenia = zaznaczone.isNotEmpty()
            okienko = pelny(food)
        }
    }

    FoodSearchView(
        title = "Składniki",
        subtitle = if (dish.isBlank()) "Dodaj do dania" else "Dodaj do dania: $dish",
        repos = repos,
        // Gdy cos jest juz zaznaczone, dotkniecie ustawia ilosc w zaznaczeniu -
        // dodanie od razu przerwaloby skladanie w polowie, jak przy posilku.
        onPick = { otworz(it) },
        onScan = { scope.launch { onScan()?.let { otworz(it) } } },
        onQuickAdd = null,
        onMyMeals = null,
        onNewDish = null,
        onNewProduct = { scope.launch { onNewProduct()?.let { otworz(it) } } },
        onBack = onBack,
        scope = filtr,
        onScope = { filtr = it },
        favorites = favorites,
        onFavorite = onFavorite,
        selected = zaznaczone,
        onToggle = { food ->
            if (zaznaczone.containsKey(food.id)) {
                zaznaczone = zaznaczone - food.id
            } else {
                scope.launch {
                    val full = pelny(food)
                    val units = amountUnits(full)
                    val gramy = units.getOrNull(1)?.gramsPerUnit ?: 100.0
                    zaznaczone = zaznaczone + (food.id to Picked(full, gramy, amountLabel(units, gramy)))
                }
            }
        },
        // Kolejnosc zaznaczania zostaje kolejnoscia skladnikow.
        onAddSelected = { onAdd(zaznaczone.values.toList()) },
        onClearSelected = { zaznaczone = emptyMap() },
        status = status,
        dishes = false
    )

    okienko?.let { food ->
        val wZaznaczeniu = doZaznaczenia
        PortionSheet(
            food = food,
            meal = null,
            lastGrams = null,
            startGrams = if (wZaznaczeniu) zaznaczone[food.id]?.grams else null,
            confirmLabel = if (wZaznaczeniu) "Zaznacz" else "Dodaj do dania",
            favorite = food.id in favorites,
            onFavorite = { onFavorite(food) },
            onDismiss = { okienko = null; doZaznaczenia = false },
            onAdd = { gramy ->
                val p = Picked(food, gramy, amountLabel(amountUnits(food), gramy))
                okienko = null
                doZaznaczenia = false
                if (wZaznaczeniu) zaznaczone = zaznaczone + (food.id to p)
                else onAdd(listOf(p))
            }
        )
    }
}

private fun skladnikow(n: Int): String = when {
    n == 1 -> "składnik"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "składniki"
    else -> "składników"
}
