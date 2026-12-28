# Progresja: ciężar, powtórzenia czy seria

Dokument projektowy. Zbieranie RIR jest już zaimplementowane; sam algorytm
propozycji - jeszcze nie.

Cel: po zakończonym treningu telefon proponuje zmiany w planie. Nic nie
zmienia się samo - propozycję trzeba przyjąć.

---

## 1. Źródła

Tym razem udało się dotrzeć do pełnych tekstów. Oznaczenia: **[V]** cytat
dosłowny z pobranego tekstu, **[?]** niepotwierdzone.

| praca | co daje |
|---|---|
| Peterson 2010, PMC4215195 | reguła progresji w opublikowanej metodologii |
| Schoenfeld 2018, PMC6303131 | 1 vs 3 vs 5 serii, 8 tyg., wytrenowani |
| Baz-Valle 2022, PMC8884877 | przegląd objętości, zakres zalecany |
| Ralston 2017, PMC5684266 | objętość a siła, meta-analiza |
| Schoenfeld 2016, PMC5131226 | ciężar vs powtórzenia, serie zrównane |
| Mitchell 2012, PMC3404827 | 30% vs 80% 1RM do upadku |
| Refalo 2022, PMC9935748 | bliskość upadku a hipertrofia |
| Grgic 2021, PMC9068575 | upadek vs brak upadku, siła i hipertrofia |
| Plotkin 2022, PMC9528903 | progresja ciężarem vs powtórzeniami, 8 tyg., wytrenowani |
| Schoenfeld 2021, PMC7927075 | przegląd kontinuum powtórzeń, „strefa hipertrofii" |

Nie udało się: Halperin (404 na SportRxiv), Russo 2025 (błąd certyfikatu),
Schoenfeld 2017 dose-response (PDF binarny, tekstu nie wyciągnięto).

---

## 2. Co literatura faktycznie mówi

### Reguła 2-for-2 ma wreszcie źródło

Peterson 2010, sekcja Metody **[V]**: ciężar rósł o **0.5-2 kg po wykonaniu
dwóch lub więcej powtórzeń ponad cel w dwóch kolejnych treningach**.

To jest dokładnie ta reguła, której poprzednio nie dało się potwierdzić.
Nie jest to wynik badania, tylko protokół, który zadziałał - ale to i tak
więcej niż folklor z internetu.

Z tej samej pracy: objętość treningowa korelowała z przyrostem siły
(mężczyźni β=0.66, p<0.01) i z hipertrofią u kobiet (β=0.12, p<0.01).

### Ciężar buduje siłę, objętość buduje masę

To rozdzielenie jest najmocniej udokumentowane i rozstrzyga połowę naszego
problemu.

**Schoenfeld 2016** (PMC5131226), serie zrównane, 8 tygodni, 19 wytrenowanych:
ciężki (2-4 powt.) kontra umiarkowany (8-12 powt.)

| wynik | ciężki | umiarkowany | p |
|---|---|---|---|
| 1RM przysiad | g=1.12 | g=0.71 | **0.03** na korzyść ciężkiego |
| grubość uda (boczna) | g=0.33 | g=1.17 | **0.007** na korzyść umiarkowanego |

Wnioski autorów **[V]**: *"Heavy loads maximize muscular strength when the
numbers of sets are equated"* i *"Moderate loads maximize muscle hypertrophy
when the number of sets are equated"*.

**Mitchell 2012** (PMC3404827), 30% vs 80% 1RM, obie do upadku: przyrost
objętości mięśnia **6.8% vs 7.2%, p=0.18** - bez różnicy. Ale 1RM wyraźnie
po stronie ciężkiego (p=0.04). Wniosek **[V]**: *"a lower load lifted to
failure resulted in similar hypertrophy as a heavy load lifted to failure"*.

**To znaczy: dla masy powtórzenia są pełnoprawnym zamiennikiem ciężaru.
Dla siły nie są.**

### Serie: działają na masę, słabiej na siłę

**Schoenfeld 2018** (PMC6303131), 34 wytrenowanych, 8 tygodni, 1 vs 3 vs 5
serii na ćwiczenie:

- **Hipertrofia**: istotnie na korzyść większej objętości. Udo boczne
  P=0.006, BF10=63.87; 5 serii kontra 1 seria BF10=38.14.
- **Siła**: **bez różnicy między grupami**. Przysiad P=0.22, wyciskanie
  P=0.15, w obu BF10<1.

Tygodniowo na partię: 1SET = 6-9 serii, 3SET = 18-27, 5SET = 30-45.

**Ralston 2017** (PMC5684266) na siłę daje jednak stopniowaną zależność:
≤5 kontra ≥10 serii tygodniowo na ćwiczenie, ES 0.18 (0.06-0.30), p=0.003.
Efekt jest mały, ale istotny.

**Baz-Valle 2022** (PMC8884877) - wniosek **[V]**: *"a range of 12-20 weekly
sets per muscle group may be an optimum standard recommendation"*. Różnice
między objętością umiarkowaną a wysoką były w większości nieistotne.

### Upadek nie jest potrzebny

**Grgic 2021** (PMC9068575): upadek kontra brak upadku -
siła ES **-0.09** (-0.22 do 0.05), hipertrofia **0.22** (-0.11 do 0.55).
Wniosek **[V]**: *"Training to muscle failure does not seem to be required
for gains in strength and muscle size"*.

Istotny szczegół: gdy objętość **nie** była zrównana, trening do upadku
**szkodził** sile - ES -0.32 (-0.57 do -0.07), p=0.025. Upadek kosztuje
objętość, a objętość jest tym, co pracuje.

**Refalo 2022** (PMC9935748): upadek kontra brak, hipertrofia ES **0.19**
(0.00 do 0.37), p=0.045, określone przez autorów jako *"trivial advantage"*.
Sam upadek chwilowy: 0.12 (-0.13, 0.37), p=0.343 - nieistotne.

**Dla nas:** celem nie jest RIR 0. Zapas 1-2 to miejsce, w którym chcemy być,
a zapas 3+ znaczy, że ciężar jest za lekki.

### Dokładność RIR

Nie udało się dotrzeć do źródeł pierwotnych w tej rundzie. Dwa niezależne
źródła wtórne zgadzają się co do **zaniżania o około jedno powtórzenie**
(Halperin 2021; Refalo 2023: 0.65 ± 0.78). **[?]**

Traktuję to jako prawdopodobne, nie pewne, i dlatego **korekta jest ostrożna:
zapas 3+ czytamy jako "co najmniej 3"**, bez dodawania sztywnej jedynki.

---

## 3. Dlaczego ziarnistość ciężaru decyduje

Twój sprzęt, policzone z bazy (gryf 10 kg; 10×4, 5×8, 3.4×4, 1.15×4):

| sprzęt | najmniejszy skok | przy ciężarze roboczym |
|---|---|---|
| sztanga | 0.90 kg | 1.4 kg przy 80 kg = **1.8%** |
| hantel pojedynczy | 0.40 kg | 0.9 kg przy 20 kg = **4.5%** |
| para hantli | 0.50 kg | 1.8 kg przy 20 kg = **9.0%** |
| wyciąg, maszyna | z bazy sprzętu, na start 2.5 kg | 2.5 kg przy 35 kg = **7.1%**; z talerzykiem 1.15 kg = **3.3%** |

