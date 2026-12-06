# Licznik serii na partię

Status: wdrożona · Dotyczy: telefon · Ostatnia zmiana: 2026-12-06

## Po co

Z rozmów z Arkadiuszem Czerwem (kanał Pawła Albrechta i odcinek
3LvK1ioFKKw, przyjęte 2026-12-06 jako punkt 2): o tym, czy partia rośnie,
decyduje w pierwszym przybliżeniu liczba serii w tygodniu, a punktem
odniesienia jest około 10 serii na partię.

Dziś aplikacja liczy to **po fakcie** - Progres pokazuje serie z ostatnich
7 dni. Nie mówi nic **przy układaniu planu**, a to tam zapada decyzja.
Przykład: z jednostki A wylatuje wiosłowanie, bo maszyna była zajęta trzy
razy z rzędu - i nikt nie zauważa, że plecy spadły w planie z 12 do 6 serii
tygodniowo. Wychodzi to po miesiącu w Progresie albo wcale.

## Co już jest

Funkcja sprzed procesu specyfikacji - te wymagania opisują stan z
2026-12-06, nie zmianę.

**W1.** Gdy otwieram Trening → Progres, widzę „Partie w ostatnich 7 dniach":
sylwetkę zabarwioną według liczby serii roboczych (pełny kolor przy 20)
i pod nią wiersz na każdą partię, która dostała choć jedną serię - liczba,
różnica do poprzednich 7 dni, pasek i jednozdaniowy opis („poniżej progu,
od którego zwykle widać wzrost", „w typowym zakresie produktywnym"...).

**W2.** Serie rozgrzewkowe nie liczą się do partii.

**W3.** Każde ćwiczenie liczy się w całości do jednej partii - swojej.
Wyciskanie na ławce to same serie na klatkę, bez tricepsa.

**W4.** Własne ćwiczenie zapisane bez partii dostaje partię „inne". Liczy
się w Progresie jako osobny wiersz, nie świeci na sylwetce.

**W5.** Gdy w ostatnich 7 dniach nie ma żadnej serii, zamiast wierszy jest
napis „Brak serii w ostatnich 7 dniach. Po treningu policzą się tu same."

## Zmiana

**W6.** Gdy edytuję jednostkę aktywnego planu, pod listą ćwiczeń widzę
serie tygodniowo na partię **dla całego planu**, policzone z tego, co jest
w szkicu, nie z tego, co już zapisane. Zmiana liczby serii, dodanie albo
usunięcie ćwiczenia przelicza to od razu.

**W7.** Gdy zmiana w szkicu sprowadza partię poniżej punktu odniesienia,
a przed zmianą była na nim albo wyżej, ta partia jest wyróżniona
i opisana zdaniem w rodzaju „plecy: 12 → 6 serii w tygodniu, poniżej
około 10". To informacja, nie blokada - Zapisz działa jak zawsze.

**W8.** Gdy zmiana w szkicu wyprowadza partię powyżej górnej granicy
(20 serii), wyróżnienie i opis działają tak samo jak w W7.

**W9.** Partia, której zmiana nie dotknęła, nie dostaje ostrzeżenia, nawet
jeśli leży poza zakresem. Ostrzeżenie mówi o skutku tej zmiany - plan,
który od zawsze ma 4 serie na łydki, nie krzyczy przy każdej edycji.

**W10.** Ten sam punkt odniesienia i ta sama górna granica obowiązują
w Progresie i przy edycji planu. Dwie różne liczby „ile to dość" w dwóch
miejscach aplikacji to błąd.

**W14.** Gdy licznik planu liczy serie tygodniowo, każda jednostka wchodzi
tyle razy, ile wypada jej w tygodniu: średnia liczba treningów siłowych
tygodniowo z ostatnich 4 tygodni podzielona przez liczbę jednostek planu.
Przy 3 treningach w tygodniu i planie A/B każda jednostka liczy się 1,5 raza.
Wynik na partię zaokrąglony do całej serii. Gdy pierwszy trening w tym
oknie był później niż 4 tygodnie temu, średnia liczy się od niego, nie
mniej niż za tydzień: 3 treningi w ostatnim tygodniu to 3 w tygodniu,
nie 0,75.

