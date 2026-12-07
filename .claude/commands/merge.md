---
description: Krok 7 - rebase na origin/master, push za zgodą, spec do done
argument-hint: [SPEC-NNN]
allowed-tools: Read, Grep, Glob, Edit, Bash
---

# /merge

Spec: $ARGUMENTS

Repozytorium nie używa pull requestów ani gałęzi wydaniowej: jedyna gałąź to `master`, zdalne `origin` (`github.com/kubab96/GymBro`). Ten krok wypycha zacommitowaną pracę prosto na `origin/master`.

## Kroki

1. **Warunek:** commity ze speca zrobione (hash w dzienniku), ostatni `/runcheck` zielony, wszystkie kryteria w sekcji 5 odhaczone. Brakuje czegoś → stop i powiedz czego.
2. **Spec:** Status `done`, wiersz w dzienniku. Commit tej zmiany jak w `/commit` (pokaż wiadomość, czekaj na zgodę), np. `Specyfikacja: SPEC-NNN wdrozona` ze stopką `Spec: SPEC-NNN`.
3. **Synchronizacja:**
   ```sh
   git fetch origin
   git status -sb
   git log --oneline HEAD..origin/master
   ```
   Pusto → nic do łączenia. Są obce commity → `git rebase origin/master` (gałąź bazowa zawsze `master`; wątpliwość → pytaj).
4. **Konflikty** → rozwiąż, pokaż jak, i obowiązkowo `/runcheck` od nowa, zanim cokolwiek wypchniesz. Stop w tej turze.
5. **Push:** pokaż `git log --oneline origin/master..HEAD` i zapytaj. Dopiero po wyraźnej zgodzie `git push origin master`. Dziennik speca: push.
6. **Podsumowanie** w odpowiedzi (zamiast opisu PR):
   ```
   ## Co i po co
   ## Spec
   ## Kryteria akceptacji (z dowodem)
   ## Bramki jakościowe
   ## Uwaga dla recenzenta
   ```
7. **Lekcje:** przejrzyj `.ai/lessons.md` i dziennik speca. Coś dojrzało do reguły w `.ai/specs/AGENTS.md` albo pułapki w `CLAUDE.md` → zaproponuj, nie dopisuj bez zgody.

## Twarde zasady

- Push tylko za wyraźną zgodą, w tej turze, dla tych commitów.
- Nigdy `git push --force` ani `--force-with-lease` na `master` bez jednoznacznego polecenia.
- Rebase tylko commitów jeszcze niewypchniętych.
- Nie kasuj gałęzi, nie twórz PR.
- Po konflikcie bez ponownego `/runcheck` nie ma pusha.

Kończ zdaniem: „Gotowe. SPEC-NNN: `done`."