Mówiłeś, że **w większości ciężar będzie dowolny** - wtedy ten problem
znika i gramy ciężarem. Problem dotyczy pary hantli, gdzie jeden próg to 9%.

Mitchell i Schoenfeld dają tu wyjście: skoro przy równej bliskości upadku
powtórzenia budują masę tak samo jak ciężar, to przy grubym progu
**powtórzenia są pełnoprawnym zamiennikiem**, nie protezą.


### Próg liczbowy to nie to samo co próg wykonalny

Tabela wyżej liczy, co da się **złożyć**. To nie to samo, co da się
**zmienić między seriami**. Przy 80 kg na sztandze leży gryf 10 + po
10+10+5+5+5 na stronę. Najbliższy próg w górę to 81,4 kg, czyli
10 + 2 × (10+10+5+5+3,4+1,15+1,15): żeby zyskać 1,4 kg, trzeba zdjąć
piątkę i założyć trzy inne krążki. Z każdej strony. Nikt tego nie robi
w przerwie, a propozycja, której nikt nie wykona, jest gorsza niż jej brak.

Dlatego kalkulator talerzy liczy teraz **koszt przełożenia**: ile krążków
na stronę trzeba ruszyć (zdjąć plus dołożyć), żeby z obecnego kompletu
dojść do danego ciężaru. Progi droższe niż **dwa ruchy na stronę** nie
wchodzą do drabinki, z której wybiera algorytm progresji - ani pod
przyciski +/− w treningu i w planie.

| z 80 kg | ciężar | co trzeba zrobić | koszt |
|---|---|---|---|
| próg liczbowy | 81,4 kg | zdejmij 5, załóż 3,4 + 1,15 + 1,15 | 4 |
| **próg wykonalny** | **82,3 kg** | **wsuń 1,15** | **1** |

Efekt dla sztangi przy 80 kg: krok rośnie z 1,4 kg (1,8%) na 2,3 kg (2,9%).
To przypadkiem ląduje poniżej progu 3% z kroku 4, więc podbicie nadal
wymaga tylko jednej dobrej sesji, nie dwóch.

Dwa ruchy to **moja konwencja**, nie literatura. Dobrane tak, żeby
przejście "dołóż najmniejszy talerz" (koszt 1) i "wymień talerz na
większy" (koszt 2) przechodziły, a składanie kompletu od nowa - nie.

Zabezpieczenie przed zbyt dużym skokiem: jeśli w zasięgu 10% nie ma
żadnego wygodnego progu, bierzemy ten liczbowo najbliższy. Inaczej
przy rzadkim zestawie talerzy przycisk "+" potrafiłby podnieść o 7 kg.
Przy typowym sprzęcie siłowni (gryf 20, talerze 1,25-25 kg) reguła nie
zmienia nic: 80 → 82,5 kg to dołożenie 1,25 na stronę, koszt 1.

---

## 4. Algorytm

### Cel i punkt startu zamiast zakresu na ekranie (16.12.2026)

Użytkownik widzi i ustawia jedną liczbę: **cel**, czyli górę zakresu
(`repsTo`). Dół (`repsFrom`) został w regułach jako punkt startu po
podwyżce i nie wychodzi na ekran jako zakres. Zapis „8-12" niżej znaczy:
cel 12, start 8.

- istniejące ćwiczenia zachowały swój dół, także nietypowy (przysiad 8-30)
- ręczna zmiana celu liczy go od nowa: **dwie trzecie celu**, zaokrąglone,
  nie mniej niż 1 (12 → 8, 10 → 7, 15 → 10, 6 → 4, 5 → 3)
- przyjęta propozycja rusza sam cel

Dwie trzecie to *konwencja*, dobrana tak, żeby dla dwunastu wyszło dotychczasowe
osiem, a przy niskich celach start nie schodził do jednego powtórzenia.

### Historia liczy się osobno w każdej jednostce (16.12.2026)

To samo ćwiczenie w dwóch jednostkach ma w planie inny ciężar, cel i liczbę
serii, więc „poprzedni trening" w każdej regule niżej znaczy: poprzedni
trening **tej samej jednostki**. Na wspólnej historii unoszenie bokiem
3 × 8-12 na 12,3 kg w B i 4 × 12-15 na 10 kg w C psuło się nawzajem: cel w B
wracał do 8 powtórzeń, a warunek „drugi raz na tym samym ciężarze" nie mógł
się spełnić. Ćwiczenie nowe w jednostce zaczyna od ciężaru z jej planu.
*Decyzja użytkownika, nie wynik badania.* Rekordy i wykresy są wspólne.

### Zmiana z 16.12.2026: liczy się całość, nie pojedyncza seria

Powód: trening B z 14.12, wyciskanie hantli skos 11/9/8/7 na 30 kg przy
planie 4 × 8-12 na 26,8 kg. To 35 powtórzeń, więcej niż 4 × 8, a propozycji
30 kg nie było, bo ostatnia seria wyszła siedem.

**Próg startu** to `repsFrom - 2`, nie mniej niż 1 - sześć przy zakresie
8-12. Od tylu powtórzeń na serię wolno zacząć na większym ciężarze. Zawsze
porównujemy z nim **sumę** (`serie × próg`), nigdy pojedynczą serię.

| reguła | warunek |
|---|---|
| ciężar z treningu wchodzi do planu | komplet serii z planu na tym ciężarze, suma co najmniej `serie × próg startu` |
| zakres wyczerpany | suma co najmniej `serie × repsTo`, bez minimum w serii |
| skok przez przepaść | na wyższym ciężarze wyjdzie co najmniej próg startu |
| zejście podpowiadane na ekranie treningu | co najmniej drugi trening na tym ciężarze, w ostatnim suma poniżej `serie × próg startu` |
| 4 tygodnie bez poprawy → lżej | suma poniżej `serie × repsFrom` |

Wejście ciężaru do planu i zejście z niego mają ten sam próg celowo: przy
dwóch różnych ekran kazałby schodzić z ciężaru, który karta zaproponowała.

Skutek uboczny, przyjęty świadomie: przechodzi też trening bardzo nierówny,
na przykład 14/10/5/3. Przy niskich zakresach próg jest luźny (3-5 → 1).

Karta z celem powtórzeń pokazuje ciężar z treningu, nie z planu. Gdy jest
wyższy niż w planie, mówi, ile trzeba, żeby do planu wszedł: „30 kg wejdzie
do planu, gdy w 4 seriach zrobisz razem co najmniej 24 powtórzenia".

*Konwencja, decyzja użytkownika. Żadne z przeczytanych źródeł nie podaje
takiego progu.*

### Zmiana z 21.11.2026: tonaż zamiast najsłabszej serii

Powód: trening C, prostowanie na wyciągu 40 kg, 18/13/11 przy zakresie
10-15. Dwie serie ponad dołem zakresu, a karta milczała, bo liczyła się
wyłącznie najsłabsza seria. Do tego podwójna progresja działała po cichu:
powtórzenia miały rosnąć, ale żadna karta o tym nie mówiła.

