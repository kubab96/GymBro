# SPEC-005: Zegarek - ponowne powitanie z Zepp i wysyłka po powrocie łączności

| Pole | Wartość |
|---|---|
| ID | SPEC-005 |
| Data | 2026-12-16 |
| Status | done |
| Obszar | gymbro-watch |
| Gałąź | master |

## 1. Problem

**Obserwowane:** 2026-12-16 po treningu (18:58-19:57, 20 serii) zegarek stał na 26 czekających poleceniach. Bluetooth był włączony, Zepp działał, pilot odpowiadał na próbne żądanie, a między 20:36 a 20:40 z zegarka nie przyszło ani jedno połączenie. Pomogło dopiero zamknięcie i otwarcie GymBro na zegarku - wtedy wszystko doszło.

**Oczekiwane:** zaległość schodzi sama, gdy tylko telefon znów odpowiada, bez ruszania aplikacji na zegarku.

**Przyczyna w kodzie:**

- `MessageBuilder.connect()` w `shared/message.js` wita się z Zepp (`sendShake`) raz, przy starcie aplikacji. Bez odpowiedzi `waitingShakePromise` nie spełnia się nigdy, a każde żądanie czeka właśnie na nie. Symulacja na prawdziwym `message.js`: start bez Bluetooth, powrót, 5 żądań - zero ramek wysłanych; po ponownym powitaniu 5 odpowiedzi na 5.
- Żądanie czekające na powitanie nie wygasa: budzik 8 s ma tylko `ask()` w `page/index.js`. Po spóźnionym powitaniu wszystkie stare próby lecą naraz.
- Poza treningiem ponawianie rozciąga się do 2 min (`DRAIN_MAX_MS`), a powrotu Bluetooth nikt nie zauważa.

**Prawdopodobny przebieg 16.12** (wniosek, nie pomiar): czyszczenie pamięci ubiło Zepp o 18:53:53, a autostart ma zablokowany, więc o 18:58 powitanie nie miało odbiorcy. Bluetooth był wyłączony dopiero od 20:23 do 20:36.

## 2. Cel

Zegarek, który wstał bez łączności, łączy się sam, gdy ona wróci, i od razu oddaje zaległość.

## 3. Zakres

**W zakresie:**

- ponawianie powitania, dopóki Zepp nie odpowie
- nowe powitanie po żądaniu bez odpowiedzi (Zepp mógł zostać ubity i wstać od nowa)
- żądanie, które nie doczekało się powitania, wygasa i nie leci później
- wysyłka kolejki zaraz po powrocie Bluetooth, bez czekania na umówioną próbę
- ponawianie najwyżej co 15 s przy niepustej kolejce także poza treningiem (dziś 2 min)

**Poza zakresem:**

- autostart Zepp na telefonie - ustawienie systemu, robi je użytkownik
- `shared/message-side.js`, `app-side/index.js` i GymBro na telefonie
- format kolejki, wielkość paczki (15) i zasady odmowy
- napisy o stanie wysyłki

## 4. Plan

Kroki:

1. `shared/message.js`: nieudane `sendShake` w `connect()` nie wyrzuca wyjątku z `onCreate`.
2. `request()`: gdy powitania jeszcze nie było, wysyła je ponownie - jedno na żądanie. Tempo wyznacza więc istniejące ponawianie kolejki, bez nowego zegara.
3. `request()`: limit czasu obejmuje też czekanie na powitanie; po nim żądanie jest odrzucone i już nie wychodzi. `ask()` podaje swoje 8 s (`REQUEST_TIMEOUT_MS`), dziś biblioteka ma własne 60 s.
4. Po żądaniu bez odpowiedzi w limicie następne wita się od nowa. Stary port zostaje: po nim poznaje się odpowiedź na żądanie w drodze, a gdy Zepp nie odpowie na drugie powitanie w 1,5 s, próba idzie starym portem.
5. `page/index.js`: zegar sekundowy przy niepustej kolejce czyta `connectStatus()` z `@zos/ble` (tylko odczyt). Przejście z „brak" na „jest" zeruje `drainWait` i woła `wyslijZaraz()`.
6. `page/index.js`: jeden sufit ponawiania 15 s, w treningu i poza nim; `DRAIN_MAX_MS` (2 min) znika.
7. `tools/check.js`: zaślepka Bluetooth dostaje tryb „Zepp nie odpowiada na powitanie", zmianę portu po restarcie i `connectStatus`. Potem `zeus build` i kod QR.

