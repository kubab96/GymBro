# SPEC-004: Progresja z sumy powtórzeń, nie z najsłabszej serii

| Pole | Wartość |
|---|---|
| ID | SPEC-004 |
| Data | 2026-12-16 |
| Status | done |
| Obszar | GymBro |
| Gałąź | master |

## 1. Problem

**Obserwowane.** Wyciskanie hantli skos, plan 4 × 8-12 na 26,8 kg, trening B z 14.12: 11/9/8/7 na 30 kg. To 35 powtórzeń, więcej niż 4 × 8 = 32, a propozycji 30 kg nie ma, bo ostatnia seria wyszła poniżej 8. Karta pokazuje za to „następnym razem: 9 powtórzeń w serii przy 26,8 kg", choć cel 9 policzyła z serii na 30 kg.

**Oczekiwane.** Liczy się całość, nie pojedyncza seria. Na większym ciężarze wolno zaczynać średnio od 6 powtórzeń: ciężar, na którym suma powtórzeń z planu to co najmniej 6 na serię, wchodzi do planu. O tym, kiedy iść jeszcze wyżej, też decyduje suma. Jedna słabsza seria niczego nie blokuje.

Jak jest dziś: dół zakresu (`repsFrom`) sprawdzany jest na najsłabszej serii w pięciu miejscach:

- `catchUp` - plan dogania ciężar, na którym trenujesz
- `rangeDone` - czy zakres jest wyczerpany (wspólne dla karty i `ProgressionEngine`)
- skok przez dużą różnicę ciężarów - na nowym ciężarze ma wyjść co najmniej `repsFrom`
- zastój - cztery tygodnie poniżej dołu zakresu dają zejście z ciężaru
- zejście w `ProgressionEngine` - drugi trening na tym samym ciężarze, w ostatnim seria poniżej dołu

## 2. Cel

Cięższy ciężar wchodzi do planu, gdy robisz na nim średnio co najmniej 6 powtórzeń na serię, a żadna część progresji nie uznaje tego samego ciężaru jednocześnie za dobry i za duży.

## 3. Zakres

**W zakresie:**

- pięć reguł z sekcji 1
- karta z celem powtórzeń: ciężar i powód
- `GymBro/docs/progresja.md`

**Poza zakresem:**

- ponowne liczenie propozycji za trening z 14.12 - reguła działa od następnego treningu, 30 kg do planu B można wpisać ręcznie
- zmiana zakresów 8-12 w planach
- próg `4 × 12` do podniesienia ciężaru ponad ten, na którym trenujesz
- reguły spadku wyników (`falling`) i zapasu powtórzeń
- warunek „drugi raz" w `ProgressionEngine`: dalej patrzy na liczbę treningów na ciężarze i serie z ostatniego
- wspólna progresja ćwiczenia z kilku jednostek
- zastój w `ProgressionEngine` po 4 treningach na tym samym ciężarze (`STALL_SESSIONS`) - zostaje, patrz sekcja 12

## 4. Plan

**Dwa pojęcia zamiast jednego:**

- **próg startu** - `repsFrom - 2`, nie mniej niż 1 (dla 8-12 to 6). Porównywany z sumą: `liczba serii × próg startu`, nigdy z pojedynczą serią
- **dół sumą** - serie z planu na ciężarze roboczym mają razem co najmniej `liczba tych serii × repsFrom`; używa go tylko zastój

| Reguła | Dziś | Po zmianie |
|---|---|---|
| plan dogania ciężar | każda seria ≥ 8 | komplet serii z planu na tym ciężarze, suma ≥ 4 × 6 |
| zakres wyczerpany | suma ≥ 4 × 12 i każda seria ≥ 8 | suma ≥ 4 × 12 |
| skok przez dużą różnicę | wyjdzie ≥ 8 | wyjdzie ≥ 6 |
| zastój 4 tygodnie → zejście | którakolwiek seria < 8 | suma < 4 × 8 |
| zejście w `ProgressionEngine` | którakolwiek seria < 8 | suma < liczba serii × 6 |

Komplet serii przy doganianiu jest nowym warunkiem: dziś jedna seria na 30 kg i trzy na 26,8 też podciągają plan, a przy progu 6 byłoby to za łatwe.

Ostatnia reguła musi mieć ten sam próg co wejście ciężaru do planu, nie 8: skok może wypaść na 6-7 powtórzeń i po dwóch treningach 7/7/7 ekran kazałby cofnąć ciężar, który sam zaproponował.

Kroki:

1. `ProgressionAdvisor`: dwie czyste funkcje (dół sumą, próg startu), wspólne z `ProgressionEngine`. Serie liczone jak w `rangeDone` - tylko z planu, pierwsze w kolejności.
2. Podmiana w `rangeDone`, `catchUp`, `coarseByTonnage`, `stallAdvice` i w `ProgressionEngine` (zejście, skok w `increase`).
3. `REPS_GOAL` niesie ciężar, z którego policzono cel. `adviceText` pokazuje go, a bez niego ciężar z planu (karty zapisane starą wersją).
4. Powód przy `REPS_GOAL` na ciężarze wyższym niż w planie mówi, kiedy ten ciężar wejdzie do planu (sekcja 8).
5. `progresja.md`: opis zmiany na początku rozdziału 4, tabele w krokach 2 i 6, przykłady w rozdziale 5. Oznaczenie: konwencja, decyzja użytkownika.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| dogonienie planu od sumy 4 × 8 | ostrzejsze niż zwykły skok, który wolno zacząć od 6; 9/8/7/7 i 6/6/6/6 nie dawały propozycji |
| próg startu 7 | druga granica obok 6 przy skoku i zejściu |
| suma i do tego minimum w każdej serii | odrzucone przez użytkownika: 9/8/7/5 to dobry trening, a jedna seria blokowałaby progresję |
| zakres 6-12 w ćwiczeniu | przesuwa cały cel, a reguła dalej wisi na jednej serii |
| próg jako procent dołu zakresu | dla 8-12 wychodzi to samo, trudniej wytłumaczyć |

## 5. Kryteria akceptacji

- [x] **K1.** Given plan 4 × 8-12 na 26,8 kg, when robię 11/9/8/7 na 30 kg, then propozycja to 26,8 → 30 kg.
- [x] **K2.** Given ten sam plan, when robię 9/8/7/7, 9/8/7/5 albo 6/6/6/6 na 30 kg, then propozycja to 30 kg.
- [x] **K3.** Given ten sam plan, when robię 7/6/5/5 na 30 kg (23 powtórzenia, mniej niż 24), then propozycji ciężaru nie ma, jest cel powtórzeń.
- [x] **K4.** Given plan 4 × 8-12 na 80 kg, when robię 20/16/7/5 (48 powtórzeń), then ciężar idzie w górę; when robię 20/15/7/5 (47), then nie idzie.
- [x] **K5.** Given plan 3 × 8-12 na 16,8 kg i następny ciężar 18,6 kg, when robię 3 × 12 bez zapasu (na 18,6 wyjdzie 7), then propozycja to 18,6 kg, nie dłuższy zakres.
- [x] **K6.** Given następny ciężar 20,4 kg (wyjdzie 4), when robię 3 × 12 na 16,8 kg, then zakres rośnie do 14 jak dziś.
- [x] **K7.** Given dwa treningi 7/7/7 albo 9/7/5 na tym samym ciężarze, when otwieram ćwiczenie, then ekran nie każe schodzić z ciężaru; when w ostatnim było 6/6/5 (17, mniej niż 18), then każe.
- [x] **K8.** Given cztery tygodnie bez poprawy, when suma jest poniżej dołu (4 × 7), then propozycja to zejście z ciężaru; when suma jest nad dołem, a jedna seria ma 7 (11/9/8/7), then na masie propozycja to dodatkowa seria.
- [x] **K9.** Given plan na 26,8 kg i trening 7/6/5/5 na 30 kg, nie słabszy od poprzedniego, when patrzę na kartę, then widzę „następnym razem: 8 powtórzeń w serii przy 30 kg" i powód „30 kg wejdzie do planu, gdy w 4 seriach zrobisz razem co najmniej 24 powtórzenia."
- [x] **K10.** Given karta zapisana starą wersją, when ją otwieram, then dalej się pokazuje, z ciężarem z planu.
- [x] **K11.** Given plan 4 × 8-12 na 26,8 kg, when robię na 30 kg tylko dwie serie po 8, a dwie na 26,8, then propozycji 30 kg nie ma.

## 6. Zmiany w bazie danych

NIE. Ciężar celu idzie do istniejącej kolumny `adv_weight` w `plan_item`, dotąd pustej przy `REPS_GOAL`. `applyTo` przy tym rodzaju niczego w planie nie zmienia i tak zostaje.

## 7. Protokół zegarek ↔ telefon

