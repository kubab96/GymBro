# SPEC-009: Baza sprzętu - skąd biorą się ciężary

| Pole | Wartość |
|---|---|
| ID | SPEC-009 |
| Data | 2026-12-28 |
| Status | done |
| Obszar | GymBro |
| Gałąź | master |

Część 1 z 3. Dalej: SPEC-010 (ekrany i wybór sprzętu), SPEC-011 (tytuł poprawki na zegarku).

## 1. Problem

Na wyciągu nie da się zapisać 36,15 kg, bo aplikacja nie wie, na czym robisz ćwiczenie. Dziś wiedza o sprzęcie leży w czterech miejscach, które o sobie nie wiedzą:

- lista „co mam" w Profilu (`owned_equipment`) - filtruje plany, ale nie zna ciężarów
- gryf i talerze - tylko sztanga i hantle, jeden gryf na wszystko
- „Krok ciężaru" przy pojedynczym ćwiczeniu - nigdzie niewypełniony, więc każdy wyciąg i maszyna idą co 2,5 kg
- rodzaj sprzętu ćwiczenia (sztanga, wyciąg, maszyna) - sam rodzaj, nie konkretna rzecz

**Oczekiwane** (decyzja użytkownika z 28.12): jedna baza sprzętu, każde ćwiczenie wskazuje pozycję z bazy, a ciężary i progresja wynikają z tej pozycji.

## 2. Cel

Ciężar każdego ćwiczenia, na telefonie, na zegarku i w progresji, liczy się z jednej pozycji w bazie sprzętu.

## 3. Zakres

**W zakresie:**

- baza sprzętu z gotowym katalogiem: wolne ciężary, wyciągi i 17 najpopularniejszych maszyn plus „inna maszyna" (tabela w sekcji 4)
- każde ćwiczenie z biblioteki i każde własne ma od razu wybrany sprzęt
- jedno miejsce liczące progi ciężaru dla wszystkich rodzajów sprzętu
- przeniesienie obecnych ustawień tak, żeby **żaden ciężar się nie zmienił**

**Poza zakresem:**

- ekrany bazy i wybór sprzętu przy ćwiczeniu - SPEC-010
- dwa urządzenia w jednym ćwiczeniu (np. dwa różne wyciągi) - to dwa ćwiczenia
- zapisywanie sprzętu przy każdej serii w historii
- nowe ćwiczenia w bibliotece
- rzadkie maszyny jako osobne pozycje (łydki siedząc, hip thrust, przysiad z pasem, unoszenie bokiem...) - da się je dodać jako własne

## 4. Plan

Pozycja w bazie ma nazwę, rodzaj z listy `Gear` i jeden z trzech sposobów na ciężar. Cały katalog jest w bazie od początku, a znacznik „mam" mówi, co stoi na siłowni:

| Sposób | Przykład | Co się ustawia |
|---|---|---|
| składany z talerzy | sztanga, hantle skręcane | masa gryfu; talerze są wspólne dla całej bazy |
| zakresy | wyciąg, maszyna, gotowe hantle, kettlebelle | jeden albo kilka zakresów „od - do - co ile", np. 5-40 co 5 i 40-100 co 10; dokładany talerzyk |
| bez ciężaru | masa ciała, gumy, ławka, drążek | nic |

Na start każda pozycja z zakresami ma jeden, bez górnej granicy: od 2,5 co 2,5 kg, a kettlebelle od 4 co 4 kg. Zakresy idą po sobie: następny zaczyna się tam, gdzie kończy poprzedni, albo wyżej, wspólny ciężar liczy się raz, a „do" puste może mieć tylko ostatni. Zakresy zamiast wypisywania liczb podpatrzone w Alpha Progression.

Katalog, każda pozycja z osobnym ciężarem:

| Dział | Pozycje |
|---|---|
| Wolne ciężary | sztanga prosta, gryf łamany, trap bar, hantle (para), hantel (jeden), kettlebell |
| Wyciągi | wyciąg górny, wyciąg do wiosłowania, wyciąg regulowany, brama |
| Maszyny - nogi | suwnica, maszyna do hack przysiadu, maszyna do prostowania nóg, maszyna do uginania nóg, maszyna do odwodzenia i przywodzenia nóg, maszyna do łydek |
| Maszyny - góra | maszyna do wyciskania na klatkę, maszyna butterfly, maszyna do wyciskania nad głowę, maszyna do wiosłowania, maszyna do ściągania z góry, maszyna do podciągania i dipów z asystą, maszyna na biceps, maszyna na triceps |
| Maszyny - inne | maszyna na brzuch, maszyna Smitha, atlas, inna maszyna |
| Bez ciężaru | masa ciała, gumy, ławki, stojaki, drążki i reszta obecnej listy |