Rozważane alternatywy:

| Alternatywa | Powód odrzucenia |
|---|---|
| osobny zegar ponawiający powitanie | drugi rytm obok kolejki; budzi Bluetooth także wtedy, gdy nie ma czego wysłać |
| `addListener` z `@zos/ble` zamiast odczytu co sekundę | `removeListener` nie przyjmuje według dokumentacji, co odpiąć; zegar sekundowy i tak chodzi |
| zakładanie `MessageBuilder` od nowa po błędzie | strona trzyma odnośnik z chwili startu, a żądania w drodze gubiłyby nasłuchy |
| napis „otwórz aplikację ponownie" | zrzuca na użytkownika to, co zegarek umie sam |

## 5. Kryteria akceptacji

- [x] **K1.** Given aplikacja na zegarku wstała przy wyłączonym Bluetooth i ma zaległą kolejkę, when Bluetooth wraca, then kolejka dojeżdża bez restartu aplikacji.
- [x] **K2.** Given aplikacja wstała przy włączonym Bluetooth, ale Zepp nie odpowiedział na powitanie, when Zepp wstaje, then kolejka dojeżdża przy najbliższej próbie - najpóźniej po ok. 25 s (8 s próby w toku i 15 s odstępu).
- [x] **K3.** Given działające połączenie, when Zepp pada i wstaje z innym portem, then po żądaniu bez odpowiedzi następne próby przechodzą.
- [x] **K4.** Given 10 prób bez powitania, when powitanie w końcu dochodzi, then w eter idzie tylko bieżąca próba, a po starych nie zostaje żaden nasłuch.
- [x] **K5.** Given kolejka z odstępem ponawiania 15 s, when Bluetooth wraca, then wysyłka rusza najwyżej po 2 s.
- [x] **K6.** Given 26 zaległych poleceń, when łączność wraca, then telefon ma każdą serię dokładnie raz, a kolejka jest pusta.
- [x] **K7.** Given działająca łączność, when trwa zwykły trening, then powitanie idzie raz, a liczba żądań, zapisów do widgetów i zapisów do pamięci na serię nie rośnie.
- [x] **K8.** Given niepusta kolejka po zakończonym treningu, when telefon milczy, then odstęp ponawiania rośnie najwyżej do 15 s, a przy pustej kolejce zegarek nie ponawia nic.

## 6. Zmiany w bazie danych

NIE

## 7. Protokół zegarek ↔ telefon

TAK, ale tylko warstwa transportu między zegarkiem a Zepp. Endpointy i pola `WatchApi` bez zmian.

- zgodność: nowa paczka działa z obecnym GymBro na telefonie i odwrotnie
- kolejka offline: format bez zmian, polecenia zapisane starą wersją dojadą. Mimo to **nową paczkę wgrywać przy pustej kolejce** - nie sprawdziliśmy, czy instalacja z QR zachowuje pamięć aplikacji
- polecenie wykonane, którego odpowiedź zginęła, chronią jak dotąd `cid` i `doneAt`
- `tools/fuzz.js`: kopia `WatchApi` bez zmian

## 8. Teksty użytkownika

NIE

## 9. Pliki dotknięte

| Projekt | Plik | Zmiana |
|---|---|---|
| gymbro-watch | `shared/message.js` | ponawianie powitania, limit czasu obejmujący powitanie, nowe powitanie po ciszy |
| gymbro-watch | `page/index.js` | limit podawany z `ask()`, powrót Bluetooth w zegarze sekundowym, sufit ponawiania 15 s |
| gymbro-watch | `tools/check.js` | zaślepka Bluetooth i scenariusze |
| - | `CLAUDE.md` | akapit w „Trening bez łączności" |

## 10. Jak sprawdzić

