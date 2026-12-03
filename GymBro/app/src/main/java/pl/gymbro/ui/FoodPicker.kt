package pl.gymbro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import pl.gymbro.data.Food
import pl.gymbro.data.FoodLogEntry
import pl.gymbro.data.FoodScope
import pl.gymbro.data.FoodSource
import pl.gymbro.data.Meal
import pl.gymbro.data.Nutrients
import pl.gymbro.data.roundGram
import pl.gymbro.nutrition.NutritionRepos
import pl.gymbro.nutrition.Portions

/**
 * Wybieranie produktu i wpisywanie ilości.
 *
 * Oddzielone od [FoodScreen], bo to inny rodzaj pracy: tam czyta się dzień,
 * tutaj się go uzupełnia. Obie części są duże, a razem dawałyby plik, w którym
 * nie da się znaleźć niczego.
 */

// ---- Szukanie ------------------------------------------------------------

/**
 * Lista produktów do wyboru.
 *
 * Gdy nic nie wpisano, pokazuje **ostatnio jedzone** - i to jest tu
 * najważniejsze. Je się kilkadziesiąt produktów, nie trzydzieści tysięcy,
 * więc w większości przypadków właściwy produkt jest na tej liście jeszcze
 * przed pierwszą literą.
 */
/**
 * Produkt zaznaczony na liście, z ilością, z jaką pójdzie do dziennika.
 *
 * Zaznaczanie jest po to, żeby posiłek z pięciu rzeczy nie wymagał pięciu
 * wejść w produkt i pięciu okien porcji. Ilość podstawia się sama (ostatnia
 * gramatura albo pierwsza porcja), a gdy trzeba inną - dotknięcie produktu
 * ją zmienia.
 */
internal data class Picked(val food: Food, val grams: Double, val label: String) {
    val kcal: Double get() = Portions.nutrientsFor(food, grams).kcal
}

/**
 * Ten sam ekran służy posiłkowi i składnikom dania ([MealEditorView]).
 *
 * Danie miało dotąd własną, mniejszą wyszukiwarkę - bez ostatnio jedzonych,
 * bez porcji i bez zaznaczania kilku naraz. To ta sama czynność (wybierz
 * produkty i ich ilość), więc ekran jest jeden, a dla dania znikają tylko
 * wyjścia, które tam nie mają sensu: szybki wpis (nie ma produktu, z którego
 * dałoby się liczyć) i nowe danie (danie w trakcie składania). Te parametry
 * są wtedy null.
 */
