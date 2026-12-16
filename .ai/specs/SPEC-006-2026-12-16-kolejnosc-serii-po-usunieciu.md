# SPEC-006: Kolejność serii po usunięciu wcześniejszych

| Pole | Wartość |
|---|---|
| ID | SPEC-006 |
| Data | 2026-12-16 |
| Status | done |
| Obszar | GymBro |
| Gałąź | master |

## 1. Problem

Błąd znaleziony w kodzie, nie zgłoszony z treningu.

**Obserwowane:** nowa seria dostaje numer z liczby serii, które zostały. Po czterech seriach z zegarka (numery 0, 1, 2, 3) i usunięciu dwóch pierwszych zostają 2 i 3, a następna dostaje znowu 2. Serie czytane są po numerze, więc nowa ląduje przed starą czwartą, a za ostatnią uchodzi stara - z niej bierze się ciężar i powtórzenia na następną serię.

**Oczekiwane:** nowa seria jest zawsze ostatnia, niezależnie od tego, co wcześniej usunięto.

Przy okazji widać drugi skutek tej samej reguły: zegarek numeruje od 0, telefon od 1, więc pierwsza seria z zegarka otwarta na telefonie ma tytuł „Seria 0".

Usuwanie **nie skraca** ćwiczenia i to się nie zmienia: sprawdzone 16.12 na prawdziwym kodzie strony zegarka (3 serie w planie, różne serie usuwane, z telefonem i bez, z restartem) - zawsze zostaje „z 3". „2/2" przy face pullu wynikało z dwóch serii w planie C.

## 2. Cel

Seria zapisana po usunięciu wcześniejszych stoi na końcu i to z niej liczy się następna.

## 3. Zakres

**W zakresie:**

- jedna reguła numeru nowej serii dla zapisu z zegarka i z telefonu: najwyższy numer w ćwiczeniu + 1, pierwsza ma 1

**Poza zakresem:**

- przenumerowanie serii już zapisanych
- napisy „Seria N" po usunięciu: numer serii pozostałych się nie zmienia, więc po skasowaniu pierwszej tytuł dalej mówi „Seria 2"
- liczba serii w planie face pull (zostają 2)
- kod zegarka

## 4. Plan

Kroki:

1. `LiveSession.nextSetIndex(sets)`: czysta funkcja, `max(setIndex) + 1`, a bez serii 1.
2. `WatchApi.addSet` i zapis serii w `WorkoutScreen` biorą numer z niej zamiast z `doneSets.size`. Dopisywanie w historii (`SessionDetailScreen`) liczy już od najwyższego numeru - bez zmian.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| sortowanie serii po godzinie zapisu | zmienia kilka zapytań i całą historię, a wystarczy dobry numer przy zapisie |
| przenumerowanie po każdym usunięciu | dodatkowe zapisy do jedynej kopii historii bez żadnego zysku |

## 5. Kryteria akceptacji

- [x] **K1.** Given serie o numerach 2 i 3 (dwie pierwsze usunięte), when zapisuję następną, then dostaje numer 4 i stoi na końcu.
- [x] **K2.** Given ćwiczenie bez serii, when zapisuję pierwszą, then dostaje numer 1, tak samo z zegarka i z telefonu.
- [x] **K3.** Given trening zaczęty przed aktualizacją z seriami 0 i 1, when zapisuję następną, then dostaje numer 2.
- [x] **K4.** Given 3 serie w planie i 2 zrobione, when usuwam jedną na telefonie, then ekran pokazuje „seria 2 z 3".

## 6. Zmiany w bazie danych

NIE. Kolumna `set_entry.set_index` bez zmian, zmienia się tylko wpisywana wartość.

## 7. Protokół zegarek ↔ telefon

NIE. Zegarek nie wysyła ani nie dostaje numeru serii z ćwiczenia. Nowej paczki i kodu QR nie trzeba.

## 8. Teksty użytkownika

Napisy bez zmian. Nowe serie z zegarka będą na telefonie od „Seria 1", nie od „Seria 0".

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| GymBro | `gym/LiveSession.kt` | `nextSetIndex` |
| GymBro | `net/WatchApi.kt`, `ui/WorkoutScreen.kt` | numer z `nextSetIndex` |
| GymBro | nowy `LiveSessionTest.kt` | testy K1-K4 |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | `LiveSessionTest`: `seria po usunieciu dwoch pierwszych staje na koncu` |
| K2 | `LiveSessionTest`: `pierwsza seria ma numer jeden` |
| K3 | `LiveSessionTest`: `trening z numerami od zera liczy dalej` |
| K4 | `LiveSessionTest`: `usunieta seria nie skraca cwiczenia` (stan ćwiczenia z jedną serią z trzech: niezamknięte, w planie dalej 3) |

## 11. Bramki jakościowe

- [x] `GymBro/tools/gr.sh :app:testDebugUnitTest`
- [x] `GymBro/tools/gr.sh :app:assembleDebug`

## 12. Ryzyka i decyzje otwarte

- Pytań otwartych brak.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-16 | /spec | utworzony; użytkownik potwierdził, że 2 serie face pull w C są zamierzone, do poprawy tylko kolejność |
| 2026-12-16 | /spec | zaakceptowany przez użytkownika |
| 2026-12-16 | /implement | start |
| 2026-12-16 | /implement | `nextSetIndex` w `LiveSession`, biorą z niej `WatchApi.addSet` i `WorkoutScreen`; nowy `LiveSessionTest` (4 testy). Pokaz zmian wysłany |
| 2026-12-16 | /runcheck | zielony. ✅ testy JVM 668, ✅ APK (`assembleDebug`). Schemat bazy i zegarek nie dotyczą. Telefon niepodłączony - instalacja zbiorczo po SPEC-008 |
| 2026-12-16 | /commit | reviewer: APPROVED; commit `6ec91f8` |
| 2026-12-16 | /merge | `origin/master` bez obcych commitów, push na `origin/master`; status `done` |
