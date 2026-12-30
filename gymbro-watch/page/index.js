import * as hmUI from '@zos/ui'
import { px } from '@zos/utils'
import {
  onGesture, offGesture,
  GESTURE_LEFT, GESTURE_RIGHT, GESTURE_UP, GESTURE_DOWN,
  onKey, offKey, KEY_HOME, KEY_BACK, KEY_SELECT, KEY_EVENT_CLICK
} from '@zos/interaction'
import {
  setPageBrightTime, resetPageBrightTime,
  setWakeUpRelaunch, pauseDropWristScreenOff, resetDropWristScreenOff
} from '@zos/display'
import { LocalStorage } from '@zos/storage'
import { connectStatus } from '@zos/ble'
import {
  HeartRate, Calorie, Vibrator,
  VIBRATOR_SCENE_DURATION_LONG, VIBRATOR_SCENE_DURATION
} from '@zos/sensor'
import { DEVICE_WIDTH, DEVICE_HEIGHT } from '../utils/config/device'

const { messageBuilder } = getApp()._options.globalData

const FG = 0xffffff
const DIM = 0x9aa0a6
const ACCENT = 0x6aa9ff
const PENDING = 0x37d6c0
const AMBER = 0xffb357
const GREEN = 0x0b4a42
const GREY = 0x2a3036
const HEART = 0xff7a7a

// Blysk startu serii z przerwy: tlo licznika na chwile w kolorze, ciemne,
// zeby napis zostal czytelny. Zapis serii blysku nie ma - patrz [saveSet].
const FLASH_REST_MS = 320
const FLASH_REST = 0x1d3a66

// Strefy tętna. Progi liczy telefon z rocznika (wzór Tanaki), tu są same
// kolory: chłodne na lekkim wysiłku, ciepłe przy progu, czerwień u sufitu.
const ZONE_EASY = 0x8ab4f8
const ZONE_AEROBIC = 0x5bd68a
const ZONE_TEMPO = 0xf2d24b
const ZONE_ANAEROBIC = 0xffa23a
const ZONE_MAX = 0xff5c5c
const ZONE_COLORS = [ZONE_EASY, ZONE_AEROBIC, ZONE_TEMPO, ZONE_ANAEROBIC, ZONE_MAX]

const VIEW_SETS = 0
const VIEW_EDIT = 1
const VIEW_DONE = 2
const VIEW_CONTROL = 3
const VIEW_START = 4
const VIEW_STATS = 5
const VIEW_HEART = 6
// 7 byl ekranem pominietych, gestem w gore z podsumowania. Pominiete stoja
// dzis na liscie cwiczen, na bursztynowo - dwa ekrany pod dwoma gestami
// mylily sie ze soba, a jeden z nich nie chcial dzialac.
const VIEW_LOG = 8
const VIEW_FIX = 9
// Ćwiczenia po treningu: tonaż, kropki serii, pominięte na bursztynowo.
// Pod podsumowaniem, przeciągnięciem w górę albo w dół - kierunek nie ma
// znaczenia, bo innego ekranu przy podsumowaniu już nie ma. Gest tylko
// w jedną stronę trafiał raz na kilka prób: w karuzeli palec w górę
// prowadzi niżej, a tutaj lista leżała pod gestem odwrotnym.
const VIEW_TONS = 10
// Reczny wybor ciezaru: dotkniecie liczby na edycji i w poprawce serii.
const VIEW_WEIGHT = 11

// Kolka wyboru ciezaru. Koncowka co 0,05 kg, czyli dwadziescia na kilogram.
const KOLKO_MAX_KG = 300
const KOLKO_ULAMKI = 20
// Tyle pikseli palca na jedna wartosc.
const KOLKO_PX = 24
// Dalej niz tyle wartosci jednym ruchem kilogramy ida trzy razy szybciej -
// inaczej z 35 na 80 kg to piec ruchow przez cala tarcze.
const KOLKO_WOLNO = 4
const KOLKO_SZYBKO = 3
// Gest od systemu, gdy ruch palca do kolka nie doszedl.
const KOLKO_GEST = 5
// Tyle po polozeniu palca gest od systemu moze jeszcze nalezec do tego ruchu.
const KOLKO_DOTYK_MS = 1500

/**
 * Dziennik serii: wiersze są przyciskami, więc trafia w nie kciuk.
 *
 * Cztery zamiast sześciu, za to każdy o dwadzieścia sześć pikseli wyższy
 * i o pięć punktów większym pismem. Sześć wierszy po 46 pikseli mieściło
 * wprawdzie całe ćwiczenie naraz, ale czytało się je z nadgarstka jak
 * regulamin, a trafienie w ten właściwy wymagało patrzenia. Czego nie
 * widać od razu, dobiera się gestem w dół - patrz [logFrom].
 *
 * Szerokość 340 przy x=70, a nie 380 przy x=50: przy tej wysokości wiersza
 * rogi górnego wychodziły poza okrąg tarczy i wyglądały na przycięte.
 */
const LOG_ROWS = 4
const LOG_ROW_H = 60
const LOG_ROW_GAP = 62
const LOG_TOP = 126
const LOG_X = 74
const LOG_W = 332
// Kolumny tabeli: numer, ciężar, powtórzenia, zapas - [x, szerokość].
const LOG_COLS = [[74, 44], [118, 138], [256, 70], [326, 80]]
const LOG_NEWEST = 0x0f2238
const RED = 0xff7a7a

/**
 * Początek bloku z ciężarem i powtórzeniami.
 *
 * Blok ma 260 pikseli wysokości, ekran 480 - stąd 110 marginesu z góry
 * i tyle samo z dołu.
 */
// Wiersz ekranu czasu: ikona, liczba, podpis - razem na środku tarczy.
const STAT_ROW_H = 64
const STAT_ICON = 56
const STAT_GAP = 14
const STAT_NUM_SIZE = 36
const STAT_LABEL_SIZE = 18
// Przesunięcie palca, od którego dotyk na przycisku jest gestem, a nie
// naciśnięciem. Mniej niż szerokość opuszki - żeby drgnięcie przy
// naciskaniu nie zmieniało ekranu.
const SWIPE_PX = 36
// Ten sam ruch palca potrafi przyjść dwa razy: z przycisku, na którym się
// zaczął, i od systemu. Drugi w tym oknie jest połykany.
const GEST_DEDUP_MS = 450
// Po geście z przycisku jego naciśnięcie nie może się już wykonać.
const ZJAZD_MS = 300
// Dotknięcie pola (wiersz dziennika, odliczanie przerwy) czeka chwilę,
// zanim zadziała. Przesunięcie zaczęte na wierszu dziennika przychodziło
// od systemu jako gest dopiero po podniesieniu palca - a wtedy wiersz
// zdążył już otworzyć poprawkę, która migała, zanim gest zabrał ekran
// główny. Gest w tym czasie odwołuje dotknięcie.
const KLIK_ZWLOKA_MS = 190
// Dotknięcie tuż po geście to koniec tego samego ruchu palca.
const KLIK_PO_GESCIE_MS = 250
const EDIT_TOP = 108
const EDIT_CARD_H = 124
const EDIT_CARD_GAP = 16
const CARD_COLOR = 0x11161a
const TEAL = 0x37d6c0
// Strefy na łuku u góry ekranu tętna: od 10 do 2 godziny, w kątach ARC
// (zero na trzeciej, zgodnie ze wskazówkami).
const ZONE_ARC_FROM = -152
const ZONE_ARC_STEP = 24.8
const HEART_NUM_SIZE = 96
const HEART_DIGIT_W = 53

// Tyle nazw mieści się na ekranie braków; reszta idzie w "i jeszcze N".
const TON_ROWS = 6
// Kropki serii pod nazwą ćwiczenia: tyle, ile serii w planie (albo więcej,
// gdy dołożono), ale nie więcej niż się zmieści pod nazwą.
const TON_DOTS = 10
const TON_TOP = 98
const TON_GAP = 50

/**
 * Pionowa karuzela, jak w natywnym treningu siłowym: seria, czas, tętno.
 * Lewo i prawo zostaje na tym, co zmienia trening - edycję i sterowanie.
 */
const COLUMN = [VIEW_SETS, VIEW_STATS, VIEW_HEART]

// Ekrany stawiane dopiero przy pierwszym uzyciu - patrz [zbuduj]. Ekran
// serii, pierscien, komunikat i godzina powstaja od razu.
const BUDOWA = {
  pauza: 'budujPauze',
  [VIEW_STATS]: 'budujCzas',
  [VIEW_HEART]: 'budujTetno',
  [VIEW_EDIT]: 'budujEdycje',
  [VIEW_DONE]: 'budujPodsumowanie',
  [VIEW_LOG]: 'budujDziennik',
  [VIEW_FIX]: 'budujPoprawke',
  [VIEW_WEIGHT]: 'budujCiezar',
  [VIEW_TONS]: 'budujTonaz',
  [VIEW_CONTROL]: 'budujSterowanie',
  [VIEW_START]: 'budujStart'
}
// Te stawiamy w ciszy po starcie: gest w gore i w dol z ekranu serii.
// Reszta jest malo uzywana albo mala i powstaje, gdy jest potrzebna.
const BUDOWA_W_CISZY = [VIEW_STATS, VIEW_HEART, VIEW_LOG]
// Odstep prob budowy w ciszy. Inny niz zegary zapisu (ZAPIS_MS), zeby
// sprawdzenia, ktore puszczaja zapis, nie stawialy przy okazji ekranow.
const BUDOWA_MS = 450

// Znacznik ciszy po drugiej stronie, odrozniany od zwyklego bledu.
const TIMEOUT = 'timeout'

const PHASE_SET = 'set'
const PHASE_REST = 'rest'

// Wykres tętna: tyle słupków mieści się w okręgu na wysokości podstawy.
const BARS = 24
const BAR_W = 8
const BAR_GAP = 4
const BAR_X0 = 98
const BAR_BASE = 352
const BAR_MAX_H = 92
const BAR_EVERY_MS = 5000

// Przejscie miedzy widokami: animuje je system, nie pętla w JS.
// Tętno: rozmiar liczby i przybliżona szerokość cyfry w tym foncie.
// Szerokości tekstu nie da się tu zmierzyć, więc serce ustawiamy
// z wyliczenia - pomyłka przesuwa odstęp, nie samą liczbę.
const HR_SIZE = 64
const HR_DIGIT_W = 35
const HR_GAP = 12
const HR_ICON_W = 44

// Wibracja trwa sekunde, wiec blokujemy na troche dluzej.
// Nazwa ćwiczenia: pole, przybliżona szerokość znaku i postój na końcach
// przewijania, żeby dało się przeczytać początek i koniec.
const NAME_X = 100
const NAME_Y = 132
const NAME_H = 34
const NAME_BOX_W = 280
// Rozmiar pisma nazwy - potrzebny też do zmierzenia jej szerokości.
const NAME_SIZE = 21
// Zapasowa miara, gdy system nie umie zmierzyć napisu. Z grubsza i w górę,
// bo lepiej przewinąć nazwę, która by się zmieściła, niż uciąć tę, która nie.
const NAME_CHAR_W = 11
const NAME_HOLD_MS = 1100

// Ile czekamy na telefon, zanim uznamy, że nikt nie słucha. Droga wiedzie
// przez Bluetooth, więc sekunda to za mało, a dwadzieścia to już wiszenie.
// Ekran świeci długo, bo przerwa między seriami bywa trzyminutowa.
const BRIGHT_MS = 600000

// Klucz w pamięci zegarka. Jeden, bo i stan jest jeden.
const UNITS_KEY = 'gymbro-units'
// Kolejka ma wlasny klucz, nie wspolny ze stanem sesji: zakonczenie treningu
// czysci stan, a to, co jeszcze nie dojechalo do telefonu, ma przezyc.
const OUTBOX_KEY = 'gymbro-outbox'
// Ciezkie rzeczy osobno: wykres tetna rosnie przez caly trening, a plan
// jednostki niesie drabinki ciezarow dla kazdego cwiczenia. Trzymane razem
// z postepem zapisywaly sie przy kazdym nacisnieciu przycisku, a zapis do
// pamieci trwalej na zegarku to zapis do pliku - stad klejace sie przyciski.
const HEAVY_KEY = 'gymbro-session-big'
const STORE_KEY = 'session'
// Ile polecen telefon odrzucil od poczatku ostatniego treningu. Osobny klucz,
// bo musi przezyc koniec treningu - zaleglosc dojezdza zwykle juz po nim.
const REJ_KEY = 'gymbro-rejected'
// Treningi zakonczone tutaj, ktorych telefon nie policzyl jeszcze w kolejnosci.
const KONCE_KEY = 'gymbro-konce'

// Slady po zniknieciu aplikacji w trakcie treningu, czekajace na telefon.
const TRACE_KEY = 'gymbro-trace'
// Wiecej i tak nikt nie przeczyta, a kazdy wpis to zapis pliku.
const TRACE_MAX = 10
const TRACE_ZNAKOW = 500
// Slad idzie chwile po tym, jak telefon sie odezwal, nigdy pod palcem.
const TRACE_MS = 1500
// Znikniecie tak krotko po klawiszu domowym to wyjscie, nie awaria.
const DOMOWY_MS = 3000
const NAZWY_WIDOKOW = {
  [VIEW_SETS]: 'serie', [VIEW_EDIT]: 'edycja', [VIEW_DONE]: 'podsumowanie',
  [VIEW_CONTROL]: 'sterowanie', [VIEW_START]: 'wybór', [VIEW_STATS]: 'czas',
  [VIEW_HEART]: 'tętno', [VIEW_LOG]: 'dziennik', [VIEW_FIX]: 'poprawka',
  [VIEW_TONS]: 'ćwiczenia', [VIEW_WEIGHT]: 'ciężar'
}

const REQUEST_TIMEOUT_MS = 8000
// Ponawianie wysylki: od pieciu sekund, z podwajaniem, do pietnastu. Pilot na
// telefonie wstaje po kilku sekundach, a otwarcie samego Zepp nie daje
// zegarkowi zadnego znaku - dluzszy odstep trzymal serie na zegarku dlugo po
// tym, jak telefon znow sluchal. Poza treningiem bylo to do dwoch minut
// i zaleglosc po treningu wygladala na zacieta. Przy pustej kolejce nie
// ponawia sie nic.
const DRAIN_MIN_MS = 5000
const DRAIN_MAX_MS = 15000
// Po ilu godzinach trening i niewyslane polecenia sa juz nieaktualne.
// Ta sama granica, ktora telefon stosuje do porzuconych sesji: po niej
// zamyka je na ostatniej serii, wiec dosylanie czegokolwiek nie ma sensu.
// Bez tej granicy zegarek wskrzeszal trening sprzed dni, a zalegle START
// zakladalo na telefonie pusta sesje-widmo.
const STALE_AFTER_MS = 8 * 3600000
// Po ilu milisekundach od prosby zapisujemy stan. Dluzej niz przejscie
// miedzy ekranami: zapis do pliku potrafi zjesc pierwsze klatki animacji,
// a wtedy zaslona stoi i widac czarny ekran.
const ZAPIS_MS = 350
// Ile czeka uzbrojony przycisk kasowania, zanim sam sie wycofa.
// Ile po ostatniej serii planu czekamy na zapas, zanim pokaze sie
// podsumowanie. Wybor zapasu przechodzi do podsumowania od razu.
const KONIEC_MS = 4000
// Zapis do pamieci czeka, az palec da spokoj. 350 ms po kliknieciu to
// akurat chwila, w ktorej przychodzi nastepne - plus, minus, zapas po serii -
// i wtedy to ono czekalo na zapis pliku.
const CISZA_MS = 1200
// Ile polecen z kolejki leci jedna paczka. Po treningu bez lacznosci w kolejce
// stoi ich kilkadziesiat, a kazda runda przez Bluetooth to sekunda.
const PACZKA = 15
// Ile ciszy po ostatnim dotyku, zanim polecenie pojdzie do telefonu. Dluzej niz
// CISZA_MS, bo po serii zwykle pada jeszcze zapas - wtedy oba ida jednym
// poleceniem, a Bluetooth nie pracuje w chwili, w ktorej palec jest na ekranie.
const WYSYLKA_MS = 2500
// Najdluzej tyle wysylka czeka na cisze, liczac od pierwszego odlozenia przez
// dotyk. Kazdy dotyk zaczyna cisze od nowa, wiec klikanie plusa przy ciezarze
// odkladalo serie bez konca. Liczone od odlozenia, nie od wieku polecenia:
// zaleglosc z czasu bez lacznosci jest zawsze stara i jej ponowienia szlyby
// wtedy w srodek klikania.
const WYSYLKA_MAX_MS = 5000
// Ile numerow potwierdzonych serii pamietamy - tyle, ile da sie jeszcze
// poprawic albo opisac zapasem z ekranu, ktory je pokazuje.
const ACKED_MAX = 40

// Pierścień serii na krawędzi tarczy. Odcinków tyle, ile serii, najwyżej
// dziesięć - więcej i tak nie da się odróżnić na obwodzie. Kąt 0 to
// godzina trzecia, rośnie zgodnie z ruchem wskazówek, więc góra to -90.
const RING_MAX = 10
const RING_XY = 7
const RING_WH = 466
const RING_LINE = 12
const RING_GAP_DEG = 4
const RING_DONE = 0x37d6c0
const RING_TODO = 0x2a3036
// Napis w pigułce ciężaru: szerokość pola i pismo od największego. Mniejsze
// idzie dopiero wtedy, gdy większym napis się nie mieści.
const LOAD_W = 200
const LOAD_SIZES = [21, 18, 15]
// Przycisk serii na środku i strzałki na bokach tarczy.
const COUNT_SIZE = 62
const SIDE_COLOR = 0x1c2024
// Tło kafelka podsumowania: ciemniejsze od przycisku powrotu, żeby
// kafelek nie wyglądał na coś do naciśnięcia.
// Łuk przerwy ubywa krokami po pół stopnia, czyli około 2 px na krawędzi
// tarczy. Krok co stopień było widać jako ucinanie, a ćwierć stopnia kosztowała
// 26 tysięcy zegarów i zapisów na godzinę treningu - ponad cztery piąte całej
// pracy strony, jednego z podejrzanych o zniknięcie aplikacji 9.12.
const LUK_KROK_DEG = 0.5
// Najkrótszy odstęp kroków: ok. 15 na sekundę. Częściej oko nie rozróżni,
// a każdy krok to zapis do widgetu w wątku, którego potrzebują przyciski.
const LUK_MIN_MS = 66

// Rząd przycisków zapasu powtórzeń. Mieści się w okręgu na tej wysokości.
const RIR_X0 = 88
const RIR_Y = 330
const RIR_W = 70
const RIR_H = 70
const RIR_GAP = 8

// Najdluzsza przerwa miedzy probkami, jaka jeszcze doliczamy do spalania.
const BURN_MAX_GAP_MS = 30000

const BUZZ_GUARD_MS = 1200
// Para impulsów zapisu serii: każdy trwa tyle, a między nimi przerwa -
// dość długa, żeby się nie zlały, i dość krótka, żeby czuć je jako parę.
// Krótkie stuknięcia (SHORT_STRONG) były za delikatne w dłoni; ciągły
// tryb ucięty po 300 ms czuć wyraźniej. Mocy wprost ustawić się nie da -
// Zepp OS daje tylko gotowe tryby - więc mocniej znaczy tu dłużej.
const BUZZ_PULS_MS = 300
const BUZZ_PARA_MS = 180

/**
 * Pilot treningu.
 *
 * Obsługa sprowadza się do jednego przycisku, naprzemiennie: koniec serii
 * zaczyna przerwę, koniec przerwy zaczyna kolejną serię. Zegar na środku
 * pokazuje, jak długo trwa to, co akurat robisz. Dzięki temu w trakcie
 * ćwiczenia nie trzeba patrzeć na ekran ani w niego celować.
 *
 * Zasady, które wyszły z używania tego na siłowni:
 *
 * **Ekran reaguje od razu**, bez czekania na telefon - licznik podbija się
 * lokalnie, żądanie leci w tle.
 *
 * **Niepotwierdzone serie liczone są osobno**, inaczej odpowiedź na starsze
 * żądanie cofa licznik.
 *
 * **Rysuje się tylko widoczny ekran** - przerysowywanie wszystkiego przy
 * każdym powtórzeniu było widocznie wolne.
 *
 * Układ mieści się w okręgu: przy promieniu 240 element na wysokości y ma do
 * dyspozycji sqrt(240^2 - (y-240)^2) w każdą stronę od środka.
 */