NIE. Pola `WatchApi` bez zmian, zegarek reguł progresji nie liczy. Zmienić się może tylko wartość propozycji powtórzeń w pierwszej serii. Nowej paczki i kodu QR nie trzeba.

## 8. Teksty użytkownika

TAK, tylko telefon:

- `ui/AdviceRow.kt`: „następnym razem: 8 powtórzeń w serii przy **30** kg" - ciężar z treningu zamiast z planu
- `ProgressionAdvisor.kt`, powód przy ciężarze wyższym niż w planie: „30 kg wejdzie do planu, gdy w 4 seriach zrobisz razem co najmniej 24 powtórzenia." zamiast „Ciężar pójdzie w górę, gdy zrobisz 4 x 12."; w pozostałych przypadkach bez zmian
- `ProgressionEngine.kt`, powód zejścia: „Drugi raz na tym ciężarze, a średnio wychodzi poniżej 6 powtórzeń..." - liczba z progu startu
- `ui/LiveWorkout.kt:1104`: „↓ mniej - poniżej zakresu powtórzeń" → „↓ mniej - za mało powtórzeń"

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| GymBro | `gym/ProgressionAdvisor.kt` | reguły, ciężar i powód przy `REPS_GOAL` |
| GymBro | `gym/ProgressionEngine.kt` | zejście i skok od progu startu |
| GymBro | `ui/AdviceRow.kt`, `ui/LiveWorkout.kt` | napisy |
| GymBro | `ProgressionAdvisorTest.kt`, `ProgressionEngineTest.kt`, `StoredAdviceTest.kt` | nowe i przepisane testy |
| GymBro | `docs/progresja.md` | reguły i przykłady |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | `ProgressionAdvisorTest`: `skos 11-9-8-7 na 30 kg podciaga plan` |
| K2 | `ProgressionAdvisorTest`: `srednio szesc powtorzen podciaga plan` |
| K3 | `ProgressionAdvisorTest`: `suma ponizej progu startu nie podciaga planu` |
| K4 | `ProgressionAdvisorTest`: `slaba ostatnia seria nie blokuje podbicia, gdy suma wystarcza` (przepisany `seria ponizej dolu zakresu blokuje podbicie mimo sumy`) |
| K5 | `ProgressionAdvisorTest`: `skok moze wypasc na szesc powtorzen`; `ProgressionEngineTest`: `skok z talerzy moze wypasc na szesc powtorzen` |
| K6 | `ProgressionAdvisorTest`: `przepasc nie do przeskoczenia wydluza zakres ponad dwanascie` (przepisany na 20,4 kg) |
| K7 | `ProgressionEngineTest`: `dwa treningi po siedem nie cofaja ciezaru`, `drugi spadek ponizej zakresu cofa ciezar` (przepisany na sumę poniżej progu) |
| K8 | `ProgressionAdvisorTest`: `zastoj ponizej dolu zakresu schodzi z ciezaru w kazdej fazie` (bez zmian), `zastoj z jedna slabsza seria doklada serie` |
| K9 | `ProgressionAdvisorTest`: `cel powtorzen niesie ciezar z treningu`; `StoredAdviceTest`: `cel powtorzen pokazuje ciezar, z ktorego go policzono` |
| K10 | `StoredAdviceTest`: `cel bez ciezaru bierze go z planu` |
| K11 | `ProgressionAdvisorTest`: `niepelny komplet na ciezszym nie podciaga planu` |

Celowo zmieniają zachowanie, więc do przepisania także: `ciezszy trening z powtorzeniami ponizej zakresu nie podciaga planu` (8/7/6 teraz podciąga, blokuje dopiero suma poniżej 18; nazwa po zmianie: `ciezszy trening ze srednia ponizej szesciu nie podciaga planu`), `przepasc przy ciezarze ponad planem najpierw podciaga plan`, `bez dokladania powtorzen gruby prog idzie w ciezar, nie w zakres`, `blokada dokladania nie blokuje cofniecia po spadku ponizej zakresu`.

Na telefonie, po kopii bazy i instalacji: Plan → FBW → B - karty przy ćwiczeniach otwierają się jak dotąd. Nową propozycję pokaże dopiero następny skończony trening.

## 11. Bramki jakościowe

- [x] `GymBro/tools/gr.sh :app:testDebugUnitTest`
- [x] `GymBro/tools/gr.sh :app:assembleDebug`

## 12. Ryzyka i decyzje otwarte

Pytań otwartych brak. Potwierdzone przy akceptacji, poza trzema punktami dopisanymi przy zmianie progu (jeden trening po 6, cel 8 po przyjęciu, zastój po 4 treningach):

