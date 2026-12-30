# SPEC-013: Skok ciężaru przy ćwiczeniu, Profil bez sprzętu

| Pole | Wartość |
|---|---|
| ID | SPEC-013 |
| Data | 2026-12-30 |
| Status | done |
| Obszar | GymBro |
| Gałąź | master |

Zastępuje bazę sprzętu z SPEC-009, SPEC-010 i SPEC-012. Ręczny wybór ciężaru na zegarku: SPEC-014.

## 1. Problem

1. **Skok ciężaru ustawia się w złym miejscu.** Dziś plus wynika z maszyny, stosu, talerzyka albo kompletu talerzy wpisanych w Profilu. Chcę powiedzieć przy ćwiczeniu w planie: następnym razem o tyle.
2. **Za dużo ustawień sprzętu.** 51 pozycji, zakresy, gryf, talerze, mały talerzyk. Pozycja „Maszyna" nic nie mówi, a 1,15 kg trafiło za pierwszym razem w złe pole.
3. **Zmiana bez ostrzeżenia.** Wyjście strzałką z ekranu Profilu nie pyta o niezapisane zmiany, choć edytor jednostki pyta.

## 2. Cel

Przy ćwiczeniu w planie stoi jedna liczba „Zwiększaj ciężar o", a plus i propozycja po treningu idą dokładnie o nią.

## 3. Zakres

**W zakresie:**

- pole „Zwiększaj ciężar o" przy każdym ćwiczeniu w planie, osobno w każdej jednostce
- skok na start dobrany do partii i sprzętu dla każdego ćwiczenia w bazie (tabela w sekcji 4)
- dodając ćwiczenie, od razu widać pole na skok, z podpowiedzią; można je zostawić puste
- plus i minus o tę liczbę: trwający trening, poprawka serii, edytor jednostki, zegarek
- propozycja większego ciężaru: ciężar z treningu plus ta liczba
- Profil bez „Sprzęt i obciążenia": znikają maszyny, gryf, talerze, talerzyk i filtr sprzętu
- nowe ćwiczenie: obowiązkowy rodzaj (sztanga, hantle, hantel, wyciąg, maszyna, kettlebell, guma, masa ciała) zamiast pozycji ze sprzętu
- pokrętło ciężaru na telefonie: dowolny ciężar, nie tylko wielokrotność skoku
- pytanie o niezapisane zmiany przy wyjściu z ekranu „Cel" w Profilu

**Poza zakresem:**

- kiedy aplikacja proponuje więcej (powtórzenia, zapas, zastój) - zmienia się tylko o ile
- tryby progresji: pełna, bez ciężaru, bez powtórzeń, wyłączona
- historia, serie i ciężary w planach
- kod zegarka

## 4. Plan

Kroki:

1. Skok w dwóch miejscach. `exercise.weight_step` (kolumna już jest) to skok na start danego ćwiczenia, `plan_item.step_kg` (nowa) to skok w planie. Dodanie ćwiczenia do jednostki, także z gotowego planu, przepisuje pierwszy do drugiego i od tej chwili liczy się ten z planu. Skoki na start wylicza jedna funkcja w `data/Seed.kt` z tabeli niżej.
2. `StepLadder` jako jedyne miejsce liczące plus, minus, progi propozycji i zejście z ciężaru. Zejście: wielokrotność skoku najbliższa 90%, co najmniej jeden skok.
3. `ProgressionEngine`, `ProgressionAdvisor`, `ProgressionReview`: bez talerzy i końca stosu. Większy ciężar to zawsze jeden skok; reguły „kiedy", razem z progiem 5%, zostają.
4. `WatchApi`: `step` to skok z planu, `ladder` puste. `snap` nie poprawia już ciężaru - zapisuje się to, co przyszło.
5. `UnitEditor`, dział „Progresja": „Zwiększaj ciężar o" z przyciskami 1,25, 2,5, 5 i „wpisz...". Widać je przy każdym ćwiczeniu z ciężarem, także przy progresji wyłączonej, bo plus działa zawsze. Idzie do szkicu jednostki, jak reszta.
6. Pokrętło ciężaru: kręci się pełnymi kilogramami, a pod nim jest przewijany rząd końcówek co 0,05 kg. Każdy dotychczasowy ciężar (73,6, 36,15) da się tak ustawić.
7. `ProfileScreen`: bez sprzętu, „Cel" pyta przy strzałce, systemowym wstecz i ponownym dotknięciu zakładki, jeśli coś się na nim zmieniło.
8. Biblioteka planów i wybór ćwiczeń: bez filtra z Profilu. Karta planu dalej mówi, jakiego sprzętu wymaga.
9. Usunięcie nieużywanego kodu: `Gear*`, `GearWeights`, `PlateCalculator`, `Seed.GEAR_OF`, `Seed.NEEDS`. `Loading.fmt` zostaje.
10. `docs/progresja.md` i `CLAUDE.md`.

