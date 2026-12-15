# SPEC-002: Zegarek - nieruchomy napis ciężaru i ślad po awarii

| Pole | Wartość |
|---|---|
| ID | SPEC-002 |
| Data | 2026-12-10 |
| Status | in-progress |
| Obszar | gymbro-watch, GymBro |
| Gałąź | master |

## 1. Problem

**A. Napis ciężaru jeździ.**
Obserwowane: w pigułce na ekranie serii napis „26.8 kg / hantel · 8 pow." przesuwa się w prawo i w lewo.
Oczekiwane: stoi, bez „/ hantel".
Przyczyna: pole `load` (200 px) ma `text_style.NONE`, który według dokumentacji Zepp przewija za długi tekst, a jednostka „kg / hantel" przychodzi z telefonu (`Equipment.weightUnitLabel`) i nie mieści się w polu.

**B. Aplikacja na zegarku zniknęła w trakcie treningu.**
Obserwowane: 2026-12-09, przysiad, 3. seria (zapisana o 20:09:07), około 67 minut od startu. Wszystkie 4 serie są w bazie. GymBro na telefonie nie padło (`exit-info` bez awarii, brak `awarie.txt`).
Oczekiwane: aplikacja działa do końca treningu, a jeśli zniknie, wiadomo dlaczego.

**Przyczyna B nie jest ustalona.** Odtworzenie tego treningu na prawdziwym `page/index.js` (zaślepki z `check.js`, godziny serii z bazy) nie dało wyjątku ani niczego, co rośnie. Podejrzani:

| Podejrzany | Za | Przeciw |
|---|---|---|
| łuk przerwy co ćwierć stopnia | 26,5 tys. zegarów i tyle samo zapisów do 3. serii przysiadu, ok. 85% całej pracy strony | działa tak od 24.11 |
| klawisz domowy wciśnięty nadgarstkiem pod sztangą | aplikacja oddaje go systemowi, a ten zamyka aplikację | niepotwierdzone |
| nasłuchy zostające w `shared/message.js` | zmierzone: 50 żądań bez odpowiedzi zostawia 50 nasłuchów, 50 nieudanych wysłań - 100 | w tym treningu łączność raczej była |

## 2. Cel

Napis ciężaru stoi w miejscu, a następne zniknięcie aplikacji z zegarka zostawia w `awarie.txt` na telefonie wpis, z którego widać, czy to awaria, czy wyjście klawiszem.

## 3. Zakres

**W zakresie:**

- samo „kg" w każdym miejscu na zegarku, które pokazuje jednostkę ciężaru
- nieruchomy napis ciężaru i powtórzeń na ekranie serii
- ślad po zniknięciu aplikacji w trakcie treningu, dosyłany do telefonu
- usunięcie zostających nasłuchów w `gymbro-watch/shared/message.js`
- rzadszy krok łuku przerwy: pół stopnia zamiast ćwierci

**Poza zakresem:**

- „kg / hantel" na telefonie - zostaje
- jednostka w protokole (`unit` w `WatchApi`) - bez zmian
- przewijana nazwa ćwiczenia - jeździ celowo, raz
- blokada klawisza domowego - to jedyne wyjście z aplikacji
- obietnica, że zniknięcie się nie powtórzy - przyczyna nieznana; po pierwszym wpisie osobny spec
- `shared/message-side.js` - ten sam błąd, ale działa na telefonie w Zepp i nie wysyła tą drogą żądań

## 4. Plan

Kroki:

1. `gymbro-watch/page/index.js`: jedna funkcja na jednostkę, ucina wszystko od „ / "; używają jej ekran serii, edycja, dziennik, poprawka i pytanie o skasowanie.
2. Pole `load`: styl `ELLIPSIS` zamiast `NONE`. Gdy zmierzony tekst nie mieści się w 200 px przy piśmie 21, idzie mniejsze pismo. Pomiar tylko przy zmianie tekstu.
3. `shared/message.js`: po odpowiedzi, po upływie czasu i po nieudanym wysłaniu znikają oba nasłuchy żądania (`response` i `error`).
4. `LUK_KROK_DEG` 0,25 → 0,5.
5. Ślad życia w zapisie sesji (klucz `session`), bez dodatkowych zapisów przy seriach (jest jeden po starcie, odłożony na ciszę - bez niego szybka druga awaria wyglądałaby na pierwszą): kiedy aplikacja wstała, kiedy ostatnio zapisała stan, czy przeszła przez `onDestroy`, ostatni klawisz. Klawisz domowy zapisuje się od razu, bo po nim może nie być `onDestroy`.
6. Start aplikacji z niedokończonym treningiem w pamięci zamienia poprzedni ślad na wpis: `awaria` (bez `onDestroy` i bez klawisza domowego) albo `wyjście` (z ostatnim klawiszem). Do tego czas pracy, widok, faza, numer ćwiczenia i długość kolejki.
7. Wyjątek złapany w zegarze, geście, klawiszu i przycisku nie przerywa treningu i też daje wpis (miejsce i treść).
8. Wpisy czekają pod osobnym kluczem (najwyżej 10), idą do telefonu przez `TRACE` poza kolejką treningu i znikają po potwierdzeniu.
9. `WatchApi`: `POST /trace` zapisuje wpis przez `CrashLog.line`.
10. Testy, potem APK na telefon, `zeus build`, kod QR do rozmowy.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| krótsza jednostka po stronie telefonu | zmienia też ekrany telefonu i skrót `/units`, a problem jest w szerokości pola na zegarku |
| samo `ELLIPSIS`, bez mniejszego pisma | ucinałoby powtórzenia, czyli najważniejszą część |
| ślad pokazany tylko na zegarku | przepisywanie z ekranu ręcznie; `awarie.txt` czyta się przez adb |
| ślad jako polecenie w kolejce treningu | stary telefon by go odrzucił i zegarek pokazałby „Telefon odrzucił: 1" |
| krok łuku cały stopień | odrzucony wcześniej - widać ucinanie |
| samo odciążenie łuku, bez śladu | zgadywanie; po następnym zniknięciu wiedzielibyśmy tyle samo |

