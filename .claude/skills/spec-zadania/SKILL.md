---
name: spec-zadania
description: Krok 3 spec-driven development w GymBro - rozpisuje przyjęty plan na listę małych zadań w specs/<nazwa>/zadania.md. Używaj po akceptacji plan.md.
argument-hint: "<nazwa-funkcji>"
---

# /spec-zadania - lista zadań

Argument: `$ARGUMENTS` - katalog w `specs/`.

## Warunki wejścia

`specs/$ARGUMENTS/plan.md` ze statusem `przyjęty`. Inaczej zatrzymaj się
i powiedz, czego brakuje.

## Praca

Wypełnij `specs/$ARGUMENTS/zadania.md` z szablonu `specs/_szablony/zadania.md`:

- **Każde zadanie wskazuje wymagania** (`W1, W3`), pliki i sprawdzenie -
  konkretne polecenie albo nazwę testu, nie „sprawdzić, czy działa".
- **Każde wymaganie ze specyfikacji jest w co najmniej jednym zadaniu.**
  Sprawdź to na końcu, wymaganie po wymaganiu.
- Kolejność: czysta logika z testami → baza i migracja → ekran telefonu →
  zegarek. Test przed kodem tam, gdzie da się go napisać z samej
  specyfikacji.
- Zadanie mieści się w jednym podejściu i zostawia projekt w stanie, który
  się buduje i przechodzi testy.
- Sekcję „Zamknięcie" zostaw z szablonu i skreśl punkty, które nie dotyczą
  (np. schemat, gdy plan go nie rusza).

Pokaż użytkownikowi listę w skrócie. Akceptacja nie jest wymagana - lista
wynika z przyjętego planu - ale jeśli zadań wyszło dużo więcej, niż plan
sugerował, powiedz to.

Następny krok to `/spec-wdroz`.