11. Formularz nowego ćwiczenia: pole „Skok ciężaru". Po wybraniu partii i rodzaju wpisuje się samo według tabeli, da się je zmienić albo wyczyścić. Puste zapisuje się jako brak skoku: aplikacja nie proponuje wtedy większego ciężaru, tylko powtórzenia, a plus i minus chodzą co 2,5 kg (kettlebell co 4), żeby ciężar dało się ustawić. Przy masie ciała i gumach pola nie ma. Tak samo działa puste pole w edytorze jednostki („bez skoku"). Po dodaniu ćwiczenia do jednostki skok widać od razu na jego karcie.

**Skoki na start** (kg; para hantli: na jeden hantel). To konwencja, nie wynik badań; trafia do `docs/progresja.md`:

| Partia | Sztanga | Hantle | Wyciąg | Maszyna |
|---|---|---|---|---|
| nogi, pośladki | 5 | 2,5 | 2,5 | 5 |
| łydki | 5 | 2,5 | 2,5 | 5 |
| plecy | 2,5 | 2,5 | 2,5 | 2,5 |
| klatka | 2,5 | 2,5 | 1,25 | 2,5 |
| barki | 2,5 | 1 | 1,25 | 2,5 |
| biceps, triceps | 2,5 | 1 | 1,25 | 2,5 |
| brzuch | 2,5 | 1 | 2,5 | 2,5 |
| przedramiona | 1 | 1 | 1,25 | 2,5 |
| inna | 2,5 | 2,5 | 2,5 | 2,5 |

Wyjątki po nazwie, bo sama partia nie odróżnia dużego ruchu od małego:

- maszyny na nogi i pośladki, które pracują jednym stawem (prostowanie, uginanie, przywodzenie, odwodzenie, ławka rzymska): 2,5
- martwy ciąg z podwyższenia (partia plecy): 5
- rozpiętki z hantlami: 1; wyciskanie hantli na barki i triceps: 2,5
- wyciskanie na wyciągu stojąc: 2,5
- kettlebell zawsze 4; ciężar dołożony do masy ciała: 2,5

**Twoje ćwiczenia z ustawionym ciężarem (plan FBW)** dostają skoki z tego, co widać w historii (40 → 42,3, 70 → 72,3, 80 → 82,3 to po talerzyku 1,15 na stronę):

| Ćwiczenia | Skok |
|---|---|
| wyciskanie leżąc, wiosłowanie sztangą, OHP, przysiad | 2,3 |
| wyciskanie hantli skos, wiosłowanie jednorącz, bułgarskie przysiady | 2,3 |
| uginanie supinowane i młotkowe, francuskie hantlem, unoszenie bokiem, rozpiętki na skosie | 1 |
| prostowanie na wyciągu, prostowanie nad głową, face pull, uginanie na wyciągu | 1,15 |
| ściąganie drążka | 2,5 |

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| Ogólne maszyny w Profilu (poprzednia wersja tego speca) | „Maszyna" nic nie mówi; użytkownik zrezygnował |
| Talerze tylko dla sztangi i hantli | użytkownik chce skoku przy ćwiczeniu i niczego w Profilu |
| Skok przy ćwiczeniu, wspólny dla wszystkich planów | użytkownik ustawia go w planie; progresja i tak liczy się osobno w jednostce (SPEC-007) |

## 5. Kryteria akceptacji

