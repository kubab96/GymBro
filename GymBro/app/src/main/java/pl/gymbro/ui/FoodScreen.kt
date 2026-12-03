package pl.gymbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.gymbro.data.Food
import pl.gymbro.data.FoodLogEntry
import pl.gymbro.data.FoodScope
import pl.gymbro.data.Meal
import pl.gymbro.data.Nutrients
import pl.gymbro.data.Recipe
import pl.gymbro.data.todayEpochDay
import pl.gymbro.net.Barcodes
import pl.gymbro.net.OpenFoodFacts
import pl.gymbro.nutrition.NutritionRepos
import pl.gymbro.nutrition.NutritionReview
import pl.gymbro.nutrition.Portions
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Zakładka Kalorie: dziennik jedzenia i zapotrzebowanie.
 *
 * Projekt i uzasadnienie liczb: `docs/kalorie.md`.
 *
 * Założenie, które rządzi tym ekranem: **wpis musi kosztować trzy dotknięcia.**
 * Dziennik jedzenia porzuca się nie dlatego, że jest nudny, ale dlatego, że
 * jeden posiłek to dwunaste kliknięcie i szukanie produktu, którego i tak
 * nie ma. Stąd kolejność na ekranie: najpierw to, co zjadłeś dzisiaj, zaraz
 * pod tym jedno pole szukania, a lista ostatnio jedzonych jako pierwsza
 * propozycja - bo jada się kilkadziesiąt produktów, nie trzydzieści tysięcy.
 *
 * Drugie założenie: **liczba na górze nie udaje pewniejszej, niż jest.**
 * Dopóki oszacowanie wydatku stoi na wzorze, ekran mówi to wprost, razem
 * z tym, czego brakuje, żeby zaczął liczyć z Twoich danych.
 */
