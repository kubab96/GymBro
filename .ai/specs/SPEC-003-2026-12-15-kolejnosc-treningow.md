# SPEC-003: Kolejność treningów w planie

| Pole | Wartość |
|---|---|
| ID | SPEC-003 |
| Data | 2026-12-15 |
| Status | in-progress |
| Obszar | GymBro, gymbro-watch |
| Gałąź | master |

## 1. Problem

Jak jest dziś: kolejności treningów nie ma nigdzie zapisanej. Telefon (`WatchApi.nextPlanId`, `TrainingHome`) i zegarek (`przeliczKolejna`) biorą jednostkę robioną najdawniej.

- Nie da się ułożyć A, A, B, C, C, A bez robienia kopii jednostek.
- Jednostki z innego planu nie da się włączyć do kolejności, można ją tylko zrobić jednorazowo.
- Zrobienie C zamiast B na stałe zamienia kolejność: A, C, B, A, C, B.
- Następnego treningu nie da się ustawić ręcznie.
- Ćwiczenia w jednostce przestawia się strzałkami ukrytymi na dole rozwiniętej karty.

## 2. Cel

Plan ma własną, ułożoną przez użytkownika kolejność jednostek z powtórkami i jednostkami z innych planów, a telefon i zegarek wskazują z niej ten sam następny trening.

## 3. Zakres

**W zakresie:**

- kolejność w planie: ekran planu, zmiana kolejności, dodawanie z listy i z innego planu
- reguła „co następne" i ręczne ustawienie następnego
- przytrzymaj i przesuń oraz strzałki: w kolejności i w ćwiczeniach jednostki
- zakładka Trening i wybór jednostki na zegarku
- licznik serii na partię liczony według kolejności

**Poza zakresem:**

- wspólna progresja ćwiczenia z kilku jednostek - SPEC-004
- układanie kolejności i ręczne ustawienie następnego na zegarku
- dni tygodnia przy jednostkach
- kopiowanie jednostek
- kolejność w gotowych planach z `PlanLibrary` - po dodaniu każda jednostka raz

## 4. Plan

**Reguła „co następne".** Miejsce w kolejności przesuwa skończony trening z co najmniej jedną serią. Szukamy jego jednostki od bieżącego miejsca w przód, z przejściem przez koniec listy; następna jest pozycja za znalezioną. Trening spoza kolejności niczego nie rusza. Miejsce wynika z historii od punktu startu (`order_from`, `order_start`), więc trening dosłany później albo usunięty uwzględnia się sam.

Kroki:

1. Baza: tabela `program_slot`, dwie kolumny w `program`, migracja (sekcja 6).
2. `gym/UnitOrder.kt`: czysta funkcja reguły i oznaczeń (zrobione, pominięte, następne, przed nami).
3. `ProgramRepository`: odczyt i zapis kolejności, ustawienie następnego. Nowa jednostka dochodzi na koniec kolejności. Usunięcie planu przenosi jego jednostki stojące w kolejności innego planu do tamtego planu.
4. `ui/Reorder.kt`: przestawianie przytrzymaniem i strzałki, wspólne dla kolejności i ćwiczeń.
5. Ekran planu: lista kolejności, pełne ekrany „Kolejność" i „Dodaj do kolejności". Kolejność to szkic z przyciskiem Zapisz i pytaniem `LeaveGuard`.
6. Edytor jednostki: strzałki na wierzchu karty, przesuwanie. Rozwinięta karta zwija się na czas przesuwania.
7. `TrainingHome`, `WorkoutScreen`: następna, co potem, pozostałe jednostki.
8. `PlanVolume`: każda pozycja kolejności liczy się osobno. Jednostka otwarta z planu FBW liczy się w FBW, także pożyczona.
9. `WatchApi` i zegarek (sekcja 7), kod QR.
10. `CLAUDE.md`: baza, zakładki, protokół.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| kopie jednostek (A1, A2) | każdą zmianę trzeba powtarzać, progresja się rozjeżdża |
| zapisany wskaźnik następnej jednostki | psuje się po usunięciu treningu i po treningu dosłanym z zegarka |
| pominięta jednostka czeka | decyzja użytkownika: przepada |
| jednostka z innego planu jako kopia | decyzja użytkownika: ta sama jednostka |
| kolejność jako rząd pigułek | długie nazwy się nie mieszczą |

