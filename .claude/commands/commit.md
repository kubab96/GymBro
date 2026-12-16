---
description: Krok 6 - przegląd diffu, reviewer, commit
argument-hint: [SPEC-NNN]
allowed-tools: Read, Grep, Glob, Bash, Task, Agent
---

# /commit

Spec: $ARGUMENTS

## Kroki

1. **Warunek:** ostatni `/runcheck` w dzienniku speca zielony (brak `❌`) i od tego czasu brak zmian w kodzie (`git diff --stat`, porównaj z plikami w dzienniku). Kod się zmienił → ponów `/runcheck`; czerwony → stop.
2. **Przejrzyj cały diff** (`git diff HEAD`, nieśledzone przez `git ls-files --others --exclude-standard`) pod kątem:
   - logów debug (`Log.d` poza `BuildConfig.DEBUG`, `console.log` w `gymbro-watch/`)
   - zakomentowanego kodu
   - sekretów: `gymbro-watch/utils/config/link.js` (token pilota), kody parowania
   - artefaktów builda: `build/`, `dist/`, `*.zab`, `*.zpk`, `gymbro-watch/qr/`
   - kopii bazy: `GymBro/kopie/`, `*.db`
   - `local.properties`, `.env*`
   - zmian formatowania w plikach, których spec nie dotyczy
   - zmian spoza sekcji 9 speca
   - długich myślników (`—`) - w repo tylko krótkie (`-`)
3. **Subagent `reviewer`:** przekaż ścieżkę speca i polecenie przejrzenia diffu. Werdykt APPROVED albo REJECTED. Poczekaj na werdykt. REJECTED → stop, wpis w dzienniku, uwagi blokujące w rozmowie. Samo niesprawdzone kryterium ręczne nie jest powodem REJECTED.
4. **Kryteria akceptacji** (sekcja 5): przy każdym konkretny dowód - test z wynikiem albo kroki ręczne, które człowiek potwierdził. Odhacz w specu tylko te z dowodem; ręczne bez potwierdzenia zostają nieodhaczone i nie zatrzymują commita.
5. **Commity atomowe.** Zmiana w obu projektach → osobny commit na projekt (`GymBro`, potem `gymbro-watch`); spec i dokumentacja w commicie projektu, którego dotyczą najbardziej.
6. **Wiadomość** według konwencji repo (`git log -30`):
   - tytuł `Obszar: opis` po polsku bez ogonków, np. `Zegarek: ...`, `Kalorie: ...`, `Progresja: ...`, `Plan: ...`
   - pusta linia, body: dlaczego, punktami `- ...`, linie do ok. 72 znaków
   - stopka `Spec: SPEC-NNN`
   - **bez `Co-Authored-By`** i bez wzmianki o narzędziu
7. **Commit od razu**, bez pytania: wiadomość do pliku tymczasowego poza repo, `git add <pliki>` (z nazwy, nie `-A`), `git commit -F <plik>`. Dziennik speca: hash commita.

## Twarde zasady

- Bez commita, gdy bramki nie są zielone albo nie ma APPROVED.
- Bez `--no-verify`, bez `--amend` na wypchniętych commitach, bez pusha w tym kroku.
- Wiadomość zawsze przez `git commit -F plik` - heredoc potrafił wstrzyknąć własny `EOF` do treści.
- Nie odhaczaj kryterium bez dowodu.

Po commicie przejdź do `/merge` w tej samej turze, bez pytania.
