# Plan: <Nazwa funkcji>

Do specyfikacji: `spec.md` z RRRR-MM-DD · Status: szkic | przyjęty

## Podejście

<Dwa-trzy akapity: gdzie funkcja siedzi w architekturze i dlaczego tam.
Jeśli były warianty - który wybrany i co przesądziło.>

## Wymaganie → kod

| Wymaganie | Gdzie | Jak |
|---|---|---|
| W1 | `GymBro/app/src/main/java/pl/gymbro/...` | |

## Dotknięte obszary

<!-- Odpowiedz na każde, choćby „nie". -->

- **Schemat bazy:** nie | tak - `VERSION` N → N+1, `Vn_STATEMENTS`, gałąź
  w `onUpgrade`, `tools/schemat.sh` na kopii po migracji. Żadna tabela
  z danymi nie znika.
- **Nowe ćwiczenia albo produkty w zestawie:** nie | tak - wymagają gałęzi
  w `onUpgrade`.
- **Protokół zegarka:** nie | tak - `WatchApi.kt` i `gymbro-watch/page/index.js`
  razem, scenariusze w `check.js`, przebieg `fuzz.js`, kod QR.
- **Liczba z badania albo od trenera:** nie | tak - rozdział w `docs/*.md`.
- **Ekran z polem tekstowym:** nie | tak - klawiatura zasłania dół ekranu.
- **Klocki wyglądu:** z `ui/Style.kt`; nowy klocek tylko z uzasadnieniem.

## Czysta logika i testy

<Co da się wydzielić do czystej funkcji testowanej na JVM, bez emulatora
(jak `ProgressionAdvisor`). Lista testów z nazwami po polsku.>

## Ryzyka

<Co może pójść źle na prawdziwych danych - trzy tysiące aktywności
w historii, trening bez łączności, ubity pilot. Czego nie da się sprawdzić
bez telefonu.>

## Dokumentacja po wdrożeniu

- `spec.md`: status, decyzje z wdrożenia
- `CLAUDE.md`: <co, jeśli cokolwiek - architektura albo pułapka>
- `docs/*.md`: <co>
