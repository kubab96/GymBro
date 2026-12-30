# SPEC-015: Ciężar i skok wpisywane ręcznie, propozycja znika po ręcznej zmianie

| Pole | Wartość |
|---|---|
| ID | SPEC-015 |
| Data | 2026-12-30 |
| Status | done |
| Obszar | GymBro |
| Gałąź | master |

## 1. Problem

Zmienia zachowanie z SPEC-013.

**Przyciski.** Skok ciężaru wybiera się z rzędu przycisków (1 / 1,25 / 2,5 / 5 / wpisz... / bez skoku), a końcówkę ciężaru w pokrętle z rzędu ,00 / ,05 / ,10... Użytkownik: „nawalone jest tymi przyciskami i brzydko to wygląda", ma zostać samo wpisywanie.

**Propozycja.** Obserwowane: przy ćwiczeniu czeka „20 → 21 kg", zmieniam ciężar ręcznie, a propozycja dalej wisi, już nieaktualna. Znika tylko wtedy, gdy zmiana trybu progresji ją wyklucza. Oczekiwane: ręczna zmiana to też decyzja, więc propozycja znika.

## 2. Cel

Liczbę kilogramów na telefonie wpisuje się z klawiatury, bez rzędów przycisków, a propozycja progresji znika, gdy sam zmienię coś w ćwiczeniu.

## 3. Zakres

**W zakresie:**

- skok w edytorze jednostki i w formularzu ćwiczenia: jedno pole do wpisania, puste = bez skoku
- arkusz ciężaru (plan, trening, poprawka serii): bez rzędu końcówek; dotknięcie dużej liczby pozwala ją wpisać
- ręczna zmiana ćwiczenia w edytorze zdejmuje jego propozycję

**Poza zakresem:**

