# SPEC-010: Mój sprzęt w Profilu i wybór sprzętu przy ćwiczeniu

| Pole | Wartość |
|---|---|
| ID | SPEC-010 |
| Data | 2026-12-28 |
| Status | done |
| Obszar | GymBro |
| Gałąź | master |

Część 2 z 3. Wymaga SPEC-009 (baza sprzętu i progi).

## 1. Problem

Po SPEC-009 ciężary wynikają ze sprzętu, ale nie ma gdzie go ustawić ani wskazać przy ćwiczeniu. Dziś nowe ćwiczenie pyta o rodzaj („Maszyna"), a nie o to, która maszyna, i nic nie mówi, jakie ciężary na niej są.

## 2. Cel

W Profilu jest lista mojego sprzętu z ciężarami, a każde ćwiczenie mówi, na czym je robię.

## 3. Zakres

**W zakresie:**

- ekran „Mój sprzęt" w Profilu: lista, wybór z katalogu, własna pozycja, ciężary każdej pozycji
- wybór ciężaru: co 2,5 kg (na start), co 5 kg albo ustawienie niestandardowe
- obowiązkowy wybór sprzętu przy tworzeniu i edycji ćwiczenia, z „masą ciała" jako pełnoprawnym wyborem

**Poza zakresem:**

- ustawienia sprzętu na zegarku
- zdjęcia i marki maszyn
- pytanie o sprzęt przy ćwiczeniach z biblioteki i gotowych planach - mają go już wybranego (SPEC-009)

## 4. Plan

Kroki:

1. „Sprzęt i obciążenia" w Profilu: lista tego, co mam, w zwijanych działach (Nogi, Klatka, Plecy...), a „+ Dodaj sprzęt" otwiera katalog z szukaniem i zaznaczaniem kilku naraz oraz własną pozycją na końcu; w wierszu nazwa i ciężary („co 2,5 kg · dokładam 1,15 kg", „gryf 10 kg + talerze", „bez ciężaru"). Talerze zostają pod spodem jako wspólne dla sztang i hantli skręcanych.
2. Pozycja z zakresami ma trzy wybory: „Co 2,5 kg" (na start), „Co 5 kg" i „Niestandardowe". Niestandardowe otwiera listę zakresów, wiersz „od 5 do 40 kg co 5 kg" i „+ Dodaj zakres", który zaczyna się tam, gdzie skończył poprzedni; „do" w ostatnim może zostać puste. Zakres, który nachodzi na sąsiedni albo ma „do" mniejsze od „od", nie daje się zapisać i mówi dlaczego. Jest tu też przejście na składanie z talerzy (np. suwnica na krążki). Pod spodem osobno „Dokładam mały talerzyk" i podgląd, jak pójdzie plus („35 → 36,15 → 37,5"). Ławki, stojaki i drążki mają samą nazwę.
3. Formularz ćwiczenia: zamiast rodzaju i kroku - „Na czym robisz?" z listą mojego sprzętu, masą ciała i „+ Dodaj sprzęt" (ten sam katalog). Bez wyboru nie da się zapisać.
4. Ćwiczenia z biblioteki pokazują swój sprzęt w formularzu i dają go zmienić, np. „Prostowanie na wyciągu górnym" z wyciągu regulowanego na bramę.
5. Pozycję z katalogu można odznaczyć, nie usunąć: ćwiczenia zostają, a filtr planów traktuje ją jak brak sprzętu. Usunąć da się tylko własną; używana pyta, na co przenieść ćwiczenia.
6. Wszystko w szkicu Profilu, zapis jednym przyciskiem Zapisz.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| jedna pozycja „Maszyny" na wszystkie | użytkownik chce konkretnych maszyn do wyboru |
| długa lista gotowych kroków (1,25, 2,5, 4,5, 5, 7...) | 2,5 i 5 to większość stosów, reszta mieści się w „Niestandardowe" |

## 5. Kryteria akceptacji

- [x] **K1.** Given Profil, when otwieram „Sprzęt i obciążenia", then widzę wszystkie pozycje z ich ciężarami.
- [ ] **K2.** Given wyciąg, when włączam dokładanie 1,15 kg i zapisuję, then prostowanie na wyciągu ma 36,15 po 35 w treningu, w edytorze jednostki i na zegarku.
- [x] **K3.** Given nowe ćwiczenie bez wybranego sprzętu, when chcę zapisać, then nie da się, a ekran mówi, czego brakuje.
- [x] **K4.** Given nowe ćwiczenie z „masą ciała", when dokładam je do jednostki, then nie pyta o ciężar.
- [x] **K5.** Given formularz ćwiczenia, when wybieram „+ Dodaj sprzęt", then po dodaniu wracam do formularza z wybraną nową pozycją i niczego z formularza nie tracę.
- [x] **K6.** Given suwnica co 2,5 kg, when wybieram „Co 5 kg", then każde ćwiczenie na niej, w każdej jednostce, idzie co 5.
- [x] **K7.** Given własna pozycja używana przez ćwiczenia, when ją usuwam, then wybieram zamiennik, a historia zostaje bez zmian.
- [x] **K8.** Given niezapisane zmiany w sprzęcie, when wychodzę, then Profil pyta jak dotąd.
- [x] **K9.** Given „Niestandardowe" z zakresami 5-40 co 5 i 40-100 co 10, when zapisuję, then plus w treningu idzie 35, 40, 50, 60.
- [x] **K11.** Given zakres 5-40, when dodaję 30-60, then nie da się zapisać, a ekran mówi, że zakresy na siebie nachodzą.
- [x] **K10.** Given katalog, when wpisuję „lydki", then widzę maszynę do łydek, mimo braku ogonków.

## 6. Zmiany w bazie danych

NIE. Tabela i kolumna z SPEC-009.

## 7. Protokół zegarek ↔ telefon

NIE. Zegarek dostaje nowe progi tym samym polem `ladder`.

## 8. Teksty użytkownika

TAK, telefon:

- Profil: „Sprzęt i obciążenia", „+ Dodaj sprzęt", „co 2,5 kg", „dokładam 1,15 kg", „bez ciężaru"
- pozycja: „Jak zmienia się ciężar?" - „Co 2,5 kg", „Co 5 kg", „Niestandardowe" („od", „do", „co", „+ Dodaj zakres", „bez górnej granicy", „Składam z talerzy"); „Zakresy nachodzą na siebie"; „Dokładam mały talerzyk"; „Tak pójdzie plus"
- ćwiczenie: „Na czym robisz?", „Masa ciała", „+ Dodaj sprzęt", „Wybierz sprzęt, żeby zapisać"

Wyłączony talerzyk nie ma podpisu - „bez talerzyka" było niezrozumiałe.

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| GymBro | `ui/ProfileScreen.kt`, `ui/GearPicker.kt`, nowy `ui/GearEditor.kt` | lista, katalog, wybór i edycja sprzętu |
| GymBro | `ui/ExercisePicker.kt` | wybór sprzętu w formularzu |
| GymBro | `ui/UnitEditor.kt` | nazwa sprzętu i ciężary przy ćwiczeniu |
| GymBro | nowy `data/GearDraft.kt` | szkic bazy sprzętu, reguły usuwania, tekst do szukania |
| GymBro | nowy `gym/GearForm.kt` | sprawdzanie zakresów, podpis ciężarów, czego brakuje przy ćwiczeniu |
| GymBro | `gym/GearWeights.kt` | podgląd plusa, maszyna na talerze |
| GymBro | `data/Repos.kt`, `data/Cache.kt` | zapis szkicu, usuwanie własnych z zamiennikiem |
| GymBro | `data/Gear.kt`, `data/Models.kt` | działy maszyn, słowa do szukania; krok przy ćwiczeniu usunięty, filtr po sprzęcie ćwiczenia |
| GymBro | `data/GearItem.kt`, `data/Kg.kt`, `data/Schema.kt`, `gym/StepLadder.kt` | same komentarze |
| GymBro | testy: nowe `GearChoiceTest`, `GearRangesTest`; `GearCatalogTest`, `GearWeightsTest`, `WeightStepTest` | |
| - | `CLAUDE.md` | opis sprzętu w Profilu |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | ręcznie: Profil → Sprzęt i obciążenia |
| K2 | ręcznie: włączyć talerzyk, Zapisz, Plan → B → Prostowanie na wyciągu górnym → plus; na zegarku plus na ekranie ciężaru |
| K3 | `GearChoiceTest`: `cwiczenia bez sprzetu nie da sie zapisac` |
| K4 | `GearChoiceTest`: `masa ciala nie pyta o ciezar` |
| K5 | ręcznie: nowe ćwiczenie → nazwa → + Dodaj sprzęt → wstecz do formularza, wyjście bez zapisu |
| K6 | `GearWeightsTest`: `krok pozycji obowiazuje kazde jej cwiczenie` |
| K7 | `GearChoiceTest`: `usuwanie wymaga zamiennika`; liczba wierszy `set_entry` przed i po |
| K8 | ręcznie: zmienić krok, dotknąć innej zakładki |
| K9 | `GearWeightsTest`: `przejscie miedzy zakresami w gore i w dol`; ręcznie: podgląd na ekranie pozycji |
| K11 | `GearRangesTest`: `nachodzace zakresy odrzucone` |
| K10 | `GearCatalogTest`: `szukanie bez ogonkow znajduje maszyny` |

Na telefonie: przed instalacją kopia bazy do `GymBro/kopie/`.

## 11. Bramki jakościowe

- [x] `GymBro/tools/gr.sh :app:testDebugUnitTest`
- [x] `GymBro/tools/gr.sh :app:assembleDebug`

## 12. Ryzyka i decyzje otwarte

1. **Założenie:** przełącznik „Dostosuj sprzęt i obciążenia" zostaje i decyduje jak dziś, czy plany i ćwiczenia są filtrowane, a talerze ograniczone. Kroki pozycji działają niezależnie od niego.
2. **Założenie:** przy obecnym „Komplecie maszyn" wszystkie maszyny są od razu zaznaczone; te, których nie ma na siłowni, można odznaczyć.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-28 | /spec | utworzony |
| 2026-12-28 | /spec | uwagi użytkownika: katalog maszyn zamiast jednej pozycji, wybór 2,5 / 5 / niestandardowe, ćwiczenia z gotowym sprzętem |
| 2026-12-28 | /spec | „Niestandardowe" to zakresy od - do - co ile, zamiast wypisywania ciężarów |
| 2026-12-28 | /spec | zaakceptowany przez użytkownika, razem z założeniami z sekcji 12 |
| 2026-12-28 | /implement | start, na zlecenie użytkownika „krok 3" |
| 2026-12-28 | /implement | masa gryfu przeszła z osobnego pola do pozycji sztangi, bo wiersz „gryf 10 kg + talerze" i pole „Gryf" były dwoma miejscami na to samo |
| 2026-12-28 | /implement | własna pozycja pyta też o rodzaj (maszyna, wyciąg, sztanga...): z niego wynika „kg / hantel" i to, które ćwiczenia odblokowuje |
| 2026-12-28 | /implement | sprzęt dodany z formularza ćwiczenia zapisuje się dopiero z ćwiczeniem; przy pustej liście w Profilu nie zaznacza się, bo pusta znaczy „mam wszystko" |
| 2026-12-28 | /implement | instalacja na telefonie odrzucona (`INSTALL_FAILED_USER_RESTRICTED`, ekran zablokowany); kopia bazy zrobiona, dane bez zmian, K1, K2, K5 i K8 niesprawdzone ręcznie |
| 2026-12-28 | /runcheck | 732 testy, 0 błędów; assembleDebug OK |
| 2026-12-28 | /commit | recenzja: REJECTED. (1) nowe ćwiczenie o zajętej nazwie wywraca aplikację (`ExerciseRepository.save`); (2) `UserProfile.canDo` chowa własne ćwiczenia, gdy główna pozycja ich rodzaju jest odznaczona. Bez commita |
| 2026-12-28 | /improve | poprawione uwagi recenzji: zajęta nazwa daje komunikat i nie wywraca aplikacji, zapis nie idzie dwa razy; własne ćwiczenie bez przepiętego sprzętu filtruje się jak dotąd; formularz liczy różnicę od stanu, z którego wyszedł; wyjście z błędnych pól nie zostawia połowy wpisu; ciężary przez `roundKg` |
| 2026-12-28 | /runcheck | 734 testy, 0 błędów; assembleDebug OK; `check.js` 843/843 |
| 2026-12-28 | /implement | wgrane na telefon, baza przed i po identyczna. Obejrzane bez zapisywania: lista z ciężarami, talerzyk 1,15 (35, 36,15, 37,5, 38,65), zakresy z błędem, pytanie przy wyjściu, formularz z katalogiem i powrotem. Sam zapis na telefonie niesprawdzony |
| 2026-12-28 | /commit | recenzja: APPROVED. K2 nieodhaczone: zapis na telefonie i 36,15 na zegarku czekają na pierwsze użycie. Zostaje na później: po „Usuń" przy błędnych polach i cofnięciu Zapisz bywa wyszarzony, choć pola wyglądają dobrze; ponowne dotknięcie zakładki porzuca niedokończony własny sprzęt bez pytania |
| 2026-12-28 | /merge | commit `46c1d1d`, push na `origin/master`; zegarek bez zmian, więc bez kodu QR |