## 5. Kryteria akceptacji

- [x] **K1.** Given ćwiczenie z jednostką „kg / hantel", when patrzę na ekran serii, edycję, dziennik, poprawkę i pytanie o skasowanie, then widzę samo „kg" („KG" w nagłówkach).
- [ ] **K2.** Given dowolny ciężar do 999.75 kg i powtórzenia do 99, when stoi ekran serii, then napis ciężaru się nie przewija i widać go w całości.
- [x] **K3.** Given żądanie bez odpowiedzi albo nieudane wysłanie, when minie jego czas, then nie zostaje po nim żaden nasłuch.
- [ ] **K4.** Given przerwa 180 s, when odlicza, then łuk robi najwyżej 720 kroków (dziś 1440), kończy na dwunastej i dalej milczy pod palcem.
- [x] **K5.** Given trwający trening, when aplikacja ginie bez `onDestroy` i startuje ponownie, then na telefon idzie jeden wpis `awaria` z czasem pracy, widokiem, fazą i ćwiczeniem.
- [ ] **K6.** Given trwający trening, when wychodzę klawiszem domowym i wracam, then wpis mówi `wyjście` i `klawisz domowy`, nie `awaria`.
- [x] **K7.** Given zakończony trening albo brak treningu, when aplikacja się zamyka i otwiera, then żaden wpis nie powstaje.
- [x] **K8.** Given telefon poza zasięgiem, when powstaje wpis, then czeka w zegarku, dojeżdża po powrocie łączności raz i nie zmienia licznika serii, kolejki ani napisu „Telefon odrzucił".
- [x] **K9.** Given wyjątek w zegarze, geście, klawiszu albo przycisku, when wystąpi, then trening działa dalej, a wpis niesie miejsce i treść błędu.
- [x] **K10.** Given trwający trening, when wstrzymuję, zapisuję serie i wracam po restarcie, then zachowanie jest takie jak przed zmianą, a liczba zapisów do pamięci na serię nie rośnie.

## 6. Zmiany w bazie danych

NIE. Wpis trafia do pliku `awarie.txt`.

## 7. Protokół zegarek ↔ telefon

TAK

- nowe: zadanie `TRACE` → `POST /trace`, pole `text` (do 500 znaków); odpowiedź `{"ok": true}`. Bez `cid` i `sid`, nie dotyka sesji. Nic się nie zmienia w istniejących endpointach
- nowy telefon, stara paczka na zegarku: zegarek nie woła `/trace`, reszta bez zmian
- stary telefon, nowa paczka: 404 - zegarek kasuje wpis i nie liczy go jako odmowy treningu
- kolejka offline: format bez zmian, polecenia zapisane starą wersją dojadą
- zapis sesji sprzed aktualizacji nie ma śladu życia - wtedy wpis nie powstaje
- `tools/check.js` i kopia `WatchApi` w `tools/fuzz.js` dostają `TRACE`

## 8. Teksty użytkownika

TAK, zegarek: „kg / hantel" → „kg" (ekran serii, edycja, dziennik, poprawka, pytanie o skasowanie). Nowych napisów nie ma, ślad widać tylko w pliku na telefonie.

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| gymbro-watch | `page/index.js` | `jednostkaKg`, `paintLoad`, krok łuku, ślad (`zauwazSlad`, `planujSlady`, klucz `gymbro-trace`), łapanie wyjątków (`pilnuj`, `zegar`) |
| gymbro-watch | `shared/message.js` | sprzątanie nasłuchów |
| gymbro-watch | `app-side/index.js` | `TRACE` → `/trace` |
| gymbro-watch | `tools/check.js`, `tools/fuzz.js` | scenariusze, `TRACE` w zaślepkach |
| GymBro | `net/WatchApi.kt` | `POST /trace` |
| - | `CLAUDE.md` | krok łuku, ślad po awarii i jak go czytać |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | `check.js`, nowa sekcja „Jednostka bez hantla": pięć ekranów z `unit: 'kg / hantel'` |
| K2 | `check.js`, ta sama sekcja („... i napis, ktory stoi"): styl pola i szerokość dla najdłuższego napisu; zegarek: Uginanie supinowane hantli, ekran serii |
| K3 | `check.js`, „Nasluchy po zadaniu": prawdziwy `shared/message.js` na zaślepce Bluetooth, po 50 żądań bez odpowiedzi i 50 nieudanych - zero nasłuchów |
| K4 | `check.js`: istniejące sprawdzenia łuku przepisane na pół stopnia i liczba kroków w całej przerwie; zegarek: ocena płynności okiem |
| K5 | `check.js`, „Slad po awarii": ubicie bez `onDestroy`; `fuzz.js` akcja `ubicie` |
| K6 | `check.js`, „Wyjscie klawiszem"; zegarek: start próbnego treningu, klawisz domowy, powrót, `adb exec-out run-as pl.gymbro cat files/awarie.txt` |
| K7 | `check.js`: restart po zakończeniu i na wyborze jednostki |
| K8 | `check.js`: głuchy telefon, potem powrót; osobno telefon bez `/trace`; `fuzz.js` |
| K9 | `check.js`: wyjątek podstawiony w każdej z czterech dróg |
| K10 | `check.js` (dotychczasowe scenariusze i licznik zapisów do pamięci), `fuzz.js` |

`/trace` na telefonie nie ma testu jednostkowego (`WatchApi` wymaga Androida) - sprawdza go krok ręczny z K6. Próbny trening: zakończyć i usunąć z historii, przed instalacją APK kopia bazy do `GymBro/kopie/`.

## 11. Bramki jakościowe

- [x] `cd gymbro-watch && node tools/check.js`
- [x] `cd gymbro-watch && node tools/fuzz.js`
- [x] `cd gymbro-watch && zeus build`, kod QR w rozmowie
- [x] `GymBro/tools/gr.sh :app:testDebugUnitTest`
- [x] `GymBro/tools/gr.sh :app:assembleDebug`

## 12. Ryzyka i decyzje otwarte

- **Rozstrzygnięte:** krok łuku pół stopnia - połowa pracy mniej, ruch o około 2 px (decyzja użytkownika, 2026-12-10).
- Przyczyna zniknięcia może leżeć poza tym specem. Wtedy zmiana daje tylko wpis, który ją wskaże.
- Nie wiadomo, czy system oddaje aplikacji klawisz domowy i czy woła `onDestroy` przy wyjściu - dokumentacja Zepp o tym milczy. Rozstrzyga krok ręczny z K6. Jeśli nie robi żadnej z tych rzeczy, wyjście klawiszem wygląda jak awaria i wpisu nie da się tak czytać - wtedy wracamy do tej sekcji.
- Nie wiadomo, czy niezłapany wyjątek zamyka aplikację na zegarku; łapanie w K9 jest na wypadek, gdyby tak było.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-10 | /spec | utworzony |
| 2026-12-10 | /spec | zaakceptowany; łuk przerwy co pół stopnia |
| 2026-12-10 | /implement | start |
| 2026-12-10 | /implement | kroki 1-9 i testy: `check.js` 778 sprawdzeń, `fuzz.js` 200 przebiegów bez błędu, testy JVM i APK; nowe scenariusze padają na starym kodzie |
| 2026-12-10 | /implement | krok 5 doprecyzowany: jeden zapis sesji po starcie |
| 2026-12-10 | /implement | kopia bazy, APK na telefonie (`/trace` odpowiada), paczka i kod QR; do zrobienia na zegarku: K2 i K4 okiem, K6 klawisz domowy |
| 2026-12-15 | /runcheck | `check.js` 778, `fuzz.js` 200 przebiegów bez błędu, testy JVM, APK i `zeus build` zielone |
| 2026-12-15 | /commit | reviewer: APPROVED, bez uwag blokujących; K2, K4 i K6 niesprawdzone na zegarku, nieodhaczone |
| 2026-12-15 | /commit | uwagi na później: zwykłe wyjścia mogą wypchnąć „awarię" z limitu 10 wpisów; po restarcie pilota ten sam wpis może dojść dwa razy |
| 2026-12-15 | /commit | GymBro: `ce95f81` |
| 2026-12-15 | /commit | gymbro-watch: `297b248` |