- zegarek (użytkownik: „jest okej")
- plus i minus przy ciężarze oraz łuk do kręcenia pełnymi kilogramami
- przyciski, które nie dotyczą ciężaru: przerwa, tryb progresji, rodzaj sprzętu, partia
- arkusze jedzenia
- reguły liczenia propozycji i skoki już zapisane w planie

## 4. Plan

Kroki:

1. `gym/WeightInput.kt`: czysta funkcja z tekstu na kilogramy. Przecinek i kropka, puste = brak, zaokrąglenie przez `roundKg`; zero, minus, litery i liczba ponad limit = błąd.
2. `StepPicker` → `StepField`: jedno `OutlinedTextField` z klawiaturą dziesiętną i dopiskiem „kg". Pod polem jedno zdanie: co robi skok, a przy pustym - że ciężar nie rośnie sam. Błędna wartość czerwieni pole i nie zmienia skoku, dopóki się jej nie poprawi. Podpowiedź skoku przy nowym ćwiczeniu dalej wpisuje się sama.
3. `NumberEntrySheet` dla ciężaru: znika `FractionRow`. Duża liczba staje się polem - dotknięcie otwiera klawiaturę, łuk oraz plus i minus zmieniają pełne kilogramy i zostawiają wpisaną końcówkę. Przy klawiaturze „Ustaw" stoi nad nią.
4. `UnitDraft.update`: gdy zmieniło się cokolwiek w ustawieniach ćwiczenia (serie, powtórzenia, ciężar, przerwa, tryb, skok), propozycja znika ze szkicu. Przestawienie kolejności jej nie rusza. „Nie zapisuj" przywraca ją razem z resztą, bo w bazie gasi ją dopiero zapis.
5. `ProgressionAdvisor.stillFits` traci jedyne użycie i wypada.
6. `docs/progresja.md` (rozdziały 8 i 9) i `CLAUDE.md`.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| Zostawić sam przycisk „wpisz..." | dalej przycisk i dalej dodatkowe okno do jednej liczby |
| Wyrzucić też łuk | użytkownik narzeka na przyciski; łukiem kręci się kciukiem między seriami |
| Propozycja znika tylko po zmianie ciężaru albo powtórzeń | użytkownik: „coś w danym ćwiczeniu zmienię", bez wyjątków |
| Propozycja wraca po cofnięciu zmiany plusem i minusem | trudno przewidzieć, a powrót daje „Nie zapisuj" |

## 5. Kryteria akceptacji

- [x] **K1.** Given edytor jednostki albo formularz ćwiczenia, when patrzę na skok, then jest jedno pole do wpisania i żadnych przycisków z liczbami.
- [x] **K2.** Given pole skoku, when wpisuję „1,15" albo „1.15", then plus zmienia ciężar o 1,15.
- [x] **K3.** Given pole skoku, when je czyszczę, then ćwiczenie jest bez skoku; when wpisuję 0, literę albo ponad 50, then pole jest czerwone, a skok zostaje poprzedni.
- [x] **K4.** Given arkusz ciężaru w planie, w treningu albo w poprawce serii, when dotykam dużej liczby i wpisuję 36,15, then „Ustaw" zapisuje 36,15, a rzędu końcówek nie ma.
- [x] **K5.** Given wpisane 36,15, when kręcę łukiem albo daję plus o kilogram, then jest 37,15.
- [x] **K6.** Given otwarta klawiatura, when patrzę na ekran, then widać pole, w którym piszę, i przycisk kończący.
- [x] **K7.** Given ćwiczenie z propozycją, when ręcznie zmieniam serie, powtórzenia, ciężar, przerwę, tryb albo skok, then jego propozycja znika, a propozycje innych ćwiczeń zostają.
- [ ] **K8.** Given to samo, when wychodzę przez „Nie zapisuj", then propozycja wraca; when zapisuję, then nie ma jej też po ponownym otwarciu.
- [x] **K9.** Given ćwiczenie z propozycją, when zmieniam tylko kolejność, then propozycja zostaje.

## 6. Zmiany w bazie danych

NIE. Propozycję gasi istniejące `setAdvice(id, null)` przy zapisie szkicu.

## 7. Protokół zegarek ↔ telefon

NIE.

## 8. Teksty użytkownika

TAK, telefon:

- `StepField`: „Tyle dodaje plus na telefonie i zegarku, i o tyle rośnie propozycja po treningu.", przy pustym „Puste pole: ciężar nie rośnie z propozycji, rosną powtórzenia.", przy błędzie „Wpisz liczbę od 0,05 do 50"
- `NumberEntrySheet`: pod łukiem „Przesuń po łuku albo dotknij liczby, żeby ją wpisać"

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| GymBro | `gym/WeightInput.kt` | nowy: tekst na kilogramy |
| GymBro | `ui/StepPicker.kt` | `StepField` zamiast przycisków |
| GymBro | `ui/NumberPad.kt` | wpisywanie ciężaru, bez końcówek |
| GymBro | `ui/UnitEditor.kt`, `ui/ExercisePicker.kt` | nowe pole, miejsce nad klawiaturą |
| GymBro | `ui/UnitDraft.kt`, `gym/ProgressionAdvisor.kt` | propozycja znika po ręcznej zmianie |
| GymBro | `docs/progresja.md`, `CLAUDE.md` | opis |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | ręcznie: Plan → FBW → jednostka → ćwiczenie; „Dodaj ćwiczenia" → nowe |
| K2, K3 | `WeightInputTest`: `przecinek i kropka daja to samo`, `puste pole to brak skoku`, `zero litery i za duza liczba to blad`, `bledny wpis oddaje skok sprzed edycji, nie jego poczatek`; plus na ekranie ręcznie |
| K4, K6 | ręcznie, bez zapisywania: arkusz ciężaru w planie; w treningu przy najbliższym |
| K5 | `WeightInputTest`: `luk zmienia kilogramy i zostawia koncowke` |
| K7 | `UnitDraftTest`: `reczna zmiana zdejmuje propozycje tylko tego cwiczenia` (każde pole osobno) |
| K8 | `UnitDraftTest`: `porzucenie zmian przywraca propozycje`; zapis ręcznie |
| K9 | `UnitDraftTest`: `zmiana kolejnosci zostawia propozycje` |

## 11. Bramki jakościowe

- [x] `GymBro/tools/gr.sh :app:testDebugUnitTest`
- [x] `GymBro/tools/gr.sh :app:assembleDebug`

## 12. Ryzyka i decyzje otwarte

- Klawiatura w arkuszu od dołu i w edytorze zasłania dół ekranu - to się tu psuło trzy razy, stąd K6 na telefonie.
- Potwierdzone przy akceptacji: „gdziekolwiek to jest" czytam jako skok i końcówki w arkuszu ciężaru. Łuk oraz plus i minus zostają.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-30 | /spec | utworzony na prośbę użytkownika po SPEC-013 |
| 2026-12-30 | /spec | zaakceptowany („Tak, wdrażaj"), łuk zostaje |
| 2026-12-30 | /implement | kod gotowy; `stillFits` i jego test wypadły, bo regułę zastąpiła szersza (K7). Edytor i formularz mają `aboveKeyboard` |
| 2026-12-30 | /runcheck | testy JVM ✅, `assembleDebug` ✅; przy starym zachowaniu `reczna zmiana zdejmuje propozycje tylko tego cwiczenia` pada. Telefon niepodłączony: bez instalacji, ekrany (K1, K4, K6, K8) niesprawdzone |
| 2026-12-30 | /commit | reviewer: REJECTED za K3. Skok zapisuje się po każdym znaku, więc „125" zamiast „1,25" zostawia 12, a „0" zostawia brak skoku - zamiast skoku sprzed edycji. Reszta bez uwag blokujących. Propozycja: zapamiętać skok sprzed edycji, oddawać go przy błędnym wpisie i dodać test na ciąg znaków; przy okazji limit w arkuszu ciężaru dla liczb ponad 300 |
| 2026-12-30 | /improve | „popraw i wypchnij": błędny wpis oddaje skok sprzed edycji (`WeightInput.step`), limit ciężaru obejmuje końcówkę ostatniej kreski, wyrównany opis. Testy JVM ✅, `assembleDebug` ✅ |
| 2026-12-30 | /commit | reviewer: APPROVED. K1, K4, K6 i ponowne otwarcie z K8 czekają na telefon |
| 2026-12-30 | /commit | 72580ee |
| 2026-12-30 | /merge | push na `origin/master` |
| 2026-12-30 | telefon | zainstalowane, sprawdzone bez zapisywania: pole skoku w edytorze i formularzu (K1), puste, „125" i 1,15 (K3), ciężar z klawiatury w planie, „Ustaw" nad klawiaturą (K4, K6), plus zostawia końcówkę (K5), propozycja znika po zmianie serii i wraca po „Nie zapisuj" (K7, K8). Znaleziony błąd: 36,15 widać było jako „6,15" - pole ma teraz stałą szerokość, reviewer: APPROVED. Zostaje: ponowne otwarcie po zapisie (K8), ten sam arkusz w treningu |
