# Specyfikacje

Każda nowa funkcja i każda zmiana zachowania zaczyna się tutaj, nie w kodzie.
Najpierw ustalamy, **co** ma się dziać i po czym poznamy, że się dzieje -
dopiero potem **jak**. Powód jest prosty: w tym projekcie najdroższe błędy nie
były błędami w kodzie, tylko w ustaleniach. Licznik serii, który rozjeżdżał
się z dziennikiem, wibracja „wszystko dojechało" w środku przerwy, dwa
podejścia do „domu bez sztangi" - wszystkie były dobrze napisane i źle
pomyślane.

## Cztery kroki

| Krok | Komenda | Plik | Kto decyduje |
|---|---|---|---|
| 1. Specyfikacja | `/spec` | `spec.md` | użytkownik akceptuje |
| 2. Plan techniczny | `/spec-plan` | `plan.md` | użytkownik akceptuje |
| 3. Zadania | `/spec-zadania` | `zadania.md` | - |
| 4. Wdrożenie | `/spec-wdroz` | kod, testy, `spec.md` | - |

Między krokami 1 i 2 oraz 2 i 3 jest **przystanek**: Claude pokazuje wynik
i czeka na akceptację. Nie piszemy planu do specyfikacji z otwartymi
pytaniami i nie piszemy kodu do nieprzyjętego planu.

**Specyfikacja mówi językiem użytkownika.** Co widać na ekranie, co się
dzieje po dotknięciu, co przy braku danych, czego funkcja celowo nie robi.
Bez nazw klas, tabel i plików - te są w planie. Test: czy da się ją przeczytać
na siłowni, bez repozytorium przed sobą.

**Plan mówi językiem kodu.** Które pliki, czy zmienia się schemat bazy, czy
protokół zegarka, gdzie stoi każde wymaganie, jakie testy je pilnują.

## Układ katalogu

```
specs/
  README.md             ten plik
  _szablony/            spec.md, plan.md, zadania.md
  licznik-serii/        jedna funkcja = jeden katalog, nazwa po polsku, bez ogonków
    spec.md             żyje tak długo jak funkcja
    plan.md             tylko w trakcie zmiany
    zadania.md          tylko w trakcie zmiany
    archiwum/           2026-12-06-plan.md, 2026-12-06-zadania.md
```

## Specyfikacja żyje dalej

Po wdrożeniu `spec.md` zostaje **źródłem prawdy dla zachowania funkcji**,
tak jak `GymBro/docs/progresja.md` jest źródłem prawdy dla liczb progresji.
Zmiana zachowania wdrożonej funkcji zaczyna się od zmiany jej `spec.md` -
różnica w gicie jest wtedy opisem zmiany. Plan i zadania to zapis jednej
zmiany: po wdrożeniu idą do `archiwum/` z datą.

Kod, który zachowuje się inaczej niż specyfikacja, to błąd w jednym z nich -
trzeba rozstrzygnąć w którym, a nie przemilczeć.

## Statusy

Pierwsza linia pod tytułem `spec.md`:

| Status | Znaczy |
|---|---|
| `szkic` | piszemy, są otwarte pytania |
| `przyjęta` | użytkownik zaakceptował, otwartych pytań brak |
| `w realizacji` | jest przyjęty plan, trwa wdrażanie |
| `wdrożona` | w kodzie, testy przechodzą, plan i zadania w archiwum |
| `niesprawdzona` | wdrożona, ale zachowanie na telefonie albo zegarku czeka na prawdziwy trening |
| `wycofana` | funkcję usunięto; spec zostaje jako zapis decyzji |

## Wymagania

Każde wymaganie ma numer (`W1`, `W2`...) i formę, którą da się sprawdzić:

> **W3.** Gdy ćwiczenie nie ma przypisanej partii, jego serie nie wchodzą do
> licznika i nie dają ostrzeżenia.

Numerów nie przenumerowujemy - usunięte wymaganie zostaje jako
„~~W3~~ wycofane 2026-12-10: powód". Plan, zadania i testy wskazują
wymagania po numerze, więc przenumerowanie zerwałoby te odnośniki.

## Kiedy nie trzeba

Bez specyfikacji: poprawka błędu, który ewidentnie łamie istniejące
zachowanie (opisane w `spec.md`, w `docs/` albo w `CLAUDE.md`), zmiana
napisu, refaktor bez zmiany zachowania, narzędzia w `tools/`. Jeśli przy
poprawce wychodzi, że „istniejące zachowanie" nigdzie nie jest opisane albo
opis jest dwuznaczny - to już jest zmiana zachowania.

## Związek z resztą dokumentacji

- `GymBro/docs/*.md` trzymają **liczby i ich źródła** (badania, konwencje,
  pomiary). Specyfikacja ich nie powtarza, tylko wskazuje rozdział. Nowa
  liczba z badania albo od trenera ląduje w `docs/`, nie w `spec.md`.
- `CLAUDE.md` trzyma **architekturę i pułapki** całego projektu. Wdrożenie
  dopisuje tam to, co dotyczy więcej niż jednej funkcji albo jest pułapką.
- Specyfikacje sprzed tego procesu nie istnieją - stare funkcje opisuje
  `CLAUDE.md`. Specyfikację dla starej funkcji piszemy przy pierwszej
  zmianie jej zachowania, od opisu tego, co jest, a potem zmiany.
