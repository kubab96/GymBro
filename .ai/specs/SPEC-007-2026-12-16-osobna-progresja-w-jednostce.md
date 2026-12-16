# SPEC-007: Osobna progresja ćwiczenia w każdej jednostce

| Pole | Wartość |
|---|---|
| ID | SPEC-007 |
| Data | 2026-12-16 |
| Status | done |
| Obszar | GymBro |
| Gałąź | master |

## 1. Problem

Serie, powtórzenia i ciężar ćwiczenia są już osobne w każdej jednostce (`plan_item`). Wspólna jest historia, z której liczy się progresja: `recentSessionsForMany` bierze ostatnie treningi ćwiczenia bez względu na jednostkę.

**Obserwowane** (z kodu i z planu użytkownika): unoszenie hantli bokiem stoi w B jako 3 × 8-12 na 12,3 kg, a w C jako 4 × 12-15 na 10 kg.

- po treningu C cel w B może spaść do 8 powtórzeń, choć w B ostatnio było 10
- przy skoku ciężaru ponad 3% podwyżka wymaga dwóch treningów z rzędu na tym samym ciężarze - przy B i C na zmianę to się nie zdarzy
- „zrobiłeś o N% więcej niż poprzednio" porównuje 4 serie z 3
- inna liczba serii może wyglądać jak seria odjęta po spadku i dać propozycję dołożenia jej z powrotem

**Oczekiwane:** progresja w B patrzy tylko na B, w C tylko na C.

## 2. Cel

To samo ćwiczenie w dwóch jednostkach prowadzi się niezależnie, a rekordy i wykresy ma wspólne.

## 3. Zakres

**W zakresie:**

- propozycja na ekranie treningu i na zegarku (`LiveSession`) z historii tej jednostki
- karty po treningu (`ProgressionReview`) z historii tej jednostki
- „Ostatnio" w trakcie treningu i porównanie z poprzednim razem w szczegółach treningu z historii

**Poza zakresem:**

- rekordy, wykresy, Progres i licznik serii na partię - zostają wspólne
- krok ciężaru, który siedzi przy ćwiczeniu, nie przy jednostce
- przełącznik „wspólna / osobna"
- ponowne liczenie kart za dotychczasowe treningi
- same reguły progresji (SPEC-004)

## 4. Plan

Trening ma już numer jednostki (`session.plan_id`), więc reguła działa od razu także na starych treningach.

Kroki:

1. `SessionRepository.recentSessionsForMany` dostaje wymagane `planId` i bierze tylko treningi tej jednostki. Wołają ją tylko dwa miejsca z sekcji 3 i oba znają jednostkę.
2. `LiveSession.load` i `ProgressionReview.forSession` podają jednostkę sesji.
3. `ProgressStats.previousTime` porównuje z treningami tej samej jednostki. Trening bez jednostki (usunięta z planu) porównuje się jak dziś, z całą historią ćwiczenia.
4. `GymBro/docs/progresja.md`: historia liczy się po jednostce; decyzja użytkownika. `CLAUDE.md`: zdanie o poprzednim razie w szczegółach treningu.

Ćwiczenie, którego w tej jednostce jeszcze nie było, zachowuje się jak pierwszy raz: ciężar z planu, powtórzenia od startu. Jednostka wstawiona do kolejności innego planu jest tą samą jednostką, więc ma jedną historię.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| przełącznik „wspólna / osobna" przy ćwiczeniu | kolejne ustawienie do pilnowania i migracja; można dołożyć później |
| dwa osobne ćwiczenia | rozbija rekordy i wykresy, dwie podobne nazwy |
| rozdzielanie tylko przy innym zakresie powtórzeń | zmiana jednej liczby po cichu przełączałaby historię |
| brak własnej historii → historia z innych jednostek | przy pierwszym treningu wraca to samo mieszanie |

## 5. Kryteria akceptacji

- [ ] **K1.** Given B z unoszeniem 10/10/9/9 na 12,3 kg i późniejszy trening C z 15/15/15/15 na 10 kg, when otwieram B, then cel to 10 powtórzeń na 12,3 kg, a „Ostatnio" pokazuje serie z B.
- [ ] **K2.** Given ten sam układ, when kończę B, then karta porównuje z poprzednim B, nie z C.
- [x] **K3.** Given dwa treningi B z kompletem powtórzeń na tym samym ciężarze i C między nimi, when kończę drugi B, then podwyżka jest potwierdzona.
- [x] **K4.** Given ćwiczenie dodane do C, robione dotąd tylko w B, when zaczynam C, then widzę ciężar z planu C i „pierwszy raz".
- [x] **K5.** Given trening B w historii, when otwieram w nim ćwiczenie, then „poprzednio" to wcześniejszy B; when trening nie ma już jednostki, then porównanie idzie z całą historią.
- [ ] **K6.** Given rekord ćwiczenia z C, when robię to ćwiczenie w B, then rekord i wykres w Progresie są wspólne jak dotąd.

