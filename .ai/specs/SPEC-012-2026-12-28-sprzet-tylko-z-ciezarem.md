# SPEC-012: W „Mój sprzęt" tylko to, co ma ciężar, i dwie poprawki

| Pole | Wartość |
|---|---|
| ID | SPEC-012 |
| Data | 2026-12-28 |
| Status | done |
| Obszar | GymBro |
| Gałąź | master |

Poprawia ekrany z SPEC-010.

## 1. Problem

1. **Ławka płaska w Profilu.** „Sprzęt i obciążenia" to miejsce, w którym każda maszyna ma swoje ciężary, a stoją tam też ławki, stojaki, skrzynia, modlitewnik, drążek i poręcze. Nie mają czego ustawić: po dotknięciu jest tylko „Nie mam tego sprzętu".
2. **Szary Zapisz.** Własna maszyna z błędnie wpisanymi polami, „Usuń", ekran „Na co przenieść?", wstecz. **Obserwowane:** pola wyglądają dobrze, a Zapisz jest szary, dopóki czegoś się nie zmieni. **Oczekiwane:** Zapisz działa zgodnie z tym, co widać.
3. **Zgubiony wpis.** W trakcie wpisywania własnego sprzętu dotykam jeszcze raz zakładki Profil. **Obserwowane:** wpis przepada bez pytania. **Oczekiwane:** pytanie, jak przy strzałce wstecz.

## 2. Cel

„Mój sprzęt" pokazuje wyłącznie rzeczy, na których ustawia się ciężar, a niczego wpisanego nie da się zgubić przez przypadek.

## 3. Zakres

**W zakresie:**

- lista „Mój sprzęt" w Profilu bez pozycji, które nie mają ciężaru
- oba błędy z sekcji 1

**Poza zakresem:**

- katalog „+ Dodaj sprzęt": ławki, stojaki i drążek dalej się tam zaznacza
- filtr planów i ćwiczeń: dalej wie, że wyciskanie leżąc wymaga ławki i stojaków
- wybór „Na czym robisz?" przy ćwiczeniu: ławek tam nie ma już dziś
- zapisane zaznaczenia i ciężary

## 4. Plan

Kroki:

1. `GearDraft`: lista `withWeights` - posiadane pozycje z ciężarem oraz wszystkie własne (własną bez ciężaru trzeba móc gdzieś usunąć).
2. `ProfileScreen`, lista: rysuje `withWeights`. Gdy jest coś zaznaczone, ale nic z ciężarem, tekst z sekcji 8.
3. `ProfileScreen`, „Usuń" przy błędnych polach: przed ekranem zamiennika pozycja wraca do stanu sprzed wejścia, a znacznik błędu się zeruje.
4. `ProfileScreen`, ponowne dotknięcie zakładki przy niedokończonym wpisie (nowy sprzęt albo błędne pola): pytanie „Zmiany nie zostały zapisane". Odrzucenie prowadzi do głównego widoku Profilu, dotknięcie obok zostawia na miejscu.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| Usunąć ławki i stojaki z aplikacji | filtr proponowałby przysiad komuś, kto ma sztangę bez stojaków |
| Osobny dział „Bez ciężaru" w Profilu | dalej lista rzeczy, w których nie ma czego ustawić |

## 5. Kryteria akceptacji

- [x] **K1.** Given zaznaczone ławki, stojaki, skrzynia, modlitewnik, drążek i poręcze, when otwieram „Sprzęt i obciążenia", then nie ma ich na liście, a sztanga, hantle, wyciągi, maszyny i ławka rzymska są.
- [x] **K2.** Given te same zaznaczenia, when otwieram „+ Dodaj sprzęt", then ławki i drążek dalej są zaznaczone i da się je odznaczyć.
- [x] **K3.** Given sztanga i ławka bez stojaków, when włączony jest filtr sprzętu, then wyciskania leżąc dalej nie ma, a po zaznaczeniu stojaków jest.
- [x] **K4.** Given własna maszyna z błędnymi polami używana przez ćwiczenie, when dotykam „Usuń" i wracam, then pola mają wartości sprzed wejścia, a Zapisz nie jest zablokowany.
- [x] **K5.** Given niedokończony własny sprzęt, when dotykam jeszcze raz zakładki Profil, then jest pytanie, a dotknięcie obok niego zostawia mnie w formularzu z wpisanymi danymi.
- [x] **K6.** Given własna pozycja bez ciężaru (gumy), when otwieram listę, then ją widzę i mogę usunąć.

## 6. Zmiany w bazie danych

NIE

## 7. Protokół zegarek ↔ telefon

NIE

## 8. Teksty użytkownika

TAK, telefon, `ui/ProfileScreen.kt`:

- gdy nic z zaznaczonych rzeczy nie ma ciężaru: „Nic z ciężarem. Sztangę, hantle albo maszynę dodasz przyciskiem wyżej."

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| GymBro | `data/GearDraft.kt` | lista pozycji z ciężarem |
| GymBro | `ui/ProfileScreen.kt` | lista i oba błędy |
| GymBro | `GearChoiceTest` | testy listy i filtra |
| - | `CLAUDE.md` | zdanie o tym, co stoi na liście |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | `GearChoiceTest`: `na liscie sprzetu stoi tylko to, co ma ciezar`; na telefonie Profil → Sprzęt i obciążenia |
| K2 | na telefonie: „+ Dodaj sprzęt", dział „Ławki i stojaki" |
| K3 | `GearChoiceTest`: `lawka i stojaki dalej decyduja o cwiczeniach` |
| K4 | na telefonie: własna maszyna wymaga zapisu, więc tylko prześledzenie w kodzie, bez zapisywania próbnych danych |
| K5 | na telefonie: + Dodaj sprzęt → Własny sprzęt → wpisz nazwę → dotknij Profil; zakończ bez zapisu |
| K6 | `GearChoiceTest`: `wlasna pozycja bez ciezaru zostaje na liscie` |

## 11. Bramki jakościowe

- [x] `GymBro/tools/gr.sh :app:testDebugUnitTest`
- [x] `GymBro/tools/gr.sh :app:assembleDebug`

## 12. Ryzyka i decyzje otwarte

- Do akceptacji: ławki, stojaki i drążek znikają z Profilu, ale zostają w „+ Dodaj sprzęt". Bez nich filtr nie wiedziałby, które plany da się zrobić.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-28 | /spec | utworzony, na prośbę użytkownika po SPEC-010 |
| 2026-12-28 | /spec | zaakceptowany przez użytkownika („Tak, wdrażaj") |
| 2026-12-28 | /implement | start |
| 2026-12-28 | /runcheck | 737 testów, 0 błędów; assembleDebug OK |
| 2026-12-28 | /commit | recenzja: APPROVED. Telefon odłączony: niewgrane, K1, K2 i K5 czekają na sprawdzenie na ekranie; K4 prześledzone w kodzie |
| 2026-12-28 | /merge | commit `7963ec1`, push na `origin/master` |
| 2026-12-28 | /implement | wgrane na telefon, baza przed i po identyczna. K1, K2 i K5 sprawdzone na ekranie, bez zapisywania |
