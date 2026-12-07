# SPEC-NNN: Tytuł

| Pole | Wartość |
|---|---|
| ID | SPEC-NNN |
| Data | RRRR-MM-DD |
| Status | draft |
| Obszar | GymBro / gymbro-watch |
| Gałąź | master |

Status: `draft` → `accepted` → `in-progress` → `done`.
Obszar: tylko projekty, których zadanie dotyczy - `GymBro` (telefon), `gymbro-watch` (zegarek).

## 1. Problem

Z perspektywy użytkownika albo systemu, nie kodu: co widać na telefonie albo
zegarku, co się dzieje, czego brakuje. Dla błędu: **obserwowane** i **oczekiwane**.

## 2. Cel

Jedno zdanie: jak wygląda świat po wdrożeniu.

## 3. Zakres

**W zakresie:**

-

**Poza zakresem:**

-

## 4. Plan

Wypełnia `/plan` (albo `/spec`, gdy `/plan` pominięto).

Kroki:

1.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| | |

## 5. Kryteria akceptacji

Każde sprawdzalne, każde z weryfikacją w sekcji 10.

- [ ] **K1.** Given ..., when ..., then ...

## 6. Zmiany w bazie danych

TAK / NIE

Przy TAK (`GymBro/app/src/main/java/pl/gymbro/data/Schema.kt`):

- `VERSION`: n → n+1, lista `Vn_STATEMENTS`, gałąź w `onUpgrade`
- tabele i kolumny:
- indeksy:
- migracja danych (co dzieje się z istniejącymi wierszami):
- odwracalność: downgrade'u nie ma; tabel z danymi użytkownika nie kasujemy nigdy
- `onCreate` i `onUpgrade`: czy nowa lista jest wołana z obu i dopisana do `LISTY` w `GymBro/tools/schemat.sh`
- nowe pozycje w `Seed.LIBRARY` albo `FoodSeed` (też wymagają gałęzi w `onUpgrade`):
- kolejność: migracja nakłada się przy pierwszym otwarciu bazy po `adb install`, razem z kodem z tego samego APK. Co z kopią bazy sprzed migracji (`GymBro/kopie/`):

## 7. Protokół zegarek ↔ telefon

TAK / NIE

Przy TAK - kontrakt `GymBro/app/src/main/java/pl/gymbro/net/WatchApi.kt` ↔
`gymbro-watch/page/index.js` (i `gymbro-watch/app-side/index.js`):

- endpointy i pola: nowe / zmienione / usunięte
- zgodność: nowy telefon ze starą paczką na zegarku (zegarek aktualizuje się dopiero po zeskanowaniu QR) i odwrotnie
- kolejka offline: czy polecenia zapisane starą wersją dojadą po aktualizacji
- `tools/check.js` i `tools/fuzz.js` (kopia `WatchApi` w `fuzz.js` też do zmiany)

## 8. Teksty użytkownika

TAK / NIE

Przy TAK: nowe i zmienione napisy, gdzie trafiają (telefon - plik, zegarek -
ekran). Napisy na zegarku: czy mieszczą się na ekranie.

## 9. Pliki dotknięte

Prognoza, aktualizowana w trakcie `/implement`.

| Projekt | Plik | Zmiana |
|---|---|---|
| | | |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | |

Kroki ręczne: gdzie wejść, co dotknąć, co zobaczyć. Na telefonie: przed
instalacją kopia bazy do `GymBro/kopie/`, próbne dane kończ bez zapisu.

## 11. Bramki jakościowe

Dla dotkniętych projektów (pełna tabela: `.claude/commands/runcheck.md`):

- [ ] `GymBro/tools/gr.sh :app:testDebugUnitTest`
- [ ] `cd gymbro-watch && node tools/check.js`

## 12. Ryzyka i decyzje otwarte

-

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| RRRR-MM-DD | /spec | utworzony |
