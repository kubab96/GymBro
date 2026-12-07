# SPEC-001: Licznik serii na partię

| Pole | Wartość |
|---|---|
| ID | SPEC-001 |
| Data | 2026-12-06 |
| Status | done |
| Obszar | GymBro |
| Gałąź | master |

Przeniesiony 2026-12-06 z `specs/licznik-serii/` (proces sprzed `.ai/`;
oryginał, plan i zadania w historii gita, commit `d6ab241`). Kryteria
zachowały numery `W1`-`W18`, bo wskazują je komentarze w kodzie i testach.

## 1. Problem

Z rozmów z Arkadiuszem Czerwem (kanał Pawła Albrechta i odcinek
3LvK1ioFKKw): o tym, czy partia rośnie, decyduje w pierwszym przybliżeniu
liczba serii w tygodniu, a punktem odniesienia jest około 10 serii na partię.

Aplikacja liczyła to **po fakcie** - Progres pokazywał serie z ostatnich
7 dni. Nie mówiła nic **przy układaniu planu**, a to tam zapada decyzja.
Przykład: z jednostki A wylatuje wiosłowanie, bo maszyna była zajęta trzy
razy z rzędu - i nikt nie zauważa, że plecy spadły w planie z 12 do 6 serii
tygodniowo. Wychodziło to po miesiącu w Progresie albo wcale.

## 2. Cel

Przy edycji planu widać serie tygodniowo na partię dla całego planu,
a zmiana, która wyprowadza partię poza 10-20 serii, jest opisana od razu.

## 3. Zakres

**W zakresie:**

- licznik w edytorze jednostki (z ostrzeżeniami) i na liście jednostek planu (bez)
- częstotliwość jednostek z historii z 4 tygodni
- dolny próg 10 zamiast 6, wspólny dla Progresu i planu

**Poza zakresem:**

