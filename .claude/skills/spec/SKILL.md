---
name: spec
description: Krok 1 spec-driven development w GymBro - pisze albo zmienia specyfikację funkcji w specs/<nazwa>/spec.md. Używaj, gdy użytkownik chce nowej funkcji albo zmiany zachowania istniejącej, zanim powstanie jakikolwiek kod.
argument-hint: "<nazwa-funkcji> [opis]"
---

# /spec - specyfikacja

Argumenty: `$ARGUMENTS` (pierwsze słowo to katalog w `specs/`, reszta to opis).

Najpierw przeczytaj `specs/README.md` - opisuje proces, statusy i zasady
numerowania wymagań. Szablon: `specs/_szablony/spec.md`.

## Nowa funkcja (katalogu jeszcze nie ma)

1. **Zbierz, co już wiadomo**, zanim cokolwiek napiszesz:
   - pamięć projektu (`MEMORY.md` i pliki, na które wskazuje) - ustalenia
     z wcześniejszych rozmów, zwłaszcza zakresy przyjęte i odrzucone,
   - `CLAUDE.md` - jak wygląda dziś okolica tej funkcji,
   - `GymBro/docs/*.md` - liczby i ich źródła,
   - kod tylko tyle, żeby wiedzieć, co już istnieje i co użytkownik dziś
     widzi. Specyfikacja nie jest planem - nie projektuj klas.
2. Załóż `specs/<nazwa>/spec.md` z szablonu. Nazwa po polsku, bez ogonków,
   z łącznikami.
3. Pisz **językiem użytkownika**: ekrany, dotknięcia, napisy. Wymagania
   numerowane `W1`, `W2`..., każde w formie „Gdy ..., to ...", każde
   sprawdzalne. Sekcja „Bez danych" jest obowiązkowa - funkcja ma działać
   u kogoś, kto się nie waży i nie wpisuje jedzenia.
4. Wszystko, czego nie wiesz albo co jest decyzją użytkownika, idzie do
   „Otwarte pytania" - **nie zgaduj**. Lepiej pięć pytań niż jedno ciche
   założenie, które wyjdzie po wdrożeniu.
5. Status `szkic`.

## Zmiana istniejącej funkcji (katalog jest)

1. Przeczytaj obecne `spec.md` i sprawdź w kodzie, czy wdrożenie się z nim
   zgadza. Rozbieżność zgłoś użytkownikowi, zanim cokolwiek zmienisz.
2. Zmieniaj wymagania w miejscu. Nowe dostają kolejny wolny numer,
   wycofane przekreślasz z datą i powodem - **nigdy nie przenumerowuj**.
3. Dopisz decyzję z datą. Status wraca na `szkic`.

## Funkcja sprzed procesu (jest w kodzie, specyfikacji nie ma)

Najpierw opisz w `spec.md` to, co **jest** (z kodu i `CLAUDE.md`), jako
wymagania W1...Wn, potem dopisz zmianę jako kolejne numery. Pokaż
użytkownikowi obie części osobno.

## Przystanek

Na koniec pokaż użytkownikowi:
- ścieżkę do pliku,
- wymagania w skrócie (jedna linia na każde),
- **otwarte pytania** - zadaj je przez `AskUserQuestion`, jeśli są ich
  najwyżej cztery i mają rozsądne odpowiedzi do wyboru.

Po odpowiedziach wpisz je w specyfikację (wymaganie albo „Czego nie
robimy", plus wpis w „Decyzje"). Gdy pytań już nie ma i użytkownik
zaakceptuje całość, zmień status na `przyjęta`.

**Nie pisz planu ani kodu w tym kroku.** Następny krok to `/spec-plan`.
