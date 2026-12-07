# Zasady spec-driven development

Specyfikacja powstaje **przed** kodem i jest źródłem prawdy dla implementacji.
Kod niezgodny ze specem to błąd w jednym z nich - rozstrzyga człowiek, nie
poprawiamy po cichu żadnego.

## Kiedy spec

- **Zawsze**, także dla literówki w napisie. Głębokość reguluje wypełnienie,
  nie wybór szablonu - jest jeden: `SPEC-TEMPLATE.md`.
- Szablon i specy leżą razem, w tym katalogu.

## Nazwa pliku

`SPEC-{NNN}-{RRRR-MM-DD}-{tytul-kebab}.md`

- `NNN` = najwyższy istniejący numer + 1, trzy cyfry (`SPEC-002`).
  Sprawdź: `ls .ai/specs/SPEC-[0-9]*`.
- data = dzień utworzenia speca, nie wdrożenia.
- tytuł po polsku, bez ogonków, małymi literami, z łącznikami
  (`licznik-serii`, `pauza-na-zegarku`).

## Wypełnianie

- Sekcja nieistotna → „n/d". **Nagłówek zostaje, sekcji się nie usuwa** -
  „n/d" to decyzja, pusta sekcja to przeoczenie.
- **Sekcje 6 (baza) i 7 (protokół zegarek ↔ telefon) nigdy nie są „n/d",
  jeśli zadanie ich dotyczy** - także wtedy, gdy zmiana wydaje się drobna.
  Nowa pozycja w `Seed.LIBRARY` albo `FoodSeed` to sekcja 6 = TAK.
  Nowe pole w odpowiedzi `WatchApi` to sekcja 7 = TAK.
- Projekty z nazwy: `GymBro`, `gymbro-watch`. Nie „aplikacja", nie „front".
- Kryteria akceptacji w formie `Given ... when ... then ...`, numerowane
  `K1`, `K2`... Każde ma wiersz w sekcji 10 (test albo kroki ręczne).
- Nie wymyślaj wymagań. Niejasność → sekcja 12 i pytanie do człowieka.
- Spec dłuższy niż 1-2 ekrany → zadanie do podziału na kilka speców.
- Liczby z badań i od trenera idą do `GymBro/docs/*.md` (progresja,
  kalorie, skład ciała) - spec je wskazuje, nie powtarza.

## Statusy

| Status | Znaczy | Ustawia |
|---|---|---|
| `draft` | piszemy, są otwarte pytania | `/spec` |
| `accepted` | człowiek zaakceptował, otwartych pytań brak | `/spec` po akceptacji |
| `in-progress` | trwa implementacja | `/implement` |
| `done` | zacommitowane i wypchnięte na `master` | `/merge` |

## Dziennik

Sekcja 13 dostaje wiersz po każdej istotnej zmianie: akceptacja, decyzja
w trakcie, rozjazd z rzeczywistością, wynik bramek, commit, push.
`Data | Krok | Notatka`, krok to nazwa komendy (`/implement`).

## Zmiana zachowania wdrożonej funkcji

Nowy spec, nie edycja starego. W sekcji 1 odnośnik do poprzedniego
(`SPEC-001`), w sekcji 5 kryteria opisujące nowe zachowanie. Spec ze
statusem `done` zmienia się tylko w dzienniku.

Funkcje sprzed tego procesu specu nie mają - opisuje je `CLAUDE.md`.
Spec do zmiany takiej funkcji zaczyna się w sekcji 1 od tego, co jest dziś.