- blokada zapisu albo pytanie „na pewno?" - aplikacja opisuje, nie ocenia
- poprawianie planu za użytkownika („dodaj 2 serie wiosłowania")
- liczenie w trakcie treningu i na podsumowaniu
- zgadywanie partii własnego ćwiczenia z nazwy
- partie pomocnicze (wyciskanie to klatka, nie klatka plus pół tricepsa)
- hamulec 20 serii w propozycjach po treningu (`docs/progresja.md`, krok 5) - osobny spec
- pole „treningów w tygodniu" przy planie
- rozbicie „nóg" na przód i tył uda - osobny spec, jeśli kiedyś
- zegarek: planu się na nim nie układa, a zegarek nic nie liczy

## 4. Plan

Kroki:

1. Jeden dolny próg 10 w `data/VolumeLandmarks.kt` (`MINIMUM` 6 znika).
2. Partia przy pozycji planu: `PlanItem.muscleGroup`, pole denormalizowane jak `exerciseName`; `PlanRepository.items` dokłada `e.muscle_group`, `UnitDraft.add` przepisuje ją z `Exercise`.
3. Cała arytmetyka w czystej funkcji `gym/PlanVolume.kt`: `frequency`, `weeklySets`, `warnings(before, after)`. Progi tylko z `VolumeLandmarks`.
4. `SessionRepository.strengthSessionStarts(fromMs)`: początki sesji z co najmniej jedną serią roboczą.
5. `ui/PlanVolumeCard.kt`: karta, napis o częstotliwości, `MuscleRow` przeniesiony z `ProgressScreen.kt`; wejście licznika ładuje jedna funkcja `loadPlanVolume`.
6. Licznik w `UnitEditorScreen`: „przed" = zapisane pozycje szkicu, „po" = `draft.items` przez `derivedStateOf`; pozostałe jednostki z planu edytowanej jednostki.
7. Licznik na liście jednostek (`PlanEditorScreen`, `reloadPlans`), pod jednostkami.
8. Sprawdzenie na telefonie.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| osobna mapa `exerciseId → partia` obok szkicu | druga rzecz do synchronizacji przy dodaniu ćwiczenia, zysk żaden |
| każda jednostka zawsze raz w tygodniu | zaniża FBW o połowę |
| pole „treningów w tygodniu" przy planie | migracja i jeszcze jedno ustawienie |
| średnia z 4 tygodni zawsze dzielona przez 4 | zaniżała licznik czterokrotnie przez pierwszy miesiąc i po każdej przerwie |
| ostrzeżenie o stanie planu zamiast o skutku zmiany | plan z celowo małą objętością ostrzegałby przy każdej edycji i ostrzeżenia przestałyby być czytane |
| karta nad listą jednostek | kilka partii spychało jednostki za krawędź ekranu |

## 5. Kryteria akceptacji

Zachowanie sprzed zmiany (opis stanu z 2026-12-06):

- [x] **W1.** Given serie z ostatnich 7 dni, when otwieram Trening → Progres, then widzę „Partie w ostatnich 7 dniach": sylwetkę zabarwioną według serii roboczych (pełny kolor przy 20) i wiersz na każdą partię z choć jedną serią - liczba, różnica do poprzednich 7 dni, pasek, jednozdaniowy opis.
- [x] **W2.** Given serie rozgrzewkowe, when liczę partie, then się nie liczą.
- [x] **W3.** Given ćwiczenie, when liczę partie, then liczy się w całości do swojej jednej partii (wyciskanie - sama klatka).
- [x] **W4.** Given własne ćwiczenie bez partii, when liczę, then dostaje partię „inne": osobny wiersz w Progresie, nie świeci na sylwetce.
- [x] **W5.** Given brak serii w 7 dniach, when otwieram Progres, then widzę „Brak serii w ostatnich 7 dniach. Po treningu policzą się tu same."

Zmiana:

- [x] **W6.** Given edytuję jednostkę aktywnego planu, when zmieniam serie, dodaję albo usuwam ćwiczenie, then pod listą ćwiczeń serie tygodniowo na partię dla całego planu przeliczają się od razu ze szkicu.
- [x] **W7.** Given partia na progu 10 albo wyżej, when zmiana w szkicu sprowadza ją poniżej, then jest wyróżniona i opisana („plecy: 12 → 6 serii w tygodniu, poniżej około 10"); Zapisz działa jak zawsze.
- [x] **W8.** Given partia do 20 serii, when zmiana wyprowadza ją powyżej 20, then wyróżnienie i opis jak w W7.
- [x] **W9.** Given partia, której zmiana nie dotknęła, when leży poza zakresem, then nie dostaje ostrzeżenia.
- [x] **W10.** Given Progres i edycja planu, when oceniam liczbę serii, then obowiązuje ten sam próg 10 i ta sama granica 20.
- [x] **W11.** Given edytuję jednostkę planu nieaktywnego, when liczę, then licznik liczy ten plan, nie aktywny.
- [x] **W12.** Given ćwiczenia z partią „inne", when liczę plan, then nie wchodzą do licznika i nie dają ostrzeżeń.
- [x] **W13.** Given plan z jedną jednostką i jednym ćwiczeniem, when patrzę na licznik, then widzę jedną partię, bez wymyślonych zer.
- [x] **W14.** Given historia z 4 tygodni, when liczę serie tygodniowo, then każda jednostka wchodzi tyle razy, ile treningów siłowych tygodniowo przypada na jednostkę (3 w tygodniu, plan A/B → 1,5 raza); wynik zaokrąglony po zsumowaniu; pierwszy trening w oknie później niż 4 tygodnie temu → średnia od niego, najmniej za tydzień.
- [x] **W15.** Given licznik planu, when patrzę pod niego, then stoi, z ilu treningów w tygodniu jest liczony („liczone na 3 treningi w tygodniu, średnia z 4 tygodni").
- [x] **W16.** Given Progres, when partia ma 1-9 serii, then opis „poniżej progu, od którego zwykle widać wzrost"; 10-20 - „w typowym zakresie produktywnym"; pełny kolor sylwetki dalej przy 20.
- [x] **W17.** Given brak treningów siłowych w 4 tygodniach, when liczę, then każda jednostka raz w tygodniu, a napis mówi „liczone po jednym razie na jednostkę - brak treningów z ostatnich 4 tygodni".
- [x] **W18.** Given otwieram plan (lista jednostek), when patrzę pod jednostki, then widzę ten sam licznik co w edytorze (W14-W17), bez ostrzeżeń.

## 6. Zmiany w bazie danych

NIE. `muscle_group` jest już w `exercise`, sesje w `session`. `PlanItem.muscleGroup` to pole w modelu, nie kolumna `plan_item`.

## 7. Protokół zegarek ↔ telefon

NIE. `PlanItem` dostał pole, ale `WatchApi` składa JSON pole po pole (`JSONObject.put`), więc nowe pole nie wypływa do zegarka i skrót `/units` się nie zmienia (sprawdzone).

## 8. Teksty użytkownika

TAK, telefon: napis o częstotliwości (W15, W17) i ostrzeżenia (W7, W8) w `ui/PlanVolumeCard.kt`; opisy progów w Progresie (W16).

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| GymBro | `data/VolumeLandmarks.kt` | jeden dolny próg 10 |
| GymBro | `data/Models.kt`, `data/Repos.kt` | `PlanItem.muscleGroup`, `strengthSessionStarts` |
| GymBro | `gym/PlanVolume.kt` | nowy - częstotliwość, serie na partię, ostrzeżenia |
| GymBro | `ui/PlanVolumeCard.kt` | nowy - karta, `MuscleRow`, `loadPlanVolume` |
| GymBro | `ui/ProgressScreen.kt` | wiersz z karty |
| GymBro | `ui/UnitEditor.kt`, `ui/UnitDraft.kt` | licznik w edytorze |
| GymBro | `ui/PlanEditorScreen.kt` | licznik na liście jednostek |
| GymBro | testy: `PlanVolumeTest`, `VolumeLandmarksTest`, `UnitDraftTest` | nowe i dopisane |
| - | `GymBro/docs/progresja.md`, `CLAUDE.md` | 10 serii (Czerw), zdanie przy edytorze |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| W1, W4, W5 | telefon: Progres jak przed zmianą; W5 - kod bez zmian, na telefonie niewidziany |
| W2 | zapytanie `workingSetsByMuscle` bez zmian (`is_warmup = 0`) |
| W3 | `PlanVolumeTest`: `wyciskanie liczy sie tylko do klatki` |
| W6 | `UnitDraftTest`: `dodane cwiczenie niesie swoja partie`; telefon: C - ściąganie drążka 4 → 1 seria przelicza kartę od razu |
| W7 | `PlanVolumeTest`: `zejscie z dwunastu na szesc ostrzega`, `usuniecie jedynego cwiczenia na partie ostrzega jak zejscie do zera`; telefon: „plecy: 10 → 8 serii w tygodniu, poniżej około 10" |
| W8 | `PlanVolumeTest`: `przejscie powyzej dwudziestu ostrzega` |
| W9 | `PlanVolumeTest`: `partia od zawsze ponizej progu nie ostrzega`, `zmiana w zakresie nie ostrzega`; telefon: nogi 9 i barki 8 bez ostrzeżenia |
| W10, W16 | `VolumeLandmarksTest`: `dziewiec serii jest ponizej progu, dziesiec w zakresie`, `dwadziescia w zakresie, dwadziescia jeden juz nie` |
| W11 | kod: `loadPlanVolume(plan.programId)` |
| W12 | `PlanVolumeTest`: `inne i pusta partia nie wchodza do licznika` |
| W13 | `PlanVolumeTest`: `plan z jednym cwiczeniem ma jedna partie` |
| W14 | `PlanVolumeTest`: `trzy treningi w tygodniu i dwie jednostki to poltora raza kazda`, `trzy treningi w ostatnim tygodniu to trzy w tygodniu, nie trzy czwarte`, `pierwszy trening trzy dni temu liczy sie jak za pelny tydzien`, `zaokraglenie po zsumowaniu, nie przy kazdej jednostce` |
| W15 | telefon: „Liczone na 2,5 treningu w tygodniu - średnia z ostatnich 4 tygodni." |
| W17 | `PlanVolumeTest`: `bez treningow z czterech tygodni kazda jednostka raz` |
| W18 | kod: lista i edytor wołają te same `loadPlanVolume` i `PlanVolume.weeklySets`; telefon: te same liczby co w edytorze |

## 11. Bramki jakościowe

- [x] `GymBro/tools/gr.sh :app:testDebugUnitTest` - 637 testów, zero błędów (2026-12-06)
- [x] `GymBro/tools/gr.sh :app:assembleDebug`

## 12. Ryzyka i decyzje otwarte

- Pojedynczy trening po przerwie daje 1 w tygodniu - liczby w pierwszym tygodniu po przerwie zaniżone, potem same się prostują.
- „Treningi siłowe" to sesje z serią roboczą; bez „Treningu siłowego" z kafelka (`phone_set`) i importu z Health Connect - nie mają jednostek.
- Jednorazowy trening z innego planu podbija częstotliwość aktywnego o kilkanaście procent - w granicach tego, co licznik ma łapać.
- Niesprawdzone na urządzeniu: W5, W8, W11, W17 - pokryte testami albo kodem bez zmian.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-06 | spec | zakres przyjęty w rozmowie o filmach Czerwa; próg 10 wspólny dla Progresu i planu |
| 2026-12-06 | plan | W14 liczy średnią od pierwszego treningu w oknie, najmniej za tydzień |
| 2026-12-06 | wdrożenie | partia jako klucz bez spacji na brzegach, małymi literami („Plecy" i „plecy" to jedna partia); tygodnie w W14 pełne (`ceil`, 1-4); `Frequency.perWeek == null` = brak treningów (W17) |
| 2026-12-06 | wdrożenie | sprawdzone na telefonie na planie FBW (A/B/C), edycja bez zapisu |
| 2026-12-06 | commit | `d6ab241` |
| 2026-12-06 | migracja | przeniesiony z `specs/licznik-serii/` do `.ai/specs/` |