| Kryterium | Test albo kroki ręczne |
|---|---|
| K1 | `check.js`, nowa sekcja „Powitanie po starcie bez Bluetooth"; zegarek: kroki niżej |
| K2 | `check.js`, ta sama sekcja, tryb „Zepp milczy" |
| K3 | `check.js`, „Zepp wstaje z innym portem" |
| K4 | `check.js`, „Stare proby nie leca po powitaniu": licznik ramek i `nasluchy()` |
| K5 | `check.js`, „Powrot Bluetooth nie czeka na odstep": `connectStatus` z false na true przy `drainWait` 15000 |
| K6 | `check.js`, „Zaleglosc po powrocie": 26 poleceń, porównanie z telefonem; `fuzz.js` |
| K7 | `check.js`: dotychczasowe liczniki żądań i zapisów, do tego licznik powitań |
| K8 | `check.js`, „Milczacy telefon pyta sie coraz rzadziej": sprawdzenie „bez treningu ponawianie dalej do 2 min" przepisane na 15 s |

Nowe scenariusze K1-K5 mają padać na kodzie sprzed zmiany.

Ręcznie na zegarku (K1): kopia bazy do `GymBro/kopie/`, pusta kolejka, nowa paczka z QR. Wyłączyć Bluetooth w telefonie, otworzyć GymBro na zegarku, zacząć próbny trening, zapisać 2 serie, włączyć Bluetooth. Bez dotykania zegarka serie mają pojawić się na telefonie. Próbny trening zakończyć i usunąć z historii.

Ręcznie (K2): to samo, ale zamiast wyłączać Bluetooth zatrzymać Zepp w ustawieniach telefonu, a potem go otworzyć.

## 11. Bramki jakościowe

- [x] `cd gymbro-watch && node tools/check.js`
- [x] `cd gymbro-watch && node tools/fuzz.js`
- [x] `cd gymbro-watch && zeus build`, kod QR w rozmowie

## 12. Ryzyka i decyzje otwarte

- **Rozstrzygnięte:** poza treningiem ponawianie też najwyżej co 15 s (decyzja użytkownika, 2026-12-16). Ponowne otwarcie samego Zepp nie daje zegarkowi żadnego sygnału, więc przy 2 min zaległość stała dalej. Koszt: częstsze próby, gdy aplikacja jest otwarta, a telefon milczy.
- Nie wiadomo, czy Zepp po restarcie zmienia port i jak odpowiada na drugie powitanie. Krok 4 działa w obu przypadkach, ale na sprzęcie rozstrzyga dopiero krok ręczny K2.
- `connectStatus()` mówi o połączeniu Bluetooth, nie o tym, czy Zepp działa. Jeśli na zegarku okaże się zawodny, zostaje zwykłe ponawianie - wolniejsze, ale skuteczne.

## 13. Dziennik

| Data | Krok | Notatka |
|---|---|---|
| 2026-12-16 | /spec | utworzony |
| 2026-12-16 | /spec | zaakceptowany; ponawianie co 15 s także poza treningiem (K8) |
| 2026-12-16 | /implement | start |
| 2026-12-16 | /implement | krok 4 zmieniony: port nie jest zerowany - odpowiedź w drodze przepadłaby, a milczenie Zepp na drugie powitanie zrywałoby działające połączenie |
| 2026-12-16 | /implement | kroki 1-7: `check.js` 819 sprawdzeń, `fuzz.js` 200 przebiegów bez błędu; na starym `message.js` pada 14 nowych sprawdzeń. K1 i K2 na zegarku do zrobienia |
| 2026-12-16 | /implement | zmiana zaakceptowana przez użytkownika z obrazka; K1 i K2 na zegarku nadal do sprawdzenia |
| 2026-12-16 | /runcheck | `check.js` 819, `fuzz.js` 200 przebiegów bez błędu, testy JVM zielone (bez zmian w kodzie telefonu), `zeus build` z /implement aktualny |
| 2026-12-16 | /runcheck | K1 i K2 sprawdzone na zegarku przez użytkownika, obie próby przeszły |
| 2026-12-16 | /commit | reviewer: APPROVED, bez uwag blokujących |
| 2026-12-16 | /commit | gymbro-watch: `9e38885` |
| 2026-12-16 | /merge | `origin/master` bez obcych commitów, rebase zbędny; push na `origin/master` za zgodą użytkownika; status `done` |
