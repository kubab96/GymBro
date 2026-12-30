# SPEC-014: Ręczny wybór ciężaru na zegarku

| Pole | Wartość |
|---|---|
| ID | SPEC-014 |
| Data | 2026-12-30 |
| Status | done |
| Obszar | gymbro-watch |
| Gałąź | master |

Po SPEC-013: dopiero wtedy telefon zapisuje ciężar tak, jak przyszedł.

## 1. Problem

Na zegarku ciężar zmienia się tylko plusem i minusem. Zmiana z 35 na 50 kg to wiele naciśnięć, a ciężaru, w który skok nie trafia, nie da się ustawić wcale.

## 2. Cel

Dotknięcie liczby na zegarku otwiera wybór dowolnego ciężaru.

## 3. Zakres

**W zakresie:**

- wybór ciężaru po dotknięciu liczby na ekranie „ciężar i powtórzenia"
- to samo w poprawce zapisanej serii
- minus nie schodzi do 0 kg, tak jak na telefonie (uwaga z recenzji SPEC-013)

**Poza zakresem:**

- powtórzenia: zostają na plusie i minusie
- wielkość kroku plusa i minusa: dalej skok z planu (SPEC-013)
- zmiana skoku i ciężaru w planie z zegarka
- obsługa koronką

## 4. Plan

Kroki:

1. Nowy ekran `VIEW_WEIGHT`, budowany przy pierwszym użyciu (`budujCiezar` w `BUDOWA`), z dwoma własnymi kółkami przewijanymi palcem: kilogramy 0-300 i końcówka co 0,05 kg. Większe liczby u góry, jak na telefonie. Dotknięcie sąsiedniej liczby przestawia o jedną, długi ruch przyspiesza kilogramy.
2. Otwiera się na bieżącym ciężarze. Zatwierdzenie (OK albo przycisk z boku) ustawia go i wraca do ekranu, z którego przyszło; gest w prawo wraca bez zmiany. 0 kg nie da się zatwierdzić.
3. Wybrany ciężar idzie tą samą drogą co po plusie: `editedFor` na ekranie serii, `fix.weight` w poprawce. Protokół i kolejka bez zmian.
4. Ćwiczenie bez ciężaru niczego nie otwiera. Pole dotyku liczby ma co najmniej 50 px i nie nachodzi na plus i minus.
5. `krokCiezaru` przy pustej drabince staje przed zerem.
6. `check.js`: scenariusze. `zeus build`, kod QR.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| Systemowy `WIDGET_PICKER` | opis nie mówi, kiedy wartość jest zatwierdzona, jak go zamknąć ani czy zabiera gesty |
| Klawiatura z cyframi | na telefonie była i okazała się gorsza od pokrętła |
| Przytrzymanie plusa | dalej tylko wielokrotności skoku |
| Jedna długa lista co 0,05 kg | sześć tysięcy pozycji |

## 5. Kryteria akceptacji

- [ ] **K1.** Given 35 kg na ekranie, when dotykam liczby i wybieram 36 i ,15, then na ekranie jest 36,15 i tak zapisuje się seria.
- [x] **K2.** Given wybrane 36,15 i skok 2,5, when daję plus, then jest 38,65.
- [x] **K3.** Given zapisana seria, when w poprawce wybieram ciężar i daję ZAPISZ, then zmienia się tylko ta seria, a nie ciężar następnej.
- [ ] **K4.** Given otwarty wybór, when wychodzę gestem w prawo, then ciężar zostaje.
- [x] **K5.** Given ćwiczenie bez ciężaru, when dotykam liczby, then nic się nie otwiera.
- [x] **K6.** Given brak łączności, when zapisuję serię z ręcznym ciężarem, then dojeżdża z nim po powrocie telefonu.
- [x] **K7.** Given start aplikacji w trakcie treningu, when pokazuje się ekran serii, then nie powstał żaden dodatkowy widget.
- [x] **K8.** Given 2,5 kg i skok 2,5, when daję minus, then zostaje 2,5.

