package pl.gymbro.ui

import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
        SubScreenHeader("Moje dania", "Złożone z produktów, dopisywane jednym dotknięciem", onBack)

        Button(
            onClick = { onEdit(null) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).height(50.dp)
        ) { Text("Nowe danie", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) }

        if (lista.isEmpty()) {
            Text(
                "Nie masz jeszcze własnych dań. Złóż jedno z produktów, " +
                    "a potem dopisuj go jednym dotknięciem.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(lista, key = { "posilek-${it.id}" }) { recipe ->
                MealRow(recipe) { onEdit(recipe) }
            }
        }
    }
}

/** Danie jako karta - nazwa, skład w pigułkach i kalorie na porcję albo na 100 g. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun MealRow(recipe: Recipe, onClick: () -> Unit) {
    val per100 = Recipes.per100(recipe)
    AppCard(Modifier.padding(vertical = 4.dp), onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(androidx.compose.material.icons.Icons.Filled.RestaurantMenu, MaterialTheme.colorScheme.secondary)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    recipe.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
                androidx.compose.foundation.layout.FlowRow(
                    Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TagPill("${recipe.items.size} ${skladnikow(recipe.items.size)}")
                    TagPill("%.0f g".format(Recipes.effectiveWeight(recipe)))
                    recipe.portions?.takeIf { it > 0 }?.let { TagPill(plural(it, "porcja", "porcje", "porcji")) }
                }
            }
            Text(
                if (per100 == null) "-" else "%.0f".format(per100.kcal),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )
            Text(
                " kcal\n/100 g",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
    onSave: (Recipe) -> Unit,
    onDelete: (Long) -> Unit,
    onBack: () -> Unit
) {
    var nazwa by remember { mutableStateOf(startFrom?.name.orEmpty()) }
    var porcje by remember {
        mutableStateOf(startFrom?.portions?.takeIf { it > 0 }?.toString().orEmpty())
    }
    val skladniki = remember { startFrom?.items.orEmpty().toMutableStateList() }
    var szukanie by remember { mutableStateOf(false) }

    val podglad = Recipe(
        id = startFrom?.id ?: 0,
        name = nazwa,
        cookedG = startFrom?.cookedG,
        portions = porcje.trim().toIntOrNull()?.takeIf { it > 0 },
        foodId = startFrom?.foodId,
        items = skladniki.toList()
    )
    val per100 = Recipes.per100(podglad)
    val calosc = Recipes.totals(skladniki.toList())
    // Zapis zablokowany bez nazwy i bez skladnikow, bo jedno i drugie
    // daje wiersz, ktorego nie da sie potem znalezc ani policzyc.
    val mozna = nazwa.isNotBlank() && skladniki.isNotEmpty()

    // aboveKeyboard, bo klawiatura jest tu podniesiona przez wiekszosc czasu -
    // nazwa, gramatura i szukanie skladnika to trzy pola tekstowe pod rzad.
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
            "Składniki, porcje i kalorie",
            onBack,
            trailing = if (szukanie) null else {
                {
                    Button(
                        onClick = { onSave(podglad.copy(name = nazwa.trim())) },
                        enabled = mozna
                    ) { Text("Zapisz") }
                }
            }
        )

        // Wybieranie skladnika zajmuje CALY ekran - nazwa i waga dania
        // znikaja na ten czas.
        //
        // Stalo to nizej, pod obydwoma polami, i lista produktow miescila
        // wtedy dwie pozycje. Rachunek jest prosty: klawiatura zabiera
        // okolo 1150 pikseli z 2400, a tytul plus dwa pola plus naglowek
        // i wyszukiwarka zjadaja z reszty jeszcze 800. Na liste zostawalo
        // tyle, co nic - a przy wybieraniu produktu nazwa dania i tak nie
        // jest do niczego potrzebna.
        if (szukanie) {
            SkladnikPicker(
                repos = repos,
                status = status,
                favorites = favorites,
                onScan = onScan,
                onPick = { food, gramy ->
                    skladniki += RecipeItem(
                        foodId = food.id,
                        grams = gramy,
                        foodName = food.name,
                        per100 = food.per100
                    )
                    szukanie = false
                },
                onBack = { szukanie = false }
            )
            return@Column
        }

        // Cala reszta w jednej przewijanej liscie, razem z polami.
        //
        // Pola staly nad lista, podsumowanie i przyciski pod nia, a lista
        // brala to, co zostalo. Z klawiatura nie zostawalo nic i to, co
        // stalo pod lista, sciskalo sie zamiast schowac.
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            item(key = "pola") {
                TextLine(
                    value = nazwa,
                    onValueChange = { nazwa = it },
                    label = { Text("Nazwa") },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                )

                // "Na ile porcji", nie "waga po ugotowaniu".
                //
                // Pytanie o wage gotowego dania brzmi sensownie, dopoki nie
                // stanie sie nad garnkiem: trzeba go zwazyc, odjac wage garnka
                // i zrobic to przed nalozeniem. "Wychodza z tego cztery obiady"
                // wie sie od razu, bez wagi kuchennej. Porcja to waga dania
                // podzielona przez te liczbe - patrz [Recipes.portionWeight].
                OutlinedTextField(
                    value = porcje,
                    onValueChange = { porcje = it.filter(Char::isDigit) },
                    label = { Text("Na ile porcji (opcjonalnie)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                )

                OutlinedButton(
                    onClick = { szukanie = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Dodaj składnik") }

                Spacer(Modifier.height(6.dp))
            }

            items(skladniki.size, key = { "skladnik-$it" }) { i ->
                val item = skladniki[i]
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.foodName, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "%.0f g · %.0f kcal".format(
                                item.grams,
                                item.per100.scaled(item.grams / 100.0).kcal
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { skladniki.removeAt(i) }) { Text("Usuń") }
                }
            }

            if (skladniki.isNotEmpty()) {
                item(key = "suma") {
                    AppCard(Modifier.padding(vertical = 6.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                "Całe danie: %.0f kcal · B %.0f · W %.0f · T %.0f".format(
                                    calosc.kcal, calosc.proteinG, calosc.carbsG, calosc.fatG
                                ),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            // Porcja na wierzchu, nad wartosciami na sto gramow:
                            // jesli podzieliles danie, to wlasnie porcja jest tym,
                            // co faktycznie nakladasz, a sto gramow to przelicznik.
                            Recipes.portionWeight(podglad)?.let { waga ->
                                val porcja = per100?.scaled(waga / 100.0)
                                if (porcja != null) {
                                    Text(
                                        "Porcja (%.0f g): %.0f kcal · B %.0f · W %.0f · T %.0f".format(
                                            waga, porcja.kcal, porcja.proteinG,
                                            porcja.carbsG, porcja.fatG
                                        ),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                            per100?.let {
                                Text(
                                    "Na 100 g: %.0f kcal · B %.0f · W %.0f · T %.0f".format(
                                        it.kcal, it.proteinG, it.carbsG, it.fatG
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Usun na samym koncu listy, nie obok Zapisz: to rzadka i
            // nieodwracalna czynnosc, a para przyciskow obok siebie zachecala
            // do trafienia w zly.
            if (startFrom != null && startFrom.id > 0) {
                item(key = "usun") {
                    OutlinedButton(
                        onClick = { onDelete(startFrom.id) },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp)
                    ) { Text("Usuń danie", color = MaterialTheme.colorScheme.error) }
                }
            }
            item(key = "dol") { Spacer(Modifier.height(16.dp)) }
        }
    }
}

/**
 * Wybór składnika: produkt i jego gramatura.
 *
 * Osobna, mniejsza wyszukiwarka zamiast [FoodSearchView]: tamta zna posiłek
 * dnia, zaznaczanie kilku naraz i szybki wpis, a tutaj żadna z tych rzeczy
 * nie ma sensu - dokładasz pozycję do dania, nie do dziennika. Filtry są dwa,
 * wszystkie i ulubione: danie składa się z produktów, więc filtr dań byłby
 * tu trzecim przyciskiem do niczego.
 */