Page({
  state: {
    view: VIEW_SETS,
    data: null,
    index: 0,
    weight: 0,
    reps: 0,
    hr: 0,
    hrLog: [],
    phase: PHASE_SET,
    phaseSince: Date.now(),
    sessionSec: 0,
    sessionAt: Date.now(),
    kcalBase: null,
    kcal: 0,
    message: null,
    built: false,
    wasComplete: false,
    firstState: true,
    units: null,
    program: '',
    sessionId: null,
    hrMin: 0,
    hrMax: 0,
    hrSum: 0,
    hrCnt: 0,
    kcalSeen: false,
    kcalFail: false,
    kcalTotal: 0,
    burn: null,
    burnKcal: 0,
    burnAt: 0,
    nextUnit: null,
    fix: null,
    // Czy przycisk kasowania czeka na potwierdzenie.
    fixConfirm: false,
    rirFor: null,
    /** Pierwsza widoczna seria w dzienniku - patrz [logFrom]. */
    logAt: 0,
    editedFor: null,
    zones: null,
    // Wstrzymanie trzymamy lokalnie. null znaczy "co powie telefon";
    // true/false to nasza decyzja, która czeka na potwierdzenie.
    pausedLocal: null,
    // Chwila wstrzymania na zegarku - stoi od niej seria albo przerwa.
    pauzaOd: null,
    // Czy trening wstrzymało wejście na podsumowanie - patrz [pauzaPodsumowania].
    pauzaPodsumowania: false,
    // Polecenia, które muszą dojść do telefonu. Trening ma iść dalej
    // także bez łączności, a to, co się w nim wydarzyło, ma dojechać
    // samo, kiedy połączenie wróci.
    outbox: [],
    offline: false,
    // Znacznik sesji zalozonej tutaj, bez telefonu. null, gdy sesja jest
    // telefonu albo gdy ten juz nadal jej swoj numer.
    localId: null,
    startedAt: 0,
    // Numery serii nadane przez telefon, po znaczniku polecenia SET. Z tego
    // zapas i poprawka trafiaja w te serie, ktora pokazuje ekran, nawet gdy
    // zegarek poznal jej numer dopiero po fakcie.
    acked: {},
    // Ile polecen czekalo w kolejce ostatnio. Z tego bierze sie pojedyncza
    // wibracja w chwili, gdy wszystko wreszcie dojechalo do telefonu.
    syncWas: 0,
    // Czy ostatnia kolejka doszla do konca - stad napis 'Wyslane'.
    syncDone: false,
    // Polecenia odrzucone przez telefon od startu ostatniego treningu.
    odrzucone: 0
  },

  onInit() {
    // Ekran gaśnie - aplikacja ginie. System daje jej dziesięć sekund
    // i wraca na tarczę, więc samo wydłużenie podświetlenia nie wystarcza:
    // po opuszczeniu ręki trening znikał i trzeba go było otwierać od nowa.
    //
    // Trzy rzeczy naraz: świeć długo, nie gaś przy opuszczeniu nadgarstka,
    // a gdyby mimo to zgasło - wróć na tę samą stronę po obudzeniu zegarka.
    // To ostatnie jest ponownym uruchomieniem, nie wznowieniem, dlatego
    // stan trzymamy w pamięci trwałej i odtwarzamy go w [restore].
    setPageBrightTime({ brightTime: BRIGHT_MS })
    try { setWakeUpRelaunch({ relaunch: true }) } catch (e) {}
    try { pauseDropWristScreenOff({ duration: 0 }) } catch (e) {}

    try {
      this.store = new LocalStorage()
    } catch (e) {
      this.store = null
    }
    try {
      this.vibrator = new Vibrator()
    } catch (e) {
      this.vibrator = null
    }
  },

  // ---- Pamięć między uruchomieniami -------------------------------------

  /**
   * To, czego telefon o nas nie wie.
   *
   * Które ćwiczenie oglądasz, co pominąłeś, czy trwa przerwa, przebieg
   * tętna - telefon zna tylko zapisane serie. Po zgaszeniu ekranu aplikacja
   * startuje od zera, więc bez tego wracała na pierwsze ćwiczenie i gubiła
   * pominięcia, co wyglądało jak cofnięcie się treningu.
   *
   * Zapis jest przywiązany do numeru sesji: stan po cudzym treningu byłby
   * gorszy niż jego brak.
   */
  /**
   * Plan zapamietany na pozniej.
   *
   * Osobno od stanu treningu, bo potrzebny jest zanim jakikolwiek trening
   * sie zacznie - to z niego zegarek buduje sesje, gdy telefonu nie ma
   * w zasiegu. Odswiezany przy kazdej udanej odpowiedzi, wiec jest tak
   * swiezy, jak ostatnie polaczenie.
   */
  rememberUnits() {
    if (!this.store) return
    try {
      const tekst = JSON.stringify({
        program: this.state.program,
        units: this.state.units,
        kolejnosc: this.state.kolejnosc || null,
        // Wspolczynniki spalania i progi tetna lezaly dotad wylacznie w
        // zapisie sesji, a ten jest czyszczony na koncu treningu. Nastepny
        // trening bez lacznosci zaczynal wiec bez nich i kalorie staly na
        // kresce przez cale godziny. Licza sie dla kazdej sesji, nie dla
        // jednej, wiec ich miejsce jest tutaj.
        burn: this.state.burn,
        zones: this.state.zones,
        // Skrot listy od telefonu - z nim pytanie o jednostki po restarcie
        // tez moze skonczyc sie samym "bez zmian".
        v: this.state.unitsV || null
      })
      // Lista jednostek niesie plany z drabinkami - kilkanascie kilobajtow.
      // Odswiezana co chwile na ekranie wyboru, zapisywala sie za kazdym
      // razem do pliku, choc prawie zawsze byla ta sama. Telefon odpowiada
      // teraz na taka liste samym "bez zmian", wiec tu trafia tylko zmieniona.
      if (tekst === this.store.getItem(UNITS_KEY)) return
      this.store.setItem(UNITS_KEY, tekst)
    } catch (e) {
      this.store = null
    }
  },

  /** Plan z pamieci. Zwraca, czy sie udalo. */
  restoreUnits() {
    if (!this.store) return false
    let zapis = null
    try {
      const raw = this.store.getItem(UNITS_KEY)
      if (raw) zapis = JSON.parse(raw)
    } catch (e) {
      return false
    }
    const units = (zapis && zapis.units) || []
    if (!units.length) return false
    this.state.program = (zapis && zapis.program) || ''
    this.state.units = units
    this.state.kolejnosc = zapis.kolejnosc || null
    if (zapis.v) this.state.unitsV = zapis.v
    if (!this.state.burn && zapis.burn && zapis.burn.k1) this.state.burn = zapis.burn
    if (!this.state.zones && zapis.zones && zapis.zones.max) this.state.zones = zapis.zones
    const kolejna = units.filter((u) => u.next)[0]
    if (kolejna) this.state.nextUnit = kolejna.name
    this.przeliczKolejna()
    return true
  },

  rememberOutbox() {
    this.kolejkaBrudna = true
    this.planujZapisKolejki()
  },

  planujZapisKolejki() {
    if (this.kolejkaTimer) return
    this.kolejkaTimer = this.zegar('zapis kolejki', () => {
      this.kolejkaTimer = null
      if (this.zajeteRysowaniem()) {
        this.planujZapisKolejki()
        return
      }
      if (this.kolejkaBrudna) this.rememberOutboxNow()
    }, ZAPIS_MS)
  },

  rememberOutboxNow() {
    this.kolejkaBrudna = false
    if (!this.store) return
    try {
      this.store.setItem(OUTBOX_KEY, JSON.stringify(this.state.outbox || []))
      if (this.odrzuconeBrudne) {
        this.odrzuconeBrudne = false
        this.store.setItem(REJ_KEY, String(this.state.odrzucone || 0))
      }
    } catch (e) {
      this.store = null
    }
  },

  restoreRejected() {
    if (!this.store) return
    try {
      const n = Number(this.store.getItem(REJ_KEY) || 0)
      this.state.odrzucone = isFinite(n) && n > 0 ? n : 0
    } catch (e) {}
  },

  /**
   * Telefon odmowil polecenia - ono wypada z kolejki, ale nie po cichu.
   *
   * Dotad odmowa tylko podbijala licznik, ktorego nikt nie czytal, a po
   * oproznieniu kolejki zegarek wibrowal "wszystko dojechalo". Seria, ktora
   * nigdy nie trafila do bazy, wygladala tak samo jak ta, ktora trafila.
   */
  odrzuc() {
    this.state.odrzucone = (this.state.odrzucone || 0) + 1
    this.odrzuconeBrudne = true
  },

  /** Napis o odmowach albo pusty, gdy ich nie bylo. */
  odrzuconeText() {
    const n = this.state.odrzucone || 0
    return n ? 'Telefon odrzucił: ' + n : ''
  },

  restoreOutbox() {
    if (!this.store) return
    try {
      const raw = this.store.getItem(OUTBOX_KEY)
      const lista = raw ? JSON.parse(raw) : []
      // Zalegla kolejka NIE jest wyrzucana. Wczesniej odpadalo z niej
      // wszystko starsze niz osiem godzin i wlasnie tak przepadl caly
      // trening: telefon lezal bez lacznosci, a nad ranem zegarek wyrzucil
      // jedyny zapis tamtych serii. Baza na telefonie jest jedyna kopia
      // historii, wiec zaleglosc dojezdza niezaleznie od tego, ile czekala.
      //
      // Zostaje tylko jedno: trening bez zakonczenia, ktory lezy w kolejce
      // od osmiu godzin, jest treningiem porzuconym. Dopisujemy mu koniec
      // na godzinie ostatniego polecenia - dokladnie tak, jak robi to
      // telefon z porzucona sesja - bo inaczej dojechalby jako trwajacy
      // i zaslonilby ekran nastepnego dnia.
      //
      // Liczy sie ostatni START i to, co po nim. Dotad wystarczal jakikolwiek
      // FINISH w kolejce: przy dwoch treningach bez lacznosci, z ktorych drugi
      // porzucono, koniec pierwszego "zamykal" i drugi - ten dojezdzal na
      // telefon jako zalegly START bez konca, czyli trening trwajacy zero minut.
      const teraz = Date.now()
      let kolejka = lista || []
      let iStart = -1
      kolejka.forEach((x, i) => { if (x && x.m === 'START') iStart = i })
      const start = iStart >= 0 ? kolejka[iStart] : null
      const zamkniety = !!start && kolejka.slice(iStart + 1).some((x) => x && x.m === 'FINISH')
      const odStartu = start ? (start.at || (start.p && start.p.startedAt) || teraz) : teraz
      if (start && !zamkniety && teraz - odStartu >= STALE_AFTER_MS) {
        const ostatnie = kolejka[kolejka.length - 1]
        const kiedy = ostatnie.at || odStartu
        const koniec = {
          m: 'FINISH',
          p: { endedAt: kiedy },
          cid: 'late-' + odStartu,
          at: kiedy
        }
        if (ostatnie.p && ostatnie.p.sid) koniec.p.sid = ostatnie.p.sid
        // Jak zwykle zakonczenie: po nim zegarek wie, ktora jednostka jest zrobiona.
        if (start.p && start.p.planId) koniec.p.planId = start.p.planId
        if (koniec.p.planId && kolejka.slice(iStart + 1).some((x) => x && x.m === 'SET')) {
          const lid = String((start.p && start.p.localId) || koniec.p.sid || '')
          this.dopiszKoniec({ id: koniec.p.planId, at: odStartu, lid: lid, sid: String(koniec.p.sid || lid) })
        }
        koniec.p.cid = koniec.cid
        kolejka = kolejka.concat([koniec])
      }
      // Bez powtorek. Kolejka lezala dotad takze w zapisie sesji i po kazdym
      // zgasnieciu ekranu oba zapisy skladaly sie w jeden - dwa razy dluzszy.
      // Bez lacznosci rosla tak przy kazdym opuszczeniu nadgarstka: dwadziescia
      // serii robilo sie tysiacem polecen, zapis pliku trwal coraz dluzej,
      // przyciski zaczynaly sie kleic, a na koncu zegarek ubijal aplikacje.
      const razem = this.bezPowtorek(kolejka.concat(this.state.outbox || []))
      this.state.outbox = razem
      if (razem.length !== (lista || []).length) this.rememberOutbox()
    } catch (e) {}
  },

  /** Kolejka bez polecen o tym samym znaczniku - zostaje pierwsze. */
  bezPowtorek(lista) {
    const byly = {}
    return (lista || []).filter((x) => {
      if (!x || !x.m) return false
      if (!x.cid) return true
      if (byly[x.cid]) return false
      byly[x.cid] = true
      return true
    })
  },

  /**
   * Wykres tetna i plan jednostki.
   *
   * Zapisywane rzadko, bo ciezkie: tetno rosnie przez caly trening, a plan
   * niesie drabinki ciezarow. Zmieniaja sie wolno, wiec nie maja czego
   * szukac przy kazdym nacisnieciu przycisku.
   *
   * Plan trafia tu dla kazdej sesji, nie tylko zalozonej na zegarku. Trening
   * z numerem od telefonu po zgasnieciu ekranu bez lacznosci nie mial skad
   * wrocic - zegarek pokazywal wybor jednostki w srodku treningu, a nowy
   * start z tego ekranu zakladal drugi trening obok trwajacego.
   */
  rememberHeavy() {
    this.ciezkieBrudne = false
    if (!this.store || !this.state.sessionId) return
    try {
      this.store.setItem(HEAVY_KEY, JSON.stringify({
        sessionId: this.state.sessionId,
        hrLog: this.state.hrLog,
        data: this.state.data
      }))
    } catch (e) {
      this.store = null
    }
  },

  /** Prosba o zapis planu i tetna - za chwile, w ciszy, razem z reszta. */
  rememberHeavyLater() {
    this.ciezkieBrudne = true
    this.planujZapis()
  },

  /**
   * Zapis z pamieci jako obiekt; null, gdy go nie ma albo jest nieczytelny.
   *
   * W trakcie [restoreLocal] kazdy klucz czyta sie raz. Powrot do treningu
   * czytal i rozkladal dotad oba zapisy dwa razy - plan z drabinkami to
   * kilkanascie kilobajtow - w chwili, w ktorej podniesiony nadgarstek czeka
   * na pierwszy ekran.
   */
  czytaj(klucz) {
    if (!this.store) return null
    const pod = this.odczyty
    if (pod && Object.prototype.hasOwnProperty.call(pod, klucz)) return pod[klucz]
    let wynik = null
    try {
      const raw = this.store.getItem(klucz)
      wynik = raw ? JSON.parse(raw) : null
    } catch (e) {
      wynik = null
    }
    if (pod) pod[klucz] = wynik
    return wynik
  },

  restoreHeavy(sessionId, zDanymi) {
    if (!this.store || !sessionId) return
    const zapis = this.czytaj(HEAVY_KEY)
    if (!zapis || zapis.sessionId !== sessionId) return
    this.state.hrLog = zapis.hrLog || []
    if (zDanymi && zapis.data && zapis.data.exercises) this.state.data = zapis.data
  },

  /** Czy w pamieci lezy plan tej sesji - bez niego nie ma czego pokazac. */
  maPlan(sessionId) {
    if (!this.store || !sessionId) return false
    const zapis = this.czytaj(HEAVY_KEY)
    return !!(zapis && zapis.sessionId === sessionId && zapis.data &&
      (zapis.data.exercises || []).length)
  },

  /**
   * Prosba o zapis stanu - wykonana za chwile, nie tu.
   *
   * Zapis do pamieci trwalej to zapis do pliku i nie ma go po co robic
   * w uchwycie przycisku. Kilka prosb pod rzad sklada sie w jeden zapis,
   * bo i tak liczy sie tylko stan koncowy.
   */
  remember() {
    this.pamiecBrudna = true
    this.planujZapis()
  },

  /** Zapis za chwilę, i nigdy pod palcem. */
  planujZapis() {
    if (this.pamiecTimer) return
    this.pamiecTimer = this.zegar('zapis stanu', () => {
      this.pamiecTimer = null
      if (this.zajeteRysowaniem()) {
        this.planujZapis()
        return
      }
      if (this.pamiecBrudna) this.rememberNow()
      if (this.ciezkieBrudne) this.rememberHeavy()
    }, ZAPIS_MS)
  },

  /**
   * Czy palec wlasnie pracuje i nie wolno mu zabierac watku.
   *
   * Dotad liczylo sie tylko to, czy cos sie animuje. Ale zapis pliku
   * puszczony 350 ms po kliknieciu trafial akurat w nastepne klikniecie -
   * drugi plus, zapas zaraz po serii - i to ono czekalo, az plik sie zapisze.
   */
  zajeteRysowaniem() {
    return !!(this.ostatniDotyk && Date.now() - this.ostatniDotyk < CISZA_MS)
  },

  /** Slad, ze palec cos zrobil - od tej chwili liczy sie cisza. */
  dotyk() {
    this.ostatniDotyk = Date.now()
  },

  rememberNow() {
    this.pamiecBrudna = false
    if (!this.store || !this.state.sessionId) return
    try {
      this.store.setItem(STORE_KEY, JSON.stringify({
        sessionId: this.state.sessionId,
        index: this.state.index,
        phase: this.state.phase,
        phaseSince: this.state.phaseSince,
        hrMin: this.state.hrMin,
        hrMax: this.state.hrMax,
        hrSum: this.state.hrSum,
        hrCnt: this.state.hrCnt,
        kcalBase: this.state.kcalBase,
        burnKcal: this.state.burnKcal,
        // Współczynniki spalania, nie tylko sam licznik. Przychodzą
        // wyłącznie z telefonu, a zgaszenie ekranu ubija mini-aplikację -
        // bez nich [addBurn] wychodziło na pierwszej linijce i kalorie
        // stały aż do następnej odpowiedzi. Z telefonem w szatni: cały trening.
        burn: this.state.burn,
        kcalSeen: this.state.kcalSeen,
        // Kolejki tu nie ma. Leżała dotąd i tutaj, i pod własnym kluczem,
        // a po restarcie obie kopie się sumowały - patrz [restoreOutbox].
        // Serie niepotwierdzone wynikają z kolejki, więc też ich tu nie ma.
        acked: this.state.acked,
        // Pytanie o zapas dotyczy serii sprzed chwili. Przerwa przeżywa
        // zgaszenie ekranu, więc pytanie musi przeżyć razem z nią.
        rirFor: this.state.rirFor,
        // Liczby ustawione na ekranie serii, o ile ktos je tam przytrzymal -
        // patrz [trzymajEkran]. Bez tego restart strony oddawal je telefonowi.
        pin: this.state.editedFor
          ? { ex: this.state.editedFor, weight: this.state.weight, reps: this.state.reps }
          : null,
        wasComplete: this.state.wasComplete,
        pausedLocal: this.state.pausedLocal,
        pauzaOd: this.state.pauzaOd,
        pauzaPodsumowania: this.state.pauzaPodsumowania,
        localId: this.state.localId,
        planId: this.state.planId,
        startedAt: this.state.startedAt,
        sessionSec: this.state.sessionSec,
        sessionAt: this.state.sessionAt,
        // Slad zycia: gdy nastepne uruchomienie zastanie go bez [koniec],
        // aplikacja zginela, a nie zostala zamknieta - patrz [zauwazSlad].
        // Jedzie w tym samym zapisie, wiec nic nie kosztuje.
        slad: {
          od: this.zyjeOd, at: Date.now(), koniec: !!this.konczy,
          domowy: this.domowyAt || 0, klawisz: this.ostatniKlawisz || '',
          widok: this.state.view, kolejka: this.czeka()
        }
      }))
    } catch (e) {
      this.store = null
    }
  },

  /**
   * Powrót do treningu wyłącznie z własnej pamięci, bez pytania telefonu.
   *
   * Dotąd tylko dla treningu założonego na zegarku. Trening, który zdążył
   * dostać numer od telefonu, po zgaśnięciu ekranu bez łączności nie wracał:
   * zegarek czekał osiem sekund na odpowiedź, a potem pokazywał wybór
   * jednostki - w środku treningu. Start z tego ekranu zakładał drugi trening
   * obok trwającego i serie rozjeżdżały się między nimi.
   */
  restoreLocal() {
    if (!this.store) return false
    // Kazdy zapis czytany raz na caly powrot - patrz [czytaj].
    this.odczyty = {}
    try {
      return this.restoreLocalZOdczytow()
    } finally {
      this.odczyty = null
    }
  },

  restoreLocalZOdczytow() {
    const zapis = this.czytaj(STORE_KEY)
    if (!zapis || !zapis.sessionId) return false
    this.zauwazSlad(zapis)
    // Trening sprzed wielu godzin to trening zapomniany, nie przerwany.
    // Wskrzeszony pokazywal sie jako "wczesniej rozpoczety" i wysylal
    // polecenia do sesji, ktorej telefon juz dawno nie ma.
    const start = zapis.startedAt || 0
    if (!start || Date.now() - start > STALE_AFTER_MS) {
      if (zapis.localId || start) this.forget()
      return false
    }
    // Bez planu nie ma czego pokazać. Zapis sprzed tej zmiany nie trzymał
    // planu dla treningu z numerem od telefonu - wtedy zostaje telefon.
    if (!this.maPlan(zapis.sessionId)) return false
    this.state.sessionId = zapis.sessionId
    if (!this.restore(zapis.sessionId, true)) return false
    const lista = (this.state.data && this.state.data.exercises) || []
    if (!lista.length) return false
    this.state.firstState = false
    const ex = lista[Math.min(this.state.index, lista.length - 1)]
    if (ex && this.state.editedFor !== ex.id) {
      this.state.weight = ex.weight
      this.state.reps = ex.reps
    }
    return true
  },

  /** Odtworzenie stanu, o ile dotyczy tej samej sesji co odpowiedź telefonu. */
  restore(sessionId, zPlanem) {
    if (!this.store || !sessionId) return false
    const zapis = this.czytaj(STORE_KEY)
    if (!zapis || zapis.sessionId !== sessionId) return false

    this.state.index = zapis.index || 0
    this.state.phase = zapis.phase === PHASE_REST ? PHASE_REST : PHASE_SET
    this.state.phaseSince = zapis.phaseSince || Date.now()
    this.state.hrMin = zapis.hrMin || 0
    this.state.hrMax = zapis.hrMax || 0
    this.state.hrSum = zapis.hrSum || 0
    this.state.hrCnt = zapis.hrCnt || 0
    this.state.kcalBase = zapis.kcalBase === undefined ? null : zapis.kcalBase
    this.state.burnKcal = zapis.burnKcal || 0
    // Tylko dodaje, nigdy nie zabiera: wspolczynniki moga pochodzic z zapisu
    // jednostek, ktory jest trwalszy od zapisu sesji.
    if (zapis.burn && zapis.burn.k1) this.state.burn = zapis.burn
    this.state.kcalSeen = !!zapis.kcalSeen
    this.state.acked = zapis.acked || {}
    this.state.rirFor = zapis.rirFor || null
    if (zapis.pin && zapis.pin.ex) {
      this.state.editedFor = zapis.pin.ex
      this.state.weight = zapis.pin.weight
      this.state.reps = zapis.pin.reps
    }
    this.state.wasComplete = !!zapis.wasComplete
    // Kolejka z zapisu sesji (wersje sprzed tej zmiany) tylko wtedy, gdy
    // wlasnej nie ma. Obie byly kopia tego samego, a zsumowane podwajaly
    // kolejke przy kazdym restarcie - patrz [restoreOutbox].
    if (zapis.outbox && zapis.outbox.length && !(this.state.outbox || []).length) {
      this.state.outbox = this.bezPowtorek(zapis.outbox)
      this.zmienione()
    }
    this.state.localId = zapis.localId || null
    this.state.planId = zapis.planId || null
    this.state.startedAt = zapis.startedAt || 0
    this.restoreHeavy(sessionId, zPlanem)
    const p = zapis.pausedLocal
    this.state.pausedLocal = (p === true || p === false) ? p : null
    this.state.pauzaOd = zapis.pauzaOd || null
    this.state.pauzaPodsumowania = !!zapis.pauzaPodsumowania
    // Czas treningu po restarcie. Gdy wstrzymanie jeszcze nie doszło do
    // telefonu, jego sekundy są nieaktualne. Przy sesji odtwarzanej z własnej
    // pamięci telefon nie odezwał się wcale, więc nasze są jedyne.
    if (this.state.pausedLocal !== null || this.state.localId || zPlanem) {
      this.state.sessionSec = zapis.sessionSec || 0
      this.state.sessionAt = zapis.sessionAt || Date.now()
    }
    this.zmienione()
    return true
  },

  // ---- Slad po zniknieciu aplikacji ---------------------------------------
  //
  // 9.12 aplikacja zniknela z zegarka w srodku przysiadow i nie zostalo po tym
  // nic: zegarek nie pokazuje bledow, a telefon widzi tylko cisze. Zegarek
  // zapisuje wiec, kiedy wstal i kiedy ostatnio zyl, a nastepne uruchomienie
  // sprawdza, czy poprzednie sie pozegnalo. Wpis laduje w awarie.txt telefonu.

  /** Poprzednie uruchomienie skonczylo sie w trakcie treningu - jak? */
  zauwazSlad(zapis) {
    const s = zapis.slad
    if (!s || !s.od) return
    this.wczytajSlady()
    // Ten sam zapis widziany drugi raz: aplikacja zginela, zanim zdazyla
    // zapisac nowy. Jeden wpis wystarczy.
    if (this.slady.od === s.od) return
    this.slady.od = s.od
    const domowy = !!s.domowy && s.at - s.domowy < DOMOWY_MS
    const lista = ((this.czytaj(HEAVY_KEY) || {}).data || {}).exercises || []
    this.dopiszSlad((s.koniec || domowy ? 'wyjście' : 'awaria') +
      ', chodziła ' + Math.round((s.at - s.od) / 60000) + ' min' +
      ', ostatnio żyła ' + this.godzina(s.at) + ', wróciła ' + this.godzina(Date.now()) +
      ', ekran ' + (NAZWY_WIDOKOW[s.widok] || s.widok) +
      ', ' + (zapis.pausedLocal ? 'wstrzymany' : zapis.phase === PHASE_REST ? 'przerwa' : 'seria') +
      ', ćwiczenie ' + ((zapis.index || 0) + 1) + (lista.length ? ' z ' + lista.length : '') +
      ', kolejka ' + (s.kolejka || 0) +
      ', ' + (domowy ? 'klawisz domowy' : s.klawisz ? 'ostatni klawisz ' + s.klawisz : 'bez klawisza'))
  },

  godzina(ms) {
    const t = new Date(ms)
    const dwie = (n) => (n < 10 ? '0' : '') + n
    return dwie(t.getHours()) + ':' + dwie(t.getMinutes()) + ':' + dwie(t.getSeconds())
  },

  wczytajSlady() {
    if (this.slady) return
    this.slady = { od: 0, lista: [] }
    if (!this.store) return
    try {
      const z = JSON.parse(this.store.getItem(TRACE_KEY) || 'null')
      if (z && z.lista) this.slady = { od: z.od || 0, lista: z.lista }
    } catch (e) {}
  },

  zapiszSlady() {
    if (!this.store) return
    try { this.store.setItem(TRACE_KEY, JSON.stringify(this.slady)) } catch (e) {}
  },

  /** Do pliku od razu: nastepnej chwili moze juz nie byc. */
  dopiszSlad(tekst) {
    this.wczytajSlady()
    this.slady.lista = this.slady.lista.concat([tekst.slice(0, TRACE_ZNAKOW)]).slice(-TRACE_MAX)
    this.zapiszSlady()
  },

  /**
   * Wysylka sladow, gdy telefon wlasnie sie odezwal.
   *
   * Poza kolejka treningu: slad nie jest seria i nie moze jej blokowac,
   * a telefon sprzed tej zmiany odrzucilby go jak serie - z napisem
   * "Telefon odrzucił: 1" na zegarku. Bez wlasnego ponawiania: telefon i tak
   * odzywa sie przy kazdej serii.
   */
  planujSlady() {
    this.wczytajSlady()
    if (!this.slady.lista.length || this.sladTimer || this.sladLeci) return
    this.sladTimer = this.zegar('slad', () => {
      this.sladTimer = null
      // Najpierw serie. Po nich telefon odezwie sie znowu.
      if (this.draining || this.czeka()) return
      if (this.zajeteRysowaniem()) {
        this.planujSlady()
        return
      }
      this.wyslijSlad()
    }, TRACE_MS)
  },

  wyslijSlad() {
    const tekst = this.slady.lista[0]
    if (!tekst) return
    this.sladLeci = true
    this.ask('TRACE', { text: tekst })
      .then((reply) => {
        this.sladLeci = false
        const data = (reply && reply.data) || reply || {}
        if (data.retry) return
        // Przyjety albo odrzucony - telefon bez tej sciezki nie przyjmie go
        // nigdy, wiec trzymanie wpisu nic by nie dalo.
        this.slady.lista = this.slady.lista.filter((x) => x !== tekst)
        this.zapiszSlady()
        this.planujSlady()
      })
      .catch(() => { this.sladLeci = false })
  },

  /**
   * Wejscie do naszego kodu z zewnatrz: zegar, gest, klawisz, przycisk.
   *
   * Wyjatek, ktory stad wyjdzie, trafia do systemu, a co ten z nim robi,
   * dokumentacja nie mowi - moze wlasnie zamyka aplikacje. Trening ma isc
   * dalej, a po bledzie ma zostac slad.
   */
  pilnuj(gdzie, fn, zamiast) {
    try {
      return fn()
    } catch (e) {
      this.zanotujBlad(gdzie, e)
      return zamiast
    }
  },

  zanotujBlad(gdzie, e) {
    const co = gdzie + ': ' + ((e && e.message) || String(e))
    // Blad w tykaniu zegara wraca co sekunde - zapisujemy go raz.
    this.bledy = this.bledy || {}
    if (this.bledy[co]) return
    this.bledy[co] = true
    const stos = e && e.stack ? String(e.stack).split('\n').slice(0, 4).join(' < ') : ''
    this.dopiszSlad('błąd ' + this.godzina(Date.now()) + ', ' + co + (stos ? ' | ' + stos : ''))
  },

  /** Zegar, z ktorego wyjatek nie wychodzi do systemu. */
  zegar(gdzie, fn, ms) {
    return setTimeout(() => this.pilnuj(gdzie, fn), ms)
  },

  forget() {
    if (!this.store) return
    try { this.store.removeItem(STORE_KEY) } catch (e) {}
    try { this.store.removeItem(HEAVY_KEY) } catch (e) {}
  },

  /**
   * Wszystko, co nalezy do jednego treningu - od zera.
   *
   * Kazda droga do nowego treningu zerowala dotad swoj kawalek: start
   * z zegarka przerwe i kalorie, koniec treningu tetno, odpowiedz bez
   * treningu jeszcze co innego. Trening zaczety na telefonie i przejety bez
   * restartu aplikacji startowal wiec w "przerwie" liczonej od ostatniej
   * serii poprzedniego, z jego kaloriami, godzina startu i pytaniem o zapas.
   *
   * Tozsamosc sesji (numer, znacznik, plan) ustawia ten, kto ja zaklada.
   */
  wyczyscTrening() {
    const s = this.state
    const teraz = Date.now()
    s.index = 0
    s.phase = PHASE_SET
    s.phaseSince = teraz
    s.hrLog = []
    s.hrMin = 0
    s.hrMax = 0
    s.hrSum = 0
    s.hrCnt = 0
    s.kcalBase = null
    s.kcal = 0
    s.burnKcal = 0
    s.burnAt = 0
    s.acked = {}
    s.rirFor = null
    s.editedFor = null
    s.wasComplete = false
    s.firstState = true
    s.pausedLocal = null
    s.pauzaOd = null
    s.pauzaPodsumowania = false
    s.pauseAsk = false
    s.logAt = 0
    s.fix = null
    s.fixConfirm = false
    s.startedAt = 0
    s.sessionSec = 0
    s.sessionAt = teraz
    this.restRang = false
    if (this.koniecTimer) {
      clearTimeout(this.koniecTimer)
      this.koniecTimer = null
    }
  },

  /**
   * Wibracja zdarzeń: jedno ciągłe szarpnięcie. Zapis serii ma swoją,
   * podwójną ([buzzPara]) - to najczęstsze zdarzenie i ma się dać odróżnić
   * od końca przerwy bez patrzenia na ekran.
   *
   * Ma tylko potwierdzić, że coś weszło, przy sztandze w rękach i ekranie
   * poza polem widzenia. Lekkie potwierdzenia pod każdym przyciskiem
   * odpadły: kilka naciśnięć pod rząd zlewało się w serię impulsów i cały
   * sygnał przestawał cokolwiek znaczyć.
   *
   * Blokada sekundy z okładem pilnuje, że dwa zdarzenia blisko siebie nie
   * zrobią z jednego szarpnięcia dwóch - szarpnięcie trwa pełną sekundę,
   * więc kolejne nałożyłoby się na trwające.
   */
  buzz() {
    if (!this.vibrator) return
    const now = Date.now()
    if (this.lastBuzz && now - this.lastBuzz < BUZZ_GUARD_MS) return
    this.lastBuzz = now
    try {
      this.vibrator.start({ mode: VIBRATOR_SCENE_DURATION_LONG })
    } catch (e) {
      this.vibrator = null
    }
  },

  /**
   * Zapis serii i jej start z przerwy: dwa wyraźne impulsy po 300 ms.
   *
   * Ta sama blokada co [buzz] - para liczy się jako jedno zdarzenie, więc
   * zapas wybrany zaraz po serii nie dokłada trzeciego impulsu.
   */
  buzzPara() {
    if (!this.vibrator) return
    const now = Date.now()
    if (this.lastBuzz && now - this.lastBuzz < BUZZ_GUARD_MS) return
    this.lastBuzz = now
    if (this.paraTimer) clearTimeout(this.paraTimer)
    // Cztery kroki: drży, cisza, drży, cisza - każdy na swoim zegarze.
    const kroki = [
      [BUZZ_PULS_MS, () => this.vibrator.start({ mode: VIBRATOR_SCENE_DURATION })],
      [BUZZ_PARA_MS, () => this.vibrator.stop()],
      [BUZZ_PULS_MS, () => this.vibrator.start({ mode: VIBRATOR_SCENE_DURATION })],
      [0, () => this.vibrator.stop()]
    ]
    const krok = (i) => {
      if (!this.vibrator) return
      try {
        kroki[i][1]()
      } catch (e) {
        this.vibrator = null
        return
      }
      if (i + 1 >= kroki.length) return
      this.paraTimer = this.zegar('wibracja', () => {
        this.paraTimer = null
        krok(i + 1)
      }, kroki[i][0])
    }
    krok(0)
  },

  build() {
    this.zyjeOd = Date.now()
    // To, co nie dojechalo przed zgasnieciem ekranu, czeka w pamieci.
    this.restoreKonce()
    this.restoreOutbox()
    this.restoreRejected()
    // Zaleglosc z pamieci tez liczy sie jako "cos czeka": bez tego wibracja
    // po dojechaniu kolejki nalezala sie tylko temu, kto zdazyl zobaczyc, jak
    // rosnie - a przy zaleglosci z nocy nikt tego nie widzial.
    this.state.syncWas = this.czeka()
    // Obsługa gestu jako metoda: woła ją system, ale też przyciski i pola
    // dotyku, na których palec zaczął ruch (patrz [sledzPalec]).
    this.gest = (event) => {
        this.dotyk()
        // Pytanie o wznowienie znika z każdym gestem - machnięcie to "nie".
        if (this.state.pauseAsk) {
          this.zapytajOWznowienie(false)
          return true
        }
        // Pytanie o skasowanie serii tak samo - gest nigdy niczego nie kasuje.
        if (this.state.fixConfirm && this.state.view === VIEW_FIX) {
          this.wycofajUsuwanie()
          return true
        }
        const view = this.state.view
        const col = COLUMN.indexOf(view)

        // Pion przewija karuzelę.
        if (col >= 0 && !this.state.message) {
          if (event === GESTURE_UP && col < COLUMN.length - 1) {
            this.showView(COLUMN[col + 1])
            return true
          }
          if (event === GESTURE_DOWN && col > 0) {
            this.showView(COLUMN[col - 1])
            return true
          }
          // Pod głównym ekranem leży dziennik serii tego ćwiczenia.
          if (event === GESTURE_DOWN && view === VIEW_SETS) {
            // Zawsze od pierwszej serii: wejście w dziennik to pytanie
            // "co dzisiaj zrobiłem", a nie powrót tam, gdzie się skończyło.
            this.state.logAt = 0
            this.showView(VIEW_LOG)
            return true
          }
        }

        // Dziennik i poprawka leżą poza karuzelą, więc ich wyjścia muszą
        // leżeć poza jej blokiem. Zagnieżdżone w środku nie działały wcale:
        // do dziennika dało się wejść, bo wejście wychodzi z ekranu serii,
        // ale wyjścia już nikt nie sprawdzał i ekran był pułapką.
        if (!this.state.message) {
          if (view === VIEW_WEIGHT) {
            if (event === GESTURE_RIGHT) this.zamknijCiezar()
            else if (event !== GESTURE_LEFT) this.gestKolka(event)
            return true
          }
          if (event === GESTURE_UP && view === VIEW_LOG) {
            this.showView(VIEW_SETS)
            return true
          }
          // W dół kolejne serie, a gdy wszystkie się mieszczą - nic.
          // Przed tą linijką gest w dół w dzienniku nie robił nic nigdy.
          if (event === GESTURE_DOWN && view === VIEW_LOG) {
            this.logScroll()
            return true
          }
          // Z poprawki wychodzi się każdym rozsądnym gestem - to ekran
          // doraźny, a nie miejsce w nawigacji.
          if (view === VIEW_FIX) {
            if (event === GESTURE_RIGHT) {
              this.showView(VIEW_SETS)
              return true
            }
            this.showView(VIEW_LOG)
            return true
          }
          if (event === GESTURE_RIGHT && view === VIEW_LOG) {
            this.showView(VIEW_SETS)
            return true
          }
        }

        if (event === GESTURE_LEFT && view === VIEW_SETS) {
          this.showView(VIEW_EDIT)
          return true
        }
        // Ze sterowania wraca się w obie strony. Wcześniej działało tylko
        // w lewo, a gest w prawo szedł do systemu, który zamykał aplikację
        // w środku treningu - wyglądało to jak awaria "nie zawsze", bo
        // zależało od tego, w którą stronę akurat machnął palec.
        if ((event === GESTURE_LEFT || event === GESTURE_RIGHT) && view === VIEW_CONTROL) {
          this.showView(VIEW_SETS)
          return true
        }
        // Z podsumowania w pionie na listę ćwiczeń - w obie strony, patrz
        // [VIEW_TONS]. Z listy każdym gestem poza lewym z powrotem.
        if ((event === GESTURE_UP || event === GESTURE_DOWN) && view === VIEW_DONE) {
          this.showView(VIEW_TONS)
          return true
        }
        if (event !== GESTURE_LEFT && view === VIEW_TONS) {
          this.showView(VIEW_DONE)
          return true
        }
        if (event === GESTURE_RIGHT && (view === VIEW_EDIT || view === VIEW_DONE)) {
          this.showView(VIEW_SETS)
          return true
        }
        // W prawo z głównego ekranu wychodziło z aplikacji. Teraz jest tam
        // sterowanie treningiem, tak jak w natywnym treningu siłowym.
        if (event === GESTURE_RIGHT && view === VIEW_SETS) {
          this.showView(VIEW_CONTROL)
          return true
        }
        // Z ekranu czasu i tętna w prawo wracamy na serie. Wcześniej gest
        // wracał bez obsługi, a wtedy system robi swoje - czyli wychodzi
        // z aplikacji w środku treningu.
        if (event === GESTURE_RIGHT && col > 0) {
          this.showView(VIEW_SETS)
          return true
        }
        // Każdy inny gest w trakcie treningu połykamy. `false` oddaje go
        // systemowi, a ten na geście w prawo wychodzi z aplikacji - tak jak
        // przy klawiszach, wyjście zostaje na klawiszu domowym. Tylko wybór
        // jednostki, zanim cokolwiek się zaczęło, puszcza gest dalej.
        return view !== VIEW_START
    }
    // Po bledzie true, jak dla kazdego gestu w treningu: oddany systemowi
    // zamknalby aplikacje.
    onGesture({ callback: (event) => this.pilnuj('gest', () => this.gestSystemowy(event, 'system'), true) })

    // Każdy klawisz poza domowym, wstecz i wyborem obsługuje trening.
    // Na tym zegarku zostaje przez to dolny przycisk boczny.
    //
    // Zwracamy `true` niezależnie od widoku. Wcześniej obsługiwana była
    // tylko pionowa karuzela, a na edycji i na podsumowaniu `false`
    // oddawało klawisz systemowi - i ten wychodził z aplikacji w środku
    // treningu. Wyjście zostaje na klawiszu domowym, gdzie jego miejsce.
    onKey({
      callback: (key, keyEvent) => this.pilnuj('klawisz', () => {
        this.zapamietajKlawisz(key)
        if (keyEvent !== KEY_EVENT_CLICK) return false
        if (key === KEY_HOME || key === KEY_BACK || key === KEY_SELECT) return false
        this.dotyk()
        this.sideButton()
        return true
      }, true)
    })

    this.startHeartRate()
    this.startCalorie()
    this.buildWidgets()
    this.startClock()

    // Trening wraca z własnej pamięci, bez pytania telefonu. Zgaśnięcie ekranu ubija
    // mini-aplikację przy każdym opuszczeniu nadgarstka, więc to nie jest
    // przypadek brzegowy, tylko zwykły bieg rzeczy. Czekanie na telefon
    // znaczyłoby, że bez niego trening ginie po pierwszym zgaśnięciu.
    const wrocil = this.restoreLocal()
    if (wrocil) {
      // Wstrzymany przez podsumowanie - wracamy na nie. Ekran serii pod
      // wstrzymaniem pytałby o wznowienie przy pierwszym naciśnięciu.
      this.state.view = this.state.pauzaPodsumowania ? VIEW_DONE : VIEW_SETS
      this.state.message = null
      this.applyVisibility()
      this.paint()
      this.scheduleDrain(0)
      // Ekran zgasl w tych kilku sekundach miedzy ostatnia seria planu
      // a podsumowaniem. Podsumowanie nalezy sie nadal.
      if (!this.state.wasComplete && this.localComplete()) this.zaplanujKoniec()
      // Nowe uruchomienie zapisuje swoj slad od razu, a nie dopiero po pol
      // minucie - inaczej szybka druga awaria wygladalaby na te pierwsza.
      this.remember()
    } else {
      this.setMessage('Łączę z telefonem...')
    }
    // Po powrocie z pamieci zegarek wie, gdzie stoi - telefon nie przestawia.
    this.send('STATE', {}, !wrocil)
    // Sasiedzi ekranu serii - w ciszy, gdy pierwszy ekran juz stoi.
    this.planujBudowe()
  },

  /**
   * Ostatni klawisz, na wypadek gdyby aplikacja zaraz zniknela.
   *
   * Domowy oddajemy systemowi, a ten zamyka aplikacje - pod sztanga wciska go
   * nadgarstek i z zewnatrz wyglada to jak awaria. Zapis od razu, bo nie
   * wiadomo, czy system da jeszcze [onDestroy].
   */
  zapamietajKlawisz(key) {
    if (key !== KEY_HOME) {
      this.ostatniKlawisz = key === KEY_BACK ? 'wstecz' : key === KEY_SELECT ? 'wybór' : 'boczny'
      return
    }
    // Jedno nacisniecie to kilka zdarzen - zapis raz.
    const teraz = Date.now()
    if (this.domowyAt && teraz - this.domowyAt < DOMOWY_MS) return
    this.domowyAt = teraz
    this.rememberNow()
  },

  onDestroy() {
    this.konczy = true
    // Ostatni moment na zapis: odlozony nie zdazylby sie wykonac.
    this.rememberNow()
    this.rememberOutboxNow()
    this.rememberHeavy()
    offGesture()
    offKey()
    if (this.clockTimer) clearTimeout(this.clockTimer)
    if (this.nameTimer) clearTimeout(this.nameTimer)
    if (this.koniecTimer) clearTimeout(this.koniecTimer)
    if (this.flashTimer) clearTimeout(this.flashTimer)
    if (this.paraTimer) clearTimeout(this.paraTimer)
    if (this.lukTimer) clearTimeout(this.lukTimer)
    // Reszta zegarow tez: zapisy zrobione wyzej wprost, a wysylka i dotkniecie
    // pola odpalone po zniszczeniu strony siegalyby do skasowanych widgetow.
    ;['drainTimer', 'kolejkaTimer', 'pamiecTimer', 'klikTimer', 'budowaTimer', 'sladTimer'].forEach((k) => {
      if (this[k]) clearTimeout(this[k])
      this[k] = null
    })
    this.nameRun = -1
    if (this.heart && this.onHeart) this.heart.offCurrentChange(this.onHeart)
    if (this.calorie && this.onCalorie) this.calorie.offChange(this.onCalorie)
    if (this.vibrator) {
      try { this.vibrator.stop() } catch (e) {}
    }
    try { resetDropWristScreenOff() } catch (e) {}
    resetPageBrightTime()
  },

  // ---- Tętno -------------------------------------------------------------

  /**
   * Tętno z czujnika zegarka, nie z telefonu.
   *
   * Uprawnienie `data:user.hd.heart_rate` musi być w app.json; zgody udziela
   * się przy instalacji. `getCurrent()` wolno wołać wyłącznie wewnątrz
   * wywołania zwrotnego, a wyłączenie nasłuchu wymaga tej samej referencji.
   */
  startHeartRate() {
    try {
      this.heart = new HeartRate()
      this.onHeart = () => {
        this.state.hr = this.heart.getCurrent() || 0
        this.noteHeart(this.state.hr)
        this.paintHeartValue()
      }
      this.state.hr = this.heart.getLast() || 0
      this.noteHeart(this.state.hr)
      this.heart.onCurrentChange(this.onHeart)
    } catch (e) {
      this.heart = null
    }
  },

  /**
   * Próbka do wykresu, nie częściej niż co pięć sekund.
   *
   * Czujnik potrafi odezwać się kilka razy na sekundę; bez przerzedzenia
   * dwadzieścia cztery słupki pokrywałyby pół minuty i wykres nie mówiłby
   * nic o przebiegu serii.
   */
  /**
   * Spalanie naliczane z tętna, kawałek po kawałku.
   *
   * Czujnik kalorii zegarka podaje dzienny licznik aktywności - napędzają
   * go kroki, a przy sztandze kroków nie ma. Po godzinie ciężkiej pracy
   * pokazywał kilkanaście kalorii, podczas gdy natywny trening na tym samym
   * zegarku naliczał kilkaset. Telefon przysyła więc prostą zależność od
   * tętna, a my mnożymy ją przez czas, który faktycznie upłynął.
   *
   * Mnożymy przez odstęp między próbkami, nie przez stałą: aplikacja bywa
   * ubita przy zgaszonym ekranie i wtedy próbki przychodzą rzadziej.
   */
  addBurn(bpm) {
    const b = this.state.burn
    const now = Date.now()
    if (!b) { this.state.burnAt = now; return }
    const poprzednio = this.state.burnAt
    this.state.burnAt = now
    // Wstrzymany trening nie spala - tak samo jak nie liczy czasu.
    if (!poprzednio || this.paused()) return

    // Dłuższe dziury to czas, w którym nikt nie patrzył - doliczanie ich
    // w całości zmyślałoby kalorie z martwego okresu.
    const minuty = Math.min(now - poprzednio, BURN_MAX_GAP_MS) / 60000
    const naMinute = b.k0 + b.k1 * bpm
    if (naMinute <= 0) return
    this.state.burnKcal += naMinute * minuty
  },

  noteHeart(bpm) {
    if (!bpm || bpm <= 0) return
    this.addBurn(bpm)
    const now = Date.now()
    if (this.lastHrLog && now - this.lastHrLog < BAR_EVERY_MS) return
    this.lastHrLog = now
    const log = this.state.hrLog
    log.push(bpm)
    if (log.length > BARS) log.shift()

    // Zakres liczony osobno, dla całej sesji. Wcześniej min i max brały
    // się z samego wykresu, czyli z ostatnich dwóch minut - i po serii
    // "minimum" wychodziło powyżej stu, choć w przerwie schodziło niżej.
    if (!this.state.hrMin || bpm < this.state.hrMin) this.state.hrMin = bpm
    if (bpm > this.state.hrMax) this.state.hrMax = bpm
    // Średnia z próbek co pięć sekund, nie z każdego odczytu: tyle samo
    // wagi dla każdej chwili treningu, niezależnie od tego, jak często
    // czujnik akurat nadaje.
    this.state.hrSum += bpm
    this.state.hrCnt += 1
    if (this.state.view === VIEW_HEART) this.paintHeart()
  },

  /**
   * Kalorie tej sesji, nie całego dnia.
   *
   * Czujnik podaje sumę od północy, więc zapamiętujemy odczyt z chwili,
   * w której zegarek zobaczył trening, i pokazujemy różnicę. Otwarcie
   * aplikacji w połowie treningu liczy dopiero od tamtego momentu -
   * wcześniejszych kalorii nie da się odzyskać, bo nikt ich wtedy nie
   * obserwował.
   */
  startCalorie() {
    // Osobne próby, bo to osobne ryzyka. Wcześniej jeden wspólny `try`
    // obejmował konstruktor i nasłuch; wywrotka nasłuchu zabijała czujnik
    // na dobre, choć sam odczyt mógł działać.
    try {
      this.calorie = new Calorie()
    } catch (e) {
      this.calorie = null
      this.state.kcalFail = true
      return
    }

    // Nasłuch jest dodatkiem, nie podstawą: odczyt i tak chodzi z zegara.
    // Opieranie się na samym wywołaniu zwrotnym znaczyło, że gdy nie przyjdzie,
    // licznik stoi na zerze i nie ma po czym poznać, że cokolwiek się zepsuło.
    try {
      this.onCalorie = () => this.readCalorie()
      this.calorie.onChange(this.onCalorie)
    } catch (e) {
      this.onCalorie = null
    }

    this.readCalorie()
  },

  readCalorie() {
    if (!this.calorie) return
    let total = 0
    try {
      total = this.calorie.getCurrent() || 0
    } catch (e) {
      this.state.kcalFail = true
      this.calorie = null
      return
    }
    // Po północy licznik dnia wraca do zera, więc baza nie może zostać
    // wyżej niż sam odczyt - inaczej trening po dwudziestej czwartej
    // pokazywałby wartość ujemną.
    if (this.state.kcalBase === null || total < this.state.kcalBase) {
      this.state.kcalBase = total
    }
    this.state.kcalTotal = total
    if (total > 0) this.state.kcalSeen = true
    this.state.kcal = total - this.state.kcalBase
    if (this.state.view === VIEW_STATS) this.paintStats()
  },

  // ---- Zegar serii i przerwy ---------------------------------------------

  /** Godzina nad karuzelą, w miejscu dawnych kropek. */
  paintWallClock() {
    if (!this.w || !this.w.clock) return
    const t = new Date(Date.now())
    const dwie = (n) => (n < 10 ? '0' : '') + n
    const teraz = dwie(t.getHours()) + ':' + dwie(t.getMinutes())
    // Pisanie do widgetu co sekundę, gdy minuta się nie zmieniła, to
    // tylko praca dla ekranu - a ten tyk chodzi przez cały trening.
    if (this.lastWallClock === teraz) return
    this.lastWallClock = teraz
    this.setText(this.w.clock, teraz)
  },

  /** Jedno tyknięcie na sekundę, odświeżające wyłącznie napisy z czasem. */
  startClock() {
    const tyk = () => {
      if (this.state.built && !this.zakryte()) {
        if (COLUMN.indexOf(this.state.view) >= 0) this.paintWallClock()
        if (this.state.view === VIEW_SETS) this.paintClock()
        else if (this.state.view === VIEW_STATS) this.paintStats()
        else if (this.state.view === VIEW_CONTROL) this.paintControlClock()
      }
      // Zapis stanu rzadziej niz tyk: czesciej byloby pisaniem do pamieci
      // co sekunde bez powodu, a i tak zapisujemy przy kazdej akcji.
      this.tickCount = (this.tickCount || 0) + 1
      // Kalorie same z siebie nie przychodzą - czujnik odpytujemy.
      if (this.tickCount % 10 === 0) this.readCalorie()
      // Zapis stanu z zegara tylko przez kolejke zapisow, czyli w ciszy.
      // Dotad szedl wprost co piętnaście sekund, a tetno i plan co pol
      // minuty - niezaleznie od tego, czy palec akurat cos naciskal.
      if (this.tickCount % 30 === 0 && this.state.sessionId) this.remember()
      if (this.tickCount % 60 === 0 && this.state.sessionId) this.rememberHeavyLater()
      // Na ekranie wyboru odswiezamy liste jednostek. Plan zmienia sie na
      // telefonie - skasowany trening przestawia kolejnosc - a zegarek
      // pokazywal to, co zapamietal przy ostatnim polaczeniu. Co dwie
      // minuty, nie co pol: odpowiedz to kilkanascie kilobajtow.
      if (this.tickCount % 120 === 0 && this.state.view === VIEW_START &&
        !this.state.message) {
        this.askUnits()
      }
      this.pilnujPowrotu()
      // Zegar tylko pilnuje, żeby kolejka miała umówioną próbę. Samo
      // ponawianie chodzi własnym rytmem, z rosnącym odstępem.
      if (this.tickCount % 5 === 0 && (this.state.outbox || []).length) {
        this.scheduleDrain(this.drainWait || 0)
      }
    }
    // Nastepne tykniecie ustawia sie takze po bledzie w tym - inaczej jeden
    // wyjatek zatrzymywalby zegar do konca treningu.
    const tick = () => {
      this.pilnuj('zegar', tyk)
      this.clockTimer = setTimeout(tick, 1000)
    }
    tick()
  },

  /**
   * Czas treningu liczony lokalnie od ostatniego odczytu.
   *
   * Telefon przysyła sekundy przy każdej odpowiedzi, ale odpowiedzi
   * przychodzą tylko przy akcjach - między seriami minuta potrafi stać
   * w miejscu. Doliczamy to, co upłynęło od tamtej chwili, a przy
   * wstrzymaniu nie doliczamy nic, bo telefon też wtedy nie liczy.
   */
  sessionSeconds() {
    if (this.paused()) return this.state.sessionSec
    return this.state.sessionSec + (Date.now() - this.state.sessionAt) / 1000
  },

  /**
   * Czy trening jest wstrzymany.
   *
   * Pierwszeństwo ma decyzja podjęta na zegarku. Wcześniej jedynym źródłem
   * był telefon, więc przycisk reagował dopiero po przyjściu odpowiedzi -
   * stąd zwłoka - a bez łączności nie reagował wcale i trening zostawał
   * wstrzymany na zawsze, mimo że szło się dalej ćwiczyć.
   */
  paused() {
    const lokalnie = this.state.pausedLocal
    if (lokalnie === true || lokalnie === false) return lokalnie
    return !!(this.state.data && this.state.data.paused)
  },

  /** Liczba bez ogona zmiennoprzecinkowego: 82.30000000000001 nie wchodzi. */
  num(value) {
    const v = Math.round(Number(value) * 100) / 100
    if (!isFinite(v)) return '0'
    return String(v)
  },

  clock(seconds) {
    const s = Math.max(0, Math.floor(seconds))
    const m = Math.floor(s / 60)
    const rest = s % 60
    return m + ':' + (rest < 10 ? '0' + rest : rest)
  },

  /**
   * Zegar fazy: osobno słowo, osobno czas.
   *
   * Jeden napis "PRZERWA 0:19 / 3:00" nie mieścił się w linijce i zawijał
   * na drugą, która wchodziła pod spód na ciężar. Słowo jest teraz małe
   * i nad czasem, więc sam czas może zostać duży.
   *
   * W trakcie serii słowa nie ma wcale: nad zegarem stoi już "SERIA 3 z 3",
   * więc powtarzanie go nic nie wnosi. Przy przerwie zostaje, bo tego
   * licznik nad spodem nie mówi.
   */
  paintClock() {
    const resting = this.state.phase === PHASE_REST
    const since = this.fazaSek()
    const ex = this.current()

    const paused = this.paused()
    const zrobione = !!ex && this.shownDone(ex) >= ex.sets
    this.setText(this.w.phase, paused
      ? 'WSTRZYMANY'
      : (resting ? 'PRZERWA' : (zrobione ? 'ZROBIONE' : 'SERIA')))
    this.kolor(this.w.phase, paused || resting ? AMBER : ACCENT)

    if (resting) {
      // W przerwie na środku zostały czas do końca zaplanowanej przerwy,
      // a po nim - ile już jej przybyło, z plusem. Bez planu - czas od serii.
      let value = this.clock(since)
      if (ex && ex.restSec > 0) {
        value = since < ex.restSec
          ? this.clock(ex.restSec - since)
          : '+' + this.clock(since - ex.restSec)
        // Koniec zaplanowanej przerwy w nadgarstku - po to, żeby nie trzeba
        // było pilnować ekranu między seriami.
        if (!this.restRang && since >= ex.restSec) {
          this.restRang = true
          this.buzz()
        }
      }
      this.setText(this.w.restTime, value)
      this.paintRing()
      return
    }
    this.setText(this.w.timer, this.clock(since))
  },

  // ---- Budowa, raz -------------------------------------------------------

  /**
   * Nowy widget. Swiezo utworzony stoi na ekranie, wiec [setVisible] wie
   * o tym od razu: pokazanie go nic nie kosztuje, schowanie - jeden zapis.
   *
   * Dotad wiele widgetow chowano zaraz przy tworzeniu, a [applyVisibility]
   * pokazywalo je w tej samej chwili z powrotem - dwa zapisy na kazdy widget
   * pierwszego ekranu, a przy innych jeszcze trzeci, bo nie znaly swojej
   * widocznosci. Po budowie i tak zawsze idzie [applyVisibility].
   */
  stworz(typ, props) {
    const widget = hmUI.createWidget(typ, props)
    widget.widoczny = true
    return widget
  },

  text(x, y, w, h, size, color, style, align) {
    return this.stworz(hmUI.widget.TEXT, {
      x: px(x), y: px(y), w: px(w), h: px(h),
      color: color,
      text_size: px(size),
      align_h: align === undefined ? hmUI.align.CENTER_H : align,
      align_v: hmUI.align.CENTER_V,
      text_style: style === undefined ? hmUI.text_style.WRAP : style,
      text: ''
    })
  },

  /** Wypełniony prostokąt - tło karty, kółko ikony, kreska. */
  rect(x, y, w, h, radius, color, angle) {
    const props = {
      x: px(x), y: px(y), w: px(w), h: px(h), radius: px(radius), color: color
    }
    if (angle) props.angle = angle
    return this.stworz(hmUI.widget.FILL_RECT, props)
  },

  /**
   * Gest od systemu - chyba że ten sam ruch obsłużył już przycisk.
   */
  gestSystemowy(event, zrodlo) {
    // Połykamy tylko drugie zgłoszenie tego samego ruchu z innego źródła.
    // Dwa gesty systemowe pod rząd to dwa machnięcia i oba mają zadziałać.
    // Dotknięcie pola, które jeszcze czeka, było początkiem tego gestu.
    if (this.klikTimer) {
      clearTimeout(this.klikTimer)
      this.klikTimer = null
    }
    const teraz = Date.now()
    const o = this.ostatniGest
    if (o && o.zrodlo !== zrodlo && teraz - o.czas < GEST_DEDUP_MS) return true
    this.ostatniGest = { czas: teraz, zrodlo: zrodlo }
    return this.gest(event)
  },

  /**
   * Ruch palca zaczęty na przycisku albo polu dotyku.
   *
   * Przesunięcie zaczęte na przycisku nie dochodziło do systemu jako gest:
   * dotyk należał do przycisku. Na ekranie serii przyciski zajmują dziś
   * większość tarczy - strzałki, licznik, zapas, cała tabela dziennika - więc
   * zmiana ekranu "czasami nie chciała przejść", zależnie od tego, gdzie
   * wylądował palec. Każde pole dotyku liczy więc przesunięcie samo i oddaje
   * je tej samej obsłudze gestów co system.
   *
   * Przyciski dostają tylko naciśnięcie, ruch i wyjście palca - podniesienie
   * zostaje przy ich click_func, który przy geście się wycofuje.
   */
  sledzPalec(widget, onClick) {
    if (!widget || typeof widget.addEventListener !== 'function' || !hmUI.event) return
    const ev = hmUI.event
    widget.addEventListener(ev.CLICK_DOWN, (info) => this.palecDol(info))
    if (ev.MOVE) widget.addEventListener(ev.MOVE, (info) => this.palecRuch(info))
    if (ev.MOVE_OUT) widget.addEventListener(ev.MOVE_OUT, (info) => { this.palecGora(info) })
    if (!onClick) return
    widget.addEventListener(ev.CLICK_UP, (info) => {
      if (this.palecGora(info) || this.poGescie()) return
      const o = this.ostatniGest
      if (o && Date.now() - o.czas < KLIK_PO_GESCIE_MS) return
      this.palec = null
      this.dotyk()
      if (this.klikTimer) clearTimeout(this.klikTimer)
      this.klikTimer = this.zegar('dotkniecie', () => {
        this.klikTimer = null
        onClick()
      }, KLIK_ZWLOKA_MS)
    })
  },

  palecDol(info) {
    this.palec = {
      x0: info && typeof info.x === 'number' ? info.x : null,
      y0: info && typeof info.y === 'number' ? info.y : null,
      kier: null
    }
  },

  palecRuch(info) {
    const p = this.palec
    if (!p || p.kier || p.x0 === null || !info || typeof info.x !== 'number') return
    const dx = info.x - p.x0
    const dy = (typeof info.y === 'number' ? info.y : p.y0) - p.y0
    if (Math.max(Math.abs(dx), Math.abs(dy)) < SWIPE_PX) return
    p.kier = Math.abs(dx) > Math.abs(dy)
      ? (dx < 0 ? GESTURE_LEFT : GESTURE_RIGHT)
      : (dy < 0 ? GESTURE_UP : GESTURE_DOWN)
  },

  /** Koniec ruchu: true, gdy był gestem i został obsłużony. */
  palecGora(info) {
    const p = this.palec
    if (!p) return false
    if (info) this.palecRuch(info)
    if (!p.kier) return false
    this.palec = null
    this.zjazd = Date.now()
    this.pilnuj('gest', () => this.gestSystemowy(p.kier, 'palec'))
    return true
  },

  /** Czy naciśnięcie to tak naprawdę koniec gestu, który już obsłużono. */
  poGescie() {
    return !!this.zjazd && Date.now() - this.zjazd < ZJAZD_MS
  },

  button(x, y, w, h, size, label, color, onClick, radius) {
    // Komplet właściwości zostaje przy widgecie, bo przycisk trzeba czasem
    // odtworzyć w całości - patrz [setBtn].
    //
    // Zaokrąglenie domyślnie do połowy wysokości: pigułki i koła jak
    // w aplikacji na telefonie. Kanciaste prostokąty wyglądały na okrągłej
    // tarczy jak z innej aplikacji.
    const props = {
      x: px(x), y: px(y), w: px(w), h: px(h),
      text: label,
      color: FG,
      text_size: px(size),
      radius: px(radius === undefined ? Math.floor(h / 2) : radius),
      normal_color: color,
      press_color: ACCENT
    }
    const widget = this.stworz(
      hmUI.widget.BUTTON,
      Object.assign({
        click_func: () => {
          // Palec przejechał po przycisku: to gest, nie naciśnięcie.
          if (this.palec && this.palec.kier) { this.palecGora(); return }
          if (this.poGescie()) return
          this.palec = null
          this.dotyk()
          this.pilnuj('przycisk ' + (widget.props.text || ''), onClick)
        }
      }, props)
    )
    this.sledzPalec(widget)
    widget.props = props
    return widget
  },

  /**
   * Zmiana przycisku po utworzeniu.
   *
   * Przycisk wymaga, żeby przy `setProperty` podać razem z nową wartością
   * także `x`, `y`, `w` i `h` - bez nich zmiana nie dochodzi. Kolor
   * tekstu nazywa się tu `color`. Wysyłamy więc za każdym razem komplet.
   */
  setBtn(widget, changes) {
    if (!widget || !widget.props) return
    // Bez zmiany - bez zapisu. Komplet wlasciwosci szedl dotad przy kazdym
    // malowaniu, a zapis przycisku to jego przerysowanie od nowa.
    let zmiana = false
    for (const key in changes) {
      if (widget.props[key] !== changes[key]) {
        widget.props[key] = changes[key]
        zmiana = true
      }
    }
    if (!zmiana) return
    widget.setProperty(hmUI.prop.MORE, widget.props)
  },

  /** Przyciski widoczne w tej chwili - tylko one wymagają odmalowania. */
  visibleButtons() {
    const w = this.w
    if (!w) return []
    if (!this.zakryte() && this.zbuduj(this.state.view)) this.applyVisibility()
    if (this.state.message) return [w.retry]
    if (this.state.pauseAsk) return [w.pauseGo, w.pauseBack]
    switch (this.state.view) {
      // W przerwie licznik ustępuje odliczaniu, a strzałki zostają na bokach.
      case VIEW_SETS: return this.resting()
        ? [w.prev, w.next].concat(this.askingRir() ? w.rirRow : [])
        : [w.count, w.prev, w.next]
      case VIEW_EDIT: return [w.wMinus, w.wPlus, w.rMinus, w.rPlus]
      case VIEW_DONE: return [w.doneBtn, w.doneBack]
      case VIEW_TONS: return w.tonHits.filter((x, i) => {
        const r = this.tonShown()[i]
        return r && !r.more
      }).concat([w.tonBack])
      case VIEW_LOG:
        return w.logRows.slice(0, this.logRows().length - this.logFrom())
      case VIEW_FIX: return this.state.fixConfirm ? [w.delNo, w.delYes]
        : [w.fixWMinus, w.fixWPlus, w.fixRMinus, w.fixRPlus]
          .concat(w.fixRirRow).concat([w.fixSave, w.fixDelete])
      case VIEW_WEIGHT: return [w.wagaOk]
      case VIEW_CONTROL: return [w.ctrlPause, w.ctrlEnd]
      case VIEW_START: return w.units.slice(0, (this.state.units || []).length)
      default: return []
    }
  },

  /**
   * Od razu tylko to, co stoi na pierwszym ekranie: pierscien, komunikat,
   * godzina i ekran serii. Reszte stawia [zbuduj].
   */
  buildWidgets() {
    const w = {}
    this.w = w
    this.zbudowane = {}

    // ---- Pierścień serii ----
    // Pierwszy, żeby leżał pod wszystkim innym. Na serii odcinek na serię:
    // zrobione turkusowe, bieżąca niebieska, reszta szara. W przerwie dwa
    // łuki - szary cały i bursztynowy, który kurczy się razem z odliczaniem.
    w.ring = []
    for (let i = 0; i < RING_MAX; i++) {
      const arc = this.stworz(hmUI.widget.ARC, {
        x: px(RING_XY), y: px(RING_XY), w: px(RING_WH), h: px(RING_WH),
        start_angle: -90, end_angle: -90, color: RING_TODO, line_width: px(RING_LINE)
      })
      arc.luk = { start_angle: -90, end_angle: -90, color: RING_TODO }
      w.ring.push(arc)
    }

    w.message = this.text(60, 170, 360, 140, 30, DIM)

    w.retry = this.button(140, 330, 200, 72, 26, 'Odśwież', GREY, () => {
      this.setMessage('Łączę...')
      this.send('STATE', {}, true)
    })

    // ---- Godzina nad karuzelą ----
    // Były tu kropki pokazujące, który z trzech ekranów jest na wierzchu.
    // Przewija się je gestem i tak się je pamięta, a godziny w trakcie
    // treningu nie ma gdzie indziej sprawdzić bez wychodzenia z aplikacji.
    // Niżej niż dotąd: przy samej krawędzi leży teraz pierścień serii.
    w.clock = this.text(170, 30, 140, 28, 21, DIM, hmUI.text_style.NONE)

    // ---- Widok: serie ----
    // Serce, tętno i jednostka w jednej linii. Wolne pole po dawnym
    // podpisie poszło w rozmiar liczby - to ją widać kątem oka.
    //
    // Glif serca ma wyższe wydłużenia niż litery, więc dostaje własne,
    // wyższe pole; w niskim obcinało mu rogi. Liczba jest dosunięta do
    // lewej, żeby nie skakała przy zmianie z dwóch cyfr na trzy, a cały
    // rząd ustawiony pod tętno trzycyfrowe, czyli to robocze.
    // Liczba zajmuje całą szerokość i jest wyśrodkowana, więc stoi
    // dokładnie na środku bez względu na to, czy ma dwie cyfry czy trzy.
    // Serce dosuwa się do niej z lewej - [placeHeart] liczy, gdzie ta
    // lewa krawędź wypadła. Glif serca ma wyższe wydłużenia niż cyfry,
    // więc dostaje własne, wyższe pole; w niskim obcinało mu rogi.
    // Tętno mniejsze niż dotąd: środek tarczy należy teraz do serii.
    w.hr = this.text(0, 58, 480, 72, HR_SIZE, FG, hmUI.text_style.NONE)
    w.hrIcon = this.text(60, 70, 44, 46, 28, HEART, hmUI.text_style.NONE, hmUI.align.RIGHT)
    w.name = this.text(NAME_X, NAME_Y, NAME_BOX_W, NAME_H, NAME_SIZE, DIM, hmUI.text_style.NONE)

    // Środek: napis „SERIA" albo „PRZERWA" i pod nim duża liczba.
    // Dotąd stała tu pigułka z napisem „SERIA 2 z 4" - liczba ginęła
    // w zdaniu. Teraz to ona jest największą rzeczą na tarczy.
    w.phase = this.text(140, 166, 200, 24, 16, ACCENT, hmUI.text_style.NONE)
    // Przycisk bez tła - całe pole pod liczbą jest celem dla palca.
    w.count = this.button(120, 190, 240, 84, COUNT_SIZE, '', 0x000000, () => this.press(), 42)
    // Odliczanie przerwy to napis, nie tekst przycisku: tyka co sekundę,
    // a zapis przycisku to jego przerysowanie od nowa (patrz [setBtn]).
    // Dotknięcie go zaczyna następną serię, jak dotknięcie licznika.
    w.restTime = this.text(110, 182, 260, 88, 78, AMBER, hmUI.text_style.NONE)
    this.sledzPalec(w.restTime, () => this.press())
    w.restNext = this.text(110, 268, 260, 24, 16, DIM, hmUI.text_style.NONE)
    w.timer = this.text(150, 288, 180, 46, 36, ACCENT, hmUI.text_style.NONE)
    // Ciężar i powtórzenia w pigułce - ta sama, co w aplikacji.
    w.loadBg = this.stworz(hmUI.widget.FILL_RECT, {
      x: px(140), y: px(342), w: px(200), h: px(44), radius: px(22), color: SIDE_COLOR
    })
    // ELLIPSIS, nie NONE: NONE znaczy na zegarku "przewijaj, gdy się nie
    // mieści", i napis z ciężarem hantli jeździł w prawo i w lewo przez całą
    // serię. Żeby przy okazji nic nie ucinać, dobieramy pismo - [paintLoad].
    w.load = this.text(140, 342, LOAD_W, 44, LOAD_SIZES[0], FG, hmUI.text_style.ELLIPSIS)
    w.exPos = this.text(140, 396, 200, 22, 14, DIM, hmUI.text_style.NONE)

    // Strzałki na bokach tarczy, a nie na dole: kciuk sięga tam bez celowania,
    // a dół zostaje dla ciężaru i zapasu powtórzeń. Same strzałki, bez nazw -
    // nazwa sąsiedniego ćwiczenia w takim polu była nieczytelna.
    // Pole 72 na 128: przy 60 na 88 kciuk w rękawiczce trafiał obok.
    w.prev = this.button(24, 176, 72, 128, 64, '‹', SIDE_COLOR, () => { this.move(-1) }, 36)
    w.next = this.button(384, 176, 72, 128, 64, '›', SIDE_COLOR, () => { this.move(1) }, 36)

    // Zapas powtórzeń pytamy w przerwie, w miejscu strzałek: wtedy jest
    // na to chwila, a seria jest jeszcze świeża w pamięci. Pominięcie
    // niczego nie psuje - reguły progresji działają też bez tego.
    // Pytanie ma własny wiersz nad przyciskami. Stało w pigułce ciężaru,
    // pod przyciskami, i te zasłaniały je w połowie.
    w.rirAsk = this.text(100, 294, 280, 30, 19, FG, hmUI.text_style.NONE)
    this.setText(w.rirAsk, 'ile powtórzeń zostało?')
    w.rirRow = []
    const etykiety = ['0', '1', '2', '3+']
    for (let i = 0; i < 4; i++) {
      const btn = this.button(
        RIR_X0 + i * (RIR_W + RIR_GAP), RIR_Y, RIR_W, RIR_H, 28,
        etykiety[i], SIDE_COLOR, () => this.setRir(i)
      )
      w.rirRow.push(btn)
    }

    this.state.built = true
    this.setText(w.hrIcon, '♥')
    this.paintHeartValue()
  },

  /**
   * Ekran budowany przy pierwszym uzyciu. Zwraca, czy wlasnie powstal.
   *
   * Zgaszenie ekranu ubija aplikacje, wiec budowa szla przy kazdym
   * podniesieniu nadgarstka - i budowala wszystkie jedenascie ekranow naraz:
   * 257 widgetow i 338 zapisow do nich (zmierzone na zaslepkach), zanim
   * pokazal sie pierwszy. Od razu potrzebny jest tylko ekran serii; reszta
   * dochodzi, gdy pierwszy raz sie na nia wchodzi, a najblizsi sasiedzi
   * w ciszy po starcie ([planujBudowe]).
   *
   * Nowe widgety leza nad starszymi, ale ekrany nigdy nie stoja dwa naraz,
   * a pierscien powstaje pierwszy i zostaje pod wszystkim.
   */
  zbuduj(co) {
    const nazwa = BUDOWA[co]
    if (!nazwa || !this.w) return false
    const z = this.zbudowane || (this.zbudowane = {})
    if (z[co]) return false
    z[co] = true
    this[nazwa](this.w)
    return true
  },

  /** Wszystkie ekrany naraz - dla sprawdzen, ktore musza widziec kazdy widget. */
  zbudujWszystko() {
    Object.keys(BUDOWA).forEach((co) => this.zbuduj(co))
    this.applyVisibility()
  },

  /**
   * Sasiedzi ekranu serii, budowani po jednym w ciszy po starcie - zeby
   * pierwszy gest w gore albo w dol nie czekal na budowe ekranu.
   */
  planujBudowe() {
    if (this.budowaTimer) return
    this.budowaTimer = this.zegar('budowa', () => {
      this.budowaTimer = null
      const z = this.zbudowane || {}
      const co = BUDOWA_W_CISZY.filter((v) => !z[v])[0]
      if (co === undefined || !this.w) return
      // Palec pracuje - budowa poczeka, tak jak zapis do pamieci.
      if (!this.zajeteRysowaniem() && this.zbuduj(co)) this.applyVisibility()
      this.planujBudowe()
    }, BUDOWA_MS)
  },

  budujPauze(w) {
    // ---- Pytanie o wznowienie ----
    // Wstrzymany trening dalej przyjmował serie: czas stał, a serie szły
    // do dziennika, jakby nic się nie stało. Seria we wstrzymanym treningu
    // to prawie zawsze zapomniane wznowienie, więc zamiast niej pada pytanie.
    w.pauseTitle = this.text(90, 110, 300, 40, 30, AMBER, hmUI.text_style.NONE)
    w.pauseSub = this.text(90, 152, 300, 60, 20, DIM)
    w.pauseGo = this.button(110, 230, 260, 84, 28, 'WZNÓW', GREEN, () => this.zapytajOWznowienie(true))
    // Wyjście bez wznawiania - przycisk drugorzędny, w kolorze bocznych,
    // żeby wzrok trafiał najpierw w WZNÓW.
    w.pauseBack = this.button(150, 326, 180, 60, 22, 'Wróć', SIDE_COLOR, () => this.zapytajOWznowienie(false))
  },

  budujCzas(w) {
    // ---- Widok: czas treningu ----
    //
    // Duży czas, pod nim trzy wiersze z ikoną w kółku: kalorie, serie,
    // objętość. Stan wysyłki stoi tu tylko wtedy, gdy coś czeka - stały
    // napis "wszystko na telefonie" był szumem na ekranie, na który
    // zagląda się w każdej przerwie.
    w.statTimeLabel = this.text(120, 62, 240, 24, 16, ACCENT, hmUI.text_style.NONE)
    w.statTime = this.text(60, 84, 360, 88, 76, FG, hmUI.text_style.NONE)
    w.statLine = this.rect(120, 182, 240, 2, 1, GREY)
    // Ikony to obrazki z tools/ikony.js. Były tu składanki z prostokątów,
    // a płomień - koło z kwadratem obróconym o 45 stopni - wyszedł na
    // zegarku jako kłódka, bo prostokąty się tu nie obracają.
    //
    // Każdy wiersz stoi na środku tarczy jako całość: ikona, liczba,
    // podpis. Przyklejone do stałej lewej krawędzi zostawiały pół ekranu
    // pustego po prawej i wyglądały na rozjechane.
    w.statIcons = []
    w.statRows = []
    ;[['kcal', 196], ['serie', 266], ['ton', 336]].forEach(([nazwa, y]) => {
      const src = 'stat-' + nazwa + '.png'
      const ikona = this.stworz(hmUI.widget.IMG, {
        x: px(96), y: px(y + (STAT_ROW_H - STAT_ICON) / 2), src: src
      })
      const liczba = this.text(166, y, 120, STAT_ROW_H, STAT_NUM_SIZE, FG,
        hmUI.text_style.NONE, hmUI.align.LEFT)
      const podpis = this.text(290, y, 120, STAT_ROW_H, STAT_LABEL_SIZE, DIM,
        hmUI.text_style.NONE, hmUI.align.LEFT)
      w.statIcons.push(ikona)
      w.statRows.push({ ikona: ikona, liczba: liczba, podpis: podpis, y: y, src: src })
    })
    w.statKcal = w.statRows[0].liczba
    w.statKcalLabel = w.statRows[0].podpis
    w.statSets = w.statRows[1].liczba
    w.statSetsLabel = w.statRows[1].podpis
    w.statVolume = w.statRows[2].liczba
    w.statVolumeLabel = w.statRows[2].podpis
    w.statSync = this.text(90, 404, 300, 28, 17, DIM, hmUI.text_style.NONE)
  },

  budujTetno(w) {
    // ---- Widok: tętno ----
    //
    // Strefa na łuku u góry tarczy, liczba z sercem, pod nią słupki
    // w kolorach stref i zakres z całej sesji.
    w.heartZones = []
    for (let i = 0; i < 5; i++) {
      const arc = this.stworz(hmUI.widget.ARC, {
        x: px(RING_XY), y: px(RING_XY), w: px(RING_WH), h: px(RING_WH),
        start_angle: 0, end_angle: 0, color: GREY, line_width: px(RING_LINE)
      })
      arc.luk = {}
      w.heartZones.push(arc)
    }
    w.heartLabel = this.text(120, 66, 240, 24, 16, DIM, hmUI.text_style.NONE)
    w.heartValue = this.text(0, 88, 480, 110, HEART_NUM_SIZE, FG, hmUI.text_style.NONE)
    w.heartIcon = this.text(100, 120, 44, 46, 36, HEART, hmUI.text_style.NONE, hmUI.align.RIGHT)
    this.setText(w.heartIcon, '♥')
    w.heartUnit = this.text(140, 196, 200, 24, 16, DIM, hmUI.text_style.NONE)
    w.bars = []
    for (let i = 0; i < BARS; i++) {
      const bar = this.stworz(hmUI.widget.FILL_RECT, {
        x: px(BAR_X0 + i * (BAR_W + BAR_GAP)), y: px(BAR_BASE - 4),
        w: px(BAR_W), h: px(4), radius: px(3), color: HEART
      })
      w.bars.push(bar)
    }
    const szerWykresu = BARS * (BAR_W + BAR_GAP) - BAR_GAP
    w.heartAxis = this.rect(BAR_X0, BAR_BASE + 2, szerWykresu, 1, 0, GREY)
    w.heartAxisL = this.text(BAR_X0, BAR_BASE + 8, 140, 22, 14, DIM, hmUI.text_style.NONE, hmUI.align.LEFT)
    w.heartAxisR = this.text(BAR_X0 + szerWykresu - 140, BAR_BASE + 8, 140, 22, 14, DIM, hmUI.text_style.NONE, hmUI.align.RIGHT)
    w.heartRange = this.text(80, 392, 320, 30, 18, FG, hmUI.text_style.NONE)
  },

  budujEdycje(w) {
    // ---- Widok: ciężar i powtórzenia ----
    //
    // Dwie karty, każda z okrągłym minusem i plusem. Blok kart stoi na
    // środku tarczy: tyle samo miejsca nad pierwszą, co pod drugą.
    // Jednostka siedzi w podpisie ("CIĘŻAR · KG"), a nie przy liczbie -
    // "102,5 kg" na 48 pikselach nie mieściło się między przyciskami.
    w.editName = this.text(100, 66, 280, 32, 20, DIM, hmUI.text_style.ELLIPSIS)
    const karta = (top, etykieta, kolorAkcji, minus, plus) => {
      const k = {}
      k.card = this.rect(64, top, 352, EDIT_CARD_H, 30, CARD_COLOR)
      k.label = this.text(150, top + 8, 180, 22, 15, kolorAkcji, hmUI.text_style.NONE)
      // Plusy i minusy bez wibracji: naciska się je po kilka razy z rzędu,
      // a wtedy potwierdzanie każdego kliknięcia robi się męczące.
      k.minus = this.button(70, top + 34, 84, 84, 44, '-', SIDE_COLOR, minus)
      k.plus = this.button(326, top + 34, 84, 84, 44, '+', SIDE_COLOR, plus)
      ;[k.minus, k.plus].forEach((b) => this.setBtn(b, { color: kolorAkcji }))
      // Liczba w pionie na środku przycisków: 76 i 60 to 8 na stronę.
      k.value = this.text(154, top + 46, 172, 60, 52, FG, hmUI.text_style.NONE)
      return k
    }
    const kw = karta(EDIT_TOP, 'CIĘŻAR', ACCENT, () => this.stepWeight(-1), () => this.stepWeight(1))
    const kr = karta(EDIT_TOP + EDIT_CARD_H + EDIT_CARD_GAP, 'POWTÓRZENIA', TEAL,
      () => this.stepReps(-1), () => this.stepReps(1))
    w.editCardW = kw.card
    w.wLabel = kw.label
    w.wMinus = kw.minus
    w.wValue = kw.value
    w.wPlus = kw.plus
    this.sledzPalec(w.wValue, () => this.otworzCiezar(VIEW_EDIT))
    w.editCardR = kr.card
    w.rLabel = kr.label
    w.rMinus = kr.minus
    w.rValue = kr.value
    w.rPlus = kr.plus
    w.editHint = this.text(130, 384, 220, 24, 14, DIM, hmUI.text_style.NONE)
    this.setText(w.editHint, 'przesuń w prawo - wróć')

    // Bez przycisków od serii. Dokładanie serii robi się na ekranie ćwiczenia,
    // a kasowanie - w poprawce konkretnej serii, gdzie widać, którą się rusza.
    // Tutaj ustawia się ciężar i powtórzenia, i tyle.
  },

  /**
   * Reczny wybor ciezaru: kilogramy i koncowka, dwa kolka pod palcem.
   *
   * Kolka sa wlasne, nie systemowy WIDGET_PICKER: jego opis nie mowi, kiedy
   * wartosc jest zatwierdzona, jak go zamknac ani co robi z gestami.
   *
   * Wieksze liczby u gory, jak na telefonie - palec w dol je sciaga.
   */
  budujCiezar(w) {
    w.wagaTytul = this.text(120, 48, 240, 26, 17, ACCENT, hmUI.text_style.NONE)
    w.wagaTlo = this.rect(84, 158, 312, 84, 30, CARD_COLOR)
    w.wagaKolka = []
    const kolko = (co, x) => {
      // Srodek ma pole na cala wysokosc kolka: ruch zaczety na liczbie nie
      // moze sie urwac po wyjsciu z niej. Sasiednie liczby leza nad nim
      // i dotkniete przestawiaja o jedna wartosc.
      const teraz = this.text(x, 90, 140, 220, 58, FG, hmUI.text_style.NONE)
      const wyzej = this.text(x, 90, 140, 64, 32, DIM, hmUI.text_style.NONE)
      const nizej = this.text(x, 246, 140, 64, 32, DIM, hmUI.text_style.NONE)
      this.sledzKolko(teraz, co, 0)
      this.sledzKolko(wyzej, co, 1)
      this.sledzKolko(nizej, co, -1)
      w.wagaKolka.push(teraz, wyzej, nizej)
      return { teraz: teraz, wyzej: wyzej, nizej: nizej }
    }
    w.wagaKg = kolko('kg', 90)
    w.wagaUl = kolko('ul', 250)
    w.wagaPrzecinek = this.text(230, 168, 20, 64, 50, FG, hmUI.text_style.NONE)
    this.setText(w.wagaPrzecinek, ',')
    w.wagaOk = this.button(140, 334, 200, 72, 30, 'OK', GREEN, () => this.zatwierdzCiezar())
  },

  budujPodsumowanie(w) {
    // ---- Widok: podsumowanie ----
    // Na górze nazwa jednostki, pod nią duży czas - to liczba, na którą
    // patrzy się po treningu. Niżej serie i kalorie obok siebie i jedna
    // linijka o brakach. Tonażu tu nie ma: cztery kafelki to było za dużo
    // liczb naraz, a tonaż każdego ćwiczenia stoi na liście pod spodem.
    w.doneTitle = this.text(110, 46, 260, 28, 19, ACCENT, hmUI.text_style.ELLIPSIS)
    w.doneTime = this.text(80, 72, 320, 80, 72, FG, hmUI.text_style.NONE)
    w.doneSets = this.text(96, 158, 140, 46, 36, FG, hmUI.text_style.NONE)
    w.doneSetsL = this.text(96, 204, 140, 22, 15, DIM, hmUI.text_style.NONE)
    w.doneSplit = this.rect(239, 166, 2, 54, 1, GREY)
    w.doneKcal = this.text(244, 158, 140, 46, 36, HEART, hmUI.text_style.NONE)
    w.doneKcalL = this.text(244, 204, 140, 22, 15, DIM, hmUI.text_style.NONE)
    // Jedna linijka, bez zawijania. Lista nazw mieszkała tu wcześniej
    // i przy pięciu pominięciach rozpychała się na trzy wiersze, wchodząc
    // w przycisk. Nazwy są teraz na liście ćwiczeń.
    w.doneSkip = this.text(80, 238, 320, 26, 17, AMBER, hmUI.text_style.NONE)
    w.doneBtn = this.button(90, 274, 300, 72, 30, 'ZAKOŃCZ', GREEN, () => this.finishWorkout())
    // Powrót bez gestu: w prawo działało od zawsze, ale nikt o nim nie
    // wiedział, a po ostatniej serii często chce się jeszcze coś dorobić.
    w.doneBack = this.button(105, 354, 270, 64, 24, 'Wróć do ćwiczeń', SIDE_COLOR,
      () => this.showView(VIEW_SETS))
    // Pod przyciskami tylko odmowy telefonu - stan wysyłki stał tu na końcu
    // prawie każdego treningu ("Wysyłam") i nic nie mówił.
    w.doneHint = this.text(120, 422, 240, 24, 15, AMBER, hmUI.text_style.NONE)
    // Kreska na dole mówi bez słów, że pod spodem coś jest - lista ćwiczeń.
    w.doneHandle = this.rect(220, 452, 40, 5, 3, GREY)
  },

  budujDziennik(w) {
    // ---- Widok: zapisane serie ----
    //
    // Tabela: numer, ciężar, powtórzenia, zapas - każde w swojej kolumnie,
    // pod nagłówkiem. Ciągły napis "1.  80 kg  x 8   RIR 2" trzeba było
    // czytać od lewej, a w kolumnach wzrok skacze od razu tam, gdzie chce.
    w.logTitle = this.text(100, 38, 280, 30, 20, 0xe7eaed, hmUI.text_style.ELLIPSIS)
    w.logSub = this.text(130, 68, 220, 24, 15, DIM, hmUI.text_style.NONE)
    w.logHead = ['#', 'KG', 'POW.', 'ZAPAS'].map((t, k) => {
      const h = this.text(LOG_COLS[k][0], 100, LOG_COLS[k][1], 24, 13, 0x6b737b, hmUI.text_style.NONE)
      this.setText(h, t)
      return h
    })
    w.logRows = []
    w.logLines = []
    w.logCells = []
    for (let i = 0; i < LOG_ROWS; i++) {
      const y = LOG_TOP + i * LOG_ROW_GAP
      // Tło wiersza jest zarazem polem dla palca. Napisy na nim dostają
      // ten sam odbiornik - dotyk w liczbę nie może przepaść.
      const row = this.rect(LOG_X, y, LOG_W, LOG_ROW_H, 12, 0x000000)
      const otworz = () => this.openFix(i)
      this.sledzPalec(row, otworz)
      w.logRows.push(row)
      const line = this.rect(LOG_X, y, LOG_W, 1, 0, GREY)
      w.logLines.push(line)
      const cells = LOG_COLS.map(([x, szer], k) => {
        const c = this.text(x, y, szer, LOG_ROW_H, k === 3 ? 18 : 24,
          k === 0 ? ACCENT : FG, hmUI.text_style.NONE)
        this.sledzPalec(c, otworz)
        return c
      })
      w.logCells.push(cells)
    }
    w.logHint = this.text(110, 382, 260, 26, 14, DIM, hmUI.text_style.NONE)
  },

  budujPoprawke(w) {
    // ---- Widok: poprawka serii ----
    //
    // Dwie kolumny: plus nad liczbą, minus pod nią. Ciężar po lewej,
    // powtórzenia po prawej, niżej zapas i USUŃ / ZAPISZ obok siebie.
    w.fixName = this.text(110, 34, 260, 26, 18, DIM, hmUI.text_style.ELLIPSIS)
    w.fixTitleBg = this.rect(150, 62, 180, 28, 14, SIDE_COLOR)
    w.fixTitle = this.text(150, 62, 180, 28, 15, 0xe7eaed, hmUI.text_style.NONE)
    const kolumna = (x, kolor, etykieta, minus, plus) => {
      const k = {}
      const srodek = x + 60
      k.plus = this.button(srodek - 44, 96, 88, 60, 36, '+', SIDE_COLOR, plus)
      k.value = this.text(x, 158, 120, 54, 50, FG, hmUI.text_style.NONE)
      k.label = this.text(x, 212, 120, 18, 13, kolor, hmUI.text_style.NONE)
      this.setText(k.label, etykieta)
      k.minus = this.button(srodek - 44, 232, 88, 60, 36, '-', SIDE_COLOR, minus)
      ;[k.plus, k.minus].forEach((b) => this.setBtn(b, { color: kolor }))
      return k
    }
    const kolW = kolumna(104, ACCENT, 'KG', () => this.fixStep('w', -1), () => this.fixStep('w', 1))
    const kolR = kolumna(256, TEAL, 'POW.', () => this.fixStep('r', -1), () => this.fixStep('r', 1))
    w.fixWPlus = kolW.plus
    w.fixWValue = kolW.value
    w.fixWLabel = kolW.label
    this.sledzPalec(w.fixWValue, () => this.otworzCiezar(VIEW_FIX))
    w.fixWMinus = kolW.minus
    w.fixRPlus = kolR.plus
    w.fixRValue = kolR.value
    w.fixRLabel = kolR.label
    w.fixRMinus = kolR.minus
    w.fixDivider = this.rect(239, 104, 2, 182, 1, GREY)

    // Zapas powtórzeń tym samym rzędem co po serii - ta sama rzecz ma
    // wyglądać tak samo, niezależnie od tego, kiedy się ją podaje.
    w.fixRirLabel = this.text(130, 295, 220, 18, 13, DIM, hmUI.text_style.NONE)
    w.fixRirRow = []
    const zapasy = ['0', '1', '2', '3+']
    for (let i = 0; i < 4; i++) {
      const btn = this.button(
        100 + i * 72, 316, 64, 50, 20, zapasy[i], SIDE_COLOR, () => this.fixSetRir(i)
      )
      w.fixRirRow.push(btn)
    }

    // Kasowanie z pytaniem. Jedno przypadkowe dotknięcie nie może zabrać
    // serii, a wyjście z ekranu i tak jest pod gestem.
    w.fixDelete = this.button(104, 374, 132, 58, 19, 'USUŃ', 0x3a1f1f, () => this.fixDelete())
    this.setBtn(w.fixDelete, { color: RED })
    w.fixSave = this.button(244, 374, 132, 58, 19, 'ZAPISZ', GREEN, () => this.saveFix())

    // Pytanie o skasowanie zasłania całą poprawkę, jak pytanie o wznowienie.
    // X i OK stały najpierw w rzędzie USUŃ - małe i znikające po czterech
    // sekundach, więc przy dłuższym namyśle pytanie uciekało spod palca.
    // Teraz czeka, aż się odpowie. X stoi po lewej, tam gdzie było USUŃ.
    w.delTitle = this.text(90, 100, 300, 40, 30, RED, hmUI.text_style.NONE)
    w.delSub = this.text(90, 146, 300, 34, 24, FG, hmUI.text_style.NONE)
    w.delNo = this.button(80, 220, 152, 120, 48, 'X', SIDE_COLOR, () => this.wycofajUsuwanie(), 36)
    w.delYes = this.button(248, 220, 152, 120, 36, 'OK', 0x8a1f1f, () => this.usunSerie(), 36)
  },

  budujTonaz(w) {
    // ---- Widok: ćwiczenia po treningu ----
    //
    // Każde ćwiczenie planu: nazwa, tonaż po prawej i kropka na każdą
    // serię - zrobione turkusowe, brakujące czerwone. Sama lista tonażu
    // pomijała ćwiczenia bez serii, więc nie było widać, co zostało.
    w.tonTitle = this.text(120, 30, 240, 36, 24, FG, hmUI.text_style.NONE)
    w.tonSub = this.text(120, 64, 240, 26, 17, DIM, hmUI.text_style.NONE)
    w.tonRows = []
    w.tonVals = []
    w.tonDots = []
    // Tło wiersza jest polem dla palca: dotknięcie prowadzi do ćwiczenia,
    // jak dawniej z ekranu pominiętych. Napisy dostają ten sam odbiornik.
    w.tonHits = []
    for (let i = 0; i < TON_ROWS; i++) {
      const y = TON_TOP + i * TON_GAP
      const pole = this.rect(70, y - 3, 340, TON_GAP, 12, 0x000000)
      const otworz = () => this.otworzCwiczenie(i)
      this.sledzPalec(pole, otworz)
      w.tonHits.push(pole)
      w.tonRows.push(this.text(80, y, 190, 30, 19, FG, hmUI.text_style.ELLIPSIS, hmUI.align.LEFT))
      w.tonVals.push(this.text(270, y, 130, 30, 18, 0xc9ced2, hmUI.text_style.NONE, hmUI.align.RIGHT))
      const kropki = []
      for (let j = 0; j < TON_DOTS; j++) {
        const d = this.rect(82 + j * 15, y + 33, 10, 10, 5, GREY)
        d.barwa = GREY
        kropki.push(d)
      }
      w.tonDots.push(kropki)
      ;[w.tonRows[i], w.tonVals[i]].forEach((t) => this.sledzPalec(t, otworz))
    }
    // Powrót także przyciskiem - gest działa, ale przycisk widać.
    w.tonBack = this.button(150, 398, 180, 54, 20, 'Wróć', SIDE_COLOR, () => this.showView(VIEW_DONE))
  },

  budujSterowanie(w) {
    // ---- Widok: sterowanie ----
    // Dwa przyciski zamiast trzech. Pomijanie ćwiczenia stąd zniknęło:
    // do następnego przechodzi się strzałką z boku tarczy, a niezrobione
    // serie i tak widać w podsumowaniu.
    w.ctrlTime = this.text(90, 50, 300, 64, 48, FG, hmUI.text_style.NONE)
    w.ctrlState = this.text(90, 112, 300, 30, 18, DIM, hmUI.text_style.NONE)
    w.ctrlPause = this.button(96, 166, 288, 84, 27, 'WSTRZYMAJ', 0x3a2a12, () => { this.togglePause() })
    w.ctrlEnd = this.button(96, 266, 288, 84, 27, 'ZAKOŃCZ', GREEN, () => { this.showView(VIEW_DONE) })
    w.ctrlHint = this.text(110, 372, 260, 30, 16, DIM)
  },

  budujStart(w) {
    // ---- Widok: start treningu ----
    w.startTitle = this.text(70, 44, 340, 44, 28, DIM)
    w.units = []
    for (let i = 0; i < 4; i++) {
      const btn = this.button(70, 104 + i * 80, 340, 72, 26, '', GREY, () => { this.startUnit(i) })
      w.units.push(btn)
    }
  },

  // ---- Widoczność i przejścia --------------------------------------------

  /**
   * Widoczność - ale tylko wtedy, gdy się zmienia.
   *
   * Każdy zapis idzie do warstwy natywnej. Jedno przejście między ekranami
   * robiło ich ponad sto, z czego prawie wszystkie ustawiały to, co już
   * było - a gest złożony w ich trakcie przepadał, bo wątek był zajęty.
   */
  setVisible(widget, visible) {
    if (!widget) return
    const chciane = !!visible
    if (widget.widoczny === chciane) return
    widget.widoczny = chciane
    widget.setProperty(hmUI.prop.VISIBLE, chciane)
  },

  /** Kolor napisu - tak samo, tylko gdy się zmienia. */
  kolor(widget, color) {
    if (!widget || widget.barwa === color) return
    widget.barwa = color
    widget.setProperty(hmUI.prop.MORE, { color: color })
  },

  /** Napis - tak samo, tylko gdy się zmienia. */
  setText(widget, value) {
    if (!widget) return
    const tekst = String(value)
    if (widget.tekst === tekst) return
    widget.tekst = tekst
    widget.setProperty(hmUI.prop.MORE, { text: tekst })
  },

  /**
   * Zmiana ekranu - od razu, bez animacji.
   *
   * Byla tu czarna zaslona zjezdzajaca z ekranu w szescdziesieciu klatkach
   * na sekunde. Pelnoekranowy prostokat w ruchu to przerysowanie calej
   * tarczy w kazdej klatce, a po nim jeszcze odbudowa wszystkich przyciskow -
   * cwierc sekundy, w ktorej palec nie byl slyszany. Przy kilku przejsciach
   * na serie to wlasnie bylo czuc jako lag.
   */
  showView(view) {
    const bylo = this.state.view
    this.state.view = view
    this.pauzaPodsumowania(bylo, view)
    this.applyVisibility()
    this.paint()
    if (view === VIEW_DONE || view === VIEW_CONTROL) this.send('STATE', {}, false)
  },

  /**
   * Potwierdzenie kolorem: tlo licznika serii na chwile zmienia barwe.
   *
   * Byl tu blysk na caly ekran, gasnacy w animacji przezroczystosci. Ten sam
   * problem co z zaslona przejscia: kazda klatka to cala tarcza od nowa,
   * a dluzszy blysk trwal prawie sekunde - akurat wtedy, gdy przychodzi
   * kolejne klikniecie. Kolor wciaz mowi, co weszlo, a kosztuje dwa zapisy.
   */
  flash(color, ms) {
    const btn = this.w && this.w.count
    if (!btn) return
    if (this.flashTimer) clearTimeout(this.flashTimer)
    this.setBtn(btn, { normal_color: color })
    this.flashTimer = this.zegar('blysk', () => {
      this.flashTimer = null
      this.setBtn(btn, { normal_color: 0x000000 })
    }, ms)
  },

  setMessage(text) {
    this.state.message = text
    this.applyVisibility()
    if (text) this.setText(this.w.message, text)
  },

  /**
   * Czy ekran zaslania komunikat albo pytanie o wznowienie.
   *
   * Pod zaslona nic nie moze sie pokazac. Liczyl sie dotad sam komunikat,
   * wiec tykniecie zegara w przerwie odslanialo bursztynowy luk na pytaniu
   * "Czy chcesz wznowic trening?", a odczyt kalorii - stan wysylki.
   */
  zakryte() {
    return !!(this.state.message || this.state.pauseAsk)
  },

  applyVisibility() {
    const w = this.w
    if (!w) return
    // Ekran, ktory zaraz stanie, musi juz istniec - patrz [zbuduj].
    // Pod komunikatem nic nie stoi, wiec nic nie trzeba stawiac.
    if (this.state.pauseAsk && !this.state.message) this.zbuduj('pauza')
    if (!this.zakryte()) this.zbuduj(this.state.view)
    // Ekrany jeszcze niezbudowane nie maja swoich tablic widgetow.
    const lista = (x) => x || []
    const msg = !!this.state.message
    // Pytanie o wznowienie zasłania każdy ekran, tak jak komunikat.
    const ask = !msg && !!this.state.pauseAsk
    const hide = msg || ask
    const view = this.state.view
    const sets = !hide && view === VIEW_SETS
    const edit = !hide && view === VIEW_EDIT
    const done = !hide && view === VIEW_DONE
    const ctrl = !hide && view === VIEW_CONTROL
    const start = !hide && view === VIEW_START
    const stats = !hide && view === VIEW_STATS
    const heart = !hide && view === VIEW_HEART
    const tons = !hide && view === VIEW_TONS
    const column = COLUMN.indexOf(view)

    this.setVisible(w.message, msg)
    this.setVisible(w.retry, msg)

    this.setVisible(w.clock, !hide && column >= 0)
    if (!hide && column >= 0) this.paintWallClock()
    ;[w.pauseTitle, w.pauseSub, w.pauseGo, w.pauseBack].forEach((x) => this.setVisible(x, ask))

    // Na serii licznik i czas serii, w przerwie - odliczanie na środku.
    // Strzałki stoją na bokach w obu fazach: pytanie o zapas zajmuje dół
    // tarczy i już ich nie wypiera, więc w przerwie da się od razu przejść
    // do następnego ćwiczenia.
    const resting = sets && this.resting()
    const pytamy = sets && this.askingRir()
    ;[w.hr, w.hrIcon, w.name, w.phase, w.prev, w.next]
      .forEach((x) => this.setVisible(x, sets))
    ;[w.count, w.timer].forEach((x) => this.setVisible(x, sets && !resting))
    ;[w.restTime, w.restNext].forEach((x) => this.setVisible(x, resting))
    ;[w.loadBg, w.load, w.exPos].forEach((x) => this.setVisible(x, sets && !pytamy))
    ;[w.rirAsk].concat(lista(w.rirRow)).forEach((x) => this.setVisible(x, pytamy))
    const luki = sets ? this.ringCount() : 0
    lista(w.ring).forEach((arc, i) => this.setVisible(arc, i < luki))
    ;[w.statTime, w.statTimeLabel, w.statLine, w.statSets, w.statSetsLabel,
      w.statKcal, w.statKcalLabel, w.statVolume, w.statVolumeLabel]
      .concat(lista(w.statIcons))
      .forEach((x) => this.setVisible(x, stats))
    // Stan wysyłki tylko wtedy, gdy coś czeka.
    this.setVisible(w.statSync, stats && this.czeka() > 0)
    ;[w.heartLabel, w.heartValue, w.heartIcon, w.heartUnit, w.heartAxis,
      w.heartAxisL, w.heartAxisR, w.heartRange]
      .concat(lista(w.heartZones))
      .forEach((x) => this.setVisible(x, heart))
    const samples = this.state.hrLog.length
    lista(w.bars).forEach((bar, i) => this.setVisible(bar, heart && i < samples))
    ;[w.editName, w.editCardW, w.wLabel, w.wMinus, w.wValue, w.wPlus,
      w.editCardR, w.rLabel, w.rMinus, w.rValue, w.rPlus, w.editHint]
      .forEach((x) => this.setVisible(x, edit))
    ;[w.doneTitle, w.doneTime, w.doneSets, w.doneSetsL, w.doneSplit, w.doneKcal, w.doneKcalL,
      w.doneSkip, w.doneBtn, w.doneBack, w.doneHint, w.doneHandle]
      .forEach((x) => this.setVisible(x, done))
    const waga = !hide && view === VIEW_WEIGHT
    ;[w.wagaTytul, w.wagaTlo, w.wagaPrzecinek, w.wagaOk].concat(lista(w.wagaKolka))
      .forEach((x) => this.setVisible(x, waga))
    const log = !hide && view === VIEW_LOG
    const fix = !hide && view === VIEW_FIX
    // Pytanie o skasowanie serii zasłania poprawkę.
    const pytanie = fix && !!this.state.fixConfirm
    ;[w.logTitle, w.logSub, w.logHint].concat(lista(w.logHead)).forEach((x) => this.setVisible(x, log))
    // Wiersze dziennika, tonazu i brakow licza sie tylko dla ekranu, ktory
    // stoi. Liczone dotad przy kazdym nacisnieciu, dla wszystkich trzech naraz,
    // choc poza swoim ekranem i tak sa schowane.
    const wiersze = log ? this.logRows() : []
    const odWiersza = log ? this.logFrom() : 0
    lista(w.logRows).forEach((row, i) => {
      const jest = log && odWiersza + i < wiersze.length
      this.setVisible(row, jest)
      this.setVisible(w.logLines[i], jest)
      w.logCells[i].forEach((c) => this.setVisible(c, jest))
    })
    ;[w.fixName, w.fixTitleBg, w.fixDivider, w.fixTitle, w.fixWLabel, w.fixWMinus, w.fixWValue, w.fixWPlus,
      w.fixRLabel, w.fixRMinus, w.fixRValue, w.fixRPlus,
      w.fixRirLabel, w.fixSave, w.fixDelete].forEach((x) => this.setVisible(x, fix && !pytanie))
    lista(w.fixRirRow).forEach((x) => this.setVisible(x, fix && !pytanie))
    ;[w.delTitle, w.delSub, w.delNo, w.delYes].forEach((x) => this.setVisible(x, pytanie))
    ;[w.tonTitle, w.tonSub, w.tonBack].forEach((x) => this.setVisible(x, tons))
    const wTon = tons ? this.tonShown() : []
    lista(w.tonRows).forEach((row, i) => {
      const r = tons ? wTon[i] : null
      this.setVisible(row, !!r)
      this.setVisible(w.tonHits[i], !!r && !r.more)
      this.setVisible(w.tonVals[i], !!r && !r.more)
      const ile = r && !r.more ? this.tonDotCount(r) : 0
      w.tonDots[i].forEach((d, j) => this.setVisible(d, j < ile))
    })
    ;[w.ctrlTime, w.ctrlState, w.ctrlPause, w.ctrlEnd, w.ctrlHint]
      .forEach((x) => this.setVisible(x, ctrl))
    this.setVisible(w.startTitle, start)
    const units = this.state.units || []
    lista(w.units).forEach((btn, i) => this.setVisible(btn, start && i < units.length))
  },

  // ---- Stan lokalny ------------------------------------------------------

  current() {
    const list = (this.state.data && this.state.data.exercises) || []
    return list[this.state.index] || null
  },

  /**
   * Trening tak, jak go widac na zegarku: stan od telefonu plus wszystko,
   * co jeszcze czeka w kolejce.
   *
   * Dotad liczba serii brala sie z osobnego licznika niepotwierdzonych,
   * a dziennik serii - wylacznie z odpowiedzi telefonu. Te dwie rzeczy
   * rozjezdzaly sie przy kazdym opoznieniu: ekran cwiczenia mowil
   * "zrobione 3 z 3", a dziennik pokazywal dwie serie, bez zapasu podanego
   * do drugiej, a przy innych cwiczeniach - nic. Poprawka serii wracala do
   * starych liczb, bo dziennik czekal na telefon.
   *
   * Teraz jedno i drugie wynika z tego samego: z ostatniego stanu telefonu
   * i z polecen, ktore jeszcze do niego nie doszly. Liczone raz na zmiane
   * stanu albo kolejki, nie przy kazdym malowaniu.
   */
  nakladka() {
    const data = this.state.data
    const outbox = this.state.outbox || []
    const n = this.nakl
    if (n && n.d === data && n.o === outbox && n.v === (this.wersja || 0)) return n

    const ex = {}
    ;((data && data.exercises) || []).forEach((e) => {
      ex[e.id] = {
        done: e.done || 0,
        entries: (e.entries || []).map((w) => ({
          id: w.id, ref: w.ref, weight: w.weight, reps: w.reps,
          rir: w.rir === undefined || w.rir === null ? -1 : w.rir,
          warmup: !!w.warmup,
          doneAt: w.doneAt
        }))
      }
    })
    const sid = this.state.sessionId
    outbox.forEach((poz) => {
      const p = poz.p || {}
      // Zaleglosc z innego treningu nie nalezy do tego, ktory widac.
      if (p.sid && sid && String(p.sid) !== String(sid)) return
      this.nalozOp(ex, poz.m, p, poz.cid, null)
    })

    let sets = 0
    let reps = 0
    let ton = 0
    // Plan wykonany - liczony tutaj, nie brany z telefonu. Odpowiedz samym
    // potwierdzeniem flagi nie niesie, a stan sprzed niej by klamal.
    const lista = (data && data.exercises) || []
    const complete = lista.length > 0 &&
      lista.every((e) => ex[e.id] && ex[e.id].done >= (e.sets || 0))
    for (const id in ex) {
      ex[id].entries.forEach((w) => {
        if (w.warmup) return
        sets += 1
        reps += w.reps || 0
        ton += (w.weight || 0) * (w.reps || 0)
      })
    }
    const wynik = {
      d: data, o: outbox, v: this.wersja || 0, ex: ex,
      totals: {
        sets: sets, reps: reps, tonnage: ton,
        complete: complete
      }
    }
    this.nakl = wynik
    return wynik
  },

  /** Kolejka albo stan zmienione w miejscu - widok trzeba policzyc od nowa. */
  zmienione() {
    this.wersja = (this.wersja || 0) + 1
  },

  /**
   * Jedno polecenie nalozone na serie cwiczen.
   *
   * Ta sama funkcja liczy widok z kolejki i wpisuje do stanu polecenia juz
   * potwierdzone - dzieki temu seria wyglada tak samo przed wyslaniem i po.
   *
   * @param ex mapa id cwiczenia -> { done, entries }
   * @param setId numer od telefonu, gdy polecenie SET jest juz potwierdzone
   */
  nalozOp(ex, m, p, cid, setId) {
    const znajdz = () => {
      for (const id in ex) {
        const lista = ex[id].entries
        for (let i = 0; i < lista.length; i++) {
          const w = lista[i]
          if ((p.setId && w.id === p.setId) || (p.ref && w.ref === p.ref)) {
            return { e: ex[id], i: i }
          }
        }
      }
      return null
    }
    if (m === 'SET') {
      const e = ex[p.exerciseId]
      if (!e) return
      // Ta sama seria juz jest - po numerze albo po godzinie zapisu. Telefon
      // wykonal polecenie, a odpowiedz zginela albo jeszcze leci, wiec ono
      // dalej czeka w kolejce - a pelny stan od telefonu niesie juz te serie.
      // Dopisana drugi raz liczyla sie podwojnie: licznik przeskakiwal na
      // nastepne cwiczenie przed ostatnia seria, podsumowanie zamykalo trening
      // z seria, ktorej nie bylo, a spoznione potwierdzenie dopisywalo ja
      // do stanu na stale.
      const juz = e.entries.filter((w) => (setId && w.id === setId) ||
        (p.doneAt && w.doneAt === p.doneAt))[0]
      if (juz) {
        if (setId && !juz.id) juz.id = setId
        // Dalsze polecenia kolejki wskazuja te serie znacznikiem SET.
        if (!juz.ref) juz.ref = cid
        return
      }
      const w = {
        weight: p.weight, reps: p.reps,
        rir: p.rir === undefined || p.rir === null ? -1 : p.rir,
        warmup: false
      }
      if (setId) w.id = setId
      else w.ref = cid
      // Godzina zapisu jest tozsamoscia serii - po niej poznajemy ja w stanie
      // od telefonu, zanim dojdzie potwierdzenie z numerem.
      if (p.doneAt) w.doneAt = p.doneAt
      e.entries.push(w)
      e.done += 1
      return
    }
    if (m === 'EDIT') {
      const f = znajdz()
      if (!f) return
      const w = f.e.entries[f.i]
      if (p.weight !== undefined) w.weight = p.weight
      if (p.reps !== undefined) w.reps = p.reps
      if (p.rir !== undefined) w.rir = p.rir
      return
    }
    if (m === 'RIR') {
      let f = znajdz()
      if (!f) {
        // Starszy zapis bez wskazania serii - telefon wezmie ostatnia.
        const e = ex[p.exerciseId]
        if (!e || !e.entries.length) return
        f = { e: e, i: e.entries.length - 1 }
      }
      f.e.entries[f.i].rir = p.rir === undefined ? -1 : p.rir
      return
    }
    if (m === 'DELETE') {
      const f = znajdz()
      if (!f) return
      f.e.entries.splice(f.i, 1)
      f.e.done = Math.max(0, f.e.done - 1)
      return
    }
    if (m === 'UNDO') {
      const e = ex[p.exerciseId]
      if (!e || !e.entries.length) return
      e.entries.pop()
      e.done = Math.max(0, e.done - 1)
    }
  },

  /**
   * Potwierdzone polecenie wpisane na stale do stanu.
   *
   * Odpowiedz telefonu nie zawsze nadaje sie do pokazania - zaleglosc
   * z innego treningu, odpowiedz bez stanu. Polecenie znika jednak z kolejki
   * i bez tego wpisu seria znikalaby tez z ekranu, az do nastepnej odpowiedzi.
   */
  wpiszPotwierdzone(poz, setId) {
    const data = this.state.data
    if (!data || !data.exercises) return
    const p = poz.p || {}
    if (p.sid && this.state.sessionId && String(p.sid) !== String(this.state.sessionId)) return
    const ex = {}
    data.exercises.forEach((e) => {
      if (!e.entries) e.entries = []
      ex[e.id] = e
    })
    this.nalozOp(ex, poz.m, p, poz.cid, setId)
    this.zmienione()
  },

  /** Serie cwiczenia, z tymi jeszcze w kolejce. */
  shownDone(ex) {
    const e = this.nakladka().ex[ex.id]
    return e ? e.done : (ex.done || 0)
  },

  /**
   * Ile polecen zmieniajacych serie tego treningu czeka na telefon.
   * Kolor licznika mowi, czy to, co widac, juz jest w bazie.
   */
  pendingCount() {
    const sid = this.state.sessionId
    let n = 0
    ;(this.state.outbox || []).forEach((x) => {
      if (x.m !== 'SET' && x.m !== 'DELETE' && x.m !== 'UNDO') return
      if (x.p && x.p.sid && sid && String(x.p.sid) !== String(sid)) return
      n += 1
    })
    return n
  },

  /**
   * Czy trening ze stanu od telefonu zakonczylismy juz tutaj - po numerze albo
   * po znaczniku zegarka, bo FINISH niesie ten, ktory sesja miala w chwili
   * zakonczenia.
   */
  zakonczonyTutaj(data) {
    const numer = data.sessionId !== undefined && data.sessionId !== null ? String(data.sessionId) : ''
    const znacznik = data.localId ? String(data.localId) : ''
    if (!numer && !znacznik) return false
    return (this.state.outbox || []).some((x) => {
      if (x.m !== 'FINISH' || !x.p || x.p.sid === undefined || x.p.sid === null) return false
      const sid = String(x.p.sid)
      return sid === numer || sid === znacznik
    })
  },

  /** Czy w kolejce czeka cokolwiek dla tej sesji. */
  czekaDla(sid) {
    if (!sid) return false
    return (this.state.outbox || []).some((x) => x.p && String(x.p.sid) === String(sid))
  },

  /**
   * Czy plan jest wykonany - licząc po swojemu, nie po telefonie.
   *
   * Telefon zna tylko serie: dla niego ćwiczenie zostawione strzałką jest
   * po prostu niezrobione, więc trening z takim ćwiczeniem nigdy nie
   * pokazałby podsumowania.
   *
   * Patrzymy tylko w przód, tak samo jak [advance]. Ostatnia seria
   * ostatniego ćwiczenia kończy trening nawet wtedy, gdy coś po drodze
   * zostało - bo wtedy właśnie skończyłeś, a nie cofnąłeś się do planu.
   */
  localComplete() {
    const list = (this.state.data && this.state.data.exercises) || []
    if (!list.length) return false
    for (let i = this.state.index; i < list.length; i++) {
      const ex = list[i]
      if (this.shownDone(ex) < ex.sets) return false
    }
    return true
  },

  /**
   * Czego w planie zabrakło: całe ćwiczenia i pojedyncze serie.
   *
   * Idzie na podsumowanie, bo po treningu trudno odtworzyć z pamięci,
   * czy ćwiczenie się ominęło świadomie, czy po prostu wypadło.
   */
  gaps() {
    const list = (this.state.data && this.state.data.exercises) || []
    const names = []
    let sets = 0
    list.forEach((ex) => {
      const done = this.shownDone(ex)
      if (done >= ex.sets) return
      sets += ex.sets - done
      if (done === 0) names.push(ex.name)
    })
    return { names: names, sets: sets }
  },

  /**
   * Czy pytamy teraz o zapas powtórzeń.
   *
   * Tylko w przerwie i tylko gdy jest co opisać - czyli gdy telefon zdążył
   * potwierdzić ostatnią serię i nie ma ona jeszcze wpisanego zapasu.
   * Po wybraniu rząd znika, żeby strzałki wróciły na swoje miejsce.
   */
  /**
   * Czy pytamy teraz o zapas powtórzeń.
   *
   * Wyłącznie ze stanu zegarka. Wcześniej trzeba było znaleźć zapisaną serię
   * w danych od telefonu - a te przychodzą dopiero z odpowiedzią, więc rząd
   * pojawiał się z opóźnieniem, a bez łączności nie pojawiał się wcale.
   */
  askingRir() {
    return this.state.phase === PHASE_REST && !!this.state.rirFor
  },

  /** Czy trwa przerwa - wtedy środek tarczy odlicza zamiast liczyć serie. */
  resting() {
    return this.state.phase === PHASE_REST
  },

  /** Ile łuków pierścienia widać: w przerwie dwa, na serii - po jednym na serię. */
  ringCount() {
    if (this.resting()) return 2
    const ex = this.current()
    return ex ? Math.max(1, Math.min(RING_MAX, ex.sets || 1)) : 0
  },

  /** Łuk - tylko gdy coś się zmienia, jak każdy inny zapis do widgetu. */
  luk(arc, start, end, color) {
    // Pół stopnia, nie cały: przy całych stopniach łuk przerwy szedł
    // widocznymi skokami. Porównanie niżej dalej odcina zapisy bez zmiany.
    const s = Math.round(start / LUK_KROK_DEG) * LUK_KROK_DEG
    const e = Math.round(end / LUK_KROK_DEG) * LUK_KROK_DEG
    const l = arc.luk
    if (l.start_angle === s && l.end_angle === e && l.color === color) return
    arc.luk = { start_angle: s, end_angle: e, color: color }
    arc.setProperty(hmUI.prop.MORE, {
      x: px(RING_XY), y: px(RING_XY), w: px(RING_WH), h: px(RING_WH),
      start_angle: s, end_angle: e, color: color, line_width: px(RING_LINE)
    })
  },

  /**
   * Następny krok łuku przerwy - tak, żeby jeden krok był połową stopnia.
   *
   * Przy dwóch minutach to co 167 ms, przy minucie co 83 ms. Zapis jest
   * jeden i tylko wtedy, gdy kąt naprawdę się zmienił ([luk]). Pod palcem
   * krok przepada: przez chwilę po dotyku łuk stoi, a wątek należy do
   * przycisku - lagi przycisków brały się właśnie z pracy w tle w tej chwili.
   */
  planujLuk(total) {
    if (this.lukTimer || !(total > 0)) return
    const ms = Math.max(LUK_MIN_MS, Math.min(1000, Math.round((total * 1000 * LUK_KROK_DEG) / 360)))
    this.lukTimer = this.zegar('luk', () => {
      this.lukTimer = null
      if (!this.w || this.state.message || this.state.pauseAsk ||
        this.state.view !== VIEW_SETS || !this.resting()) return
      if (this.zajeteRysowaniem()) this.planujLuk(total)
      else this.paintRing()
    }, ms)
  },

  /**
   * Pierścień na krawędzi tarczy.
   *
   * Na serii: odcinek na serię, z przerwą między nimi - zrobione turkusowe,
   * bieżąca w kolorze licznika, reszta szara. W przerwie: szary okrąg
   * i bursztynowy łuk tego, co z przerwy zostało. Ile serii za tobą widać
   * kątem oka, bez czytania liczby.
   */
  paintRing() {
    const w = this.w
    if (!w || !w.ring || this.state.view !== VIEW_SETS || this.zakryte()) return
    const ex = this.current()
    if (this.resting()) {
      // Łuk ubywa po pół stopnia, na własnym zegarze (patrz [planujLuk]).
      // Skok co pięć sekund dawał cięcia po 15 stopni, a co sekundę -
      // po 3, wciąż widoczne jako ucinanie.
      const since = this.fazaSek()
      const total = ex && ex.restSec > 0 ? ex.restSec : 0
      // Bez zaplanowanej przerwy łuk stoi pełny - nie ma czego odliczać.
      const zostalo = total > 0 ? Math.max(0, Math.min(1, 1 - since / total)) : 1
      this.luk(w.ring[0], -90, 270, RING_TODO)
      // Łuk zerowej długości bywa rysowany jako kropka - stąd ukrycie.
      this.setVisible(w.ring[1], zostalo > 0.005)
      // Ubywa od góry zgodnie ze wskazówkami zegara: koniec stoi na
      // dwunastej, a początek goni go jak wskazówka.
      this.luk(w.ring[1], -90 + 360 * (1 - zostalo), 270, AMBER)
      // Wstrzymana przerwa stoi - zegar łuku nie ma czego przesuwać.
      if (zostalo > 0 && !this.state.pauzaOd) this.planujLuk(total)
      return
    }
    if (!ex) return
    const n = this.ringCount()
    const done = this.shownDone(ex)
    const seg = 360 / n
    const biezacy = this.pendingCount() > 0 ? PENDING : ACCENT
    for (let i = 0; i < n; i++) {
      const start = -90 + i * seg + RING_GAP_DEG / 2
      const color = i < done ? RING_DONE : (i === done ? biezacy : RING_TODO)
      this.luk(w.ring[i], start, start + seg - RING_GAP_DEG, color)
    }
  },

  /**
   * Zapas powtórzeń dla serii, którą właśnie skończyłeś.
   *
   * Czwarty przycisk znaczy "trzy albo więcej". Dokładniejsza skala nie ma
   * sensu: ludzie i tak zaniżają zapas o mniej więcej jedno powtórzenie,
   * a cztery pola trafia się kciukiem bez patrzenia.
   */
  setRir(value) {
    const r = this.state.rirFor
    if (!r) return
    this.buzz()
    this.state.rirFor = null
    this.applyVisibility()
    this.paintSets()
    this.remember()
    // Zapis sprzed tej zmiany trzymal tu sam numer cwiczenia.
    if (typeof r !== 'object') {
      this.queue('RIR', { exerciseId: r, rir: value })
      this.wyslijZaraz()
      return
    }
    this.opiszSerie(r.ref, r.ex, { rir: value })
    // Zapas zamyka serie - leci od razu, razem z nia, gdy jeszcze czekala.
    this.wyslijZaraz()
    // Zapas do ostatniej serii planu - to byla ostatnia rzecz przed koncem.
    if (this.koniecTimer) this.pokazKoniec()
  },

  /**
   * Koniec planu, rozpoznany na zegarku.
   *
   * Podsumowanie pokazywala dotad wylacznie odpowiedz telefonu na ostatnia
   * serie. Z telefonem w szatni ta odpowiedz nie przychodzila wcale - ostatnia
   * seria ostatniego cwiczenia nie konczyla treningu i ekran stal na serii.
   * Zegarek wie sam, ze plan jest zrobiony: liczy serie z kolejki.
   *
   * Nie od razu: po ostatniej serii pada jeszcze pytanie o zapas. Wybor
   * zapasu albo kilka sekund ciszy - i wtedy podsumowanie.
   */
  zaplanujKoniec() {
    if (this.koniecTimer) clearTimeout(this.koniecTimer)
    this.koniecTimer = this.zegar('koniec planu', () => this.pokazKoniec(), KONIEC_MS)
  },

  pokazKoniec() {
    if (this.koniecTimer) {
      clearTimeout(this.koniecTimer)
      this.koniecTimer = null
    }
    if (this.state.wasComplete || !this.localComplete()) return
    // Podsumowanie wskakuje tylko w miejsce ekranow treningu - z dziennika
    // czy poprawki nie wyrywamy, tam sie wlasnie cos robi.
    if (COLUMN.indexOf(this.state.view) < 0 || this.state.message) return
    this.state.wasComplete = true
    this.remember()
    this.showView(VIEW_DONE)
  },

  /**
   * Zmiana serii wskazanej znacznikiem polecenia, ktore ja zalozylo.
   *
   * Seria, ktora jeszcze nie wyszla z zegarka, dostaje zmiane wprost
   * w swoim poleceniu - bez osobnego polecenia i bez zgadywania, ktora to.
   * Wczesniej zapas lecial jako "dla ostatniej serii cwiczenia" i gdy
   * w kolejce czekalo kilka serii, trafial w zla - albo w nic.
   *
   * Seria juz wyslana dostaje polecenie z jej numerem, a gdy numeru jeszcze
   * nie znamy - ze znacznikiem, ktory telefon sam zamieni na numer.
   */
  opiszSerie(ref, exerciseId, zmiany) {
    const poz = this.czekajacaSeria(ref)
    if (poz) {
      for (const k in zmiany) poz.p[k] = zmiany[k]
      this.zmienione()
      this.rememberOutbox()
      return
    }
    const setId = this.state.acked[ref]
    const p = Object.assign({ exerciseId: exerciseId }, zmiany)
    if (setId) p.setId = setId
    else this.wskazSerie(p, ref)
    this.queue(zmiany.weight !== undefined || zmiany.reps !== undefined ? 'EDIT' : 'RIR', p)
  },

  /**
   * Wskazanie serii, ktorej numeru jeszcze nie znamy: znacznik polecenia SET
   * i godzina, ktora mu nadalismy.
   *
   * Znacznik telefon pamieta tylko w pamieci - zrestartowany miedzy seria
   * a zapasem juz go nie zna. Godzina zapisu lezy w bazie co do milisekundy,
   * wiec po niej telefon znajdzie te serie i wtedy.
   */
  wskazSerie(p, ref) {
    p.ref = ref
    const set = (this.state.outbox || []).filter((x) => x.m === 'SET' && x.cid === ref)[0]
    if (set && set.p && set.p.doneAt) p.doneAt = set.p.doneAt
    return p
  },

  /**
   * Polecenie SET o tym znaczniku, o ile jeszcze ani razu nie wyszlo.
   *
   * Tylko takie wolno zmieniac w miejscu. Wyslane moglo juz zostac wykonane
   * bez odpowiedzi - ponowione trafiloby wtedy na telefonie w pamiec powtorek
   * i zmiana przepadlaby po cichu.
   */
  czekajacaSeria(ref) {
    if (!ref) return null
    const lista = this.state.outbox || []
    for (let i = 0; i < lista.length; i++) {
      const x = lista[i]
      if (x.m === 'SET' && x.cid === ref) return x.s ? null : x
    }
    return null
  },

  /**
   * Sumy do pokazania - z tego samego widoku co serie i dziennik.
   *
   * Licza sie z wpisow, nie z liczb przyslanych przez telefon, bo tamte
   * dotycza tylko tego, co juz dojechalo.
   */
  sumy() {
    return this.nakladka().totals
  },

  /**
   * Przepisanie kolejki na numer, ktory nadal telefon.
   *
   * Polecenia wyslane przed polaczeniem niosa nasz wlasny znacznik sesji.
   * Od chwili, gdy telefon nada jej numer, to ta sama sesja - bez tego
   * reszta kolejki wygladala jak zaleglosc z innego treningu i jej
   * odpowiedzi przestawaly odswiezac ekran.
   */
  przepiszKolejke(stary, nowy) {
    if (!stary || !nowy) return
    let zmiana = false
    ;(this.state.outbox || []).forEach((x) => {
      if (x.p && x.p.sid === stary) { x.p.sid = String(nowy); zmiana = true }
    })
    if (zmiana) { this.zmienione(); this.rememberOutbox() }
  },

  /** Ile polecen czeka na telefon. */
  czeka() {
    return (this.state.outbox || []).length
  },

  /**
   * Jedna linijka o tym, co jeszcze nie dojechalo.
   *
   * Dotad nie bylo tego nigdzie: kolejka pracowala w ciszy, a jedynym
   * znakiem byla zolta godzina, ktora mowi o braku odpowiedzi, nie
   * o zaleglosci. Trening mogl wiec lezec w zegarku cala noc i nic na
   * ekranie tego nie zdradzalo.
   */
  syncText() {
    const n = this.czeka()
    if (!n) return this.state.syncDone ? 'Wysłane do telefonu' : 'Nic do wysłania'
    const co = n === 1 ? '1 rzecz' : n + ' rzeczy'
    return (this.state.offline ? 'Czeka ' : 'Wysyłam ') + co
  },

  paintSync() {
    const w = this.w
    if (!w || !w.statSync) return
    const n = this.czeka()
    this.setVisible(w.statSync, n > 0 && !this.zakryte() && this.state.view === VIEW_STATS)
    if (!n) return
    this.setText(w.statSync, this.syncText())
    this.kolor(w.statSync, n ? (this.state.offline ? AMBER : PENDING) : DIM)
  },

  /**
   * Zmiana dlugosci kolejki - jedyne miejsce, ktore o niej mowi na glos.
   *
   * Opustoszenie kolejki to wydarzenie: wlasnie wtedy trening jest juz
   * w bazie na telefonie i mozna odlozyc zegarek. Dlatego jedna wibracja,
   * tylko przy przejsciu z "cos czeka" na "nic nie czeka".
   */
  zmianaKolejki() {
    const n = this.czeka()
    const bylo = this.state.syncWas || 0
    this.state.syncWas = n
    // Bez wibracji: wysyłka do telefonu dzieje się w tle i nie jest
    // zdarzeniem na treningu. Wibracja "dojechało" trafiała w środek
    // przerwy po każdej serii, a stan kolejki i tak widać na ekranie.
    if (bylo && !n) this.state.syncDone = true
    if (n) this.state.syncDone = false
    const view = this.state.view
    if (this.state.built && !this.state.message) {
      if (view === VIEW_STATS) this.paintSync()
      else if (view === VIEW_START) this.paintStart()
      else if (view === VIEW_DONE) this.paintDone()
      // Odpowiedz telefonu nie przemalowuje juz ekranu serii - kolor
      // licznika (czeka / w bazie) zmienia sie wiec tutaj.
      else if (view === VIEW_SETS && this.state.data) this.paintCount()
    }
  },

  /** Serie policzone lokalnie, razem z tymi jeszcze niepotwierdzonymi. */
  shownTotalSets() {
    const list = (this.state.data && this.state.data.exercises) || []
    let n = 0
    list.forEach((ex) => { n += this.shownDone(ex) })
    return n
  },

  // ---- Rysowanie ---------------------------------------------------------

  paint() {
    if (!this.state.built || this.state.message) return
    if (!this.state.data && this.state.view !== VIEW_START) return
    // Swiezo zbudowany ekran stoi caly widoczny - widocznosc ustawia
    // [applyVisibility], zanim cokolwiek sie na nim namaluje.
    if (!this.zakryte() && this.zbuduj(this.state.view)) this.applyVisibility()
    switch (this.state.view) {
      case VIEW_SETS: this.paintSets(); break
      case VIEW_EDIT: this.paintEdit(); break
      case VIEW_DONE: this.paintDone(); break
      case VIEW_CONTROL: this.paintControl(); break
      case VIEW_START: this.paintStart(); break
      case VIEW_STATS: this.paintStats(); break
      case VIEW_HEART: this.paintHeart(); break
      case VIEW_LOG: this.paintLog(); break
      case VIEW_FIX: this.paintFix(); break
      case VIEW_WEIGHT: this.paintCiezar(); break
      case VIEW_TONS: this.paintTons(); break
    }
  },

  paintSets() {
    const w = this.w
    const ex = this.current()
    if (!ex) return

    this.paintName(ex.name)
    this.paintCount()
    // Ciężar i powtórzenia podpisane, bez surowego "x". To są te same
    // wartości, które pójdą do dziennika po naciśnięciu - czyli to, co
    // ustawiłeś na ekranie obok, a nie zakres z planu.
    this.paintLoad(
      (ex.hasWeight
        ? this.num(this.state.weight) + ' ' + this.jednostkaKg(ex) + ' · '
        : '') + this.state.reps + ' pow.'
    )
    const list = (this.state.data && this.state.data.exercises) || []
    this.setText(w.exPos, 'ćwiczenie ' + (this.state.index + 1) + ' z ' + list.length)
    if (this.resting()) {
      const done = this.shownDone(ex)
      this.setText(w.restNext, done >= ex.sets
        ? 'ćwiczenie zrobione'
        : 'seria ' + (done + 1) + ' z ' + ex.sets)
    }
    this.paintClock()
  },

  /**
   * Jednostka ciężaru na zegarku: samo "kg".
   *
   * Telefon podaje przy hantlach "kg / hantel". Na telefonie jest na to
   * miejsce, na tarczy nie - a że ciężar jest na jeden hantel, wie każdy,
   * kto go trzyma.
   */
  jednostkaKg(ex) {
    return String((ex && ex.unit) || 'kg').split(' / ')[0]
  },

  /** Ciężar i powtórzenia w pigułce - nieruchomo i w całości. */
  paintLoad(tekst) {
    const w = this.w.load
    if (!w || w.tekst === tekst) return
    w.tekst = tekst
    // Mierzymy tylko nowy napis: to zapytanie do systemu, a ekran serii
    // maluje się przy każdym naciśnięciu.
    const pismo = LOAD_SIZES.filter((r) => this.textWidth(tekst, r) <= LOAD_W)[0] ||
      LOAD_SIZES[LOAD_SIZES.length - 1]
    const zmiany = { text: tekst }
    if (pismo !== (w.pismo || LOAD_SIZES[0])) zmiany.text_size = px(pismo)
    w.pismo = pismo
    w.setProperty(hmUI.prop.MORE, zmiany)
  },

  /**
   * Licznik serii i jego kolor - turkusowy, dopoki cos czeka na telefon.
   *
   * Osobno od reszty ekranu, bo potwierdzenie od telefonu zmienia wylacznie
   * kolor: nie ma po co przemalowywac nazwy ani ciezaru.
   */
  paintCount() {
    const ex = this.current()
    if (!ex || !this.w || !this.w.count) return
    const done = this.shownDone(ex)
    // Sama liczba „2 / 4" - słowo „SERIA" stoi nad nią osobno.
    this.setBtn(this.w.count, {
      text: Math.min(done + 1, ex.sets) + ' / ' + ex.sets,
      text_size: px(COUNT_SIZE),
      color: this.pendingCount() > 0 ? PENDING : ACCENT
    })
    this.paintRing()
  },

  /**
   * Nazwa ćwiczenia, a gdy nie mieści się w tarczy - przewijana.
   *
   * "Wyciskanie hantli nad głową w siadzie z oparciem" nie wejdzie
   * w okrąg w żadnym rozmiarze, w jakim dałoby się to jeszcze czytać.
   * Zawijanie na dwie linijki zjadało miejsce licznikowi serii, więc
   * nazwa jedzie w lewo i wraca - tak, żeby dało się przeczytać całość,
   * nie patrząc na nią dłużej niż chwilę.
   *
   * Szerokość liczymy z przybliżenia, bo tekstu nie da się tu zmierzyć.
   * Pomyłka w jedną stronę zostawia margines, w drugą - urywa ogon,
   * więc liczymy z zapasem.
   */
  /**
   * Szerokość napisu w pikselach.
   *
   * Liczenie po znakach było z grubsza i zawsze w górę: w nazwie z wąskimi
   * literami myliło się o kilkadziesiąt pikseli i nazwa mieszcząca się na
   * ekranie i tak jeździła na boki. System umie to zmierzyć naprawdę,
   * a stara arytmetyka zostaje na wypadek, gdyby nie umiał.
   */
  textWidth(text, size) {
    const rozmiar = size || NAME_SIZE
    try {
      const wymiar = hmUI.getTextLayout(String(text), {
        text_size: px(rozmiar), text_width: 0, wrapped: 0
      })
      if (wymiar && wymiar.width > 0) return wymiar.width
    } catch (e) {}
    return Math.ceil(String(text).length * NAME_CHAR_W * rozmiar / NAME_SIZE)
  },

  paintName(text) {
    const w = this.w.name
    if (this.lastName === text) return
    this.lastName = text
    this.setText(w, text)

    // Każda zmiana nazwy unieważnia poprzedni przejazd. Bez tego przejście
    // z długiej nazwy na krótką zostawiało animację chodzącą w kółko przez
    // resztę treningu - a ta zjada klatki i wszystko zaczyna się kleić.
    this.nameRun = (this.nameRun || 0) + 1
    if (this.nameTimer) {
      clearTimeout(this.nameTimer)
      this.nameTimer = null
    }

    const szer = this.textWidth(text)
    if (szer <= NAME_BOX_W) {
      w.setProperty(hmUI.prop.MORE, {
        x: px(NAME_X), y: px(NAME_Y), w: px(NAME_BOX_W), h: px(NAME_H),
        align_h: hmUI.align.CENTER_H
      })
      return
    }

    const nadmiar = szer - NAME_BOX_W
    w.setProperty(hmUI.prop.MORE, {
      x: px(NAME_X), y: px(NAME_Y), w: px(szer), h: px(NAME_H),
      align_h: hmUI.align.LEFT
    })
    this.slideName(nadmiar, -1)
  },

  /**
   * Jeden przejazd nazwy, po którym sam zawraca.
   *
   * Dwa kroki w jednym zleceniu z `anim_repeat: -1` zachowywały się dziwnie:
   * napis raz skakał w prawo i wyłaniał się z lewej, raz odbijał w pół drogi,
   * a czasem dwoił się na ekranie. Z `anim_auto_destroy: 0` kolejne wywołanie
   * dokładało animację do poprzedniej, zamiast ją zastąpić - stąd dwa napisy.
   *
   * Teraz leci jeden krok, sprząta się po sobie, a zawrotkę zleca dopiero
   * jego wywołanie zwrotne. Znacznik `nameRun` unieważnia starą pętlę, gdy
   * ćwiczenie zmieni się w trakcie przejazdu.
   */
  slideName(nadmiar, kierunek) {
    const w = this.w.name
    if (!w || nadmiar <= 0) return

    const bieg = (this.nameRun || 0) + 1
    this.nameRun = bieg

    const czas = Math.max(900, nadmiar * 14)
    const od = kierunek < 0 ? NAME_X : NAME_X - nadmiar
    const doo = kierunek < 0 ? NAME_X - nadmiar : NAME_X

    const zawroc = () => {
      if (this.nameRun !== bieg) return
      // Jeden przejazd tam i z powrotem, potem nazwa stoi od poczatku.
      // Chodzila dotad w kolko przez caly czas cwiczenia - a dluga nazwa
      // to kazde cwiczenie z hantlami na lawce - i animacja w tle zjadala
      // klatki, ktorych potrzebowaly przyciski.
      if (kierunek > 0 || this.state.view !== VIEW_SETS) return
      this.nameTimer = this.zegar('nazwa', () => {
        if (this.nameRun !== bieg) return
        this.slideName(nadmiar, -kierunek)
      }, NAME_HOLD_MS)
    }

    try {
      w.setProperty(hmUI.prop.ANIM, {
        anim_steps: [{
          anim_prop: hmUI.prop.X,
          anim_from: od,
          anim_to: doo,
          anim_rate: 'linear',
          anim_duration: czas,
          anim_offset: 0
        }],
        anim_fps: 30,
        anim_auto_start: 1,
        anim_auto_destroy: 1,
        anim_repeat: 0,
        anim_complete_func: zawroc
      })
    } catch (e) {
      // Bez animacji zostaje nazwa dosunięta do lewej - ucięta, ale
      // czytelna od początku, a początek niesie najwięcej.
    }
  },

  paintStats() {
    const w = this.w
    if (!w.statRows) return
    const data = this.state.data || {}
    // Tak samo jak zegar obok - z decyzja zegarka, ktora jeszcze czeka na
    // telefon. Sam `data.paused` mowil "CZAS TRENINGU" nad stojacym czasem.
    const paused = this.paused()
    this.setText(w.statTime, this.clock(this.sessionSeconds()))
    this.setText(w.statTimeLabel, paused ? 'WSTRZYMANY' : 'CZAS TRENINGU')
    this.kolor(w.statTimeLabel, paused ? AMBER : ACCENT)
    const plan = ((data.exercises) || []).reduce((n, ex) => n + (ex.sets || 0), 0)
    this.wiersz(w.statRows[1], String(this.shownTotalSets()),
      plan ? 'z ' + plan + ' serii' : 'serii')
    this.wiersz(w.statRows[0], this.kcalText(),
      this.state.kcalFail ? 'kcal - brak zgody' : 'kcal')
    this.kolor(w.statKcalLabel, this.state.kcalFail ? AMBER : DIM)
    const ton = Math.round(this.sumy().tonnage || 0)
    this.wiersz(w.statRows[2],
      ton >= 1000 ? this.num(Math.round(ton / 100) / 10) + ' t' : ton + ' kg', 'objętości')
    this.paintSync()
  },

  /**
   * Liczba i podpis w jednym wierszu: podpis dosuwa się do prawej
   * krawędzi liczby. Przesunięcie tylko wtedy, gdy liczba zmieniła
   * szerokość - kalorie rosną co kilka sekund, a szerokość rzadko.
   */
  wiersz(r, tekst, opis) {
    // Bez zmiany napisu nie ma czego mierzyc. Ekran czasu woła to co sekunde
    // dla trzech wierszy, a pomiar to wolanie do systemu - szesc na sekunde
    // (zmierzone w check.js: 60 pomiarow na 10 s przy 10 zapisach), prawie
    // zawsze dla tych samych napisow.
    if (r.uklad && r.tekst === tekst && r.opis === opis) return
    r.tekst = tekst
    r.opis = opis
    this.setText(r.liczba, tekst)
    this.setText(r.podpis, opis)
    const wl = this.textWidth(tekst, STAT_NUM_SIZE)
    const wp = this.textWidth(opis, STAT_LABEL_SIZE)
    const x0 = Math.round(DEVICE_WIDTH / 2 - (STAT_ICON + STAT_GAP + wl + 8 + wp) / 2)
    // Przesunięcie tylko wtedy, gdy zmieniła się szerokość - kalorie rosną
    // co kilka sekund, a liczba cyfr rzadko.
    const uklad = x0 + ':' + wl + ':' + wp
    if (r.uklad === uklad) return
    r.uklad = uklad
    r.ikona.setProperty(hmUI.prop.MORE, {
      x: px(x0), y: px(r.y + (STAT_ROW_H - STAT_ICON) / 2), src: r.src
    })
    const xl = x0 + STAT_ICON + STAT_GAP
    r.liczba.setProperty(hmUI.prop.MORE, { x: px(xl), y: px(r.y), w: px(wl + 6), h: px(STAT_ROW_H) })
    r.podpis.setProperty(hmUI.prop.MORE, {
      x: px(xl + wl + 8), y: px(r.y), w: px(wp + 6), h: px(STAT_ROW_H)
    })
  },

  /**
   * Kolor dla tętna: od razu widać, czy to jeszcze rozgrzewka, czy już próg.
   *
   * Bez progów z telefonu zostaje biel. Malowanie stref z wieku zgadniętego
   * na oko dawałoby kolory, które kłamią - a kolor czyta się szybciej niż
   * liczbę i właśnie dlatego musi być prawdziwy.
   */
  hrColor(bpm) {
    const z = this.state.zones
    if (!z || !bpm) return FG
    if (bpm < z.easy) return ZONE_EASY
    if (bpm < z.aerobic) return ZONE_AEROBIC
    if (bpm < z.tempo) return ZONE_TEMPO
    if (bpm < z.anaerobic) return ZONE_ANAEROBIC
    return ZONE_MAX
  },

  /** Numer strefy 0-4 albo -1, gdy telefon nie przysłał progów. */
  hrZone(bpm) {
    const z = this.state.zones
    if (!z || !bpm) return -1
    if (bpm < z.easy) return 0
    if (bpm < z.aerobic) return 1
    if (bpm < z.tempo) return 2
    if (bpm < z.anaerobic) return 3
    return 4
  },

  /** Ten sam kolor przygaszony - strefy, w których akurat nie jesteś. */
  ciemny(c) {
    const r = (c >> 16) & 0xff, g = (c >> 8) & 0xff, b = c & 0xff
    return (Math.round(r * 0.3) << 16) | (Math.round(g * 0.3) << 8) | Math.round(b * 0.3)
  },

  hrZoneName(bpm) {
    const z = this.state.zones
    if (!z || !bpm) return ''
    if (bpm < z.easy) return 'spokój'
    if (bpm < z.aerobic) return 'rozgrzewka'
    if (bpm < z.tempo) return 'tlenowa'
    if (bpm < z.anaerobic) return 'beztlenowa'
    return 'maksymalna'
  },

  /**
   * Kalorie albo powód, dla którego ich nie ma.
   *
   * Zero znaczyło dotąd dwie zupełnie różne rzeczy: "nic jeszcze nie
   * spaliłeś" i "czujnik milczy". Pierwsze jest prawdą przez pierwszą
   * minutę treningu, drugie trzeba naprawić - więc muszą wyglądać inaczej.
   */
  kcalText() {
    // Wyliczenie z tętna jest tu lepsze od czujnika i to ono rządzi;
    // czujnik zostaje jako wyjście awaryjne, gdy nie znamy ani masy,
    // ani wieku i nie ma z czego liczyć.
    if (this.state.burn) return String(Math.round(this.state.burnKcal))
    if (this.state.kcalFail) return 'x'
    if (!this.state.kcalSeen) return '-'
    return String(Math.round(this.state.kcal))
  },

  /** Sama liczba, bez wykresu - woła to czujnik kilka razy na sekundę. */
  paintHeartValue() {
    if (!this.state.built) return
    // Tętno przychodzi co sekundę przez cały trening. Malowanie go na
    // ekranie, którego nie widać, to praca za darmo na wątku, którego
    // potrzebują przyciski.
    const widac = this.state.view === VIEW_SETS || this.state.view === VIEW_HEART
    if (!widac || this.zakryte()) return
    const value = this.state.hr > 0 ? String(this.state.hr) : '--'
    const kolor = this.hrColor(this.state.hr)
    // Tetno przychodzi co sekunde przez caly trening. Kolor i polozenie
    // serca pisaly sie przy kazdym odczycie - trzy zapisy do widgetow
    // na sekunde, prawie zawsze z ta sama wartoscia.
    this.setText(this.w.hr, value)
    this.kolor(this.w.hr, kolor)
    this.kolor(this.w.hrIcon, kolor)
    this.placeHeart(value)
    if (this.state.view === VIEW_HEART) this.paintHeartTop()
  },

  /**
   * Serce przy lewej krawędzi liczby.
   *
   * Liczba stoi na środku ekranu, a jej szerokość zależy od tego, czy
   * tętno ma dwie cyfry czy trzy. Stałe miejsce na serce oznaczałoby
   * więc raz dziurę, raz nachodzenie - dosuwamy je do wyliczonej
   * krawędzi, zamiast przesuwać liczbę ze środka.
   */
  placeHeart(value) {
    if (this.w.hrIcon.cyfr === value.length) return
    this.w.hrIcon.cyfr = value.length
    const half = (value.length * HR_DIGIT_W) / 2
    const right = Math.round(DEVICE_WIDTH / 2 - half - HR_GAP)
    this.w.hrIcon.setProperty(hmUI.prop.MORE, {
      x: px(right - HR_ICON_W), y: px(70), w: px(HR_ICON_W), h: px(46)
    })
  },

  /**
   * Góra ekranu tętna: liczba z sercem, nazwa strefy i łuk stref.
   *
   * Woła to czujnik co sekundę, więc każdy zapis tylko przy zmianie -
   * łuk przemalowuje się, gdy zmienia się strefa, nie gdy tętno.
   */
  paintHeartTop() {
    const w = this.w
    if (!w.heartZones) return
    const bpm = this.state.hr
    const value = bpm > 0 ? String(bpm) : '--'
    const strefa = this.hrZone(bpm)
    this.setText(w.heartValue, value)
    this.setText(w.heartLabel, (this.hrZoneName(bpm) || 'tętno').toUpperCase())
    this.kolor(w.heartLabel, strefa >= 0 ? ZONE_COLORS[strefa] : DIM)
    // Serce przy lewej krawędzi liczby, jak na ekranie serii.
    if (w.heartIcon.cyfr !== value.length) {
      w.heartIcon.cyfr = value.length
      const prawa = Math.round(DEVICE_WIDTH / 2 - (value.length * HEART_DIGIT_W) / 2 - 14)
      w.heartIcon.setProperty(hmUI.prop.MORE, {
        x: px(prawa - 44), y: px(120), w: px(44), h: px(46)
      })
    }
    w.heartZones.forEach((arc, i) => {
      const start = ZONE_ARC_FROM + i * ZONE_ARC_STEP + 2
      const kolor = strefa < 0 ? GREY : (i === strefa ? ZONE_COLORS[i] : this.ciemny(ZONE_COLORS[i]))
      this.luk(arc, start, start + ZONE_ARC_STEP - 4, kolor)
    })
  },

  /**
   * Tętno z przebiegiem z tej sesji.
   *
   * Skala dopasowuje się do zebranych próbek, bo stały zakres 50-190 spłaszcza
   * wszystko do kilku pikseli - przy pracy na 120-140 nie widać wtedy ani
   * wejścia w serię, ani zejścia w przerwie. Słupki w kolorach stref:
   * od razu widać, ile z ostatnich minut było w której.
   */
  paintHeart() {
    const w = this.w
    const log = this.state.hrLog
    // Ekran jeszcze niezbudowany - nie ma czego malowac (patrz [zbuduj]).
    if (!w.bars) return
    // Slupki przelaczaja widocznosc same - pod zaslona wyszlyby na wierzch.
    if (this.zakryte()) return
    this.paintHeartTop()
    this.setText(w.heartUnit, 'uderzeń na minutę')

    if (!log.length) {
      this.setText(w.heartRange, 'zbieram pomiary...')
      this.kolor(w.heartRange, DIM)
      this.setText(w.heartAxisL, '')
      this.setText(w.heartAxisR, '')
      w.bars.forEach((bar) => this.setVisible(bar, false))
      return
    }

    let lo = log[0]
    let hi = log[0]
    let suma = 0
    for (let i = 0; i < log.length; i++) {
      if (log[i] < lo) lo = log[i]
      if (log[i] > hi) hi = log[i]
      suma += log[i]
    }
    // Zakres i średnia mówią o całej sesji, słupki o ostatnich minutach -
    // inaczej "minimum" znaczyłoby minimum z dwóch minut i wychodziło
    // absurdalnie wysoko zaraz po serii.
    const sekundy = Math.round((log.length * BAR_EVERY_MS) / 1000)
    this.setText(w.heartAxisL, sekundy < 60 ? '-' + sekundy + ' s' : '-' + Math.round(sekundy / 60) + ' min')
    this.setText(w.heartAxisR, 'teraz')
    const sr = this.state.hrCnt
      ? Math.round(this.state.hrSum / this.state.hrCnt)
      : Math.round(suma / log.length)
    this.setText(
      w.heartRange,
      'min ' + (this.state.hrMin || lo) + '    śr ' + sr + '    max ' + (this.state.hrMax || hi)
    )
    this.kolor(w.heartRange, FG)

    const floor = lo - 5
    const span = Math.max(hi - floor, 20)
    w.bars.forEach((bar, i) => {
      if (i >= log.length) {
        this.setVisible(bar, false)
        return
      }
      let frac = (log[i] - floor) / span
      if (frac < 0.06) frac = 0.06
      if (frac > 1) frac = 1
      const h = Math.round(frac * BAR_MAX_H)
      const strefa = this.hrZone(log[i])
      const kolor = strefa >= 0 ? ZONE_COLORS[strefa] : HEART
      // Slupek, ktory sie nie zmienil, zostaje. Dopoki wykres sie zapelnia,
      // nowa probka dokleja jeden slupek, a przepisywalo sie wszystkie.
      if (bar.wysokosc !== h || bar.barwa !== kolor) {
        bar.wysokosc = h
        bar.barwa = kolor
        bar.setProperty(hmUI.prop.MORE, {
          x: px(BAR_X0 + i * (BAR_W + BAR_GAP)), y: px(BAR_BASE - h),
          w: px(BAR_W), h: px(h), radius: px(3),
          color: kolor
        })
      }
      this.setVisible(bar, true)
    })
  },

  paintEdit() {
    const w = this.w
    if (!w.editName) return
    const ex = this.current()
    if (!ex) return
    this.setText(w.editName, ex.name)
    this.setText(w.wLabel, ex.hasWeight && ex.unit ? 'CIĘŻAR · ' + this.jednostkaKg(ex).toUpperCase() : 'CIĘŻAR')
    this.setText(w.wValue, ex.hasWeight ? this.num(this.state.weight) : '-')
    this.setText(w.rLabel, 'POWTÓRZENIA')
    this.setText(w.rValue, String(this.state.reps))
  },

  paintDone() {
    const w = this.w
    if (!w.doneTitle) return
    const jednostka = this.jednostkaTreningu()
    this.setText(w.doneTitle, jednostka && jednostka.name ? jednostka.name : 'Podsumowanie')
    this.setText(w.doneTime, this.clock(this.sessionSeconds()))
    const serii = this.sumy().sets || 0
    const plan = ((this.state.data && this.state.data.exercises) || [])
      .reduce((n, ex) => n + (ex.sets || 0), 0)
    this.setText(w.doneSets, String(serii))
    this.setText(w.doneSetsL, plan ? 'z ' + plan + ' serii' : this.serie(serii))
    this.setText(w.doneKcal, this.kcalText())
    this.setText(w.doneKcalL, 'kcal')
    this.setText(w.doneSkip, this.gapsText())
    this.kolor(w.doneSkip, this.gaps().sets ? AMBER : PENDING)
    this.setText(w.doneHint, this.odrzuconeText() || '')
  },

  /**
   * Skok z listy ćwiczeń wprost na to ćwiczenie - zrobione, żeby dołożyć
   * serię, pominięte, żeby je zrobić. Ogon "i jeszcze N" nie prowadzi nigdzie.
   */
  otworzCwiczenie(i) {
    const r = this.tonShown()[i]
    if (!r || r.more) return
    const list = (this.state.data && this.state.data.exercises) || []
    const ex = list[r.idx]
    if (!ex) return
    this.state.index = r.idx
    this.ustawPropozycje(ex)
    this.state.editedFor = null
    this.state.phase = PHASE_SET
    this.state.phaseSince = Date.now()
    this.remember()
    this.showView(VIEW_SETS)
  },

  /** Zapisane serie bieżącego ćwiczenia, od pierwszej. */
  logRows() {
    const ex = this.current()
    if (!ex) return []
    const e = this.nakladka().ex[ex.id]
    return (e && e.entries) || []
  },

  /**
   * Od której serii zaczyna się to, co widać.
   *
   * Dotąd widać było sześć pierwszych i koniec: siódma seria nie istniała
   * na tym ekranie, a przy ćwiczeniu z ośmioma nie dało się poprawić
   * żadnej z ostatnich dwóch. Okno przesuwa się gestem w dół i zawija.
   */
  logFrom() {
    const lista = this.logRows()
    if (lista.length <= LOG_ROWS) return 0
    const max = lista.length - LOG_ROWS
    return Math.min(this.state.logAt || 0, max)
  },

  /**
   * Gest w dół w dzienniku: kolejne serie.
   *
   * W górę wychodzi z ekranu i tak zostaje - wyjście jest ważniejsze od
   * przewijania w drugą stronę, a okno i tak zawija się na końcu listy.
   */
  logScroll() {
    const lista = this.logRows()
    if (lista.length <= LOG_ROWS) return false
    const max = lista.length - LOG_ROWS
    const teraz = this.logFrom()
    this.state.logAt = teraz >= max ? 0 : Math.min(teraz + LOG_ROWS, max)
    this.applyVisibility()
    this.paintLog()
    return true
  },

  paintLog() {
    const w = this.w
    if (!w.logRows) return
    const ex = this.current()
    if (!ex) return
    this.setText(w.logTitle, ex.name)
    const lista = this.logRows()
    const od = this.logFrom()
    let ton = 0
    lista.forEach((e) => { ton += (e.weight || 0) * (e.reps || 0) })
    const n = lista.length
    const slowo = n === 1 ? 'seria' : (n % 10 >= 2 && n % 10 <= 4 && (n % 100 < 10 || n % 100 >= 20)) ? 'serie' : 'serii'
    this.setText(w.logSub, n + ' ' + slowo + (ex.hasWeight && ton > 0
      ? ' · ' + (ton >= 1000 ? this.num(Math.round(ton / 100) / 10) + ' t' : Math.round(ton) + ' ' + this.jednostkaKg(ex))
      : ''))
    this.setText(w.logHead[1], ex.hasWeight ? this.jednostkaKg(ex).toUpperCase() : 'KG')
    lista.slice(od, od + LOG_ROWS).forEach((e, i) => {
      const c = w.logCells[i]
      this.setText(c[0], String(od + i + 1))
      this.setText(c[1], ex.hasWeight ? this.num(e.weight) : '-')
      this.setText(c[2], String(e.reps))
      const z = e.rir >= 0 ? e.rir : -1
      this.setText(c[3], z < 0 ? '-' : z >= 3 ? '3+' : String(z))
      this.kolor(c[3], z < 0 ? DIM : z === 0 ? RED : z === 1 ? AMBER : TEAL)
      // Najnowsza seria podświetlona - to ją poprawia się najczęściej.
      const kolor = od + i === n - 1 ? LOG_NEWEST : 0x000000
      if (w.logRows[i].tlo !== kolor) {
        w.logRows[i].tlo = kolor
        w.logRows[i].setProperty(hmUI.prop.MORE, {
          x: px(LOG_X), y: px(LOG_TOP + i * LOG_ROW_GAP), w: px(LOG_W), h: px(LOG_ROW_H),
          radius: px(12), color: kolor
        })
      }
    })
    // Podpis mówi, ile zostało poza oknem - inaczej nic nie zdradza,
    // że gest w dół w ogóle coś da.
    this.setText(
      w.logHint,
      lista.length === 0 ? 'brak zapisanych serii'
        : lista.length <= LOG_ROWS ? 'dotknij wiersza, by poprawić'
          : (od + 1) + '-' + Math.min(od + LOG_ROWS, lista.length) +
            ' z ' + lista.length + ' · w dół po resztę'
    )
  },

  /**
   * Poprawka zapisanej serii.
   *
   * Pomyłka w powtórzeniach trzeciej serii oznaczała dotąd cofanie trzech
   * i wpisywanie od nowa, zwykle już po treningu i z pamięci. Tu zmienia
   * się dokładnie tę jedną, po jej numerze.
   */
  openFix(i) {
    const lista = this.logRows()
    const wpis = lista[this.logFrom() + i]
    if (!wpis) return
    // Zapas z dziennika; -1 znaczy "nie podano" i tak też wraca na ekran.
    const zapas = (wpis.rir === undefined || wpis.rir === null) ? -1 : wpis.rir
    this.state.fix = {
      id: wpis.id, ref: wpis.ref, nr: this.logFrom() + i + 1,
      weight: wpis.weight, reps: wpis.reps, rir: zapas,
      exerciseId: (this.current() || {}).id
    }
    this.state.fixConfirm = false
    this.showView(VIEW_FIX)
  },

  paintFix() {
    const w = this.w
    if (!w.fixRirRow) return
    const fix = this.state.fix
    const ex = this.current()
    if (!fix || !ex) return
    this.setText(w.fixName, ex.name)
    // Ile z planu, nie ile zapisanych: po usunieciu jednej z trzech serii
    // stalo tu "SERIA 2 Z 2" i wygladalo, jakby cwiczenie sie skrocilo.
    // Serie dodatkowe wychodza poza plan - wtedy liczy sie to, co zapisane.
    this.setText(w.fixTitle, 'SERIA ' + fix.nr + ' Z ' +
      Math.max(ex.sets || 0, this.logRows().length))
    this.setText(w.fixWLabel, ex.hasWeight ? this.jednostkaKg(ex).toUpperCase() : 'KG')
    this.setText(w.fixWValue, ex.hasWeight ? this.num(fix.weight) : '-')
    this.setText(w.fixRValue, String(fix.reps))
    // Zapas napisany słowem, nie tylko podświetlony. Sam kolor przycisku
    // nie wystarczał: cztery szare pola i jedno zielone na małej tarczy
    // czyta się jak "wybierz", a nie jak "wtedy podałeś dwa" - a przy
    // serii bez zapasu nie różniło się to niczym od zapasu zerowego.
    const wybrany = (fix.rir === undefined || fix.rir === null) ? -1 : fix.rir
    this.setText(
      w.fixRirLabel,
      wybrany < 0 ? 'zapas: nie podano'
        : 'zapas: ' + (wybrany >= 3 ? '3+' : wybrany)
    )
    // Wybrany zapas w kolorze z dziennika: 0 czerwony, 1 bursztyn, 2+ turkus.
    const tla = [0x3a1f1f, 0x3a2a12, 0x0b4a42, 0x0b4a42]
    const napisy = [RED, AMBER, TEAL, TEAL]
    w.fixRirRow.forEach((btn, i) => {
      this.setBtn(btn, {
        normal_color: i === wybrany ? tla[i] : SIDE_COLOR,
        color: i === wybrany ? napisy[i] : FG
      })
    })
    // Pytanie mówi, którą serię zabiera - liczby, nie sam numer.
    this.setText(w.delTitle, 'Usunąć serię ' + fix.nr + '?')
    this.setText(w.delSub, (ex.hasWeight ? this.num(fix.weight) + ' ' + this.jednostkaKg(ex) + ' x ' : '') +
      fix.reps + ' powt.')
  },

  /** Zapas w poprawce: jedno naciśnięcie, ta sama skala co po serii. */
  fixSetRir(value) {
    const fix = this.state.fix
    if (!fix) return
    this.buzz()
    // Ponowne naciśnięcie tego samego zdejmuje zapas - inaczej raz podanego
    // nie dałoby się cofnąć, a pomyłka jest tu równie łatwa jak gdzie indziej.
    fix.rir = fix.rir === value ? -1 : value
    this.paintFix()
  },

  /**
   * Skasowanie serii - USUŃ otwiera pytanie, OK kasuje, X wycofuje.
   *
   * Dotąd drugie naciśnięcie tego samego przycisku ("NA PEWNO?") kasowało,
   * a dwa stuknięcia w jedno miejsce to dokładnie ta pomyłka, przed którą
   * pytanie miało chronić. Pytanie nie znika samo - uciekało, zanim się
   * zdecydowało. Wycofuje je X, każdy gest i przycisk z boku.
   */
  fixDelete() {
    if (!this.state.fix || this.state.fixConfirm) return
    this.state.fixConfirm = true
    this.buzz()
    this.applyVisibility()
    this.paintFix()
  },

  /** X na pytaniu o skasowanie, gest albo przycisk z boku. */
  wycofajUsuwanie() {
    if (!this.state.fixConfirm) return
    this.state.fixConfirm = false
    if (this.state.view !== VIEW_FIX) return
    this.applyVisibility()
    this.paintFix()
  },

  /** OK na pytaniu o skasowanie. */
  usunSerie() {
    const fix = this.state.fix
    if (!fix || !this.state.fixConfirm) return
    this.state.fixConfirm = false
    this.buzz()
    // Seria, ktora jeszcze nie wyszla z zegarka, znika razem z poleceniem -
    // telefon nigdy sie o niej nie dowie. Wyslana dostaje polecenie kasowania.
    // Dziennik i licznik licza sie z kolejki, wiec seria znika z ekranu od razu.
    const czeka = fix.ref ? this.czekajacaSeria(fix.ref) : null
    if (czeka) {
      this.state.outbox = (this.state.outbox || []).filter((x) =>
        x !== czeka && !(x.p && x.p.ref === fix.ref))
      this.rememberOutbox()
      this.zmianaKolejki()
    } else if (fix.id) {
      this.queue('DELETE', { setId: fix.id })
    } else if (fix.ref) {
      const setId = this.state.acked[fix.ref]
      this.queue('DELETE', setId
        ? { setId: setId }
        : this.wskazSerie({ exerciseId: fix.exerciseId }, fix.ref))
    }
    const r = this.state.rirFor
    if (r && typeof r === 'object' && fix.ref && r.ref === fix.ref) this.state.rirFor = null
    this.trzymajEkran(fix.exerciseId)
    this.showView(VIEW_LOG)
  },

  /**
   * Poprawka dotyczy zapisu, nie nastepnej serii.
   *
   * Telefon podstawia na nastepna serie to, co stoi w ostatniej zapisanej.
   * Po poprawce ostatniej serii jego odpowiedz niosla wiec poprawione liczby
   * i ekran serii przestawial sie na nie: seria poprawiona z osmiu na szesc
   * powtorzen zmieniala tez cel kolejnej, a skasowana - cofala go do tej
   * sprzed niej. Trzymamy to, co stoi na ekranie, tak samo jak po recznej
   * zmianie plusem: do nastepnej zapisanej serii albo do zmiany cwiczenia.
   */
  trzymajEkran(exerciseId) {
    const ex = this.current()
    if (!ex || ex.id !== exerciseId) return
    this.state.editedFor = ex.id
    this.remember()
  },

  fixStep(co, dir) {
    const fix = this.state.fix
    const ex = this.current()
    if (!fix || !ex) return
    if (co === 'r') {
      const v = fix.reps + dir
      if (v < 1) return
      fix.reps = v
    } else {
      if (!ex.hasWeight) return
      // Bez ruszania ciezaru na nastepna serie: szlo to dotad przez ten sam
      // przycisk co edycja, wiec poprawka starej serii przestawiala tez
      // propozycje na nowa.
      const nowa = this.krokCiezaru(ex, fix.weight, dir)
      if (nowa === null) return
      fix.weight = nowa
    }
    this.paintFix()
  },

  /**
   * Zapis poprawki - najpierw do kolejki, potem na ekran.
   *
   * Odwrotna kolejnosc to byl ten blad, w ktorym poprawka "wracala do
   * poprzedniego stanu": dziennik malowal sie od razu, ze starych liczb
   * z ostatniej odpowiedzi telefonu, i stal tak, dopoki poprawka nie
   * dojechala - bez lacznosci do konca treningu.
   */
  saveFix() {
    const fix = this.state.fix
    if (!fix) return
    this.state.fixConfirm = false
    this.buzz()
    const zmiany = { weight: fix.weight, reps: fix.reps, rir: fix.rir }
    if (fix.id) this.queue('EDIT', Object.assign({ setId: fix.id }, zmiany))
    else if (fix.ref) this.opiszSerie(fix.ref, fix.exerciseId, zmiany)
    this.trzymajEkran(fix.exerciseId)
    this.showView(VIEW_LOG)
  },

  /**
   * Tonaż każdego ćwiczenia z osobna.
   *
   * Liczony tutaj, nie na telefonie: zegarek ma zapisane serie każdego
   * ćwiczenia, więc nie ma po co pytać - a po treningu i tak chce się to
   * zobaczyć od razu, nie po synchronizacji.
   *
   * Serie rozgrzewkowe pomijamy, tak samo jak w sumie całkowitej.
   */
  tonRows() {
    const lista = (this.state.data && this.state.data.exercises) || []
    const out = []
    const widok = this.nakladka().ex
    lista.forEach((ex) => {
      // Z widoku, nie z samej odpowiedzi telefonu: bez lacznosci telefon
      // nie przysyla nic, a serie i tak sa - czekaja w kolejce.
      const e = widok[ex.id]
      const wpisy = ((e && e.entries) || []).filter((w) => !w.warmup)
      const ton = wpisy.reduce((suma, e) => suma + e.weight * e.reps, 0)
      out.push({
        name: ex.name,
        idx: out.length,
        sets: wpisy.length,
        planned: ex.sets || 0,
        ton: Math.round(ton),
        reps: wpisy.reduce((n, e) => n + e.reps, 0),
        hasWeight: !!ex.hasWeight
      })
    })
    return out
  },

  /** Czy jest co pokazać na ekranie ćwiczeń - choć jedna seria. */
  tonAny() {
    return this.tonRows().some((r) => r.sets > 0)
  },

  /** Wiersze na ekran, z ogonem "i jeszcze N", gdy się nie mieszczą. */
  tonShown() {
    const wiersze = this.tonRows()
    if (wiersze.length <= TON_ROWS) return wiersze
    const widoczne = wiersze.slice(0, TON_ROWS - 1)
    widoczne.push({ more: true, name: 'i jeszcze ' + (wiersze.length - (TON_ROWS - 1)) })
    return widoczne
  },

  tonDotCount(r) {
    return Math.min(TON_DOTS, Math.max(r.planned, r.sets))
  },

  paintTons() {
    const w = this.w
    if (!w.tonRows) return
    const suma = this.tonRows().reduce((n, r) => n + r.ton, 0)
    const wiersze = this.tonShown()
    this.setText(w.tonTitle, 'Ćwiczenia')
    this.setText(w.tonSub, 'razem ' + suma + ' kg')
    w.tonRows.forEach((row, i) => {
      if (i >= wiersze.length) return
      const r = wiersze[i]
      if (r.more) {
        this.setText(row, r.name)
        this.kolor(row, DIM)
        return
      }
      // Nazwa ucina się wielokropkiem: liczba po prawej jest tu ważniejsza
      // niż ostatnie litery nazwy, którą i tak się zna.
      const pominiete = r.sets === 0
      this.setText(row, r.name)
      this.kolor(row, pominiete ? AMBER : FG)
      // Bez ciężaru tonaż wychodzi zero i nic nie mówi - wtedy powtórzenia.
      this.setText(w.tonVals[i], pominiete ? '-'
        : (r.hasWeight ? r.ton + ' kg' : r.reps + ' powt.'))
      this.kolor(w.tonVals[i], pominiete ? AMBER : 0xc9ced2)
      // Prostokąt, jak przycisk, przyjmuje zmianę tylko z kompletem
      // położenia - sam kolor nie dochodzi (patrz wiersze dziennika).
      w.tonDots[i].forEach((d, j) => {
        if (j >= this.tonDotCount(r)) return
        // Brakująca seria na czerwono - szara ginęła na czarnym tle i wyglądała
        // jak ozdoba, a nie jak coś, czego nie zrobiłeś.
        const kolor = j < r.sets ? PENDING : RED
        if (d.barwa === kolor) return
        d.barwa = kolor
        d.setProperty(hmUI.prop.MORE, {
          x: px(82 + j * 15), y: px(TON_TOP + i * TON_GAP + 33), w: px(10), h: px(10),
          radius: px(5), color: kolor
        })
      })
    })
  },

  /** Jedna linijka o tym, czego w planie zabrakło. */
  gapsText() {
    const g = this.gaps()
    if (!g.sets) return 'Plan wykonany w całości'
    const braki = g.sets + ' ' + this.serie(g.sets)
    if (!g.names.length) return 'Brakuje ' + braki
    return 'Pominięte: ' + g.names.length + ' ćw.,  ' + braki
  },

  serie(n) {
    if (n === 1) return 'seria'
    const d = n % 10
    const s = n % 100
    if (d >= 2 && d <= 4 && (s < 12 || s > 14)) return 'serie'
    return 'serii'
  },

  /**
   * Co tyka na ekranie sterowania - wyłącznie napisy.
   *
   * Przyciski są tu celowo pominięte. [setBtn] wysyła komplet właściwości,
   * żeby wymusić przerysowanie po zasłonie przejścia, a wołane co sekundę
   * z zegara odbudowywało oba przyciski w kółko i rozsypywało ekran.
   */
  paintControlClock() {
    const paused = this.paused()
    this.setText(this.w.ctrlTime, this.clock(this.sessionSeconds()))
    this.setText(this.w.ctrlState, paused ? 'wstrzymany' : 'trwa')
  },

  paintControl() {
    const w = this.w
    const paused = this.paused()
    this.paintControlClock()
    this.setText(w.ctrlHint, 'przesuń w lewo, by wrócić')
    this.setBtn(w.ctrlPause, { text: paused ? 'WZNÓW' : 'WSTRZYMAJ' })
  },

  paintStart() {
    const w = this.w
    if (!w.units) return
    const units = this.state.units || []
    // Zaleglosc wyprzedza nazwe programu: po treningu to wazniejsza
    // wiadomosc niz to, jak nazywa sie plan.
    const czeka = this.czeka()
    // Odmowy telefonu po zaleglosci, ale przed nazwa programu: to jedyne
    // miejsce, w ktorym widac, ze cos z ostatniego treningu nie weszlo do bazy.
    const odrzucone = this.odrzuconeText()
    this.setText(w.startTitle, czeka
      ? this.syncText()
      : (odrzucone || this.state.program || 'Wybierz jednostkę'))
    this.kolor(w.startTitle, czeka || odrzucone ? AMBER : DIM)
    // Jednostka, która wypada w rotacji, jest podświetlona - po treningu
    // nie trzeba pamiętać, na czym się skończyło.
    units.slice(0, w.units.length).forEach((unit, i) => {
      this.setBtn(w.units[i], {
        text: unit.name + '   ' + unit.exercises + ' ćw.',
        normal_color: unit.next ? GREEN : GREY
      })
    })
  },

  // ---- Działania ---------------------------------------------------------

  /**
   * Dolny przycisk boczny - jedyny, którego trzeba szukać palcem.
   *
   * Na każdym ekranie robi to, co w tym miejscu ma sens, i nigdy nie
   * oddaje klawisza systemowi: z podsumowania i ze sterowania wraca do
   * serii, przy zerwanym połączeniu ponawia pytanie, a na wyborze
   * jednostki nie robi nic, bo trening trzeba wskazać świadomie.
   */
  sideButton() {
    // Przycisk z boku na pytaniu znaczy "tak" - ten sam, którym chciałeś
    // zacząć serię, więc drugie naciśnięcie wznawia bez szukania ekranu.
    if (this.state.pauseAsk && !this.state.message) {
      this.zapytajOWznowienie(true)
      return
    }
    if (this.state.message) {
      this.setMessage('Łączę...')
      this.send('STATE', {}, true)
      return
    }
    const view = this.state.view
    if (view === VIEW_START) return
    if (view === VIEW_FIX) {
      // Na pytaniu o skasowanie klawisz znaczy "nie" - kasuje tylko OK.
      if (this.state.fixConfirm) this.wycofajUsuwanie()
      else this.saveFix()
      return
    }
    // Klawisz przy wyborze ciezaru to OK - bez tego spadal na [press]
    // i zapisywal serie ze starym ciezarem.
    if (view === VIEW_WEIGHT) {
      this.zatwierdzCiezar()
      return
    }
    if (view === VIEW_LOG) {
      this.showView(VIEW_SETS)
      return
    }
    // Lista cwiczen to czesc podsumowania - klawisz wraca do niego. Bez
    // tego spadal na [press]: z listy po treningu przerzucal na serie
    // i zapisywal albo zaczynal serie.
    if (view === VIEW_TONS) {
      this.showView(VIEW_DONE)
      return
    }
    if (view === VIEW_DONE || view === VIEW_CONTROL) {
      this.showView(VIEW_SETS)
      return
    }
    this.press()
  },

  /**
   * Jeden przycisk, naprzemiennie.
   *
   * W trakcie serii kończy ją i zaczyna przerwę, w trakcie przerwy kończy
   * przerwę i zaczyna kolejną serię. Zapisujemy tylko przy tym pierwszym -
   * koniec przerwy niczego nie dodaje.
   *
   * Działa też z pozostałych ekranów karuzeli i z edycji ciężaru, więc
   * wracamy wtedy na główny: seria zapisana bez śladu na widoku wygląda
   * jak seria niezapisana. Z edycji leci dokładnie to, co tam ustawiłeś.
   */
  press() {
    const view = this.state.view
    // Ani zapis, ani start serii we wstrzymanym treningu - najpierw pytanie.
    // Poprawka, zapas i przeglądanie zostają, bo nie zaczynają niczego nowego.
    if (this.paused()) {
      this.zapytajOWznowienie()
      return
    }
    if (view === VIEW_EDIT) {
      // Z edycji zawsze zapis, nawet w trakcie przerwy. Po to się tam wchodzi:
      // ustawić ciężar i powtórzenia serii, która właśnie idzie do dziennika.
      this.showView(VIEW_SETS)
      this.saveSet()
      return
    }
    if (view !== VIEW_SETS) this.showView(VIEW_SETS)

    // Plan zrobiony i czeka na podsumowanie - przycisk go nie odwleka,
    // tylko je pokazuje. Nowa seria po koncu planu i tak zaczyna sie
    // z podsumowania jednym gestem.
    if (this.koniecTimer && view === VIEW_SETS) {
      this.pokazKoniec()
      return
    }
    if (this.state.phase === PHASE_REST) {
      // Start serii czuć tak samo jak zapis - para impulsów. To dwa końce
      // tej samej serii i oba potwierdza się bez patrzenia na ekran.
      this.buzzPara()
      this.flash(FLASH_REST, FLASH_REST_MS)
      this.state.phase = PHASE_SET
      this.state.phaseSince = Date.now()
      // Rząd zapasu znika razem z przerwą, a strzałki wracają na miejsce.
      // Bez tego zostawał na ekranie już w trakcie kolejnej serii.
      this.applyVisibility()
      this.paintSets()
      return
    }
    this.saveSet()
  },

  saveSet() {
    const ex = this.current()
    if (!ex) return

    // Bez blokady ponownego naciśnięcia. Stała tu sekunda przerwy na
    // wypadek przyciśnięcia przycisku dwa razy przy odkładaniu sztangi,
    // ale drugie naciśnięcie po prostu znikało i to właśnie czuło się
    // jak zacinanie. Serię zapisaną przez pomyłkę widać w dzienniku
    // i cofa się ją jednym naciśnięciem; naciśnięcie, które nic nie robi,
    // jest gorsze, bo nie wiadomo, czy w ogóle weszło.
    const now = Date.now()
    // Para krótkich impulsów: zapis czuć inaczej niż koniec przerwy, który
    // dalej szarpie jednym długim.
    this.buzzPara()
    this.restRang = false

    const id = ex.id
    const weight = this.state.weight
    const reps = this.state.reps

    // Najpierw do kolejki: licznik, dziennik i sumy licza sie z niej.
    const cid = this.queue('SET', {
      exerciseId: id, weight: weight, reps: reps, doneAt: now
    })
    const domkniete = this.shownDone(ex) >= ex.sets
    // Przeskok na kolejne ćwiczenie robimy sami, bez czekania na telefon -
    // inaczej szybkie klikanie pozwalało dobić 4/3 i 5/3.
    if (domkniete) this.advance()

    this.state.phase = PHASE_REST
    this.state.phaseSince = now

    // Bez podążania za telefonem. Odpowiedź niesie jego wskaźnik bieżącego
    // ćwiczenia, a ten przy ukończonym planie pokazuje ostatnie ćwiczenie -
    // dodatkowa seria na drugim przerzucała więc ekran na trzecie. Na którym
    // ćwiczeniu stoimy, wie zegarek: sam tu przyszedł strzałkami albo przez
    // [advance]. Telefon rozstrzyga ciężary, nie miejsce w planie.
    this.state.editedFor = null
    // O zapas pytamy dla tej serii, nie dla ćwiczenia, na które za chwilę
    // przeskoczy ekran po domknięciu poprzedniego.
    this.state.rirFor = { ex: id, ref: cid }
    this.remember()

    // Rząd zapasu pojawia się tutaj, a nie dopiero po odpowiedzi telefonu.
    // Widoczność zmienia wyłącznie [applyVisibility], a na tej ścieżce nikt
    // jej nie wołał: pytanie wisiało do pierwszej odpowiedzi z Bluetootha,
    // a bez zasięgu nie pokazywało się wcale. Malowanie dopiero po
    // ustawieniu [rirFor], bo podpis pod licznikiem zmienia się razem z nim.
    this.applyVisibility()
    this.paintSets()

    if (domkniete && !this.state.wasComplete && this.localComplete()) this.zaplanujKoniec()
    // Bez blysku. Po zapisie srodek tarczy zajmuje odliczanie przerwy, a licznik
    // jest schowany - blysk malowal niewidoczny przycisk, dwa razy na serie
    // (zapis przycisku to jego przerysowanie od nowa), a drugi raz akurat wtedy,
    // gdy kciuk szuka zapasu. Zapis czuc w nadgarstku ([buzzPara]).
  },

  /**
   * Następne ćwiczenie do zrobienia, zawsze w przód i nigdy wstecz.
   *
   * Najpierw szukało od początku planu, potem z zawinięciem na końcu -
   * obie wersje cofały na ćwiczenie zostawione świadomie, i to zwykle
   * przy ostatniej serii treningu. Koniec listy jest końcem: to, co
   * pominięte, zostaje do dobrania strzałką, jeśli naprawdę chcesz.
   */
  advance() {
    const list = (this.state.data && this.state.data.exercises) || []
    for (let i = this.state.index + 1; i < list.length; i++) {
      const ex = list[i]
      if (this.shownDone(ex) >= ex.sets) continue
      this.state.index = i
      this.ustawPropozycje(ex)
      this.state.editedFor = null
      return
    }
  },

  move(delta) {
    const list = (this.state.data && this.state.data.exercises) || []
    const next = this.state.index + delta
    if (next < 0 || next >= list.length) return
    this.state.index = next
    const ex = list[next]
    this.ustawPropozycje(ex)
    this.state.editedFor = null
    this.remember()
    this.paintSets()
  },

  /**
   * Ciezar i powtorzenia na nastepna serie cwiczenia - ta sama regula co
   * na telefonie (LiveSession.nextWeight): to, co stoi w ostatniej serii,
   * a przed pierwsza - plan.
   *
   * Dotad przychodzilo to z odpowiedzia telefonu po kazdej serii. Odkad
   * telefon odpowiada samym potwierdzeniem, zegarek liczy to sam - z serii
   * w kolejce i potwierdzonych, wiec tak samo z telefonem i bez niego.
   */
  ustawPropozycje(ex) {
    const e = this.nakladka().ex[ex.id]
    const wpisy = ((e && e.entries) || []).filter((w) => !w.warmup)
    const ost = wpisy[wpisy.length - 1]
    this.state.weight = ost && ost.weight !== undefined ? ost.weight : ex.weight
    this.state.reps = ost && ost.reps ? ost.reps : ex.reps
  },

  stepReps(delta) {
    const value = this.state.reps + delta
    if (value < 1) return
    this.state.reps = value
    const ex = this.current()
    if (ex) this.state.editedFor = ex.id
    this.paintEdit()
  },

  /**
   * Ciężar zmieniany lokalnie, krokiem policzonym przez telefon.
   *
   * Pytanie telefonu o następną możliwą wartość przy każdym naciśnięciu
   * oznaczało czekanie na Bluetooth. Telefon przysyła teraz krok razem ze
   * stanem i zapisuje ciężar tak, jak przyszedł.
   */
  stepWeight(dir) {
    const ex = this.current()
    if (!ex || !ex.hasWeight) return
    const nowa = this.krokCiezaru(ex, this.state.weight, dir)
    if (nowa === null) return
    this.state.weight = nowa
    this.state.editedFor = ex.id
    this.paintEdit()
  },

  // ---- Reczny wybor ciezaru ----------------------------------------------

  /** Dotkniecie liczby na edycji ([VIEW_EDIT]) albo w poprawce ([VIEW_FIX]). */
  otworzCiezar(skad) {
    const ex = this.current()
    if (!ex || !ex.hasWeight || this.zakryte() || this.state.view !== skad) return
    const fix = skad === VIEW_FIX ? this.state.fix : null
    if (skad === VIEW_FIX && (!fix || this.state.fixConfirm)) return
    const waga = Number(fix ? fix.weight : this.state.weight) || 0
    const ile = Math.round(waga * KOLKO_ULAMKI)
    this.state.wybor = {
      skad: skad, exId: ex.id, kg: Math.floor(ile / KOLKO_ULAMKI), ul: ile % KOLKO_ULAMKI, ruszone: false
    }
    this.kolko = null
    this.showView(VIEW_WEIGHT)
  },

  /** Powrot tam, skad przyszlo, bez zmiany ciezaru. */
  zamknijCiezar() {
    const s = this.state.wybor
    this.state.wybor = null
    this.kolko = null
    this.showView(s ? s.skad : VIEW_SETS)
  },

  /** OK. Dalej ta sama droga co po plusie, wiec kolejka i telefon bez zmian. */
  zatwierdzCiezar() {
    const s = this.state.wybor
    const ex = this.current()
    // Cwiczenie moglo sie zmienic pod spodem - ciezar nalezal do tamtego.
    if (!s || !ex || ex.id !== s.exId) { this.zamknijCiezar(); return }
    const waga = Math.round((s.kg + s.ul / KOLKO_ULAMKI) * 100) / 100
    if (waga <= 0) return
    // Nieruszony zostaje co do grama: 36,12 nie ma swojego miejsca na kolku.
    if (s.ruszone) {
      if (s.skad === VIEW_FIX) {
        if (this.state.fix) this.state.fix.weight = waga
      } else {
        this.state.weight = waga
        this.state.editedFor = ex.id
      }
    }
    this.zamknijCiezar()
  },

  paintCiezar() {
    const w = this.w
    const s = this.state.wybor
    const ex = this.current()
    if (!w.wagaOk || !s || !ex) return
    const ul = (n) => {
      const setne = ((n + KOLKO_ULAMKI) % KOLKO_ULAMKI) * 5
      return (setne < 10 ? '0' : '') + setne
    }
    this.setText(w.wagaTytul, 'CIĘŻAR · ' + this.jednostkaKg(ex).toUpperCase())
    this.setText(w.wagaKg.teraz, String(s.kg))
    this.setText(w.wagaKg.wyzej, s.kg < this.kolkoMax(s) ? String(s.kg + 1) : '')
    this.setText(w.wagaKg.nizej, s.kg > 0 ? String(s.kg - 1) : '')
    this.setText(w.wagaUl.teraz, ul(s.ul))
    this.setText(w.wagaUl.wyzej, ul(s.ul + 1))
    this.setText(w.wagaUl.nizej, ul(s.ul - 1))
    // Zera nie da sie zatwierdzic - widac to po przycisku.
    this.setBtn(w.wagaOk, { normal_color: s.kg + s.ul > 0 ? GREEN : SIDE_COLOR })
  },

  /** Ciezszy niz skala juz stoi - nie scinamy go przy pierwszym ruchu. */
  kolkoMax(s) {
    return Math.max(KOLKO_MAX_KG, s.kg)
  },

  /** Kolko na podana wartosc; koncowka chodzi w kolo i kilogramow nie rusza. */
  ustawKolko(co, ile) {
    const s = this.state.wybor
    if (!s) return
    const n = co === 'kg'
      ? Math.max(0, Math.min(this.kolkoMax(s), ile))
      : ((ile % KOLKO_ULAMKI) + KOLKO_ULAMKI) % KOLKO_ULAMKI
    if (n === s[co]) return
    s[co] = n
    s.ruszone = true
    this.paintCiezar()
  },

  /**
   * Palec na kolku. Osobno od [sledzPalec], bo tam ruch jest gestem, a tu
   * ma ciagnac liczby pod palcem. Ruch w bok zostaje gestem - wyjsciem.
   */
  sledzKolko(widget, co, krok) {
    if (typeof widget.addEventListener !== 'function' || !hmUI.event) return
    const ev = hmUI.event
    const na = (zdarzenie, fn) => {
      if (zdarzenie) widget.addEventListener(zdarzenie, (info) => this.pilnuj('kolko', () => fn(info)))
    }
    na(ev.CLICK_DOWN, (info) => {
      this.dotyk()
      const s = this.state.wybor
      this.kolko = {
        co: co, x0: info && info.x, y0: info && info.y, od: s ? s[co] : 0, czas: Date.now(), kier: null
      }
    })
    na(ev.MOVE, (info) => this.ruchKolka(info))
    // Wyjscie z pola konczy tylko ruch w bok. W pionie palec schodzi z malej
    // sasiedniej liczby po dwoch wartosciach, a ciagnie dalej.
    na(ev.MOVE_OUT, (info) => {
      this.ruchKolka(info)
      if (this.kolko && this.kolko.kier === 'bok') this.koniecKolka()
    })
    na(ev.CLICK_UP, (info) => {
      this.ruchKolka(info)
      if (this.koniecKolka()) return
      if (this.kolko) this.kolko.puszczony = Date.now()
      if (!krok || this.poGescie()) return
      this.dotyk()
      const s = this.state.wybor
      if (s && this.state.view === VIEW_WEIGHT) this.ustawKolko(co, s[co] + krok)
    })
  },

  ruchKolka(info) {
    const k = this.kolko
    if (!k || k.puszczony || !info || typeof info.y !== 'number' || typeof k.y0 !== 'number') return
    if (this.state.view !== VIEW_WEIGHT || this.zakryte()) return
    const dx = info.x - k.x0
    const dy = info.y - k.y0
    if (!k.kier) {
      if (Math.abs(dx) >= SWIPE_PX && Math.abs(dx) > Math.abs(dy)) k.kier = 'bok'
      else if (Math.abs(dy) >= KOLKO_PX) k.kier = 'pion'
      else return
      k.wPrawo = dx > 0
    }
    if (k.kier !== 'pion') return
    this.dotyk()
    let ile = Math.abs(dy) / KOLKO_PX
    if (k.co === 'kg' && ile > KOLKO_WOLNO) ile = KOLKO_WOLNO + (ile - KOLKO_WOLNO) * KOLKO_SZYBKO
    this.ustawKolko(k.co, k.od + (dy > 0 ? 1 : -1) * Math.floor(ile))
  },

  /** Palec puscil kolko: true, gdy to byl ruch, a nie dotkniecie. */
  koniecKolka() {
    const k = this.kolko
    if (!k || !k.kier) return false
    this.kolko = null
    // System odda ten sam ruch jako gest - patrz [gestKolka].
    this.zjazd = Date.now()
    if (k.kier === 'bok') this.gestSystemowy(k.wPrawo ? GESTURE_RIGHT : GESTURE_LEFT, 'palec')
    return true
  },

  /**
   * Gest w pionie od systemu. Zwykle to koniec ruchu, ktory kolko juz
   * policzylo. Gdy ruch do niego nie doszedl, przesuwa o kilka wartosci -
   * od tej, na ktorej palec stanal: ten sam ruch zdazyl juz zadzialac jako
   * dotkniecie sasiedniej liczby i wychodzilo szesc zamiast pieciu.
   * Gest bez swiezego dotkniecia kolka zaczal sie obok i niczego nie rusza.
   */
  gestKolka(event) {
    const k = this.kolko
    const s = this.state.wybor
    if (!s || !k || k.kier || this.poGescie()) return
    this.kolko = null
    const teraz = Date.now()
    if (k.puszczony ? teraz - k.puszczony > GEST_DEDUP_MS : teraz - k.czas > KOLKO_DOTYK_MS) return
    this.zjazd = teraz
    this.ustawKolko(k.co, k.od + (event === GESTURE_DOWN ? KOLKO_GEST : -KOLKO_GEST))
  },

  /**
   * Nastepny ciezar od podanego: o skok ustawiony przy cwiczeniu w planie.
   * Zwraca null, gdy nizej juz nie ma nic - zero kilogramow to nie ciezar.
   *
   * Drabinke progow przysyla juz tylko starszy telefon.
   */
  krokCiezaru(ex, waga, dir) {
    const drabinka = ex.ladder
    if (!drabinka || !drabinka.length) {
      const next = waga + dir * (ex.step || 2.5)
      if (next <= 0) return null
      return Math.round(next * 100) / 100
    }

    const dol = drabinka[0]
    const gora = drabinka[drabinka.length - 1]

    // Poza drabinką chodzimy krokiem z jej brzegu - ale wracając, wchodzimy
    // na nią zamiast ją przeskoczyć. Inaczej plus po zejściu dziesięć kilo
    // pod listę skakał od razu na jej dno.
    if (waga < dol - 0.01 || waga > gora + 0.01) {
      const ponizej = waga < dol
      const twarde = ponizej ? (dir < 0 && ex.atMin) : (dir > 0 && ex.atMax)
      if (twarde) return null
      const krok = this.edgeGap(drabinka, ponizej ? -1 : 1) || ex.step || 2.5
      let next = waga + dir * krok
      if (ponizej && dir > 0 && next > dol) next = dol
      if (!ponizej && dir < 0 && next < gora) next = gora
      if (next <= 0) return null
      return Math.round(next * 100) / 100
    }

    let i = this.nearestRung(drabinka, waga)
    // Gdy stoimy dokładnie na progu, ruszamy na sąsiedni; gdy pomiędzy,
    // najbliższy próg w stronę ruchu jest już krokiem.
    if (Math.abs(drabinka[i] - waga) < 0.01) i += dir
    else if (dir > 0 && drabinka[i] < waga) i += 1
    else if (dir < 0 && drabinka[i] > waga) i -= 1

    if (i >= 0 && i < drabinka.length) return drabinka[i]

    // Koniec listy to nie koniec siłowni. Telefon mówi osobno, czy to
    // prawdziwa granica sprzętu - wtedy stoimy - czy tylko kraniec
    // okienka, które przysłał; wtedy idziemy dalej krokiem z brzegu.
    // Bez tego nie dało się zejść do rozgrzewkowych serii na gryfie.
    const twarde = i < 0 ? ex.atMin : ex.atMax
    if (twarde) return null
    const krok = this.edgeGap(drabinka, dir) || ex.step || 2.5
    const next = waga + dir * krok
    if (next <= 0) return null
    return Math.round(next * 100) / 100
  },

  /** Odstęp między dwoma ostatnimi progami po tej stronie drabinki. */
  edgeGap(drabinka, dir) {
    if (drabinka.length < 2) return 0
    const a = dir < 0 ? drabinka[0] : drabinka[drabinka.length - 1]
    const b = dir < 0 ? drabinka[1] : drabinka[drabinka.length - 2]
    return Math.abs(a - b)
  },

  nearestRung(drabinka, waga) {
    let best = 0
    for (let i = 1; i < drabinka.length; i++) {
      if (Math.abs(drabinka[i] - waga) < Math.abs(drabinka[best] - waga)) best = i
    }
    return best
  },

  /**
   * Koniec treningu, takze bez telefonu.
   *
   * Podsumowanie juz widziales, wiec czekanie na odpowiedz zostawialoby
   * ekran w zawieszeniu. Zamykamy u siebie, a telefon dowiaduje sie z
   * kolejki - razem z godzina, o ktorej naprawde skonczyles.
   */
  finishWorkout() {
    this.buzz()
    if (this.koniecTimer) { clearTimeout(this.koniecTimer); this.koniecTimer = null }
    // Od tej chwili wszystko, co wyszło wcześniej, jest nieaktualne.
    this.nowyBieg()
    const teraz = Date.now()
    const jednostka = this.jednostkaTreningu()
    // Bez zadnej serii trening nie przesuwa kolejnosci - tak samo na telefonie.
    if (jednostka && this.nakladka().totals.sets > 0) {
      const stan = this.state.data || {}
      this.dopiszKoniec({
        id: jednostka.id,
        at: this.state.startedAt || teraz,
        // Pod tym telefon poda go jako policzony: znacznik zegarka, a przy
        // treningu zaczetym na telefonie - jego numer.
        lid: String(this.state.localId || stan.localId || this.state.sessionId || ''),
        sid: String(this.state.sessionId || '')
      })
    }
    // Numer jednostki jedzie z zakonczeniem tylko dla zegarka - po nim
    // wie, ze ta jednostka jest juz zrobiona, zanim telefon to potwierdzi.
    // Wstrzymany - koniec o godzinie wstrzymania. Czas stania na
    // podsumowaniu nie jest treningiem, a historia liczy od startu do końca.
    const koniec = { endedAt: this.paused() && this.state.pauzaOd ? this.state.pauzaOd : teraz }
    if (jednostka) koniec.planId = jednostka.id
    this.queue('FINISH', koniec)
    // Data jak na telefonie: poczatek treningu. Zostaje w zapisie jednostek,
    // wiec nastepna jednostka zgadza sie takze po restarcie bez lacznosci.
    if (jednostka) jednostka.lastDone = Math.max(jednostka.lastDone || 0, this.state.startedAt || teraz)
    // Zakonczenie do pliku od razu, nie za chwile. Gdy aplikacja ginie
    // w tej chwili - a zegarek potrafil ja ubic wlasnie przy koncu treningu -
    // odlozony zapis nie zdazyl, zapis sesji byl juz skasowany i trening
    // na telefonie trwal dalej. Po powrocie zegarek widzial go jako swiezy.
    this.rememberOutboxNow()
    this.wyczyscTrening()
    this.state.localId = null
    this.state.sessionId = null
    this.state.data = null
    this.state.planId = null
    this.forget()
    // Kolejna jednostka od razu, z wlasnych danych. Pytanie telefonu poleci
    // dopiero, gdy ten przyjmie zakonczenie - patrz [koniecDojechal].
    const znane = (this.state.units || []).length > 0
    if (znane) {
      this.przeliczKolejna()
      this.rememberUnits()
    }
    this.state.view = VIEW_START
    this.applyVisibility()
    this.paint()
    if (!znane) this.askUnits()
  },

  /** Jednostka trwajacego treningu z listy jednostek - po numerze, a gdy go nie ma, po nazwie. */
  jednostkaTreningu() {
    const units = this.state.units || []
    const id = this.state.planId || (this.state.data && this.state.data.planId)
    if (id) {
      const u = units.filter((x) => x.id === id)[0]
      if (u) return u
    }
    const nazwa = this.state.data && this.state.data.plan
    return nazwa ? units.filter((x) => x.name === nazwa)[0] || null : null
  },

  /**
   * Pytanie "Trening wstrzymany - wznowić?".
   *
   * Bez argumentu - pokazuje. [tak] wznawia i wraca na serie, [false]
   * chowa pytanie bez zmian. Seria, która to pytanie wywołała, nie zapisuje
   * się po wznowieniu sama: czas stał, więc trudno powiedzieć, czy to ta
   * sama seria, a jedno naciśnięcie więcej kosztuje mniej niż zła seria.
   */
  zapytajOWznowienie(tak) {
    if (tak === undefined) {
      this.state.pauseAsk = true
      this.buzz()
      this.zbuduj('pauza')
      this.setText(this.w.pauseTitle, 'Wstrzymany')
      this.setText(this.w.pauseSub, 'Czy chcesz wznowić trening?')
      this.applyVisibility()
      return
    }
    this.state.pauseAsk = false
    if (tak && this.paused()) this.togglePause()
    if (tak && this.state.view !== VIEW_SETS) {
      this.showView(VIEW_SETS)
      return
    }
    this.applyVisibility()
    // Takze po "nie": pod pytaniem nic sie nie malowalo, a czas, luk
    // przerwy i tetno przez ten czas sie zmienily.
    this.paint()
  },

  /**
   * Podsumowanie działa jak Wstrzymaj: czas treningu, przerwy i kalorie
   * stoją, dopóki się na nim jest. Czas leciał dotąd dalej - kto zostawił
   * zegarek na podsumowaniu i poszedł się przebrać, miał w historii trening
   * dłuższy o szatnię, a po powrocie do ćwiczeń przerwę na kilka minut.
   *
   * Lista ćwiczeń to część podsumowania. Wznawia tylko powrót z niego,
   * i tylko wtedy, gdy wstrzymało samo podsumowanie - trening wstrzymany
   * wcześniej ręcznie zostaje wstrzymany.
   */
  pauzaPodsumowania(bylo, jest) {
    const czesc = (v) => v === VIEW_DONE || v === VIEW_TONS
    if (czesc(jest) && !czesc(bylo)) {
      if (this.paused() || !this.state.sessionId) return
      this.togglePause()
      this.state.pauzaPodsumowania = true
      this.remember()
      return
    }
    if (czesc(jest) || !czesc(bylo) || !this.state.pauzaPodsumowania) return
    this.state.pauzaPodsumowania = false
    if (this.paused()) this.togglePause()
    this.remember()
  },

  /**
   * Sekundy od początku bieżącej serii albo przerwy, bez czasu wstrzymania.
   *
   * Wstrzymanie zatrzymywało dotąd tylko czas treningu - przerwa liczyła
   * dalej i po wznowieniu stała na "+5:00".
   */
  fazaSek() {
    this.odmrozFaze()
    const koniec = this.state.pauzaOd || Date.now()
    return Math.max(0, koniec - this.state.phaseSince) / 1000
  },

  /**
   * Wznowienie: seria albo przerwa idą dalej od tego, na czym stanęły.
   * Wołane także leniwie - wznowienie przychodzi czasem z telefonu.
   */
  odmrozFaze() {
    const od = this.state.pauzaOd
    if (!od || this.paused()) return
    const stalo = Math.max(0, od - this.state.phaseSince)
    this.state.phaseSince = Date.now() - stalo
    this.state.pauzaOd = null
  },

  togglePause() {
    const chce = !this.paused()
    // Licznik zamrażamy albo odmrażamy tu, na zegarku. Telefon przyśle
    // swoją wersję przy najbliższej odpowiedzi i wtedy się zrównamy.
    this.state.sessionSec = this.sessionSeconds()
    this.state.sessionAt = Date.now()
    this.state.pausedLocal = chce
    if (chce) this.state.pauzaOd = Date.now()
    else this.odmrozFaze()
    this.paintControl()
    this.paintControlClock()
    this.remember()
    this.queue(chce ? 'PAUSE' : 'RESUME', {})
  },

  // ---- Rozmowa z telefonem -----------------------------------------------

  /**
   * Jednostki aktywnego programu.
   *
   * Odpowiedź nie jest stanem treningu, więc nie przechodzi przez [apply] -
   * ta uznałaby brak pola `active` za koniec treningu i zapętliła pytanie.
   */
  askUnits() {
    const bieg = this.bierzBieg()
    // Skrot tylko wtedy, gdy lista naprawde jest w pamieci - inaczej "bez
    // zmian" nie mialoby do czego sie odnosic.
    const znane = (this.state.units || []).length > 0 && this.state.unitsV
    // Zakonczenia, o ktorych telefon w chwili pytania jeszcze nie wie. Kazde
    // inne zna i policzyl albo odrzucil z powodem (usuniete z historii,
    // nastepna ustawiona recznie) - tych zegarek juz nie dolicza.
    const obce = (this.state.konce || []).filter((k) => this.koniecCzeka(k)).map((k) => k.lid)
    const params = { order: 1 }
    if (znane) params.v = this.state.unitsV
    this.ask('UNITS', params)
      .then((reply) => {
        if (this.bierzBieg() !== bieg) return
        const data = (reply && reply.data) || reply || {}
        // Awaria po drodze - tak samo jak cisza: plan z pamieci.
        if (data.retry) throw this.awaria(data)
        // Telefon mowi, ze lista jest ta sama co u nas: nic do rozlozenia
        // ani do zapisu, tylko ekran wyboru jak po zwyklej odpowiedzi.
        if (data.same && (this.state.units || []).length) {
          this.zostawKonce(obce)
          this.przeliczKolejna()
          this.setOffline(false)
          this.state.message = null
          this.state.view = VIEW_START
          this.applyVisibility()
          this.paint()
          return
        }
        if (data.v) this.state.unitsV = data.v
        const units = data.units || []
        if (!units.length) {
          this.setMessage('Brak jednostek w programie')
          return
        }
        this.state.program = data.program || ''
        this.state.units = units
        // Telefon sprzed kolejnosci jej nie podaje - wtedy liczy stara regula.
        this.state.kolejnosc = (data.order || []).length
          ? { order: data.order, pos: data.pos || 0, from: data.orderFrom || 0, counted: data.counted || [] }
          : null
        this.zostawKonce(obce)
        // Wspolczynniki spalania i progi tetna jada razem z jednostkami,
        // nie tylko ze stanem treningu. Stan przychodzi dopiero wtedy, gdy
        // trening trwa - a kalorie maja liczyc sie od pierwszej serii, takze
        // w treningu zaczetym bez lacznosci.
        if (data.burn && data.burn.k1) this.state.burn = data.burn
        if (data.hrZones && data.hrZones.max) this.state.zones = data.hrZones
        const kolejna = units.filter((u) => u.next)[0]
        if (kolejna) this.state.nextUnit = kolejna.name
        // Zakonczenie, ktore jeszcze czeka w kolejce, telefonowi jest obce.
        this.przeliczKolejna()
        this.rememberUnits()
        this.setOffline(false)
        this.state.message = null
        this.state.view = VIEW_START
        this.applyVisibility()
        this.paint()
      })
      .catch((e) => {
        // Bez telefonu bierzemy plan z pamieci. Wybor jednostki to ostatnia
        // rzecz, ktora dzieli od rozpoczecia treningu - a ten ma sie dac
        // zaczac takze wtedy, gdy telefon zostal w szatni.
        if (this.restoreUnits()) {
          this.setOffline(true)
          this.state.message = null
          this.state.view = VIEW_START
          this.applyVisibility()
          this.paint()
          return
        }
        this.setMessage(this.whyFailed(e))
      })
  },

  startUnit(i) {
    const unit = (this.state.units || [])[i]
    if (!unit) return
    // Nowy trening - odpowiedzi dotyczące poprzedniego już nie wchodzą.
    this.nowyBieg()
    this.wyczyscTrening()
    this.state.view = VIEW_SETS
    // Odmowy licza sie od tego treningu. Poprzednie widac bylo na ekranie
    // wyboru, z ktorego wlasnie ten trening sie zaczyna.
    if (this.state.odrzucone) {
      this.state.odrzucone = 0
      this.odrzuconeBrudne = true
    }
    this.readCalorie()

    // Sesje zaklada zegarek, a telefon ja tylko dopisuje, gdy uslyszy.
    // Wczesniej trzeba bylo czekac na jego odpowiedz, wiec bez lacznosci
    // trening nie zaczynal sie wcale.
    const plan = unit.plan || []
    if (!plan.length) {
      // Pamiec sprzed tej zmiany albo starszy telefon - nie ma z czego
      // zbudowac jednostki u siebie, wiec po staremu, z czekaniem.
      this.setMessage('Zaczynam ' + unit.name + '...')
      this.queue('START', { planId: unit.id }, true)
      return
    }

    const znacznik = 'w' + Date.now() + '-' + Math.floor(Math.random() * 100000)
    this.state.planId = unit.id
    this.state.localId = znacznik
    this.state.sessionId = znacznik
    this.state.startedAt = Date.now()
    // Plan jest nasz od pierwszej chwili - nie ma czego czekac od telefonu.
    this.state.firstState = false
    this.state.data = {
      active: true,
      sessionId: znacznik,
      plan: unit.name,
      paused: false,
      elapsedSec: 0,
      // Kopia, nie ta sama tablica. Potwierdzone serie dopisuja sie do cwiczen
      // trwajacego treningu ([wpiszPotwierdzone]) - na wspolnych obiektach
      // trafialy tez do planu jednostki, a ten zapisuje sie do pamieci
      // i z niego zaczyna sie nastepny trening: od serii poprzedniego.
      // Ukrywalo to dotad pobieranie swiezej listy co dwie minuty.
      exercises: plan.map((e) => Object.assign({}, e, { entries: (e.entries || []).slice() })),
      totals: { sets: 0, reps: 0, tonnage: 0, complete: false }
    }
    const pierwsze = plan[0]
    if (pierwsze) {
      this.state.weight = pierwsze.weight
      this.state.reps = pierwsze.reps
    }
    this.state.message = null
    this.applyVisibility()
    this.paint()
    this.queue('START', {
      planId: unit.id, localId: znacznik, startedAt: this.state.startedAt
    })
    // Poczatek treningu tez od razu do pliku - z tego samego powodu co koniec.
    this.rememberOutboxNow()
    this.rememberNow()
    this.rememberHeavy()
  },

  /**
   * Żądanie do telefonu z własnym budzikiem.
   *
   * Obietnica z ZML nie ma własnego limitu: gdy aplikacja Zepp na
   * telefonie nie działa, wiadomość nie dociera nigdzie i nie wraca ani
   * odpowiedź, ani błąd. Ekran zostawał wtedy na "Łączę z telefonem..."
   * w nieskończoność, bez śladu, czego brakuje.
   */
  ask(method, params) {
    return new Promise((resolve, reject) => {
      let zamkniete = false
      const budzik = setTimeout(() => {
        if (zamkniete) return
        zamkniete = true
        reject(TIMEOUT)
      }, REQUEST_TIMEOUT_MS)

      const koniec = (fn) => (wynik) => {
        if (zamkniete) return
        zamkniete = true
        clearTimeout(budzik)
        fn(wynik)
      }

      messageBuilder
        .request({ method: method, params: params || {} }, { timeout: REQUEST_TIMEOUT_MS })
        .then(koniec(resolve))
        .catch(koniec(reject))
    })
  },

  /**
   * Czego brakuje, powiedziane tak, żeby dało się z tym coś zrobić.
   *
   * Cisza znaczy, że wiadomość nie doszła nawet do telefonu - czyli
   * aplikacja Zepp nie działa albo zegarek stracił z nią łączność.
   * To zupełnie co innego niż odmowa, która przychodzi z odpowiedzią.
   */
  whyFailed(powod) {
    // Usluga towarzyszaca wie wiecej niz cisza: zly token po przeinstalowaniu
    // GymBro, GymBro, ktory nie slucha. Dotad kazda awaria z jej odpowiedzi
    // konczyla sie "Otworz Zepp" - rada prowadzila do aplikacji, ktora
    // dzialala, a o tokenie zegarek nie mowil nigdy.
    if (powod && typeof powod === 'object' && powod.komunikat) return powod.komunikat
    return powod === TIMEOUT ? 'Otwórz Zepp na telefonie' : 'Brak łączności z Zepp'
  },

  /** Awaria zgloszona przez usluge towarzyszaca - z jej komunikatem, gdy go ma. */
  awaria(data) {
    return data && data.error ? { komunikat: String(data.error) } : TIMEOUT
  },

  /**
   * Polecenie, które musi dojść do telefonu.
   *
   * Ląduje w kolejce i od razu próbuje wyjść. Jeśli nie wyjdzie, zostaje
   * i poleci przy następnej próbie, a trening toczy się dalej - zegarek
   * zna swój stan sam. Wcześniej każde takie polecenie szło wprost, więc
   * zerwana łączność gasiła ekran w środku serii i gubiła to, co zrobione.
   */
  queue(method, params, follow) {
    // Znacznik polecenia. Odpowiedź potrafi zginąć po tym, jak telefon już
    // ją wykonał - wtedy ponowienie zapisałoby tę samą serię drugi raz.
    // Telefon pamięta ostatnie znaczniki i powtórkę pomija.
    this.cidSeq = (this.cidSeq || 0) + 1
    const cid = (this.state.sessionId || 0) + '-' + Date.now() + '-' + this.cidSeq
    const poz = { m: method, p: params || {}, cid: cid, at: Date.now() }
    poz.p.cid = cid
    // Do ktorej sesji to polecenie nalezy. Bez tego zalegla seria sprzed
    // dwoch dni dopisalaby sie do treningu, ktory akurat trwa.
    if (this.state.sessionId) poz.p.sid = String(this.state.sessionId)
    // Tylko start jednostki podaza za telefonem: on wie, od ktorego
    // cwiczenia zaczac. Przy reszcie to zegarek wie lepiej, gdzie stoi.
    if (follow === true) poz.f = true
    // Poczatek i koniec treningu nie czekaja na cisze. Po nich palec zwykle
    // odpoczywa, ale aplikacje zamyka sie wlasnie wtedy - a telefon ma sie
    // dowiedziec o koncu treningu od razu, nie przy nastepnym otwarciu.
    if (method === 'START' || method === 'FINISH') this.pilne = true
    this.state.outbox = (this.state.outbox || []).concat([poz])
    // Sam stan treningu zapisuje ten, kto go zmienil - tutaj wystarczy
    // kolejka. Dwa zapisy na jedno nacisniecie to dwa razy za duzo.
    this.rememberOutbox()
    this.zmianaKolejki()
    if (this.pilne) this.wyslijZaraz()
    else this.scheduleDrain(0)
    return cid
  },

  /**
   * Wysylka od razu: bez czekania na cisze po dotyku i bez budzika, ktory
   * juz stoi - pod cisze albo pod ponowienie po awarii.
   *
   * Dla startu i konca treningu, i dla zapasu powtorzen: ten zamyka serie,
   * a po nim palec odpoczywa do konca przerwy, wiec czekanie niczego nie
   * chroni. Seria z zapasem czekala dotad 2,5 s po wyborze zapasu.
   */
  wyslijZaraz() {
    this.pilne = true
    if (this.drainTimer && !this.draining) {
      clearTimeout(this.drainTimer)
      this.drainTimer = null
    }
    this.scheduleDrain(0)
  },

  /**
   * Wysyłka za chwilę, nigdy w uchwycie kliknięcia.
   *
   * Rozmowa z telefonem idzie przez Bluetooth i przy nieosiągalnym telefonie
   * potrafi zająć wątek na sekundy. Zrobiona wprost pod przyciskiem trzymała
   * go wciśniętym, dopóki nie wróciła - przycisk zostawał niebieski, a całe
   * klikanie wyglądało, jakby zegarek się kleił.
   *
   * @param za po ilu milisekundach; 0 znaczy "jak tylko wątek się zwolni".
   */
  scheduleDrain(za) {
    if (this.draining || this.drainTimer) return
    this.drainTimer = this.zegar('wysylka', () => {
      this.drainTimer = null
      this.drain()
    }, za || 0)
  },

  /**
   * Wysyłka kolejki w kolejności nadania - paczkami, gdy telefon to umie.
   *
   * Trzy rodzaje odpowiedzi i każdy znaczy co innego:
   *
   * - wykonane: polecenie znika z kolejki,
   * - odmowa telefonu (`reject`): to jedno polecenie nie ma szans przejść,
   *   więc też znika - ale tylko ono,
   * - awaria po drodze (`retry`, brak odpowiedzi): polecenie zostaje.
   *
   * Dotąd ostatnie dwa wyglądały tak samo. Każdy błąd wyrzucał polecenie,
   * a "brak trwającego treningu" - całą kolejkę. Wystarczyło, że GymBro na
   * telefonie akurat nie słuchał, i serie znikały jedna po drugiej, choć
   * zegarek pokazywał je jako zrobione.
   */
  drain() {
    if (this.draining) return
    const kolejka = this.state.outbox || []
    if (!kolejka.length) {
      this.drainWait = 0
      this.odlozonaOd = 0
      this.setOffline(false)
      this.zmianaKolejki()
      return
    }
    // Palec pracuje - wysylka poczeka. Rozmowa przez Bluetooth to praca
    // w tym samym watku, ktory obsluguje dotyk: wyslanie zadania, odbior
    // i rozlozenie odpowiedzi. Puszczana zaraz po nacisnieciu trafiala
    // w nastepne nacisniecie - zapas po serii, plus przy ciezarze - i to
    // ono czekalo. Ekran i tak nie czeka na telefon, wiec nic nie traci.
    // Czeka jednak najwyzej WYSYLKA_MAX_MS od pierwszego odlozenia.
    const teraz = Date.now()
    const odDotyku = this.ostatniDotyk ? teraz - this.ostatniDotyk : WYSYLKA_MS
    if (!this.pilne && odDotyku < WYSYLKA_MS) {
      if (!this.odlozonaOd) this.odlozonaOd = teraz
      const zostalo = WYSYLKA_MAX_MS - (teraz - this.odlozonaOd)
      if (zostalo > 0) {
        this.scheduleDrain(Math.min(WYSYLKA_MS - odDotyku, zostalo))
        return
      }
    }
    this.odlozonaOd = 0
    this.pilne = false
    this.draining = true
    // Cos czeka - choc paczka moze oproznic kolejke jednym zadaniem, jedna
    // wibracja po dojechaniu wszystkiego nadal sie nalezy.
    if (!this.state.syncWas) this.state.syncWas = kolejka.length
    const bieg = this.bierzBieg()
    const paczka = kolejka.slice(0, this.bezPaczek ? 1 : PACZKA)
    // Start w paczce znaczy, ze telefon dopiero pozna ten trening - stan
    // na koniec musi byc pelny, z drabinkami, bo innego jeszcze nie mamy.
    const pelny = paczka.some((x) => x.m === 'START')
    paczka.forEach((x) => { x.s = 1 })
    const pojedyncze = paczka.length === 1
    // Bez startu w paczce wystarczy samo potwierdzenie (lite 2): ekran liczy
    // sie z kolejki i z potwierdzonych serii, a stan od telefonu byl tylko
    // kilobajtem do rozlozenia przy kazdej serii. Telefon sprzed tej zmiany
    // zna tylko 1 i odpowie lekkim stanem - to tez dziala.
    const prosba = pojedyncze
      ? this.ask(paczka[0].m, pelny ? paczka[0].p : Object.assign({ lite: 2 }, paczka[0].p))
      : this.ask('BATCH', {
        lite: pelny ? 0 : 2,
        items: paczka.map((x) => ({ m: x.m, p: x.p }))
      })
    prosba
      .then((reply) => {
        this.draining = false
        const data = (reply && reply.data) || reply || {}
        if (data.retry) {
          this.niePoszlo()
          return
        }
        let wyniki
        let stan
        if (pojedyncze) {
          wyniki = [data.error ? { error: data.error } : { ok: true, setId: data.setId }]
          stan = data.error ? null : data
        } else if (data.results) {
          wyniki = data.results
          stan = data.state || null
        } else if (data.reject || /nieznan/.test(String(data.error || ''))) {
          // Telefon sprzed tej zmiany nie zna paczek - po jednym, jak dawniej.
          this.bezPaczek = true
          this.scheduleDrain(0)
          return
        } else {
          this.niePoszlo()
          return
        }
        this.przyjmij(paczka.slice(0, wyniki.length), wyniki, stan, bieg)
      })
      .catch(() => {
        this.draining = false
        this.niePoszlo()
      })
  },

  /** Telefon milczy - pytamy rzadziej, zamiast dobijać się w kółko. */
  niePoszlo() {
    this.setOffline(true)
    this.drainWait = Math.min(
      Math.max(DRAIN_MIN_MS, (this.drainWait || 0) * 2), DRAIN_MAX_MS
    )
    this.scheduleDrain(this.drainWait)
  },

  /**
   * Bluetooth wrocil - zaleglosc idzie od razu, bez czekania na umowiona probe.
   *
   * Pytamy tylko wtedy, gdy cos czeka. Stan Bluetooth nie mowi, czy dziala
   * Zepp, wiec zwykle ponawianie zostaje obok.
   */
  pilnujPowrotu() {
    if (!(this.state.outbox || []).length) {
      this.btBrak = false
      return
    }
    let jest = true
    try { jest = connectStatus() !== false } catch (e) {}
    if (!jest) {
      this.btBrak = true
      return
    }
    // Proba sprzed powrotu jeszcze wisi: poczekamy na jej koniec, inaczej
    // umowilaby po sobie zwykly odstep i powrot przeszedlby niezauwazony.
    if (!this.btBrak || this.draining) return
    this.btBrak = false
    this.drainWait = 0
    this.wyslijZaraz()
  },

  /** Wyniki od telefonu: kolejka krótsza, stan aktualny. */
  przyjmij(zalatwione, wyniki, stan, bieg) {
    const usun = {}
    zalatwione.forEach((poz, i) => {
      usun[poz.cid] = true
      const wynik = wyniki[i] || {}
      if (!wynik.ok) {
        // Odmowa dotyczy tego jednego polecenia. Reszta kolejki leci dalej.
        this.odrzuc()
        return
      }
      let setId = wynik.setId || 0
      if (poz.m === 'SET') {
        // Telefon sprzed tej zmiany nie podaje numeru - wtedy to ostatnia
        // seria tego ćwiczenia w stanie, który właśnie przyszedł.
        if (!setId && stan) setId = this.ostatniaSeria(stan, poz.p.exerciseId)
        if (setId) this.potwierdzSerie(poz.cid, setId)
      }
      this.wpiszPotwierdzone(poz, setId)
    })
    this.state.outbox = (this.state.outbox || []).filter((x) => !usun[x.cid])
    this.rememberOutbox()
    this.zmianaKolejki()
    this.remember()
    this.drainWait = 0
    this.setOffline(false)
    this.planujSlady()

    const ostatnie = zalatwione[zalatwione.length - 1]
    const dalej = () => {
      if ((this.state.outbox || []).length) this.scheduleDrain(0)
    }
    // Serie potwierdzone samym "zrobione" zyja juz tylko w stanie zegarka -
    // z kolejki wlasnie zniknely. Bez zapisu planu restart strony cofalby
    // licznik do tego, co bylo w pamieci przed nimi.
    if (zalatwione.some((poz, i) => poz.m !== 'START' && poz.m !== 'FINISH' &&
      (wyniki[i] || {}).ok)) {
      this.rememberHeavyLater()
    }
    // Koniec treningu dojechal: dopiero teraz telefon zna nowa kolejnosc
    // jednostek. Pytanie zadane od razu po nacisnieciu "Zakoncz" wyprzedzalo
    // samo zakonczenie i wracalo z jednostka, ktora wlasnie zrobiles.
    if (zalatwione.some((poz, i) => poz.m === 'FINISH' && (wyniki[i] || {}).ok)) {
      this.koniecDojechal()
    }
    // Polecenie doszło, ale trening zdążył się skończyć albo zacząć nowy -
    // stan z tej odpowiedzi dotyczy już czegoś innego.
    if (!stan || this.bierzBieg() !== bieg) return dalej()
    // Samo potwierdzenie - nie ma czego rysowac, ekran juz to pokazuje.
    if (stan.ack) {
      this.przyjmijPotwierdzenie(stan)
      return dalej()
    }
    // Zaleglosc z innej sesji: dojezdza wczorajszy trening, a na ekranie
    // stoi dzisiejszy. Odpowiedz opisuje nie to, co widac, wiec wolno jej
    // zapisac historie, ale nie przestawic ekranu.
    const sid = ostatnie && ostatnie.p && ostatnie.p.sid
    if (sid && String(this.state.sessionId || '') !== String(sid)) return dalej()
    this.apply(stan, !!(ostatnie && ostatnie.f === true))
    dalej()
  },

  /**
   * Potwierdzenie bez stanu: telefon mowi tylko, ktory trening u niego trwa.
   *
   * Jedyne, co z tego wynika dla zegarka, to numer nadany treningowi zaczetemu
   * tutaj - po nim kolejne polecenia trafiaja do wlasciwej sesji. Trening
   * cudzy (inny znacznik) nie zmienia niczego.
   */
  przyjmijPotwierdzenie(stan) {
    if (this.state.localId && stan.localId === this.state.localId && stan.sessionId) {
      const stary = this.state.localId
      this.state.sessionId = stan.sessionId
      this.state.localId = null
      if (this.state.data) this.state.data.sessionId = stan.sessionId
      this.przepiszKolejke(stary, stan.sessionId)
      this.remember()
      this.rememberHeavyLater()
    }
    if (String(stan.sessionId) !== String(this.state.sessionId || '')) return
    // Stan wstrzymania od telefonu trafia do stanu, nie tylko do porownania.
    // Dotad potwierdzenie zdejmowalo decyzje zegarka, a [paused] wracal do
    // `data.paused` sprzed niej - czyli do "trwa". Wstrzymany trening
    // wygladal na zegarku na wznowiony: czas lecial, przycisk mowil
    // WSTRZYMAJ, a jego nacisniecie wysylalo drugie wstrzymanie zamiast
    // wznowienia. Telefon zostawal wstrzymany do konca treningu.
    if (stan.paused !== undefined && this.state.data) {
      const bylo = this.paused()
      this.state.data.paused = !!stan.paused
      if (this.state.pausedLocal !== null && !!stan.paused === this.state.pausedLocal) {
        this.state.pausedLocal = null
        this.remember()
      }
      if (bylo !== this.paused() && this.state.view === VIEW_CONTROL && !this.state.message) {
        this.paintControl()
      }
      // Wznowiony na telefonie - pytanie na zegarku straciło sens.
      if (this.state.pauseAsk && !this.paused()) this.zapytajOWznowienie(false)
    }
    // Suma kontrolna: telefon zna serie, ktorych zegarek nie zna - dopisane
    // albo poprawione na telefonie w trakcie treningu. Wtedy raz pelny stan.
    // Ciezar i zapas tylko od telefonu, ktory je podaje: same serie
    // i powtorzenia przepuszczaly poprawke ciezaru i zapas wpisany na
    // telefonie, a takze serie wyslana tuz przed twardym ubiciem aplikacji -
    // telefon ja mial, zegarek po restarcie juz nie.
    if (stan.sets === undefined) return
    const moje = this.potwierdzoneSerie()
    const zgodne = moje.sets === stan.sets && moje.reps === stan.reps &&
      (stan.kg === undefined || moje.kg === stan.kg) &&
      (stan.rirs === undefined || moje.rirs === stan.rirs)
    if (zgodne) return
    const teraz = Date.now()
    if (this.pelnyStanAt && teraz - this.pelnyStanAt < 10000) return
    this.pelnyStanAt = teraz
    this.send('STATE', {}, false)
  },

  /** Serie, ktore telefon juz potwierdzil - bez tych, ktore czekaja w kolejce. */
  potwierdzoneSerie() {
    let sets = 0
    let reps = 0
    let kg = 0
    let rirs = 0
    ;((this.state.data && this.state.data.exercises) || []).forEach((e) => {
      ;(e.entries || []).forEach((w) => {
        if (!w.id) return
        sets += 1
        reps += w.reps || 0
        // Tak jak liczy telefon: setne kilograma, brak zapasu to -1.
        kg += Math.round((w.weight || 0) * 100)
        rirs += w.rir === undefined || w.rir === null || w.rir < 0 ? -1 : w.rir
      })
    })
    return { sets: sets, reps: reps, kg: kg, rirs: rirs }
  },

  /**
   * Telefon przyjal koniec treningu. Ekran wyboru dostaje swieza liste
   * jednostek - o ile wlasnie na nim stoimy, a nie w nowym treningu.
   */
  koniecDojechal() {
    if (this.state.data && this.state.data.active) return
    if (this.state.view !== VIEW_START) return
    this.askUnits()
  },

  // ---- Zakonczenia niepoliczone na telefonie ------------------------------

  restoreKonce() {
    this.state.konce = []
    if (!this.store) return
    try {
      const raw = this.store.getItem(KONCE_KEY)
      const lista = raw ? JSON.parse(raw) : []
      if (Array.isArray(lista)) this.state.konce = lista
    } catch (e) {}
  },

  zapiszKonce() {
    if (!this.store) return
    try {
      this.store.setItem(KONCE_KEY, JSON.stringify(this.state.konce || []))
    } catch (e) {}
  },

  dopiszKoniec(koniec) {
    if (!koniec.lid) return
    this.state.konce = (this.state.konce || [])
      .filter((k) => k.lid !== koniec.lid).concat([koniec]).slice(-20)
    this.zapiszKonce()
  },

  /** Czy FINISH tego treningu jeszcze lezy w kolejce. */
  koniecCzeka(k) {
    return (this.state.outbox || []).some((x) => x.m === 'FINISH' && x.p &&
      (String(x.p.sid) === k.sid || String(x.p.sid) === k.lid))
  },

  /** Po swiezej odpowiedzi telefonu zostaja tylko te, ktorych jeszcze nie zna. */
  zostawKonce(obce) {
    const policzone = (this.state.kolejnosc && this.state.kolejnosc.counted) || []
    const przed = this.state.konce || []
    const po = przed.filter((k) => obce.indexOf(k.lid) >= 0 && policzone.indexOf(k.lid) < 0)
    if (po.length === przed.length) return
    this.state.konce = po
    this.zapiszKonce()
  },

  /**
   * Ktora jednostka wypada teraz - ta sama regula co w `gym/UnitOrder.kt`
   * na telefonie. Zmieniajac ja tu, zmien i tam.
   *
   * Telefon podaje kolejnosc, miejsce i treningi, ktore to miejsce juz
   * uwzglednia. Zegarek dolicza do niego wlasne zakonczenia spoza tej listy:
   * szuka jednostki od biezacego miejsca w przod, nastepna jest pozycja za
   * nia, a to, co po drodze, przepada. Sama data ostatniego treningu nie
   * wystarcza - przy A, A liczylaby ten sam trening dwa razy albo wcale.
   *
   * Dotad nastepna jednostka przychodzila wylacznie od telefonu, a ten
   * dowiadywal sie o koncu treningu dopiero z kolejki - wiec po zakonczeniu B
   * zegarek przez minute proponowal B, a bez lacznosci az do powrotu telefonu.
   */
  przeliczKolejna() {
    const k = this.state.kolejnosc
    const lista = this.state.units || []
    if (!k || !lista.length) return this.przeliczNajdawniejsza()
    const n = k.order.length
    let pos = k.pos >= 0 && k.pos < n ? k.pos : 0
    ;(this.state.konce || [])
      .filter((x) => k.counted.indexOf(x.lid) < 0 && x.at >= k.from)
      .sort((a, b) => a.at - b.at)
      .forEach((x) => {
        for (let i = 0; i < n; i++) {
          if (k.order[(pos + i) % n] === x.id) { pos = (pos + i + 1) % n; return }
        }
      })
    // Wybor zaczyna sie od nastepnej, kazda jednostka raz.
    const miejsce = (u) => {
      for (let i = 0; i < n; i++) if (k.order[(pos + i) % n] === u.id) return i
      return n
    }
    this.state.units = lista.slice().sort((a, b) => miejsce(a) - miejsce(b))
    this.state.units.forEach((u) => { u.next = u.id === k.order[pos] })
    this.state.nextUnit = this.state.units[0].name
  },

  /** Regula telefonu sprzed kolejnosci: najdawniej robiona, a nigdy nierobiona przed wszystkimi. */
  przeliczNajdawniejsza() {
    const units = this.state.units || []
    // Jeszcze starszy telefon nie podaje dat - zostaje jego wybor.
    if (!units.length || !units.some((u) => u.lastDone !== undefined)) return
    const konce = {}
    ;(this.state.outbox || []).forEach((x) => {
      if (x.m === 'FINISH' && x.p && x.p.planId) {
        konce[x.p.planId] = Math.max(konce[x.p.planId] || 0, x.p.endedAt || x.at || 1)
      }
    })
    const ostatnio = (u) => Math.max(u.lastDone || 0, konce[u.id] || 0)
    let kolejna = units[0]
    units.forEach((u) => { if (ostatnio(u) < ostatnio(kolejna)) kolejna = u })
    units.forEach((u) => { u.next = u === kolejna })
    this.state.nextUnit = kolejna.name
  },

  /** Numer najnowszej serii ćwiczenia w stanie od telefonu. */
  ostatniaSeria(stan, exerciseId) {
    const ex = ((stan && stan.exercises) || []).filter((e) => e.id === exerciseId)[0]
    const wpisy = (ex && ex.entries) || []
    let max = 0
    wpisy.forEach((w) => { if (w.id > max) max = w.id })
    return max
  },

  /**
   * Seria dostała numer. Polecenia, które czekają na nią po znaczniku,
   * dostają go wprost - wtedy dojdą także do telefonu, który w międzyczasie
   * zapomniał znaczniki, bo na przykład się zrestartował.
   */
  potwierdzSerie(cid, setId) {
    const acked = this.state.acked || {}
    acked[cid] = setId
    const klucze = Object.keys(acked)
    if (klucze.length > ACKED_MAX) {
      klucze.slice(0, klucze.length - ACKED_MAX).forEach((k) => { delete acked[k] })
    }
    this.state.acked = acked
    ;(this.state.outbox || []).forEach((x) => {
      if (x.p && x.p.ref === cid) {
        x.p.setId = setId
        delete x.p.ref
      }
    })
  },

  /**
   * Znacznik "coś jeszcze nie dojechało".
   *
   * Celowo nie komunikat na cały ekran. Tamten gasił trening i jedynym
   * wyjściem był przycisk Odśwież - a przecież ćwiczyć dalej można.
   * Żółta godzina mówi tyle, ile trzeba, i nie zabiera miejsca.
   */
  setOffline(czy) {
    if (this.state.offline === !!czy) return
    this.state.offline = !!czy
    if (this.w && this.w.clock) {
      this.kolor(this.w.clock, czy ? AMBER : DIM)
    }
    if (this.state.built && !this.state.message) {
      if (this.state.view === VIEW_STATS) this.paintSync()
      else if (this.state.view === VIEW_START) this.paintStart()
    }
  },

  /**
   * Numer bieżącej sesji na zegarku.
   *
   * Rośnie przy każdym zaczęciu i zakończeniu treningu. Odpowiedź telefonu
   * wysłana przed tą chwilą jest już nieaktualna, choćby wróciła sekundę
   * później - a wracała, niosła "trening trwa" i przerzucała ekran z wyboru
   * jednostki z powrotem na ćwiczenia. Stąd to mignięcie po zakończeniu.
   */
  bierzBieg() {
    return this.sesjaGen || 0
  },

  nowyBieg() {
    this.sesjaGen = (this.sesjaGen || 0) + 1
  },

  send(method, params, follow) {
    const bieg = this.bierzBieg()
    this.ask(method, params)
      .then((reply) => {
        const data = (reply && reply.data) || reply || {}
        // Awaria po drodze to to samo co brak odpowiedzi - z jej powodem.
        if (data.retry) throw this.awaria(data)
        this.planujSlady()
        // Odpowiedź dotyczy treningu, którego już nie ma.
        if (this.bierzBieg() !== bieg) return

        if (data.error) {
          // W trakcie treningu odmowa nie zabiera ekranu - trening idzie dalej.
          if (this.state.data && this.state.data.active) return
          this.setMessage(data.error)
          return
        }
        this.apply(data, follow === true)
      })
      .catch((e) => {
        // Przy trwającym treningu nie zabieramy ekranu. Jedna nieudana
        // odpowiedź nie znaczy, że nie wiadomo, co się dzieje.
        if (this.state.data && this.state.data.active) {
          this.setOffline(true)
          return
        }
        // Bez treningu, ale z zapamiętanym planem jest co pokazać: wybór
        // jednostki. Inaczej cały tryb bez telefonu jest nieosiągalny, bo
        // droga do niego wiodła przez udaną odpowiedź telefonu.
        if (this.restoreUnits()) {
          this.setOffline(true)
          this.state.message = null
          this.state.view = VIEW_START
          this.applyVisibility()
          this.paint()
          return
        }
        this.setMessage(this.whyFailed(e))
      })
  },

  apply(data, follow) {
    // Zaleglosc dopisana na telefonie od razu jako zamknieta - bez stanu.
    if (!data || data.backfill) return
    // Trening zakonczony tutaj, o ktorego koncu telefon jeszcze nie wie -
    // FINISH czeka w kolejce. Dla nas tego treningu juz nie ma. Przyjety jako
    // trwajacy wracal na ekran po zakonczeniu bez lacznosci: pytanie o stan
    // po podniesieniu nadgarstka wyprzedza kolejke o kilka sekund, a serie
    // zrobione w tym czasie trafialy do zamknietej sesji, z godzina po jej
    // koncu.
    if (data.active && this.zakonczonyTutaj(data)) data = { active: false, next: data.next }
    if (!data.active) {
      // Telefon nie zna trwajacego treningu. Gdy zegarek ma swoj, a w kolejce
      // czeka cos dla niego - START, ktory go dopiero zalozy, albo FINISH -
      // telefon po prostu jeszcze nie wie. Taka odpowiedz konczyla dotad
      // trening na zegarku w polowie serii.
      if (this.state.sessionId && this.czekaDla(this.state.sessionId)) return
      this.state.data = data
      // Czyścimy ślady po zakończonym treningu, żeby kolejny zaczynał się
      // od zera także bez zamykania aplikacji.
      this.wyczyscTrening()
      this.state.sessionId = null
      this.state.localId = null
      this.state.planId = null
      if (data.next && data.next.name) this.state.nextUnit = data.next.name
      this.forget()
      this.state.view = VIEW_START
      // Zegarek sam zaczyna trening - inaczej "klikam tylko na zegarku"
      // kończyłoby się sięganiem po telefon przy pierwszej serii.
      this.askUnits()
      return
    }
    const list = data.exercises || []
    if (!list.length) {
      this.setMessage('Jednostka bez ćwiczeń')
      return
    }

    // Czyj to trening. Telefon pokazuje ten, ktory u niego trwa - a to nie
    // zawsze nasz. Trening zaczety na zegarku, ktorego START jeszcze nie
    // dojechal albo dojechal jako zaleglosc, ma na telefonie inny numer
    // niz trening, ktory tam akurat trwa. Przyjecie tamtego za swoj
    // przerzucalo zegarek na stary trening - i jego serie szly tam.
    const sid = data.sessionId || null
    if (this.state.sessionId && this.state.sessionId !== sid) {
      if (this.state.localId) {
        if (data.localId !== undefined && data.localId !== this.state.localId) return
      } else if (this.czekaDla(this.state.sessionId)) {
        return
      }
    }

    // Odpowiedz bez drabinek i reszty stalych rzeczy - dokladamy je
    // z poprzedniego stanu tego samego cwiczenia.
    const prev = this.state.data
    const byla = this.current()
    const poId = {}
    ;((prev && prev.exercises) || []).forEach((e) => { poId[e.id] = e })
    data.exercises = list.map((e) => (poId[e.id] ? Object.assign({}, poId[e.id], e) : e))
    if (prev) {
      ;['hrZones', 'burn', 'next', 'plan'].forEach((k) => {
        if (data[k] === undefined && prev[k] !== undefined) data[k] = prev[k]
      })
    }
    this.state.data = data
    this.zmienione()
    this.rememberHeavyLater()

    // Telefon dogonił to, co ustawiliśmy na zegarku - od tej chwili znowu
    // on jest źródłem. Dopóki nie dogonił, jego sekundy są nieaktualne.
    if (this.state.pausedLocal !== null && !!data.paused === this.state.pausedLocal) {
      this.state.pausedLocal = null
    }
    if (this.state.pausedLocal === null) {
      this.state.sessionSec = data.elapsedSec || 0
      this.state.sessionAt = Date.now()
    }
    // Odpowiedz, ktora ich nie niesie - a taka jest kazda odpowiedz na
    // zakonczenie treningu - nie moze ich zabierac. Wyzerowane tutaj,
    // znikaly na cale nastepne treningi i kalorie staly na kresce.
    if (data.hrZones && data.hrZones.max) this.state.zones = data.hrZones
    if (data.burn && data.burn.k1) {
      const stare = this.state.burn
      this.state.burn = data.burn
      // Do zapisu jednostek, bo ten przezywa koniec treningu. Tylko przy
      // zmianie: zapis do pamieci trwalej to zapis do pliku.
      if (!stare || stare.k0 !== data.burn.k0 || stare.k1 !== data.burn.k1) {
        this.rememberUnits()
      }
    }
    // Nastepna jednostka jedzie w kazdej odpowiedzi, nie tylko przy
    // zakonczeniu: trening zamkniety na telefonie nie daje zegarkowi
    // odpowiedzi z FINISH, wiec podsumowanie pokazywalo wartosc sprzed sesji.
    if (data.next && data.next.name) this.state.nextUnit = data.next.name
    if (data.planId) this.state.planId = data.planId

    // Zgaszenie ekranu ubija aplikację, więc pierwsza odpowiedź po starcie
    // może dotyczyć treningu, który trwa od godziny. Odtwarzamy wtedy to,
    // co o nim wiemy, i nie dajemy telefonowi przestawić nas na początek
    // planu - on zna tylko zapisane serie, nie to, gdzie staliśmy.
    let trzymaj = true
    if (this.state.sessionId !== sid) {
      // Nasza sesja wlasnie dostala numer od telefonu. To wciaz ta sama
      // sesja, wiec nie wolno zaczynac od poczatku planu: zegarek wie,
      // na ktorym cwiczeniu stoi, telefon dopiero sie tego uczy.
      const nasza = !!this.state.localId
      const staryZnacznik = this.state.localId
      this.state.sessionId = sid
      if (nasza) {
        this.state.localId = null
        follow = false
        this.przepiszKolejke(staryZnacznik, sid)
        this.remember()
      } else if (this.state.firstState && this.restore(sid, false)) {
        follow = false
        // Wstrzymany przez podsumowanie - wraca na nie, takze gdy trening
        // odtworzyl sie dopiero z odpowiedzi telefonu.
        if (this.state.pauzaPodsumowania) this.state.view = VIEW_DONE
      } else {
        // Trening, ktorego zegarek nie zna - zaczety na telefonie. Nic
        // z poprzedniego do niego nie nalezy, takze godzina startu, po ktorej
        // pilnujemy osmiu godzin.
        this.wyczyscTrening()
        this.state.localId = null
        this.state.sessionSec = data.elapsedSec || 0
        this.state.sessionAt = Date.now()
        trzymaj = false
      }
      // Godzina startu do pilnowania osmiu godzin - z czasu, ktory podaje
      // telefon, bo trening zaczety tam nie ma jej na zegarku.
      if (!this.state.startedAt) {
        this.state.startedAt = Date.now() - (data.elapsedSec || 0) * 1000
      }
      this.remember()
    }

    // Na tym samym cwiczeniu, nie na tym samym miejscu listy. Gdy kolejnosc
    // w odpowiedzi rozni sie od tej na zegarku - plan zmieniony na telefonie,
    // plan z pamieci sprzed zmiany - ten sam numer pozycji wskazywal inne
    // cwiczenie, a serie zapisywaly sie pod cudza nazwa.
    if (trzymaj && byla && !follow) {
      const i = data.exercises.findIndex((e) => e.id === byla.id)
      if (i >= 0) this.state.index = i
    }

    const settled = this.pendingCount() === 0
    if (follow && settled && data.current !== undefined) {
      this.state.index = Math.min(data.current, list.length - 1)
    }
    if (this.state.index >= list.length) this.state.index = list.length - 1

    const ex = data.exercises[this.state.index]
    // Propozycja telefonu tylko wtedy, gdy sam niczego nie ustawiłeś.
    // Wcześniej każda odpowiedź kasowała ręcznie wybrany ciężar: wpisane
    // 19.8 wracało do 20 przy pierwszym lepszym odświeżeniu stanu.
    if (this.state.editedFor !== ex.id) {
      this.state.weight = ex.weight
      this.state.reps = ex.reps
    }
    this.state.message = null
    if (this.state.view === VIEW_START) this.state.view = VIEW_SETS

    const complete = this.localComplete()
    // Pierwszy odczyt po otwarciu tylko zapamiętuje stan. Bez tego wejście
    // w trening, który już ma plan wykonany, witało ekranem podsumowania -
    // a to właśnie wyglądało jak podsumowanie na dzień dobry.
    const justCompleted = complete && !this.state.wasComplete && !this.state.firstState
    // Pytanie o zapas do ostatniej serii jeszcze wisi - podsumowanie pokaze
    // zegarek sam, po odpowiedzi albo po chwili. Odpowiedz telefonu zabierala
    // je dotad sprzed palca w pol sekundy.
    if (justCompleted && settled && this.koniecTimer) {
      this.state.firstState = false
      this.applyVisibility()
      this.paint()
      return
    }
    if (settled) {
      this.state.wasComplete = complete
      this.state.firstState = false
    }

    if (justCompleted && settled && COLUMN.indexOf(this.state.view) >= 0) {
      this.showView(VIEW_DONE)
      return
    }
    this.applyVisibility()
    this.paint()
  }
})
