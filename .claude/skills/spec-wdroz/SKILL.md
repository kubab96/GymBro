---
name: spec-wdroz
description: Krok 4 spec-driven development w GymBro - wdraża zadania z specs/<nazwa>/zadania.md, pilnuje zgodności ze specyfikacją i zamyka zmianę (status, archiwum planu, CLAUDE.md). Używaj, gdy istnieje zadania.md do przyjętego planu.
argument-hint: "<nazwa-funkcji> [numer zadania]"
---

# /spec-wdroz - wdrożenie

Argumenty: `$ARGUMENTS` - katalog w `specs/`, opcjonalnie numer zadania
(bez numeru: kolejne nieodhaczone, po kolei do końca).

## Przed pierwszym zadaniem

Przeczytaj `spec.md`, `plan.md` i `zadania.md` z `specs/<nazwa>/`.
Jeśli zadanie dotyka danych na telefonie (migracja, kasowanie, przepisanie
wierszy) - najpierw kopia bazy do `GymBro/kopie/`, jak każe `CLAUDE.md`.

## Każde zadanie

1. Zrób dokładnie to zadanie. Konwencje z `CLAUDE.md` obowiązują w pełni:
   krótkie myślniki, komentarze po polsku o tym, dlaczego, testy po polsku.
2. Uruchom sprawdzenie wpisane w zadaniu. Nie przechodzi - naprawiasz,
   nie osłabiasz testu.
3. Odhacz `[x]` w `zadania.md` od razu, nie na końcu.

## Gdy kod nie zgadza się ze specyfikacją

Wychodzi przy wdrażaniu, że wymaganie jest niewykonalne, sprzeczne albo
złe? **Zatrzymaj się i zapytaj użytkownika.** Nie wdrażaj „prawie" tego,
co w spec, i nie zmieniaj spec po cichu. Po decyzji: zmiana w `spec.md`
(wymaganie + wpis w „Decyzje" z datą), w razie potrzeby w `plan.md`,
dopiero potem kod.

Drobne decyzje techniczne, których spec nie dotyczy, podejmujesz sam
i dopisujesz do `plan.md`.

## Zamknięcie (po ostatnim zadaniu)

Przejdź sekcję „Zamknięcie" w `zadania.md` punkt po punkcie:

- pełne testy jednostkowe; przy zmianie schematu `schemat.sh`; przy zmianie
  zegarka `check.js`, `fuzz.js` i **kod QR wysłany do rozmowy** - zasady
  z `CLAUDE.md`, rozdział „Zegarek",
- tabela „Jak sprawdzimy" w `spec.md`: przy każdym wymaganiu prawdziwe
  sprawdzenie, które przeszło (nazwa testu, scenariusz), albo uczciwe
  „na telefonie, czeka na trening",
- status `wdrożona`, albo `niesprawdzona`, gdy cokolwiek czeka na
  prawdziwy trening albo urządzenie,
- `CLAUDE.md` i `docs/` według sekcji „Dokumentacja po wdrożeniu" w planie,
- `plan.md` → `archiwum/RRRR-MM-DD-plan.md`, `zadania.md` →
  `archiwum/RRRR-MM-DD-zadania.md` (`git mv`, data dzisiejsza).

Commit tylko na prośbę użytkownika, zasady z `CLAUDE.md` (bez linijek
o współautorstwie, przez `git commit -F plik`). Spec, kod i archiwum idą
w jednym commicie - wtedy historia `spec.md` w gicie pokazuje, która zmiana
kodu wdrożyła które wymaganie.