Pozycja nazywa się jak sprzęt, nigdy jak ćwiczenie: „maszyna do wiosłowania", nie „wiosłowanie".

Ławka rzymska zostaje w „Ławkach i stojakach", ale z zakresem co 2,5 kg, bo jej dwa ćwiczenia mają dziś ciężar.

Przypisanie ćwiczeń idzie po nazwie, z jednej listy w kodzie. Przykłady: „Suwnica" i „Wspięcia na palce na suwnicy" → suwnica, „Wyprosty nóg na maszynie" → maszyna do prostowania nóg, „Ściąganie drążka" → wyciąg górny, „Rozpiętki na bramie" → brama, „Face pull" i „Prostowanie na wyciągu górnym" → wyciąg regulowany, „Uginanie sztangi łamanej" → gryf łamany, „Hip thrust" → sztanga prosta (a „Hip thrust na maszynie" → inna maszyna), podciąganie i pompki → masa ciała. Podobne ruchy dzielą maszynę: łydki stojąc i siedząc → maszyna do łydek, wyciskanie skos → maszyna do wyciskania na klatkę, T-bar → maszyna do wiosłowania, przysiad wahadłowy → maszyna do hack przysiadu, dipy na maszynie → maszyna na triceps. Ćwiczenia bez popularnej maszyny (hip thrust, przysiad z pasem, unoszenie bokiem) → „inna maszyna". Własne ćwiczenie dostaje główną pozycję swojego rodzaju, a na maszynie - „inną maszynę".

Zera nie ma wśród progów: minus zatrzymuje się na najlżejszym, jak dotąd na zegarku. Ciężar przy masie ciała (dipy z obciążeniem) chodzi co 2,5 kg od bieżącego, jak dziś.

Kroki:

1. Migracja V35 (sekcja 6), katalog i lista przypisań w `Seed`. Nazwy `Gear` zapisane dotąd czytają się dalej: „maszyny na plecy" rozwijają się na wiosłowanie i ściąganie, dawne „przysiad z pasem" i „maszyna do hip thrustu" na inną maszynę, „komplet maszyn" na wszystkie maszyny oraz ławki, stojaki, drążek i poręcze - dotąd obejmował je po cichu, bez tego znikłby przysiad. Dawny „wyciąg" to wszystkie cztery wyciągi.
2. Filtr „co da się zrobić" (`Seed.NEEDS`) rozumie nowe pozycje i dalej przyjmuje zamienniki, np. atlas zamiast prostowania nóg.
3. Jedna czysta funkcja progów na pozycję: następny w górę i w dół, najbliższy, lista, lista wygodnych. Środek to istniejące `PlateCalculator` i `StepLadder`; znika wybór `LoadMode.of(...)` albo krok powtarzany w ośmiu plikach.
4. Siatka kroku liczona od stosu, nie od bieżącego ciężaru: 36,15 to 35 + talerzyk, więc następne jest 37,5, a nie 38,65. Ciężar spoza siatki zostaje początkiem własnej, jak dziś.
5. Na nową funkcję przechodzą: trening, poprawka serii, historia, edytor jednostki, `WatchApi`, `ProgressionEngine`, `ProgressionReview`.
6. `owned_equipment`, `gym_profile.bar_kg` i `exercise.weight_step` przestają być czytane; kolumny zostają. „Co mam" wynika ze znacznika przy pozycji.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| dwa kroki w Profilu (wyciąg, maszyny) i wyjątek przy ćwiczeniu | piąte miejsce z wiedzą o sprzęcie; użytkownik wybrał bazę |
| usunięcie rodzaju sprzętu z ćwiczenia | rodzaj czyta zegarek, filtry i gotowe plany; zostaje, ustawiany z pozycji |

## 5. Kryteria akceptacji