@Composable
fun FoodScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repos = remember { NutritionRepos(context) }

    var day by remember { mutableStateOf(todayEpochDay()) }
    var today by remember { mutableStateOf<NutritionReview.Today?>(null) }

    // Niepusty posiłek znaczy „jesteśmy w widoku szukania i dodajemy do niego".
    var searchFor by remember { mutableStateOf<Meal?>(null) }
    var quickAddTo by remember { mutableStateOf<Meal?>(null) }
    var picking by remember { mutableStateOf<Pair<Food, Meal>?>(null) }
    var pickingLastGrams by remember { mutableStateOf<Double?>(null) }
    var editing by remember { mutableStateOf<FoodLogEntry?>(null) }
    // Produkt poprawianego wpisu - po jego porcje. Null, gdy go juz nie ma.
    var editingFood by remember { mutableStateOf<Food?>(null) }
    // Zaznaczone na liscie produktow, do dodania jednym przyciskiem.
    var selected by remember { mutableStateOf<Map<Long, Picked>>(emptyMap()) }
    // Okno porcji otwarte dla zaznaczonego produktu: ustawia ilosc, nie dodaje.
    var pickingForSelection by remember { mutableStateOf(false) }
    var newProduct by remember { mutableStateOf<NewProduct?>(null) }
    // Nowy produkt wpisywany ze skanu skladnika dania. Osobno od [newProduct],
    // bo konczy sie powrotem do edytora dania, nie wpisem do dziennika.
    var newIngredient by remember { mutableStateOf<NewIngredient?>(null) }
    // Pytanie "skan czy recznie" po Nowy produkt - z posilkiem, do ktorego dopisac.
    var newProductFor by remember { mutableStateOf<Meal?>(null) }
    // Ulubione - kilkadziesiat identyfikatorow, trzymane tu, bo gwiazdka
    // jest i na liscie, i w oknie porcji, i w wyborze skladnika.
    var favorites by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var searchScope by remember { mutableStateOf(FoodScope.ALL) }
    var status by remember { mutableStateOf<String?>(null) }
    // Potwierdzenie u gory ekranu, znika samo - patrz [TopNotice]. `status`
    // zostaje na komunikaty w trakcie pracy: szukanie w sieci, brak zasiegu.
    var notice by remember { mutableStateOf<Notice?>(null) }

    // Wlasne posilki: lista i edytor. Dwa osobne stany, nie jeden, bo
    // z edytora wraca sie do listy, a z listy do szukania - gdyby byl
    // jeden, zamkniecie edytora wyrzucaloby az do dziennika.
    var myMeals by remember { mutableStateOf(false) }
    var editingRecipe by remember { mutableStateOf<Recipe?>(null) }
    var recipeNew by remember { mutableStateOf(false) }

    /**
     * Ilosc podstawiana przy zaznaczeniu: ostatnia gramatura, a gdy produkt
     * jedzony jest pierwszy raz - pierwsza porcja nazwana, dopiero potem 100 g.
     * Ta sama kolejnosc co w oknie porcji, wiec zaznaczenie i okno daja to samo.
     */
    suspend fun defaultPick(food: Food): Picked {
        val full = withContext(Dispatchers.IO) { repos.foods.byId(food.id) } ?: food
        val last = withContext(Dispatchers.IO) { repos.foods.lastGrams(food.id) }
        val units = amountUnits(full)
        val grams = last ?: units.getOrNull(1)?.gramsPerUnit ?: 100.0
        return Picked(full, grams, amountLabel(units, grams))
    }

    // Zaznaczenia nie przechodza na nastepne wejscie w szukanie ani na inny posilek.
    // Filtr tez wraca do wszystkich produktow: ostatnio jedzone to najlepsza
    // lista startowa, a zapamietany filtr ulubionych chowalby ja przy kazdym wejsciu.
    LaunchedEffect(searchFor) { selected = emptyMap(); searchScope = FoodScope.ALL }

    fun toggleFavorite(food: Food) {
        val on = food.id !in favorites
        favorites = if (on) favorites + food.id else favorites - food.id
        scope.launch(Dispatchers.IO) { repos.foods.setFavorite(food.id, on) }
    }

    // Dni tygodnia z wpisami - kropki na pasku dni.
    var filled by remember { mutableStateOf<Set<Long>>(emptySet()) }

    suspend fun reload() {
        favorites = withContext(Dispatchers.IO) { repos.foods.favoriteIds() }
        today = withContext(Dispatchers.IO) { NutritionReview.refresh(day, repos) }
        val monday = weekStartDay(day)
        filled = withContext(Dispatchers.IO) { repos.diary.daysWithEntries(monday, monday + 6) }
    }

    /** Otwiera wybór porcji dla produktu, dociągając porcje i ostatnią gramaturę. */
    suspend fun openPortion(food: Food, meal: Meal) {
        val full = withContext(Dispatchers.IO) { repos.foods.byId(food.id) } ?: food
        pickingLastGrams = withContext(Dispatchers.IO) { repos.foods.lastGrams(food.id) }
        picking = full to meal
    }

    /**
     * Co zrobić z odczytanym kodem.
     *
     * Kolejność jest tu całą rzeczą i jest **offline najpierw**: katalog
     * lokalny, dopiero potem sieć. Drugi skan tego samego jogurtu nie rusza
     * już Open Food Facts, więc w sklepie bez zasięgu produkty, które już
     * raz skanowałeś, działają normalnie.
     */
    suspend fun handleCode(code: String, meal: Meal) {
        val local = withContext(Dispatchers.IO) { repos.foods.byBarcode(code) }
        if (local != null) {
            status = null
            openPortion(local, meal)
            return
        }

        status = "Szukam w Open Food Facts…"
        when (val lookup = withContext(Dispatchers.IO) { OpenFoodFacts.fetch(code) }) {
            is OpenFoodFacts.Lookup.Found -> {
                val id = withContext(Dispatchers.IO) { repos.foods.upsertFromSource(lookup.food) }
                val saved = withContext(Dispatchers.IO) { repos.foods.byId(id) }
                status = null
                if (saved != null) openPortion(saved, meal)
                else status = "Nie udało się zapisać produktu."
            }

            OpenFoodFacts.Lookup.NotFound -> {
                status = null
                newProduct = NewProduct(code, null, null, meal)
            }

            // Produkt jest w bazie, ale bez danych, które mają znaczenie.
            // Nazwa i marka idą do formularza, żeby nie przepisywać ich
            // z opakowania - to i tak najwięcej pisania w całej ścieżce.
            is OpenFoodFacts.Lookup.Incomplete -> {
                status = "W Open Food Facts brakuje danych: ${lookup.reason}."
                newProduct = NewProduct(code, lookup.name, lookup.brand, meal)
            }

            // Brak zasięgu w sklepie to nie powód, żeby nie dało się
            // zapisać posiłku - formularz otwiera się mimo wszystko.
            is OpenFoodFacts.Lookup.Failed -> {
                status = "${lookup.reason}. Możesz wpisać produkt ręcznie."
                newProduct = NewProduct(code, null, null, meal)
            }
        }
    }

    /** Formularz nowego produktu dla dania; zwraca zapisany albo null po Anuluj. */
    suspend fun askIngredient(nowy: NewIngredient): Food? {
        newIngredient = nowy
        return try {
            nowy.answer.await()
        } finally {
            // Edytor zamkniety w trakcie (wstecz, zakladka) anuluje czekanie -
            // formularz nie moze zostac na ekranie bez nikogo, kto czeka.
            if (newIngredient === nowy) newIngredient = null
        }
    }

    /**
     * Skanowanie **składnika dania**, nie wpisu do dziennika.
     *
     * Różni się od [handleCode] końcem: tam odczytany produkt otwiera okno
     * porcji i ląduje w dzienniku, a tutaj ma po prostu wrócić do edytora
     * dania. Dlatego zwraca produkt, zamiast ustawiać stan ekranu.
     *
     * Kod, którego nie ma ani lokalnie, ani w Open Food Facts, otwiera ten
     * sam formularz nowego produktu, co skan przy posiłku - z kodem, więc
     * następny skan znajdzie produkt lokalnie. Zapisany wraca do edytora
     * dania jako wybrany składnik. Wcześniej zostawał tu sam komunikat
     * „poszukaj po nazwie", a produktu, którego nie ma w bazie, po nazwie
     * znaleźć się nie da - danie z nim nie dawało się złożyć wcale.
     *
     * Formularz czeka na odpowiedź poza [Busy]: pasek ładowania przez całe
     * wpisywanie etykiety udawałby, że aplikacja nad czymś pracuje.
     */
    suspend fun scanIngredient(): Food? {
        val wynik = Barcodes.scan(context)
        val code = when (wynik) {
            is Barcodes.Scan.Code -> wynik.value
            // Zamkniecie skanera to decyzja, nie usterka - bez komunikatu.
            Barcodes.Scan.Cancelled -> return null
            is Barcodes.Scan.Failed -> { status = wynik.reason; return null }
        }

        // Offline najpierw, tak samo jak przy wpisie do dziennika.
        withContext(Dispatchers.IO) { repos.foods.byBarcode(code) }?.let {
            status = null
            return it
        }

        status = "Szukam w Open Food Facts…"
        val lookup = Busy.track { withContext(Dispatchers.IO) { OpenFoodFacts.fetch(code) } }
        val nowy = when (lookup) {
            is OpenFoodFacts.Lookup.Found -> {
                val id = Busy.track { withContext(Dispatchers.IO) { repos.foods.upsertFromSource(lookup.food) } }
                status = null
                return withContext(Dispatchers.IO) { repos.foods.byId(id) }
            }

            OpenFoodFacts.Lookup.NotFound -> {
                status = "Nie znaleziono tego kodu - wpisz produkt z etykiety."
                NewIngredient(code, null, null)
            }

            is OpenFoodFacts.Lookup.Incomplete -> {
                status = "W Open Food Facts brakuje danych: ${lookup.reason}."
                NewIngredient(code, lookup.name, lookup.brand)
            }

            // Brak zasięgu tak samo jak przy posiłku: formularz mimo wszystko.
            is OpenFoodFacts.Lookup.Failed -> {
                status = "${lookup.reason}. Możesz wpisać produkt ręcznie."
                NewIngredient(code, null, null)
            }
        }

        return askIngredient(nowy)
    }

    fun scan(meal: Meal) {
        scope.launch {
            when (val wynik = Barcodes.scan(context)) {
                is Barcodes.Scan.Code -> Busy.track { handleCode(wynik.value, meal) }
                // Zamknięcie skanera to decyzja, nie usterka - bez komunikatu.
                Barcodes.Scan.Cancelled -> Unit
                is Barcodes.Scan.Failed -> status = wynik.reason
            }
        }
    }

    LaunchedEffect(day, Refresh.version) { Busy.track { reload() } }

    // Moduł skanera dociąga się przy pierwszym użyciu, a to trafia dokładnie
    // w moment, w którym stoisz przed półką. Prosimy o niego wcześniej.
    LaunchedEffect(Unit) { Barcodes.warmUp(context) }

    // Naciśnięcie otwartej zakładki wraca do dzisiejszego dnia i zwija
    // szukanie - tak jak każda inna zakładka zwija się do widoku głównego.
    //
    // Przez LeaveGuard, bo otwarte danie z niezapisanymi zmianami najpierw
    // pyta - zwiniecie go bez pytania gubilo cale skladanie.
    val guard = LocalLeaveGuard.current
    TabReselectHandler {
        val zwin = {
            searchFor = null
            myMeals = false
            recipeNew = false
            editingRecipe = null
            day = todayEpochDay()
        }
        if (guard.ask?.invoke(zwin) != true) zwin()
    }
    // Wstecz cofa o JEDEN ekran, nie do dziennika. Edytor wraca do listy
    // posilkow, lista do szukania, szukanie do dnia - inaczej pomylkowe
    // wejscie w edytor kosztowaloby przejscie calej drogi od nowa.
    val gdzies = searchFor != null || myMeals || recipeNew || editingRecipe != null
    ScreenBackHandler(enabled = gdzies) {
        when {
            recipeNew || editingRecipe != null -> { recipeNew = false; editingRecipe = null }
            myMeals -> myMeals = false
            else -> searchFor = null
        }
    }

    val meal = searchFor
    if (recipeNew || editingRecipe != null) {
        MealEditorView(
            repos = repos,
            startFrom = editingRecipe,
            status = status,
            favorites = favorites,
            onScan = { scanIngredient() },
            onNewProduct = { askIngredient(NewIngredient(null, null, null)) },
            onFavorite = { toggleFavorite(it) },
            onSave = { recipe ->
                scope.launch {
                    Busy.track {
                        withContext(Dispatchers.IO) { repos.recipes.save(recipe) }
                        recipeNew = false
                        editingRecipe = null
                        status = null
                        notice = Notice("Danie zapisane")
                        // Przepis jest wierszem katalogu, wiec zmiana moze
                        // dotknac wpisow juz widocznych w dzienniku.
                        Refresh.bump()
                    }
                }
            },
            onDelete = { id ->
                scope.launch {
                    Busy.track {
                        withContext(Dispatchers.IO) { repos.recipes.delete(id) }
                        recipeNew = false
                        editingRecipe = null
                        status = null
                        notice = Notice("Danie usunięte")
                        Refresh.bump()
                    }
                }
            },
            onBack = { recipeNew = false; editingRecipe = null }
        )
    } else if (myMeals) {
        MyMealsView(
            repos = repos,
            onEdit = { r -> if (r == null) recipeNew = true else editingRecipe = r },
            onBack = { myMeals = false }
        )
    } else if (meal != null) {
        FoodSearchView(
            title = meal.label,
            repos = repos,
            // Porcje i ostatnia gramatura dociągane dopiero przy wyborze:
            // przy liście wyników byłoby to kilkadziesiąt zapytań na każde
            // wpisane słowo.
            // Gdy cos jest juz zaznaczone, dotkniecie produktu ustawia jego
            // ilosc w zaznaczeniu - dodanie od razu przerwaloby skladanie
            // posilku w polowie.
            onPick = { food ->
                scope.launch {
                    pickingForSelection = selected.isNotEmpty()
                    openPortion(food, meal)
                }
            },
            onScan = { scan(meal) },
            onQuickAdd = { quickAddTo = meal },
            onMyMeals = { myMeals = true },
            onNewDish = { recipeNew = true },
            onNewProduct = { newProductFor = meal },
            onBack = { searchFor = null },
            scope = searchScope,
            onScope = { searchScope = it },
            favorites = favorites,
            onFavorite = { toggleFavorite(it) },
            selected = selected,
            onToggle = { food ->
                if (selected.containsKey(food.id)) {
                    selected = selected - food.id
                } else {
                    scope.launch {
                        val p = defaultPick(food)
                        selected = selected + (food.id to p)
                    }
                }
            },
            onAddSelected = {
                scope.launch {
                    val lista = selected.values.toList()
                    // Kolejnosc zaznaczania zostaje kolejnoscia w posilku.
                    val teraz = System.currentTimeMillis()
                    withContext(Dispatchers.IO) {
                        lista.forEachIndexed { i, p ->
                            repos.diary.add(Portions.entry(day, meal, p.food, p.grams, at = teraz + i))
                        }
                    }
                    selected = emptyMap()
                    searchFor = null
                    status = null
                    notice = Notice(addedTo(meal))
                    reload()
                }
            },
            onClearSelected = { selected = emptyMap() }
        )
    } else {
        DayView(
            today = today,
            day = day,
            filled = filled,
            status = status,
            onDay = { day = it; status = null },
            onAdd = { m -> status = null; searchFor = m },
            onMyMeals = { status = null; myMeals = true },
            onEntry = { e ->
                scope.launch {
                    editingFood = e.foodId?.let { id ->
                        withContext(Dispatchers.IO) { repos.foods.byId(id) }
                    }
                    editing = e
                }
            }
        )
    }

    picking?.let { (food, m) ->
        val wZaznaczeniu = pickingForSelection
        PortionSheet(
            food = food,
            meal = m,
            lastGrams = pickingLastGrams,
            startGrams = if (wZaznaczeniu) selected[food.id]?.grams else null,
            confirmLabel = if (wZaznaczeniu) "Zaznacz" else null,
            favorite = food.id in favorites,
            onFavorite = { toggleFavorite(food) },
            onDismiss = { picking = null; pickingForSelection = false },
            onAdd = { grams ->
                if (wZaznaczeniu) {
                    selected = selected + (food.id to Picked(food, grams, amountLabel(amountUnits(food), grams)))
                    picking = null
                    pickingForSelection = false
                    return@PortionSheet
                }
                scope.launch {
                    withContext(Dispatchers.IO) {
                        repos.diary.add(Portions.entry(day, m, food, grams))
                    }
                    picking = null
                    searchFor = null
                    status = null
                    notice = Notice(addedTo(m))
                    reload()
                }
            }
        )
    }

    quickAddTo?.let { m ->
        QuickAddDialog(
            meal = m,
            onDismiss = { quickAddTo = null },
            onAdd = { name, kcal, protein, carbs, fat ->
                scope.launch {
                    withContext(Dispatchers.IO) {
                        repos.diary.add(
                            Portions.quickEntry(day, m, name, kcal, protein, carbs, fat)
                        )
                    }
                    quickAddTo = null
                    searchFor = null
                    status = null
                    notice = Notice(addedTo(m))
                    reload()
                }
            }
        )
    }

    editing?.let { entry ->
        EntryEditDialog(
            entry = entry,
            food = editingFood?.takeIf { it.id == entry.foodId },
            onDismiss = { editing = null },
            onSave = { updated ->
                scope.launch {
                    withContext(Dispatchers.IO) { repos.diary.update(updated) }
                    editing = null
                    status = null
                    notice = Notice("Wpis poprawiony")
                    reload()
                }
            },
            onDelete = {
                scope.launch {
                    withContext(Dispatchers.IO) { repos.diary.delete(entry.id) }
                    editing = null
                    status = null
                    notice = Notice("Wpis usunięty")
                    reload()
                }
            }
        )
    }

    newProduct?.let { nowy ->
        OwnProductDialog(
            barcode = nowy.barcode,
            initialName = nowy.name,
            initialBrand = nowy.brand,
            onDismiss = { newProduct = null },
            onSave = { food ->
                scope.launch {
                    // Zapisany produkt od razu prowadzi do wyboru porcji -
                    // wpisywanie go po to, żeby wrócić do pustego ekranu
                    // i szukać od nowa, byłoby karą za to, że czegoś nie ma
                    // w bazie.
                    val id = withContext(Dispatchers.IO) { repos.foods.insert(food) }
                    val saved = withContext(Dispatchers.IO) { repos.foods.byId(id) }
                    newProduct = null
                    status = null
                    if (saved != null) openPortion(saved, nowy.meal)
                }
            }
        )
    }

    // Nowy produkt: kod kreskowy albo reczny wpis. Skan idzie ta sama droga co
    // ikona w polu szukania - produkt, ktory juz jest w katalogu albo w Open
    // Food Facts, otwiera porcje zamiast drugiego wpisu; nieznany kod
    // otwiera formularz z kodem. Reczny wpis to formularz bez kodu.
    newProductFor?.let { m ->
        ActionSheet(
            onDismiss = { newProductFor = null },
            icon = Icons.Filled.Add,
            tone = MaterialTheme.colorScheme.primary,
            title = "Nowy produkt",
            text = "Zeskanuj kod z opakowania - wartości z etykiety często są już w bazie. " +
                "Bez kodu wpiszesz je sam.",
            primary = SheetAction("Zeskanuj kod kreskowy") {
                newProductFor = null
                scan(m)
            },
            secondary = SheetAction("Wpisz ręcznie") {
                newProductFor = null
                status = null
                newProduct = NewProduct(null, null, null, m)
            }
        )
    }

    newIngredient?.let { nowy ->
        OwnProductDialog(
            barcode = nowy.barcode,
            initialName = nowy.name,
            initialBrand = nowy.brand,
            onDismiss = {
                status = null
                nowy.answer.complete(null)
            },
            onSave = { food ->
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        repos.foods.byId(repos.foods.insert(food))
                    }
                    status = null
                    nowy.answer.complete(saved)
                }
            }
        )
    }
    TopNotice(notice) { notice = null }
}