## 6. Zmiany w bazie danych

NIE. `session.plan_id` już istnieje i ma indeks `idx_session_plan`.

## 7. Protokół zegarek ↔ telefon

NIE. Pola `WatchApi` bez zmian, zmienić się może tylko wartość proponowanych powtórzeń w pierwszej serii. Nowej paczki i kodu QR nie trzeba.

## 8. Teksty użytkownika

TAK, tylko telefon, `ui/LiveWorkout.kt`: „pierwszy raz - ciężar z planu" → „pierwszy raz w tej jednostce - ciężar z planu".

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| GymBro | `data/Repos.kt` | `planId` w `recentSessionsForMany` |
| GymBro | `gym/LiveSession.kt`, `gym/ProgressionReview.kt` | historia tej jednostki |
| GymBro | `gym/ProgressStats.kt`, `ui/SessionDetailScreen.kt` | poprzedni raz w jednostce |
| GymBro | `ui/LiveWorkout.kt` | napis |
| GymBro | `ProgressionEngineTest.kt`, `ProgressionAdvisorTest.kt`, `ProgressStatsTest.kt` | testy |
| GymBro | `docs/progresja.md`, `CLAUDE.md` | opis reguły |

## 10. Jak sprawdzić

Zapytania do bazy nie da się sprawdzić na JVM, więc samo zapytanie idzie przez `sqlite3` na duplikacie kopii z telefonu, a reguły przez testy.

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | zapytanie na kopii bazy: dla B zwraca tylko treningi B; `ProgressionEngineTest`: `cel w jednostce liczy sie z jej wlasnego treningu`; na telefonie, po treningu C: Trening → B → unoszenie bokiem |
| K2 | zapytanie jak w K1; na telefonie: Plan → B po następnym treningu B |
| K3 | `ProgressionAdvisorTest`: `dwa komplety w tej samej jednostce potwierdzaja podwyzke` |
| K4 | zapytanie na kopii: unoszenie bokiem dla C sprzed pierwszego takiego C zwraca pustkę; istniejąca ścieżka `FIRST_TIME` w `ProgressionEngineTest` |
| K5 | `ProgressStatsTest`: `poprzedni raz liczy sie w tej samej jednostce`, `trening bez jednostki porownuje sie z cala historia` |
| K6 | przegląd diffu: `bestWeights` i zapytania Progresu nieruszone; na telefonie: Progres przed i po instalacji pokazuje te same liczby |

## 11. Bramki jakościowe

- [x] `GymBro/tools/gr.sh :app:testDebugUnitTest`
- [x] `GymBro/tools/gr.sh :app:assembleDebug`

## 12. Ryzyka i decyzje otwarte

- Pytań otwartych brak.
- Skok ciężaru w B nie podpowiada niczego w C. Wynika z decyzji użytkownika.
- Nowa wersja jednostki założona od zera (nie edycja) zaczyna bez historii.
- Karty policzone przed wdrożeniem zostają do następnego treningu danej jednostki.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-16 | /spec | utworzony; wybrany przez użytkownika wariant A z trzech pokazanych w rozmowie |
| 2026-12-16 | /spec | zaakceptowany przez użytkownika |
| 2026-12-16 | /implement | start |
| 2026-12-16 | /implement | historia po jednostce w `recentSessionsForMany`, `previousTime` z listą treningów tej samej jednostki (`sessionIdsOfSameUnit`), napis, dokumentacja. Test `poprzedni raz ... z dowolnej jednostki` przepisany na trening bez jednostki. Zapytanie sprawdzone przez `sqlite3` na duplikacie kopii z 16.12: dla B tylko treningi B (95, 91, 85, 66), dla C brak unoszenia, czyli „pierwszy raz" (K1, K4). Pokaz zmian wysłany |
| 2026-12-16 | /runcheck | zielony. ✅ testy JVM 671, ✅ APK (`assembleDebug`). Schemat bazy i zegarek nie dotyczą. Ręcznie na telefonie zostają: widok B po treningu C (K1), karta po następnym B (K2), Progres bez zmian (K6). Telefon niepodłączony |
| 2026-12-16 | /commit | reviewer: APPROVED; commit `99a3e6f` |
| 2026-12-16 | /merge | `origin/master` bez obcych commitów, push na `origin/master`; status `done` |
