---
description: Krok 2 - specyfikacja SPEC-NNN w .ai/specs/ z szablonu
argument-hint: [opis zadania]
allowed-tools: Read, Grep, Glob, Write, Edit, Task, Agent, Skill
---

# /spec

Zadanie: $ARGUMENTS

## Kroki

1. **Przeczytaj konwencje** przed wypełnianiem: `.ai/specs/AGENTS.md`, `CLAUDE.md`, `.ai/lessons.md`, `.ai/specs/SPEC-TEMPLATE.md`. Przy liczbach `GymBro/docs/*.md`.
2. **Niejasny zakres → wywiad**, jedno pytanie na raz. Spec na domysłach jest gorszy niż brak speca.
3. **Numer:** najwyższy `SPEC-NNN` w `.ai/specs/` + 1. Plik: `.ai/specs/SPEC-{NNN}-{RRRR-MM-DD}-{tytul-kebab}.md`, data dzisiejsza, tytuł bez ogonków.
4. **Wypełnij szablon w całości:**
   - nagłówek: Status `draft`, Obszar z nazwy (`GymBro`, `gymbro-watch`), Gałąź `master`
   - sekcja 3: „Poza zakresem" obowiązkowe
   - sekcja 4: wynik `/plan` z tej rozmowy, jeśli był; inaczej kroki i alternatywy sam
   - sekcja 5: kryteria `K1`, `K2`... w formie `Given ... when ... then ...`, każde sprawdzalne
   - sekcja 10: przy każdym kryterium konkretny test (klasa i nazwa w odwrotnych apostrofach, scenariusz w `check.js`) albo kroki ręczne (gdzie wejść, co dotknąć, co zobaczyć)
   - sekcje 6 i 7: sprawdź w kodzie, czy zadanie dotyka bazy i protokołu zegarka. Jeśli tak - nigdy „n/d"
   - sekcja nieistotna → „n/d", nagłówek zostaje
   - sekcja 13: wiersz `| <data> | /spec | utworzony |`
5. **Rozmiar:** spec dłuższy niż 1-2 ekrany → powiedz wprost, że zadanie trzeba podzielić, i zaproponuj podział.
6. **Pokaż:** ścieżkę pliku, kryteria w skrócie (linia na każde), pytania z sekcji 12.
7. **Po akceptacji** człowieka: Status `accepted`, wiersz w dzienniku.

## Twarde zasady

- Zawsze plik w `.ai/specs/`, nigdy sam spec w odpowiedzi.
- Nie wymyślaj wymagań. Niejasność → sekcja 12 i pytanie.
- Projekty z nazwy, nie zbiorczo.
- Krótkie myślniki (`-`), nigdy długie.
- Nie zaczynaj implementacji w tej samej turze, nawet po akceptacji.

Kończ prośbą o akceptację speca. Po akceptacji: „Gotowe do `/implement SPEC-NNN`."