- [x] **K1.** Given baza z telefonu przed migracją, when porównuję progi każdego ćwiczenia z historii i z planów przed i po, then są identyczne.
- [x] **K2.** Given baza po migracji, when patrzę na pozycje, then jest cały katalog, sztanga ma gryf 10 kg, wyciągi i maszyny idą co 2,5 kg, a „mam" jest przy sztandze, hantlach, wyciągach i wszystkich maszynach (dziś zaznaczony „Komplet maszyn").
- [x] **K3.** Given pozycja z krokiem 2,5 i talerzykiem 1,15, when idę w górę od 35, then wychodzi 36,15, 37,5, 38,65, 40; w dół tą samą drogą.
- [x] **K4.** Given pozycja z zakresem 5-80 co 5, when stoję na brzegu, then dalej nie idzie, także na zegarku.
- [x] **K5.** Given pozycja z talerzykiem, when progresja szuka podwyżki z 35, then dostaje 36,15; bez talerzyka 37,5.
- [x] **K6.** Given zegarek na końcu przysłanej listy, a sprzęt idzie wyżej, when naciskam plus, then ciężar zostaje na siatce.
- [x] **K7.** Given biblioteka i własne ćwiczenia, when sprawdzam każde, then ma dokładnie jedną pozycję tego samego rodzaju co dziś, a ćwiczenia na maszynach - tę z listy przypisań.
- [x] **K8.** Given pozycja z zakresami 5-40 co 5 i 40-100 co 10, when idę w górę od 35, then wychodzi 40, 50, 60, a na 100 koniec; w dół z 50 wraca na 40, potem 35.

## 6. Zmiany w bazie danych

TAK.

- `VERSION`: 34 → 35, `V35_STATEMENTS`, gałąź w `onUpgrade`
- nowa tabela `gear_item`: `name`, `kind` (nazwa `Gear`), `equipment` (rodzaj), `load` (talerze / zakresy / bez), `bar_kg`, `ranges` (zakresy zapisane tekstem), `small_kg`, `owned`, `is_custom`, `position`
- nowa kolumna `exercise.gear_id` (po migracji wypełniona w każdym wierszu)
- indeksy: `exercise(gear_id)`
- migracja danych: cały katalog, „mam" z `owned_equipment`, gryf z `gym_profile` do każdej sztangi; ćwiczenia dostają pozycję z listy przypisań, a własne - główną swojego rodzaju; każdy inny `weight_step` niż domyślny dostaje osobną pozycję. Serie, plany i talerze nietknięte
- odwracalność: downgrade'u nie ma; niczego nie kasujemy
- `onCreate` i `onUpgrade`: lista wołana z obu i dopisana do `LISTY` w `GymBro/tools/schemat.sh`; świeża instalacja dostaje ten sam katalog
- `Seed.LIBRARY`: bez zmian
- kolejność: próba na duplikacie kopii, kopia z telefonu do `GymBro/kopie/`, dopiero potem instalacja

## 7. Protokół zegarek ↔ telefon

TAK - zmienia się tylko zawartość `ladder`, `atMin` i `atMax`, bez nowych pól.

- zgodność: obecna paczka na zegarku chodzi po przysłanej liście, więc działa bez aktualizacji
- znany koniec stosu, dolny i górny, zawsze jest na liście (dalej niż 20 progów idą same płyty); urwana lista miała miękki koniec i zegarek go mijał
- dwa skrajne progi listy przy końcu miękkim to sam stos: za końcem zegarek idzie odstępem dwóch ostatnich i z talerzykiem schodziłby z siatki
- kolejka offline: bez zmian, polecenia niosą sam ciężar
- `check.js`: scenariusz K6. `fuzz.js`: bez zmian w kopii `WatchApi`, puszczony jako bramka

## 8. Teksty użytkownika