## 6. Zmiany w bazie danych

NIE

## 7. Protokół zegarek ↔ telefon

NIE. `SET` i `EDIT` niosą ciężar jak dotąd. Ze starym telefonem (sprzed SPEC-013) ręczny ciężar zostałby dociągnięty do talerzy, dlatego SPEC-013 idzie pierwszy.

## 8. Teksty użytkownika

TAK, zegarek: tytuł „CIĘŻAR · KG" (ten sam co na edycji) i „OK". Mieści się. Podpowiedzi o dotknięciu liczby nie ma.

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| gymbro-watch | `page/index.js` | nowy ekran i dwa wejścia |
| gymbro-watch | `tools/check.js`, `tools/zrzuty.js` | scenariusze i zrzut |
| - | `CLAUDE.md` | ekrany zegarka |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | `check.js`: `reczny ciezar: 36,15 idzie do serii`; na zegarku |
| K2 | `check.js`: `plus po recznym ciezarze idzie o skok` |
| K3 | `check.js`: `reczny ciezar w poprawce nie rusza nastepnej serii` |
| K4 | `check.js`: `wyjscie gestem zostawia ciezar`; na zegarku |
| K5 | `check.js`: `cwiczenie bez ciezaru nie otwiera wyboru` |
| K6 | `check.js`: `reczny ciezar czeka w kolejce`; `fuzz.js` |
| K7 | `check.js`: istniejące liczenie widgetów przy starcie |
| K8 | `check.js`: `minus nie schodzi do zera kilogramow` |

## 11. Bramki jakościowe

- [x] `cd gymbro-watch && node tools/check.js`
- [x] `cd gymbro-watch && node tools/fuzz.js`
- [x] `zeus build` i kod QR w rozmowie

## 12. Ryzyka i decyzje otwarte

- Własne kółka opierają się na ruchu palca (`MOVE`), a widget nie zawsze go dostaje. Wtedy działa gest (o pięć) i dotknięcie sąsiedniej liczby.
- Ekran sprawdza się na nadgarstku po zeskanowaniu kodu QR; `check.js` nie powie, że napis się obcina.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-30 | /spec | utworzony na prośbę użytkownika: ręczne wybranie ciężaru, a nie tylko plus |
| 2026-12-30 | /spec | zaakceptowany („wdrażaj") |
| 2026-12-30 | /implement | własne kółka zamiast `WIDGET_PICKER`, zgodnie z sekcją 12: opis systemowego nie odpowiada na pytania, od których zależy, czy da się z niego wyjść |
| 2026-12-30 | /implement | kod gotowy: `check.js` 871, `fuzz.js` 200 przebiegów bez błędu, `zeus build` przechodzi. Commit i kod QR po SPEC-013 |
| 2026-12-30 | /runcheck | `check.js` 871 ✅, `fuzz.js` 200 przebiegów (ziarna 1 i 1001 po 100) ✅, `zeus build` ✅ |
| 2026-12-30 | /commit | reviewer: REJECTED. 1) gest po dotknięciu kółka liczył się podwójnie, a stary dotyk ruszał kółko po kilku sekundach; 2) blokada zera bez wpisu w specu i bez testu |
| 2026-12-30 | /improve | gest liczy od wartości, na której stanął palec, i tylko świeżo po dotknięciu; ciągnięcie z sąsiedniej liczby nie urywa się na jej brzegu; blokada zera dopisana do zakresu (K8) |
| 2026-12-30 | /runcheck | `check.js` 878 ✅, `fuzz.js` 200 przebiegów ✅, `zeus build` ✅; na kopii z przywróconymi usterkami pada 6 nowych sprawdzeń |
| 2026-12-30 | /commit | reviewer: APPROVED, kod QR w rozmowie. K1 i K4 czekają na sprawdzenie na nadgarstku; tam też, czy ciągnięcie z sąsiedniej liczby się nie urywa |
| 2026-12-30 | /commit | 70f82dd |
| 2026-12-30 | /merge | push na `origin/master` |