**Zakres wyczerpany** to teraz warunek tonażowy: suma powtórzeń na ciężarze
roboczym co najmniej `serie × repsTo` (przy stałym ciężarze to ten sam
tonaż, co pełny zakres w każdej serii). Do 16.12.2026 był też drugi warunek,
żadna seria poniżej `repsFrom` - zniesiony, patrz wyżej. Wielkość skoku i równoważność Epleya
liczą się od **średniej** powtórzeń, nie od najmniejszej.

Liczą się **tylko serie z planu**, pierwsze w kolejności - seria ponad plan
zakresu nie dobija. 13/12/10/8 przy planie 3 × 8-12 to suma 43 na 36, ale
z trzech serii planu 35: zakres niewyczerpany. Wcześniej czwarta seria
zaliczała zakres i karta mówiła o przepaści do następnego progu, choć dwie
serie nie doszły do dwunastu. *Konwencja.*

**Zakres niewyczerpany nigdy nie kończy się ciszą:**

| tonaż względem poprzedniego razu | karta |
|---|---|
| wyższy albo brak poprzedniego | **cel powtórzeń** (`REPS_GOAL`): „następnym razem N powt. w serii", N = średnia + 1, nie wyżej niż góra zakresu |
| niższy | **bez zmian** (`HOLD`) z liczbami: „tonaż 1505 → 1365 kg (-9%)" |

Obie karty niczego w planie nie zmieniają, mają jeden przycisk „Rozumiem".