- Skoki przyjdą wcześniej we wszystkich ćwiczeniach, nie tylko w skosie. Pierwszy trening po skoku może mieć 6-7 powtórzeń w serii.
- Skok od 6 powtórzeń działa też, gdy trenujesz ciężej niż w planie: 3 × 12 na 16,8 kg przy planie 15 kg da od razu 18,6 kg, a nie najpierw 16,8.
- Jeden cięższy trening po 6 powtórzeń wystarcza do propozycji zmiany planu. Nadal trzeba ją przyjąć.
- Po przyjęciu 30 kg cel na następny raz to co najmniej 8 powtórzeń, bo zakres w planie zostaje 8-12.
- `ProgressionEngine` po 4 treningach z rzędu na tym samym ciężarze bez wyczerpanego zakresu pokazuje „mniej - zastój", także gdy powtórzenia rosną. Przy starcie od 6 trafi się to częściej. To tylko podpowiedź na ekranie treningu, planu nie zmienia. Nie ruszamy bez decyzji użytkownika.
- Bez minimum w pojedynczej serii przechodzi też trening bardzo nierówny, na przykład 14/10/5/3. Decyzja użytkownika: liczy się całość.
- Przy bardzo niskich zakresach próg „minus 2" jest luźny (3-5 → średnio 1 powtórzenie na serię).
- SPEC-003 w „Poza zakresem" rezerwuje numer SPEC-004 dla wspólnej progresji z kilku jednostek. Tamten spec nie powstał, dostanie następny wolny numer.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-16 | /spec | utworzony; w rozmowie ustalone: suma zamiast najsłabszej serii, próg serii 6 przy zakresie 8-12, skok od 6 powtórzeń |
| 2026-12-16 | /spec | zaakceptowany przez użytkownika razem z punktami z sekcji 12 |
| 2026-12-16 | /spec | zmiana po akceptacji, decyzja użytkownika: ciężar z treningu wchodzi do planu od 6 powtórzeń w każdej serii, bez warunku sumy (K2, K9); dopisany komplet serii (K11) |
| 2026-12-16 | /spec | decyzja użytkownika: liczy się suma, bez minimum w pojedynczej serii - w doganianiu planu, wyczerpaniu zakresu i zejściu (K2-K4, K7, K9) |
| 2026-12-16 | /implement | start; skutek uboczny z nierównym treningiem (14/10/5/3) potwierdzony przez użytkownika |
| 2026-12-16 | /implement | reguły, teksty, testy i `progresja.md` gotowe; testy jednostkowe przechodzą. `rangeDone` straciło parametr `repsFrom`. Przy blokadzie dokładania ciężaru karta nie obiecuje wejścia ciężaru do planu (dodatkowy test) |
| 2026-12-16 | /implement | debug zainstalowany na telefonie po kopii `gymbro-2026-12-16-przed-progresja.db`; liczby wierszy zgodne, nowych awarii brak. Karty na ekranie nieobejrzane - telefon był wygaszony |
| 2026-12-16 | /runcheck | zielony. ✅ testy JVM 664. Z `/implement`, bez zmian w kodzie od tego czasu: ✅ APK (16.12 14:37). Schemat bazy i zegarek nie dotyczą. Ręcznie zostaje K10: stara karta na telefonie. Pokaz zmian wysłany, czeka na akceptację |
| 2026-12-16 | /implement | pokaz zmian zaakceptowany przez użytkownika. Na jego prośbę przeliczone propozycje za trening B z 14.12 (w sekcji 3 było to poza zakresem): kopia `gymbro-2026-12-16-przed-przeliczeniem.db`, zdjęty znacznik `advised` sesji 95, resztę policzyła aplikacja. Skos: cel 9 → 30 kg; pozostałe karty bez zmiany treści. Porównanie całej bazy: zmienione tylko kolumny `adv_*` w jednostce B |
| 2026-12-16 | /commit | reviewer: APPROVED. K1-K11 odhaczone z testów jednostkowych (K10 też, na telefonie starej karty nikt nie obejrzał). Złamana jedna linia komentarza w `ProgressionAdvisor.kt`, testy i APK ponowione: zielone |
| 2026-12-16 | /commit | commity za zgodą użytkownika: `380005f` (progresja), `9e169dd` (proces) |
| 2026-12-16 | /merge | `origin/master` bez obcych commitów, rebase zbędny; push na `origin/master` na polecenie użytkownika; status `done` |