/**
 * „Dodano do śniadania" - gdzie, bez tego, co. Nazwę produktu widać zaraz
 * pod spodem, w posiłku, a długa nazwa z Open Food Facts nie mieściła się
 * w jednej linijce potwierdzenia.
 */
private fun addedTo(meal: Meal): String = "Dodano do " + mealGenitive(meal)

/**
 * Produkt do wpisania ręcznie, razem z tym, co już o nim wiadomo.
 *
 * Powstaje po skanie, którego nie udało się rozwiązać: kodu nie ma w Open
 * Food Facts, brakuje mu danych albo nie było zasięgu. [name] i [brand] bywają
 * znane nawet wtedy, gdy wartości odżywczych nie ma.
 */
private data class NewProduct(
    val barcode: String?,
    val name: String?,
    val brand: String?,
    val meal: Meal
)

/**
 * Produkt do wpisania ze skanu składnika dania. [answer] dostaje zapisany
 * produkt albo null po Anuluj - na to czeka `scanIngredient`.
 */
private class NewIngredient(
    /** null przy "Nowy produkt" bez skanu. */
    val barcode: String?,
    val name: String?,
    val brand: String?
) {
    val answer = kotlinx.coroutines.CompletableDeferred<Food?>()
}

// ---- Widok dnia ----------------------------------------------------------