**Opis na karcie to zwykłe zdanie do ciebie**, nie zapis rachunku: „Zrobiłeś
wszystkie powtórzenia, więc czas na 19,1 kg - powinno wyjść około 8
powtórzeń w serii". Bez słów „tonaż", „zakres wyczerpany", „z przeliczenia"
i skrótu „powt." - te nazwy zostają w tym dokumencie i w kodzie. Porównanie
z poprzednim razem to sam kierunek i procent („łącznie o 9% mniej"),
bez kilogramów razy powtórzenia.
Ten sam cel N idzie na zegarek jako propozycja pierwszej serii
(`ProgressionEngine`), więc karta i zegarek się nie rozjeżdżają.
Szczyt zakresu przy grubym progu, który czeka na potwierdzenie z drugiej
sesji, też daje „bez zmian" z powodem zamiast ciszy.

**Gruby próg sprawdzany tonażem.** Przy skoku ponad 5% najpierw liczymy
z równoważności, ile powtórzeń wyjdzie na następnym progu. Jeśli co najmniej
próg startu - idzie ciężar, zaznaczony. Dopiero gdy skok jest nie do zrobienia,
zostaje objętość. Przykład: para hantli 16,8 → 18,6 kg (11%). Po 3 × 12
wychodzi 7 powtórzeń na 18,6 kg, więc ciężar idzie w górę. Gdyby następny
próg wynosił 20,4 kg, wyszłyby 4, więc najpierw rosną powtórzenia.

**Zakres najwyżej do 12.** Wydłużanie zakresu (`REPS_UP`) kończy się na 12,
dalej idzie seria. Ciężar ma pierwszeństwo przed powtórzeniami.

**Talerze wyczerpane.** Przy włączonym „Dostosuj sprzęt oraz obciążenia"
sztanga i hantle idą po progach z posiadanych talerzy. Gdy powyżej nie ma
żadnego układu, a zakres jest wyczerpany, zakres rośnie o 2 - wyjątkowo do
**15**, bo ciężar nie ma już dokąd iść - a potem dochodzi seria. W środku
zakresu przychodzi cel powtórzeń, także przy zapasie 3+. Zegarek celuje
wtedy w średnią plus jedno, bez sufitu zakresu; wcześniej proponował dół
zakresu. Do drabinki propozycji, poza wygodnymi progami (najwyżej dwa ruchy
talerzy), zawsze trafia najbliższy prawdziwy próg w górę - inaczej układ
wymagający przełożenia kompletu wyglądał jak koniec talerzy.

**Cel na zegarku przy wyczerpanym zakresie** (`ProgressionEngine`). Ciężar
na zegarku i na ekranie treningu bierze się z planu, więc to plan decyduje:

| plan względem ostatniego treningu | ciężar | cel pierwszej serii |
|---|---|---|
| wyżej - podbicie przyjęte | z planu | dół zakresu |
| tak samo - karta z podbiciem czeka | z planu | średnia + 1, najwyżej góra zakresu |
| brak ciężaru w planie | liczy silnik (talerze, krok, przepaść) | jak wyżej, zależnie od skoku |

Wcześniej silnik zakładał, że ciężar już wzrósł, i dawał dół zakresu także
wtedy, gdy karty nikt nie przyjął. Zegarek pokazywał wtedy stary ciężar na
8 powtórzeń po treningu 12/12/12, a telefon - ciężar, którego w planie nie było.

**Przepaść między progami** (np. 10 → 18 kg) działa jak koniec talerzy,
dopóki nie da się jej przeskoczyć. Zakres rośnie o 2 do 15, potem dochodzi
seria. Skok sprawdzamy po każdym treningu, gdy tylko średnia sięga
zwykłego zakresu (do 12). Wypada, gdy z równoważności Epleya (średnia
powtórzeń plus zapas) wychodzi na wyższym progu co najmniej próg startu.
Skok zabiera ze sobą powrót zakresu do 12 - wydłużony był mostem, nie celem.
Gdy trenujesz ciężej, niż stoi w planie, a suma powtórzeń sięga progu
startu, najpierw plan dogania ten ciężar (np. 27,5 → 30 kg), a zakres
rusza dopiero przy następnym treningu - inaczej po przyjęciu karty plan
miałby wydłużony zakres na ciężarze, którego nikt już nie bierze.
Zakres z dołem od 12 wzwyż (np. 15-20) jest wyborem i zostaje. Zegarek
w przepaści zostawia ciężar i celuje w średnią plus jedno.

Dlaczego równoważność, a nie sam tonaż: 3 × 12 na 10 kg to 360 kg, a 3 × 8
na 14 kg to 336 kg - tonaż „się zgadza", a z równoważności na 14 kg wychodzi
jedno powtórzenie. Serie też nie przybliżają skoku: czwarta seria nie
sprawia, że pojedyncza może być cięższa. Przy przepaści większej niż
około 18% powtórzenia do 15 jej nie zamkną; zostają serie, a skok przyjdzie
dopiero, gdy powtórzenia urosną z zapasu albo zakres przy ćwiczeniu zostanie
wydłużony ręcznie. *Konwencja: granica 15 i warunek „co najmniej próg
startu na nowym ciężarze".*

**Wyciąg i maszyna chodzą po progach swojej pozycji w bazie sprzętu**
(`GearWeights`, zakresy „od - do - co ile", na start co 2,5 kg bez końca),
tych samych co na zegarku. Progi liczą się od początku stosu, nie od bieżącego
ciężaru. **Dokładany talerzyk** (np. 1,15 kg) daje próg między płytami:
35 → 36,15 → 37,5. Propozycje go używają, więc podwyżki są mniejsze i częstsze;
cofnięcie zdejmuje co najmniej całą płytę, bo sam talerzyk to za mało. Na
ekranie treningu to jedna płyta, a w propozycji do planu płyta najbliższa 90%
(35 → 32,5, 100 → 90). *Konwencja.*
Na końcu stosu dzieje się to samo co przy wyczerpanych talerzach. Hantle
i sztanga bez ograniczeń idą dalej równym krokiem 2,5 kg. Wcześniej pusta drabinka znaczyła „ciężar płynny" i doradca
proponował +2,5% - 36 kg na stosie co 2,5. Skok o jeden próg stosu to przy
wyciągu zwykle 6-13%, więc te ćwiczenia idą ścieżką grubego progu sprawdzaną
tonażem.

Co mówią źródła, sprawdzone przy tej zmianie:

- **Plotkin 2022** (8 tyg., 43 wytrenowanych, 4 serie 8-12RM do upadku):
  progresja samymi powtórzeniami i samym ciężarem dała **podobną
  hipertrofię**. Prosty mięsień uda lekko na korzyść powtórzeń, z przedziałem
  przez zero. 1RM w przysiadzie lekko na korzyść ciężaru, o około 2 kg, czyli
  różnica o wątpliwym znaczeniu. Wniosek autorów: obie drogi są skuteczne,
  a powtórzenia są przydatne, gdy wyższego ciężaru brak. **Tonażu między
  grupami nie raportują**, więc ta praca nie mówi, że tonaż jest właściwą
  miarą bodźca.
- **Schoenfeld 2021**: nie ma „strefy hipertrofii". Przy wysokim wysiłku
  masa rośnie w szerokim zakresie obciążeń, od około 30% 1RM w górę.
  Umiarkowany ciężar nazywają jednak **najefektywniejszą drogą**: lekki
  wymaga więcej powtórzeń i czasu, daje więcej dyskomfortu i gorzej się go
  trzyma, a ciężki wymaga więcej serii. Tonaż (`serie × powt. × ciężar`)
  traktują jako zmienną projektu badania, **nie jako potwierdzony wyznacznik
  hipertrofii**. Lepiej udokumentowana jest zależność od liczby serii.

Wnioski dla nas:

- Granica 12 to **wybór użytkownika**, zgodny z literaturą, ale nie jej
  wynik. Literatura nie zabrania 15, mówi tylko, że wyżej jest drożej.
- Tonaż liczymy **w obrębie jednego ćwiczenia, z treningu na trening**,
  jako sygnał „zrobiłeś więcej niż ostatnio". Do porównań między
  ćwiczeniami albo jako miara bodźca na masę się nie nadaje: wyciskanie
  nogami zawsze ma większy tonaż niż prostowanie, a nie buduje przez to
  więcej czworogłowego.
- Na masę ciężar i powtórzenia są według Plotkina równorzędne. Pierwszeństwo
  ciężaru to więc konwencja wygody, nie wynik badania: krótsze serie i mniej
  dyskomfortu przy tym samym efekcie.

### Zasada naczelna: koszt milczenia jest wyzszy

Propozycja, ktora zignorujesz, kosztuje jedno spojrzenie. Propozycja, ktorej
nigdy nie bylo, kosztuje tygodnie stania w miejscu. Przy watpliwosciach
**mowimy**, a nie milczymy - z jednym wyjatkiem: propozycje zejscia z ciezaru
i skrocenia planu sa domyslnie odznaczone, bo te kosztuja wiecej niz spojrzenie.

Z tego wynika tez stosunek do zapasu powtorzen: **RIR nigdy nie blokuje
propozycji, ktora uzasadniaja same powtorzenia.** Moze ja przyspieszyc albo
zmniejszyc skok. Nic wiecej. Czesc osob nie wypelni go wcale, a czesc trenuje
zawsze do upadku i bedzie miala stale zero - algorytm musi dzialac dla obu.

Liczymy po ostatniej sesji z danym ćwiczeniem. Oznaczenia: `n` = liczba serii
roboczych, `minR` = najmniejsza liczba powtórzeń wśród serii roboczych,
`minRIR` = najmniejszy zapas, `krok%` = najmniejszy dostępny skok ciężaru
jako procent obecnego.

### Krok 0: czy w ogóle się wypowiadamy

Milczymy, gdy: ćwiczenie pominięte; serii mniej niż w planie; `n < 2`;
powtórzenia spadły względem poprzedniej sesji na tym samym ciężarze; ciężar
był niższy niż cel w planie; od poprzedniej sesji minęło ponad 21 dni.

*Ostatnie dwa progi to moje konwencje.*

### Krok 1: czy jest zapas

```
jeśli minRIR >= 3            -> ciężar zdecydowanie za lekki   (PRZYSPIESZ)
jeśli minRIR 1-2             -> jesteś tam, gdzie trzeba        (NORMALNIE)
jeśli minRIR = 0             -> pracowałeś na granicy           (HAMUJ)
jeśli brak RIR               -> decyduj po samych powtórzeniach
```

**HAMUJ nie znaczy STOP.** Zapas zero zmniejsza *wielkość* skoku, nie blokuje
go. Pierwsza wersja tego dokumentu miała tu weto i była błędna: ktoś, kto
trenuje do upadku, ma RIR 0 zawsze - i progresja stałaby u niego na zawsze,
niezależnie od tego, ile powtórzeń zrobi.

Rozstrzygają powtórzenia, bo to one mówią, czy coś się poprawia:

| zapas | powtórzenia | co to znaczy | propozycja |
|---|---|---|---|
| 0 | szczyt zakresu | wyczerpałeś zakres na tym ciężarze | **podnieś, najmniejszy próg** |
| 0 | poniżej szczytu, rosną | poprawiasz się wewnątrz zakresu | zostaw, pracuj dalej |
| dowolny | poniżej szczytu, stoją 4 tygodnie | zastój | zależy od fazy - krok 6 |
| 1-2 | szczyt zakresu | podręcznikowa podwójna progresja | podnieś wg kroku 3 |
| 3+ | dowolne | ciężar za lekki | podnieś, większy skok |

Podstawa dla pierwszego wiersza: Peterson 2010 podnosił ciężar po wykonaniu
powtórzeń ponad cel **bez względu na zapas** - zapas w ogóle nie wchodził do
jego reguły. Grgic mówi o upadku jako metodzie treningowej, a nie o tym, co
robić po wyczerpaniu zakresu, więc powoływanie się na niego przy wecie było
nadużyciem.

Podstawa: Grgic i Refalo - przewaga upadku jest zerowa lub trywialna, więc
RIR 1-2 to miejsce docelowe, a 3+ to zmarnowany bodziec.

**Sygnał STOP jest nadrzędny.** Przy `minRIR = 0` nie proponujemy niczego
w górę, nawet gdy wyrobiłeś szczyt zakresu. Dołożenie ciężaru komuś, kto
właśnie pracował na granicy, to droga do zastoju - a przy nierównej objętości
upadek wprost szkodzi sile (Grgic, ES -0.32).

### Krok 2: co podnosić

```
jeśli minR < repsTo:
    jeśli minRIR >= 3  -> DODAJ CIĘŻAR       (zapas mimo niewyrobionego zakresu)
    w przeciwnym razie -> NIC                (wyrabiaj zakres)

jeśli minR >= repsTo:
    (zapas 0 nie blokuje - zmniejsza tylko skok w kroku 3)
    jeśli krok% <= 5   -> DODAJ CIĘŻAR
    jeśli krok% > 5:
        jeśli tonaż udźwignie następny próg -> DODAJ CIĘŻAR   (od 21.11.2026)
        jeśli zakres < 12 powtórzeń -> ROZSZERZ ZAKRES o 2 (najwyżej do 12)
        w przeciwnym razie          -> DODAJ SERIĘ
```

`minR >= repsTo` czytaj jako warunek sumy z początku rozdziału (od 16.12.2026
bez minimum w pojedynczej serii), „udźwignie" jako próg startu, a granicę 15 poniżej jako 12.

Próg **5%** jest wyznaczony przez Twój sprzęt, nie przez literaturę: sztanga
(1.8%) i wyciąg (~2.5%) wpadają poniżej, para hantli (9%) powyżej. Żadna
praca nie podaje granicy wielkości skoku - *to moja konwencja*.

Granica **15 powtórzeń** bierze się stąd, że Mitchell pokazał równoważność
przy 30% 1RM, czyli mniej więcej 25-35 powtórzeń - ale zjeżdżanie tak nisko
zmienia charakter ćwiczenia. Powyżej 15 wolę dołożyć serię niż dalej wydłużać
zakres. *Konwencja, oparta na granicy między badanymi zakresami.*

### Krok 3: o ile ciężaru

Skala rośnie z zapasem, bo zapas mówi, ile zmarnowałeś:

| warunek | skok |
|---|---|
| `minR >= repsTo + 3` | **wylicz z równoważności** (patrz niżej) |
| `minRIR >= 3` | +3 progi |
| `minR >= repsTo + 2` lub `minRIR = 2` | +2 progi |
| `minRIR = 0` | +1 próg |
| pozostałe przypadki | +1 próg |

### Gdy powtórzeń jest dużo ponad zakres

Stałe liczby progów załamują się przy dużym przekroczeniu. Ktoś, kto trenuje
do upadku i robi 4×20 przy zakresie 8-12, dostałby ode mnie **+2 progi,
czyli 82.3 kg** - podczas gdy jego realny ciężar na 12 powtórzeń to około
95 kg. Przy takim tempie doszedłby tam po kilkunastu sesjach.

Przy przekroczeniu o 3 i więcej liczymy ciężar z równoważności powtórzeń
(wzór Epleya: `1RM = W × (1 + R/30)`, potem w drugą stronę na `repsTo`):

| wynik przy 80 kg | szacowany ciężar na 12 powt. | zmiana |
|---|---|---|
| 4×14 | 83.8 kg | +5% |
| 4×16 | 87.6 kg | +10% |
| 4×20 | 95.2 kg | +19% |
| 4×24 | 102.9 kg | +29% |

Z ograniczeniem do **10% naraz** - wzory na powtórzenia maksymalne są
niepewne powyżej kilkunastu powtórzeń, więc dochodzimy tam w dwóch krokach
zamiast jednego skoku w ciemno. *Wzór Epleya jest standardem praktycznym,
nie wynikiem badania; limit 10% to moja konwencja.*

W pozostałych przypadkach nigdy więcej niż **5% ciężaru naraz**. Peterson używał 0.5-2 kg na ćwiczeniu
izolowanym - przy Twoim przysiadzie 80 kg daje to maksymalnie 4 kg.

Wariant „+2 progi przy `repsTo + 2`" to wprost reguła 2-for-2 Petersona,
tylko bez wymogu dwóch kolejnych treningów - ten wymóg przenieśliśmy do
kroku 4, gdzie zależy od ziarnistości.

### Krok 4: ile potwierdzeń

| krok% | ile sesji pod rząd |
|---|---|
| ≤ 3% | 1 |
| 3-6% | 2 (Peterson) |
| > 6% | nie ruszamy ciężaru |

Peterson wymagał dwóch kolejnych treningów. Przy mikroładowaniu na sztandze
(1.8%) to zbyt ostrożne - koszt pomyłki to jedna słabsza sesja. Przy grubszym
progu wracamy do jego reguły.

### Krok 5: seria, nie ciężar

Dodanie serii proponujemy, gdy:

- próg ciężaru > 5% **i** zakres powtórzeń już sięga 15, **albo**
- `minRIR >= 3` w **dwóch** kolejnych sesjach mimo podnoszenia ciężaru
  (ciężar nie jest wąskim gardłem - objętość jest).

Z twardym hamulcem: **nie przekraczamy 20 serii tygodniowo na partię**
(Baz-Valle: 12-20 jako zakres zalecany; powyżej różnice nieistotne).
Dodatkowo nie dokładamy więcej niż **2 serii tygodniowo na partię** naraz.
*Tempo jest moją konwencją - literatura go nie podaje.*

Dolny punkt odniesienia: **około 10 serii tygodniowo na partię**.
*Praktyka trenera (A. Czerw, kanał Pawła Albrechta i odcinek 3LvK1ioFKKw),
nie wynik badania* - zgodna z dolną granicą zakresu Baz-Valle, ale stamtąd
nie pochodzi. Wcześniej aplikacja mówiła „za mało" poniżej 6, bez opisanego
źródła. Z 10 i 20 korzysta licznik serii na partię w Progresie i przy
edycji planu (`.ai/specs/SPEC-001-2026-12-06-licznik-serii.md`, `data/VolumeLandmarks.kt`).

Szczera uwaga: **dla samej siły dokładanie serii ma słabe uzasadnienie.**
Schoenfeld 2018 nie znalazł różnicy w sile między 1, 3 a 5 seriami, a Ralston
daje efekt mały (ES 0.18). Dla masy jest odwrotnie - tam objętość działa
mocno. Jeśli kiedyś oznaczymy ćwiczenia jako siłowe albo masowe, ta gałąź
powinna się różnić.

### Krok 6: zastój i spadek (zmiana z 6.12.2026)

**To praktyka trenera, nie wynik badań** - reguły z wywiadów z Arkadiuszem
Czerwem (kanał Pawła Albrechta i odcinek 3LvK1ioFKKw). Żadne z przeczytanych
w rozdziale 1 źródeł nie podaje reguły zastoju, więc zastąpiły one
poprzednie konwencje, nie literaturę.

Dotąd zastój liczył się w sesjach (3, na redukcji 6) i zawsze kończył się
propozycją zejścia z ciężaru o ~10%. Dwie rzeczy były w tym złe. Trzy sesje
to tydzień przy ćwiczeniu robionym trzy razy w tygodniu i trzy tygodnie przy
robionym raz. A na masie zejście z ciężaru to odpowiedź na odwrót: wyniki
stoją, bo bodźca jest za mało, a zejście go jeszcze zmniejsza.

**Wynik sesji** to jedna liczba: szacowany ciężar maksymalny (Epley) ze
średniej serii na ciężarze roboczym. Zapas dolicza się do powtórzeń tylko
wtedy, gdy podano go we wszystkich porównywanych sesjach i nie jest
bezużyteczny (patrz niżej). Ćwiczenie bez ciężaru porównuje same
powtórzenia.

**Wyniki stoją**: od **4 tygodni** żadna sesja nie pobiła najlepszej
z czterech tygodni przed nimi - ani ciężarem, ani wynikiem. W okresie muszą
być co najmniej 3 sesje, inaczej to rzadki trening, nie zastój. Postępem jest
każde powtórzenie więcej, każdy większy ciężar i - przy wiarygodnym zapasie -
lżej pójście tego samego.

**Wyniki spadają**: dwie ostatnie sesje są o co najmniej **2,5%** słabsze od
najlepszej z czterech tygodni przed nimi (mniej więcej powtórzenie mniej
w każdej serii przy dziesięciu), na tym samym albo lżejszym ciężarze. Dwie,
bo jeden słaby dzień to niewyspanie. Ciężar, bo po podbiciu powtórzeń jest
mniej z definicji, a Epley tego nie wyrównuje: 12 na 80 kg i 9 na 81,4 kg
wychodziło jako pięć procent spadku.

| faza | wyniki stoją | wyniki spadają |
|---|---|---|
| **masa** | +1 seria (zawsze jedna naraz) | -1 seria na jeden-dwa treningi |
| **utrzymanie** | jak masa | jak masa |
| **redukcja** | sukces - komunikat, bez zmiany planu | -1 seria, ciężar zostaje |

Wyjątki od tabeli:

- **Cztery tygodnie poniżej dołu zakresu** (suma poniżej `serie × repsFrom`,
  od 16.12.2026 nie najsłabsza seria) to za duży
  ciężar, nie brak bodźca - w każdej fazie zejście o ~10%, odznaczone.
- **Cel siłowy** albo komplet serii (`MAX_SETS`) - serii nie dokładamy
  (krok 5), zastój daje zejście o ~10%, jak dotąd.
- **Dwie serie** - mniej nie schodzimy, bo przy jednej doradca milczy
  (krok 0). Spadek daje wtedy zejście z ciężaru.
- **Masa, wyniki stoją, a waga wiarygodnie nie rośnie** - zamiast serii
  komunikat „dołóż około 250 kcal dziennie". Czerw: na masie zastój przy
  stojącej wadze to za mała nadwyżka. Tylko przy ważeniu, które przechodzi
  progi z `kalorie.md`, rozdział 3 (okno 8 tygodni, co najmniej 4 dni
  z ważeniem, rozpiętość 4 tygodnie, podłoga odchylenia 0,6 kg), tempo
  poniżej **0,1% masy na tydzień** przy niepewności nachylenia nie większej
  niż **0,25%** (`WeightTrend.notGaining`). Kto się nie waży albo waży
  rzadko, dostaje serię - brak danych to zachowanie domyślne.

**Powrót serii** po spadku nie wymaga zapisu w bazie - widać go w historii:
ostatnie jeden albo dwa treningi mają serię mniej niż te przed nimi, a te
przed nimi spadały. Seria wraca, gdy wynik jest lepszy niż w ostatnim słabym
treningu, a na masie i przy utrzymaniu najpóźniej po dwóch treningach. Po
jednym treningu bez odbicia karta mówi „zostań jeszcze jeden trening",
zamiast odejmować kolejną. Na redukcji seria wraca tylko po odbiciu; bez
niego działa dalej reguła spadku. Serie zmniejszone ręcznie w edytorze nie
wracają same, bo przed nimi nie było spadku.

**Zejście trafia w ciężar, który da się ustawić** (`GearWeights.backOff`, od
28.12.2026): płyta albo układ talerzy najbliższy 90%, zawsze lżej niż teraz.
Wcześniej było to gołe 90%, więc z 35 kg na wyciągu wychodziło 31,5 - między
płytami. Gdy lżej się nie da (pierwsza płyta, sam gryf, sama masa ciała),
zamiast zejścia jest cel powtórzeń.

Propozycje w tył (zejście, seria mniej) przychodzą odznaczone, dołożenie
i powrót serii - zaznaczone.

*Liczby 4 tygodnie i +1 seria są od trenera; 3 sesje w okresie, 2,5%, 0,1%,
0,25% i 250 kcal to konwencje tego dokumentu.*

### Zapas, któremu nie można wierzyć

Jeśli **wszystkie** serie **wszystkich** ćwiczeń mają zapas 0 przez kilka
sesji z rzędu, to nie jest informacja - to sposób, w jaki ta osoba wypełnia
pole. Wtedy przestajemy używać zapasu i wracamy do reguł opartych wyłącznie
na powtórzeniach, zamiast podejmować decyzje na stałej.

Tak samo, gdy wszystko jest zawsze 3+. Sygnał bez zmienności nie niesie nic.

*Wszystkie trzy liczby to konwencje.* Żadne dostępne źródło nie podaje
reguły zastoju; Grgic daje tylko argument, że długie siedzenie na zerowym
zapasie kosztuje siłę przez utratę objętości.

---

## 5. Przykłady na Twoich danych

**Przysiad, plan 4×8-12 @ 80 kg, sztanga (1.8%)**

| co zrobiłeś | propozycja | dlaczego |
|---|---|---|
| 4×12, RIR 3 | **80 → 84 kg** (+3 progi) | duży zapas mimo szczytu zakresu |
| 4×12, RIR 1 | **80 → 81.4 kg** (+1 próg) | szczyt zakresu, próg drobny |
| 4×12, RIR 0 | **80 → 81.4 kg** (+1 próg) | zakres wyczerpany, ale na granicy - najmniejszy skok |
| 4×20, RIR 0 | **80 → 88 kg** (+10%, limit) | ciężar grubo za lekki mimo upadku |
| 4×10, RIR 3 | **80 → 84 kg** | zapas ważniejszy niż zakres |
| 4×10, RIR 1 | **bez zmian** | wyrabiaj zakres |
| 4×7 przez cztery tygodnie | **80 → 72 kg** | za ciężko - poniżej dołu zakresu w każdej fazie |
| 4×10 przez cztery tygodnie, masa albo utrzymanie | **dodaj serię: 4 → 5** | za mało bodźca |
| 4×10 przez cztery tygodnie, redukcja | **bez zmian** | utrzymanie wyniku to sukces |
| 4×10, potem dwa razy 4×8 | **seria mniej: 4 → 3** | wyniki spadają; na masie wraca po jednym-dwóch treningach |
| 4×10, potem 4×11, potem 4×12, RIR 0 | **podnieś przy 12** | powtórzenia rosły - to był postęp, nie zastój |

**Wyciskanie hantli skos, plan 4×8-12 @ 26,8 kg, trening na 30 kg**

| co zrobiłeś na 30 kg | propozycja | dlaczego |
|---|---|---|
| 11/9/8/7 | **26,8 → 30 kg** | 35 powtórzeń, potrzeba 24 |
| 9/8/7/5 | **26,8 → 30 kg** | 29 powtórzeń, jedna piątka nie blokuje |
| 6/6/6/6 | **26,8 → 30 kg** | równo 24 |
| 7/6/5/5 | **cel 8 powtórzeń przy 30 kg** | 23, brakuje jednego |
| dwie serie na 30, dwie na 26,8 | **cel powtórzeń** | niepełny komplet na 30 kg |

**Uginanie hantli, plan 3×8-12 @ 16,8 kg**

| co zrobiłeś | następny próg | propozycja | dlaczego |
|---|---|---|---|
| 3×12, RIR 0 | 18,6 kg | **16,8 → 18,6 kg** | wyjdzie około 7, zacząć wolno od 6 |
| 3×12, RIR 0 | 20,4 kg | **zakres 8-12 → 8-14** | wyszłyby około 4 powtórzenia |
| 3×15, RIR 0, zakres już do 15 | 25 kg | **dodaj serię: 3 → 4** | dalej za daleko, a powtórzeń jest już dużo |

---

## 6. Czego ten algorytm nie wie

- **Nie rozróżnia ćwiczeń siłowych od masowych.** Literatura rozdziela je
  wyraźnie - ciężar na siłę, objętość na masę. Dopóki plan nie niesie tej
  informacji, traktujemy wszystko jednakowo i tracimy sporo precyzji.
- **Nie liczy objętości tygodniowej na partię.** Sumowanie po partiach
  już jest (`gym/PlanVolume.kt`, od 6.12.2026) - każde ćwiczenie w całości
  do swojej jednej partii, bez pomocniczych - ale doradca z niego jeszcze
  nie korzysta. Hamulec „20 serii" czeka na osobną specyfikację.
- **Nie zna zmęczenia ogólnego.** Spadek powtórzeń wykrywamy per ćwiczenie,
  a nie na poziomie całego treningu czy tygodnia.
- **Opiera się na RIR, który bywa zaniżany** i którego dokładności nie udało
  się potwierdzić w źródle pierwotnym.

---

## 7. Cel użytkownika jako wejście do algorytmu

Dopisane po pytaniu: czy nie dodać w konfiguracji celu - schudnąć, przybrać,
zbudować mięśnie - i liczyć na tej podstawie.

Tak, ale **to są dwie różne rzeczy i zlanie ich w jedno pole dałoby błędne
zachowanie**. Literatura, którą czytałem wyżej, rozdziela siłę od hipertrofii
i nie mówi nic o chudnięciu - bo chudnięcie to bilans energii, a nie układ
serii i powtórzeń.

### Oś A: cel treningowy - co podnosić

To jest oś, którą badania opisują liczbami, i to ona decyduje o wyborze
między ciężarem, powtórzeniami a serią.

| ustawienie | co zmienia | podstawa |
|---|---|---|
| **Siła** | ciężar ma pierwszeństwo; serii nie dokładamy prawie nigdy; węższy, niższy zakres powtórzeń | Schoenfeld 2016: 1RM g=1.12 vs 0.71 na korzyść ciężkiego, p=0.03. Schoenfeld 2018: **brak różnicy w sile** między 1, 3 a 5 seriami (P=0.22 i 0.15, BF10<1) |
| **Masa** | ciężar, powtórzenia i serie równorzędne; przy grubym progu swobodnie gramy objętością | Mitchell 2012: 6.8% vs 7.2%, p=0.18 - powtórzenia równoważne ciężarowi. Schoenfeld 2018: hipertrofia mocno za objętością, BF10=63.87 |
| **Mieszany** (domyślny) | zachowanie opisane w rozdziale 4 | - |

**To powinno być ustawienie na ćwiczenie, z wartością domyślną globalną.**
W jednym FBW przysiad jest ćwiczeniem siłowym, a uginanie na wyciągu
masowym - i algorytm powinien je traktować inaczej. To zamyka dziurę
wypisaną w rozdziale 6.

### Oś B: faza sylwetkowa - czego się spodziewać

Ta oś **nie zmienia tego, co podnosić**. Zmienia to, jak czytać brak postępu.

| ustawienie | co zmienia |
|---|---|
| **Redukcja** | utrzymanie wyniku przez 4 tygodnie to sukces, nie zastój - komunikat „na redukcji utrzymujesz 80 kg", bez zmiany planu. Nie dokładamy serii - w deficycie regeneracja jest ograniczona. Przy spadku wyników odejmujemy serię, nie ciężar (krok 6) |
| **Utrzymanie** | jak masa (krok 6) |
| **Budowa** | 4 tygodnie bez poprawy → +1 seria, spadek → seria mniej na jeden-dwa treningi (krok 6) |

**Uczciwie: na tę oś nie mam źródeł.** Żadna z przeczytanych prac nie badała
progresji w deficycie energetycznym. To rozsądne wnioskowanie z tego, że
w deficycie trudniej o regenerację, ale nie jest to cytat - i tak powinno
być oznaczone w aplikacji.

### Czego ta opcja NIE zrobi

Ustawienie „chcę schudnąć" nie sprawi, że schudniesz. Decyduje o tym bilans
kaloryczny, którego aplikacja nie prowadzi. Zmieni tylko sposób, w jaki
silnik progresji czyta Twoje wyniki. Lepiej napisać to wprost przy opcji,
niż pozwolić jej udawać coś więcej.

### Wykrywanie fazy z ważenia

`weeklyChangeKg()` już istnieje i liczy tempo zmiany masy (nachylenie z ostatnich ośmiu tygodni, `data/WeightTrend.kt`). Docelowo aplikacja może
sama zauważyć rozjazd: *"ustawiłeś budowę, a ważysz się na minus 0.4 kg
tygodniowo"*.

Dziś się nie da - w bazie jest pięć pomiarów masy, cztery z jednego dnia,
trend wychodzi 0.00 kg/tydz. Potrzeba regularnego ważenia przez kilka
tygodni. Więc: pytamy wprost, a podpowiedź z trendu dokładamy później jako
kontrolę, nie jako źródło prawdy.

### Gdzie to umieścić

- **Pierwsze uruchomienie**: oś A jako jedno pytanie (siła / masa / mieszany),
  oś B jako drugie (redukcja / utrzymanie / budowa). Dwa ekrany, po jednym
  wyborze.
- **Profil**: oba do zmiany w każdej chwili.
- **Edycja planu**: nadpisanie osi A per ćwiczenie, domyślnie dziedziczone
  z profilu.

---

## 8. Wyłączenie propozycji dla ćwiczenia

Pole wyboru przy pozycji planu: **„nie proponuj progresji"**, domyślnie
odznaczone.

Po co: nie każde ćwiczenie ma rosnąć. Rozgrzewkowe, rehabilitacyjne,
technicznie trudne, takie gdzie świadomie siedzisz na jednym ciężarze -
przy nich propozycja co tydzień jest szumem, a szum uczy ignorować całą
kartę.

Odznaczone domyślnie, bo milczenie kosztuje więcej niż propozycja -
to ta sama zasada co w rozdziale 4. Wyciszenie ma być decyzją, nie stanem
wyjściowym.

W bazie: kolumna `no_progress` w `plan_item`, migracja dodająca ją z
wartością 0. Ćwiczenie wyciszone nie trafia do karty propozycji w ogóle -
nie pojawia się nawet jako „bez zmian", bo nie o to pytasz.

### Wyłączenie częściowe

Samo „wszystko albo nic" nie starczało. Przy jednej parze hantli ciężar nie
ma dokąd rosnąć, ale powtórzenia mają; przy schemacie ze stałą liczbą
powtórzeń jest odwrotnie. Wyciszenie całości zabierało wtedy także tę połowę
podpowiedzi, która miała sens. Stąd cztery tryby (`ProgressMode`), wybierane
na karcie ćwiczenia w edytorze jednostki:

| Tryb | Kod | Ciężar | Powtórzenia |
|---|---|---|---|
| pełna | 0 | rośnie | rosną |
| wyłączona | 1 | stoi | stoją |
| bez ciężaru | 2 | stoi | rosną |
| bez powtórzeń | 3 | rośnie | stoją |

Kod leży w tej samej kolumnie `no_progress` - zero i jedynka znaczą to, co
przed zmianą, więc migracji nie było. To konwencja zapisu, nie wynik badania.

Tryb działa w obu miejscach, które liczą progresję - także w propozycji na
dzisiejszą serię. Wcześniej wyciszenie dotyczyło tylko karty po treningu,
więc ćwiczenie rozgrzewkowe i tak dostawało co tydzień jedno powtórzenie
więcej na zegarku.

**Propozycja na dziś** (`ProgressionEngine`):

- *wyłączona* - ten sam ciężar i te same powtórzenia co ostatnio, zawsze;
- *bez ciężaru* - powtórzenia rosną o jedno aż do góry zakresu i tam stają;
  komplet powtórzeń ani wysoki zapas nie podbijają ciężaru, a stanie na jednym
  ciężarze nie jest zastojem (reguła czterech sesji nie działa);
- *bez powtórzeń* - cel powtórzeń zostaje tam, gdzie wyszedł ostatnio; ciężar
  idzie w górę jak zwykle, czyli po dobiciu góry zakresu albo przy zapasie 3+.

**Propozycja po treningu** (`ProgressionAdvisor`):

- *bez ciężaru* - ze szczytu zakresu idzie dłuższy zakres, a po jego
  wyczerpaniu seria, bez względu na to, jak drobny jest próg ciężaru. Sam
  zapas przy niedobitym zakresie nie daje nic: na powtórzenia jest jeszcze
  miejsce bez ruszania planu. Plan nie goni też cięższego treningu;
- *bez powtórzeń* - zakres się nie wydłuża. Przy grubym progu, gdzie zwykle
  ciężar ustępuje powtórzeniom, proponujemy następny próg wprost, po
  potwierdzeniu z drugiej sesji i **odznaczony** - to skok ponad limit
  z rozdziału 5, więc kosztuje więcej niż spojrzenie. Gdy wyższego progu nie
  ma, milczymy.

Blokada dotyczy **dokładania**. Zejście z ciężaru po spadku poniżej zakresu
albo po zastoju zostaje w obu trybach częściowych - to nie progresja, tylko
wyjście z dołka, i wyłącza je dopiero tryb „wyłączona".

Propozycja czekająca przy pozycji planu znika, gdy zmiana trybu ją wyklucza
(`stillFits`): „dołóż 2,5 kg" przy ćwiczeniu, w którym właśnie wyłączono
dokładanie ciężaru, wyglądałoby na zignorowane ustawienie.

---

## 9. Gdzie to zyje

Propozycje nie sa jednorazowa karta po treningu, tylko stanem przy pozycji
planu. Powod: decyzje o progresji rzadko podejmuje sie w minucie po ostatniej
serii, a karta, ktora wyskoczyla i znikla, nie zostawia sladu.

**Po treningu** - z telefonu albo z zegarka - propozycje sa liczone i zapisane
przy pozycjach planu. Kolejny trening je nadpisuje, wiec zawsze dotycza
ostatniej sesji; przy cwiczeniu zrobionym dzis inaczej stara podpowiedz jest
kasowana, a nie zostawiana jako falszywy slad.

**Zakladka Plan** dostaje plakietke z liczba nowych propozycji. Gasnie po
zajrzeniu w plan - ma przypomniec raz, a nie swiecic tygodniami. Same
propozycje zostaja az do decyzji.

**Przy cwiczeniu w planie** widac trzy linijki w stalej kolejnosci: co
zrobiles ostatnio, proponowana zmiana z czego na co, i powod. Plus przyciski
Zastosuj i Pomin. Odrzucenie kasuje wpis - nowa propozycja przyjdzie po
nastepnym treningu.

**Nad lista** sa przyciski zbiorcze: *Zastosuj wszystkie* i *Pomin wszystkie*.
Po treningu propozycji bywa kilka i klikanie ich po kolei zniechecaloby do
calego mechanizmu.

**W historii treningu** sesja, po ktorej cos czeka, pokazuje kafelek z lista
zmian i przechodzi dotknieciem do Planu.

## 10. Stan implementacji

Zaimplementowane:

- **Zbieranie RIR** - zegarek pyta w przerwie, czterema przyciskami
  w miejscu strzałek; telefon przyjmuje przez `/edit`. Pominięcie niczego
  nie psuje.
- **Schemat v12** - `training_goal` i `phase` w profilu, `goal`
  i `no_progress` w pozycji planu. Migracja sprawdzona na żywej bazie:
  362 serie przetrwały.
- **`ProgressionAdvisor`** - cała logika z rozdziałów 4-8, bez dostępu do
  bazy, pokryta 20 testami jednostkowymi odtwarzającymi przykłady
  z rozdziału 5.
- **`ProgressionReview`** - ładowanie historii i stosowanie przyjętych
  propozycji do planu.
- **Schemat v13** - propozycja zapisana przy pozycji planu, osiem kolumn.
  Migracja sprawdzona na żywej bazie: 385 serii i 18 pozycji przetrwało.
- **Propozycje w planie** - przy ćwiczeniu, z poprzednim wynikiem i powodem,
  plus przyciski zbiorcze nad listą.
- **Plakietka przy zakładce Plan**, gasnąca po zajrzeniu.
- **Kafelek w historii treningu** z przejściem do planu.
- **Ustawienia** - cel treningowy w Profilu, faza („Masa ciała": schudnąć,
  utrzymać, przybrać) w zakładce Kalorie, bo z niej liczy się cel kalorii.
- **Wyciszanie w edytorze planu** - wybór trybu „Progresja": pełna, bez
  ciężaru, bez powtórzeń, wyłączona (rozdział 8).
- **Zastój i spadek według fazy** (6.12.2026, krok 6) - okno czterech
  tygodni, seria w górę albo w dół zamiast zawsze zejścia z ciężaru,
  propozycja `SET_DOWN` i jej powrót, sygnał z wagi na masie.

Niezrobione:

- **Pierwsza konfiguracja.** Aplikacja nie ma ekranu wprowadzającego -
  ustawienia są dostępne wyłącznie w Profilu, z sensownymi wartościami
  domyślnymi (mieszany, utrzymanie). Zrobienie onboardingu to osobny temat,
  bo dotyczy też wzrostu, rocznika i sprzętu.
- **Nadpisanie celu per ćwiczenie w interfejsie.** Kolumna `goal`
  w `plan_item` istnieje i silnik ją czyta, ale edytor planu jeszcze jej
  nie pokazuje - na razie wszystkie ćwiczenia dziedziczą cel z profilu.
- **Hamulec objętości na partię mięśniową.** `MAX_SETS` ogranicza serie
  w obrębie ćwiczenia. Sumowanie tygodniowe po partiach już jest
  (`PlanVolume.weeklySets`, licznik w planie), ale `ProgressionAdvisor`
  go nie woła - propozycja „dodaj serię" dalej nie patrzy na 20 serii
  tygodniowo. Do zrobienia osobną specyfikacją.
