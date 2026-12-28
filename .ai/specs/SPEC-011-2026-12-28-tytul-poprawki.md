# SPEC-011: Tytuł poprawianej serii na zegarku

| Pole | Wartość |
|---|---|
| ID | SPEC-011 |
| Data | 2026-12-28 |
| Status | done |
| Obszar | gymbro-watch |
| Gałąź | master |

Część 3 z 3, niezależna od SPEC-009 i SPEC-010.

## 1. Problem

Face pull ma 3 serie w planie.

- **Obserwowane:** po usunięciu jednej z trzech zrobionych ekran poprawki pokazuje „SERIA 2 Z 2" - liczy serie zapisane, nie zaplanowane. Wygląda to jak skrócone ćwiczenie.
- **Oczekiwane:** „SERIA 2 Z 3".

Samo usuwanie działa dobrze: sprawdzone 23.12 na prawdziwym kodzie strony (każda z trzech serii, z telefonem i bez) - plan zostaje 3, ekran serii pokazuje „3 / 3" i jedna seria jest do zrobienia. „2 / 2" na ekranie serii nie udało się odtworzyć. To samo zgłoszenie opisywał SPEC-006; plan C miał wtedy 2 serie, od wieczora 16.12 ma 3.

## 2. Cel

Po usunięciu serii każdy ekran zegarka mówi, ile serii ma ćwiczenie w planie.

## 3. Zakres

**W zakresie:** tytuł ekranu poprawki.

**Poza zakresem:** samo usuwanie, liczba serii w planach, telefon.

## 4. Plan

Kroki:

1. `paintFix`: „SERIA n Z m", gdzie m to serie z planu, a przy seriach dodatkowych - liczba zapisanych.
2. Scenariusze w `check.js`, paczka i kod QR.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| samo „SERIA 2" | znika informacja, ile jest w planie |

## 5. Kryteria akceptacji

- [x] **K1.** Given 3 serie w planie i 3 zrobione, when usuwam jedną i otwieram drugą, then tytuł to „SERIA 2 Z 3", a ekran serii pokazuje „3 / 3" z jedną do zrobienia, z telefonem i bez.
- [x] **K2.** Given 3 serie w planie i 4 zapisane, when otwieram czwartą, then tytuł to „SERIA 4 Z 4".

## 6. Zmiany w bazie danych

NIE.

## 7. Protokół zegarek ↔ telefon

NIE.

## 8. Teksty użytkownika

TAK. Zegarek, ekran poprawki: inna liczba w tym samym napisie, mieści się.

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| gymbro-watch | `page/index.js` | `paintFix` |
| gymbro-watch | `tools/check.js` | scenariusze K1, K2 |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | `check.js`: usunięcie każdej z trzech serii, z telefonem i bez |
| K2 | `check.js`: czwarta seria przy trzech w planie |

## 11. Bramki jakościowe

- [x] `cd gymbro-watch && node tools/check.js`
- [x] `zeus build` i kod QR w rozmowie

## 12. Ryzyka i decyzje otwarte

- Pytań otwartych brak.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-28 | /spec | utworzony, wydzielony z pierwszej wersji SPEC-009 |
| 2026-12-28 | /spec | zaakceptowany przez użytkownika, razem z założeniami z sekcji 12 |
| 2026-12-28 | /implement | start; `paintFix` liczy z planu, scenariusze K1 i K2 w `check.js` |
| 2026-12-28 | /implement | bez poprawki pada 6 sprawdzen tytulu, z nia zadne; obrazek było / jest i kod QR wysłane |
| 2026-12-28 | /runcheck | ✅ `check.js` 838 z 838, ✅ `zeus build`; `fuzz.js` niepotrzebny - kolejka, wysyłka i `apply` bez zmian |
| 2026-12-28 | /commit | reviewer: APPROVED |
| 2026-12-28 | /merge | commit d36f008, push na `origin/master` |
