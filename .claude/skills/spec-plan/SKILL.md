---
name: spec-plan
description: Krok 2 spec-driven development w GymBro - pisze plan techniczny specs/<nazwa>/plan.md do przyjętej specyfikacji. Używaj, gdy spec.md ma status „przyjęta" i trzeba ustalić, jak ją wdrożyć.
argument-hint: "<nazwa-funkcji>"
---

# /spec-plan - plan techniczny

Argument: `$ARGUMENTS` - katalog w `specs/`.

## Warunki wejścia

Przeczytaj `specs/$ARGUMENTS/spec.md`. Jeśli status nie jest `przyjęta`
albo lista „Otwarte pytania" nie jest pusta - **zatrzymaj się** i powiedz
użytkownikowi, czego brakuje. Planu do szkicu nie piszemy.

## Praca

1. Przeczytaj `CLAUDE.md` w całości - architektura i „Rzeczy, które łatwo
   zepsuć" przesądzają o połowie decyzji (podział pracy telefon/zegarek,
   schemat bez Room, szkice w edytorach, klocki z `Style.kt`).
2. Przejdź kod, którego dotknie każde wymaganie. Plan ma wskazywać
   konkretne pliki i funkcje, nie „gdzieś w UI".
3. Wypełnij `specs/$ARGUMENTS/plan.md` z szablonu `specs/_szablony/plan.md`:
   - **tabela Wymaganie → kod obejmuje każde W** ze specyfikacji; wymaganie
     bez miejsca w kodzie to dziura w planie,
   - sekcja „Dotknięte obszary" - odpowiedz na każdy punkt, choćby „nie",
   - wydziel czystą logikę do testów na JVM tam, gdzie się da,
   - testy z nazwami po polsku w odwrotnych apostrofach.
4. Gdy przy planowaniu wyjdzie, że specyfikacja jest sprzeczna, niewykonalna
   albo czegoś nie mówi - **nie łataj tego w planie**. Wróć do użytkownika:
   zmiana idzie najpierw do `spec.md` (nowa decyzja, status znów `szkic`).

## Przystanek

Pokaż użytkownikowi podejście, listę plików, czy rusza schemat i protokół
zegarka, i ryzyka. Gdy zaakceptuje: status planu `przyjęty`, status
specyfikacji `w realizacji`.

**Nie pisz kodu w tym kroku.** Następny krok to `/spec-zadania`.
