# Proces pracy agenta - spec-driven development

Każda zmiana w repozytorium przechodzi przez specyfikację w `.ai/specs/`,
zanim powstanie kod. Spec jest źródłem prawdy dla implementacji.

## Siedem kroków

`/plan`, `/spec` i `/implement` uruchamia człowiek. **Od `/implement` wszystko leci
samo, bez pytań i w jednej turze:** `/implement` → `/runcheck` → `/commit` → `/merge`
razem z pushem na `origin/master`. Uruchomienie `/implement` jest zgodą na commity
i push zmian z tego speca.

### Kiedy ciąg staje

- Człowiek napisał inaczej („bez pusha", „tylko implement", „pokaż przed commitem").
- Coś poszło nie tak: czerwona albo nieuruchomiona bramka, `reviewer` zwrócił
  REJECTED, konflikt przy rebase, push odrzucony drugi raz, brak telefonu albo niezgodne dane
  przy migracji, ten sam błąd trzeci raz.
- Spec nie rozstrzyga czegoś, co zmienia zachowanie, albo trzeba wyjść poza jego
  zakres, dodać zależność, skasować dane lub zrobić force-push.

Wtedy: stop, wiersz w dzienniku speca z tym, co padło, krótki opis i propozycja
wyjścia. Niczego dalej nie commituj ani nie wypychaj. Po poprawce i zielonym
`/runcheck` ciąg idzie dalej do końca.

Krok wywołany osobno (`/runcheck`, `/commit`) też idzie dalej do `/merge`.
Sprawdzenie ręczne, którego agent nie zrobi (zegarek na nadgarstku, trasa
w terenie), ciągu nie zatrzymuje: kryterium zostaje nieodhaczone i trafia na koniec
podsumowania.

| Krok | Komenda | Co robi | Wynik |
|---|---|---|---|
| 1 (opcjonalny) | `/plan <zadanie>` | rekonesans, 2+ podejścia, rekomendacja | odpowiedź w czacie, bez plików |
| 2 | `/spec <zadanie>` | spec z szablonu, wywiad przy niejasnościach | `.ai/specs/SPEC-NNN-....md`, prośba o akceptację |
| 3 | `/implement SPEC-NNN` | kod krok po kroku według sekcji 4; migrację bazy zakłada sam na podłączonym telefonie, z kopią przed i po | kod, testy, aktualne sekcje 9 i 13; **obrazek „było / jest"**; **kod QR, gdy zmienił się zegarek** |
| 4 | `/runcheck` | bramki jakościowe na zmienionych projektach | tabela wyników i werdykt, nic nie naprawia |
| 5 (gdy coś padło) | `/improve` | celowane poprawki czerwonych bramek, potem znów `/runcheck` | zielone bramki |
| 6 | `/commit SPEC-NNN` | przegląd diffu, subagent `reviewer`, commit | commit na `master` |
| 7 | `/merge SPEC-NNN` | rebase na `origin/master`, push, spec → `done` | `master` wypchnięty |

Bez pull requestów: praca idzie prosto na `master`, `/merge` robi rebase
i push.

## Kiedy którego kroku

- **Nie wiesz jeszcze jak** (kilka dróg, nieznany kawałek kodu, ryzyko dla
  bazy albo protokołu zegarka) → zacznij od `/plan`.
- **Wiesz co i jak** (literówka, napis, oczywista poprawka) → od razu
  `/spec`, z płytko wypełnionym szablonem.
- **Bramka czerwona** → stop i opis; człowiek mówi `/improve` albo co innego.
- **Zielono** → `/commit` i `/merge` same.

## Pliki

| Plik | Po co |
|---|---|
| `.ai/README.md` | ten plik - mapa procesu |
| `.ai/lessons.md` | pułapki odkryte w pracy; dopisywane za zgodą |
| `.ai/specs/AGENTS.md` | zasady SDD: kiedy spec, nazwy, numeracja, statusy |
| `.ai/specs/SPEC-TEMPLATE.md` | jedyny szablon speca, 13 sekcji |
| `.ai/specs/SPEC-NNN-*.md` | specyfikacje |
| `.claude/commands/*.md` | siedem komend |
| `.claude/agents/reviewer.md` | obowiązkowa bramka przed commitem |
| `CLAUDE.md` | architektura i pułapki całego projektu |
| `GymBro/docs/*.md` | liczby i ich źródła (progresja, kalorie, skład ciała) |

## Dwa projekty

| Projekt | Katalog | Bramki szybkie |
|---|---|---|
| `GymBro` | `GymBro/` | `GymBro/tools/gr.sh :app:testDebugUnitTest` |
| `gymbro-watch` | `gymbro-watch/` | `node tools/check.js`, `node tools/fuzz.js` |

Protokół między nimi jest jeden: zmiana w `WatchApi.kt` prawie zawsze
pociąga zmianę w `gymbro-watch/page/index.js` (sekcja 7 speca).