**W15.** Pod licznikiem planu stoi, z ilu treningów w tygodniu jest
liczony („liczone na 3 treningi w tygodniu, średnia z 4 tygodni"), żeby
było widać, skąd biorą się liczby.

**W16.** W Progresie opis „poniżej progu, od którego zwykle widać wzrost"
dostaje partia z 1-9 seriami (dziś 1-5), „w typowym zakresie
produktywnym" - z 10-20. Powyżej 20 opisy zostają jak dziś. Pełny kolor
sylwetki dalej przy 20.

**W18.** Gdy otwieram plan (ekran z listą jego jednostek), widzę serie
tygodniowo na partię dla całego planu - liczone tak samo jak w edytorze
(W14, W17), z tym samym napisem o liczbie treningów (W15) i z tymi samymi
opisami co w Progresie (W16). Bez ostrzeżeń: nic się tu nie zmienia, więc
nie ma skutku zmiany, o którym mówić (W9).

## Bez danych

**W11.** Gdy edytuję jednostkę planu, który nie jest aktywny, licznik
planu jest liczony dla tego planu, nie aktywnego.

**W12.** Ćwiczenia z partią „inne" nie wchodzą do licznika planu i nigdy
nie dają ostrzeżenia - nie wiemy, co trenują.

**W13.** Gdy plan ma jedną jednostkę z jednym ćwiczeniem, licznik pokazuje
jedną partię i nie wymyśla reszty jako zer z ostrzeżeniami. Partie, których
plan nie ma wcale, nie pojawiają się.

**W17.** Gdy w ostatnich 4 tygodniach nie ma żadnego treningu siłowego
(nowy użytkownik, powrót po przerwie), każda jednostka liczy się raz
w tygodniu, a napis z W15 mówi „liczone po jednym razie na jednostkę -
brak treningów z ostatnich 4 tygodni".

## Zegarek

Brak - celowo. Licznik dotyczy układania planu, a planu na zegarku się nie
układa. Zegarek nic nie liczy i nie ma miejsca na listę partii.

## Czego nie robimy

- **Nie blokujemy zapisu** i nie pytamy „na pewno?" - aplikacja opisuje,
  nie ocenia (tak jak dziś opisy w Progresie). Decyzja należy do
  użytkownika.
- **Nie poprawiamy planu sami** - żadnego „dodaj 2 serie wiosłowania".
  Propozycje zmian w planie przychodzą po treningu, z wyników, i tak
  zostaje.
- **Nie liczymy w trakcie treningu** ani na ekranie podsumowania.
- **Nie zgadujemy partii** własnego ćwiczenia z jego nazwy.
- **Nie liczymy partii pomocniczych.** Wyciskanie to klatka, nie klatka
  plus pół tricepsa (W3 zostaje). Przypisanie partii pomocniczych do
  kilkuset ćwiczeń z biblioteki i do własnych kosztuje więcej, niż daje
  licznik, który ma tylko łapać wyraźne spadki.
- **Nie ruszamy propozycji po treningu.** Hamulec 20 serii tygodniowo przy
  propozycji „dodaj serię" (`docs/progresja.md`, krok 5) to osobna
  specyfikacja - zmienia doradcę, nie edytor planu.
- **Nie dokładamy pola „treningów w tygodniu"** przy planie - częstotliwość
  wynika z historii (W14).
- **Nie rozbijamy „nóg"** na przód i tył uda. 10 serii na „nogi" znaczy
  mniej niż 10 na klatkę i licznik tego nie widzi. Rozbicie dotyka
  biblioteki ćwiczeń, sylwetki i historii - jeśli kiedyś, to osobną
  specyfikacją.

## Liczby

| Liczba | Źródło |
|---|---|
| 10 serii tygodniowo na partię, punkt odniesienia | praktyka trenera (A. Czerw), nie wynik badania - do dopisania w `docs/progresja.md` |
| 20 serii tygodniowo, górna granica | Baz-Valle 2022 (12-20 zalecane), `docs/progresja.md`, krok 5 |
| 4 tygodnie historii do częstotliwości | konwencja - to samo okno co zastój w kroku 6 `docs/progresja.md`; do zmiany bez badań |

## Jak sprawdzimy

Testy jednostkowe przeszły 2026-12-06 (637 w całym projekcie, zero błędów).
Telefon sprawdzony 2026-12-06 na planie FBW (A/B/C), z prawdziwą historią. Edycja zakończona przez „Nie zapisuj" - plan bez zmian.

| Wymaganie | Sprawdzenie |
|---|---|
| W1, W4, W5 | telefon: Progres z sylwetką, różnicami do poprzedniego tygodnia i opisami jak przed zmianą; W5 (pusty tydzień) - kod bez zmian, na telefonie niewidziany |
| W2 | zapytanie `workingSetsByMuscle` bez zmian (`is_warmup = 0`) |
| W3 | `PlanVolumeTest`: `wyciskanie liczy sie tylko do klatki` |
| W6 | `UnitDraftTest`: `dodane cwiczenie niesie swoja partie`; telefon: C - wyciągi, ściąganie drążka 4 → 1 seria przelicza kartę od razu |
| W7 | `PlanVolumeTest`: `zejscie z dwunastu na szesc ostrzega`, `usuniecie jedynego cwiczenia na partie ostrzega jak zejscie do zera`; telefon: „plecy: 10 → 8 serii w tygodniu, poniżej około 10", wiersz pleców wyróżniony |
| W8 | `PlanVolumeTest`: `przejscie powyzej dwudziestu ostrzega` (na telefonie niesprawdzane - wymagałoby ponad 20 serii jednej partii) |
| W9 | `PlanVolumeTest`: `partia od zawsze ponizej progu nie ostrzega`, `zmiana w zakresie nie ostrzega`; telefon: nogi 9 i barki 8 bez ostrzeżenia przy tej samej zmianie |
| W10, W16 | `VolumeLandmarksTest`: `dziewiec serii jest ponizej progu, dziesiec w zakresie`, `dwadziescia w zakresie, dwadziescia jeden juz nie`; `PlanVolume` nie ma własnych progów |
| W11 | kod: edytor bierze jednostki z planu tej jednostki (`loadPlanVolume(plan.programId)`) |
| W12 | `PlanVolumeTest`: `inne i pusta partia nie wchodza do licznika` |
| W13 | `PlanVolumeTest`: `plan z jednym cwiczeniem ma jedna partie` |
| W14 | `PlanVolumeTest`: `trzy treningi w tygodniu i dwie jednostki to poltora raza kazda`, `trzy treningi w ostatnim tygodniu to trzy w tygodniu, nie trzy czwarte`, `pierwszy trening trzy dni temu liczy sie jak za pelny tydzien`, `zaokraglenie po zsumowaniu, nie przy kazdej jednostce` |
| W15 | telefon: „Liczone na 2,5 treningu w tygodniu - średnia z ostatnich 4 tygodni." |
| W17 | `PlanVolumeTest`: `bez treningow z czterech tygodni kazda jednostka raz` |
| W18 | kod: lista jednostek i edytor wołają te same `loadPlanVolume` i `PlanVolume.weeklySets`; telefon: karta pod jednostkami FBW, te same liczby co w edytorze |

## Otwarte pytania

Brak.

## Decyzje

- 2026-12-06: zakres przyjęty w rozmowie o filmach Czerwa - licznik
  tygodniowy na partię, informacyjny, z ostrzeżeniem przy zmianie planu,
  około 10 serii jako odniesienie, własne ćwiczenia z opcjonalną partią.
- 2026-12-06: ostrzeżenie dotyczy skutku zmiany (W9), nie stanu planu -
  inaczej plan z celowo małą objętością na jedną partię ostrzegałby przy
  każdej edycji i ostrzeżenia przestałyby być czytane.
- 2026-12-06: częstotliwość jednostek z historii, 4 tygodnie, bez historii
  raz w tygodniu (W14, W17). Odrzucone: zawsze raz w tygodniu (zaniża FBW
  o połowę) i pole przy planie (migracja i jeszcze jedno ustawienie).
- 2026-12-06: punkt odniesienia 10 serii, wspólny dla Progresu i planu
  (W16). Dotychczasowe minimum 6 znika - nie miało opisanego źródła.
- 2026-12-06: ćwiczenie liczy się w całości do swojej partii (W3 zostaje),
  bez partii pomocniczych.
- 2026-12-06: hamulec 20 serii w propozycjach po treningu - osobna
  specyfikacja.
- 2026-12-06: „nogi" zostają jedną partią; ewentualne rozbicie osobną
  specyfikacją.
- 2026-12-06: licznik stoi w edytorze jednostki (z ostrzeżeniami) i na
  ekranie planu (bez ostrzeżeń, W18).
- 2026-12-06: specyfikacja przyjęta.
- 2026-12-06 (przy planie): W14 liczy średnią od pierwszego treningu
  w oknie, gdy był później niż 4 tygodnie temu, najmniej za tydzień.
  Dzielenie zawsze przez 4 zaniżało licznik czterokrotnie przez pierwszy
  miesiąc i po każdej przerwie.
- 2026-12-06: plan przyjęty, status `w realizacji`.
- 2026-12-06 (wdrożenie): partia jako klucz licznika bez spacji na brzegach
  i małymi literami - „Plecy" z własnego ćwiczenia i „plecy" z biblioteki to
  jedna partia. Tygodnie w W14 liczone w pełnych tygodniach od pierwszego
  treningu w oknie. Szczegóły w planie.
- 2026-12-06: wdrożona, status `niesprawdzona` - zostało sprawdzenie na
  telefonie (zadanie 8).
- 2026-12-06: sprawdzona na telefonie, status `wdrożona`. Plan i zadania
  w `archiwum/`. Niesprawdzone na urządzeniu: W5, W8, W11, W17 - pokryte
  testami albo kodem bez zmian.