TAK, drobne: istniejąca lista sprzętu w Profilu pokazuje nowe nazwy pozycji, a propozycje piszą 36,15 kg w całości, nie „36,2". Gdy kończy się stos, a nie talerze, powód mówi „To najcięższy ciężar na tym sprzęcie". Pole „Krok ciężaru" przy ćwiczeniu działa dalej do SPEC-010 i daje ćwiczeniu własną pozycję w bazie, a jego opis podaje krok na start: 4 kg przy kettlebellu, 2,5 kg przy reszcie. Na najlżejszej płycie silnik pisze „To najlżejszy ciężar na tym sprzęcie. Zostań przy nim.", zamiast obiecywać lżejszy.

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| GymBro | `data/Schema.kt`, `tools/schemat.sh` | V35 |
| GymBro | `data/Gear.kt`, `data/Seed.kt` | katalog maszyn, przypisania, zamienniki |
| GymBro | `data/Models.kt`, `data/Repos.kt` | pozycja sprzętu, przypisanie |
| GymBro | nowe `gym/GearWeights.kt`, `data/GearItem.kt`, `data/GearCatalog.kt` | progi z jednego miejsca |
| GymBro | `gym/ProgressionEngine.kt`, `gym/ProgressionReview.kt`, `gym/ProgressionAdvisor.kt`, `gym/LiveSession.kt`, `net/WatchApi.kt` | korzystają z niego |
| GymBro | `ui/LiveWorkout.kt`, `ui/EditSetDialog.kt`, `ui/NumberPad.kt`, `ui/UnitEditor.kt`, `ui/SessionDetailScreen.kt`, `ui/ExerciseReview.kt`, `ui/UnitDraft.kt`, `ui/ExercisePicker.kt`, `ui/GearPicker.kt`, `ui/WorkoutScreen.kt` (importy) | korzystają z niego |
| GymBro | testy: nowe `GearWeightsTest`, `GearCatalogTest`; zmienione `GearTest`, `PlanLibraryTest`, `WeightStepTest`, `ProgressionAdvisorTest`, `ProgressionEngineTest` | nowe reguły |
| GymBro | `docs/progresja.md`, `CLAUDE.md` | skąd progi; talerzyk w propozycjach; zejście na ustawialny ciężar |
| gymbro-watch | `tools/check.js` | scenariusz K6 |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | `GearWeightsTest`: `po przeniesieniu progi sa te same co przed`; na kopii bazy zapytanie: każde ćwiczenie z planów i historii ma pozycję swojego rodzaju z tym samym krokiem i gryfem |
| K2 | zapytanie na kopii po próbnej migracji i na kopii po instalacji |
| K3 | `GearWeightsTest`: `talerzyk wchodzi miedzy progi stosu`, `z 36,15 nastepny prog to 37,5` |
| K4 | `GearWeightsTest`: `najlzejszy i najciezszy zatrzymuja`, `zegarek ze znanym koncem dochodzi do niego i staje`; `check.js`: twarde brzegi |
| K5 | `ProgressionAdvisorTest`: `propozycja na wyciagu z talerzykiem`; `ProgressionEngineTest`: to samo przed pierwszą serią |
| K6 | `GearWeightsTest`: `lista konczy sie samym stosem`, `zegarek nie wychodzi poza sprzet ani z siatki`; `check.js`: plus za końcem listy |
| K7 | `GearCatalogTest`: `kazde cwiczenie z biblioteki ma sprzet swojego rodzaju`, `cwiczenie na maszynie ma maszyne z listy`; na kopii: zero ćwiczeń z pustym `gear_id` |
| K8 | `GearWeightsTest`: `przejscie miedzy zakresami w gore i w dol`, `wspolny ciezar zakresow liczy sie raz` |

## 11. Bramki jakościowe

- [x] `GymBro/tools/gr.sh :app:testDebugUnitTest`
- [x] `GymBro/tools/gr.sh :app:assembleDebug`
- [x] `GymBro/tools/schemat.sh` na kopii po migracji
- [x] `cd gymbro-watch && node tools/check.js`
- [x] `cd gymbro-watch && node tools/fuzz.js`

## 12. Ryzyka i decyzje otwarte

1. **Założenie:** propozycje używają talerzyka, skoro progresja ma wynikać ze sprzętu (35 → 36,15). Na 35 kg to 3% zamiast 7%, więc podwyżki będą częstsze i mniejsze.
2. Ryzyko: zmiana dotyka liczenia ciężaru wszędzie naraz. Dlatego K1 sprawdza, że bez zmian w ustawieniach nic się nie rusza.