@Composable
private fun DayView(
    today: NutritionReview.Today?,
    day: Long,
    filled: Set<Long>,
    status: String?,
    onDay: (Long) -> Unit,
    onAdd: (Meal) -> Unit,
    onMyMeals: () -> Unit,
    onEntry: (FoodLogEntry) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Text("Kalorie", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
            Text(
                longDayLabel(day),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        WeekStrip(day = day, filled = filled, onDay = onDay)

        // Tu nie ma przyciskow dodawania - i to jest zmiana wzgledem
        // pierwszej wersji, nie przeoczenie.
        //
        // Stal tu rzad "Skanuj / Szukaj / Wpisz", ktory zgadywal posilek
        // z godziny. Zgadywanie bylo w porzadku o osmej rano, ale o
        // jedenastej juz nie, a poprawianie go po fakcie kosztuje wiecej
        // niz jedno dotkniecie zaoszczedzone na wejsciu. Teraz droga jest
        // jedna: plus przy posilku, do ktorego dopisujesz.
        val byMeal = today?.entries.orEmpty().groupBy { it.meal }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            item(key = "podsumowanie") {
                Spacer(Modifier.height(10.dp))
                SummaryCard(today)
                status?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
            // Wszystkie posiłki, także puste. Pusty posiłek to miejsce do
            // dotknięcia, a nie brak treści - ukrywanie go kazałoby szukać,
            // gdzie dopisać kolację.
            Meal.entries.forEach { meal ->
                item(key = "posilek-${meal.name}") {
                    MealCard(
                        meal = meal,
                        suma = today?.summary?.byMeal?.get(meal),
                        entries = byMeal[meal].orEmpty(),
                        onAdd = { onAdd(meal) },
                        onEntry = onEntry
                    )
                }
            }
            // Moje dania pod posiłkami, nie nad nimi: składanie dania to
            // robota raz na tydzień, a dopisywanie do posiłku - kilka razy
            // dziennie, więc pierwsze miejsce na ekranie należy do posiłków.
            // Wcześniej do dań prowadziło tylko wejście w posiłek, przez
            // co nowe danie trzeba było zaczynać od udawania, że coś się je.
            item(key = "dania") {
                Spacer(Modifier.height(6.dp))
                AppCard(Modifier.padding(vertical = 5.dp), onClick = onMyMeals) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(Icons.Filled.RestaurantMenu, MaterialTheme.colorScheme.secondary)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("Moje dania", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Złóż danie z produktów i dopisuj je jednym dotknięciem",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Filled.ChevronRight, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item(key = "dol") { Spacer(Modifier.height(16.dp)) }
        }
    }
}

/** Poniedziałek tygodnia, w którym leży [day] (dni epoki). */
internal fun weekStartDay(day: Long): Long =
    LocalDate.ofEpochDay(day).with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).toEpochDay()

/**
 * Pasek tygodnia zamiast strzałek „‹ dziś ›".
 *
 * Strzałki pokazywały jeden dzień i przejście do czwartku znaczyło trzy
 * dotknięcia na ślepo. Tu widać cały tydzień, a kropka pod dniem mówi, że
 * coś w nim wpisano - dziurę w dzienniku widać, zanim się w nią wejdzie.
 * Skrajne pola przewijają o tydzień.
 */
@Composable
private fun WeekStrip(day: Long, filled: Set<Long>, onDay: (Long) -> Unit) {
    val monday = weekStartDay(day)
    val dzis = todayEpochDay()
    val skroty = listOf("pn", "wt", "śr", "cz", "pt", "so", "nd")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onDay(day - 7) }, contentPadding = PaddingValues(horizontal = 4.dp)) {
            Text("‹", style = MaterialTheme.typography.titleLarge)
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (0..6).forEach { i ->
                val d = monday + i
                val on = d == day
                val future = d > dzis
                Column(
                    Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                        .then(
                            if (on) Modifier
                            else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                        )
                        // W przyszłość nie ma po co iść: jedzenia, którego
                        // jeszcze nie było, nie da się zapisać.
                        .clickable(enabled = !future) { onDay(d) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val fg = when {
                        on -> MaterialTheme.colorScheme.onPrimary
                        future -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Text(skroty[i], style = MaterialTheme.typography.labelSmall, color = fg)
                    Text(
                        "${LocalDate.ofEpochDay(d).dayOfMonth}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = fg
                    )
                    Box(
                        Modifier.size(5.dp).clip(RoundedCornerShape(3.dp)).background(
                            when {
                                d !in filled -> Color.Transparent
                                on -> MaterialTheme.colorScheme.onPrimary
                                else -> MaterialTheme.colorScheme.secondary
                            }
                        )
                    )
                }
            }
        }
        TextButton(
            onClick = { onDay(minOf(day + 7, dzis)) },
            enabled = day < dzis,
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) { Text("›", style = MaterialTheme.typography.titleLarge) }
    }
}

/**
 * Posiłek jako karta: nazwa, suma i plus, pod spodem wpisy.
 *
 * Cały nagłówek jest przyciskiem dodawania, nie tylko plus: celowanie
 * w ikonę kciukiem jednej ręki jest dokładnie tym, czego ten ekran ma nie
 * wymagać. Pusty posiłek dostaje sam nagłówek - „0 kcal · B 0 · W 0 · T 0"
 * byłoby czterema liczbami, które nic nie mówią.
 */
@Composable
private fun MealCard(
    meal: Meal,
    suma: Nutrients?,
    entries: List<FoodLogEntry>,
    onAdd: () -> Unit,
    onEntry: (FoodLogEntry) -> Unit
) {
    val pusty = suma == null || suma.kcal <= 0.0
    AppCard(Modifier.padding(vertical = 5.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onAdd)
                .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(meal.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (!pusty) {
                    Text(
                        "B %.0f · W %.0f · T %.0f".format(suma!!.proteinG, suma.carbsG, suma.fatG),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                if (pusty) "" else "%.0f kcal".format(suma!!.kcal),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 10.dp)
            )
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Add, contentDescription = "Dodaj do: " + meal.label,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)
                )
            }
        }
        entries.forEach { e -> EntryRow(e) { onEntry(e) } }
    }
}

