---
description: Krok 1 - rekonesans i plan podejścia, bez zmian w plikach
argument-hint: [opis zadania]
allowed-tools: Read, Grep, Glob, Task, Agent, WebSearch, Skill
---

# /plan

Zadanie: $ARGUMENTS

Krok opcjonalny. Wynik idzie do odpowiedzi, nie do pliku - `/spec` przeniesie go do sekcji 4.

## Kroki

1. **Ustal projekty.** `GymBro` (telefon), `gymbro-watch` (zegarek), oba? Zmiana w `GymBro/app/src/main/java/pl/gymbro/net/WatchApi.kt` prawie zawsze dotyka też `gymbro-watch/page/index.js`.
2. **Przeczytaj konwencje:** `CLAUDE.md` (rozdział o okolicy zadania), `.ai/lessons.md`, przy liczbach `GymBro/docs/*.md`.
3. **Rekonesans przez subagenta `Explore`** - zleć mu znalezienie plików i obecnego zachowania, wróć z wnioskami, nie ze zrzutami plików.
4. **Zadanie niedoprecyzowane → wywiad.** Jedno pytanie na raz, czekaj na odpowiedź.
5. **Minimum dwa podejścia** z kompromisami, rekomendacja jednego z powodem.
6. **Ryzyka**, zawsze sprawdź:
   - baza: zmiana `data/Schema.kt` (`VERSION`, `onUpgrade`), nowa pozycja w `Seed.LIBRARY` albo `FoodSeed`
   - protokół zegarek ↔ telefon: zgodność starej paczki na zegarku z nowym telefonem, kolejka offline
   - wpływ na drugi projekt
   - zgody Androida (Bluetooth, lokalizacja, Health Connect, urządzenia w pobliżu)

## Format odpowiedzi

```
## Problem
## Proponowane podejście
## Kroki
## Projekty i pliki
## Ryzyka
## Pytania otwarte
```

## Twarde zasady

- Zero edycji plików. Żadnego `Write`, `Edit`, żadnych komend zmieniających stan.
- Nie zgaduj ścieżek i nazw - sprawdź w plikach albo zapytaj.
- Pytania otwarte → wypisz je i stop, bez przechodzenia dalej.
- Nie zaczynaj `/spec` w tej samej turze.

Kończ zdaniem: „Gotowe do `/spec`." albo listą pytań.
