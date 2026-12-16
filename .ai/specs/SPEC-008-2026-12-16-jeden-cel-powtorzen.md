# SPEC-008: Jeden cel powtórzeń zamiast zakresu od-do

| Pole | Wartość |
|---|---|
| ID | SPEC-008 |
| Data | 2026-12-16 |
| Status | done |
| Obszar | GymBro |
| Gałąź | master |

## 1. Problem

**Obserwowane:** telefon pokazuje i każe ustawiać powtórzenia jako zakres (4 × 8-12), a zegarek jedną liczbę. Dwa ekrany mówią o tym samym inaczej.

**Oczekiwane:** przy ćwiczeniu stoi jedna liczba powtórzeń, np. 4 × 12.

Dziś górna granica (`repsTo`) decyduje o podwyżce: suma co najmniej serie × góra. Dolna (`repsFrom`) to punkt startu po podwyżce, próg wejścia cięższego ciężaru do planu (SPEC-004: dół minus 2) i próg zastoju. Bez dolnej granicy progresja nie wie, od ilu powtórzeń wolno zacząć na nowym ciężarze.

## 2. Cel

Użytkownik widzi i ustawia jeden cel powtórzeń, a progresja działa jak dotąd.

## 3. Zakres

**W zakresie:**

- edytor jednostki: jeden regulator powtórzeń zamiast dwóch
- wszystkie miejsca z zakresem na telefonie: plan, gotowe plany, trwający trening, podsumowanie ćwiczenia, karty z propozycją, opisy trybów progresji
- dolna granica liczona przez aplikację i niewidoczna

**Poza zakresem:**

- liczba na zegarku i na ekranie treningu przy zapisie serii: dalej propozycja na dziś (średnia + 1, najwyżej cel), nie sam cel
- reguły progresji i ich progi (SPEC-004)
- przeliczanie dolnej granicy w istniejących planach
- treść gotowych planów i opisy, które mówią o „niskim zakresie"

## 4. Plan

**Cel to dzisiejsza górna granica.** Dolna zostaje w bazie i w regułach, znika z ekranu:

- istniejące ćwiczenia zachowują swoją, więc nic się w nich nie przestawia
- ręczna zmiana celu liczy ją od nowa jako dwie trzecie celu, zaokrąglone, nie mniej niż 1: 12 → 8, 10 → 7, 15 → 10, 6 → 4, 5 → 3
- przyjęta propozycja (np. cel 12 → 14) rusza tylko cel, jak dziś

Co użytkownik zobaczy w swoim planie po zmianie: wyciskanie 4 × 10, większość ćwiczeń × 12, rozpiętki, face pull i unoszenie w C × 15, przysiad 4 × 30 (dziś 8-30).

Kroki:

1. `Models.kt`: `PlanItem.withRepGoal(n)` ustawia cel i dolną granicę jedną regułą; napis `repRange` zwraca sam cel i zmienia nazwę na `repGoal`.
2. `UnitEditor.kt`: jeden regulator z minusem, plusem i pokrętłem (1-50), przycisk „Ustaw cel powtórzeń" przy braku.
3. Podmiana napisów z sekcji 8.
4. `GymBro/docs/progresja.md`: cel i dolna granica, dwie trzecie oznaczone jako konwencja. `CLAUDE.md`, jeśli wspomina zakres przy edytorze.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| skasowanie dolnej granicy | progresja nie ma punktu startu po podwyżce, trzeba by przepisać SPEC-004 |
| przeliczenie jej we wszystkich planach | przysiad 8-30 dostałby start od 20 bez decyzji użytkownika |
| „cel minus 4" | przy celu 5 daje 1, czyli próg, który nic nie znaczy |
| cel równy środkowi zakresu | podwyżka przychodziłaby wcześniej niż dziś |

## 5. Kryteria akceptacji

- [ ] **K1.** Given ćwiczenie 4 × 8-12, when otwieram plan, edytor, trening albo gotowy plan, then widzę 4 × 12 i nigdzie nie widzę 8-12.
- [ ] **K2.** Given edytor, when zmieniam cel z 12 na 10 plusem, minusem albo pokrętłem, then zapisuje się cel 10 i dolna granica 7.
- [x] **K3.** Given istniejące ćwiczenie 12-15, when zmieniam w nim tylko serie albo ciężar, then dolna granica zostaje 12.
- [x] **K4.** Given plan 4 × 12 na 80 kg, when robię łącznie 48 powtórzeń, then podwyżka przychodzi jak dotąd; when 47, then nie.
- [x] **K5.** Given propozycja dłuższego zakresu, when patrzę na kartę, then widzę „12 → 14 powtórzeń"; when ją przyjmuję, then cel to 14, a dolna granica się nie zmienia.
- [x] **K6.** Given ćwiczenie bez celu, when dotykam „Ustaw cel powtórzeń", then dostaje cel 12.

## 6. Zmiany w bazie danych

NIE. Kolumny `reps_from` i `reps_to` zostają, istniejących wartości nie ruszamy.

## 7. Protokół zegarek ↔ telefon

NIE. `WatchApi` dalej wysyła `repsFrom` i `repsTo`; strona zegarka z nich nie korzysta. Nowej paczki i kodu QR nie trzeba.

## 8. Teksty użytkownika

TAK, tylko telefon:

| Gdzie | Dziś | Po zmianie |
|---|---|---|
| lista planu, gotowe plany, wybór jednostki | 4 × 8-12 | 4 × 12 |
| `LiveWorkout.kt` | POWTÓRZENIA · ZAKRES 8-12 | POWTÓRZENIA · CEL 12 |
| `ExerciseReview.kt` | zakres 8-12 | cel 12 powt. |
| `UnitEditor.kt` | Gdy dojdziesz do górnej granicy, aplikacja zaproponuje większy ciężar. | Gdy zrobisz tyle w każdej serii, aplikacja zaproponuje większy ciężar. Liczy się suma, jedna słabsza seria nie przeszkadza. |
| `UnitEditor.kt`, tryby progresji | „górna granica", „zakres" | „cel" |
| `UnitEditor.kt` | Ustaw zakres powtórzeń | Ustaw cel powtórzeń |
| `AdviceRow.kt`, tytuł karty | Szerszy zakres powtórzeń | Więcej powtórzeń |
| `AdviceRow.kt`, `ProgressionReview.describe` | zakres 8-12 na 8-14 | cel 12 na 14 powtórzeń |
| `ProgressionEngine.kt` | od dołu zakresu, 8 powtórzeń; Zakres wyczerpany; poniżej górnej granicy zakresu; Bez ustawionego zakresu | zacznij od 8 powtórzeń; Cel zrobiony; poniżej celu; Bez ustawionego celu |

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| GymBro | `data/Models.kt` | `withRepGoal`, `repGoal` |
| GymBro | `ui/UnitEditor.kt`, `ui/UnitDraft.kt` | jeden regulator |
| GymBro | `ui/AdviceRow.kt`, `ui/LiveWorkout.kt`, `ui/ExerciseReview.kt`, `ui/PlanLibraryScreen.kt` | napisy |
| GymBro | `gym/ProgressionEngine.kt`, `gym/ProgressionReview.kt` | tylko napisy |
| GymBro | `UnitDraftTest.kt`, `StoredAdviceTest.kt`, nowy `RepGoalTest.kt` | testy |
| GymBro | `docs/progresja.md`, `CLAUDE.md` | opis |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | `RepGoalTest`: `napis pokazuje sam cel`; na telefonie: Plan → B, edytor, gotowy plan, trwający trening |
| K2 | `RepGoalTest`: `zmiana celu ustawia dol na dwie trzecie`; na telefonie: edytor, minus i pokrętło, wyjście bez zapisu |
| K3 | `RepGoalTest`: `zmiana serii i ciezaru nie rusza dolu` |
| K4 | `ProgressionAdvisorTest`: istniejący `slaba ostatnia seria nie blokuje podbicia, gdy suma wystarcza`, bez zmian |
| K5 | `StoredAdviceTest`: `dluzszy zakres pokazuje sam cel`, `przyjecie rusza tylko cel` |
| K6 | `RepGoalTest`: `cel domyslny to dwanascie` |

## 11. Bramki jakościowe

- [x] `GymBro/tools/gr.sh :app:testDebugUnitTest`
- [x] `GymBro/tools/gr.sh :app:assembleDebug`

## 12. Ryzyka i decyzje otwarte

- Pytań otwartych brak. Potwierdzone przy akceptacji: cel to dzisiejsza górna granica, więc przysiad pokaże 4 × 30.
- Po podwyżce zegarek dalej zaproponuje mniej niż cel (np. 8 przy celu 12). Tak działa progresja: najpierw rosną powtórzenia, potem ciężar.
- Zmiana celu w tę i z powrotem (15 → 14 → 15) przelicza dolną granicę, z 12 na 10. Na ekranie tego nie widać.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-16 | /spec | utworzony; użytkownik potwierdził, że chodziło o powtórzenia, nie o serie |
| 2026-12-16 | /spec | zaakceptowany przez użytkownika, razem z tym, że cel to dzisiejsza górna granica (przysiad 4 × 30) |
| 2026-12-16 | /implement | start |
| 2026-12-16 | /implement | jeden regulator w edytorze, `repGoal` i `withRepGoal` w `Models.kt`, napisy z sekcji 8, dokumentacja. Skok ciężaru z powrotem celu pokazuje „80 kg × 14 → 90 kg × 12". W powodach kart liczba startu zostaje („nie dochodzisz do 8 w serii", „zacznij od 8 powtórzeń"), bo to konkretna wskazówka, nie zakres. Testy zakresu przepisane na cel. Pokaz zmian wysłany |
| 2026-12-16 | /runcheck | zielony. ✅ testy JVM 678, ✅ APK (`assembleDebug`). Schemat bazy i zegarek nie dotyczą. Ręcznie na telefonie zostają widoki z K1 i regulator z K2. Telefon niepodłączony |
| 2026-12-16 | /commit | przy przeglądzie diffu: zatwierdzenie pokrętła bez zmiany celu przeliczało dolną granicę (12-15 → 10-15); `withRepGoal` z tym samym celem nic nie robi, nowy test |
| 2026-12-16 | /runcheck | po poprawce zielony. ✅ testy JVM 679, ✅ APK (`assembleDebug`) |
| 2026-12-16 | /commit | reviewer: APPROVED; commit `bc9382a` |
| 2026-12-16 | /merge | `origin/master` bez obcych commitów, push na `origin/master`; status `done` |