3. Ryzyko: cztery wyciągi mają osobne ustawienia. Jeśli na siłowni to jedno urządzenie, krok trzeba zmienić w każdym albo przepiąć ćwiczenia na jeden.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-28 | /spec | utworzony jako „Talerzyk na wyciągu" |
| 2026-12-28 | /spec | przepisany: użytkownik chce jednej bazy sprzętu zamiast osobnych kroków; podział na SPEC-009, 010, 011 |
| 2026-12-28 | /spec | na życzenie użytkownika: katalog maszyn od razu w bazie, wszystkie obecne ćwiczenia z przypisanym sprzętem, własna lista ciężarów |
| 2026-12-28 | /spec | na życzenie użytkownika lista maszyn skrócona z 32 do najpopularniejszych; reszta to „inna maszyna" albo własna pozycja |
| 2026-12-28 | /spec | po porównaniu z Alpha Progression i openGym: lista maszyn zostaje, zamiast własnej listy ciężarów - zakresy (decyzja użytkownika) |
| 2026-12-28 | /spec | zaakceptowany przez użytkownika, razem z założeniami z sekcji 12 |
| 2026-12-28 | /implement | start; doprecyzowane z kodu: co obejmował „komplet maszyn", brak zera wśród progów, pełny zapis 36,15 w propozycjach |
| 2026-12-28 | /implement | migracja V35, katalog, `GearWeights` i podpięcie gotowe. Próba na kopii z 16.12: 791 serii i 66 pozycji planu bez zmian, zero ćwiczeń bez sprzętu, kroki i gryf te same, `schemat.sh` zgodny. Testy, build, `check.js` (843) i `fuzz.js` zielone |
| 2026-12-28 | /implement | przy okazji: progresja kettlebella idzie co 4 kg jak plus na ekranie, dotąd silnik brał na sztywno 2,5 |
| 2026-12-28 | /implement | **stop: telefonu nie ma w `adb devices`.** Zostaje: kopia, instalacja, porównanie, potem odczyt nowych kolumn w `Repos.kt` (pozycja ćwiczenia, „mam", gryf, krok z formularza, sprzęt nowych ćwiczeń), pokaz, recenzja, commit |
| 2026-12-28 | /implement | migracja na telefonie: kopia `przed-baza-sprzetu`, instalacja (kabel zrywał przesyłanie, paczka poszła w kawałkach z sumą kontrolną), kopia `po-baza-sprzetu`. Wersja 35, wszystkie tabele z tą samą liczbą wierszy (835 serii), tonaż i plany te same, zero ćwiczeń bez sprzętu, `schemat.sh` zgodny, `awarie.txt` bez nowych wpisów |
| 2026-12-28 | /implement | `Repos.kt` czyta nowe kolumny; obejrzane na telefonie: Profil (33 pozycje, gryf 10 kg), lista sprzętu, jednostka B z tymi samymi ciężarami. Zapis z formularza ćwiczenia i z Profilu sprawdzony tylko zapytaniami na kopii, nie na telefonie, żeby nie ruszać danych |
| 2026-12-28 | /runcheck | ✅ testy, build, `check.js` 843/843, `fuzz.js` 200 przebiegów bez błędu, `schemat.sh` zgodny |
| 2026-12-28 | /commit | ❌ reviewer: REJECTED, bez commita. (1) K4: przy znanym końcu stosu lista dla zegarka urywa się po 20 progach i zegarek mija koniec, np. 5-80 z talerzykiem dochodzi do 85; (2) K6: lista od ciężaru spoza siatki kończy się talerzykiem i zegarek schodzi z płyt; (3) `ProgressionAdvisor.weightDown` liczy gołe 90%, z 35 kg na wyciągu daje 31,5. Migracji V35 uwagi nie dotyczą |
| 2026-12-28 | /improve | na zgodę użytkownika, uwagi z review: (1) lista dla zegarka układana drogą `neighbour`, ze znanym końcem stosu zawsze na liście; (2) końce miękkie to dwie płyty także przy ciężarze spoza siatki, zera nie ma; (3) zejście w doradcy przez `GearWeights.backOff` - płyta najbliższa 90%, nie mniej niż jedna (35 → 32,5, 100 → 90), a gdy lżej się nie da, cel powtórzeń. Drobne: cofnięcie znad końca stosu, notatka silnika na najlżejszej płycie, rodzaj sprzętu zostaje po zmianie nazwy ćwiczenia |
| 2026-12-28 | /improve | test `zejscie ponizej dolu zakresu` przepisany z 72,0 na 72,3 - 72 nie da się złożyć z talerzy. Nowe testy idą przepisaną regułą zegarka; po cofnięciu poprawek padają |
| 2026-12-28 | /runcheck | ✅ 712 testów, build, `check.js` 843/843, `fuzz.js` 200 przebiegów bez błędu, `schemat.sh` zgodny |
| 2026-12-28 | /improve | poprawiona wersja wgrana na telefon: wersja bazy 35, wszystkie sumy przed i po takie same, `awarie.txt` bez zmian |
| 2026-12-28 | /commit | reviewer: APPROVED. Droga zegarka z prawdziwego `krokCiezaru` zgodna z telefonem na 15 661 startach. Zostaje na później, poza tym specem: plus z ciężaru 0 na zegarku przy talerzyku daje najpierw 1,15; minus przy kroku 5,67 potrafi zejść na 0 |
| 2026-12-28 | /merge | commity `bdced06` (GymBro) i `92f1828` (zegarek), push na `origin/master`; paczka zegarka bez zmian w działaniu, kod QR wysłany |