## 5. Kryteria akceptacji

Reguła:

- [x] **K1.** Given kolejność A, A, B, C, C, A, when robię treningi po kolei, then następne to A, A, B, C, C, A i znów od początku.
- [x] **K2.** Given kolejność A, B, C i kolej na B, when robię C, then następne jest A, potem B, a B z tego obiegu jest oznaczone jako pominięte.
- [x] **K3.** Given trening jednostki spoza kolejności albo trening bez żadnej serii, when go kończę, then następna się nie zmienia.
- [x] **K4.** Given trening usunięty z historii albo dosłany z zegarka po czasie, when liczę następną, then wynik jest taki, jakby historia od początku tak wyglądała.
- [ ] **K5.** Given kolejność na ekranie planu, when dotykam pozycji i wybieram „Ustaw jako następny", then Trening pokazuje ją jako następną, a kolejność idzie dalej od tego miejsca.
- [x] **K6.** Given trwający trening, when zmieniam kolejność, then po jego zakończeniu nadal się liczy; when ustawiam następny ręcznie, then ten trening już go nie przesuwa.

Plan:

- [ ] **K7.** Given ekran planu, when go otwieram, then widzę pionową listę kolejności: powtórki pod rząd w jednym wierszu („2 razy z rzędu"), zrobione z ptaszkiem, pominięte z kreską, następna wyróżniona; długa nazwa kończy się wielokropkiem; powyżej pięciu wierszy jest „Pokaż całą".
- [ ] **K8.** Given „Zmień kolejność", when przytrzymuję i przesuwam wiersz albo używam strzałek, then zmienia miejsce; nazwa widoczna w całości; Zapisz zapisuje, wyjście bez zapisu pyta. Ostatniej pozycji nie da się usunąć.
- [ ] **K9.** Given „Dodaj jednostkę", when wybieram plusem jednostki i liczbę powtórek, then dochodzą na koniec kolejności.
- [ ] **K10.** Given „Z innego planu", when dodaję Push z PPL, then stoi w FBW z podpisem „z planu PPL", a zmiana jego ćwiczeń widoczna jest w obu planach.
- [ ] **K11.** Given Push z PPL w kolejności FBW, when usuwam PPL, then pytanie mówi, że Push zostanie w FBW, i po usunięciu tam zostaje z ćwiczeniami.
- [ ] **K12.** Given jednostka stojąca w kolejności, when ją usuwam, then pytanie mówi, z jakich planów zniknie, a następna wskazuje najbliższą pozostałą.
- [ ] **K13.** Given nowa jednostka w planie, when ją tworzę, then stoi na końcu kolejności.
- [ ] **K14.** Given edytor jednostki, when przytrzymuję i przesuwam kartę ćwiczenia albo dotykam strzałek na zwiniętej karcie, then ćwiczenie zmienia miejsce w szkicu.
- [x] **K15.** Given jednostka dwa razy w kolejności, when patrzę na licznik serii na partię, then liczy się dwa razy w obiegu.

Trening, zegarek, migracja:

- [ ] **K16.** Given zakładka Trening, when ją otwieram, then na górze jest następna, pod nią „Potem" z kolejnymi, niżej pozostałe jednostki planu bez powtórek, także te spoza kolejności.
- [x] **K17.** Given wybór jednostki na zegarku, when go otwieram, then jednostki idą od następnej, bez powtórek, najwyżej cztery, następna na zielono.
- [x] **K18.** Given zegarek bez łączności, when kończę trening, then wskazuje tę samą następną co telefon po synchronizacji, także przy A, A i gdy odpowiedź na zakończenie zginęła.
- [x] **K19.** Given istniejący plan, when aktualizuję aplikację, then ma każdą jednostkę raz w dotychczasowej kolejności, a następna jest ta sama co przed aktualizacją.

## 6. Zmiany w bazie danych

TAK

- `VERSION`: 33 → 34, lista `V34_STATEMENTS`, gałąź w `onUpgrade`
- tabele i kolumny: `program_slot(id, program_id → program ON DELETE CASCADE, plan_id → plan ON DELETE CASCADE, position)`; w `program`: `order_from` (ms, od kiedy liczymy treningi) i `order_start` (pozycja startowa), obie `INTEGER NOT NULL DEFAULT 0`
- indeksy: `program_slot(program_id, position)`
- migracja danych: po jednej pozycji na jednostkę według `plan.position, id`; `order_start` = jednostka wskazana dotychczasową regułą; `order_from` = chwila migracji, a przy trwającym treningu jego początek. Istniejące wiersze bez zmian
- odwracalność: downgrade'u nie ma, niczego nie kasujemy
- `onCreate` i `onUpgrade`: lista wołana z obu, dopisana do `LISTY` w `GymBro/tools/schemat.sh`
- nowe pozycje w `Seed.LIBRARY` albo `FoodSeed`: brak
- kolejność: przed instalacją kopia bazy do `GymBro/kopie/`, po migracji druga kopia i `schemat.sh`

Każda zmiana kolejności ustawia `order_start` na dotychczasową następną (usunięta → najbliższa za nią), więc ptaszki z bieżącego obiegu znikają.

## 7. Protokół zegarek ↔ telefon

TAK

- `GET /units` dostaje parametr `order=1` od nowego zegarka. Odpowiedź: `units` bez powtórek od najbliższej, nowe pola `order` (numery jednostek po kolei), `pos` (miejsce następnej), `orderFrom`, `counted` (30 ostatnich policzonych treningów: `localId`, a przy zaczętym na telefonie numer sesji). `next` zostaje
- zegarek dolicza do `pos` swoje zakończenia, których nie ma w `counted`, zaczęte po `orderFrom` i z serią. Zakończenie wysłane, ale jeszcze nieobjęte nową odpowiedzią `/units`, liczy dalej - leży pod własnym kluczem `gymbro-konce`. Świeża odpowiedź zostawia tylko te, których FINISH czekał w chwili pytania: resztę telefon zna i policzył albo odrzucił z powodem. Sama data ostatniego treningu nie wystarcza: przy A, A policzyłaby go dwa razy albo wcale
- nowy telefon, stara paczka: bez `order=1` telefon nie wysyła `lastDone`, więc stary zegarek bierze `next` od telefonu. Bez łączności po treningu może wskazać złą jednostkę do czasu synchronizacji
- stary telefon, nowa paczka: brak pola `order`, zegarek liczy po staremu
- kolejka offline: START, SET i FINISH bez zmian, zapisane starą wersją dojadą
- `gymbro-watch/app-side/index.js` przekazuje nowy parametr; `tools/check.js` i `tools/fuzz.js` dostają nową regułę w swoich kopiach telefonu

## 8. Teksty użytkownika

TAK

- telefon, Plan: „Kolejność treningów", „Zmień kolejność", „Pokaż całą", „2 razy z rzędu", „następny trening", „pominięte", „z planu PPL", „Ustaw jako następny", „Dodaj jednostkę", „Dodaj do kolejności", „Z innego planu", „Przytrzymaj i przesuń albo użyj strzałek.", „zrobione 1", „Dodaj 2 treningi", „To ta sama jednostka, nie kopia - zmiana ćwiczeń będzie widoczna w obu planach.", treść pytań przy usuwaniu (K11, K12)
- telefon, Trening: „Potem", „Pozostałe jednostki"
- zegarek: bez nowych napisów

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| GymBro | `data/Schema.kt`, `tools/schemat.sh` | wersja 34 |
| GymBro | `data/Models.kt`, `data/Repos.kt` | pozycje kolejności, zapis, usuwanie planu |
| GymBro | `gym/UnitOrder.kt` | nowy - reguła |
| GymBro | `gym/PlanVolume.kt`, `ui/PlanVolumeCard.kt` | liczenie według kolejności |
| GymBro | `ui/Reorder.kt`, `ui/UnitOrderScreen.kt` | nowe - przestawianie, ekrany kolejności |
| GymBro | `ui/PlanEditorScreen.kt`, `ui/PlanLibraryScreen.kt`, `ui/UnitEditor.kt`, `ui/UnitDraft.kt` | ekran planu, przestawianie ćwiczeń |
| GymBro | `UnitOrderTest.kt` (nowy), `PlanVolumeTest.kt`, `UnitDraftTest.kt` | testy |
| GymBro | `ui/TrainingHome.kt`, `ui/WorkoutScreen.kt` | następna i „Potem" |
| GymBro | `net/WatchApi.kt` | `/units`, następna jednostka |
| gymbro-watch | `page/index.js`, `app-side/index.js` | reguła, parametr |
| gymbro-watch | `tools/check.js`, `tools/fuzz.js` | scenariusze, kopia telefonu |
| - | `CLAUDE.md` | opis |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | `UnitOrderTest`: `powtorki ida po kolei i wracaja na poczatek` |
| K2 | `UnitOrderTest`: `przeskoczona jednostka przepada` |
| K3 | `UnitOrderTest`: `trening spoza kolejnosci niczego nie przesuwa`; trening bez serii odsiewa zapytanie w `ProgramRepository.order`, więc: `check.js` „pusty trening nie przesuwa" i telefon: próbny plan, trening bez serii |
| K4 | `UnitOrderTest`: `usuniety trening cofa miejsce`, `dosłany trening liczy sie wedlug swojej godziny` |
| K5 | `UnitOrderTest`: `reczne ustawienie zaczyna od wskazanej pozycji`; telefon: Plan → FBW → dotknij C → „Ustaw jako następny" → Trening |
| K6 | `UnitOrderTest`: `zmiana kolejnosci w trakcie treningu go nie gubi`, `reczne ustawienie w trakcie treningu zostaje` |
| K7, K8, K9 | `UnitOrderTest`: `powtorki pod rzad skladaja sie w jeden wiersz`; telefon: Plan → FBW → Zmień kolejność, przesunąć, strzałki, dodać C dwa razy, wyjść bez zapisu |
| K10, K11 | telefon: próbny plan z jednostką, dodać ją do FBW, zmienić ćwiczenie, usunąć próbny plan; potem usunąć jednostkę |
| K12 | `UnitOrderTest`: `usunieta nastepna przechodzi na najblizsza`; telefon: usunięcie próbnej jednostki |
| K13 | telefon: nowa jednostka w próbnym planie |
| K14 | `UnitDraftTest`: `przesuniecie o kilka miejsc zachowuje reszte`; telefon: edytor A, przesunąć, wyjść bez zapisu |
| K15 | `PlanVolumeTest`: `jednostka dwa razy w kolejnosci liczy sie dwa razy` |
| K16 | telefon: zakładka Trening |
| K17 | `check.js`: cztery jednostki od następnej, bez powtórek |
| K18 | `check.js`: A, A bez łączności; zgubiona odpowiedź na FINISH; `fuzz.js`: następna na zegarku równa następnej na telefonie |
| K19 | telefon po instalacji: FBW ma A, B, C, następna jak przed; `schemat.sh` na kopii po migracji |

Zmiany na telefonie robię na próbnym planie, kolejność FBW zostaje bez zapisu.

## 11. Bramki jakościowe

- [ ] `GymBro/tools/gr.sh :app:testDebugUnitTest`
- [ ] `GymBro/tools/gr.sh :app:assembleDebug`
- [ ] `GymBro/tools/schemat.sh` na kopii po migracji
- [ ] `cd gymbro-watch && node tools/check.js`
- [ ] `cd gymbro-watch && node tools/fuzz.js`
- [ ] `zeus build` i kod QR w rozmowie

## 12. Ryzyka i decyzje otwarte

- Przed implementacją trzeba zacommitować SPEC-002: zmienia te same `page/index.js`, `WatchApi.kt`, `check.js`, `fuzz.js`.
- Skutek reguły: w A, A, B, C, C, A przy kolei na B zrobienie A przeskakuje do ostatniego A i przepadają B, C, C. Naprawia to K5.
- Ręczne ustawienie dociera na zegarek przy najbliższym połączeniu, na ekranie wyboru najpóźniej po dwóch minutach.
- Potwierdzone przy akceptacji: trening bez żadnej serii nie przesuwa kolejności (K3). Dotąd pusty trening liczył się jako zrobiony.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-15 | /plan | pominięta jednostka przepada, następny ustawiany ręcznie, jednostka z innego planu jest ta sama, kolejność jako pionowa lista |
| 2026-12-15 | /spec | utworzony |
| 2026-12-15 | /spec | zaakceptowany, razem z K3 (pusty trening się nie liczy) |
| 2026-12-15 | /implement | krok 1: migracja 34 w `Schema.kt` i `LISTY` w `schemat.sh`; na duplikacie kopii z 12.12 przeszła, FBW zaczyna od B, schematy zgodne, testy zielone. Postój do potwierdzenia na telefonie. SPEC-002 jeszcze niezacommitowany |
| 2026-12-15 | /implement | migracja 34 założona na telefonie: 41 sesji i 771 serii bez zmian, FBW A/B/C z następną C (ostatnio B, 14.12), schematy zgodne; kopie `gymbro-2026-12-15-przed-kolejnoscia.db` i `-po-kolejnosci.db` |
| 2026-12-15 | /implement | decyzja użytkownika: instalację i kopie robi agent, zmienione w `.claude/commands/implement.md` |
| 2026-12-15 | /implement | kroki 2-8: reguła, repozytorium, ekrany, Trening, licznik serii; testy jednostkowe i APK zielone |
| 2026-12-15 | /implement | krok 9: `/units` z `order=1`, zegarek liczy miejsce sam; `check.js` 792 OK, `fuzz.js` 200 przebiegów bez błędu, każde z czterech zabezpieczeń zepsute na próbę wywraca swój scenariusz. `STARY_TEL=1 fuzz.js` ma nieliczne błędy powtórzonych serii, te same rodzaje co przed zmianą (9 na 200) |
| 2026-12-15 | /implement | krok 10: `CLAUDE.md`; paczka na zegarek i kod QR. **Niesprawdzone:** telefon nie był podłączony, więc nowego APK nie ma na telefonie, a K5, K7-K14, K16 czekają na przejście ekranów |
| 2026-12-16 | /implement | telefon: kopia `gymbro-2026-12-15-przed-ekranami.db`, APK zainstalowany, próbne plany założone i usunięte. Sprawdzone K5, K7-K16, K19. Baza po sprzątaniu różni się od kopii tylko importem Health Connect i licznikami numerów; schematy zgodne. K3: zapytanie z `ProgramRepository.order` na kopii bazy pomija trening bez serii, a z serią liczy |
| 2026-12-16 | /implement | poprawione po obejrzeniu: strzałki przestawiania z trzonkiem (obok „rozwiń" był taki sam grot) i karta ćwiczenia wyśrodkowana; ekran planu nie otwiera się przewinięty poniżej nagłówka kolejności; pytanie o usunięcie planu zawsze podaje jego nazwę. **Niesprawdzone:** oznaczenia „zrobione" i „pominięte" na ekranie oraz następna na prawdziwym zegarku - wymagają skończonego treningu |
| 2026-12-16 | /runcheck | zielony. ✅ testy JVM 652, ✅ `check.js` 792, ✅ `fuzz.js` 200 przebiegów bez błędu. Z `/implement`, bez zmian w kodzie od tego czasu: ✅ APK (16.12 00:00), ✅ `schemat.sh` na bazie z telefonu po migracji, ✅ `zeus build` i kod QR (15.12 23:41). Ręcznie zostaje: oznaczenia po skończonym treningu (K2, K7) i wybór jednostki na zegarku (K17, K18) |
| 2026-12-16 | /commit | reviewer: REJECTED z powodu dowodów, w kodzie nic blokującego. K1-K4, K6, K15, K17-K19 odhaczone z testów i kopii bazy. K5, K7-K14 i K16 sprawdził na telefonie tylko agent, bez potwierdzenia użytkownika; ptaszka i kreski z K7 nikt nie widział na ekranie |
| 2026-12-16 | /commit | uwagi na później: trening zaczęty na zegarku bez łączności przed zmianą kolejności nie przesunie jej po dosłaniu (naprawia „Ustaw jako następny"); nieaktualny komentarz w `PlanVolumeCard.kt:170` |
| 2026-12-16 | /commit | użytkownik zgodził się na commit mimo REJECTED, z K5, K7-K14 i K16 nieodhaczonymi |
| 2026-12-16 | /commit | GymBro: `4eea137`, gymbro-watch: `10739c1`, proces: `8d1d6e2` |