/** Jeden wpis w dzienniku. Dotknięcie otwiera poprawianie i usuwanie. */
@Composable
private fun EntryRow(entry: FoodLogEntry, onClick: () -> Unit) {
    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(entry.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            Text(
                buildString {
                    entry.grams?.let { append("%.0f g · ".format(it)) }
                    append(
                        "B %.0f · W %.0f · T %.0f".format(
                            entry.nutrients.proteinG, entry.nutrients.carbsG, entry.nutrients.fatG
                        )
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "%.0f".format(entry.nutrients.kcal),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

/**
 * Podsumowanie dnia: pierścień z tym, co zostało, i makro obok.
 *
 * Najważniejsza liczba w ciągu dnia to „ile jeszcze", nie „ile już" - stąd
 * ona w środku pierścienia, a zjedzone i cel mniejszym drukiem obok.
 */
@Composable
private fun SummaryCard(today: NutritionReview.Today?) {
    AppCard {
        Column(Modifier.padding(14.dp)) {
            if (today == null) {
                Text("Wczytuję…", style = MaterialTheme.typography.titleMedium)
                return@Column
            }
            val target = today.target
            val eaten = today.summary.total

            if (target == null) {
                Text("%.0f kcal".format(eaten.kcal), fontSize = 36.sp, fontWeight = FontWeight.Bold)
                Text(
                    today.missingProfile ?: "Brak celu - uzupełnij profil.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }
            val remaining = today.remaining!!

            Row(verticalAlignment = Alignment.CenterVertically) {
                KcalRing(
                    fraction = (eaten.kcal / target.kcal).toFloat(),
                    big = "%.0f".format(kotlin.math.abs(remaining.kcal)),
                    small = if (remaining.overKcal) "kcal ponad cel" else "zostało kcal",
                    over = remaining.overKcal
                )
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Row {
                        SmallStat("Zjedzone", "%.0f".format(eaten.kcal), Modifier.weight(1f))
                        SmallStat("Cel", "%.0f".format(target.kcal), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    MacroRow("Białko", eaten.proteinG, target.proteinG, MaterialTheme.colorScheme.primary)
                    MacroRow("Węgle", eaten.carbsG, target.carbsG, MaterialTheme.colorScheme.tertiary)
                    MacroRow("Tłuszcz", eaten.fatG, target.fatG, MaterialTheme.colorScheme.secondary)
                }
            }

        }
    }
}

@Composable
private fun SmallStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

/** Pierścień postępu kalorii. Ponad cel - pełny i w kolorze błędu. */
@Composable
private fun KcalRing(fraction: Float, big: String, small: String, over: Boolean) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val fill = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Box(Modifier.size(124.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 11.dp.toPx()
            val inset = stroke / 2
            val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, -90f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            drawArc(
                fill, -90f, 360f * fraction.coerceIn(0f, 1f), false, topLeft, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(big, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(small, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MacroRow(label: String, eaten: Double, target: Double, color: Color) {
    Column(Modifier.padding(bottom = 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(
                "%.0f / %.0f g".format(eaten, target),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(3.dp))
        ProgressBar(fraction = if (target > 0) (eaten / target).toFloat() else 0f, color = color)
    }
}

/** „sobota, 22 listopada" - pełna data obok paska tygodnia. */
private fun longDayLabel(day: Long): String {
    val dzis = todayEpochDay()
    val data = LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    return when (day) {
        dzis -> "dziś · $data"
        dzis - 1 -> "wczoraj · $data"
        else -> data
    }
}

/**
 * Belka postępu rysowana z dwóch prostokątów.
 *
 * Ręcznie, a nie przez `LinearProgressIndicator`, z tego samego powodu co
 * pasek ładowania w `MainActivity`: sygnatura tamtego zmieniała się między
 * wersjami Material3 i wymusza wybór wariantu.
 *
 * Przekroczenie celu nie wylewa się za krawędź - belka staje się czerwona
 * i pełna. Pasek dłuższy niż tło czytałby się jak usterka rysowania.
 */
@Composable
private fun ProgressBar(fraction: Float, color: Color) {
    val over = fraction > 1.0f
    Box(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(if (over) MaterialTheme.colorScheme.error else color)
        )
    }
}

// Bylo tu defaultMeal(): posilek zgadywany z godziny, pod przyciski
// "Skanuj / Szukaj / Wpisz" stojace nad lista. Przyciski przeniosly sie do
// wnetrza posilku, wiec nie ma juz czego zgadywac - dopisujesz tam, gdzie
// dotknales. Zgadywanie bylo zreszta slabsze, niz wygladalo: trafialo
// o osmej rano i mylilo sie o jedenastej, a poprawka kosztowala wiecej niz
// jedno dotkniecie, ktore mialo oszczedzic.

private fun dayLabel(day: Long): String {
    val dzis = todayEpochDay()
    return when (day) {
        dzis -> "dziś"
        dzis - 1 -> "wczoraj"
        dzis - 2 -> "przedwczoraj"
        else -> LocalDate.ofEpochDay(day)
            .format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
    }
}