@Composable
private fun ColumnScope.SkladnikPicker(
    repos: NutritionRepos,
    status: String?,
    favorites: Set<Long>,
    onScan: suspend () -> Food?,
    onPick: (Food, Double) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var filtr by remember { mutableStateOf(FoodScope.ALL) }
    var wyniki by remember { mutableStateOf<List<Food>>(emptyList()) }
    var startowe by remember { mutableStateOf<List<Food>>(emptyList()) }
    var wybrany by remember { mutableStateOf<Food?>(null) }
    var gramy by remember { mutableStateOf("100") }

    LaunchedEffect(filtr) {
        startowe = withContext(Dispatchers.IO) {
            repos.foods.listed(filtr, if (filtr == FoodScope.ALL) 20 else 200)
        }
    }

    // To samo odczekanie, co przy szukaniu do dziennika - patrz
    // [FoodSearchView]. Bez niego kazda litera to zapytanie po katalogu.
    LaunchedEffect(query, filtr) {
        if (query.isBlank()) {
            wyniki = emptyList()
            return@LaunchedEffect
        }
        delay(180)
        wyniki = withContext(Dispatchers.IO) { repos.foods.search(query, 30, filtr) }
    }

    val wybor = wybrany
    if (wybor != null) {
        Text(wybor.name, style = MaterialTheme.typography.bodyLarge)
        Text(
            "%.0f kcal/100 g".format(wybor.per100.kcal),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // Przyciski nad polem, nie pod nim - pod polem leza za klawiatura.
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextButton(onClick = { wybrany = null }) { Text("Wróć") }
            Button(
                onClick = { gramy.liczba()?.let { onPick(wybor, it) } },
                enabled = (gramy.liczba() ?: 0.0) > 0.0,
                modifier = Modifier.weight(1f)
            ) { Text("Dodaj") }
        }
        OutlinedTextField(
            value = gramy,
            onValueChange = { gramy = it },
            label = { Text("Ile gramów") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )
        return
    }

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Składnik", style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onBack) { Text("Anuluj") }
    }

    // Skanowanie takze tutaj, nie tylko przy wpisie do dziennika.
    //
    // Danie sklada sie glownie z rzeczy, ktore stoja w szafce w opakowaniu -
    // platki, jogurt, maslo orzechowe. Szukanie ich po nazwie znaczy
    // zgadywanie, jak producent je nazwal, a kod kreskowy lezy na stole obok.
    // Kod, ktorego nigdzie nie ma, otwiera wpisanie nowego produktu - patrz
    // `scanIngredient` w [FoodScreen].
    Button(
        onClick = { scope.launch { onScan()?.let { wybrany = it } } },
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
    ) { Text("Skanuj kod") }

    status?.let {
        Text(
            it,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 6.dp)
        )
    }

    TextLine(
        value = query,
        onValueChange = { query = it },
        label = { Text("Szukaj produktu") },
        sentences = false,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
    )

    val filtry = listOf(FoodScope.ALL, FoodScope.FAVORITES)
    SegmentedTabs(
        labels = filtry.map { it.label },
        selected = filtry.indexOf(filtr),
        onSelect = { filtr = filtry[it] }
    )

    // Lista bierze to, co zostalo, zamiast stalej wysokosci.
    //
    // Mialo tu heightIn(max = 420.dp) i wygladalo dobrze do momentu, w ktorym
    // imePadding() podnioslo caly ekran nad klawiature: na liscie zostawaly
    // dwie pozycje, a reszta miejsca stala pusta pod spodem. Dlatego ta
    // funkcja jest rozszerzeniem ColumnScope - inaczej weight() nie istnieje.
    val lista = (if (query.isBlank()) startowe else wyniki)
        .let { l -> if (filtr == FoodScope.FAVORITES) l.filter { it.id in favorites } else l }
    if (lista.isEmpty() && query.isBlank() && filtr == FoodScope.FAVORITES) {
        Text(
            "Nie masz jeszcze ulubionych. Gwiazdkę daje się przy produkcie " +
                "w dodawaniu do posiłku.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp)
        )
    }
    LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
        // Wiersze tej samej wielkości co przy dodawaniu do posiłku - drobne,
        // ciasne wiersze trudno było trafić palcem, a to ta sama czynność.
        itemsIndexed(lista, key = { _, it -> "skladnik-produkt-${it.id}" }) { i, food ->
            if (i > 0) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier
                    .fillMaxWidth()
                    .tap { wybrany = food }
                    .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        food.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
                    )
                    food.brand?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    "%.0f kcal/100 g".format(food.per100.kcal),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

/** Liczba z pola tekstowego; przecinek dziesiętny jak kropka. */
private fun String.liczba(): Double? =
    trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }

private fun skladnikow(n: Int): String = when {
    n == 1 -> "składnik"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "składniki"
    else -> "składników"
}