@Composable
internal fun FoodSearchView(
    title: String,
    repos: NutritionRepos,
    onPick: (Food) -> Unit,
    onScan: () -> Unit,
    onQuickAdd: (() -> Unit)?,
    onMyMeals: (() -> Unit)?,
    onNewDish: (() -> Unit)?,
    onNewProduct: () -> Unit,
    onBack: () -> Unit,
    scope: FoodScope,
    onScope: (FoodScope) -> Unit,
    favorites: Set<Long>,
    onFavorite: (Food) -> Unit,
    selected: Map<Long, Picked> = emptyMap(),
    onToggle: (Food) -> Unit = {},
    onAddSelected: () -> Unit = {},
    onClearSelected: () -> Unit = {},
    subtitle: String = "Dodaj do posiłku",
    /** Komunikat w trakcie pracy (skan, Open Food Facts) - pod polem szukania. */
    status: String? = null,
    /**
     * false przy składnikach dania: bez zakładki „Moje dania" i bez dań na
     * listach i w wynikach. Danie złożone z dania to rachunek, którego nikt
     * nie chce sprawdzać - i droga do dania, które zawiera samo siebie.
     */
    dishes: Boolean = true
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Food>>(emptyList()) }
    var listed by remember { mutableStateOf<List<Food>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    val filtry = if (dishes) FoodScope.entries else FoodScope.entries - FoodScope.RECIPES

    // Lista startowa filtra: ostatnio jedzone, dania albo ulubione.
    LaunchedEffect(scope) {
        listed = withContext(Dispatchers.IO) {
            repos.foods.listed(scope, if (scope == FoodScope.ALL) 20 else 200)
        }
    }

    // Odczekanie po ostatnim znaku, zamiast zapytania na każdą literę.
    //
    // „kurczak" wpisane bez tego to siedem zapytań po katalogu, z których
    // sześć jest wyrzucane, a pierwsze - po literze „k" - jest najdroższe,
    // bo pasuje do wszystkiego. Korutyna jest tu anulowana przy każdej
    // zmianie tekstu, więc odliczanie zaczyna się od nowa samo.
    LaunchedEffect(query, scope) {
        if (query.isBlank()) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(180)
        results = withContext(Dispatchers.IO) { repos.foods.search(query, 40, scope) }
        searching = false
    }

    Column(Modifier.fillMaxSize().aboveKeyboard().padding(horizontal = 14.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć")
            }
            Column {
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Kursor w polu od razu po wejściu.
        //
        // Zmierzone na telefonie: bez tego otwarcie szukania kosztuje dwa
        // dotknięcia zamiast jednego - najpierw przycisk, potem samo pole,
        // żeby podnieść klawiaturę. Na ekranie, w który wchodzi się kilka
        // razy dziennie, to jest ta różnica, przez którą dziennik się
        // porzuca.
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

        TextLine(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text(
                    when (scope) {
                        FoodScope.ALL -> "Szukaj produktu"
                        FoodScope.RECIPES -> "Szukaj dania"
                        FoodScope.FAVORITES -> "Szukaj w ulubionych"
                    }
                )
            },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            // Skan jako mała ikona w polu szukania: to ten sam zamiar -
            // znaleźć produkt - tylko kodem zamiast nazwą. Duży kafelek
            // „Skanuj" nad polem zabierał miejsce liście.
            trailingIcon = {
                IconButton(onClick = onScan) {
                    Icon(
                        Icons.Filled.QrCodeScanner,
                        contentDescription = "Skanuj kod kreskowy",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            },
            shape = RoundedCornerShape(12.dp),
            sentences = false,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp)
                .focusRequester(focus)
        )

        status?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        // Filtry pod polem: wpisane słowo zostaje przy zmianie filtra, więc
        // „jogurt" sprawdza się w ulubionych jednym dotknięciem, bez pisania
        // od nowa. Pigułki zamiast paska podzakładek - to zawężenie listy,
        // nie przejście na inny ekran.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            filtry.forEach { f ->
                androidx.compose.material3.FilterChip(
                    selected = f == scope,
                    onClick = { onScope(f) },
                    label = { Text(f.label) },
                    leadingIcon = if (f == FoodScope.FAVORITES) {
                        {
                            Icon(
                                if (f == scope) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null
                )
            }
        }

        val pusto = query.isBlank()
        // Zdjęta gwiazdka znika z listy ulubionych od razu, bez ponownego
        // wczytania - inaczej wyglądałoby, że dotknięcie nie zadziałało.
        val lista = (if (pusto) listed else results)
            .let { l -> if (scope == FoodScope.FAVORITES) l.filter { it.id in favorites } else l }
            .let { l -> if (dishes) l else l.filter { it.source != FoodSource.RECIPE } }

        Text(
            when {
                searching && !pusto -> "Szukam…"
                !pusto && lista.isEmpty() -> "Nic nie znaleziono."
                !pusto -> "WYNIKI"
                scope == FoodScope.ALL && lista.isEmpty() -> "Zacznij pisać, żeby znaleźć produkt."
                scope == FoodScope.ALL -> "OSTATNIO JEDZONE"
                scope == FoodScope.RECIPES && lista.isEmpty() ->
                    "Nie masz jeszcze własnych dań. Złóż jedno z produktów, a potem dopisuj je jednym dotknięciem."
                scope == FoodScope.RECIPES -> "MOJE DANIA"
                lista.isEmpty() ->
                    "Nic tu jeszcze nie ma. Dotknij gwiazdki przy produkcie albo daniu, żeby je tu mieć."
                else -> "ULUBIONE"
            },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, top = 10.dp, bottom = 6.dp)
        )

        // Przy daniach wejście do poprawiania zapisanych. Dotknięcie dania na
        // liście dopisuje je do posiłku, tak samo jak produkt - poprawianie
        // to inna czynność i ma osobne wejście. Nowe danie jest na dole.
        if (scope == FoodScope.RECIPES && onMyMeals != null) {
            OutlinedButton(
                onClick = onMyMeals,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
            ) { Text("Popraw zapisane dania") }
        }

        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            itemsIndexed(lista, key = { _, it -> "produkt-${it.id}" }) { i, food ->
                FoodRow(
                    food = food,
                    picked = selected[food.id],
                    favorite = food.id in favorites,
                    first = i == 0,
                    onClick = { onPick(food) },
                    onToggle = { onToggle(food) },
                    onFavorite = { onFavorite(food) }
                )
            }
        }

        // Na dole, nad klawiaturą: kolumna ma [aboveKeyboard], więc rząd jedzie
        // w górę razem z klawiaturą. Kiedyś stały pod listą bez tego i były
        // niewidoczne przez cały czas, kiedy się ich potrzebowało.
        //
        // Z zaznaczeniem stoi tu pasek „Dodaj" z sumą - pod kciukiem, w tym
        // samym miejscu co wyjścia, które w tym czasie nie są potrzebne. Stał
        // nad listą i przesuwał ją w dół przy pierwszym zaznaczeniu, akurat
        // pod palcem, który celował w następny produkt.
        if (selected.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        plural(selected.size, "zaznaczony", "zaznaczone", "zaznaczonych"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        "%.0f kcal".format(selected.values.sumOf { it.kcal }),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                TextButton(
                    onClick = onClearSelected,
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) { Text("Wyczyść") }
                Button(onClick = onAddSelected) { Text("Dodaj", fontWeight = FontWeight.Bold) }
            }
        } else {
            // Wyjścia dla tego, czego nie ma na liście. Produkt, którego nie ma
            // w katalogu, jest najczęstszym powodem porzucenia dziennika: te
            // przyciski nie mogą się chować.
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Przy jednym przycisku (składniki dania) podział na dwie linie
                // zostawiał pół szerokiego pola puste.
                val lam = if (onNewDish == null && onQuickAdd == null) " " else "\n"
                BottomAction("Nowy${lam}produkt", Modifier.weight(1f), onNewProduct)
                onNewDish?.let { BottomAction("Nowe${lam}danie", Modifier.weight(1f), it) }
                onQuickAdd?.let { BottomAction("Szybki${lam}wpis", Modifier.weight(1f), it) }
            }
        }
    }
}