- [x] **K1.** Given skok 1,15 i ciężar 35, when daję plus na telefonie albo na zegarku, then jest 36,15, a minus wraca do 35.
- [x] **K2.** Given to samo ćwiczenie w dwóch jednostkach, when zmieniam skok w jednej, then w drugiej zostaje.
- [x] **K3.** Given ćwiczenie z bazy, when dodaję je do jednostki, then skok jest już wpisany według tabeli: przysiad 5, wyciskanie leżąc 2,5, unoszenie hantli bokiem 1, prostowanie na wyciągu 1,25, kettlebell 4.
- [x] **K4.** Given wykonany cel powtórzeń i spełnione reguły progresji, when kończę trening, then propozycja to ciężar z treningu plus jeden skok.
- [ ] **K5.** Given ciężar 36,15 wysłany z zegarka, when telefon zapisuje serię, then w historii jest 36,15.
- [ ] **K6.** Given pokrętło ciężaru, when wybieram 73,6 przy skoku 2,5, then da się to zapisać, a plus daje 76,1.
- [x] **K7.** Given Profil, when go otwieram, then nie ma sprzętu, maszyn, gryfu ani talerzy, a wszystkie plany i ćwiczenia są widoczne.
- [x] **K8.** Given nowe ćwiczenie bez rodzaju, when próbuję zapisać, then się nie da; masa ciała jest zwykłym wyborem.
- [x] **K9.** Given zmiana na ekranie „Cel", when wychodzę strzałką, then jest pytanie; bez zmiany pytania nie ma.
- [x] **K10.** Given baza z telefonu, when przechodzi migrację, then serie, treningi, plany i ciężary są bez zmian.
- [ ] **K11.** Given nowe własne ćwiczenie, when wybieram partię i rodzaj, then skok podpowiada się sam, a po wyczyszczeniu ćwiczenie dalej się zapisuje.
- [x] **K12.** Given plan FBW z telefonu, when przechodzi migrację, then jego 18 ćwiczeń ma skoki z drugiej tabeli, a pozostałe pozycje planów z pierwszej.
- [x] **K13.** Given ręcznie zmieniony skok w planie, when dodaję to samo ćwiczenie do innej jednostki, then tam jest skok na start, a mój zostaje.

## 6. Zmiany w bazie danych

TAK, `GymBro/app/src/main/java/pl/gymbro/data/Schema.kt`:

- `VERSION`: 35 → 36, `V36_STATEMENTS`, gałąź w `onUpgrade`, wywołanie w `onCreate`, wpis w `LISTY` w `GymBro/tools/schemat.sh`
- kolumny: `plan_item.step_kg REAL`, bez wartości domyślnej; zapis przez `roundKg`
- indeksy: bez zmian
- migracja danych: `exercise.weight_step` dla wszystkich ćwiczeń z ciężarem według tabeli (dziś ma go tylko 21 kettlebelli), potem `plan_item.step_kg` z ćwiczenia, a pozycjom z ustawionym ciężarem według reguły: sztanga i hantle ze skokiem 2,5 albo 5 dostają 2,3, a wyciąg z 1,25 dostaje 1,15. Ciężarów, serii i powtórzeń nie rusza
- świeża baza wstawia bibliotekę od razu ze skokami, tą samą funkcją
- tabele `gear_item`, `plate`, `gym_profile` i kolumny `exercise.gear_id`, `user_profile.limited_weights` zostają nieczytane - tabel z danymi użytkownika nie kasujemy
- droga z wersji starszych niż 35 tworzy pustą `gear_item` (schemat ma się zgadzać), katalogu już nie wstawia
- nowe pozycje w `Seed.LIBRARY`: nie
- kolejność: próba na kopii, świeża kopia z telefonu do `GymBro/kopie/`, instalacja, porównanie

## 7. Protokół zegarek ↔ telefon

TAK, bez zmiany formatu:

- `/units` i stan: `step` = skok z planu, `ladder` = pusta lista. Obecna paczka na zegarku przy pustej liście chodzi krokiem `step`, więc **kodu QR przy tym specu nie trzeba**
- serie z zegarka zapisują się z przysłanym ciężarem, bez dociągania do talerzy
- kolejka offline: polecenia bez zmian
- `tools/check.js`: scenariusz pustej listy ze skokiem 1,15

## 8. Teksty użytkownika

TAK, telefon:

- `ui/UnitEditor.kt`: „Zwiększaj ciężar o"
- `ui/ExercisePicker.kt`: „Skok ciężaru", „Wybierz rodzaj, żeby zapisać"
- znikają teksty sprzętu i talerzy w Profilu oraz „Cięższego ciężaru nie złożysz z twoich talerzy"

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| GymBro | `data/Schema.kt`, `data/Models.kt`, `data/Repos.kt` | skok w planie, odczyt bez sprzętu |
| GymBro | `gym/StepLadder.kt`, `gym/ProgressionEngine.kt`, `gym/ProgressionAdvisor.kt`, `gym/ProgressionReview.kt`, `gym/LiveSession.kt`, `gym/ExerciseForm.kt`, `gym/Loading.kt` | liczenie po skoku |
| GymBro | `net/WatchApi.kt` | `step`, pusta lista, zapis bez poprawiania |
| GymBro | `ui/UnitEditor.kt`, `ui/LiveWorkout.kt`, `ui/EditSetDialog.kt`, `ui/NumberPad.kt`, `ui/ExercisePicker.kt`, `ui/ProfileScreen.kt`, `ui/PlanLibraryScreen.kt`, `ui/StepPicker.kt`, `ui/UnitDraft.kt`, `ui/PlanEditorScreen.kt`, `ui/WorkoutScreen.kt`, `ui/SessionDetailScreen.kt`, `ui/ExerciseReview.kt`, `ui/Components.kt`, `MainActivity.kt` | ekrany |
| GymBro | `data/Gear*.kt`, `gym/Gear*.kt`, `gym/PlateCalculator.kt`, `ui/Gear*.kt`, `data/Seed.kt`, `data/PlanLibrary.kt`, `data/Cache.kt`, `data/Kg.kt` | usunięte albo skrócone |
| GymBro | testy sprzętu, talerzy, progresji i planów | nowe reguły |
| gymbro-watch | `tools/check.js` | scenariusz, bez zmiany paczki |
| - | `GymBro/docs/progresja.md`, `GymBro/tools/schemat.sh`, `CLAUDE.md`, `README.md`, `GymBro/README.md` | opis reguł |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | `StepLadderTest`: `plus i minus ida o skok z planu`; `check.js`: `pusta drabinka: plus o krok z planu` |
| K2 | `UnitDraftTest`: `skok nalezy do pozycji planu, nie do cwiczenia` |
| K3 | `WeightStepTest`: `skok na start zalezy od partii i sprzetu`, `kazde cwiczenie z ciezarem ma skok` |
| K4 | `ProgressionAdvisorTest`: `propozycja to jeden skok z planu` |
| K5 | przegląd `WatchApi.snap`; na telefonie przy pierwszym treningu |
| K6 | `StepLadderTest`: `z 73,6 plus daje 76,1`; na telefonie pokrętło w edytorze, wyjście bez zapisu |
| K7 | na telefonie: Profil i Plan → Stwórz nowy plan |
| K8 | na telefonie: nowe ćwiczenie bez rodzaju, wyjście bez zapisu |
| K9 | na telefonie: Profil → Cel, zmiana, strzałka, „Nie zapisuj" |
| K10 | próba na kopii i porównanie telefonu przed i po |
| K11 | `ProgressionAdvisorTest`: `bez skoku rosna powtorzenia, nie ciezar`; na telefonie formularz, wyjście bez zapisu |
| K12 | próba na kopii bazy: wypisane 18 pozycji FBW; to samo na telefonie po instalacji |
| K13 | `UnitDraftTest`: `dodane cwiczenie bierze skok na start` |

## 11. Bramki jakościowe

- [x] `GymBro/tools/gr.sh :app:testDebugUnitTest`
- [x] `GymBro/tools/gr.sh :app:assembleDebug`
- [x] `GymBro/tools/schemat.sh` na kopii po migracji
- [x] `cd gymbro-watch && node tools/check.js`

## 12. Ryzyka i decyzje otwarte

Do akceptacji:

- **Aplikacja przestaje znać talerze.** Skok 2,3 trafia w to, co złożysz, dopóki starcza talerzyków 1,15; dalej może wypaść ciężar, którego nie ułożysz, i wtedy wybierasz go ręcznie.
- **Obie tabele skoków w sekcji 4.** Liczby są moją propozycją, każdą da się potem zmienić przy ćwiczeniu.
- **Znika filtr „tylko to, co zrobię na swoim sprzęcie"**, bo znika lista sprzętu. Każdy widzi wszystkie plany.
- **Propozycja nigdy nie przeskoczy dwóch skoków naraz**, nawet po dużym przekroczeniu celu.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-28 | /spec | pierwsza wersja („ogólny sprzęt"), niewdrożona |
| 2026-12-30 | /spec | napisany od nowa po porównaniu z innymi aplikacjami. Użytkownik: maszyny i talerze znikają z Profilu, skok ustawia się przy ćwiczeniu w planie |
| 2026-12-30 | /spec | na prośbę użytkownika: skoki na start według partii i sprzętu zamiast 2,5 kg na wszystko, skok podawany od razu przy dodawaniu ćwiczenia |
| 2026-12-30 | /spec | zaakceptowany („wdrażaj") z poprawką: skok nieobowiązkowy, bo nie każde ćwiczenie go ma |
| 2026-12-30 | /implement | start |
| 2026-12-30 | /implement | kod, dokumenty i testy gotowe; próba migracji na duplikacie kopii z 28.12: liczby wierszy, ciężary i serie bez zmian, 18 pozycji FBW z oczekiwanym skokiem, `schemat.sh` zgodny |
| 2026-12-30 | /implement | telefonu nie ma w `adb devices` - migracja czeka. Do tego czasu `data/Repos.kt` nie czyta ani nie zapisuje `plan_item.step_kg` |
| 2026-12-30 | /implement | migracja na telefonie: wersja 36, `integrity_check` ok, `set_entry`, `session` i liczby w `plan_item` identyczne z kopią sprzed; skoki 18 pozycji FBW jak w tabeli, bez skoku tylko trzy pozycje z masą ciała. Różnią się wyłącznie dzienne wpisy doliczane przy otwarciu (`daily_metric`, `nutrition_target`, `tdee_estimate`). Nowych awarii nie ma |
| 2026-12-30 | /implement | `data/Repos.kt` czyta i zapisuje `step_kg`, gotowy plan przepisuje skok z ćwiczenia |
| 2026-12-30 | /runcheck | testy JVM ✅, `assembleDebug` ✅, `schemat.sh` na kopii po migracji ✅, `check.js` ✅ |
| 2026-12-30 | /commit | reviewer: REJECTED. 1) bez skoku i bez zadanego ciężaru `raisesWeight` dalej obiecuje i liczy większy ciężar dla sztangi, hantli, wyciągu i maszyny; 2) `progresja.md` krok 1 opisuje zniesioną zmianę wielkości skoku; 3) krok 3 nie mówi, że duże przekroczenie dopuszcza skok 5-10%. Bez commita, czeka na decyzję |
| 2026-12-30 | /improve | „popraw i wypchnij": trzy uwagi blokujące, do tego podpis „ciężar bez zmian" w treningu, `GymBro/README.md` i komentarze. Zejście minusem do 0 kg na zegarku naprawia SPEC-014. Migracja bez zmian, bo leży już na telefonie |
| 2026-12-30 | /runcheck | testy JVM ✅, `assembleDebug` ✅, `schemat.sh` ✅, `check.js` ✅; zainstalowane na telefonie, ekrany niesprawdzone (telefon zablokowany) - obrazek jest rysunkiem |
| 2026-12-30 | /commit | reviewer: REJECTED za jeden przykład w `progresja.md` (cel „Siła"), kod bez uwag. Przykład poprawiony i pilnowany testem, bramki powtórzone ✅ |
| 2026-12-30 | /commit | reviewer: APPROVED. K5, K6, K7, K8, K9 i K11 czekają na sprawdzenie na odblokowanym telefonie |
| 2026-12-30 | /commit | a7a964d, f3c56b4 |
| 2026-12-30 | /merge | push na `origin/master` |
| 2026-12-30 | telefon | ekrany przejrzane na telefonie, bez zapisywania: Profil bez sprzętu (K7), formularz bez rodzaju nie daje zapisać (K8), Cel pyta tylko po zmianie (K9), plus 20 → 21 i minus z powrotem, pokrętło z końcówkami co 0,05. Zostaje: zapis z pokrętła (K6), zapis nowego ćwiczenia (K11) i ciężar z zegarka w historii (K5). Propozycje sprzed migracji zostały ze starymi skokami, zastąpi je następny trening |