/**
 * Wiersz produktu: dotknięcie otwiera porcje, gwiazdka dodaje do ulubionych,
 * okrągły plus z prawej zaznacza.
 *
 * Zaznaczony pokazuje ilość, z jaką pójdzie do dziennika - bez tego
 * dodawało się "coś" i dopiero w dzienniku było widać, ile. Plus zamiast
 * kwadratowego pola: kwadrat czytał się jak lista zadań do odhaczenia,
 * a tu się dokłada. Danie z podziałem pokazuje kalorie na porcję - tak
 * się je nakłada, sto gramów gulaszu nic nie mówi.
 */
@Composable
private fun FoodRow(
    food: Food,
    picked: Picked?,
    favorite: Boolean,
    first: Boolean,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    onFavorite: () -> Unit
) {
    if (!first && picked == null) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = if (picked != null) 2.dp else 0.dp)
            .tap(RoundedCornerShape(12.dp), onClick = onClick)
            .background(
                if (picked != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                else androidx.compose.ui.graphics.Color.Transparent
            )
            .padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(
                food.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (picked != null) {
                Text(
                    picked.label + " · %.0f kcal".format(picked.kcal),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                val porcja = food.servingG?.takeIf { food.source == FoodSource.RECIPE && it > 0.0 }
                Text(
                    buildString {
                        food.brand?.takeIf { it.isNotBlank() }?.let { append("$it · ") }
                        append(sourceLabel(food.source))
                        append(" · ")
                        if (porcja != null) append("%.0f kcal/porcja".format(food.per100.kcal * porcja / 100.0))
                        else append("%.0f kcal/100 g".format(food.per100.kcal))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        FavoriteButton(favorite, onFavorite)
        RoundIconButton(
            if (picked != null) Icons.Filled.Check else Icons.Filled.Add,
            contentDescription = if (picked != null) "Odznacz" else "Zaznacz",
            onClick = onToggle,
            size = 32,
            filled = picked != null,
            outlined = picked == null
        )
    }
}

/** Gwiazdka ulubionych - ta sama w wierszu listy i w arkuszu ilości. */
@Composable
internal fun FavoriteButton(on: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            if (on) Icons.Filled.Star else Icons.Outlined.StarBorder,
            contentDescription = if (on) "Usuń z ulubionych" else "Dodaj do ulubionych",
            tint = if (on) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Przycisk dolnego rzędu szukania: plus w kółku i dwa krótkie słowa.
 *
 * Trzy takie same, bez wyróżnionego - żaden nie jest drogą główną, główną
 * jest lista nad nimi. Napis w dwóch wierszach, bo „Nowy produkt" w jednym
 * nie mieści się w trzeciej części wąskiego ekranu przy dużej czcionce.
 */
@Composable
private fun BottomAction(label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .tap(RoundedCornerShape(12.dp), onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.AddCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(26.dp)
        )
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            lineHeight = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp),
            modifier = Modifier.padding(start = 6.dp)
        )
    }
}

private fun sourceLabel(source: FoodSource): String = when (source) {
    FoodSource.SEED -> "produkt podstawowy"
    FoodSource.OWN -> "mój produkt"
    FoodSource.RECIPE -> "moje danie"
    FoodSource.SHOP -> "tabela sklepu"
    FoodSource.OFF -> "Open Food Facts"
}

// ---- Ilość ---------------------------------------------------------------

/** Jednostka, w której podaje się ilość. [gramsPerUnit] null = wpisujesz gramy. */
internal data class AmountUnit(val label: String, val gramsPerUnit: Double?)

/**
 * Jednostki produktu: gramy, porcje nazwane, porcja producenta, opakowanie.
 *
 * Jedna lista dla dodawania i dla poprawiania wpisu. Poprawka znała dotąd
 * tylko gramy - wpis dodany jako "2 kromki" dało się zmienić wyłącznie
 * przeliczając kromki na gramy w głowie.
 */
internal fun amountUnits(food: Food): List<AmountUnit> = buildList {
    add(AmountUnit("gramy", null))
    food.portions.forEach { add(AmountUnit(it.label, it.grams)) }
    food.servingG?.let { add(AmountUnit("porcja", it)) }
    food.packageG?.let { add(AmountUnit("opakowanie", it)) }
}

/**
 * Jednostka, w której najprościej opisać gramaturę: "2 kromki" zamiast "70 g".
 *
 * Porcja pasuje, gdy gramatura to jej wielokrotność co pół - tak, jak
 * wpisuje się porcje w oknie dodawania. Inaczej zostają gramy, bo "1,37
 * kromki" jest gorsze niż "48 g".
 */
internal fun bestUnitFor(units: List<AmountUnit>, grams: Double): Pair<AmountUnit, Double> {
    units.forEach { u ->
        val g = u.gramsPerUnit ?: return@forEach
        if (g <= 0.0) return@forEach
        val ile = grams / g
        val polowki = Math.round(ile * 2) / 2.0
        if (polowki in 0.5..20.0 && kotlin.math.abs(ile - polowki) * g < 0.6) return u to polowki
    }
    return units.first() to grams
}

/** Ilość słowami - "2 × kromka · 70 g" albo "180 g". */
internal fun amountLabel(units: List<AmountUnit>, grams: Double): String {
    val (u, ile) = bestUnitFor(units, grams)
    return if (u.gramsPerUnit == null) "${fmtG(grams)} g"
    else "${fmtG(ile)} × ${u.label} · ${fmtG(grams)} g"
}

/**
 * Wybór jednostki i pole na liczbę - wspólne dla dodawania i poprawki.
 *
 * Przy zmianie jednostki liczba przestaje mieć sens ("70" gramów to nie
 * "70" kromek), więc wraca do jednej sztuki albo stu gramów.
 */
@Composable
private fun AmountInput(
    units: List<AmountUnit>,
    unit: AmountUnit,
    text: String,
    onUnit: (AmountUnit) -> Unit,
    onText: (String) -> Unit
) {
    if (units.size > 1) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            units.forEach { u ->
                if (u.label == unit.label) {
                    Button(onClick = {}) { Text(u.label) }
                } else {
                    OutlinedButton(onClick = {
                        onUnit(u)
                        onText(if (u.gramsPerUnit == null) "100" else "1")
                    }) { Text(u.label) }
                }
            }
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = onText,
        label = { Text(if (unit.gramsPerUnit == null) "gramy" else "ile") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    )
}

/** Posiłek w dopełniaczu: „do śniadania" - na przycisku i w potwierdzeniu. */
internal fun mealGenitive(meal: Meal): String = when (meal) {
    Meal.BREAKFAST -> "śniadania"
    Meal.SECOND_BREAKFAST -> "drugiego śniadania"
    Meal.LUNCH -> "obiadu"
    Meal.AFTERNOON -> "podwieczorku"
    Meal.DINNER -> "kolacji"
    Meal.SNACKS -> "przekąsek"
}

/**
 * Arkusz ilości - od dołu, pod kciukiem, zamiast okna na środku.
 *
 * Jednostki są tu po to, żeby nie trzeba było ważyć. Kolejność nie jest
 * przypadkowa: najpierw gramy (bo to jedyna jednostka, którą ma każdy
 * produkt), potem porcje nazwane, na końcu porcja producenta i opakowanie.
 *
 * Podstawiana wartość to **ostatnia gramatura tego produktu**. Jeśli zawsze
 * jesz 180 g ryżu, to podstawienie stu gramów byłoby poprawką do wykonania
 * przy każdym wpisie.
 *
 * Było tu okno z polem tekstowym: klawiatura zasłaniała pół ekranu, a dwa
 * jajka wymagały skasowania jedynki i wpisania dwójki. Teraz plus i minus
 * zmieniają ilość o krok, szybkie wartości pod spodem ustawiają ją jednym
 * dotknięciem, a dotknięcie liczby otwiera pokrętło - jak każda liczba
 * w aplikacji ([NumberEntrySheet]).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun PortionSheet(
    food: Food,
    /** Posiłek na przycisku; null przy składniku dania - wtedy [confirmLabel]. */
    meal: Meal?,
    lastGrams: Double?,
    onAdd: (grams: Double) -> Unit,
    onDismiss: () -> Unit,
    /** Ilość już wybrana - przy zmianie ilości zaznaczonego produktu. */
    startGrams: Double? = null,
    /** Napis na przycisku, gdy arkusz nie dodaje, tylko ustawia ilość. */
    confirmLabel: String? = null,
    /** Gwiazdka przy nazwie; null - bez gwiazdki. */
    favorite: Boolean? = null,
    onFavorite: () -> Unit = {}
) {
    val units = remember(food.id) { amountUnits(food) }

    // Ilość już wybrana - w tej jednostce, w której najprościej ją opisać.
    // Inaczej gramy, gdy wiadomo, ile wzięto ostatnio; w przeciwnym razie
    // pierwsza porcja nazwana, bo „dwie kromki" jest łatwiejsze niż „70 g".
    val start = remember(food.id) { startGrams?.let { bestUnitFor(units, it) } }
    var unit by remember(food.id) {
        mutableStateOf(
            start?.first
                ?: if (lastGrams != null || units.size == 1) units.first() else units[1]
        )
    }
    var ile by remember(food.id) {
        mutableStateOf(
            when {
                start != null -> start.second
                unit.gramsPerUnit == null -> lastGrams ?: 100.0
                else -> 1.0
            }
        )
    }
    var pokretlo by remember { mutableStateOf(false) }

    val wGramach = unit.gramsPerUnit == null
    val grams = Portions.gramsOf(food, Portions.Amount.Grams(ile * (unit.gramsPerUnit ?: 1.0)))
        ?.takeIf { it > 0.0 }
    val nutrients = grams?.let { Portions.nutrientsFor(food, it) }

    // Krok: gramy co 10, sztuki co jedną - a poniżej jednej co pół, bo pół
    // banana bywa, a pół grama nie.
    // Z wartosci nieokraglej (37 g, 1,5 sztuki) krok laduje na najblizszej
    // okraglej w swoja strone, a nie na 47 g.
    fun krok(w: Int) {
        ile = if (wGramach) {
            if (w > 0) Math.floor(ile / 10.0) * 10.0 + 10.0
            else (Math.ceil(ile / 10.0) * 10.0 - 10.0).coerceAtLeast(5.0)
        } else {
            if (w > 0) { if (ile < 1.0) ile + 0.5 else Math.floor(ile) + 1.0 }
            else { if (ile <= 1.0) (ile - 0.5).coerceAtLeast(0.5) else Math.ceil(ile) - 1.0 }
        }
    }
    val szybkie = if (wGramach) listOf(50.0, 100.0, 150.0, 200.0) else listOf(0.5, 1.0, 2.0, 3.0)

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        food.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        buildString {
                            food.brand?.takeIf { it.isNotBlank() }?.let { append("$it · ") }
                            append("%.0f kcal/100 g".format(food.per100.kcal))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (favorite != null) FavoriteButton(favorite, onFavorite)
            }

            if (units.size > 1) {
                Row(
                    Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    units.forEach { u ->
                        androidx.compose.material3.FilterChip(
                            selected = u.label == unit.label,
                            onClick = {
                                if (u.label != unit.label) {
                                    // „70" gramów to nie „70" kromek - liczba wraca
                                    // do jednej sztuki albo stu gramów.
                                    unit = u
                                    ile = if (u.gramsPerUnit == null) 100.0 else 1.0
                                }
                            },
                            label = { Text(u.label) }
                        )
                    }
                }
            }

            // Minus, liczba, plus - liczba duża, bo to ona jest tu decyzją.
            Row(
                Modifier.fillMaxWidth().padding(top = 18.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIconButton(
                    Icons.Filled.Remove, "Mniej",
                    onClick = { krok(-1) }, size = 48,
                    enabled = ile > (if (wGramach) 5.0 else 0.5)
                )
                Column(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .tap(RoundedCornerShape(12.dp)) { pokretlo = true }
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .widthIn(min = 96.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        fmtG(ile),
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        if (wGramach) "gramów" else "= ${grams?.let { fmtG(it) } ?: "-"} g",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                RoundIconButton(
                    Icons.Filled.Add, "Więcej",
                    onClick = { krok(1) }, size = 48
                )
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                szybkie.forEach { v ->
                    androidx.compose.material3.FilterChip(
                        selected = kotlin.math.abs(ile - v) < 0.01,
                        onClick = { ile = v },
                        label = { Text(if (v == 0.5) "½" else fmtG(v)) }
                    )
                }
            }

            // Wynik w karcie: kalorie, pasek makro i gramy - to, co pójdzie
            // do dziennika, zanim się dotknie przycisku.
            Column(
                Modifier
                    .padding(top = 14.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        nutrients?.let { "%.0f".format(it.kcal) } ?: "-",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        " kcal",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
                MacroBar(nutrients ?: Nutrients.ZERO, Modifier.padding(top = 8.dp, bottom = 8.dp))
                MacroLegend(nutrients ?: Nutrients.ZERO, trailing = grams?.let { "${fmtG(it)} g" })
            }

            Button(
                onClick = { grams?.let(onAdd) },
                enabled = grams != null,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(54.dp)
            ) {
                Text(
                    confirmLabel ?: meal?.let { "Dodaj do ${mealGenitive(it)}" } ?: "Dodaj",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (pokretlo) {
        // Skala z bieżącą wartością w środku - inaczej 37 g skakałoby do 35.
        val skala = remember(wGramach, ile) {
            val baza = if (wGramach) (1..400).map { it * 5.0 } else (1..40).map { it * 0.5 }
            (baza + ile).distinct().sorted()
        }
        NumberEntrySheet(
            title = if (wGramach) "Ile gramów" else "Ile - ${unit.label}",
            initial = ile,
            kind = NumberKind.WEIGHT,
            unit = if (wGramach) "g" else unit.label,
            values = skala,
            onDismiss = { pokretlo = false },
            onPick = { ile = it; pokretlo = false }
        )
    }
}

// ---- Szybki wpis ---------------------------------------------------------

/**
 * Wpis samych kalorii.
 *
 * Istnieje, bo obiad w restauracji nie ma kodu kreskowego ani znanego składu.
 * Makro jest opcjonalne i puste pole znaczy zero, nie brak danych - tu nie ma
 * czego nie wiedzieć, to Ty podajesz liczby.
 */
@Composable
internal fun QuickAddDialog(
    meal: Meal,
    onAdd: (name: String, kcal: Double, proteinG: Double, carbsG: Double, fatG: Double) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }

    val kcalValue = kcal.replace(',', '.').toDoubleOrNull()
    val ok = name.isNotBlank() && kcalValue != null && kcalValue > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Szybki wpis") },
        text = {
            Column {
                TextLine(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Co to było") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = { Text("kcal") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                Text(
                    "Makroskładniki są nieobowiązkowe - bez nich wpis liczy się tylko do kalorii.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MacroField("B", protein, Modifier.weight(1f)) { protein = it }
                    MacroField("W", carbs, Modifier.weight(1f)) { carbs = it }
                    MacroField("T", fat, Modifier.weight(1f)) { fat = it }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = ok,
                onClick = {
                    onAdd(
                        name.trim(),
                        kcalValue ?: 0.0,
                        protein.replace(',', '.').toDoubleOrNull() ?: 0.0,
                        carbs.replace(',', '.').toDoubleOrNull() ?: 0.0,
                        fat.replace(',', '.').toDoubleOrNull() ?: 0.0
                    )
                }
            ) { Text("Dodaj do: ${meal.label.lowercase()}") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } }
    )
}

@Composable
private fun MacroField(
    label: String,
    value: String,
    modifier: Modifier,
    onValue: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

// ---- Poprawianie wpisu ---------------------------------------------------

/**
 * Poprawienie albo usunięcie wpisu.
 *
 * Zmiana gramatury **przelicza zapisane wartości**, a nie sięga po produkt
 * do katalogu. Wpis ma własną migawkę makro i to ona jest tu prawdą: produkt
 * mógł się od tamtego dnia zmienić albo zniknąć, a poprawka gramatury nie
 * jest powodem, żeby wtorkowe śniadanie dostało dzisiejsze dane.
 */
@Composable
internal fun EntryEditDialog(
    entry: FoodLogEntry,
    /**
     * Produkt z katalogu - tylko po to, żeby znać jego porcje. Makro liczy
     * się dalej z migawki wpisu. Null, gdy produktu już nie ma albo wpis
     * powstał bez niego.
     */
    food: Food?,
    onSave: (FoodLogEntry) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val gramsMode = (entry.grams ?: 0.0) > 0.0
    val units = remember(entry.id, food?.id) {
        if (gramsMode && food != null) amountUnits(food) else listOf(AmountUnit("gramy", null))
    }
    // Wpis dodany jako "2 kromki" wraca jako dwie kromki, nie jako 70 g.
    val start = remember(entry.id, food?.id) {
        if (gramsMode) bestUnitFor(units, entry.grams!!) else null
    }
    var unit by remember(entry.id, food?.id) { mutableStateOf(start?.first ?: units.first()) }
    var text by remember(entry.id, food?.id) {
        mutableStateOf(
            if (start != null) fmtG(start.second) else fmtG(entry.nutrients.kcal)
        )
    }

    val value = text.replace(',', '.').toDoubleOrNull()
    val updated = value?.takeIf { it > 0.0 }?.let { v ->
        if (gramsMode) {
            val g = roundGram(v * (unit.gramsPerUnit ?: 1.0))
            entry.copy(
                grams = g,
                nutrients = entry.nutrients.scaled(g / entry.grams!!)
            )
        } else {
            entry.copy(nutrients = entry.nutrients.copy(kcal = v))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.name) },
        text = {
            Column {
                if (gramsMode) {
                    AmountInput(units, unit, text, onUnit = { unit = it }, onText = { text = it })
                } else {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("kcal") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(10.dp))
                val n: Nutrients = updated?.nutrients ?: entry.nutrients
                Text("%.0f kcal".format(n.kcal), style = MaterialTheme.typography.titleLarge)
                Text(
                    buildString {
                        if (gramsMode) append("%.0f g · ".format(updated?.grams ?: entry.grams))
                        append("B %.1f · W %.1f · T %.1f".format(n.proteinG, n.carbsG, n.fatG))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                enabled = updated != null,
                onClick = { updated?.let(onSave) }
            ) { Text("Zapisz") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDelete) { Text("Usuń") }
                TextButton(onClick = onDismiss) { Text("Anuluj") }
            }
        }
    )
}

// ---- Własny produkt ------------------------------------------------------

/**
 * Wpisanie produktu, którego nie ma w żadnej bazie.
 *
 * Otwiera się po skanie, który się nie rozwiązał: kodu nie ma w Open Food
 * Facts, brakuje mu danych albo nie było zasięgu. Kod kreskowy zostaje
 * zapisany razem z produktem, więc **drugi skan tego samego opakowania
 * znajdzie go już lokalnie** - to jest cały sens wpisywania go tutaj,
 * zamiast szybkim wpisem samych kalorii.
 *
 * Nazwa i marka bywają znane z Open Food Facts nawet wtedy, gdy wartości
 * odżywczych tam nie ma - wtedy przychodzą wypełnione, bo przepisywanie
 * nazwy z opakowania to najwięcej pisania w całej tej ścieżce.
 */
@Composable
internal fun OwnProductDialog(
    barcode: String?,
    initialName: String?,
    initialBrand: String?,
    onSave: (Food) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName.orEmpty()) }
    var brand by remember { mutableStateOf(initialBrand.orEmpty()) }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var serving by remember { mutableStateOf("") }
    var pack by remember { mutableStateOf("") }

    fun liczba(s: String): Double? = s.replace(',', '.').toDoubleOrNull()

    val kcalValue = liczba(kcal)
    val ok = name.isNotBlank() && kcalValue != null && kcalValue > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nowy produkt") },
        text = {
            // Przewijane: z polami porcji okno jest wyzsze niz to, co zostaje
            // nad klawiatura.
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (barcode != null) {
                    Text(
                        "kod $barcode - zapamiętamy go, więc następnym razem " +
                            "wystarczy zeskanować",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                TextLine(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nazwa") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextLine(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text("Marka (opcjonalnie)") },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                )

                Text(
                    "Wartości z etykiety, na 100 g. Węglowodany bez błonnika, " +
                        "tak jak podaje je polska etykieta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                )

                OutlinedTextField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = { Text("kcal / 100 g") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MacroField("B", protein, Modifier.weight(1f)) { protein = it }
                    MacroField("W", carbs, Modifier.weight(1f)) { carbs = it }
                    MacroField("T", fat, Modifier.weight(1f)) { fat = it }
                }

                // Porcja z etykiety. Bez niej zeskanowana zupka 70 g dawala sie
                // wpisac tylko w gramach - a na opakowaniu stoi "1 porcja",
                // nie waga, i za kazdym razem trzeba bylo ja przepisywac.
                Text(
                    "Ile waży porcja i całe opakowanie - nieobowiązkowe. Potem " +
                        "wystarczy wybrać \"1 porcja\" zamiast wpisywać gramy.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MacroField("porcja, g", serving, Modifier.weight(1f)) { serving = it }
                    MacroField("opakowanie, g", pack, Modifier.weight(1f)) { pack = it }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = ok,
                onClick = {
                    onSave(
                        Food(
                            servingG = liczba(serving)?.takeIf { it > 0.0 },
                            packageG = liczba(pack)?.takeIf { it > 0.0 },
                            barcode = barcode?.takeIf { it.isNotBlank() },
                            name = name.trim(),
                            brand = brand.trim().takeIf { it.isNotBlank() },
                            per100 = Nutrients(
                                kcal = kcalValue ?: 0.0,
                                proteinG = liczba(protein) ?: 0.0,
                                carbsG = liczba(carbs) ?: 0.0,
                                fatG = liczba(fat) ?: 0.0
                            ),
                            source = FoodSource.OWN,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            ) { Text("Zapisz i dodaj") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } }
    )
}

/** Liczba bez zbędnego zera po przecinku - „70", nie „70.0". */
private fun fmtG(v: Double): String =
    if (kotlin.math.abs(v - Math.round(v)) < 0.05) Math.round(v).toString()
    else "%.1f".format(v)
